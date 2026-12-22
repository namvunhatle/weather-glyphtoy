package com.weatherglyph.toy.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.Forecast
import com.weatherglyph.toy.core.Renderer
import com.weatherglyph.toy.core.View
import com.weatherglyph.toy.core.Weather
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val FRAME_MS = 66L

/**
 * The matrix as paint() in the design draws it, from [Renderer]. It only moves while [animate] is
 * true, the app is in front and the picture is on screen. A null [description] is decoration.
 */
@Composable
internal fun Matrix(
    weather: Weather?,
    description: String?,
    modifier: Modifier = Modifier,
    view: View = View.NOW,
    animate: Boolean = false,
) {
    var seconds by remember { mutableDoubleStateOf(0.0) }
    var onScreen by remember { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val moving = animate && onScreen
    LaunchedEffect(moving, lifecycle) {
        if (!moving) {
            seconds = 0.0
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(FRAME_MS)
                seconds += FRAME_MS / 1000.0
            }
        }
    }
    Canvas(
        modifier
            .aspectRatio(1f)
            .onGloballyPositioned { onScreen = !it.boundsInWindow().isEmpty }
            .semantics {
                if (description != null) {
                    contentDescription = description
                    role = Role.Image
                }
            },
    ) {
        val frame = Renderer.frame(weather, view, Renderer.STILL_TIME + seconds)
        val pad = size.width * 0.05f
        val unit = (size.width - 2 * pad) / Renderer.SIZE
        drawCircle(Color.Black)
        for (y in 0 until Renderer.SIZE) for (x in 0 until Renderer.SIZE) {
            if (!Renderer.inCircle(x, y)) continue
            val value = frame[y * Renderer.SIZE + x]
            val level = (30 + value * 222).roundToInt()
            drawCircle(
                Color(level, level, level - if (value > 0) 4 else 0),
                radius = unit * 0.4f,
                center = Offset(pad + (x + 0.5f) * unit, pad + (y + 0.5f) * unit),
            )
        }
    }
}

/** The 5×5 icon of [condition], read back from the first row of the renderer's "next hours" frame. */
@Composable
internal fun MiniIcon(condition: Condition, modifier: Modifier = Modifier) {
    val frame = remember(condition) {
        Renderer.frame(Weather(condition, 0, listOf(Forecast(condition, 0)), 0, 0), View.NEXT)
    }
    Canvas(modifier.aspectRatio(1f)) {
        val unit = size.width / 5
        for (y in 0 until 5) for (x in 0 until 5) {
            if (frame[(3 + y) * Renderer.SIZE + 5 + x] > 0) {
                drawCircle(Palette.foreground, unit * 0.4f, Offset((x + 0.5f) * unit, (y + 0.5f) * unit))
            }
        }
    }
}
