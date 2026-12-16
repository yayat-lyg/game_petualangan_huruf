package com.petualanganhuruf.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class PickOutcome { IGNORED, WRONG_FIRST, WRONG_AGAIN, CORRECT_FIRST_TRY, CORRECT_AFTER_MISS }

/**
 * Status satu ronde permainan. Satu objek stabil per ronde, sehingga lambda di UI
 * tidak pernah membawa state soal sebelumnya (penyebab bug "soal kedua macet").
 */
class GameSession(val questions: List<Question>) {
    var index by mutableIntStateOf(0)
        private set
    var wrong by mutableStateOf(setOf<Int>())
        private set
    var solved by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var lastWrong by mutableIntStateOf(-1)
        private set

    val current: Question get() = questions[index]

    fun pick(i: Int): PickOutcome {
        if (finished || solved || i in wrong || i !in current.options.indices) return PickOutcome.IGNORED
        val firstTry = wrong.isEmpty()
        return if (i == current.correctIndex) {
            solved = true
            if (firstTry) PickOutcome.CORRECT_FIRST_TRY else PickOutcome.CORRECT_AFTER_MISS
        } else {
            wrong = wrong + i
            lastWrong = i
            if (firstTry) PickOutcome.WRONG_FIRST else PickOutcome.WRONG_AGAIN
        }
    }

    /** Lanjut ke soal berikutnya. Mengembalikan true bila ronde selesai. */
    fun advance(): Boolean {
        if (finished) return true
        if (index + 1 >= questions.size) {
            finished = true
            return true
        }
        index++
        wrong = emptySet()
        solved = false
        lastWrong = -1
        return false
    }
}
