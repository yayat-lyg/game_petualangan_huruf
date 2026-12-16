package com.petualanganhuruf.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.petualanganhuruf.R

object Palette {
    val Cream = Color(0xFFFFF6E9)
    val Sky = Color(0xFFDDF1FF)
    val Pink = Color(0xFFFFC6D9)
    val PinkDeep = Color(0xFFFF6F91)
    val Blue = Color(0xFFA8DCFF)
    val BlueDeep = Color(0xFF4A9FE0)
    val Mint = Color(0xFFBFF0D4)
    val MintDeep = Color(0xFF3DBB7A)
    val Lemon = Color(0xFFFFE89A)
    val Orange = Color(0xFFFFC48C)
    val OrangeDeep = Color(0xFFFF9E5E)
    val Lilac = Color(0xFFE6D9FF)
    val LilacDeep = Color(0xFF9A7BE8)
    val Ink = Color(0xFF3B3355)
    val InkSoft = Color(0xFF6E6788)
    val White = Color(0xFFFFFFFF)

    /** Warna huruf yang bergantian agar huruf terlihat ceria. */
    val letterColors = listOf(
        Color(0xFFFF6F91), Color(0xFF4A9FE0), Color(0xFF3DBB7A),
        Color(0xFFFF9E5E), Color(0xFF9A7BE8), Color(0xFFE8B500),
    )

    fun letterColor(c: Char): Color = letterColors[(c.uppercaseChar() - 'A').coerceAtLeast(0) % letterColors.size]

    val skyGradient = Brush.verticalGradient(listOf(Color(0xFFD7EEFF), Color(0xFFFFF6E9)))
    val warmGradient = Brush.verticalGradient(listOf(Color(0xFFFFE7F0), Color(0xFFFFF6E9)))
    val mintGradient = Brush.verticalGradient(listOf(Color(0xFFD9F7E6), Color(0xFFFFF8EC)))
    val lilacGradient = Brush.verticalGradient(listOf(Color(0xFFEDE4FF), Color(0xFFFFF6E9)))
}

val Andika = FontFamily(
    Font(R.font.andika_regular, FontWeight.Normal),
    Font(R.font.andika_bold, FontWeight.Bold),
)

private val typography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        displayMedium = t.displayMedium.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        displaySmall = t.displaySmall.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        headlineLarge = t.headlineLarge.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        headlineMedium = t.headlineMedium.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        titleSmall = t.titleSmall.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        bodyLarge = t.bodyLarge.copy(fontFamily = Andika, fontSize = 18.sp),
        bodyMedium = t.bodyMedium.copy(fontFamily = Andika, fontSize = 16.sp),
        bodySmall = t.bodySmall.copy(fontFamily = Andika),
        labelLarge = t.labelLarge.copy(fontFamily = Andika, fontWeight = FontWeight.Bold, fontSize = 18.sp),
        labelMedium = t.labelMedium.copy(fontFamily = Andika, fontWeight = FontWeight.Bold),
        labelSmall = t.labelSmall.copy(fontFamily = Andika),
    )
}

/** Gaya huruf raksasa: tanpa padding font agar huruf tepat di tengah kotaknya. */
fun giantLetterStyle(size: Float, color: Color) = TextStyle(
    fontFamily = Andika,
    fontWeight = FontWeight.Bold,
    fontSize = size.sp,
    lineHeight = (size * 1.0f).sp,
    color = color,
    platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
        alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
        trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
    ),
)

@Composable
fun PetualanganTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.PinkDeep,
            onPrimary = Palette.White,
            secondary = Palette.BlueDeep,
            tertiary = Palette.MintDeep,
            background = Palette.Cream,
            surface = Palette.White,
            onSurface = Palette.Ink,
            onBackground = Palette.Ink,
            surfaceVariant = Palette.Sky,
        ),
        typography = typography,
        content = content,
    )
}
