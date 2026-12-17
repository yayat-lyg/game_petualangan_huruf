package com.petualanganhuruf

import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.data.Progress
import com.petualanganhuruf.data.Settings
import com.petualanganhuruf.game.BalloonSession
import com.petualanganhuruf.game.BalloonSpec
import com.petualanganhuruf.game.BalloonWave
import com.petualanganhuruf.game.LetterSpeech
import com.petualanganhuruf.game.QuestionGenerator
import com.petualanganhuruf.game.WaveEvent
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalloonTest {

    @Test fun letterSpellingsDoNotCollide() {
        val seen = HashMap<String, Char>()
        for (c in LetterSpeech.letters()) for (a in LetterSpeech.aliasesOf(c)) {
            val prev = seen.put(a, c)
            assertTrue("ejaan '$a' dipakai huruf $prev dan $c", prev == null)
        }
    }

    @Test fun matchesNamesAndIgnoresOtherWords() {
        assertTrue(LetterSpeech.matches(listOf("A"), 'A'))
        assertTrue(LetterSpeech.matches(listOf("huruf be"), 'B'))
        assertTrue(LetterSpeech.matches(listOf("ini", "de."), 'D'))
        assertTrue(LetterSpeech.matches(listOf("em"), 'm'))
        assertFalse(LetterSpeech.matches(listOf("bola"), 'B'))
        assertFalse(LetterSpeech.matches(listOf("be"), 'A'))
        assertFalse(LetterSpeech.matches(emptyList(), 'A'))
    }

    @Test fun everyLetterIsRecognizableByItsSpokenName() {
        for (info in com.petualanganhuruf.data.Curriculum.letters) {
            assertTrue("nama '${info.spoken}' untuk ${info.upper}", LetterSpeech.matches(listOf(info.spoken), info.upper))
        }
    }

    private fun spec(c: Char, x: Float, delay: Long) = BalloonSpec(c, false, x, delay, 10_000, 0)

    private fun session() = BalloonSession(
        listOf(
            BalloonWave('B', false, listOf(spec('A', .2f, 0), spec('B', .5f, 1000), spec('C', .8f, 2000))),
            BalloonWave('M', false, listOf(spec('M', .3f, 0), spec('N', .7f, 500))),
        ),
    ).also { it.begin(0) }

    @Test fun balloonsAppearOneByOneAndOnlyVisibleOnesPop() {
        val s = session()
        assertEquals(listOf(0), s.visibleIndices(500))
        assertTrue("balon B belum muncul", s.hear(listOf("be"), 500).isEmpty())
        assertEquals(listOf(1), s.hear(listOf("be"), 1500))
        assertEquals(1, s.score)
        assertTrue("tidak bisa meletus dua kali", s.hear(listOf("be"), 1600).isEmpty())
    }

    @Test fun targetHitAdvancesAfterPauseAndDistractorGivesPointButNoAdvance() {
        val s = session()
        assertEquals(listOf(0), s.hear(listOf("a"), 100)) // pengecoh: poin, belum pindah
        assertEquals(WaveEvent.NONE, s.tick(200))
        assertEquals(listOf(1), s.hear(listOf("be"), 1500))
        assertTrue(s.targetHit)
        assertEquals(WaveEvent.NONE, s.tick(1600))
        assertEquals(WaveEvent.HIT, s.tick(1500 + BalloonSession.HIT_PAUSE_MS))
        assertEquals(1, s.waveIndex)
        assertEquals(2, s.score)
        assertFalse(s.targetHit)
    }

    @Test fun missedWaveMovesOnWithoutScoring() {
        val s = session()
        assertEquals(WaveEvent.NONE, s.tick(5000))
        assertEquals(WaveEvent.MISSED, s.tick(12_100 + 1000))
        assertEquals(1, s.waveIndex)
        assertEquals(0, s.score)
    }

    @Test fun roundFinishesAfterLastWave() {
        val s = session()
        s.hear(listOf("be"), 1500); s.tick(3000)
        val t0 = s.waveStartMs
        s.hear(listOf("em"), t0 + 100)
        assertEquals(WaveEvent.FINISHED, s.tick(t0 + 100 + BalloonSession.HIT_PAUSE_MS))
        assertTrue(s.finished)
        assertTrue(s.hear(listOf("en"), t0 + 2000).isEmpty())
    }

    @Test fun generatedWavesAreWellFormed() {
        val gen = QuestionGenerator(Random(3))
        for (stage in 1..4) for (mode in LetterMode.entries) {
            val st = Settings(stage = stage, stage4Unlocked = true, letterMode = mode)
            gen.balloonWaves(st, Progress()).forEach { w ->
                assertTrue(w.balloons.size in 3..4)
                assertEquals("target tepat satu", 1, w.balloons.count { it.letter == w.target })
                assertEquals(w.balloons.size, w.balloons.map { it.letter }.distinct().size)
                assertEquals(w.balloons.size, w.balloons.map { it.xFrac }.distinct().size)
                assertTrue(w.balloons.all { it.lower == w.lower })
            }
        }
        assertTrue(GameType.BALLOON in Settings(stage = 1).availableGames())
    }
}
