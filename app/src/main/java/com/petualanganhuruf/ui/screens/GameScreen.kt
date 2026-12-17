package com.petualanganhuruf.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.game.GameSession
import com.petualanganhuruf.game.Option
import com.petualanganhuruf.game.PickOutcome
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.game.PromptKind
import com.petualanganhuruf.game.Question
import com.petualanganhuruf.game.QuestionGenerator
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.Mascot
import com.petualanganhuruf.ui.components.MascotMood
import com.petualanganhuruf.ui.components.PictureView
import com.petualanganhuruf.ui.components.Pill
import com.petualanganhuruf.ui.components.RoundButton
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.SpeechBubble
import com.petualanganhuruf.ui.components.StarBurst
import com.petualanganhuruf.ui.components.StarIcon
import com.petualanganhuruf.ui.components.bouncyClick
import com.petualanganhuruf.ui.components.rememberShake
import com.petualanganhuruf.ui.components.shakeX
import com.petualanganhuruf.ui.theme.Andika
import com.petualanganhuruf.ui.theme.Palette
import com.petualanganhuruf.ui.theme.giantLetterStyle
import kotlinx.coroutines.delay
import kotlin.math.min

private val AUTO_ADVANCE_MS = 3600L

@Composable
fun GameScreen(vm: AppViewModel, type: GameType) {
    val generator = remember { QuestionGenerator() }
    var roundId by remember { mutableIntStateOf(0) }
    val session = remember(roundId) { GameSession(generator.round(type, vm.settings.value, vm.progress.value)) }
    var burst by remember { mutableIntStateOf(0) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val shake = rememberShake(shakeTrigger)

    val index = session.index
    val q = session.current

    LaunchedEffect(session, index) {
        if (!session.finished) vm.speakList(q.speakPrompt)
    }

    fun next() {
        if (session.advance()) {
            burst++
            vm.completeGame(type)
            vm.sfx(Sfx.CELEBRATE)
            vm.speakList(Phrases.FINISH)
        }
    }

    LaunchedEffect(session, index, session.solved) {
        if (session.solved) {
            delay(AUTO_ADVANCE_MS)
            next()
        }
    }

    ScreenFrame(
        background = when (type) {
            GameType.FIND_LETTER, GameType.PAIRS -> Palette.warmGradient
            GameType.MATCH_CASE, GameType.LISTEN, GameType.BALLOON -> Palette.skyGradient
            GameType.PICTURE_LETTER, GameType.WORD_PICTURE -> Palette.mintGradient
            GameType.SYLLABLE -> Palette.lilacGradient
        },
        title = type.title,
        onBack = vm::back,
        action = {
            Pill(if (session.finished) "✔" else "${index + 1}/${session.questions.size}", Color.White, Modifier.size(width = 64.dp, height = 40.dp), fontSize = 18)
        },
    ) {
        if (session.finished) {
            FinishedView(
                onAgain = { roundId++ },
                onMenu = vm::back,
                onHome = vm::home,
            )
        } else {
            val mood = when {
                session.solved -> MascotMood.HAPPY
                session.wrong.isNotEmpty() -> MascotMood.ENCOURAGE
                else -> MascotMood.IDLE
            }
            QuestionView(
                q = q, mood = mood, wrong = session.wrong, solved = session.solved,
                lastWrong = session.lastWrong, shake = shake,
                onPick = { i ->
                    val cur = session.current
                    when (session.pick(i)) {
                        PickOutcome.IGNORED -> Unit
                        PickOutcome.CORRECT_FIRST_TRY -> {
                            vm.recordAnswer(cur.progressKey, true)
                            burst++
                            vm.sfx(Sfx.CORRECT)
                            vm.speak(cur.praise)
                        }
                        PickOutcome.CORRECT_AFTER_MISS -> {
                            burst++
                            vm.sfx(Sfx.CORRECT)
                            vm.speak(cur.praise)
                        }
                        PickOutcome.WRONG_FIRST -> {
                            vm.recordAnswer(cur.progressKey, false)
                            shakeTrigger++
                            vm.sfx(Sfx.TRY_AGAIN)
                            vm.speak(cur.hint)
                        }
                        PickOutcome.WRONG_AGAIN -> {
                            shakeTrigger++
                            vm.sfx(Sfx.TRY_AGAIN)
                            vm.speak(cur.hint)
                        }
                    }
                },
                onReplay = { vm.speakList(session.current.speakPrompt) },
                onNext = { next() },
            )
        }
        StarBurst(burst, Modifier.fillMaxSize())
    }
}

@Composable
private fun QuestionView(
    q: Question,
    mood: MascotMood,
    wrong: Set<Int>,
    solved: Boolean,
    lastWrong: Int,
    shake: Float,
    onPick: (Int) -> Unit,
    onReplay: () -> Unit,
    onNext: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = 12.dp
        val landscape = maxWidth > maxHeight
        @Composable
        fun Options(size: Dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically) {
                q.options.forEachIndexed { i, opt ->
                    val state = when {
                        solved && i == q.correctIndex -> OptState.CORRECT
                        i in wrong -> OptState.WRONG
                        wrong.size >= 2 && i == q.correctIndex && !solved -> OptState.HINT
                        else -> OptState.NORMAL
                    }
                    OptionCard(
                        opt, state, size, q.promptKind,
                        Modifier.shakeX(if (i == lastWrong) shake else 0f),
                    ) { onPick(i) }
                }
            }
        }

        if (landscape) {
            val leftW = (maxWidth * 0.30f).coerceIn(160.dp, 300.dp)
            val rightW = maxWidth - leftW - 48.dp
            val availH = maxHeight - 16.dp
            val btnH = if (solved) 76.dp else 0.dp
            val optionSize = minOf((rightW - gap * 2) / 3, (availH - btnH) * 0.50f, 190.dp)
            val promptSize = minOf(120.dp, (availH - btnH) * 0.34f)
            Row(
                Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.width(leftW).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Mascot(mood, size = 84.dp)
                    SpeechBubble(q.instruction, Modifier, fontSize = 18)
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                    PromptVisual(q, promptSize, solved, onReplay)
                    Options(optionSize)
                    if (solved) {
                        BigButton("Lanjut", Palette.Mint, Modifier.fillMaxWidth(0.6f), emoji = "➡️", minHeight = 60.dp, onClick = onNext)
                    }
                }
            }
        } else {
            val tall = maxHeight > 600.dp
            val promptSize = if (tall) 200.dp else 160.dp
            val optionSize = minOf((maxWidth - 32.dp - gap * 2) / 3, 200.dp)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Mascot(mood, size = if (tall) 120.dp else 96.dp)
                    SpeechBubble(q.instruction, Modifier.weight(1f, fill = false), fontSize = 22)
                }
                PromptVisual(q, promptSize, solved, onReplay)
                Options(optionSize)
                if (solved) {
                    BigButton("Lanjut", Palette.Mint, Modifier.fillMaxWidth(0.7f), emoji = "➡️", onClick = onNext)
                } else {
                    Spacer(Modifier.height(76.dp))
                }
            }
        }
    }
}

@Composable
private fun PromptVisual(q: Question, size: Dp, solved: Boolean, onReplay: () -> Unit) {
    when (q.promptKind) {
        PromptKind.LETTER -> {
            // Cari Huruf: jangan tampilkan jawabannya — cukup tombol suara.
            if (q.type == GameType.MATCH_CASE) {
                BigLetterCard(q.display, size, Palette.letterColor(q.display.first()), onReplay)
            } else {
                RoundButton("🔊", Palette.Blue, size = size * 0.7f, pulse = !solved, onClick = onReplay)
            }
        }
        PromptKind.PAIR_TARGET -> BigLetterCard(q.display, size, Palette.letterColor(q.display.first()), onReplay)
        PromptKind.LISTEN -> RoundButton("🔊", Palette.Blue, size = size * 0.8f, pulse = !solved, onClick = onReplay)
        PromptKind.PICTURE -> q.picture?.let { PictureView(it, Modifier.bouncyClick(onClick = onReplay), size = size) }
        PromptKind.WORD -> Row(
            Modifier.bouncyClick(onClick = onReplay),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            q.display.forEachIndexed { i, ch ->
                Text(
                    ch.toString(), fontFamily = Andika, fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.5f).sp, color = Palette.letterColors[i % Palette.letterColors.size],
                )
            }
            Spacer(Modifier.width(10.dp))
            Text("🔊", fontSize = 30.sp)
        }
        PromptKind.SYLLABLE_BLEND -> BlendView(q, size, solved, onReplay)
    }
}

@Composable
private fun BigLetterCard(text: String, size: Dp, color: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        Modifier
            .size(size)
            .bouncyClick(onClick = onClick)
            .shadow(6.dp, shape)
            .background(Color.White, shape)
            .border(5.dp, color.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = giantLetterStyle(size.value * 0.6f, color))
    }
}

/** Dua bunyi yang bergerak mendekat dan menyatu — menggambarkan menggabungkan bunyi. */
@Composable
private fun BlendView(q: Question, size: Dp, solved: Boolean, onReplay: () -> Unit) {
    var together by remember(q.target) { mutableStateOf(false) }
    LaunchedEffect(q.target) {
        delay(700)
        together = true
    }
    val spacing by animateDpAsState(if (together || solved) 4.dp else 56.dp, tween(900), label = "blend")
    Column(Modifier.bouncyClick { together = false; onReplay() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            q.blendParts.forEachIndexed { i, p ->
                if (i > 0) Spacer(Modifier.width(spacing))
                Text(
                    p, fontFamily = Andika, fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.55f).sp, color = Palette.letterColors[(i * 2 + 1) % Palette.letterColors.size],
                )
            }
            Spacer(Modifier.width(8.dp))
            Text("🔊", fontSize = 28.sp)
        }
        if (solved) {
            Text(q.target, fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = Palette.Ink)
        }
    }
    LaunchedEffect(together) {
        if (!together) {
            delay(700)
            together = true
        }
    }
}

private enum class OptState { NORMAL, WRONG, CORRECT, HINT }

@Composable
private fun OptionCard(
    option: Option,
    state: OptState,
    size: Dp,
    kind: PromptKind,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "hint")
    val pulse by inf.animateFloat(1f, if (state == OptState.HINT) 1.1f else 1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "pulse")
    val shape = RoundedCornerShape(28.dp)
    val bg = when (state) {
        OptState.CORRECT -> Palette.Mint
        OptState.WRONG -> Color(0xFFEDEAF2)
        OptState.HINT -> Palette.Lemon
        OptState.NORMAL -> Color.White
    }
    val border = when (state) {
        OptState.CORRECT -> Palette.MintDeep
        OptState.HINT -> Palette.OrangeDeep
        else -> Palette.Blue
    }
    Box(
        modifier
            .size(size)
            .scale(pulse)
            .alpha(if (state == OptState.WRONG) 0.45f else 1f)
            .bouncyClick(enabled = state != OptState.WRONG, onClick = onClick)
            .shadow(if (state == OptState.WRONG) 0.dp else 6.dp, shape)
            .background(bg, shape)
            .border(5.dp, border, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (option.picture != null) {
            PictureView(option.picture, size = size * 0.8f)
        } else {
            val long = option.text.length > 1
            val fontSize = size.value * (if (long) 0.34f else 0.6f)
            Text(
                option.text,
                style = giantLetterStyle(
                    fontSize,
                    if (kind == PromptKind.SYLLABLE_BLEND || long) Palette.Ink else Palette.letterColor(option.text.first()),
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun FinishedView(onAgain: () -> Unit, onMenu: () -> Unit, onHome: () -> Unit, extra: String? = null) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Mascot(MascotMood.HAPPY, size = 150.dp)
        Text("Hebat sekali! 🎉", style = MaterialTheme.typography.headlineLarge, color = Palette.Ink, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { repeat(5) { StarIcon(true, size = 44.dp) } }
        if (extra != null) Text(extra, style = MaterialTheme.typography.titleLarge, color = Palette.Ink, textAlign = TextAlign.Center)
        Text("Kamu mendapat satu stiker baru! 🌟", style = MaterialTheme.typography.titleMedium, color = Palette.InkSoft, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        BigButton("Main lagi", Palette.Lemon, Modifier.fillMaxWidth(0.8f), emoji = "🔁", onClick = onAgain)
        BigButton("Pilih permainan lain", Palette.Blue, Modifier.fillMaxWidth(0.8f), emoji = "🎮", fontSize = 20, onClick = onMenu)
        BigButton("Menu utama", Color.White, Modifier.fillMaxWidth(0.8f), emoji = "🏠", fontSize = 18, minHeight = 64.dp, onClick = onHome)
    }
}
