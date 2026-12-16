package com.petualanganhuruf

import android.media.MediaPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.petualanganhuruf.audio.PhraseKey
import com.petualanganhuruf.audio.Speaker
import com.petualanganhuruf.game.Phrases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceClipsTest {
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun everyPhraseHasBundledClipOnDevice() {
        val names = ctx.assets.list(Speaker.CLIP_DIR)!!.toSet()
        val missing = Phrases.all().filter { PhraseKey.of(it) + ".mp3" !in names }
        assertTrue("belum ada rekaman: ${missing.take(5)}", missing.isEmpty())
    }

    @Test fun clipsAreDecodableAndHaveDuration() {
        listOf("Hebat! Kamu menemukan huruf a!", "Ayo cari huruf em!", "Halo! Aku Kiko.").forEach { text ->
            val afd = ctx.assets.openFd("${Speaker.CLIP_DIR}/${PhraseKey.of(text)}.mp3")
            val mp = MediaPlayer()
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            mp.prepare()
            assertTrue("durasi nol untuk '$text'", mp.duration > 500)
            mp.release(); afd.close()
        }
    }

    @Test fun speakerSeesClips() {
        val sp = Speaker(ctx)
        assertEquals(Phrases.all().size, sp.clipCount)
        sp.shutdown()
    }
}
