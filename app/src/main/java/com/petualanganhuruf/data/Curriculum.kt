package com.petualanganhuruf.data

/**
 * Seluruh materi belajar ada di sini. Untuk menambah huruf/kata/suku kata/tahap,
 * cukup tambahkan entri pada daftar di bawah — UI dan game membaca dari sini.
 */

/** Gambar: emoji (ilustrasi berwarna bawaan perangkat, offline) atau ilustrasi khusus. */
data class Picture(val emoji: String, val bg: Long)

data class LetterInfo(
    val upper: Char,
    /** Ejaan nama huruf agar TTS bahasa Indonesia mengucapkannya dengan benar. */
    val spoken: String,
    val word: String,
    val picture: Picture,
    val isVowel: Boolean = false,
) {
    val lower: Char get() = upper.lowercaseChar()
}

data class WordInfo(val word: String, val picture: Picture) {
    val firstLetter: Char get() = word.first()
}

data class SyllableInfo(val text: String) {
    val consonant: Char get() = text.first()
    val vowel: Char get() = text.last()
}

enum class LetterMode(val title: String, val subtitle: String) {
    UPPER("HURUF BESAR", "A sampai Z"),
    LOWER("HURUF KECIL", "a sampai z"),
    COMBINED("HURUF GABUNGAN", "A dengan a"),
}

/** Jenis permainan. Tahap minimum menentukan kapan permainan muncul. */
enum class GameType(val title: String, val emoji: String, val minStage: Int, val color: Long) {
    FIND_LETTER("Cari Huruf", "🔍", 1, 0xFFFFC6D9),
    MATCH_CASE("Cocokkan Huruf", "🧩", 1, 0xFFC9E8FF),
    PICTURE_LETTER("Huruf dari Gambar", "🖼️", 1, 0xFFD5F5C8),
    PAIRS("Pasangan Huruf", "💞", 1, 0xFFFFE3B3),
    LISTEN("Dengarkan & Pilih", "👂", 1, 0xFFE6D9FF),
    WORD_PICTURE("Kata & Gambar", "📚", 3, 0xFFFFD7C2),
    SYLLABLE("Gabung Bunyi", "🎵", 4, 0xFFC8F2EC),
    BALLOON("Balon Huruf", "🎈", 1, 0xFFFFD1E8),
}

data class Stage(
    val number: Int,
    val days: String,
    val title: String,
    val focus: String,
    val letters: List<Char>,
    val words: List<String> = emptyList(),
    val syllables: List<String> = emptyList(),
    val activities: List<String>,
    val optional: Boolean = false,
)

object Curriculum {

    val letters: List<LetterInfo> = listOf(
        LetterInfo('A', "a", "Ayam", Picture("🐔", 0xFFFFF1C9), isVowel = true),
        LetterInfo('B', "be", "Bola", Picture("⚽", 0xFFDDF3FF)),
        LetterInfo('C', "ce", "Cicak", Picture("🦎", 0xFFE2F7D8)),
        LetterInfo('D', "de", "Domba", Picture("🐑", 0xFFF1EAFF)),
        LetterInfo('E', "e", "Es krim", Picture("🍦", 0xFFFFE6EF), isVowel = true),
        LetterInfo('F', "ef", "Foto", Picture("📷", 0xFFE5ECFF)),
        LetterInfo('G', "ge", "Gajah", Picture("🐘", 0xFFE3EEF7)),
        LetterInfo('H', "ha", "Harimau", Picture("🐯", 0xFFFFEBD1)),
        LetterInfo('I', "i", "Ikan", Picture("🐟", 0xFFD7F1FF), isVowel = true),
        LetterInfo('J', "je", "Jeruk", Picture("🍊", 0xFFFFEED4)),
        LetterInfo('K', "ka", "Kucing", Picture("🐱", 0xFFFFF0E0)),
        LetterInfo('L', "el", "Lebah", Picture("🐝", 0xFFFFF7C7)),
        LetterInfo('M', "em", "Mobil", Picture("🚗", 0xFFFFE1E1)),
        LetterInfo('N', "en", "Nanas", Picture("🍍", 0xFFFDF5CF)),
        LetterInfo('O', "o", "Ombak", Picture("🌊", 0xFFD9F2FF), isVowel = true),
        LetterInfo('P', "pe", "Pisang", Picture("🍌", 0xFFFFF6C9)),
        LetterInfo('Q', "ki", "Quran", Picture("📖", 0xFFEAF5E1)),
        LetterInfo('R', "er", "Rumah", Picture("🏠", 0xFFFFE9DD)),
        LetterInfo('S', "es", "Sapi", Picture("🐮", 0xFFEFF7EA)),
        LetterInfo('T', "te", "Tomat", Picture("🍅", 0xFFFFE3DD)),
        LetterInfo('U', "u", "Ular", Picture("🐍", 0xFFE4F8DE), isVowel = true),
        LetterInfo('V', "fe", "Vas bunga", Picture("💐", 0xFFFCE6F4)),
        LetterInfo('W', "we", "Wortel", Picture("🥕", 0xFFFFEEDD)),
        LetterInfo('X', "eks", "Xilofon", Picture(XYLOPHONE, 0xFFF0E8FF)),
        LetterInfo('Y', "ye", "Yoyo", Picture("🪀", 0xFFFFE5E5)),
        LetterInfo('Z', "zet", "Zebra", Picture("🦓", 0xFFEDEDED)),
    )

    val words: List<WordInfo> = listOf(
        WordInfo("MAMA", Picture("👩", 0xFFFFE3EC)),
        WordInfo("PAPA", Picture("👨", 0xFFDDEEFF)),
        WordInfo("BOLA", Picture("⚽", 0xFFDDF3FF)),
        WordInfo("BUKU", Picture("📚", 0xFFFFF0D6)),
        WordInfo("SUSU", Picture("🥛", 0xFFF2F6FF)),
        WordInfo("MATA", Picture("👀", 0xFFEAF7E4)),
        WordInfo("IKAN", Picture("🐟", 0xFFD7F1FF)),
        WordInfo("SAPI", Picture("🐮", 0xFFEFF7EA)),
    )

    val stages: List<Stage> = listOf(
        Stage(
            1, "Hari 1–7", "Huruf Vokal", "Mengenal huruf vokal",
            letters = listOf('A', 'I', 'U', 'E', 'O'),
            activities = listOf("Cari huruf", "Dengarkan bunyi", "Cocokkan huruf dengan gambar"),
        ),
        Stage(
            2, "Hari 8–14", "Huruf Konsonan", "Mengenal konsonan M, B, P, S, T",
            letters = listOf('M', 'B', 'P', 'S', 'T'),
            activities = listOf("Mengenali huruf", "Mencari huruf yang disebutkan", "Mencocokkan huruf besar dan kecil"),
        ),
        Stage(
            3, "Hari 15–21", "Mengenal Kata", "Mengenal kata sederhana",
            letters = emptyList(),
            words = listOf("MAMA", "PAPA", "BOLA", "BUKU", "SUSU", "MATA", "IKAN", "SAPI"),
            activities = listOf("Cocokkan kata dengan gambar", "Dengarkan pengucapan kata", "Kenali huruf awal kata"),
        ),
        Stage(
            4, "Hari 22–30", "Bunyi & Suku Kata", "Bunyi dan gabungan sederhana",
            letters = emptyList(),
            words = listOf("MAMA", "PAPA", "BOLA", "BUKU"),
            syllables = listOf("MA", "MI", "MU", "BA", "BI", "BU", "PA", "PI", "PU", "SA", "SI", "SU"),
            activities = listOf("Menggabungkan bunyi", "Mengenal suku kata", "Membaca kata bersama audio", "Mengulang permainan favorit"),
            optional = true,
        ),
    )

    private val letterMap = letters.associateBy { it.upper }
    private val wordMap = words.associateBy { it.word }

    fun letter(c: Char): LetterInfo = letterMap.getValue(c.uppercaseChar())
    fun word(w: String): WordInfo = wordMap.getValue(w)
    fun stage(n: Int): Stage = stages.first { it.number == n.coerceIn(1, stages.size) }

    /** Huruf kumulatif sampai tahap tertentu (tahap 3–4 memakai huruf dari tahap 1–2). */
    fun lettersUpToStage(n: Int): List<Char> =
        stages.filter { it.number <= n }.flatMap { it.letters }.distinct()

    fun wordsUpToStage(n: Int): List<String> =
        stages.filter { it.number <= n }.flatMap { it.words }.distinct()

    fun syllablesUpToStage(n: Int): List<String> =
        stages.filter { it.number <= n }.flatMap { it.syllables }.distinct()

    /** Huruf yang bentuknya mirip — tidak dijadikan pengecoh satu sama lain untuk anak 2–3 tahun. */
    val confusable: List<Set<Char>> = listOf(
        setOf('b', 'd', 'p', 'q'), setOf('m', 'n', 'w'), setOf('M', 'W', 'N'), setOf('u', 'n'),
        setOf('i', 'l', 'j'), setOf('I', 'L', 'J'), setOf('O', 'Q', 'C'), setOf('E', 'F'),
        setOf('P', 'R', 'B'),
    )

    fun isConfusable(a: Char, b: Char): Boolean = confusable.any { a in it && b in it }

    private fun isVowelChar(c: Char) = c.uppercaseChar() in "AIUEO"

    /**
     * Pemenggalan suku kata sederhana bahasa Indonesia (cukup untuk kosakata anak):
     * BOLA → BO-LA, OMBAK → OM-BAK, KUCING → KU-CING, ZEBRA → ZE-BRA, BUNGA → BU-NGA.
     */
    fun syllabify(word: String): List<String> =
        word.split(' ').filter { it.isNotBlank() }.flatMap { syllabifyOne(it) }

    private fun syllabifyOne(w: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < w.length) {
            val sb = StringBuilder()
            while (i < w.length && !isVowelChar(w[i])) sb.append(w[i++])
            if (i < w.length) sb.append(w[i++])
            // ambil konsonan penutup bila konsonan berikutnya bukan awal suku kata baru
            while (i < w.length && !isVowelChar(w[i])) {
                val next = w.getOrNull(i + 1)
                val pair = w.substring(i, minOf(i + 2, w.length)).uppercase()
                val startsNext = when {
                    next == null -> false
                    isVowelChar(next) -> true
                    (pair == "NG" || pair == "NY") && w.getOrNull(i + 2)?.let(::isVowelChar) == true -> true
                    next.uppercaseChar() in "RL" && w.getOrNull(i + 2)?.let(::isVowelChar) == true -> true
                    else -> false
                }
                if (startsNext) break
                sb.append(w[i++])
            }
            if (sb.isNotEmpty()) {
                if (sb.none(::isVowelChar) && out.isNotEmpty()) out[out.lastIndex] = out.last() + sb else out += sb.toString()
            }
        }
        return out
    }
}

/** Penanda gambar khusus yang digambar sendiri (tidak ada emoji xilofon). */
const val XYLOPHONE = "#xylophone"
