package com.petualanganhuruf.game

import com.petualanganhuruf.data.Curriculum

/**
 * Mencocokkan hasil pengenalan suara dengan sebuah huruf.
 * Pengenal suara sering menulis nama huruf dengan ejaan berbeda ("be", "bi", "b"), jadi tiap huruf
 * punya beberapa ejaan yang diterima. Kata lain (mis. "huruf") diabaikan.
 */
object LetterSpeech {

    private val aliases: Map<Char, Set<String>> = mapOf(
        'A' to setOf("a", "aa", "ah", "aaa"),
        'B' to setOf("b", "be", "bi", "bee", "beh"),
        'C' to setOf("c", "ce", "che", "si", "see", "cee"),
        'D' to setOf("d", "de", "di", "dee", "deh"),
        'E' to setOf("e", "ee", "eh", "ei"),
        'F' to setOf("f", "ef", "eff", "ep"),
        'G' to setOf("g", "ge", "gee", "geh"),
        'H' to setOf("h", "ha", "hah", "haa"),
        'I' to setOf("i", "ii", "ih", "iii"),
        'J' to setOf("j", "je", "jay", "jeh"),
        'K' to setOf("k", "ka", "kah", "kay", "kaa"),
        'L' to setOf("l", "el", "ell", "l."),
        'M' to setOf("m", "em", "emm"),
        'N' to setOf("n", "en", "enn"),
        'O' to setOf("o", "oh", "oo", "ooo"),
        'P' to setOf("p", "pe", "pea", "pee", "peh"),
        'Q' to setOf("q", "ki", "qi", "kiu", "kyu", "queue"),
        'R' to setOf("r", "er", "ar", "are", "err"),
        'S' to setOf("s", "es", "ess", "ees"),
        'T' to setOf("t", "te", "ti", "tea", "teh"),
        'U' to setOf("u", "uu", "uh", "yu", "you"),
        'V' to setOf("v", "ve", "vi", "vee", "fe", "veh"),
        'W' to setOf("w", "we", "wi", "weh"),
        'X' to setOf("x", "eks", "ex", "ekse", "ics"),
        'Y' to setOf("y", "ye", "yeh", "ya", "wai", "why"),
        'Z' to setOf("z", "zet", "zed", "zat", "zee"),
    )

    /**
     * Kata contoh tiap huruf ("A untuk Ayam") juga diterima: kata jauh lebih mudah dikenali pengenal suara
     * daripada satu huruf yang sangat singkat. Kata bermakna ganda dengan nama huruf (mis. "es" di "es krim") tidak dipakai.
     */
    private val extraWordAliases = mapOf(
        'C' to setOf("cecak"), 'E' to setOf("krim", "eskrim"), 'Q' to setOf("kuran", "alquran", "alkuran"),
        'V' to setOf("vas", "bunga", "vasbunga"), 'X' to setOf("silofon", "ksilofon", "xylophone"),
    )
    private val wordAliases: Map<Char, Set<String>> by lazy {
        Curriculum.letters.associate { info ->
            val w = info.word.lowercase()
            val base = if (' ' in w) emptySet() else setOf(w)
            info.upper to (base + extraWordAliases[info.upper].orEmpty())
        }
    }

    fun wordAliasesOf(letter: Char): Set<String> = wordAliases[letter.uppercaseChar()].orEmpty()

    /** Pecah ucapan menjadi kata-kata huruf kecil tanpa tanda baca. */
    fun tokens(heard: String): List<String> =
        heard.lowercase().replace("es krim", "eskrim").replace("vas bunga", "vasbunga").split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }

    /** Benar bila salah satu hasil pengenalan memuat ejaan dari [letter]. */
    fun matches(heard: Collection<String>, letter: Char): Boolean {
        val names = (aliases[letter.uppercaseChar()] ?: return false) + wordAliasesOf(letter)
        return heard.any { h -> tokens(h).any { it in names } }
    }

    fun aliasesOf(letter: Char): Set<String> = aliases[letter.uppercaseChar()].orEmpty()

    fun letters(): Set<Char> = aliases.keys
}
