package com.petualanganhuruf.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Satu balon: huruf di dalamnya, posisi horizontal, kapan muncul, dan lama naik dari bawah ke atas. */
data class BalloonSpec(
    val letter: Char,
    val lower: Boolean,
    val xFrac: Float,
    val delayMs: Long,
    val riseMs: Long,
    val colorIdx: Int,
) {
    val text: String get() = if (lower) letter.lowercase() else letter.uppercase()
}

/** Satu gelombang: beberapa balon naik bersamaan, salah satunya berisi huruf [target]. */
data class BalloonWave(val target: Char, val lower: Boolean, val balloons: List<BalloonSpec>) {
    val targetIndex: Int get() = balloons.indexOfFirst { it.letter == target }
}

enum class WaveEvent { NONE, HIT, MISSED, FINISHED }

enum class TapResult { POPPED, WRONG, IGNORED }

/**
 * Status satu ronde "Balon Huruf". Waktu dikirim dari luar (ms) sehingga logikanya bisa diuji tanpa Android.
 * Satu objek stabil per ronde, sama seperti [GameSession].
 */
class BalloonSession(val waves: List<BalloonWave>) {
    var waveIndex by mutableIntStateOf(0)
        private set
    var score by mutableIntStateOf(0)
        private set
    var finished by mutableStateOf(false)
        private set
    var waveStartMs by mutableLongStateOf(0L)
        private set
    /** Indeks balon (di gelombang ini) yang sudah meletus, beserta waktu meletusnya. */
    var popped by mutableStateOf(mapOf<Int, Long>())
        private set
    private var targetPoppedAt = -1L
    /** Balon target pada gelombang ini sudah meletus pada percobaan pertama. */
    var targetHit by mutableStateOf(false)
        private set

    val wave: BalloonWave get() = waves[waveIndex]

    fun begin(now: Long) {
        waveStartMs = now
    }

    /** 0..1 saat balon naik; null bila belum muncul. > 1 berarti sudah lewat atas layar. */
    fun progress(i: Int, now: Long): Float? {
        val b = wave.balloons[i]
        val t = now - waveStartMs - b.delayMs
        if (t < 0) return null
        return t.toFloat() / b.riseMs
    }

    private fun alive(i: Int, now: Long): Boolean {
        if (i in popped) return false
        val p = progress(i, now) ?: return false
        return p < ESCAPE_AT
    }

    fun visibleIndices(now: Long): List<Int> = wave.balloons.indices.filter { alive(it, now) }

    /** Meletuskan balon [i] (dari suara atau sentuhan). True bila berhasil meletus. */
    fun pop(i: Int, now: Long): Boolean {
        if (finished || i !in wave.balloons.indices || !alive(i, now)) return false
        popped = popped + (i to now)
        score++
        if (wave.balloons[i].letter == wave.target && targetPoppedAt < 0) {
            targetPoppedAt = now
            targetHit = true
        }
        return true
    }

    /** Balon salah disentuh pada gelombang ini, beserta waktu sentuhan terakhir (untuk animasi goyang). */
    var wrongTaps by mutableStateOf(mapOf<Int, Long>())
        private set

    /**
     * Sentuhan pada balon [i]: hanya balon berisi huruf target yang pecah. Balon lain hanya bergoyang,
     * tanpa poin dan tanpa mengurangi apa pun.
     */
    fun tap(i: Int, now: Long): TapResult {
        if (finished || i !in wave.balloons.indices || !alive(i, now)) return TapResult.IGNORED
        if (wave.balloons[i].letter != wave.target) {
            wrongTaps = wrongTaps + (i to now)
            return TapResult.WRONG
        }
        return if (pop(i, now)) TapResult.POPPED else TapResult.IGNORED
    }

    /** Hasil pengenalan suara: meletuskan semua balon terlihat yang hurufnya diucapkan. */
    fun hear(heard: Collection<String>, now: Long): List<Int> {
        if (finished) return emptyList()
        return visibleIndices(now)
            .filter { LetterSpeech.matches(heard, wave.balloons[it].letter) }
            .filter { pop(it, now) }
    }

    /** Mulai ulang gelombang saat ini (mis. setelah aplikasi kembali dari latar belakang). */
    fun restartWave(now: Long) {
        popped = emptyMap()
        wrongTaps = emptyMap()
        targetPoppedAt = -1L
        targetHit = false
        waveStartMs = now
    }

    /** Dipanggil tiap frame. Pindah gelombang bila target meletus (setelah jeda) atau semua balon sudah lewat. */
    fun tick(now: Long): WaveEvent {
        if (finished) return WaveEvent.NONE
        val hit = targetPoppedAt >= 0 && now - targetPoppedAt >= HIT_PAUSE_MS
        val allGone = wave.balloons.indices.all { it in popped || (progress(it, now)?.let { p -> p >= ESCAPE_AT } == true) }
        if (!hit && !allGone) return WaveEvent.NONE
        val event = if (targetHit) WaveEvent.HIT else WaveEvent.MISSED
        if (waveIndex + 1 >= waves.size) {
            finished = true
            return WaveEvent.FINISHED
        }
        waveIndex++
        popped = emptyMap()
        wrongTaps = emptyMap()
        targetPoppedAt = -1L
        targetHit = false
        waveStartMs = now
        return event
    }

    companion object {
        const val ESCAPE_AT = 1f
        const val HIT_PAUSE_MS = 1100L
    }
}
