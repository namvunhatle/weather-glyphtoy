package com.weatherglyph.toy.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag

/** Every colour of the drawn back of the phone. */
private object Back {
    val frame = Color(0xFF26262A)
    val frameEdge = Color(0xFF4A4A51)
    val body = Color(0xFF161618)
    val line = Color(0xFF3A3A41)
    val part = Color(0xFF34343A)
    val arc = Color(0xFF1C1C1F)
    val disc = Color(0xFF1F1F23)
    val hub = Color(0xFF0C0C0D)
    val screw = Color(0xFF26262A)
    val rim = Color(0xFF44444B)
    val cameraOuter = Color(0xFF060607)
    val cameraMiddle = Color(0xFF0E0E11)
    val cameraMiddleEdge = Color(0xFF26262B)
    val lens = Color(0xFF1B1B22)
    val lensEdge = Color(0xFF2E2E36)
    val matrix = Color(0xFF000000)
}

// The drawing is 360 wide and 340 high. The phone is larger than that and cut off.
private const val WIDTH = 360f
private const val HEIGHT = 340f

/** The phone's width, and where the drawing's left and top edges fall on it, in phone widths. */
private const val PHONE = 520f
private const val LEFT = 0.345f
private const val TOP = 24f

private fun x(u: Float) = (u - LEFT) * PHONE
private fun y(v: Float) = TOP + v * PHONE
private fun long(r: Float) = r * PHONE

// The Glyph Matrix on the phone.
private const val MATRIX_X = 0.80f
private const val MATRIX_Y = 0.205f
private const val MATRIX_R = 0.148f
private const val BEZEL_R = 0.152f

/**
 * The top of the back of a Phone (3) in simple shapes of our own, full width and fading out at the bottom.
 * It is decoration, so TalkBack hears only the [matrix], which is put where the phone has it.
 */
@Composable
internal fun PhoneBack(modifier: Modifier = Modifier, matrix: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val unit = maxWidth / WIDTH
        Box(Modifier.fillMaxWidth().height(unit * HEIGHT).clipToBounds().testTag("phone-back")) {
            Canvas(Modifier.fillMaxSize()) { scale(size.width / WIDTH, Offset.Zero) { phone() } }
            matrix(
                Modifier.offset(unit * (x(MATRIX_X) - long(MATRIX_R)), unit * (y(MATRIX_Y) - long(MATRIX_R)))
                    .size(unit * (2 * long(MATRIX_R))),
            )
        }
    }
}

private val Thin = Stroke(1.25f)

private fun DrawScope.circle(u: Float, v: Float, r: Float, fill: Color, edge: Color = Back.part) {
    val center = Offset(x(u), y(v))
    drawCircle(fill, long(r), center)
    drawCircle(edge, long(r), center, style = Thin)
}

private fun DrawScope.line(u: Float, v: Float, toU: Float, toV: Float) =
    drawLine(Back.line, Offset(x(u), y(v)), Offset(x(toU), y(toV)), Thin.width)

private fun DrawScope.plate(u: Float, v: Float, w: Float, h: Float, r: Float, fill: Color, edge: Color) {
    val at = Offset(x(u), y(v))
    val size = Size(long(w), long(h))
    drawRoundRect(fill, at, size, CornerRadius(long(r)))
    drawRoundRect(edge, at, size, CornerRadius(long(r)), style = Thin)
}

private fun DrawScope.camera(u: Float, v: Float, r: Float) {
    circle(u, v, r, Back.cameraOuter, Back.rim)
    circle(u, v, r * 0.62f, Back.cameraMiddle, Back.cameraMiddleEdge)
    circle(u, v, r * 0.22f, Back.lens, Back.lensEdge)
}

private fun DrawScope.phone() {
    plate(0f, 0f, 1f, 2.14f, 0.115f, Back.frame, Back.frameEdge)
    plate(0.038f, 0.038f, 0.924f, 2.06f, 0.085f, Back.body, Back.line)
    line(0.038f, 0.36f, 0.962f, 0.36f)
    line(0.038f, 0.66f, 0.80f, 0.66f)
    line(0.34f, 0.36f, 0.34f, 2f)
    line(0.65f, 0.36f, 0.65f, 2f)
    // The half circle right of the last line.
    val arcAt = Offset(x(0.35f), y(0.36f))
    val arcSize = Size(long(0.60f), long(0.60f))
    drawArc(Back.arc, -90f, 180f, false, arcAt, arcSize)
    drawArc(Back.line, -90f, 180f, false, arcAt, arcSize, style = Thin)
    drawRoundRect(
        Back.line, Offset(x(0.875f), y(0.385f)), Size(long(0.055f), long(0.055f)), CornerRadius(2f), style = Thin,
    )
    circle(0.9025f, 0.4125f, 0.008f, Back.part)
    circle(0.93f, 0.075f, 0.012f, Back.screw)
    circle(0.34f, 0.075f, 0.012f, Back.screw)
    circle(0.495f, 0.2f, 0.142f, Back.disc)
    circle(0.495f, 0.2f, 0.022f, Back.hub)
    camera(0.13f, 0.23f, 0.085f)
    camera(0.19f, 0.51f, 0.095f)
    camera(0.495f, 0.51f, 0.095f)
    circle(MATRIX_X, MATRIX_Y, BEZEL_R, Back.matrix, Back.rim)
    // Fades into the page from 80% down.
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Palette.background), startY = HEIGHT * 0.8f, endY = HEIGHT),
        Offset(0f, HEIGHT * 0.8f),
        Size(WIDTH, HEIGHT * 0.2f + 1f),
    )
}
