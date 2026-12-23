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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import com.weatherglyph.toy.core.Device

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

    // Only on the Phone (4a) Pro.
    val plate = Color(0xFF1D1D20)
    val island = Color(0xFF1B1B1E)
    val hole = Color(0xFF0A0A0B)
    val red = Color(0xFF8F2323)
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
 * The top of the back of the phone, full width and fading out at the bottom. The Phone (3) is in simple shapes
 * of our own. The Phone (4a) Pro is our own simplified drawing, with its layout based on the pictures in
 * Nothing's Glyph Matrix Developer Kit. It is decoration, so TalkBack hears only the [matrix], which is put
 * where the phone has it.
 */
@Composable
internal fun PhoneBack(device: Device, modifier: Modifier = Modifier, matrix: @Composable (Modifier) -> Unit) {
    val small = device == Device.PHONE_4A_PRO
    val height = if (small) SMALL_HEIGHT else HEIGHT
    val left = if (small) WIDTH / 2 - SMALL_MATRIX_R else x(MATRIX_X) - long(MATRIX_R)
    val top = if (small) SMALL_MATRIX_Y - SMALL_MATRIX_R else y(MATRIX_Y) - long(MATRIX_R)
    val across = 2 * if (small) SMALL_MATRIX_R else long(MATRIX_R)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val unit = maxWidth / WIDTH
        Box(Modifier.fillMaxWidth().height(unit * height).clipToBounds().testTag("phone-back")) {
            Canvas(Modifier.fillMaxSize()) {
                scale(size.width / WIDTH, Offset.Zero) { if (small) smallPhone() else phone() }
            }
            matrix(Modifier.offset(unit * left, unit * top).size(unit * across))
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

// The Phone (4a) Pro, as approved: a drawing 560 wide, its matrix in the middle of the screen.
private const val SMALL_HEIGHT = 352f
private const val SMALL_MATRIX_Y = 194f
private const val SMALL_MATRIX_R = 88f

/** Where the drawing's matrix is, and how far left that puts the drawing. */
private const val SMALL_RING_X = 389f
private const val SMALL_LEFT = WIDTH / 2 - SMALL_RING_X

/** The raised part around the cameras. */
private const val CAMERA_BAR =
    "M130 81H389A115 115 0 0 1 389 310C340 310 325 316 310 340S275 394 232 394H128A73 73 0 0 1 66 280" +
        "C76 262 72 215 66 200A74 74 0 0 1 130 81Z"

private fun DrawScope.smallPhone() {
    translate(left = SMALL_LEFT) {
        fun box(x: Float, y: Float, w: Float, h: Float, r: Float, fill: Color, edge: Color) {
            drawRoundRect(fill, Offset(x, y), Size(w, h), CornerRadius(r))
            drawRoundRect(edge, Offset(x, y), Size(w, h), CornerRadius(r), style = Thin)
        }
        fun disc(x: Float, y: Float, r: Float, fill: Color?, edge: Color = Back.line) {
            if (fill != null) drawCircle(fill, r, Offset(x, y))
            drawCircle(edge, r, Offset(x, y), style = Thin)
        }
        box(0f, 24f, 560f, 1196f, 88f, Back.frame, Back.frameEdge)
        box(26f, 52f, 506f, 372f, 103f, Back.plate, Back.line)
        val bar = PathParser().parsePathString(CAMERA_BAR).toPath()
        drawPath(bar, Back.hub)
        drawPath(bar, Back.line, style = Thin)
        box(74f, 98f, 118f, 118f, 59f, Back.island, Back.line)
        disc(133f, 157f, 36f, Back.hole)
        disc(133f, 157f, 13f, null)
        box(74f, 260f, 217f, 116f, 58f, Back.island, Back.line)
        disc(133f, 318f, 36f, Back.hole)
        disc(232f, 318f, 36f, Back.hole)
        disc(242f, 125f, 14f, Back.island)
        disc(242f, 188f, 22f, Back.island)
        drawRoundRect(Back.red, Offset(470f, 291f), Size(27f, 27f), CornerRadius(2f))
        disc(SMALL_RING_X, SMALL_MATRIX_Y, 102f, Back.matrix, Back.rim)
    }
    // Fades into the page from 60% to 73% of the drawing, which is 480 high.
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Palette.background), startY = 288f, endY = 350f),
        Offset(0f, 288f),
        Size(WIDTH, SMALL_HEIGHT - 288f + 1f),
    )
}
