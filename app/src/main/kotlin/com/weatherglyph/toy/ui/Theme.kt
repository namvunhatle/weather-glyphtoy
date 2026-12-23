package com.weatherglyph.toy.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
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

/** 0xProto: monospaced, so the two weights take the same width and nothing shifts when a choice changes. */
private val Mono = FontFamily(
    Font(R.font.zero_x_proto_regular, FontWeight.Normal),
    Font(R.font.zero_x_proto_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int) = TextStyle(
    fontFamily = Mono,
    fontSize = size.sp,
    lineHeight = line.sp,
    color = Palette.foreground,
    fontSynthesis = FontSynthesis.None,
    // No programming ligatures: "->" stays two characters.
    fontFeatureSettings = "'liga' 0, 'calt' 0",
    // As CSS places a line: the text in the middle of its line height.
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

internal object Type {
    val title = style(22, 32).copy(fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading)
    val body = style(15, 24)
    val medium = body.copy(fontWeight = FontWeight.Bold)
    val small = style(12, 16).copy(color = Palette.muted)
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
        labelLarge = Type.small.copy(color = Color.Unspecified),
    ),
    content = content,
)
