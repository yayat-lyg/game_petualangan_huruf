package com.petualanganhuruf

import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.ItemKey
import com.petualanganhuruf.data.ItemStats
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.data.Mastery
import com.petualanganhuruf.data.MaterialChoice
import com.petualanganhuruf.data.Progress
import com.petualanganhuruf.data.Settings
import com.petualanganhuruf.data.sessionKeyFor
import com.petualanganhuruf.game.GameSession
import com.petualanganhuruf.game.PickOutcome
import com.petualanganhuruf.game.QuestionGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoreLogicTest {

    // ---------- kurikulum ----------

    @Test fun alphabetComplete() {
        assertEquals(26, Curriculum.letters.size)
        assertEquals(('A'..'Z').toList(), Curriculum.letters.map { it.upper })
        Curriculum.letters.forEach { assertTrue(it.word.startsWith(it.upper.toString(), ignoreCase = true)) }
    }

    @Test fun stagesMatchSpec() {
        assertEquals(listOf('A', 'I', 'U', 'E', 'O'), Curriculum.stage(1).letters)
        assertEquals(listOf('M', 'B', 'P', 'S', 'T'), Curriculum.stage(2).letters)
        assertEquals(8, Curriculum.stage(3).words.size)
        assertEquals(12, Curriculum.stage(4).syllables.size)
        assertTrue(Curriculum.stage(4).optional)
        Curriculum.words.forEach { assertTrue(it.word.first() in 'A'..'Z') }
    }

    @Test fun syllabify() {
        assertEquals(listOf("MA", "MA"), Curriculum.syllabify("MAMA"))
        assertEquals(listOf("BO", "LA"), Curriculum.syllabify("BOLA"))
        assertEquals(listOf("BU", "KU"), Curriculum.syllabify("BUKU"))
        assertEquals(listOf("I", "KAN"), Curriculum.syllabify("IKAN"))
        assertEquals(listOf("SA", "PI"), Curriculum.syllabify("SAPI"))
        assertEquals(listOf("OM", "BAK"), Curriculum.syllabify("OMBAK"))
    }

    // ---------- penguasaan ----------

    private val s1 = "20260101-pagi"
    private val s2 = "20260101-malam"
    private val s3 = "20260102-pagi"

    @Test fun singleCorrectAnswerIsNotMastery() {
        val st = ItemStats().recordAttempt(true, s1)
        assertEquals(Mastery.LEARNING, st.mastery)
    }

    @Test fun manyCorrectInSameSessionIsNotMastery() {
        var st = ItemStats()
        repeat(10) { st = st.recordAttempt(true, s1) }
        assertEquals(Mastery.LEARNING, st.mastery)
    }

    @Test fun emergingNeedsTwoSessions() {
        var st = ItemStats().recordAttempt(true, s1).recordAttempt(true, s2)
        assertEquals(Mastery.EMERGING, st.mastery)
    }

    @Test fun consistentNeedsManyAnswersAcrossSessions() {
        var st = ItemStats()
        listOf(s1, s1, s2, s2, s3).forEach { st = st.recordAttempt(true, it) }
        assertEquals(Mastery.CONSISTENT, st.mastery)
    }

    @Test fun recentMistakesLowerStatus() {
        var st = ItemStats()
        listOf(s1, s2, s3, s3, s3).forEach { st = st.recordAttempt(true, it) }
        assertEquals(Mastery.CONSISTENT, st.mastery)
        repeat(3) { st = st.recordAttempt(false, s3) }
        assertNotEquals(Mastery.CONSISTENT, st.mastery)
    }

    @Test fun notIntroducedByDefault() {
        assertEquals(Mastery.NOT_INTRODUCED, Progress().mastery(ItemKey.upper('A')))
        assertEquals(Mastery.LEARNING, ItemStats(introduced = true).mastery)
    }

    // ---------- penyimpanan ----------

    @Test fun progressJsonRoundTrip() {
        var p = Progress(stickers = 3, sessionsPlayed = 4, lastSessionKey = s1)
        p = p.update(ItemKey.upper('A')) { it.recordAttempt(true, s1).recordAttempt(true, s2) }
        p = p.update(ItemKey.pair('B')) { it.copy(introduced = true, plays = 2) }
        p = p.copy(gamesCompleted = mapOf(GameType.FIND_LETTER to 2))
        val back = Progress.fromJson(p.toJson())
        assertEquals(p, back)
        assertEquals(Mastery.EMERGING, back.mastery(ItemKey.upper('A')))
    }

    @Test fun corruptJsonFallsBackToEmpty() {
        assertEquals(Progress(), Progress.fromJson("{not json"))
        assertEquals(Progress(), Progress.fromJson(null))
    }

    @Test fun sessionKeyParts() {
        assertEquals("20260105-pagi", sessionKeyFor(2026, 1, 5, 8))
        assertEquals("20260105-siang", sessionKeyFor(2026, 1, 5, 13))
        assertEquals("20260105-malam", sessionKeyFor(2026, 1, 5, 20))
    }

    // ---------- pengaturan ----------

    @Test fun activeLettersFollowStage() {
        assertEquals(listOf('A', 'I', 'U', 'E', 'O'), Settings(stage = 1).activeLetters().sortedBy { "AIUEO".indexOf(it) })
        assertEquals(10, Settings(stage = 2).activeLetters().size)
        assertEquals(26, Settings(materialChoice = MaterialChoice.ALL).activeLetters().size)
        assertTrue(Settings(materialChoice = MaterialChoice.CUSTOM, customLetters = emptySet()).activeLetters().isNotEmpty())
    }

    @Test fun gamesUnlockByStage() {
        val g1 = Settings(stage = 1).availableGames()
        assertFalse(GameType.WORD_PICTURE in g1)
        assertFalse(GameType.SYLLABLE in g1)
        assertTrue(GameType.WORD_PICTURE in Settings(stage = 3).availableGames())
        assertFalse(GameType.SYLLABLE in Settings(stage = 3).availableGames())
        assertTrue(GameType.SYLLABLE in Settings(stage = 4, stage4Unlocked = true).availableGames())
    }

    // ---------- pembuat soal ----------

    @Test fun questionsAreWellFormedForEveryGameAndMode() {
        val gen = QuestionGenerator(Random(7))
        for (stage in 1..4) for (mode in LetterMode.entries) for (type in GameType.entries.filter { it != GameType.BALLOON }) {
            val s = Settings(stage = stage, stage4Unlocked = true, letterMode = mode)
            repeat(30) {
                val q = gen.next(type, s, Progress())
                assertEquals(3, q.options.size)
                assertEquals("opsi harus unik: ${q.options}", 3, q.options.map { it.text }.toSet().size)
                assertTrue(q.correctIndex in 0..2)
                assertTrue(q.speakPrompt.isNotEmpty())
                assertTrue(q.instruction.isNotBlank() && q.praise.isNotBlank() && q.hint.isNotBlank())
            }
        }
    }

    @Test fun letterGameCorrectOptionMatchesTarget() {
        val gen = QuestionGenerator(Random(3))
        repeat(100) {
            val q = gen.next(GameType.FIND_LETTER, Settings(stage = 2, letterMode = LetterMode.LOWER), Progress())
            assertEquals(q.target, q.options[q.correctIndex].text)
            assertTrue(q.target.single().isLowerCase())
        }
        repeat(100) {
            val q = gen.next(GameType.MATCH_CASE, Settings(stage = 2), Progress())
            assertEquals(q.display.lowercase(), q.options[q.correctIndex].text)
        }
    }

    @Test fun pictureGameUsesWordInitial() {
        val gen = QuestionGenerator(Random(5))
        repeat(100) {
            val q = gen.next(GameType.PICTURE_LETTER, Settings(materialChoice = MaterialChoice.ALL), Progress())
            assertEquals(q.display.first().toString(), q.options[q.correctIndex].text.uppercase())
        }
    }

    @Test fun distractorsAvoidConfusableShapes() {
        val gen = QuestionGenerator(Random(11))
        val all = ('A'..'Z').toList()
        repeat(200) {
            val target = all.random()
            val d = gen.distractorLetters(target, all, lower = true)
            d.forEach { assertFalse(Curriculum.isConfusable(it.lowercaseChar(), target.lowercaseChar())) }
            assertFalse(target in d)
        }
    }

    @Test fun syllableQuestionCorrect() {
        val gen = QuestionGenerator(Random(2))
        repeat(50) {
            val q = gen.next(GameType.SYLLABLE, Settings(stage = 4, stage4Unlocked = true), Progress())
            assertEquals(q.target, q.options[q.correctIndex].text)
            assertEquals(2, q.target.length)
        }
    }

    @Test fun weakItemsAppearMoreOften() {
        val gen = QuestionGenerator(Random(1))
        val s = Settings(stage = 1)
        // A sudah konsisten, I masih dipelajari
        var p = Progress()
        listOf(s1, s1, s2, s2, s3).forEach { x -> p = p.update(ItemKey.upper('A')) { it.recordAttempt(true, x) } }
        p = p.update(ItemKey.upper('I')) { it.recordAttempt(false, s1) }
        var a = 0
        var i = 0
        repeat(2000) {
            when (gen.next(GameType.FIND_LETTER, s, p).target) { "A" -> a++; "I" -> i++ }
        }
        assertTrue("I ($i) harus lebih sering dari A ($a)", i > a)
    }

    @Test fun roundHasNoImmediateRepeat() {
        val gen = QuestionGenerator(Random(9))
        repeat(50) {
            val r = gen.round(GameType.FIND_LETTER, Settings(stage = 1), Progress())
            r.zipWithNext().forEach { (x, y) -> assertNotEquals(x.target, y.target) }
        }
    }

    // ---------- sesi permainan (regresi bug "soal kedua macet") ----------

    private fun session(type: GameType = GameType.FIND_LETTER) =
        GameSession(QuestionGenerator(Random(4)).round(type, Settings(stage = 2), Progress()))

    @Test fun wrongThenCorrectStillAdvances() {
        val s = session()
        repeat(s.questions.size) { n ->
            assertEquals(n, s.index)
            if (n % 2 == 1) {
                val wrong = (0..2).first { it != s.current.correctIndex }
                assertEquals(PickOutcome.WRONG_FIRST, s.pick(wrong))
                assertEquals(PickOutcome.IGNORED, s.pick(wrong))
                assertFalse(s.solved)
            }
            val expected = if (n % 2 == 1) PickOutcome.CORRECT_AFTER_MISS else PickOutcome.CORRECT_FIRST_TRY
            assertEquals(expected, s.pick(s.current.correctIndex))
            assertTrue(s.solved)
            assertEquals(PickOutcome.IGNORED, s.pick(0))
            val done = s.advance()
            assertEquals(n == s.questions.size - 1, done)
        }
        assertTrue(s.finished)
    }

    @Test fun nextQuestionStartsClean() {
        val s = session()
        s.pick((0..2).first { it != s.current.correctIndex })
        s.pick(s.current.correctIndex)
        s.advance()
        assertEquals(1, s.index)
        assertFalse(s.solved)
        assertTrue(s.wrong.isEmpty())
        assertEquals(PickOutcome.CORRECT_FIRST_TRY, s.pick(s.current.correctIndex))
    }

    @Test fun twoMissesThenCorrect() {
        val s = session()
        val wrongs = (0..2).filter { it != s.current.correctIndex }
        assertEquals(PickOutcome.WRONG_FIRST, s.pick(wrongs[0]))
        assertEquals(PickOutcome.WRONG_AGAIN, s.pick(wrongs[1]))
        assertEquals(PickOutcome.CORRECT_AFTER_MISS, s.pick(s.current.correctIndex))
    }
}
