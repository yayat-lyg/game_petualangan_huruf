package com.petualanganhuruf.game

import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.ItemKey
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.data.Mastery
import com.petualanganhuruf.data.Picture
import com.petualanganhuruf.data.Progress
import com.petualanganhuruf.data.Settings
import kotlin.random.Random

/** Satu pilihan jawaban. Bisa berupa teks (huruf/pasangan/suku kata) atau gambar. */
data class Option(val text: String, val picture: Picture? = null)

enum class PromptKind { LETTER, PICTURE, LISTEN, WORD, SYLLABLE_BLEND, PAIR_TARGET }

data class Question(
    val type: GameType,
    val promptKind: PromptKind,
    /** Teks besar yang ditampilkan (huruf target / kata). */
    val display: String,
    val picture: Picture? = null,
    /** Bagian suku kata untuk animasi gabung bunyi (mis. "M", "A"). */
    val blendParts: List<String> = emptyList(),
    val instruction: String,
    val speakPrompt: List<String>,
    val options: List<Option>,
    val correctIndex: Int,
    val progressKey: String,
    val praise: String,
    val hint: String,
    /** Huruf/kata/suku kata target — untuk diucapkan ulang. */
    val target: String,
)

/** Pembuat soal. Murni (tanpa Android) agar mudah diuji. */
class QuestionGenerator(private val random: Random = Random.Default) {

    fun round(type: GameType, settings: Settings, progress: Progress, count: Int = ROUND_SIZE): List<Question> {
        val out = ArrayList<Question>(count)
        var last: String? = null
        repeat(count) {
            val q = next(type, settings, progress, avoid = last)
            out += q
            last = q.target
        }
        return out
    }

    fun next(type: GameType, settings: Settings, progress: Progress, avoid: String? = null): Question = when (type) {
        GameType.FIND_LETTER -> findLetter(settings, progress, avoid)
        GameType.MATCH_CASE -> matchCase(settings, progress, avoid)
        GameType.PICTURE_LETTER -> pictureLetter(settings, progress, avoid)
        GameType.PAIRS -> pairs(settings, progress, avoid)
        GameType.LISTEN -> listen(settings, progress, avoid)
        GameType.WORD_PICTURE -> wordPicture(settings, progress, avoid)
        GameType.SYLLABLE -> syllable(settings, progress, avoid)
        GameType.BALLOON -> error("Balon Huruf memakai balloonWaves(), bukan soal pilihan ganda")
    }

    // ---------- pilihan target berbobot (yang perlu diulang lebih sering muncul) ----------

    private fun weight(m: Mastery) = when (m) {
        Mastery.NOT_INTRODUCED -> 3
        Mastery.LEARNING -> 4
        Mastery.EMERGING -> 2
        Mastery.CONSISTENT -> 1
    }

    private fun <T> pickWeighted(items: List<T>, avoid: T?, keyOf: (T) -> String, progress: Progress): T {
        val candidates = items.filter { it != avoid }.ifEmpty { items }
        val weights = candidates.map { weight(progress.mastery(keyOf(it))) }
        var r = random.nextInt(weights.sum())
        candidates.forEachIndexed { i, c ->
            r -= weights[i]
            if (r < 0) return c
        }
        return candidates.last()
    }

    private fun useLower(settings: Settings): Boolean = when (settings.letterMode) {
        LetterMode.UPPER -> false
        LetterMode.LOWER -> true
        LetterMode.COMBINED -> random.nextBoolean()
    }

    private fun keyFor(c: Char, lower: Boolean) = if (lower) ItemKey.lower(c) else ItemKey.upper(c)

    /** Pengecoh huruf: utamakan huruf aktif, hindari bentuk yang mirip, tambah dari alfabet bila kurang. */
    fun distractorLetters(target: Char, pool: List<Char>, lower: Boolean, n: Int = 2): List<Char> {
        val t = if (lower) target.lowercaseChar() else target.uppercaseChar()
        fun ok(c: Char): Boolean {
            val cc = if (lower) c.lowercaseChar() else c.uppercaseChar()
            return c.uppercaseChar() != target.uppercaseChar() && !Curriculum.isConfusable(cc, t)
        }
        val fromPool = pool.filter(::ok).distinct().shuffled(random)
        val result = fromPool.take(n).toMutableList()
        if (result.size < n) {
            val extra = Curriculum.letters.map { it.upper }
                .filter { ok(it) && it !in result }
                .shuffled(random)
            result += extra.take(n - result.size)
        }
        return result
    }

    private fun letterText(c: Char, lower: Boolean) = if (lower) c.lowercase() else c.uppercase()

    private fun caseName(lower: Boolean) = if (lower) "kecil" else "besar"

    private fun <T> withCorrect(correct: T, others: List<T>): Pair<List<T>, Int> {
        val all = (others + correct).shuffled(random)
        return all to all.indexOf(correct)
    }

    // ---------- GAME 8: Balon Huruf (jawaban dengan suara) ----------

    /**
     * Gelombang balon: tiap gelombang punya satu huruf target (berbobot, huruf yang masih lemah lebih sering)
     * dan 2-3 pengecoh. Balon naik pelan; tahap lebih tinggi sedikit lebih cepat dan lebih banyak.
     */
    fun balloonWaves(s: Settings, p: Progress, count: Int = BALLOON_WAVES): List<BalloonWave> {
        val pool = s.activeLetters()
        val perWave = if (s.stage >= 3) 4 else 3
        val rise = if (s.stage >= 3) 11_000L else 13_000L
        val slots = listOf(0.14f, 0.38f, 0.62f, 0.86f)
        val out = ArrayList<BalloonWave>(count)
        var last: Char? = null
        repeat(count) {
            val lower = useLower(s)
            val target = pickWeighted(pool, last, { keyFor(it, lower) }, p)
            last = target
            val letters = (distractorLetters(target, pool, lower, perWave - 1) + target).shuffled(random)
            val xs = slots.take(perWave).shuffled(random)
            val delays = List(perWave) { it * 2_000L }.shuffled(random)
            out += BalloonWave(
                target, lower,
                letters.mapIndexed { i, c -> BalloonSpec(c, lower, xs[i], delays[i], rise, random.nextInt(BALLOON_COLORS)) },
            )
        }
        return out
    }

    // ---------- GAME 1: Cari Huruf ----------
    private fun findLetter(s: Settings, p: Progress, avoid: String?): Question {
        val lower = useLower(s)
        val pool = s.activeLetters()
        val target = pickWeighted(pool, avoid?.firstOrNull()?.uppercaseChar(), { keyFor(it, lower) }, p)
        val info = Curriculum.letter(target)
        val (opts, idx) = withCorrect(target, distractorLetters(target, pool, lower))
        val t = letterText(target, lower)
        return Question(
            type = GameType.FIND_LETTER, promptKind = PromptKind.LETTER, display = t,
            instruction = "Ayo cari huruf $t!",
            speakPrompt = listOf("Ayo cari huruf ${info.spoken}!"),
            options = opts.map { Option(letterText(it, lower)) }, correctIndex = idx,
            progressKey = keyFor(target, lower),
            praise = "Hebat! Kamu menemukan huruf ${info.spoken}!",
            hint = "Ayo coba lagi! Cari huruf ${info.spoken}.",
            target = t,
        )
    }

    // ---------- GAME 2: Cocokkan Huruf (besar → kecil) ----------
    private fun matchCase(s: Settings, p: Progress, avoid: String?): Question {
        val pool = s.activeLetters()
        val target = pickWeighted(pool, avoid?.firstOrNull()?.uppercaseChar(), { ItemKey.pair(it) }, p)
        val info = Curriculum.letter(target)
        val (opts, idx) = withCorrect(target, distractorLetters(target, pool, lower = true))
        return Question(
            type = GameType.MATCH_CASE, promptKind = PromptKind.LETTER, display = target.uppercase(),
            instruction = "Mana pasangan huruf ${target.uppercase()}?",
            speakPrompt = listOf("Ini huruf ${info.spoken} besar.", "Mana huruf ${info.spoken} kecil?"),
            options = opts.map { Option(it.lowercase()) }, correctIndex = idx,
            progressKey = ItemKey.pair(target),
            praise = "Pintar! ${info.spoken} besar dan ${info.spoken} kecil berpasangan!",
            hint = "Ayo coba lagi! Cari huruf ${info.spoken} kecil.",
            target = target.uppercase(),
        )
    }

    // ---------- GAME 3: Temukan Huruf dari Gambar ----------
    private fun pictureLetter(s: Settings, p: Progress, avoid: String?): Question {
        val lower = useLower(s)
        val pool = s.activeLetters()
        val target = pickWeighted(pool, avoid?.firstOrNull()?.uppercaseChar(), { keyFor(it, lower) }, p)
        val info = Curriculum.letter(target)
        val (opts, idx) = withCorrect(target, distractorLetters(target, pool, lower))
        return Question(
            type = GameType.PICTURE_LETTER, promptKind = PromptKind.PICTURE, display = info.word,
            picture = info.picture,
            instruction = "${info.word} dimulai dengan huruf apa?",
            speakPrompt = listOf("${info.word} dimulai dengan huruf apa?"),
            options = opts.map { Option(letterText(it, lower)) }, correctIndex = idx,
            progressKey = keyFor(target, lower),
            praise = "Betul! ${info.word} dimulai dengan huruf ${info.spoken}!",
            hint = "Ayo coba lagi! Dengarkan... ${info.word}... ${info.spoken}.",
            target = letterText(target, lower),
        )
    }

    // ---------- GAME 4: Pasangan Huruf ----------
    private fun pairs(s: Settings, p: Progress, avoid: String?): Question {
        val pool = s.activeLetters()
        val target = pickWeighted(pool, avoid?.firstOrNull()?.uppercaseChar(), { ItemKey.pair(it) }, p)
        val info = Curriculum.letter(target)
        val wrong = distractorLetters(target, pool, lower = true)
        val correct = "${target.uppercase()} ${target.lowercase()}"
        val (opts, idx) = withCorrect(correct, wrong.map { "${target.uppercase()} ${it.lowercase()}" })
        return Question(
            type = GameType.PAIRS, promptKind = PromptKind.PAIR_TARGET, display = target.uppercase(),
            instruction = "Mana pasangan yang benar?",
            speakPrompt = listOf("Mana pasangan huruf ${info.spoken} yang benar?"),
            options = opts.map { Option(it) }, correctIndex = idx,
            progressKey = ItemKey.pair(target),
            praise = "Hore! ${info.spoken} besar dan ${info.spoken} kecil!",
            hint = "Ayo coba lagi! Cari ${info.spoken} besar dan ${info.spoken} kecil.",
            target = target.uppercase(),
        )
    }

    // ---------- GAME 5: Dengarkan dan Pilih ----------
    private fun listen(s: Settings, p: Progress, avoid: String?): Question {
        val lower = useLower(s)
        val pool = s.activeLetters()
        val target = pickWeighted(pool, avoid?.firstOrNull()?.uppercaseChar(), { keyFor(it, lower) }, p)
        val info = Curriculum.letter(target)
        val (opts, idx) = withCorrect(target, distractorLetters(target, pool, lower))
        return Question(
            type = GameType.LISTEN, promptKind = PromptKind.LISTEN, display = letterText(target, lower),
            instruction = "Dengarkan, lalu pilih hurufnya!",
            speakPrompt = listOf("Dengarkan.", info.spoken, "Huruf ${info.spoken}."),
            options = opts.map { Option(letterText(it, lower)) }, correctIndex = idx,
            progressKey = keyFor(target, lower),
            praise = "Hebat! Itu huruf ${info.spoken}!",
            hint = "Ayo coba lagi! Dengarkan... ${info.spoken}.",
            target = letterText(target, lower),
        )
    }

    // ---------- Tahap 3: Kata & Gambar ----------
    private fun wordPicture(s: Settings, p: Progress, avoid: String?): Question {
        val pool = s.activeWords()
        val target = pickWeighted(pool, avoid, { ItemKey.word(it) }, p)
        val info = Curriculum.word(target)
        val others = Curriculum.words.filter { it.word != target && it.picture.emoji != info.picture.emoji }
            .shuffled(random).take(2)
        val (opts, idx) = withCorrect(info, others)
        return Question(
            type = GameType.WORD_PICTURE, promptKind = PromptKind.WORD, display = target,
            instruction = "Mana gambar $target?",
            speakPrompt = listOf("Ini kata... ${target.lowercase()}.", "Mana gambar ${target.lowercase()}?"),
            options = opts.map { Option(it.word, it.picture) }, correctIndex = idx,
            progressKey = ItemKey.word(target),
            praise = "Hebat! Ini ${target.lowercase()}! ${target.lowercase()} dimulai dengan huruf ${Curriculum.letter(target.first()).spoken}.",
            hint = "Ayo coba lagi! Cari gambar ${target.lowercase()}.",
            target = target,
        )
    }

    // ---------- Tahap 4: Gabung Bunyi ----------
    private fun syllable(s: Settings, p: Progress, avoid: String?): Question {
        val pool = s.activeSyllables()
        val target = pickWeighted(pool, avoid, { ItemKey.syllable(it) }, p)
        // pengecoh: utamakan yang berbeda konsonan & vokal agar tidak terlalu sulit
        val others = pool.filter { it != target }
            .sortedByDescending { (if (it[0] != target[0]) 1 else 0) + (if (it[1] != target[1]) 1 else 0) + random.nextDouble() }
            .take(2)
        val (opts, idx) = withCorrect(target, others)
        val c = Curriculum.letter(target[0])
        val v = Curriculum.letter(target[1])
        return Question(
            type = GameType.SYLLABLE, promptKind = PromptKind.SYLLABLE_BLEND, display = target,
            blendParts = listOf(target.substring(0, 1), target.substring(1, 2)),
            instruction = "${target[0]} dan ${target[1]} jadi...?",
            speakPrompt = listOf("${c.spoken}... ${v.spoken}...", "${target.lowercase()}!", "Mana bunyi ${target.lowercase()}?"),
            options = opts.map { Option(it) }, correctIndex = idx,
            progressKey = ItemKey.syllable(target),
            praise = "Hebat! ${target.lowercase()}!",
            hint = "Ayo coba lagi! Dengarkan... ${target.lowercase()}.",
            target = target,
        )
    }

    companion object {
        const val ROUND_SIZE = 5
        const val BALLOON_WAVES = 10
        const val BALLOON_COLORS = 6
    }
}
