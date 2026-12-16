package com.petualanganhuruf

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun textOf(n: androidx.compose.ui.semantics.SemanticsNode): String? =
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

    private fun waitText(substr: String, ms: Long = 15000) =
        rule.waitUntil(ms) { rule.onAllNodes(hasText(substr, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun playRound(gameTitle: String, instrPrefix: String, correctOf: (String) -> String) {
        waitText("Bermain")
        rule.onNodeWithText("Bermain").performClick()
        waitText(gameTitle)
        rule.onNodeWithText(gameTitle).performClick()
        for (i in 1..5) {
            waitText(instrPrefix)
            waitText("$i/5")
            val instr = rule.onAllNodes(hasText(instrPrefix, substring = true)).fetchSemanticsNodes()
                .mapNotNull { textOf(it) }.first { it.contains(instrPrefix) }
            val correct = correctOf(instr)
            val clickable = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { textOf(it) }
            if (i % 2 == 0) {
                val wrong = clickable.first { it.length == 1 && it[0].isLetter() && it != correct }
                rule.onNode(hasText(wrong) and hasClickAction()).performClick()
                rule.waitForIdle()
            }
            android.util.Log.e("GFT", "Q$i instr=$instr correct=$correct clickable=$clickable")
            try {
                rule.onNode(hasText(correct) and hasClickAction()).performClick()
            } catch (e: Throwable) {
                rule.onRoot().printToLog("GFT")
                throw e
            }
            // harus muncul tombol Lanjut, lalu maju sendiri ke soal berikutnya / layar selesai
            waitText("Lanjut")
            if (i < 5) waitText("${i + 1}/5", 15000) else waitText("Hebat sekali", 15000)
        }
    }

    @Test fun findLetterFullRound() =
        playRound("Cari Huruf", "Ayo cari huruf ") { it.removePrefix("Ayo cari huruf ").removeSuffix("!") }

    @Test fun matchCaseFullRound() =
        playRound("Cocokkan Huruf", "Mana pasangan huruf ") { it.removePrefix("Mana pasangan huruf ").removeSuffix("?").lowercase() }
}
