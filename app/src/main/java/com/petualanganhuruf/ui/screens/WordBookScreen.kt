package com.petualanganhuruf.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.ItemKey
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.PictureView
import com.petualanganhuruf.ui.components.RoundButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.bouncyClick
import com.petualanganhuruf.ui.theme.Andika
import com.petualanganhuruf.ui.theme.Palette

@Composable
fun WordBookScreen(vm: AppViewModel) {
    val settings by vm.settings.collectAsState()
    val showSyllables = settings.stage4Unlocked
    var tab by rememberSaveable { mutableStateOf(0) }
    val words = Curriculum.words
    var selected by rememberSaveable { mutableStateOf(words.first().word) }
    var selectedSyl by rememberSaveable { mutableStateOf("MA") }

    fun sayWord(w: String) {
        vm.speakList(Phrases.word(w))
        vm.markIntroduced(ItemKey.word(w))
    }

    fun saySyllable(s: String) {
        vm.speakList(Phrases.syllable(s))
        vm.markIntroduced(ItemKey.syllable(s))
    }

    LaunchedEffect(Unit) { vm.speakList(Phrases.WORD_BOOK) }

    ScreenFrame(
        background = Palette.lilacGradient,
        title = "Buku Kata",
        onBack = vm::back,
        action = { RoundButton("🏠", Palette.White, size = 64.dp, onClick = vm::home) },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(130.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showSyllables) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("Kata", if (tab == 0) Palette.Lemon else Color.White, Modifier.weight(1f), emoji = "📚", fontSize = 20, minHeight = 64.dp) { tab = 0 }
                        BigButton("Suku Kata", if (tab == 1) Palette.Lemon else Color.White, Modifier.weight(1f), emoji = "🎵", fontSize = 20, minHeight = 64.dp) { tab = 1 }
                    }
                }
            }
            if (tab == 0 || !showSyllables) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val w = Curriculum.word(selected)
                    WordDetail(w.word, w.picture) { sayWord(w.word) }
                }
                items(words, key = { it.word }) { w ->
                    val sel = w.word == selected
                    Column(
                        Modifier
                            .bouncyClick {
                                vm.sfx(Sfx.POP)
                                selected = w.word
                                sayWord(w.word)
                            }
                            .shadow(4.dp, RoundedCornerShape(24.dp))
                            .background(Color.White, RoundedCornerShape(24.dp))
                            .border(if (sel) 6.dp else 3.dp, if (sel) Palette.LilacDeep else Palette.Lilac, RoundedCornerShape(24.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PictureView(w.picture, size = 80.dp)
                        Text(w.word, fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = Palette.Ink)
                    }
                }
            } else {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SyllableDetail(selectedSyl) { saySyllable(selectedSyl) }
                }
                items(Curriculum.syllablesUpToStage(4), key = { it }) { s ->
                    val sel = s == selectedSyl
                    Box(
                        Modifier
                            .height(84.dp)
                            .bouncyClick {
                                vm.sfx(Sfx.POP)
                                selectedSyl = s
                                saySyllable(s)
                            }
                            .shadow(4.dp, RoundedCornerShape(24.dp))
                            .background(Color.White, RoundedCornerShape(24.dp))
                            .border(if (sel) 6.dp else 3.dp, if (sel) Palette.LilacDeep else Palette.Lilac, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(s, fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 38.sp, color = Palette.letterColor(s[0]))
                    }
                }
            }
        }
    }
}

@Composable
private fun WordDetail(word: String, picture: com.petualanganhuruf.data.Picture, onSpeak: () -> Unit) {
    val syl = Curriculum.syllabify(word)
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(32.dp))
            .background(Color.White, RoundedCornerShape(32.dp))
            .border(5.dp, Palette.Lilac, RoundedCornerShape(32.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PictureView(picture, size = 84.dp)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row {
                word.forEachIndexed { i, ch ->
                    Text(
                        ch.toString(), fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 38.sp,
                        color = Palette.letterColors[i % Palette.letterColors.size],
                    )
                }
            }
            Text(syl.joinToString(" – "), fontFamily = Andika, fontSize = 18.sp, color = Palette.InkSoft, textAlign = TextAlign.Center)
        }
        RoundButton("🔊", Palette.Blue, size = 64.dp, pulse = true, onClick = onSpeak)
    }
}

@Composable
private fun SyllableDetail(s: String, onSpeak: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(32.dp))
            .background(Color.White, RoundedCornerShape(32.dp))
            .border(5.dp, Palette.Lilac, RoundedCornerShape(32.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(s[0].toString(), fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 64.sp, color = Palette.letterColor(s[0]))
            Text(" + ", fontSize = 30.sp, color = Palette.InkSoft)
            Text(s[1].toString(), fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 64.sp, color = Palette.letterColor(s[1]))
            Text(" = ", fontSize = 30.sp, color = Palette.InkSoft)
            Text(s, fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 64.sp, color = Palette.Ink)
        }
        RoundButton("🔊", Palette.Blue, size = 72.dp, pulse = true, onClick = onSpeak)
    }
}
