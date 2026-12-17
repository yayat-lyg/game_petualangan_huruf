package com.petualanganhuruf.audio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.petualanganhuruf.data.Curriculum

/**
 * Mendengarkan anak menyebut huruf. Dipakai game "Balon Huruf".
 *
 * Privasi: bila HP mendukung (Android 13+ dengan model bahasa terpasang), pengenalan berjalan sepenuhnya
 * di perangkat. Bila tidak, dipakai pengenal suara bawaan HP dengan permintaan mode offline; HP tertentu
 * tetap bisa mengirim audio ke penyedia layanan suaranya. Aplikasi ini sendiri tidak menyimpan rekaman
 * dan tidak memiliki izin internet.
 *
 * Mengurangi jeda: pengenal bawaan HP hanya bisa satu sesi mendengar sekali jalan, dan membuka mikrofon
 * lagi butuh ±0,4 detik. Karena itu dipakai DUA pengenal bergantian: begitu anak selesai bicara, pengenal
 * kedua langsung dibuka sementara yang pertama menyelesaikan hasilnya, sehingga hampir selalu ada yang siap.
 * Bila layanan HP menolak dua sesi bersamaan, otomatis kembali ke satu pengenal.
 *
 * Semua pemanggilan harus dari thread utama.
 */
class LetterListener(
    context: Context,
    private val shouldIgnore: () -> Boolean,
    /** Mengembalikan true bila ucapan dipakai (mis. balon meletus) sehingga sesi itu boleh langsung diganti. */
    private val onHeard: (List<String>) -> Boolean,
    private val onFatal: (Int) -> Unit,
    private val onNotice: (String?) -> Unit = {},
    /** Dipanggil saat sesi 'ketuk untuk bicara' berakhir (ada hasil, tidak ada suara, atau error). */
    private val onIdle: () -> Unit = {},
    /** Mikrofon benar-benar siap menangkap suara (mulai bicara setelah ini). */
    private val onReady: () -> Unit = {},
    /** Teks terbaik yang terdengar (hasil sementara maupun final), untuk ditampilkan ke pemain. */
    private val onText: (String) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    private inner class Slot(val id: Int) {
        var rec: SpeechRecognizer? = null
        var listening = false
        val callbacks = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { badErrors = 0; packRetries = 0; onNotice(null); onReady() }
            override fun onBeginningOfSpeech() { badErrors = 0 }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onEndOfSpeech() {
                // Anak selesai bicara: buka pengenal cadangan sekarang, selagi yang ini menyelesaikan hasil.
                if (active && dual && !once) startSlot(other(this@Slot))
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (deliver(partialResults) && active) {
                    // Sudah terpakai dari hasil sementara: tutup sesi ini, yang lain mengambil alih.
                    listening = false
                    runCatching { rec?.cancel() }
                    next(0)
                }
            }

            override fun onResults(results: Bundle?) {
                listening = false
                deliver(results)
                next(20)
            }

            override fun onError(error: Int) {
                listening = false
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> { badErrors = 0; next(30) }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        // Dua sesi bersamaan ditolak layanan: pakai satu pengenal saja.
                        if (other(this@Slot).listening && ++standbyRefused >= 2) dual = false
                        next(250)
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fatal(error)
                    ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> languagePackMissing(this@Slot, error)
                    SpeechRecognizer.ERROR_CLIENT -> {
                        // Biasanya "sesi sebelumnya belum ditutup": tutup paksa, beri waktu, lalu mulai lagi.
                        runCatching { rec?.cancel() }
                        if (other(this@Slot).listening && ++standbyRefused >= 3) dual = false
                        if (++badErrors >= 12) fatal(error) else next(450)
                    }
                    else -> if (++badErrors >= 6) fatal(error) else next(600)
                }
            }
        }
    }

    private val slots = listOf(Slot(0), Slot(1))
    private fun other(s: Slot) = if (s === slots[0]) slots[1] else slots[0]

    private var active = false
    /** Mode ketuk-untuk-bicara: satu sesi mendengar, lalu berhenti. */
    private var once = false
    /** Tombol mikrofon sedang ditahan. */
    private var holding = false
    private var dual = true
    private var standbyRefused = 0
    private var badErrors = 0
    private var packRetries = 0
    private var downloadRequested = false
    private var triedStandard = false

    /** True bila pengenalan berjalan di perangkat (bukan layanan umum). */
    var onDevice: Boolean = false
        private set

    var lastHeard: String = ""
        private set

    private val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "id-ID")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        // Ucapan huruf sangat singkat: jangan menunggu jeda diam lama sebelum hasil dianggap selesai.
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 400L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 300L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 200L)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        // Beri tahu pengenal bahwa nama huruf (dan kata contohnya) sangat mungkin diucapkan (Android 13+).
        if (Build.VERSION.SDK_INT >= 33) {
            putStringArrayListExtra(
                RecognizerIntent.EXTRA_BIASING_STRINGS,
                ArrayList(Curriculum.letters.flatMap { listOf(it.spoken, "huruf ${it.spoken}", it.word.lowercase()) }.distinct()),
            )
        }
    }

    /** True bila ucapan dipakai oleh game. */
    private fun deliver(b: Bundle?): Boolean {
        val list = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.filter { it.isNotBlank() } ?: return false
        if (list.isEmpty()) return false
        lastHeard = list.first()
        if (shouldIgnore()) return false
        onText(list.first())
        return onHeard(list)
    }

    private fun fatal(code: Int) {
        active = false
        destroyRecognizers()
        onFatal(code)
    }

    /**
     * Paket bahasa Indonesia untuk pengenalan suara offline belum terpasang. Minta sistem Android mengunduhnya
     * (unduhan dilakukan layanan suara HP, bukan aplikasi ini), lalu coba lagi beberapa kali.
     */
    private fun languagePackMissing(slot: Slot, error: Int) {
        if (Build.VERSION.SDK_INT >= 33 && packRetries < MAX_PACK_RETRIES) {
            if (!downloadRequested) {
                downloadRequested = true
                runCatching { slot.rec?.triggerModelDownload(intent) }
            }
            packRetries++
            onNotice("Mengunduh paket suara bahasa Indonesia… Pastikan HP tersambung internet, lalu tunggu sebentar.")
            ensureListening(8_000)
        } else if (slot.rec != null && onDevice && !triedStandard) {
            // Model di perangkat tidak ada: coba pengenal umum HP sebelum menyerah.
            triedStandard = true
            if (createRecognizers(preferOnDevice = false)) ensureListening(100) else fatal(error)
        } else {
            fatal(error)
        }
    }

    private fun createRecognizers(preferOnDevice: Boolean): Boolean {
        destroyRecognizers()
        val useOnDevice = preferOnDevice && Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
        if (!useOnDevice && !SpeechRecognizer.isRecognitionAvailable(appContext)) return false
        onDevice = useOnDevice
        for (s in slots) {
            s.listening = false
            s.rec = (if (useOnDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            else SpeechRecognizer.createSpeechRecognizer(appContext)).also { it.setRecognitionListener(s.callbacks) }
        }
        return true
    }

    private fun startSlot(s: Slot) {
        if (!active || s.listening) return
        val r = s.rec ?: return
        s.listening = true
        try {
            r.startListening(intent)
        } catch (e: Exception) {
            s.listening = false
            if (++badErrors >= 6) fatal(SpeechRecognizer.ERROR_CLIENT) else next(700)
        }
    }

    /** Sesi selesai: lanjut mendengar (mode terus) atau berhenti (mode ketuk). */
    private fun next(delayMs: Long) {
        if (once && !holding) finishOnce() else ensureListening(delayMs)
    }

    private fun finishOnce() {
        main.removeCallbacks(onceTimeout)
        active = false
        holding = false
        for (s in slots) { s.listening = false }
        main.removeCallbacks(ensureRunnable)
        onIdle()
    }

    private val ensureRunnable = Runnable {
        if (active && slots.none { it.listening }) startSlot(slots[0].takeIf { !it.listening } ?: slots[1])
    }

    /** Pastikan setidaknya satu pengenal sedang mendengar (setelah jeda [delayMs]). */
    private fun ensureListening(delayMs: Long) {
        main.removeCallbacks(ensureRunnable)
        if (!active) return
        main.postDelayed(ensureRunnable, delayMs)
    }

    /**
     * Tahan untuk bicara: mulai mendengar saat tombol ditekan. Bila sesi berakhir sendiri (jeda diam) selagi tombol
     * masih ditahan, mendengar lagi. False bila HP tidak punya pengenal suara.
     */
    fun holdStart(): Boolean {
        if (active) return true
        if (slots[0].rec == null && !createRecognizers(preferOnDevice = true)) return false
        once = true
        holding = true
        active = true
        badErrors = 0
        main.removeCallbacks(ensureRunnable)
        startSlot(slots[0])
        main.removeCallbacks(onceTimeout)
        main.postDelayed(onceTimeout, MAX_HOLD_MS)
        return true
    }

    /** Tombol dilepas: minta pengenal langsung menyelesaikan hasil tanpa menunggu jeda diam. */
    fun holdEnd() {
        if (!active || !once) return
        holding = false
        val live = slots.filter { it.listening }
        if (live.isEmpty()) { finishOnce(); return }
        live.forEach { runCatching { it.rec?.stopListening() } }
        main.removeCallbacks(onceTimeout)
        main.postDelayed(onceTimeout, RELEASE_TIMEOUT_MS) // pengaman bila hasil tak kunjung datang
    }

    private val onceTimeout = Runnable {
        if (once && active) {
            for (s in slots) { s.listening = false; runCatching { s.rec?.cancel() } }
            finishOnce()
        }
    }

    /** Mulai mendengarkan terus-menerus. False bila HP tidak punya layanan pengenal suara sama sekali. */
    fun start(): Boolean {
        once = false
        if (active) return true
        if (slots[0].rec == null && !createRecognizers(preferOnDevice = true)) return false
        active = true
        badErrors = 0
        ensureListening(0)
        return true
    }

    fun stop() {
        active = false
        once = false
        main.removeCallbacks(ensureRunnable)
        main.removeCallbacks(onceTimeout)
        for (s in slots) { s.listening = false; runCatching { s.rec?.cancel() } }
    }

    private fun destroyRecognizers() {
        main.removeCallbacks(ensureRunnable)
        for (s in slots) {
            s.listening = false
            runCatching { s.rec?.cancel() }
            runCatching { s.rec?.destroy() }
            s.rec = null
        }
    }

    fun destroy() {
        active = false
        destroyRecognizers()
    }

    companion object {
        // Konstanta API 31/33 ditulis langsung agar tetap bisa dikompilasi dan aman di Android lama.
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
        private const val MAX_PACK_RETRIES = 20
        private const val MAX_HOLD_MS = 20_000L
        private const val RELEASE_TIMEOUT_MS = 2_500L

        fun isAvailable(context: Context): Boolean =
            SpeechRecognizer.isRecognitionAvailable(context) ||
                (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
    }
}
