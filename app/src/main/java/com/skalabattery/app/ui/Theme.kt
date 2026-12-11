package com.skalabattery.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFF7CE46)
val Bg = Color(0xFF000000)
val CardBg = Color(0xFF181818)
val Raised = Color(0xFF262626)
val TextHi = Color(0xFFF4F4F4)
val TextDim = Color(0xFF9A9A9A)
val GoodGreen = Color(0xFF5BD68A)
val BadRed = Color(0xFFFF6B5E)

@Composable
fun SkalaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color.Black,
            secondary = Accent,
            onSecondary = Color.Black,
            background = Bg,
            onBackground = TextHi,
            surface = CardBg,
            onSurface = TextHi,
            surfaceVariant = Raised,
            onSurfaceVariant = TextDim,
            surfaceContainer = CardBg,
            secondaryContainer = Raised,
            onSecondaryContainer = Accent,
            outline = Raised,
            error = BadRed,
        ),
        content = content,
    )
}

/** Green when healthy, yellow when worn, red when badly worn. */
fun healthColor(pct: Int?): Color = when {
    pct == null -> TextDim
    pct >= 80 -> GoodGreen
    pct >= 60 -> Accent
    else -> BadRed
}
