package com.petualanganhuruf

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.petualanganhuruf.data.AppRepository
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.LetterMode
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

/** Memotret semua layar ke filesDir/shots (diambil dengan `adb exec-out run-as`). Mengembalikan data pengguna setelahnya. */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo by lazy { AppRepository(ctx) }
    private lateinit var vm: AppViewModel
    private lateinit var savedSettings: Settings
    private lateinit var savedProgress: Progress
    private val dir by lazy { File(ctx.filesDir, "shots").apply { deleteRecursively(); mkdirs() } }

    @Before fun setUp() {
        savedSettings = runBlocking { repo.settings.first() }
        savedProgress = runBlocking { repo.progress.first() }
        vm = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        runBlocking {
            repo.saveSettings(savedSettings.copy(voiceOn = false, musicOn = false, sfxOn = false, stage = 4, stage4Unlocked = true, letterMode = LetterMode.UPPER))
        }
        rule.waitForIdle()
    }

    @After fun tearDown() {
        runBlocking {
            repo.saveSettings(savedSettings)
            repo.updateProgress { savedProgress }
        }
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(700)
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
    }

    private fun go(s: Screen) { rule.runOnUiThread { vm.home(); if (s != Screen.Home) vm.navigate(s) }; rule.waitForIdle() }

    private fun orient(landscape: Boolean) {
        rule.activityRule.scenario.onActivity {
            it.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        Thread.sleep(1200); rule.waitForIdle()
    }

    private fun suite(tag: String) {
        go(Screen.Home); shot("${tag}_01_home")
        go(Screen.Learn); shot("${tag}_02_learn_upper")
        rule.runOnUiThread { vm.updateSettings { it.copy(letterMode = LetterMode.COMBINED) } }; Thread.sleep(500)
        go(Screen.Learn); shot("${tag}_03_learn_combined")
        rule.runOnUiThread { vm.updateSettings { it.copy(letterMode = LetterMode.LOWER) } }; Thread.sleep(500)
        go(Screen.Learn); shot("${tag}_04_learn_lower")
        rule.runOnUiThread { vm.updateSettings { it.copy(letterMode = LetterMode.UPPER) } }
        go(Screen.PlayMenu); shot("${tag}_05_playmenu")
        GameType.entries.forEachIndexed { i, g -> go(Screen.Game(g)); shot("${tag}_1${i}_game_${g.name.lowercase()}") }
        go(Screen.WordBook); shot("${tag}_20_wordbook_words")
        rule.onNode(hasText("Suku Kata", substring = true)).performClick(); shot("${tag}_21_wordbook_syllables")
        go(Screen.ChildProgress); shot("${tag}_22_childprogress")
        go(Screen.ParentGate); shot("${tag}_23_gate")
        go(Screen.Parent); shot("${tag}_24_parent_progres")
        rule.onNode(hasText("Pengaturan")).performClick(); shot("${tag}_25_parent_settings_a")
        rule.onRoot().performTouchInput { swipeUp() }; shot("${tag}_26_parent_settings_b")
        rule.onNode(hasText("Jadwal & Saran")).performClick(); shot("${tag}_27_parent_schedule")
    }

    @Test fun portrait() { orient(false); suite("p") }
    @Test fun landscape() { orient(true); suite("l"); orient(false) }
}
