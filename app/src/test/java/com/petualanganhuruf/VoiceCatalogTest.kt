package com.petualanganhuruf

import com.petualanganhuruf.audio.PhraseKey
import com.petualanganhuruf.game.Phrases
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VoiceCatalogTest {

    /** Menulis daftar kalimat untuk tools/gen_voice.py. */
    @Test fun writeCatalog() {
        val all = Phrases.all()
        assertTrue("terlalu sedikit kalimat: ${all.size}", all.size > 100)
        val f = File("../tools/phrases.txt")
        f.parentFile.mkdirs()
        f.writeText(all.joinToString("\n") + "\n")
    }

    @Test fun catalogCoversOtherRandomSeeds() {
        val all = Phrases.all()
        val extra = Phrases.questionPhrases(seed = 12345, perCombo = 400) + Phrases.questionPhrases(seed = 777, perCombo = 400)
        val missing = extra.map { it.trim() }.filter { it !in all }
        assertTrue("kalimat belum ada di katalog: $missing", missing.isEmpty())
    }

    @Test fun everyPhraseHasRecording() {
        val dir = File("src/main/assets/voice")
        val missing = Phrases.all().filter { !File(dir, PhraseKey.of(it) + ".mp3").exists() }
        assertTrue("${missing.size} kalimat belum direkam, contoh: ${missing.take(5)}", missing.isEmpty())
    }
}
