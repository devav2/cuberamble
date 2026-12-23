package com.cuberamble.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cuberamble.app.AppModel
import com.cuberamble.app.Screen

@Composable
fun CuberambleApp(model: AppModel = viewModel()) {
    MaterialTheme(colorScheme = darkColorScheme(background = Ink.Ground, surface = Ink.Ground, primary = Ink.Accent)) {
        BackHandler(enabled = model.canGoBack) { model.back() }
        androidx.compose.runtime.CompositionLocalProvider(LocalCubeView provides CubeViewSettings(showHidden = false, follow = true, arrowScale = model.arrowScale)) {
        Box(Modifier.fillMaxSize().background(Ink.Ground)) {
            when (val s = model.screen) {
                Screen.Home -> HomeScreen(model)
                Screen.Scan -> ScanScreen(model)
                Screen.Check -> CheckScreen(model)
                Screen.Solution -> SolutionScreen(model)
                Screen.Coach -> CoachScreen(model)
                Screen.Learn -> LearnScreen(model)
                Screen.Notation -> NotationScreen(model)
                is Screen.Lesson -> LessonScreen(model, s.lesson)
                Screen.Journeys -> JourneysScreen(model)
                Screen.PickPieces -> PickPiecesScreen(model)
                Screen.Timer -> TimerScreen(model)
                Screen.Stats -> StatsScreen(model)
                Screen.ScrambleGuide -> ScrambleGuideScreen(model)
                is Screen.Journey -> JourneyScreen(model, s.trip)
                Screen.Speed -> SpeedScreen(model)
                Screen.Settings -> SettingsScreen(model)
                is Screen.StepDemo -> StepDemoScreen(model, s.n, s.step)
                Screen.Method -> MethodScreen(model)
                is Screen.Trainer -> TrainerScreen(model, s.set)
                is Screen.Drill -> DrillScreen(model, s.set)
            }
        }
        }
    }
}

/** Standard page frame: dark ground, safe insets, 20dp side margins. */
@Composable
fun Page(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) { content() }
}

@Composable
fun BottomNav(active: Int, model: AppModel) {
    Row(
        Modifier.fillMaxWidth().background(Ink.Surface).navigationBarsPadding().height(76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavItem("Solve", Glyph.Cube, active == 0, Modifier.weight(1f)) { model.home() }
        NavItem("Learn", Glyph.Book, active == 1, Modifier.weight(1f)) { model.tab(Screen.Learn) }
        NavItem("Speed", Glyph.Bolt, active == 2, Modifier.weight(1f)) { model.tab(Screen.Speed) }
        NavItem("Time", Glyph.Clock, active == 3, Modifier.weight(1f)) { model.tab(Screen.Timer) }
    }
}

@Composable
private fun NavItem(label: String, glyph: Glyph, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(76.dp).clickable(role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .width(60.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (active) Ink.Accent else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) { GlyphIcon(glyph, if (active) Ink.OnAccent else Ink.Muted, 20.dp) }
        Text(label, style = bodyStyle(13, if (active) FontWeight.Bold else FontWeight.SemiBold, if (active) Ink.Text else Ink.Muted))
    }
}

@Composable
fun Dot(colour: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(colour))
}
