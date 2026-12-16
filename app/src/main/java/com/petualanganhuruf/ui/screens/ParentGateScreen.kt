package com.petualanganhuruf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.Screen
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.theme.Palette
import kotlin.random.Random

/**
 * Gerbang orang tua: soal perkalian yang tidak bisa dijawab anak balita.
 * Tidak memakai suara agar tidak menarik perhatian anak.
 */
@Composable
fun ParentGateScreen(vm: AppViewModel) {
    var a by remember { mutableStateOf(Random.nextInt(4, 10)) }
    var b by remember { mutableStateOf(Random.nextInt(4, 10)) }
    var typed by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }

    fun submit() {
        if (typed == (a * b).toString()) {
            vm.replace(Screen.Parent)
        } else {
            failed = true
            typed = ""
            a = Random.nextInt(4, 10)
            b = Random.nextInt(4, 10)
        }
    }

    @Composable
    fun Question() {
        Text("🔒", fontSize = 40.sp)
        Text(
            "Halaman ini khusus orang tua.\nJawab soal berikut untuk masuk:",
            style = MaterialTheme.typography.titleMedium, color = Palette.InkSoft, textAlign = TextAlign.Center,
        )
        Text("$a × $b = ?", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
        Text(
            if (typed.isEmpty()) "…" else typed,
            fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Palette.LilacDeep,
        )
        if (failed) Text("Belum tepat, coba soal baru.", color = Palette.PinkDeep, fontSize = 16.sp)
    }

    @Composable
    fun Keypad(h: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
        Column(modifier.widthIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d ->
                        BigButton(d, Color.White, Modifier.weight(1f), fontSize = 26, minHeight = h) {
                            if (typed.length < 3) typed += d
                            failed = false
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BigButton("⌫", Palette.Pink, Modifier.weight(1f), fontSize = 24, minHeight = h) { typed = typed.dropLast(1) }
                BigButton("0", Color.White, Modifier.weight(1f), fontSize = 26, minHeight = h) {
                    if (typed.length < 3) typed += "0"
                    failed = false
                }
                BigButton("OK", Palette.Mint, Modifier.weight(1f), fontSize = 24, minHeight = h) { submit() }
            }
        }
    }

    ScreenFrame(background = Palette.lilacGradient, title = "Untuk Orang Tua", onBack = vm::back) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val boxH = maxHeight
            if (maxWidth > boxH) {
                Row(
                    Modifier.fillMaxSize().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                    ) { Question() }
                    Keypad(minOf(64.dp, (boxH - 72.dp) / 4), Modifier.weight(1f))
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    Question()
                    Keypad(64.dp)
                }
            }
        }
    }
}
