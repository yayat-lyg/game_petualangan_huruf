package com.petualanganhuruf.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

enum class Sfx { TAP, CORRECT, TRY_AGAIN, CELEBRATE, POP }

/**
 * Efek suara & musik latar yang disintesis di perangkat (tanpa file audio, tanpa internet).
 * Semua suara lembut; tidak ada bunyi "salah" yang negatif.
 */
class SoundEngine(private val context: Context? = null) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tracks = HashMap<Sfx, AudioTrack>()
    @Volatile private var music: AudioTrack? = null
    @Volatile private var musicWanted = false
    @Volatile private var ducked = false
    @Volatile private var foreground = true

    var sfxEnabled = true

    init {
        scope.launch {
            runCatching {
                tracks[Sfx.TAP] = staticTrack(tone(listOf(880.0 to 0.09), vol = 0.25))
                tracks[Sfx.POP] = staticTrack(tone(listOf(660.0 to 0.08, 990.0 to 0.10), vol = 0.22))
                tracks[Sfx.CORRECT] = staticTrack(tone(listOf(1046.5 to 0.11, 1318.5 to 0.11, 1568.0 to 0.11, 2093.0 to 0.35), vol = 0.28))
                tracks[Sfx.TRY_AGAIN] = staticTrack(tone(listOf(523.25 to 0.14, 587.33 to 0.22), vol = 0.18))
                tracks[Sfx.CELEBRATE] = staticTrack(
                    tone(
                        listOf(
                            784.0 to 0.12, 1046.5 to 0.12, 1318.5 to 0.12, 1568.0 to 0.18,
                            1318.5 to 0.12, 1568.0 to 0.12, 2093.0 to 0.5,
                        ), vol = 0.28,
                    ),
                )
                val (pcm, rate) = loadMusicAsset() ?: (musicLoop() to RATE)
                startMusicThread(pcm, rate)
            }
        }
    }

    fun play(s: Sfx) {
        if (!sfxEnabled) return
        val t = tracks[s] ?: return
        scope.launch {
            runCatching {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
                t.reloadStaticData()
                t.play()
            }
        }
    }

    fun setMusicEnabled(on: Boolean) {
        musicWanted = on
        applyMusicState()
    }

    /** Pelankan musik saat suara pemandu berbicara. */
    fun duck(on: Boolean) {
        ducked = on
        music?.let { runCatching { it.setVolume(if (on) MUSIC_DUCKED else MUSIC_VOLUME) } }
    }

    fun onForeground(fg: Boolean) {
        foreground = fg
        applyMusicState()
    }

    private fun applyMusicState() {
        val m = music ?: return
        runCatching {
            if (musicWanted && foreground) {
                m.setVolume(if (ducked) MUSIC_DUCKED else MUSIC_VOLUME)
                if (m.playState != AudioTrack.PLAYSTATE_PLAYING) m.play()
            } else if (m.playState == AudioTrack.PLAYSTATE_PLAYING) {
                m.pause()
            }
        }
    }

    /** Musik latar buatan (assets/music/loop.wav, mono 16-bit). null bila tidak ada. */
    private fun loadMusicAsset(): Pair<ShortArray, Int>? = runCatching {
        val bytes = context!!.assets.open("music/loop.wav").use { it.readBytes() }
        val bb = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        require(bytes.size > 44 && String(bytes, 0, 4) == "RIFF")
        val rate = bb.getInt(24)
        val samples = ShortArray((bytes.size - 44) / 2)
        bb.position(44)
        bb.asShortBuffer().get(samples)
        samples to rate
    }.getOrNull()

    private fun startMusicThread(pcm: ShortArray, rate: Int) {
        val bufSize = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            .coerceAtLeast(4096) * 2
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufSize)
            .build()
        music = t
        applyMusicState()
        Thread({
            var pos = 0
            val chunk = 2048
            while (!released) {
                if (t.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try { Thread.sleep(120) } catch (_: InterruptedException) { return@Thread }
                    continue
                }
                val n = min(chunk, pcm.size - pos)
                val w = t.write(pcm, pos, n)
                if (w < 0) break
                pos += w
                if (pos >= pcm.size) pos = 0
            }
        }, "music").apply { isDaemon = true; start() }
    }

    @Volatile private var released = false

    fun release() {
        released = true
        runCatching { music?.pause(); music?.flush(); music?.release() }
        tracks.values.forEach { runCatching { it.release() } }
        tracks.clear()
        music = null
    }

    // ---------------- sintesis ----------------

    private fun staticTrack(pcm: ShortArray, loop: Boolean = false): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        t.write(pcm, 0, pcm.size)
        if (loop) t.setLoopPoints(0, pcm.size, -1)
        return t
    }

    /** Nada berurutan: (frekuensi, durasi detik). Bentuk gelombang lembut seperti lonceng. */
    private fun tone(notes: List<Pair<Double, Double>>, vol: Double): ShortArray {
        val total = notes.sumOf { (it.second * RATE).toInt() } + RATE / 5
        val out = DoubleArray(total)
        var pos = 0
        for ((f, d) in notes) {
            val n = (d * RATE).toInt()
            val ring = n + RATE / 5
            for (i in 0 until ring) {
                if (pos + i >= total) break
                val t = i.toDouble() / RATE
                val env = min(1.0, t * 200) * exp(-t * 7)
                out[pos + i] += env * (sin(2 * PI * f * t) + 0.25 * sin(4 * PI * f * t))
            }
            pos += n
        }
        return normalize(out, vol)
    }

    /** Melodi lembut pentatonik ~23 detik yang berulang. */
    private fun musicLoop(): ShortArray {
        val bpm = 84.0
        val beat = 60.0 / bpm
        // Skala pentatonik C mayor (semitone dari C5)
        val melody = intArrayOf(
            0, 4, 7, 9, 7, 4, 2, REST, 4, 7, 9, 12, 9, 7, 4, REST,
            2, 4, 7, 4, 2, 0, -3, REST, 0, 4, 2, 0, -5, 0, REST, REST,
        )
        val bass = intArrayOf(-24, -17, -20, -15, -22, -19, -24, -17)
        val stepLen = beat
        val total = (melody.size * stepLen * RATE).toInt()
        val out = DoubleArray(total)
        melody.forEachIndexed { idx, semi ->
            if (semi == REST) return@forEachIndexed
            val f = 523.25 * 2.0.pow(semi / 12.0)
            addNote(out, (idx * stepLen * RATE).toInt(), stepLen * 1.6, f, 0.5, soft = true)
        }
        val barLen = total / bass.size
        bass.forEachIndexed { i, semi ->
            val f = 523.25 * 2.0.pow(semi / 12.0)
            addNote(out, i * barLen, barLen.toDouble() / RATE, f, 0.35, soft = true)
        }
        // crossfade halus pada titik loop
        val fade = RATE / 20
        for (i in 0 until fade) {
            val k = i.toDouble() / fade
            out[i] *= k
            out[total - 1 - i] *= k
        }
        return normalize(out, 0.11)
    }

    private fun addNote(out: DoubleArray, start: Int, dur: Double, f: Double, amp: Double, soft: Boolean) {
        val n = (dur * RATE).toInt()
        for (i in 0 until n) {
            val p = start + i
            if (p >= out.size) break
            val t = i.toDouble() / RATE
            val attack = min(1.0, t * (if (soft) 30 else 200))
            val env = attack * exp(-t * 2.2)
            out[p] += amp * env * (sin(2 * PI * f * t) + 0.15 * sin(6 * PI * f * t))
        }
    }

    private fun normalize(d: DoubleArray, vol: Double): ShortArray {
        val peak = d.maxOf { abs(it) }.coerceAtLeast(1e-6)
        return ShortArray(d.size) { (d[it] / peak * vol * Short.MAX_VALUE).toInt().toShort() }
    }

    companion object {
        const val RATE = 22050
        private const val MUSIC_VOLUME = 0.4f
        private const val MUSIC_DUCKED = 0.12f
        private const val REST = 99
    }
}
