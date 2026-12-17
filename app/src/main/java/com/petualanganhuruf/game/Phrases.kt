package com.petualanganhuruf.game

import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.LetterInfo
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.data.MaterialChoice
import com.petualanganhuruf.data.Progress
import com.petualanganhuruf.data.Settings
import kotlin.random.Random

/**
 * Semua kalimat yang diucapkan aplikasi ada di sini (atau dibuat QuestionGenerator).
 * [all] menghasilkan daftar lengkap untuk membuat rekaman suara AI (lihat tools/gen_voice.py).
 */
object Phrases {
    val HELLO = listOf("Halo! Aku Kiko.", "Ayo bermain dan mengenal huruf!")
    val HELLO_TAP = listOf("Halo! Aku Kiko. Ayo bermain!")
    val PLAY_MENU = listOf("Mau main apa?")
    val WORD_BOOK = listOf("Ini buku kata. Pilih satu kata!")
    val REST = listOf("Wah, kita sudah bermain lama.", "Ayo istirahat dulu ya. Sampai jumpa lagi!")
    val FINISH = listOf("Hebat sekali! Kamu pintar!")
    val PROGRESS_HAS = listOf("Wah, kamu hebat! Lihat bintang-bintangmu!")
    val PROGRESS_NONE = listOf("Ayo main, kumpulkan bintang!")

    val BALLOON_INTRO = listOf("Ayo pecahkan balon! Ucapkan huruf yang ada di dalam balon.")
    val BALLOON_MIC = listOf("Aku mau mendengar suaramu. Minta orang tua menekan Izinkan, ya!")
    val BALLOON_MISS = listOf("Tidak apa-apa! Ayo coba huruf berikutnya.")

    /** Huruf lalu kata contohnya ("be untuk bola"; rekaman sama dengan layar Belajar), agar anak bisa menjawab dengan kata. */
    fun balloonPrompt(info: LetterInfo): List<String> = listOf("Ucapkan huruf ${info.spoken}!", "${info.spoken} untuk ${info.word.lowercase()}")
    /** Sama persis dengan petunjuk game Cari Huruf, jadi rekamannya sudah ada. */
    fun balloonWrong(info: LetterInfo): List<String> = listOf("Ayo coba lagi! Cari huruf ${info.spoken}.")
    fun balloonPop(info: LetterInfo): List<String> = listOf("Hebat! Itu huruf ${info.spoken}!")

    private val statics = listOf(BALLOON_INTRO, BALLOON_MIC, BALLOON_MISS, HELLO, HELLO_TAP, PLAY_MENU, WORD_BOOK, REST, FINISH, PROGRESS_HAS, PROGRESS_NONE)

    fun mode(m: LetterMode): List<String> = listOf(
        when (m) {
            LetterMode.UPPER -> "Huruf besar!"
            LetterMode.LOWER -> "Huruf kecil!"
            LetterMode.COMBINED -> "Huruf gabungan! Huruf besar dan huruf kecil."
        },
    )

    fun learn(info: LetterInfo, mode: LetterMode): List<String> = when (mode) {
        LetterMode.UPPER, LetterMode.LOWER -> listOf(info.spoken, "${info.spoken} untuk ${info.word.lowercase()}")
        LetterMode.COMBINED -> listOf("${info.spoken} besar dan ${info.spoken} kecil")
    }

    fun wordOnly(word: String): List<String> = listOf(word.lowercase())

    fun word(w: String): List<String> {
        val syl = Curriculum.syllabify(w).map { it.lowercase() }
        return listOf(w.lowercase(), syl.joinToString("... "), w.lowercase())
    }

    fun syllable(s: String): List<String> {
        val c = Curriculum.letter(s[0]).spoken
        val v = Curriculum.letter(s[1]).spoken
        return listOf("$c... $v...", s.lowercase())
    }

    /** Kalimat dari semua permainan, dibangkitkan berulang agar semua huruf/kata tercakup. */
    fun questionPhrases(seed: Int, perCombo: Int = 300): Set<String> {
        val out = HashSet<String>()
        val gen = QuestionGenerator(Random(seed))
        for (type in GameType.entries.filter { it != GameType.BALLOON }) for (mode in LetterMode.entries) {
            val s = Settings(stage = 4, stage4Unlocked = true, letterMode = mode, materialChoice = MaterialChoice.ALL)
            repeat(perCombo) {
                val q = gen.next(type, s, Progress())
                out += q.speakPrompt; out += q.praise; out += q.hint
            }
        }
        return out
    }

    fun all(): Set<String> {
        val out = LinkedHashSet<String>()
        statics.forEach { out += it }
        LetterMode.entries.forEach { out += mode(it) }
        for (info in Curriculum.letters) {
            LetterMode.entries.forEach { out += learn(info, it) }
            out += wordOnly(info.word)
            out += balloonPrompt(info)
            out += balloonPop(info)
            out += balloonWrong(info)
        }
        Curriculum.words.forEach { out += word(it.word) }
        Curriculum.syllablesUpToStage(4).forEach { out += syllable(it) }
        out += questionPhrases(seed = 1, perCombo = 600)
        return out.map { it.trim() }.filter { it.isNotEmpty() }.toSortedSet()
    }
}
