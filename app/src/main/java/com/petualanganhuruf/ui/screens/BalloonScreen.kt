package com.petualanganhuruf.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.petualanganhuruf.audio.LetterListener
import com.petualanganhuruf.audio.Sfx
import com.petualanganhuruf.data.Curriculum
import com.petualanganhuruf.data.GameType
import com.petualanganhuruf.data.ItemKey
import com.petualanganhuruf.game.BalloonSession
import com.petualanganhuruf.game.BalloonSpec
import com.petualanganhuruf.game.Phrases
import com.petualanganhuruf.game.QuestionGenerator
import com.petualanganhuruf.game.TapResult
import com.petualanganhuruf.game.WaveEvent
import com.petualanganhuruf.ui.AppViewModel
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.Mascot
import com.petualanganhuruf.ui.components.MascotMood
import com.petualanganhuruf.ui.components.Pill
import com.petualanganhuruf.ui.components.ScreenFrame
import com.petualanganhuruf.ui.components.SpeechBubble
import com.petualanganhuruf.ui.components.StarBurst
import com.petualanganhuruf.ui.theme.Andika
import com.petualanganhuruf.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.sin

private const val POP_ANIM_MS = 450L
private val balloonColors get() = listOf(Palette.Pink, Palette.Blue, Palette.Mint, Palette.Lemon, Palette.Lilac, Palette.Orange)

private fun hasMic(ctx: android.content.Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/**
 * Balon Huruf: balon berisi huruf naik pelan dari bawah ke atas. Anak menyebut huruf di balon,
 * balon meletus dan poin bertambah. Jawaban lewat suara (mikrofon); bila mikrofon tidak tersedia
 * atau izin ditolak, balon bisa disentuh.
 */
@Composable
fun BalloonScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val generator = remember { QuestionGenerator() }
    var roundId by remember { mutableIntStateOf(0) }
    val session = remember(roundId) { BalloonSession(generator.balloonWaves(vm.settings.value, vm.progress.value)) }
    var playing by remember { mutableStateOf(false) }
    var tapMode by remember { mutableStateOf(false) }
    var granted by remember { mutableStateOf(hasMic(ctx)) }
    var notice by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(0L) }
    var burst by remember { mutableIntStateOf(0) }
    var heardText by remember { mutableStateOf("") }
    var onDevice by remember { mutableStateOf(false) }
    val settings by vm.settings.collectAsState()
    val tapToTalk = settings.tapToTalk
    var talking by remember { mutableStateOf(false) }
    var micReady by remember { mutableStateOf(false) }
    var lastWrongHintAt by remember { mutableLongStateOf(0L) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) {
            playing = true
        } else {
            tapMode = true
            notice = "Izin mikrofon ditolak, jadi balon dipecahkan dengan sentuhan."
            playing = true
        }
    }

    // Hasil suara/sentuhan → balon meletus. Dibaca lewat State agar listener tidak memegang sesi lama.
    val handlePops = rememberUpdatedState<(List<Int>) -> Unit> { popped ->
        if (popped.isNotEmpty()) {
            val s = session
            val w = s.wave
            popped.forEach { i ->
                val b = w.balloons[i]
                if (b.letter == w.target && s.targetHit) {
                    val key = if (w.lower) ItemKey.lower(b.letter) else ItemKey.upper(b.letter)
                    vm.recordAnswer(key, true)
                }
            }
            burst++
            vm.sfx(Sfx.POP)
            vm.sfx(Sfx.CORRECT)
            vm.speakList(Phrases.balloonPop(Curriculum.letter(w.balloons[popped.first()].letter)))
        }
    }
    val handleHeard = rememberUpdatedState<(List<String>) -> Boolean> { words ->
        val popped = session.hear(words, now)
        heardText = words.first() + if (popped.isNotEmpty()) "  ✓" else ""
        handlePops.value(popped)
        popped.isNotEmpty()
    }

    // Teks yang terdengar tampil sebentar, lalu hilang.
    LaunchedEffect(heardText) {
        if (heardText.isNotBlank()) {
            kotlinx.coroutines.delay(3_500)
            heardText = ""
        }
    }

    val listener = remember {
        LetterListener(
            ctx,
            shouldIgnore = { vm.micShouldIgnore() },
            onHeard = { handleHeard.value(it) },
            onFatal = { code ->
                tapMode = true
                notice = if (code == LetterListener.ERROR_LANGUAGE_UNAVAILABLE || code == LetterListener.ERROR_LANGUAGE_NOT_SUPPORTED) {
                    "Paket suara bahasa Indonesia belum terpasang di HP (kode $code). Unduh lewat Pengaturan HP > Google > Suara > Pengenalan suara offline. Sementara itu balon bisa disentuh."
                } else {
                    "Pengenal suara tidak bisa dipakai di HP ini (kode $code), jadi balon dipecahkan dengan sentuhan."
                }
            },
            onNotice = { notice = it },
            onIdle = { talking = false; micReady = false },
            onReady = { micReady = true },
            onText = { heardText = it },
        )
    }
    DisposableEffect(Unit) { onDispose { listener.destroy() } }

    val listening = playing && granted && !tapMode && !tapToTalk && vm.foreground && !session.finished
    DisposableEffect(listening) {
        if (listening) {
            if (!listener.start()) {
                tapMode = true
                notice = "HP ini tidak punya pengenal suara, jadi balon dipecahkan dengan sentuhan."
            } else {
                onDevice = listener.onDevice
            }
        }
        onDispose { listener.stop() }
    }

    // Mode ketuk-untuk-bicara: pastikan mikrofon mati saat game selesai/ditinggalkan atau mode berubah.
    DisposableEffect(tapToTalk, session.finished, vm.foreground) {
        onDispose { listener.stop(); talking = false; micReady = false }
    }

    // Satu putaran = satu loop frame. Dihentikan saat aplikasi di latar belakang dan dimulai ulang saat kembali.
    LaunchedEffect(session, playing, vm.foreground) {
        if (!playing || !vm.foreground) return@LaunchedEffect
        var first = true
        while (true) {
            androidx.compose.runtime.withFrameMillis { t ->
                now = t
                if (first) {
                    first = false
                    session.restartWave(t)
                }
                when (session.tick(t)) {
                    WaveEvent.MISSED -> vm.speakList(Phrases.BALLOON_MISS)
                    WaveEvent.FINISHED -> {
                        burst++
                        vm.completeGame(GameType.BALLOON)
                        vm.sfx(Sfx.CELEBRATE)
                        vm.speakList(Phrases.FINISH)
                    }
                    else -> Unit
                }
            }
        }
    }

    // Kiko menyebut huruf target di awal gelombang, dan sekali lagi bila belum dipecahkan.
    LaunchedEffect(session, session.waveIndex, playing) {
        if (!playing || session.finished) return@LaunchedEffect
        val info = Curriculum.letter(session.wave.target)
        kotlinx.coroutines.delay(400)
        vm.speakList(Phrases.balloonPrompt(info))
        kotlinx.coroutines.delay(10_000)
        if (!session.targetHit && !session.finished) vm.speakList(Phrases.balloonPrompt(info))
    }

    LaunchedEffect(Unit) {
        vm.speakList(if (granted) Phrases.BALLOON_INTRO else Phrases.BALLOON_MIC)
    }

    ScreenFrame(
        background = Palette.skyGradient,
        title = "Balon Huruf",
        onBack = vm::back,
        action = {
            Pill("⭐ ${session.score}", Color.White, Modifier.size(width = 84.dp, height = 40.dp), fontSize = 18)
        },
    ) {
        when {
            !playing -> BalloonIntro(
                granted = granted,
                tapToTalk = tapToTalk,
                onToggleMode = { vm.updateSettings { it.copy(tapToTalk = !it.tapToTalk) } },
                onStart = { if (granted) playing = true else permission.launch(Manifest.permission.RECORD_AUDIO) },
                onTouchOnly = { tapMode = true; notice = "Balon dipecahkan dengan sentuhan."; playing = true },
            )
            session.finished -> FinishedView(
                onAgain = { roundId++ },
                onMenu = vm::back,
                onHome = vm::home,
                extra = "Kamu memecahkan ${session.score} balon! 🎈",
            )
            else -> BalloonField(
                session = session,
                nowProvider = { now },
                tapMode = tapMode,
                notice = notice,
                heardProvider = { if (heardText.isBlank()) "" else "“$heardText”" },
                tapToTalk = tapToTalk && granted && !tapMode,
                talking = talking,
                micReady = micReady,
                onMicRelease = { listener.holdEnd() },
                onMicTap = {
                    if (!talking) {
                        vm.speaker.stop() // suara Kiko tidak boleh menutupi/mengganggu mikrofon
                        heardText = ""
                        if (listener.holdStart()) {
                            talking = true
                            micReady = false
                            onDevice = listener.onDevice
                        } else {
                            tapMode = true
                            notice = "HP ini tidak punya pengenal suara, jadi balon dipecahkan dengan sentuhan."
                        }
                    }
                },
                onDevice = onDevice,
                onTap = { i ->
                    when (session.tap(i, now)) {
                        TapResult.POPPED -> handlePops.value(listOf(i))
                        TapResult.WRONG -> {
                            vm.sfx(Sfx.TRY_AGAIN)
                            if (now - lastWrongHintAt > 3_000) {
                                lastWrongHintAt = now
                                vm.speakList(Phrases.balloonWrong(Curriculum.letter(session.wave.target)))
                            }
                        }
                        TapResult.IGNORED -> Unit
                    }
                },
            )
        }
        StarBurst(burst, Modifier.fillMaxSize())
    }
}

@Composable
private fun BalloonIntro(granted: Boolean, tapToTalk: Boolean, onToggleMode: () -> Unit, onStart: () -> Unit, onTouchOnly: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Mascot(MascotMood.HAPPY, size = 130.dp)
        SpeechBubble(
            if (granted) "Ayo pecahkan balon! Ucapkan huruf di dalam balon."
            else "Aku mau mendengar suaramu. Minta orang tua menekan \"Izinkan\", ya!",
            fontSize = 20,
        )
        BigButton(if (granted) "Mulai" else "Izinkan & Mulai", Palette.Mint, Modifier.fillMaxWidth(0.8f), emoji = if (granted) "🎈" else "🎤", onClick = onStart)
        if (!granted) {
            Text(
                "Mikrofon hanya dipakai di game ini untuk mendengar huruf yang disebut. Suara tidak disimpan.",
                style = MaterialTheme.typography.bodyMedium, color = Palette.InkSoft, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(0.85f),
            )
        }
        BigButton(
            if (tapToTalk) "Mikrofon: tahan untuk bicara" else "Mikrofon: mendengar terus",
            Palette.Lemon, Modifier.fillMaxWidth(0.8f), emoji = "🎤", fontSize = 17, minHeight = 56.dp, onClick = onToggleMode,
        )
        BigButton("Main dengan sentuhan", Color.White, Modifier.fillMaxWidth(0.8f), emoji = "👆", fontSize = 18, minHeight = 60.dp, onClick = onTouchOnly)
    }
}

@Composable
private fun BalloonField(
    session: BalloonSession,
    nowProvider: () -> Long,
    tapMode: Boolean,
    notice: String?,
    heardProvider: () -> String,
    tapToTalk: Boolean,
    talking: Boolean,
    micReady: Boolean,
    onMicTap: () -> Unit,
    onMicRelease: () -> Unit,
    onDevice: Boolean,
    onTap: (Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val areaW = maxWidth
        val areaH = maxHeight
        val bw = minOf(areaW * 0.23f, areaH * 0.3f, 150.dp)
        val w = session.wave
        val info = Curriculum.letter(w.target)

        // Petunjuk huruf target di atas
        Column(Modifier.align(Alignment.TopCenter).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(30.dp)).padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Ucapkan:", fontSize = 20.sp, color = Palette.InkSoft, fontWeight = FontWeight.Bold)
                Text(
                    if (w.lower) info.lower.toString() else info.upper.toString(),
                    fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = Palette.letterColor(w.target),
                )
                Text("untuk", fontSize = 16.sp, color = Palette.InkSoft)
                com.petualanganhuruf.ui.components.PictureView(info.picture, Modifier, size = 40.dp)
                Text(info.word, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.Ink)
            }
            Text("${session.waveIndex + 1}/${session.waves.size}", fontSize = 14.sp, color = Palette.InkSoft, modifier = Modifier.padding(top = 2.dp))
        }

        key(session.waveIndex) {
            w.balloons.forEachIndexed { i, spec ->
                Balloon(spec, i, session, nowProvider, areaW, areaH, bw, tapMode) { onTap(i) }
            }
        }

        Column(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
            Mascot(if (session.targetHit) MascotMood.HAPPY else MascotMood.IDLE, size = 76.dp)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (notice != null) {
                Text(
                    notice, fontSize = 13.sp, color = Palette.Ink, textAlign = TextAlign.Center,
                    modifier = Modifier.background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else if (tapToTalk) {
                HeardPill(heardProvider, waiting = if (talking && micReady) "Mendengarkan…" else "")
                MicButton(talking, micReady, onMicTap, onMicRelease)
            } else if (!tapMode) {
                HeardPill(heardProvider, waiting = "Mendengarkan…")
            }
        }
    }
}

@Composable
private fun Balloon(
    spec: BalloonSpec,
    idx: Int,
    session: BalloonSession,
    nowProvider: () -> Long,
    areaW: Dp,
    areaH: Dp,
    bw: Dp,
    tapMode: Boolean,
    onTap: () -> Unit,
) {
    val density = LocalDensity.current
    val bh = bw * 1.7f
    val color = balloonColors[spec.colorIdx % balloonColors.size]
    val bwPx = with(density) { bw.toPx() }
    val bhPx = with(density) { bh.toPx() }
    val wPx = with(density) { areaW.toPx() }
    val hPx = with(density) { areaH.toPx() }
    val fontSp = with(density) { (bw.toPx() * 0.52f).toSp() }

    fun yFor(p: Float) = hPx + (-bhPx - hPx) * p

    Box(
        Modifier
            .size(bw, bh)
            .graphicsLayer {
                val now = nowProvider()
                val poppedAt = session.popped[idx]
                // Posisi dibaca di fase gambar: tidak ada recomposition maupun layout per frame.
                val pPos = if (poppedAt != null) session.progress(idx, poppedAt) ?: 0f else session.progress(idx, now) ?: 0f
                val wob = sin((now / 900f + idx * 1.7f) * 2f * PI.toFloat() / 2.4f) * bwPx * 0.12f
                val wrongAt = session.wrongTaps[idx]
                val shake = if (wrongAt != null && now - wrongAt < 450) {
                    val e = (now - wrongAt) / 450f
                    sin(e * 6f * PI.toFloat()) * bwPx * 0.18f * (1f - e)
                } else 0f
                translationX = spec.xFrac * wPx - bwPx / 2 + wob + shake
                translationY = yFor(pPos)
                val p = session.progress(idx, now)
                when {
                    poppedAt != null -> {
                        val e = ((now - poppedAt).toFloat() / POP_ANIM_MS).coerceIn(0f, 1f)
                        alpha = 1f - e
                        scaleX = 1f + 0.7f * e
                        scaleY = 1f + 0.7f * e
                    }
                    p == null || p >= BalloonSession.ESCAPE_AT -> alpha = 0f
                    else -> alpha = 1f
                }
            }
            .then(
                if (tapMode) Modifier.clickable(remember { MutableInteractionSource() }, indication = null) { onTap() } else Modifier,
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val bodyH = size.width * 1.2f
            val cx = size.width / 2
            // tali
            val string = Path().apply {
                moveTo(cx, bodyH)
                cubicTo(cx - size.width * 0.15f, bodyH + (size.height - bodyH) * 0.35f, cx + size.width * 0.15f, bodyH + (size.height - bodyH) * 0.7f, cx, size.height)
            }
            drawPath(string, Palette.Ink.copy(alpha = 0.45f), style = Stroke(width = 3f))
            // simpul
            val knot = Path().apply {
                moveTo(cx, bodyH - 2f)
                lineTo(cx - size.width * 0.07f, bodyH + size.width * 0.08f)
                lineTo(cx + size.width * 0.07f, bodyH + size.width * 0.08f)
                close()
            }
            drawPath(knot, color)
            // badan
            drawOval(Color.White, topLeft = Offset(-3f, -3f), size = Size(size.width + 6f, bodyH + 6f))
            drawOval(color, topLeft = Offset.Zero, size = Size(size.width, bodyH))
            drawOval(Color.White.copy(alpha = 0.45f), topLeft = Offset(size.width * 0.16f, bodyH * 0.1f), size = Size(size.width * 0.2f, bodyH * 0.28f))
        }
        Box(Modifier.fillMaxWidth().height(bw * 1.2f), contentAlignment = Alignment.Center) {
            Text(
                spec.text, fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = fontSp,
                color = Palette.Ink, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Menampilkan apa yang terdengar dari ucapan pemain (✓ bila cocok dengan balon). */
@Composable
private fun HeardPill(heardProvider: () -> String, waiting: String) {
    val heard = heardProvider()
    if (heard.isBlank() && waiting.isBlank()) return
    val matched = heard.endsWith("✓")
    Row(
        Modifier
            .background(if (matched) Palette.Mint else Color.White.copy(alpha = 0.92f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        com.petualanganhuruf.ui.components.Emoji("🎤", 20.dp)
        if (heard.isBlank()) {
            Text(waiting, fontSize = 15.sp, color = Palette.InkSoft)
        } else {
            Text("Terdengar:", fontSize = 13.sp, color = Palette.InkSoft)
            Text("“$heard”", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Palette.Ink, maxLines = 1)
        }
    }
}

/** Tombol mikrofon besar: tahan sambil bicara, lepas bila selesai. */
@Composable
private fun MicButton(talking: Boolean, ready: Boolean, onPress: () -> Unit, onRelease: () -> Unit) {
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "mic")
    val pulse by inf.animateFloat(
        1f, 1.1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(450), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "pulse",
    )
    val scale = if (talking && ready) pulse else if (talking) 0.95f else 1f
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(92.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .background(
                    when {
                        talking && ready -> Palette.Pink
                        talking -> Palette.Lemon
                        else -> Palette.Mint
                    },
                    androidx.compose.foundation.shape.CircleShape,
                )
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        press()
                        tryAwaitRelease()
                        release()
                    })
                },
            contentAlignment = Alignment.Center,
        ) {
            com.petualanganhuruf.ui.components.Emoji("🎤", 48.dp)
        }
        Text(
            when {
                talking && ready -> "Ucapkan sekarang… lepas bila selesai"
                talking -> "Menyiapkan…"
                else -> "Tahan lalu ucapkan"
            },
            fontSize = 14.sp, color = Palette.Ink, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 2.dp).background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
        )
    }
}
