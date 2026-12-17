package com.petualanganhuruf.audio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlin.math.sqrt

/**
 * Mikrofon terbuka terus. Tiap ada "ledakan suara" (lebih keras dari suara latar) dipotong sebagai klip pendek
 * lalu dikirim ke pengenal suara bawaan HP lewat EXTRA_AUDIO_SOURCE (Android 13+). Tidak ada start/stop mendengar
 * berulang, dan awal ucapan tidak terlewat karena 300 ms audio sebelum ledakan ikut disimpan.
 *
 * Bila layanan suara HP menolak/mengabaikan audio dari aplikasi (tidak menghasilkan teks sama sekali untuk
 * beberapa klip berturut-turut), [onFatal] dipanggil dan pemanggil beralih ke [LetterListener].
 * Rekaman hanya ada di memori selama klip diproses; tidak ditulis ke penyimpanan.
 */
class BurstListener(
    context: Context,
    private val shouldIgnore: () -> Boolean,
    private val onHeard: (List<String>) -> Boolean,
    private val onFatal: (Int) -> Unit,
    private val onDebug: (String) -> Unit = {},
) : VoiceInput {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    override val label = "burst"
    override var onDevice = false
        private set

    private var recognizer: SpeechRecognizer? = null
    @Volatile private var running = false
    private var audioThread: Thread? = null

    // dipakai di thread utama
    private var busy = false
    private var pending: ByteArray? = null
    private var clipsSent = 0
    private var clipsWithText = 0
    private var gotTextThisClip = false
    private var readEnd: ParcelFileDescriptor? = null

    private val baseIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
    }

    private val watchdog = Runnable {
        // Pengenal tidak menjawab: lepaskan agar klip berikutnya bisa diproses.
        runCatching { recognizer?.cancel() }
        finishClip(noText = true, reason = "waktu habis")
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
        override fun onPartialResults(partialResults: Bundle?) = deliver(partialResults)
        override fun onResults(results: Bundle?) {
            deliver(results)
            finishClip(noText = !gotTextThisClip, reason = "selesai")
        }
        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    finishClip(noText = true, reason = "tidak dikenali")
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                LetterListener.ERROR_LANGUAGE_NOT_SUPPORTED, LetterListener.ERROR_LANGUAGE_UNAVAILABLE -> fatal(error)
                else -> finishClip(noText = true, reason = "error $error")
            }
        }
    }

    private fun deliver(b: Bundle?) {
        val list = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.filter { it.isNotBlank() } ?: return
        if (list.isEmpty()) return
        gotTextThisClip = true
        onDebug("→ “${list.first()}”")
        onHeard(list)
    }

    private fun fatal(code: Int) {
        stop()
        onFatal(code)
    }

    private fun closeReadEnd() {
        runCatching { readEnd?.close() }
        readEnd = null
    }

    private fun finishClip(noText: Boolean, reason: String) {
        main.removeCallbacks(watchdog)
        closeReadEnd()
        busy = false
        if (noText) onDebug("klip tanpa teks ($reason)") else clipsWithText++
        // Tidak pernah ada teks dari beberapa klip berturut-turut: layanan kemungkinan mengabaikan audio kita.
        if (clipsWithText == 0 && clipsSent >= GIVE_UP_AFTER && running) {
            fatal(CODE_AUDIO_SOURCE_IGNORED)
            return
        }
        val next = pending
        pending = null
        if (next != null && running) sendClip(next)
    }

    override fun start(): Boolean {
        if (running) return true
        if (Build.VERSION.SDK_INT < 33) return false
        val r = when {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) -> {
                onDevice = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            }
            SpeechRecognizer.isRecognitionAvailable(appContext) -> SpeechRecognizer.createSpeechRecognizer(appContext)
            else -> return false
        }
        r.setRecognitionListener(listener)
        recognizer = r
        running = true
        busy = false
        pending = null
        audioThread = Thread({ captureLoop() }, "burst-capture").also { it.start() }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun captureLoop() {
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) { main.post { fatal(SpeechRecognizer.ERROR_AUDIO) }; return }
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, RATE / 2),
            )
        } catch (e: Exception) {
            main.post { fatal(SpeechRecognizer.ERROR_AUDIO) }; return
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release(); main.post { fatal(SpeechRecognizer.ERROR_AUDIO) }; return
        }
        try {
            rec.startRecording()
            val frame = ShortArray(FRAME)
            val ring = ArrayDeque<ShortArray>()          // pra-rekam
            val clip = ArrayList<ShortArray>()
            var floor = 300.0
            var loud = 0
            var quiet = 0
            var inBurst = false
            var tainted = false
            while (running) {
                val n = rec.read(frame, 0, FRAME)
                if (n <= 0) continue
                val buf = frame.copyOf(n)
                var sum = 0.0
                for (s in buf) sum += s.toDouble() * s
                val rms = sqrt(sum / n)
                val thr = maxOf(MIN_RMS, floor * FLOOR_MULT)
                val ignoring = shouldIgnore()
                if (!inBurst) {
                    if (!ignoring && rms < thr) floor = (floor * 0.97 + rms * 0.03).coerceAtMost(1500.0)
                    ring.addLast(buf)
                    while (ring.size > PREROLL_FRAMES) ring.removeFirst()
                    loud = if (!ignoring && rms > thr) loud + 1 else 0
                    if (loud >= START_FRAMES) {
                        inBurst = true; tainted = false; quiet = 0
                        clip.clear(); clip.addAll(ring); ring.clear()
                    }
                } else {
                    clip.add(buf)
                    if (ignoring) tainted = true
                    quiet = if (rms < thr * RELEASE_RATIO) quiet + 1 else 0
                    if (quiet >= HANG_FRAMES || clip.size >= MAX_FRAMES) {
                        inBurst = false; loud = 0
                        val ms = clip.size * FRAME * 1000 / RATE
                        if (!tainted && ms >= MIN_MS) {
                            val pcm = pack(clip)
                            main.post { onClip(pcm, ms) }
                        }
                        clip.clear()
                    }
                }
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
        }
    }

    /** PCM 16-bit little-endian + 300 ms hening di akhir agar pengenal menganggap ucapan selesai. */
    private fun pack(frames: List<ShortArray>): ByteArray {
        val samples = frames.sumOf { it.size } + RATE * 3 / 10
        val out = ByteArray(samples * 2)
        var i = 0
        for (f in frames) for (s in f) {
            out[i++] = (s.toInt() and 0xFF).toByte()
            out[i++] = ((s.toInt() shr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun onClip(pcm: ByteArray, ms: Int) {
        if (!running) return
        onDebug("suara terdeteksi ${ms} ms")
        if (busy) { pending = pcm; return }
        sendClip(pcm)
    }

    private fun sendClip(pcm: ByteArray) {
        val r = recognizer ?: return
        val pipe = try { ParcelFileDescriptor.createPipe() } catch (e: Exception) { return }
        busy = true
        gotTextThisClip = false
        clipsSent++
        // startListening berjalan async: ujung baca harus tetap terbuka sampai klip selesai diproses.
        closeReadEnd()
        readEnd = pipe[0]
        Thread({
            runCatching {
                ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { it.write(pcm) }
            }
        }, "burst-write").start()
        val intent = Intent(baseIntent).apply {
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0])
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RATE)
        }
        try {
            r.startListening(intent)
            main.postDelayed(watchdog, WATCHDOG_MS)
        } catch (e: Exception) {
            finishClip(noText = true, reason = "gagal mulai")
        }
    }

    override fun stop() {
        running = false
        main.removeCallbacks(watchdog)
        busy = false
        pending = null
        runCatching { recognizer?.cancel() }
        closeReadEnd()
    }

    override fun destroy() {
        stop()
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    companion object {
        const val CODE_AUDIO_SOURCE_IGNORED = -100
        private const val RATE = 16_000
        private const val FRAME = 320                 // 20 ms
        private const val PREROLL_FRAMES = 15         // 300 ms
        private const val START_FRAMES = 2            // 40 ms keras berturut-turut
        private const val HANG_FRAMES = 12            // 240 ms hening = ucapan selesai
        private const val MAX_FRAMES = 100            // klip maksimal 2 detik
        private const val MIN_MS = 160
        private const val MIN_RMS = 700.0
        private const val FLOOR_MULT = 3.5
        private const val RELEASE_RATIO = 0.6
        private const val WATCHDOG_MS = 4_000L
        private const val GIVE_UP_AFTER = 8
    }
}
