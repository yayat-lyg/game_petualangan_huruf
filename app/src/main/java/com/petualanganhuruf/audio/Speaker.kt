package com.petualanganhuruf.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

enum class VoiceStatus { INITIALIZING, INDONESIAN, FALLBACK, UNAVAILABLE }

/**
 * Suara pemandu. Utamanya memutar rekaman suara AI (neural, intonasi alami) yang dibundel di
 * assets/voice sehingga tetap offline. Bila sebuah kalimat tidak punya rekaman, dipakai
 * Text-to-Speech bawaan Android sebagai cadangan. Semua ucapan dapat diulang.
 */
class Speaker(context: Context, private val onSpeakingChanged: (Boolean) -> Unit = {}) {

    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(VoiceStatus.INITIALIZING)
    val status: StateFlow<VoiceStatus> = _status

    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) stop()
        }
    var rate: Float = 0.8f

    /** Nama berkas rekaman yang tersedia (tanpa ekstensi). */
    private val clips: Set<String> = runCatching {
        appContext.assets.list(CLIP_DIR)?.map { it.removeSuffix(".mp3") }?.toHashSet()
    }.getOrNull() ?: emptySet()

    val clipCount: Int get() = clips.size

    private val counter = AtomicInteger(0)
    @Volatile private var generation = 0
    private var player: MediaPlayer? = null
    private var pending: List<String>? = null
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(appContext) { result ->
            if (result != TextToSpeech.SUCCESS) {
                _status.value = VoiceStatus.UNAVAILABLE
                return@TextToSpeech
            }
            val t = tts ?: return@TextToSpeech
            val r = t.setLanguage(Locale("id", "ID"))
            _status.value = if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                val r2 = t.setLanguage(Locale("in", "ID"))
                if (r2 == TextToSpeech.LANG_MISSING_DATA || r2 == TextToSpeech.LANG_NOT_SUPPORTED) VoiceStatus.FALLBACK
                else VoiceStatus.INDONESIAN
            } else VoiceStatus.INDONESIAN
            t.setPitch(1.1f)
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = onSpeakingChanged(true)
                override fun onDone(utteranceId: String?) {
                    if (utteranceId?.startsWith("last") == true) onSpeakingChanged(false)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = onSpeakingChanged(false)
                override fun onStop(utteranceId: String?, interrupted: Boolean) = onSpeakingChanged(false)
            })
            pending?.let { speakAll(it) }
            pending = null
        }
    }

    /** Ucapkan satu atau beberapa kalimat berurutan (menggantikan ucapan sebelumnya). */
    fun speak(vararg parts: String) = speakAll(parts.toList())

    fun speakAll(parts: List<String>) {
        if (!enabled || parts.isEmpty()) return
        val keys = parts.map { PhraseKey.of(it) }
        if (keys.all { it in clips }) {
            playClips(keys)
        } else {
            speakWithTts(parts)
        }
    }

    // ---------------- rekaman suara AI ----------------

    private fun playClips(keys: List<String>) {
        stopAll()
        val gen = ++generation
        onSpeakingChanged(true)
        playClip(keys, 0, gen)
    }

    private fun playClip(keys: List<String>, i: Int, gen: Int) {
        if (gen != generation) return
        if (i >= keys.size) {
            onSpeakingChanged(false)
            return
        }
        try {
            val afd = appContext.assets.openFd("$CLIP_DIR/${keys[i]}.mp3")
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            player = mp
            mp.setOnPreparedListener { p ->
                if (gen != generation) { runCatching { p.release() }; return@setOnPreparedListener }
                val speed = (rate / DEFAULT_RATE).coerceIn(0.6f, 1.4f)
                if (kotlin.math.abs(speed - 1f) > 0.02f) {
                    runCatching { p.playbackParams = PlaybackParams().setSpeed(speed) }
                }
                p.start()
            }
            mp.setOnCompletionListener { p ->
                runCatching { p.release() }
                if (player === p) player = null
                main.postDelayed({ playClip(keys, i + 1, gen) }, GAP_MS)
            }
            mp.setOnErrorListener { p, _, _ ->
                runCatching { p.release() }
                if (player === p) player = null
                if (gen == generation) onSpeakingChanged(false)
                true
            }
            mp.prepareAsync()
        } catch (e: Exception) {
            if (gen == generation) onSpeakingChanged(false)
        }
    }

    // ---------------- cadangan: Text-to-Speech Android ----------------

    private fun speakWithTts(parts: List<String>) {
        val t = tts
        if (t == null || _status.value == VoiceStatus.INITIALIZING) {
            pending = parts
            return
        }
        if (_status.value == VoiceStatus.UNAVAILABLE) return
        stopAll()
        t.setSpeechRate(rate)
        parts.forEachIndexed { i, text ->
            val mode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val isLast = i == parts.lastIndex
            val uid = (if (isLast) "last" else "part") + counter.incrementAndGet()
            t.speak(text, mode, Bundle(), uid)
            if (!isLast) t.playSilentUtterance(350, TextToSpeech.QUEUE_ADD, "gap" + counter.incrementAndGet())
        }
    }

    private fun stopAll() {
        generation++
        main.removeCallbacksAndMessages(null)
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
        tts?.stop()
    }

    fun stop() {
        pending = null
        stopAll()
        onSpeakingChanged(false)
    }

    fun shutdown() {
        stopAll()
        tts?.shutdown()
        tts = null
    }

    companion object {
        const val CLIP_DIR = "voice"
        private const val GAP_MS = 320L
        /** Kecepatan bicara bawaan di pengaturan; rekaman diputar normal pada nilai ini. */
        private const val DEFAULT_RATE = 0.8f
    }
}
