package com.weatherglyph.toy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.weatherglyph.toy.R

/** The colours of "The phone app" in design/weather-glyph-ui-v1.html. */
internal object Palette {
    val background = Color(0xFF0C0C0D)
    val foreground = Color(0xFFF4F4F2)
    val muted = Color(0xFFB0B0B5)
    val surface = Color(0xFF1A1A1C)
    val border = Color(0xFF3A3A3E)
    val radio = Color(0xFF8A8A90)
    val divider = Color(0xFF29292C)
    val red = Color(0xFFFF4A4A)
}

private val Geist = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
)

private fun style(size: Int, line: Int) = TextStyle(
    fontFamily = Geist,
    fontSize = size.sp,
    lineHeight = line.sp,
    color = Palette.foreground,
    // As CSS places a line: the text in the middle of its line height.
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

internal object Type {
    val title = style(24, 32).copy(
        fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em, lineBreak = LineBreak.Heading,
    )
    val body = style(16, 24)
    val medium = body.copy(fontWeight = FontWeight.Medium)
    val small = style(14, 20).copy(color = Palette.muted)
}

/** The only steps used for padding and gaps. */
internal object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 16.dp
    val l = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/** Always dark, as designed. Material parts are only used by the test tools. */
@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Palette.foreground,
        onPrimary = Palette.background,
        secondaryContainer = Palette.border,
        onSecondaryContainer = Palette.foreground,
        background = Palette.background,
        onBackground = Palette.foreground,
        surface = Palette.background,
        onSurface = Palette.foreground,
        onSurfaceVariant = Palette.muted,
    ),
    typography = Typography(
        // No colour, so that Material buttons can set their own.
        bodyLarge = Type.body.copy(color = Color.Unspecified),
        bodyMedium = Type.small.copy(color = Color.Unspecified),
        labelLarge = Type.small.copy(color = Color.Unspecified, fontWeight = FontWeight.Medium),
    ),
    content = content,
)
