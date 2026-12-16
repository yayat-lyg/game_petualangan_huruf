package com.petualanganhuruf.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.Insights
import com.petualanganhuruf.data.Mastery
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.components.Mascot
import com.petualanganhuruf.ui.components.MascotMood
import com.petualanganhuruf.ui.components.RoundButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.SpeechBubble
import com.petualanganhuruf.ui.components.StarIcon
import com.petualanganhuruf.ui.theme.Andika
import com.petualanganhuruf.ui.theme.Palette

private val stickerEmojis = listOf("🌟", "🦋", "🐞", "🌈", "🍓", "🐳", "🎈", "🐥", "🌻", "🚀", "🍭", "🦄")

/** Progres untuk anak: hanya bintang dan stiker. Tidak ada nilai, peringkat, atau hukuman. */
@Composable
fun ChildProgressScreen(vm: AppViewModel) {
    val progress by vm.progress.collectAsState()
    val stickers = progress.stickers

    LaunchedEffect(Unit) {
        vm.speakList(if (stickers > 0) Phrases.PROGRESS_HAS else Phrases.PROGRESS_NONE)
    }

    ScreenFrame(
        background = Palette.skyGradient,
        title = "Progres Belajar",
        onBack = vm::back,
        action = { RoundButton("🏠", Palette.White, size = 64.dp, onClick = vm::home) },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(76.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Mascot(MascotMood.HAPPY, size = 100.dp)
                        SpeechBubble(
                            if (stickers > 0) "Kamu punya $stickers stiker!" else "Ayo main, kumpulkan stiker!",
                            Modifier.weight(1f, fill = false), fontSize = 20,
                        )
                    }
                    if (stickers > 0) {
                        Text(
                            (0 until minOf(stickers, 24)).joinToString(" ") { stickerEmojis[it % stickerEmojis.size] },
                            fontSize = 30.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Text(
                        "Makin banyak bintang, makin jago! ⭐",
                        style = MaterialTheme.typography.titleMedium, color = Palette.InkSoft,
                        modifier = Modifier.padding(top = 10.dp), textAlign = TextAlign.Center,
                    )
                }
            }
            items(Curriculum.letters, key = { it.upper }) { info ->
                val m = Insights.letterMastery(progress, info.upper)
                val shape = RoundedCornerShape(22.dp)
                Column(
                    Modifier
                        .background(Color(m.color), shape)
                        .border(3.dp, Color.White, shape)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "${info.upper}${info.lower}",
                        fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Palette.Ink,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(3) { StarIcon(it < m.stars, size = 16.dp) }
                    }
                }
            }
        }
    }
}
