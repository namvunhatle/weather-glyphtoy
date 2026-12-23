package com.weatherglyph.toy.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleStartEffect
import com.weatherglyph.toy.core.Art
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.core.Scheduler
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.core.ToyController
import com.weatherglyph.toy.core.View
import com.weatherglyph.toy.core.Weather
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The toy's pictures. None, unless the app provides them from its ArtStore. */
val LocalArt = staticCompositionLocalOf<(Condition) -> Art?> { { null } }

/**
 * The LED values the toy would send now, made by the toy's own [ToyController]: the same intro once when the
 * screen opens or comes back, then the same still frame.
 */
@Composable
internal fun toyFrame(
    weather: Weather?,
    view: View,
    motion: Boolean,
    show: Show = Show.BOTH,
    device: Device = Device.PHONE_3,
): IntArray {
    val art = LocalArt.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(weather)
    val moves by rememberUpdatedState(motion)
    val shown by rememberUpdatedState(show)
    // The lifecycle effect outlives a change of view.
    val wanted by rememberUpdatedState(view)
    var frame by remember { mutableStateOf(IntArray(device.pixels)) }
    val toy = remember {
        val scheduler = object : Scheduler {
            // Counts the waits, so that it runs on the same clock as they do.
            private var time = 0L
            private var job: Job? = null
            override fun now() = time
            override fun post(delayMs: Long, action: () -> Unit) {
                job = scope.launch {
                    delay(delayMs)
                    time += delayMs
                    action()
                }
            }
            override fun cancel() {
                job?.cancel()
            }
        }
        ToyController(
            scheduler, { latest }, { moves }, { frame = it }, art = art, show = { shown }, device = device,
        )
    }
    // Like a long press on the toy.
    fun turnToView() {
        while (toy.view != wanted) toy.nextView()
    }
    LifecycleStartEffect(toy) {
        toy.start()
        turnToView()
        onStopOrDispose { toy.stop() }
    }
    LaunchedEffect(view) { turnToView() }
    LaunchedEffect(weather, show) { toy.dataChanged() }
    return frame
}

/**
 * The matrix as paint() in the design draws it, or with square lights as on the Phone (4a) Pro. With
 * [onClick] it is a button, named by [clickLabel].
 */
@Composable
internal fun Matrix(
    weather: Weather?,
    description: String,
    motion: Boolean,
    modifier: Modifier = Modifier,
    view: View = View.NOW,
    clickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    show: Show = Show.BOTH,
    device: Device = Device.PHONE_3,
) {
    val frame = toyFrame(weather, view, motion, show, device)
    val click = if (onClick == null) {
        Modifier
    } else {
        Modifier.clip(CircleShape).clickable(onClickLabel = clickLabel, onClick = onClick)
    }
    Canvas(
        modifier.aspectRatio(1f).then(click).semantics {
            contentDescription = description
            role = if (onClick == null) Role.Image else Role.Button
        },
    ) {
        if (device == Device.PHONE_4A_PRO) {
            squares(frame)
            return@Canvas
        }
        val pad = size.width * 0.05f
        val unit = (size.width - 2 * pad) / Renderer.SIZE
        drawCircle(Color.Black)
        for (y in 0 until Renderer.SIZE) for (x in 0 until Renderer.SIZE) {
            if (!Renderer.inCircle(x, y)) continue
            val value = frame[y * Renderer.SIZE + x].toFloat() / Renderer.MAX_LED
            val level = (30 + value * 222).roundToInt()
            drawCircle(
                Color(level, level, level - if (value > 0) 4 else 0),
                radius = unit * 0.4f,
                center = Offset(pad + (x + 0.5f) * unit, pad + (y + 0.5f) * unit),
            )
        }
    }
}

private fun DrawScope.squares(frame: IntArray) {
    val device = Device.PHONE_4A_PRO
    // A cell of 1 in a disc 15.1 across.
    val cell = size.width / 15.1f
    val edge = (size.width - device.size * cell) / 2
    drawCircle(Color.Black)
    for (y in 0 until device.size) for (x in 0 until device.size) {
        if (!device.inCircle(x, y)) continue
        val level = (28 + frame[y * device.size + x].toFloat() / Renderer.MAX_LED * 227).roundToInt()
        drawRect(
            Color(level, level, level),
            topLeft = Offset(edge + (x + 0.07f) * cell, edge + (y + 0.07f) * cell),
            size = Size(cell * 0.86f, cell * 0.86f),
        )
    }
}
