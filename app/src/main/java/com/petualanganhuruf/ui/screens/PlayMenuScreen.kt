package com.petualanganhuruf.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.Screen
import com.petualanganhuruf.ui.components.Mascot
import com.petualanganhuruf.ui.components.MascotMood
import com.petualanganhuruf.ui.components.RoundButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.SpeechBubble
import com.petualanganhuruf.ui.components.StarIcon
import com.petualanganhuruf.ui.components.bouncyClick
import com.petualanganhuruf.ui.theme.Palette

@Composable
fun PlayMenuScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val progress by vm.progress.collectAsState()
    val games = settings.availableGames()

    LaunchedEffect(Unit) { vm.speakList(Phrases.PLAY_MENU) }

    ScreenFrame(
        background = Palette.mintGradient,
        title = "Bermain",
        onBack = vm::back,
        action = { RoundButton("🏠", Palette.White, size = 64.dp, onClick = vm::home) },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    Mascot(MascotMood.IDLE, size = 90.dp)
                    SpeechBubble("Mau main apa? Pilih satu, ya!", fontSize = 18)
                }
            }
            items(games, key = { it.name }) { g ->
                GameCard(g, progress.gamesCompleted[g] ?: 0) {
                    vm.sfx(Sfx.POP)
                    vm.navigate(Screen.Game(g))
                }
            }
        }
    }
}

@Composable
private fun GameCard(g: GameType, done: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .bouncyClick(onClick = onClick)
            .shadow(6.dp, shape)
            .background(Color(g.color), shape)
            .border(4.dp, Color.White, shape)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        com.petualanganhuruf.ui.components.Emoji(g.emoji, 64.dp)
        Text(
            g.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
            color = Palette.Ink, textAlign = TextAlign.Center,
        )
        if (done > 0) {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                StarIcon(true, size = 22.dp)
                Text(" × $done", fontSize = 16.sp, color = Palette.Ink)
            }
        }
    }
}
