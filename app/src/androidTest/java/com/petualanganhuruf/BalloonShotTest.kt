package com.petualanganhuruf

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.petualanganhuruf.data.AppRepository
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.Progress
import com.petualanganhuruf.data.Settings
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.Screen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Balon Huruf dalam mode sentuh (mikrofon tidak bisa diuji di instrumentasi): balon naik, bisa dipecahkan, skor naik. */
@RunWith(AndroidJUnit4::class)
class BalloonShotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo by lazy { AppRepository(ctx) }
    private lateinit var savedSettings: Settings
    private lateinit var savedProgress: Progress
    private val dir by lazy { File(ctx.filesDir, "shots").apply { deleteRecursively(); mkdirs() } }

    @Before fun setUp() {
        savedSettings = runBlocking { repo.settings.first() }
        savedProgress = runBlocking { repo.progress.first() }
        runBlocking { repo.saveSettings(savedSettings.copy(voiceOn = false, musicOn = false, sfxOn = false, stage = 1)) }
    }

    @After fun tearDown() = runBlocking {
        repo.saveSettings(savedSettings)
        repo.updateProgress { savedProgress }
        Unit
    }

    private fun shot(name: String) {
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
    }

    @Test fun touchModePopsBalloons() {
        val vm = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.home(); vm.navigate(Screen.Game(GameType.BALLOON)) }
        rule.waitForIdle()
        shot("b_1_intro")
        // Loop frame game tidak pernah "idle": pakai jam virtual Compose.
        rule.mainClock.autoAdvance = false
        rule.onNode(hasText("Main dengan sentuhan")).performClick()
        rule.mainClock.advanceTimeBy(5500)
        shot("b_2_playing")
        // balon yang terlihat dan bisa disentuh: node klik berisi satu huruf
        val letters = ('A'..'Z').map { it.toString() } + ('a'..'z').map { it.toString() }
        var popped = false
        for (l in letters) {
            val n = rule.onAllNodes(hasClickAction() and hasText(l))
            if (n.fetchSemanticsNodes().isNotEmpty()) { n.onFirst().performClick(); popped = true; break }
        }
        check(popped) { "tidak ada balon yang bisa disentuh" }
        rule.mainClock.advanceTimeBy(250)
        shot("b_3_popped")
        rule.onNode(hasText("⭐ 1")).assertExists()
        rule.mainClock.autoAdvance = true
    }
}
