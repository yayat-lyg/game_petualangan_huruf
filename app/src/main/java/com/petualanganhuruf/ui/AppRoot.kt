package com.petualanganhuruf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.petualanganhuruf.ui.components.BigButton
import com.petualanganhuruf.ui.components.Mascot
import com.petualanganhuruf.ui.components.MascotMood
import com.petualanganhuruf.ui.screens.BalloonScreen
import com.petualanganhuruf.ui.screens.ChildProgressScreen
import com.petualanganhuruf.ui.screens.GameScreen
import com.petualanganhuruf.ui.screens.HomeScreen
import com.petualanganhuruf.ui.screens.LearnScreen
import com.petualanganhuruf.ui.screens.ParentGateScreen
import com.petualanganhuruf.ui.screens.ParentScreen
import com.petualanganhuruf.ui.screens.PlayMenuScreen
import com.petualanganhuruf.ui.screens.WordBookScreen
import com.petualanganhuruf.ui.theme.Palette

@Composable
fun AppRoot(vm: AppViewModel) {
    val screen = vm.current
    BackHandler(enabled = vm.backStack.size > 1) { vm.back() }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
            label = "screen",
        ) { s ->
            when (s) {
                Screen.Home -> HomeScreen(vm)
                Screen.Learn -> LearnScreen(vm)
                Screen.PlayMenu -> PlayMenuScreen(vm)
                is Screen.Game -> if (s.type == com.petualanganhuruf.data.GameType.BALLOON) BalloonScreen(vm) else GameScreen(vm, s.type)
                Screen.WordBook -> WordBookScreen(vm)
                Screen.ChildProgress -> ChildProgressScreen(vm)
                Screen.ParentGate -> ParentGateScreen(vm)
                Screen.Parent -> ParentScreen(vm)
            }
        }
        if (vm.restDue && screen !is Screen.Parent && screen !is Screen.ParentGate) {
            RestOverlay(onRest = vm::acceptRest, onContinue = vm::continueAfterRest)
        }
    }
}

/** Ajakan istirahat yang lembut — tidak memaksa dan tanpa hukuman. */
@Composable
private fun RestOverlay(onRest: () -> Unit, onContinue: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC3B3355))
            .clickable(remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .padding(24.dp)
                .widthIn(max = 520.dp)
                .background(Palette.Cream, androidx.compose.foundation.shape.RoundedCornerShape(36.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Mascot(MascotMood.SLEEPY, size = 140.dp)
            Text(
                "Waktunya istirahat! 😴",
                style = MaterialTheme.typography.headlineMedium,
                color = Palette.Ink,
                textAlign = TextAlign.Center,
            )
            Text(
                "Kiko juga mau istirahat. Kita main lagi nanti, ya!",
                style = MaterialTheme.typography.titleMedium,
                color = Palette.InkSoft,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            BigButton("Oke, istirahat", Palette.Mint, Modifier.fillMaxWidth(), emoji = "🌙", onClick = onRest)
            BigButton("Main sebentar lagi", Palette.Lemon, Modifier.fillMaxWidth(), fontSize = 18, minHeight = 64.dp, onClick = onContinue)
        }
    }
}
