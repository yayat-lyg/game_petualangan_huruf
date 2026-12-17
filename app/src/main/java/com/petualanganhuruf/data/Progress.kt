package com.petualanganhuruf.data

import org.json.JSONArray
import org.json.JSONObject

enum class Mastery(val label: String, val color: Long, val stars: Int) {
    NOT_INTRODUCED("Belum dikenalkan", 0xFFE4E4EC, 0),
    LEARNING("Sedang dipelajari", 0xFFFFD98E, 1),
    EMERGING("Mulai dikenali", 0xFFA8DCFF, 2),
    CONSISTENT("Sudah cukup konsisten", 0xFF9BE3A8, 3),
}

/** Kunci item progres. */
object ItemKey {
    fun upper(c: Char) = "U:${c.uppercaseChar()}"
    fun lower(c: Char) = "L:${c.uppercaseChar()}"
    fun pair(c: Char) = "P:${c.uppercaseChar()}"
    fun word(w: String) = "W:$w"
    fun syllable(s: String) = "S:$s"
}

/**
 * Statistik satu item. Hanya jawaban percobaan pertama yang dihitung,
 * dan penguasaan membutuhkan jawaban benar di beberapa sesi berbeda.
 */
data class ItemStats(
    val introduced: Boolean = false,
    val attempts: Int = 0,
    val correct: Int = 0,
    /** Hasil terbaru (true = benar), maksimal [RECENT_MAX]. */
    val recent: List<Boolean> = emptyList(),
    /** Kunci sesi berbeda tempat anak menjawab benar (maksimal [SESSIONS_MAX]). */
    val correctSessions: List<String> = emptyList(),
    /** Berapa kali anak memilih/mengulang materi ini (indikator materi yang disukai). */
    val plays: Int = 0,
) {
    val mastery: Mastery get() = computeMastery(this)

    fun recordAttempt(isCorrect: Boolean, sessionKey: String): ItemStats {
        val newRecent = (recent + isCorrect).takeLast(RECENT_MAX)
        val newSessions = if (isCorrect && sessionKey !in correctSessions) {
            (correctSessions + sessionKey).takeLast(SESSIONS_MAX)
        } else correctSessions
        return copy(
            introduced = true,
            attempts = attempts + 1,
            correct = correct + if (isCorrect) 1 else 0,
            recent = newRecent,
            correctSessions = newSessions,
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("i", introduced); put("a", attempts); put("c", correct); put("p", plays)
        put("r", recent.joinToString("") { if (it) "1" else "0" })
        put("s", JSONArray(correctSessions))
    }

    companion object {
        const val RECENT_MAX = 6
        const val SESSIONS_MAX = 6

        fun fromJson(o: JSONObject): ItemStats {
            val sArr = o.optJSONArray("s") ?: JSONArray()
            return ItemStats(
                introduced = o.optBoolean("i"),
                attempts = o.optInt("a"),
                correct = o.optInt("c"),
                recent = o.optString("r").map { it == '1' },
                correctSessions = (0 until sArr.length()).map { sArr.getString(it) },
                plays = o.optInt("p"),
            )
        }

        /**
         * Aturan penguasaan (tidak pernah dari satu jawaban saja):
         * - Belum dikenalkan: belum pernah dilihat/dimainkan.
         * - Mulai dikenali: ≥2 jawaban benar pada ≥2 sesi berbeda.
         * - Sudah cukup konsisten: ≥5 jawaban benar, pada ≥3 sesi berbeda,
         *   dan ≥80% benar dari 5 jawaban terakhir.
         * - Selain itu: Sedang dipelajari.
         */
        fun computeMastery(s: ItemStats): Mastery {
            if (!s.introduced && s.attempts == 0) return Mastery.NOT_INTRODUCED
            val sessions = s.correctSessions.size
            val last5 = s.recent.takeLast(5)
            val recentRate = if (last5.isEmpty()) 0.0 else last5.count { it }.toDouble() / last5.size
            return when {
                s.correct >= 5 && sessions >= 3 && last5.size >= 5 && recentRate >= 0.8 -> Mastery.CONSISTENT
                s.correct >= 2 && sessions >= 2 && recentRate >= 0.5 -> Mastery.EMERGING
                else -> Mastery.LEARNING
            }
        }
    }
}

data class Progress(
    val items: Map<String, ItemStats> = emptyMap(),
    val gamesCompleted: Map<GameType, Int> = emptyMap(),
    val stickers: Int = 0,
    val sessionsPlayed: Int = 0,
    val lastSessionKey: String = "",
) {
    fun stats(key: String): ItemStats = items[key] ?: ItemStats()
    fun mastery(key: String): Mastery = stats(key).mastery

    fun update(key: String, f: (ItemStats) -> ItemStats): Progress =
        copy(items = items + (key to f(stats(key))))

    fun toJson(): String = JSONObject().apply {
        put("items", JSONObject().apply { items.forEach { (k, v) -> put(k, v.toJson()) } })
        put("games", JSONObject().apply { gamesCompleted.forEach { (k, v) -> put(k.name, v) } })
        put("stickers", stickers)
        put("sessions", sessionsPlayed)
        put("lastSession", lastSessionKey)
    }.toString()

    companion object {
        fun fromJson(json: String?): Progress {
            if (json.isNullOrBlank()) return Progress()
            return try {
                val o = JSONObject(json)
                val itemsObj = o.optJSONObject("items") ?: JSONObject()
                val items = itemsObj.keys().asSequence().associateWith { ItemStats.fromJson(itemsObj.getJSONObject(it)) }
                val gamesObj = o.optJSONObject("games") ?: JSONObject()
                val games = gamesObj.keys().asSequence().mapNotNull { k ->
                    GameType.entries.firstOrNull { it.name == k }?.let { it to gamesObj.getInt(k) }
                }.toMap()
                Progress(
                    items = items,
                    gamesCompleted = games,
                    stickers = o.optInt("stickers"),
                    sessionsPlayed = o.optInt("sessions"),
                    lastSessionKey = o.optString("lastSession"),
                )
            } catch (e: Exception) {
                Progress()
            }
        }
    }
}

enum class MaterialChoice(val label: String) {
    FOLLOW_STAGE("Ikuti tahap belajar"),
    ALL("Semua huruf A–Z"),
    CUSTOM("Pilih huruf sendiri"),
}

data class Settings(
    val letterMode: LetterMode = LetterMode.UPPER,
    val voiceOn: Boolean = true,
    val sfxOn: Boolean = true,
    val musicOn: Boolean = true,
    val speechRate: Float = 0.8f,
    /** 0 = tanpa batas. */
    val sessionMinutes: Int = 5,
    val stage: Int = 1,
    val stage4Unlocked: Boolean = false,
    val materialChoice: MaterialChoice = MaterialChoice.FOLLOW_STAGE,
    val customLetters: Set<Char> = setOf('A', 'I', 'U', 'E', 'O'),
    val remindersOn: Boolean = true,
    /** Balon Huruf: mikrofon hanya aktif setelah tombol mikrofon diketuk (bukan mendengar terus). */
    val tapToTalk: Boolean = false,
) {
    /** Huruf yang sedang aktif untuk belajar & bermain. */
    fun activeLetters(): List<Char> = when (materialChoice) {
        MaterialChoice.FOLLOW_STAGE -> Curriculum.lettersUpToStage(stage)
        MaterialChoice.ALL -> Curriculum.letters.map { it.upper }
        MaterialChoice.CUSTOM -> Curriculum.letters.map { it.upper }.filter { it in customLetters }
            .ifEmpty { Curriculum.lettersUpToStage(1) }
    }

    fun activeWords(): List<String> =
        Curriculum.wordsUpToStage(stage.coerceAtLeast(3)).ifEmpty { Curriculum.words.map { it.word } }

    fun activeSyllables(): List<String> = Curriculum.syllablesUpToStage(4)

    fun availableGames(): List<GameType> = GameType.entries.filter {
        when (it) {
            GameType.SYLLABLE -> stage4Unlocked
            else -> it.minStage <= stage
        }
    }
}

/** Kunci sesi: tanggal + bagian hari (pagi/siang/malam) — dipakai untuk "kesempatan berbeda". */
fun sessionKeyFor(year: Int, month: Int, day: Int, hour: Int): String {
    val part = when (hour) {
        in 0..10 -> "pagi"
        in 11..16 -> "siang"
        else -> "malam"
    }
    return "%04d%02d%02d-%s".format(year, month, day, part)
}
