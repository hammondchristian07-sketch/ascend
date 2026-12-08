package com.ascend.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.ascend.app.R
import com.ascend.app.game.Tone

object C {
    val Ink = Color(0xFF060A13)
    val Nav = Color(0xFF070D19)
    val Field = Color(0xFF0A1222)
    val Track = Color(0xFF1A2234)
    val Text = Color(0xFFE6F1FF)
    val Soft = Color(0xFFB8C7DA)
    val Muted = Color(0xFF7F93AD)
    val Cyan = Color(0xFF3FD8FF)
    val CyanDeep = Color(0xFF1C8FB8)
    val Gold = Color(0xFFFFD166)
    val Red = Color(0xFFFF6B7A)
    val RedDeep = Color(0xFFC2304A)
    val Line = Color(0x733FD8FF) // cyan at 45%
    val Hair = Color(0x1F3FD8FF) // cyan at 12%

    val WindowFill = Brush.verticalGradient(listOf(Color(0x8C142C48), Color(0xE608101E)))
    val Backdrop = Brush.radialGradient(
        colors = listOf(Color(0xFF10284A), Ink),
        center = androidx.compose.ui.geometry.Offset(540f, -200f),
        radius = 1400f,
    )
    val XpBar = Brush.horizontalGradient(listOf(CyanDeep, Cyan))
    val HpBar = Brush.horizontalGradient(listOf(RedDeep, Red))

    fun tone(t: Tone) = when (t) {
        Tone.INFO -> Cyan
        Tone.GOLD -> Gold
        Tone.DANGER -> Red
    }
}

val Rajdhani = FontFamily(
    Font(R.font.rajdhani_600, FontWeight.SemiBold),
    Font(R.font.rajdhani_700, FontWeight.Bold),
)

@Composable
fun AscendTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.Cyan,
            onPrimary = Color(0xFF04121F),
            background = C.Ink,
            surface = C.Field,
            onSurface = C.Text,
            onBackground = C.Text,
            error = C.Red,
        ),
        content = content,
    )
}
