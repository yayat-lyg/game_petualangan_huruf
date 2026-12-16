package com.petualanganhuruf.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.data.EmojiRes
import com.petualanganhuruf.data.Picture
import com.petualanganhuruf.data.XYLOPHONE
import com.petualanganhuruf.ui.theme.Palette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Modifier klik dengan efek "membal" saat ditekan. */
@Composable
fun Modifier.bouncyClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.92f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "press",
    )
    return this
        .scale(scale)
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** Tombol besar dan empuk untuk anak. Tinggi minimum 72dp. */
@Composable
fun BigButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    textColor: Color = Palette.Ink,
    fontSize: Int = 24,
    minHeight: Dp = 76.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .heightIn(min = minHeight)
            .bouncyClick(onClick = onClick)
            .shadow(6.dp, RoundedCornerShape(28.dp), clip = false)
            .background(color, RoundedCornerShape(28.dp))
            .border(4.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(28.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (emoji != null) {
                Emoji(emoji, (fontSize + 12).dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = fontSize.sp),
                color = textColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Tombol bundar besar (kembali, suara, dll). Ukuran sentuh ≥ 64dp. */
@Composable
fun RoundButton(
    emoji: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    pulse: Boolean = false,
    contentDescription: String? = null,
    onClick: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "pulse")
    val p by inf.animateFloat(1f, if (pulse) 1.12f else 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p")
    Box(
        modifier
            .size(size)
            .scale(p)
            .bouncyClick(onClick = onClick)
            .shadow(5.dp, CircleShape)
            .background(color, CircleShape)
            .border(4.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Emoji(emoji, (size.value * 0.52f).dp)
    }
}

/** Emoji sebagai gambar bundel (sama di semua HP). Bila tidak ada gambarnya, jatuh ke teks emoji. */
@Composable
fun Emoji(emoji: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val id = remember(emoji) { ctx.resources.getIdentifier(EmojiRes.name(emoji), "drawable", ctx.packageName) }
    if (id != 0) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(id),
            contentDescription = null,
            modifier = modifier.size(size),
        )
    } else {
        Text(emoji, fontSize = (size.value * 0.8f).sp, modifier = modifier)
    }
}

/** Gambar ilustrasi: emoji berwarna di dalam lingkaran pastel, atau ilustrasi khusus. */
@Composable
fun PictureView(picture: Picture, modifier: Modifier = Modifier, size: Dp = 160.dp) {
    Box(
        modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .background(Color(picture.bg), CircleShape)
            .border(5.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (picture.emoji == XYLOPHONE) {
            Xylophone(Modifier.size(size * 0.7f))
        } else {
            Emoji(picture.emoji, size * 0.62f)
        }
    }
}

@Composable
private fun Xylophone(modifier: Modifier) {
    val bars = listOf(Palette.PinkDeep, Palette.OrangeDeep, Color(0xFFE8B500), Palette.MintDeep, Palette.BlueDeep, Palette.LilacDeep)
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        rotate(-12f) {
            drawRoundRect(Color(0xFF9C6B44), Offset(w * 0.05f, h * 0.3f), Size(w * 0.9f, h * 0.06f), CornerRadius(8f))
            drawRoundRect(Color(0xFF9C6B44), Offset(w * 0.05f, h * 0.66f), Size(w * 0.9f, h * 0.06f), CornerRadius(8f))
            bars.forEachIndexed { i, c ->
                val bh = h * (0.62f - i * 0.05f)
                val x = w * (0.1f + i * 0.135f)
                drawRoundRect(c, Offset(x, h * 0.5f - bh / 2), Size(w * 0.11f, bh), CornerRadius(10f))
                drawCircle(Color.White.copy(alpha = 0.8f), w * 0.015f, Offset(x + w * 0.055f, h * 0.33f))
                drawCircle(Color.White.copy(alpha = 0.8f), w * 0.015f, Offset(x + w * 0.055f, h * 0.69f))
            }
        }
        drawLine(Color(0xFF9C6B44), Offset(w * 0.7f, h * 0.95f), Offset(w * 0.95f, h * 0.55f), strokeWidth = w * 0.03f)
        drawCircle(Palette.PinkDeep, w * 0.06f, Offset(w * 0.95f, h * 0.55f))
    }
}

/** Ledakan bintang saat jawaban benar. Ganti [trigger] untuk memicu ulang. */
@Composable
fun StarBurst(trigger: Int, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    val progress = remember(trigger) { Animatable(0f) }
    val particles = remember(trigger) {
        val r = Random(trigger)
        List(22) {
            Triple(r.nextFloat() * 360f, 0.5f + r.nextFloat() * 0.6f, Palette.letterColors[it % Palette.letterColors.size])
        }
    }
    LaunchedEffect(trigger) { progress.animateTo(1f, tween(1300, easing = FastOutSlowInEasing)) }
    val t = progress.value
    if (t >= 1f) return
    Canvas(modifier.fillMaxSize()) {
        val c = center
        val maxR = size.minDimension * 0.55f
        particles.forEach { (angle, speed, color) ->
            val rad = Math.toRadians(angle.toDouble())
            val dist = maxR * speed * t
            val p = Offset(c.x + (cos(rad) * dist).toFloat(), c.y + (sin(rad) * dist).toFloat() + 200f * t * t)
            val alpha = (1f - t).coerceIn(0f, 1f)
            drawStar(p, 22f * (1f - t * 0.4f), color.copy(alpha = alpha), angle + t * 180f)
        }
    }
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(center: Offset, radius: Float, color: Color, rotation: Float = 0f) {
    val path = androidx.compose.ui.graphics.Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val a = Math.toRadians((rotation + i * 36f - 90f).toDouble())
        val x = center.x + (cos(a) * r).toFloat()
        val y = center.y + (sin(a) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

/** Bintang statis (untuk progres/hadiah). */
@Composable
fun StarIcon(filled: Boolean, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Canvas(modifier.size(size)) {
        drawStar(center, this.size.minDimension / 2, if (filled) Color(0xFFFFC93C) else Color(0xFFE2DDEA))
    }
}

/** Kerangka layar: latar lembut + bar atas (kembali, judul, tombol aksi). */
@Composable
fun ScreenFrame(
    background: Brush,
    title: String?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().background(background)) {
        DecorBackground()
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            if (title != null || onBack != null || action != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        RoundButton("⬅️", Palette.White, size = 64.dp, contentDescription = "Kembali", onClick = onBack)
                    } else Spacer(Modifier.size(64.dp))
                    Text(
                        title ?: "",
                        Modifier.weight(1f).padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Palette.Ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    if (action != null) action() else Spacer(Modifier.size(64.dp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), content = content)
        }
    }
}

/** Awan dan titik lembut di latar belakang. */
@Composable
fun DecorBackground() {
    val inf = rememberInfiniteTransition(label = "clouds")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(16000), RepeatMode.Reverse), label = "drift")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        fun cloud(x: Float, y: Float, s: Float) {
            val c = Color.White.copy(alpha = 0.7f)
            drawCircle(c, 40f * s, Offset(x, y))
            drawCircle(c, 55f * s, Offset(x + 50f * s, y - 18f * s))
            drawCircle(c, 42f * s, Offset(x + 105f * s, y))
            drawRoundRect(c, Offset(x - 10f * s, y - 5f * s), Size(130f * s, 45f * s), CornerRadius(30f * s))
        }
        cloud(w * 0.05f + drift * w * 0.1f, h * 0.12f, 1f)
        cloud(w * 0.65f - drift * w * 0.08f, h * 0.2f, 0.8f)
        cloud(w * 0.3f + drift * w * 0.05f, h * 0.85f, 0.7f)
        val dots = listOf(Palette.Pink, Palette.Lemon, Palette.Mint, Palette.Lilac)
        for (i in 0 until 10) {
            drawCircle(
                dots[i % dots.size].copy(alpha = 0.5f), 10f + (i % 3) * 6f,
                Offset(w * ((i * 0.137f + 0.05f) % 1f), h * ((i * 0.291f + 0.33f) % 1f)),
            )
        }
    }
}

/** Animasi "goyang" untuk jawaban yang belum tepat (lembut, tidak menakutkan). */
@Composable
fun rememberShake(trigger: Int): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            for (x in listOf(14f, -12f, 9f, -6f, 3f, 0f)) a.animateTo(x, tween(60))
        }
    }
    return a.value
}

fun Modifier.shakeX(px: Float): Modifier = this.offset { IntOffset(px.roundToInt(), 0) }

/** Kotak pilihan bulat dengan latar warna. */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, fontSize: Int = 16) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = fontSize.sp, color = Palette.Ink, fontWeight = FontWeight.Bold)
    }
}
