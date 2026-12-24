package com.voiceinput.assistant.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** A bar with round ends, centred on [x] and on the middle of the canvas. */
private fun DrawScope.bar(x: Float, width: Float, height: Float, color: Color) {
    val tall = height.coerceAtLeast(width)
    drawRoundRect(color, Offset(x - width / 2, (size.height - tall) / 2), Size(width, tall), CornerRadius(width / 2))
}

/** The four bars of the app icon. */
@Composable
fun Mark(size: Dp, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        val width = this.size.width * 0.16f
        listOf(0.45f, 0.65f, 0.9f, 0.6f).forEachIndexed { i, height ->
            bar(this.size.width * (0.125f + 0.25f * i), width, this.size.height * height, color)
        }
    }
}

/**
 * The bars of the icon, made by the voice. New ones come in from the right and wander off to the left.
 * While [waiting], calm and even ones take their place.
 */
@Composable
fun VoiceBars(
    level: () -> Float,
    waiting: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val currentLevel by rememberUpdatedState(level)
    val currentWaiting by rememberUpdatedState(waiting)
    val heights = remember { ArrayDeque<Float>() }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        var since = 0f
        var made = 0
        while (true) {
            withFrameNanos { now ->
                since += (now - last) / NANOS_PER_BAR
                last = now
                while (since >= 1) {
                    since -= 1
                    made++
                    heights.addFirst(if (currentWaiting) 0.22f + 0.16f * sin(made * PI / 4).toFloat() else currentLevel())
                    if (heights.size > MAX_BARS) heights.removeLast()
                }
                progress = since
            }
        }
    }

    Canvas(modifier.fillMaxWidth().height(height).clearAndSetSemantics {}) {
        val width = 5.dp.toPx()
        val step = 10.dp.toPx()
        val count = (size.width / step).toInt()
        // Read here so that every frame redraws.
        val moved = progress
        for (i in 0..count) {
            val x = size.width - width / 2 - (i + moved) * step
            if (x < width / 2) break
            val made = heights.getOrElse(i) { 0f }
            // The newest one grows out of a dot. The oldest ones fade away.
            val grown = if (i == 0) made * moved else made
            val alpha = ((x / size.width) * 2.5f).coerceIn(0.08f, 1f)
            bar(x, width, size.height * grown, color.copy(alpha = alpha))
        }
    }
}

private const val NANOS_PER_BAR = 80_000_000f
private const val MAX_BARS = 200

/** How far along the guide is: one bar for each step, tall when it has been reached. */
@Composable
fun StepBars(step: Int, count: Int, modifier: Modifier = Modifier) {
    val reached by animateFloatAsState(step.toFloat(), label = "step")
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier.size(width = (count * 12).dp, height = 28.dp)
            .semantics { contentDescription = "Step ${step + 1} of $count" }
    ) {
        for (i in 0 until count) {
            val tall = (reached - i + 1).coerceIn(0f, 1f)
            val height = size.height * (0.3f + 0.7f * tall * listOf(0.55f, 0.75f, 1f, 0.7f, 0.9f)[i % 5])
            bar((i * 12 + 4).dp.toPx(), 6.dp.toPx(), height, if (tall > 0.5f) on else off)
        }
    }
}
