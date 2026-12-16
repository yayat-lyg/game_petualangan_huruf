package com.petualanganhuruf.data

/** Ringkasan progres untuk dashboard orang tua. Murni (tanpa Android) agar mudah diuji. */
object Insights {

    fun letterMastery(p: Progress, c: Char): Mastery =
        maxOf(p.mastery(ItemKey.upper(c)), p.mastery(ItemKey.lower(c)))

    fun letterAttempts(p: Progress, c: Char): Int =
        p.stats(ItemKey.upper(c)).attempts + p.stats(ItemKey.lower(c)).attempts

    /** Huruf yang sudah dicoba beberapa kali tetapi belum stabil. */
    fun needsRepeat(p: Progress, letters: List<Char>): List<Char> =
        letters.filter { letterMastery(p, it) == Mastery.LEARNING && letterAttempts(p, it) >= 2 }

    fun pairsRecognized(p: Progress, letters: List<Char>): List<Char> =
        letters.filter { p.mastery(ItemKey.pair(it)) >= Mastery.EMERGING }

    fun countByMastery(p: Progress, letters: List<Char>): Map<Mastery, Int> {
        val m = letters.groupingBy { letterMastery(p, it) }.eachCount()
        return Mastery.entries.associateWith { m[it] ?: 0 }
    }

    /** Huruf yang paling sering dibuka/diulang anak. */
    fun favoriteLetters(p: Progress, n: Int = 3): List<Char> =
        Curriculum.letters.map { it.upper }
            .map { c -> c to (p.stats(ItemKey.upper(c)).plays + p.stats(ItemKey.lower(c)).plays) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(n).map { it.first }

    fun favoriteGames(p: Progress, n: Int = 3): List<GameType> =
        p.gamesCompleted.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(n).map { it.key }

    /** Saran latihan berikutnya. Tidak pernah menyimpulkan anak "sudah bisa membaca". */
    fun recommendations(p: Progress, s: Settings): List<String> {
        val out = mutableListOf<String>()
        val active = s.activeLetters()
        val anyData = active.any { letterAttempts(p, it) > 0 || p.stats(ItemKey.upper(it)).introduced || p.stats(ItemKey.lower(it)).introduced }
        if (!anyData) {
            out += "Mulai dengan \"Belajar Huruf\": kenalkan satu huruf demi satu huruf sambil mendengarkan suaranya."
            out += "Cukup 3 menit per sesi. Berhenti kapan saja jika anak lelah atau tidak tertarik."
            return out
        }
        val repeat = needsRepeat(p, active)
        if (repeat.isNotEmpty()) {
            out += "Ulangi huruf ${repeat.take(5).joinToString(", ")} dengan permainan \"Cari Huruf\" atau \"Dengarkan & Pilih\"."
        }
        val notYet = active.filter { letterMastery(p, it) == Mastery.NOT_INTRODUCED }
        if (notYet.isNotEmpty()) {
            out += "Kenalkan huruf ${notYet.take(5).joinToString(", ")} lewat \"Belajar Huruf\"."
        }
        val counts = countByMastery(p, active)
        val steady = (counts[Mastery.EMERGING] ?: 0) + (counts[Mastery.CONSISTENT] ?: 0)
        if (steady >= active.size && active.isNotEmpty() && s.stage < Curriculum.stages.size) {
            val next = Curriculum.stage(s.stage + 1)
            out += "Anak tampak mulai mengenali semua huruf pada tahap ini. Jika anak nyaman dan tertarik, Anda bisa mencoba Tahap ${next.number} (${next.title}) di tab Pengaturan. Tidak perlu terburu-buru."
        } else if (repeat.isEmpty() && notYet.isEmpty()) {
            out += "Terus ulangi permainan favorit anak agar pengenalan huruf makin mantap."
        }
        if (s.stage >= 3) {
            out += "Mengenali gambar kata belum berarti anak sudah bisa membaca. Bacakan kata bersama-sama dan tunjuk hurufnya."
        }
        if (s.letterMode == LetterMode.UPPER && counts[Mastery.CONSISTENT]!! >= 3) {
            out += "Coba mode \"Huruf Gabungan\" untuk mengenalkan pasangan huruf besar dan kecil."
        }
        return out
    }

    fun label(key: String): String = when {
        key.startsWith("U:") -> "Huruf ${key.substring(2)}"
        key.startsWith("L:") -> "Huruf ${key.substring(2).lowercase()}"
        key.startsWith("P:") -> "Pasangan ${key.substring(2)}–${key.substring(2).lowercase()}"
        key.startsWith("W:") -> "Kata ${key.substring(2)}"
        key.startsWith("S:") -> "Suku kata ${key.substring(2)}"
        else -> key
    }
}
