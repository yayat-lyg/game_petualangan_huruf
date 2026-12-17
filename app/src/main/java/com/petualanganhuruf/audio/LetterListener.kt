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

/**
 * Mendengarkan anak menyebut huruf. Dipakai game "Balon Huruf".
 *
 * Privasi: bila HP mendukung (Android 13+ dengan model bahasa terpasang), pengenalan berjalan sepenuhnya
 * di perangkat. Bila tidak, dipakai pengenal suara bawaan HP dengan permintaan mode offline; HP tertentu
 * tetap bisa mengirim audio ke penyedia layanan suaranya. Aplikasi ini sendiri tidak menyimpan rekaman
 * dan tidak memiliki izin internet.
 *
 * Semua pemanggilan harus dari thread utama.
 */
class LetterListener(
    context: Context,
    private val shouldIgnore: () -> Boolean,
    /** Mengembalikan true bila ucapan dipakai (mis. balon meletus) sehingga pendengar boleh langsung mulai ulang. */
    private val onHeard: (List<String>) -> Boolean,
    private val onFatal: (Int) -> Unit,
    private val onNotice: (String?) -> Unit = {},
) : VoiceInput {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var badErrors = 0
    private var triedStandard = false
    private var downloadRequested = false
    private var packRetries = 0

    /** True bila pengenalan berjalan di perangkat (bukan layanan umum). */
    override var onDevice: Boolean = false
        private set

    override val label = "standar"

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
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { badErrors = 0; packRetries = 0; onNotice(null) }
        override fun onBeginningOfSpeech() { badErrors = 0 }
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) = deliver(partialResults, partial = true)

        override fun onResults(results: Bundle?) {
            deliver(results, partial = false)
            restart(20)
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> { badErrors = 0; restart(30) }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> restart(900)
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fatal(error)
                ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> languagePackMissing(error)
                SpeechRecognizer.ERROR_CLIENT -> {
                    // Biasanya "sesi sebelumnya belum ditutup": tutup paksa, beri waktu, lalu mulai lagi.
                    runCatching { recognizer?.cancel() }
                    if (++badErrors >= 12) fatal(error) else restart(450)
                }
                else -> {
                    if (++badErrors >= 6) fatal(error) else restart(600)
                }
            }
        }
    }

    /**
     * Paket bahasa Indonesia untuk pengenalan suara offline belum terpasang. Minta sistem Android mengunduhnya
     * (unduhan dilakukan layanan suara HP, bukan aplikasi ini), lalu coba lagi beberapa kali.
     */
    private fun languagePackMissing(error: Int) {
        if (Build.VERSION.SDK_INT >= 33 && packRetries < MAX_PACK_RETRIES) {
            if (!downloadRequested) {
                downloadRequested = true
                runCatching { recognizer?.triggerModelDownload(intent) }
            }
            packRetries++
            onNotice("Mengunduh paket suara bahasa Indonesia… Pastikan HP tersambung internet, lalu tunggu sebentar.")
            restart(8_000)
        } else {
            fatal(error)
        }
    }

    private fun deliver(b: Bundle?, partial: Boolean) {
        val list = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.filter { it.isNotBlank() } ?: return
        if (list.isEmpty()) return
        lastHeard = list.first()
        if (shouldIgnore()) return
        val used = onHeard(list)
        // Sudah terpakai dari hasil sementara: tidak perlu menunggu hasil final, langsung dengarkan lagi.
        if (used && partial && active) {
            runCatching { recognizer?.cancel() }
            restart(300) // layanan perlu waktu menutup sesi lama sebelum sesi baru
        }
    }

    private fun fatal(code: Int) {
        active = false
        destroyRecognizer()
        onFatal(code)
    }

    private fun create(preferOnDevice: Boolean): Boolean {
        destroyRecognizer()
        val r: SpeechRecognizer? = when {
            preferOnDevice && Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext) -> {
                onDevice = true
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            }
            SpeechRecognizer.isRecognitionAvailable(appContext) -> {
                onDevice = false
                SpeechRecognizer.createSpeechRecognizer(appContext)
            }
            else -> null
        }
        recognizer = r?.also { it.setRecognitionListener(listener) }
        return r != null
    }

    private fun switchToStandard() {
        triedStandard = true
        if (create(preferOnDevice = false)) restart(100) else fatal(SpeechRecognizer.ERROR_CLIENT)
    }

    /** Mulai mendengarkan. False bila HP tidak punya layanan pengenal suara sama sekali. */
    override fun start(): Boolean {
        if (active) return true
        if (recognizer == null && !create(preferOnDevice = true)) return false
        active = true
        badErrors = 0
        restart(0)
        return true
    }

    private fun restart(delayMs: Long) {
        main.removeCallbacksAndMessages(null)
        if (!active) return
        main.postDelayed({
            if (!active) return@postDelayed
            try {
                recognizer?.startListening(intent)
            } catch (e: Exception) {
                if (++badErrors >= 6) fatal(SpeechRecognizer.ERROR_CLIENT) else restart(700)
            }
        }, delayMs)
    }

    override fun stop() {
        active = false
        main.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
    }

    private fun destroyRecognizer() {
        main.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    override fun destroy() {
        active = false
        destroyRecognizer()
    }

    companion object {
        // Konstanta API 31/33 ditulis langsung agar tetap bisa dikompilasi dan aman di Android lama.
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
        private const val MAX_PACK_RETRIES = 20

        fun isAvailable(context: Context): Boolean =
            SpeechRecognizer.isRecognitionAvailable(context) ||
                (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
    }
}
