package com.petualanganhuruf.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.ItemKey
import com.petualanganhuruf.data.LetterInfo
import com.petualanganhuruf.data.LetterMode
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.PictureView
import com.petualanganhuruf.ui.components.RoundButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.StarBurst
import com.petualanganhuruf.ui.components.bouncyClick
import com.petualanganhuruf.ui.theme.Andika
import com.petualanganhuruf.ui.theme.Palette
import com.petualanganhuruf.ui.theme.giantLetterStyle
import kotlin.math.min

private fun learnSpeech(info: LetterInfo, mode: LetterMode): List<String> = Phrases.learn(info, mode)

private fun learnCaption(info: LetterInfo, mode: LetterMode): String = when (mode) {
    LetterMode.UPPER -> "${info.upper} untuk ${info.word}"
    LetterMode.LOWER -> "${info.lower} untuk ${info.word.lowercase()}"
    LetterMode.COMBINED -> "${info.upper} besar dan ${info.lower} kecil"
}

@Composable
fun LearnScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val letters = settings.activeLetters()
    val mode = settings.letterMode

    var rawIndex by rememberSaveable { mutableIntStateOf(0) }
    val index = rawIndex.coerceIn(0, letters.lastIndex)
    val c = letters[index]
    val info = Curriculum.letter(c)
    val speech = learnSpeech(info, mode)

    var tapCount by remember { mutableIntStateOf(0) }
    var burst by remember { mutableIntStateOf(0) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            scale.animateTo(1.2f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
            scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
        }
    }

    LaunchedEffect(c, mode) {
        vm.speakList(speech)
        when (mode) {
            LetterMode.UPPER -> vm.markIntroduced(ItemKey.upper(c))
            LetterMode.LOWER -> vm.markIntroduced(ItemKey.lower(c))
            LetterMode.COMBINED -> vm.markIntroduced(ItemKey.upper(c), ItemKey.lower(c), ItemKey.pair(c))
        }
    }

    val onTapLetter = {
        tapCount++
        burst++
        vm.sfx(Sfx.POP)
        vm.speakList(speech)
    }

    ScreenFrame(
        background = Palette.warmGradient,
        title = mode.title,
        onBack = vm::back,
        action = { RoundButton("🏠", Palette.White, size = 64.dp, onClick = vm::home) },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val boxH = maxHeight
            val wide = maxWidth > boxH
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (wide) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            LetterCard(mode, info, scale.value, Modifier.weight(1f).fillMaxHeight(), onTapLetter)
                            InfoPanel(vm, info, mode, speech, Modifier.weight(1f).fillMaxHeight(), pictureSize = min(boxH.value * 0.5f, 200f))
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LetterCard(mode, info, scale.value, Modifier.weight(1.3f).fillMaxWidth(), onTapLetter)
                            InfoPanel(vm, info, mode, speech, Modifier.weight(1f).fillMaxWidth(), pictureSize = min(boxH.value * 0.22f, 170f))
                        }
                    }
                    StarBurst(burst, Modifier.fillMaxSize())
                }
                Spacer(Modifier.padding(top = 6.dp))
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BigButton("◀ Sebelumnya", Palette.Lemon, Modifier.weight(1f), fontSize = 15) {
                        vm.sfx(Sfx.TAP)
                        rawIndex = (index - 1 + letters.size) % letters.size
                    }
                    Text(
                        "${index + 1} / ${letters.size}",
                        fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Palette.InkSoft,
                    )
                    BigButton("Berikutnya ▶", Palette.Mint, Modifier.weight(1f), fontSize = 15) {
                        vm.sfx(Sfx.TAP)
                        rawIndex = (index + 1) % letters.size
                    }
                }
            }
        }
    }
}

@Composable
private fun LetterCard(mode: LetterMode, info: LetterInfo, scale: Float, modifier: Modifier, onTap: () -> Unit) {
    val shape = RoundedCornerShape(40.dp)
    val color = Palette.letterColor(info.upper)
    Box(
        modifier
            .bouncyClick(onClick = onTap)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(8.dp, shape)
            .background(Color.White, shape)
            .border(6.dp, color.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (mode) {
                LetterMode.UPPER, LetterMode.LOWER -> {
                    val size = min(maxWidth.value * 0.8f, maxHeight.value * 0.72f)
                    Text(
                        if (mode == LetterMode.UPPER) info.upper.toString() else info.lower.toString(),
                        style = giant(size, color),
                    )
                }
                LetterMode.COMBINED -> {
                    val size = min(maxWidth.value * 0.4f, maxHeight.value * 0.75f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text(info.upper.toString(), style = giant(size, color))
                        com.petualanganhuruf.ui.components.Emoji("💞", (size * 0.3f).dp, Modifier.padding(horizontal = 4.dp))
                        Text(info.lower.toString(), style = giant(size, color))
                    }
                }
            }
        }
    }
}

private fun giant(size: Float, color: Color) = giantLetterStyle(size, color)

@Composable
private fun InfoPanel(
    vm: AppViewModel,
    info: LetterInfo,
    mode: LetterMode,
    speech: List<String>,
    modifier: Modifier,
    pictureSize: Float,
) {
    BoxWithConstraints(modifier) {
    val avail = maxHeight.value - 76f - 40f - 24f
    val pic = min(pictureSize, avail).coerceAtLeast(64f)
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        PictureView(info.picture, Modifier.bouncyClick { vm.sfx(Sfx.POP); vm.speakList(Phrases.wordOnly(info.word)) }, size = pic.dp)
        Text(
            learnCaption(info, mode),
            fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 30.sp,
            color = Palette.Ink, textAlign = TextAlign.Center,
        )
        RoundButton("🔊", Palette.Blue, size = 76.dp, pulse = true, contentDescription = "Ulangi suara") {
            vm.speakList(speech)
        }
    }
    }
}
