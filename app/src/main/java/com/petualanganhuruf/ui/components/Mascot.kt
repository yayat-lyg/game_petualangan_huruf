package com.petualanganhuruf.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.ui.theme.Palette

enum class MascotMood { IDLE, HAPPY, ENCOURAGE, SLEEPY }

/** "Kiko", burung hantu kecil yang menemani anak bermain. Digambar dengan Canvas. */
@Composable
fun Mascot(mood: MascotMood, modifier: Modifier = Modifier, size: Dp = 120.dp) {
    val inf = rememberInfiniteTransition(label = "kiko")
    val bounce by inf.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(if (mood == MascotMood.HAPPY) 420 else 1400, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "bounce",
    )
    val blink by inf.animateFloat(
        1f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 3800
                1f at 0
                1f at 3500
                0.1f at 3620
                1f at 3760
            },
        ),
        label = "blink",
    )
    val wing by inf.animateFloat(
        -1f, 1f,
        infiniteRepeatable(tween(if (mood == MascotMood.HAPPY) 260 else 900), RepeatMode.Reverse),
        label = "wing",
    )
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val lift = when (mood) {
            MascotMood.HAPPY -> -h * 0.08f * bounce
            MascotMood.SLEEPY -> h * 0.01f * bounce
            else -> -h * 0.025f * bounce
        }
        val tilt = when (mood) {
            MascotMood.ENCOURAGE -> 8f * (bounce - 0.5f)
            else -> 0f
        }
        translate(top = lift) {
            rotate(tilt, Offset(w / 2, h * 0.9f)) { drawOwl(w, h, mood, blink, wing) }
        }
    }
}

private fun DrawScope.drawOwl(w: Float, h: Float, mood: MascotMood, blink: Float, wing: Float) {
    val body = Color(0xFF8FC8F5)
    val belly = Color(0xFFD9F0FF)
    val dark = Palette.Ink
    // bayangan
    drawOval(Color(0x22000000), Offset(w * 0.22f, h * 0.9f), Size(w * 0.56f, h * 0.07f))
    // telinga
    val earL = Path().apply { moveTo(w * 0.24f, h * 0.32f); lineTo(w * 0.27f, h * 0.1f); lineTo(w * 0.42f, h * 0.24f); close() }
    val earR = Path().apply { moveTo(w * 0.76f, h * 0.32f); lineTo(w * 0.73f, h * 0.1f); lineTo(w * 0.58f, h * 0.24f); close() }
    drawPath(earL, body); drawPath(earR, body)
    // sayap
    rotate(-15f * wing - 10f, Offset(w * 0.2f, h * 0.5f)) {
        drawOval(Color(0xFF6FB3E8), Offset(w * 0.08f, h * 0.45f), Size(w * 0.2f, h * 0.32f))
    }
    rotate(15f * wing + 10f, Offset(w * 0.8f, h * 0.5f)) {
        drawOval(Color(0xFF6FB3E8), Offset(w * 0.72f, h * 0.45f), Size(w * 0.2f, h * 0.32f))
    }
    // badan
    drawOval(body, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.74f))
    drawOval(belly, Offset(w * 0.3f, h * 0.5f), Size(w * 0.4f, h * 0.38f))
    // bulu perut
    for (i in 0..2) {
        drawArc(
            Color(0xFFB4DDF7), 20f, 140f, false,
            Offset(w * (0.36f + i * 0.09f), h * 0.62f), Size(w * 0.08f, h * 0.06f),
            style = Stroke(w * 0.012f, cap = StrokeCap.Round),
        )
    }
    // mata
    val eyeR = w * 0.12f
    val eyeY = h * 0.38f
    listOf(w * 0.38f, w * 0.62f).forEach { ex ->
        drawCircle(Color.White, eyeR, Offset(ex, eyeY))
        when {
            mood == MascotMood.HAPPY -> drawArc(
                dark, 200f, 140f, false,
                Offset(ex - eyeR * 0.6f, eyeY - eyeR * 0.25f), Size(eyeR * 1.2f, eyeR * 1.0f),
                style = Stroke(w * 0.03f, cap = StrokeCap.Round),
            )
            mood == MascotMood.SLEEPY -> drawLine(
                dark, Offset(ex - eyeR * 0.55f, eyeY), Offset(ex + eyeR * 0.55f, eyeY),
                strokeWidth = w * 0.03f, cap = StrokeCap.Round,
            )
            else -> {
                drawOval(
                    dark,
                    Offset(ex - eyeR * 0.5f, eyeY - eyeR * 0.55f * blink),
                    Size(eyeR, eyeR * 1.1f * blink),
                )
                if (blink > 0.6f) drawCircle(Color.White, eyeR * 0.18f, Offset(ex + eyeR * 0.15f, eyeY - eyeR * 0.2f))
            }
        }
    }
    // pipi
    drawCircle(Color(0x66FF8FAB), w * 0.05f, Offset(w * 0.28f, h * 0.5f))
    drawCircle(Color(0x66FF8FAB), w * 0.05f, Offset(w * 0.72f, h * 0.5f))
    // paruh
    val beak = Path().apply {
        moveTo(w * 0.46f, h * 0.47f); lineTo(w * 0.54f, h * 0.47f); lineTo(w * 0.5f, h * 0.54f); close()
    }
    drawPath(beak, Palette.OrangeDeep)
    // kaki
    listOf(w * 0.42f, w * 0.58f).forEach { fx ->
        drawRoundRect(Palette.OrangeDeep, Offset(fx - w * 0.04f, h * 0.88f), Size(w * 0.08f, h * 0.04f), CornerRadius(w * 0.02f))
    }
}

/** Balon kata maskot. */
@Composable
fun SpeechBubble(text: String, modifier: Modifier = Modifier, fontSize: Int = 22) {
    Box(
        modifier
            .background(Color.White, RoundedCornerShape(24.dp))
            .border(3.dp, Palette.Blue, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = fontSize.sp),
            color = Palette.Ink,
            textAlign = TextAlign.Center,
        )
    }
}
