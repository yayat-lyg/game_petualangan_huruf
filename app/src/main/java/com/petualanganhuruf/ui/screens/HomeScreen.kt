package com.petualanganhuruf.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.Screen
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.Mascot
import com.petualanganhuruf.ui.components.MascotMood
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.SpeechBubble
import com.petualanganhuruf.ui.components.bouncyClick
import com.petualanganhuruf.ui.theme.Andika
import com.petualanganhuruf.ui.theme.Palette
import java.util.Calendar

private var greetedThisRun = false

@Composable
fun HomeScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    var mood by remember { mutableStateOf(MascotMood.IDLE) }
    LaunchedEffect(mood) {
        if (mood == MascotMood.HAPPY) { delay(1600); mood = MascotMood.IDLE }
    }

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val (greet, minutes) = when (hour) {
        in 4..10 -> "Selamat pagi!" to 3
        in 11..14 -> "Selamat siang!" to 3
        in 15..17 -> "Selamat sore!" to 3
        else -> "Selamat malam!" to 5
    }
    val bubble = if (settings.remindersOn) "$greet Yuk main $minutes menit, ya!" else "Halo! Aku Kiko."

    LaunchedEffect(Unit) {
        if (!greetedThisRun) {
            greetedThisRun = true
            vm.speakList(Phrases.HELLO)
        }
    }

    ScreenFrame(background = Palette.skyGradient, title = null, onBack = null) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > maxHeight && maxWidth > 600.dp
            if (wide) {
                Row(
                    Modifier.fillMaxSize().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(
                        Modifier.weight(0.9f).fillMaxSize().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        TitleBlock()
                        MascotRow(mood, bubble) { mood = MascotMood.HAPPY; vm.sfx(Sfx.POP); vm.speakList(Phrases.HELLO_TAP) }
                    }
                    Column(
                        Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        ModeCards(settings.letterMode, compact = true) { m -> vm.updateSettings { it.copy(letterMode = m) }; vm.sfx(Sfx.POP); vm.speakList(Phrases.mode(m)) }
                        MenuButtons(vm, compact = true)
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        TitleBlock()
                        MascotRow(mood, bubble) { mood = MascotMood.HAPPY; vm.sfx(Sfx.POP); vm.speakList(Phrases.HELLO_TAP) }
                        ModeCards(settings.letterMode) { m -> vm.updateSettings { it.copy(letterMode = m) }; vm.sfx(Sfx.POP); vm.speakList(Phrases.mode(m)) }
                        Spacer(Modifier.height(4.dp))
                        MenuButtons(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun TitleBlock() {
    val inf = rememberInfiniteTransition(label = "title")
    val wob by inf.animateFloat(-1.5f, 1.5f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "w")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.rotate(wob)) {
            "PETUALANGAN".forEachIndexed { i, c ->
                Text(
                    c.toString(),
                    fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 34.sp,
                    color = Palette.letterColors[i % Palette.letterColors.size],
                )
            }
        }
        Row(Modifier.rotate(-wob)) {
            "HURUF".forEachIndexed { i, c ->
                Text(
                    c.toString(),
                    fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 46.sp,
                    color = Palette.letterColors[(i + 3) % Palette.letterColors.size],
                )
            }
        }
        Text(
            "Ayo bermain dan mengenal huruf!",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp),
            color = Palette.InkSoft,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MascotRow(mood: MascotMood, bubble: String, onTap: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Mascot(mood, Modifier.bouncyClick(onClick = onTap), size = 110.dp)
        SpeechBubble(bubble, Modifier.weight(1f, fill = false), fontSize = 18)
    }
}

@Composable
private fun ModeCards(selected: LetterMode, compact: Boolean = false, onSelect: (LetterMode) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LetterMode.entries.forEach { m ->
            val sel = m == selected
            val color = when (m) {
                LetterMode.UPPER -> Palette.Pink
                LetterMode.LOWER -> Palette.Blue
                LetterMode.COMBINED -> Palette.Mint
            }
            val sample = when (m) {
                LetterMode.UPPER -> "A"
                LetterMode.LOWER -> "a"
                LetterMode.COMBINED -> "Aa"
            }
            Column(
                Modifier
                    .weight(1f)
                    .bouncyClick { onSelect(m) }
                    .shadow(if (sel) 10.dp else 3.dp, RoundedCornerShape(26.dp))
                    .background(color, RoundedCornerShape(26.dp))
                    .border(if (sel) 6.dp else 3.dp, if (sel) Palette.Ink else Color.White, RoundedCornerShape(26.dp))
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.fillMaxWidth(0.8f).aspectRatio(if (compact) 2.4f else 1.3f).background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(sample, fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = if (compact) 30.sp else 52.sp, color = Palette.Ink)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    m.title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = Palette.Ink, textAlign = TextAlign.Center, maxLines = 2, minLines = 2,
                )
                if (!compact) Text(m.subtitle, fontSize = 13.sp, color = Palette.InkSoft, textAlign = TextAlign.Center)
                Text("✔", fontSize = 20.sp, color = Palette.Ink, modifier = Modifier.alpha(if (sel) 1f else 0f))
            }
        }
    }
}

@Composable
private fun MenuButtons(vm: AppViewModel, compact: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton("Belajar Huruf", Palette.Lemon, Modifier.weight(1f), emoji = "📖", minHeight = if (compact) 60.dp else 96.dp, fontSize = 22) {
                vm.navigate(Screen.Learn)
            }
            BigButton("Bermain", Palette.Orange, Modifier.weight(1f), emoji = "🎮", minHeight = if (compact) 60.dp else 96.dp, fontSize = 22) {
                vm.navigate(Screen.PlayMenu)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton("Buku Kata", Palette.Lilac, Modifier.weight(1f), emoji = "📚", fontSize = 20, minHeight = if (compact) 56.dp else 72.dp) {
                vm.navigate(Screen.WordBook)
            }
            BigButton("Progres Belajar", Palette.Mint, Modifier.weight(1f), emoji = "⭐", fontSize = 20, minHeight = if (compact) 56.dp else 72.dp) {
                vm.navigate(Screen.ChildProgress)
            }
        }
        BigButton(
            "Pengaturan Orang Tua", Color.White, Modifier.fillMaxWidth(),
            emoji = "🔒", fontSize = 18, minHeight = if (compact) 46.dp else 64.dp, textColor = Palette.InkSoft,
        ) { vm.navigate(Screen.ParentGate) }
    }
}
