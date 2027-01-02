/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.lunaris.dolby.domain.models.BandGain
import kotlin.math.roundToInt

/** In tenths of a dB, as everywhere else. */
const val MAX_GAIN = 150

private val SIDE = 16.dp
private val TOP = 12.dp
private val BOTTOM = 32.dp

/**
 * The curve of the equalizer. A tap selects a band, a drag moves it.
 * @param onChange called while dragging
 * @param onChangeFinished called at the end of a drag, to apply it
 */
@Composable
fun EqualizerCurve(
    bands: List<BandGain>,
    selected: Int,
    enabled: Boolean,
    description: String,
    onSelect: (Int) -> Unit,
    onChange: (Int, Int) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (enabled) HubColors.accent else HubColors.muted
    val grid = HubColors.track
    val muted = HubColors.muted
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = muted, fontSize = 11.sp)
    val tick by rememberUpdatedState(rememberTick())
    val select by rememberUpdatedState(onSelect)
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onChangeFinished)
    var dragged by remember { mutableStateOf(-1) }

    val gains = bands.mapIndexed { index, band ->
        key(bands.size, index) {
            animateFloatAsState(
                targetValue = band.gain.toFloat(),
                animationSpec = if (index == dragged) snap() else tween(200),
                label = "gain"
            )
        }
    }
    val path = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp)
            .semantics { contentDescription = description }
            .pointerInput(bands.size) {
                detectTapGestures { offset ->
                    select(bandAt(offset.x, size.width, SIDE.toPx(), bands.size))
                    tick()
                }
            }
            .pointerInput(bands.size, enabled) {
                if (!enabled) return@pointerInput
                var last = Int.MIN_VALUE
                detectDragGestures(
                    onDragStart = { offset ->
                        dragged = bandAt(offset.x, size.width, SIDE.toPx(), bands.size)
                        last = Int.MIN_VALUE
                        select(dragged)
                        tick()
                    },
                    onDrag = { pointer, _ ->
                        pointer.consume()
                        val half = (size.height - TOP.toPx() - BOTTOM.toPx()) / 2
                        val share = (TOP.toPx() + half - pointer.position.y) / half
                        // Steps of half a dB, the buttons are for finer ones
                        val gain = (share * MAX_GAIN / 5).roundToInt()
                            .coerceIn(-MAX_GAIN / 5, MAX_GAIN / 5) * 5
                        if (gain != last) {
                            last = gain
                            if (gain % 10 == 0) tick()
                            change(dragged, gain)
                        }
                    },
                    onDragEnd = {
                        dragged = -1
                        finish()
                    },
                    onDragCancel = {
                        dragged = -1
                        finish()
                    }
                )
            }
    ) {
        if (bands.isEmpty()) return@Canvas
        val side = SIDE.toPx()
        val top = TOP.toPx()
        val half = (size.height - top - BOTTOM.toPx()) / 2
        val step = (size.width - 2 * side) / (bands.size - 1).coerceAtLeast(1)
        val points = gains.mapIndexed { index, gain ->
            Offset(
                side + index * step,
                top + half - (gain.value / MAX_GAIN).coerceIn(-1f, 1f) * half
            )
        }

        for (line in -1..1) {
            val y = top + half + line * half
            drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        points.getOrNull(selected)?.let {
            drawLine(grid, Offset(it.x, top), Offset(it.x, top + 2 * half), 1.dp.toPx())
        }

        path.reset()
        path.moveTo(points[0].x, points[0].y)
        points.zipWithNext { from, to ->
            val middle = (from.x + to.x) / 2
            path.cubicTo(middle, from.y, middle, to.y, to.x, to.y)
        }
        drawPath(path, accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))

        // Not all labels fit with 15 or 20 bands
        val every = (bands.size + 9) / 10
        points.forEachIndexed { index, point ->
            drawCircle(accent, (if (index == selected) 8.dp else 4.dp).toPx(), point)
            if (index % every == 0) {
                val text = measurer.measure(shortFrequency(bands[index].frequency), labelStyle)
                val x = (point.x - text.size.width / 2)
                    .coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
                drawText(text, topLeft = Offset(x, size.height - text.size.height))
            }
        }
    }
}

private fun bandAt(x: Float, width: Int, side: Float, count: Int): Int =
    ((x - side) / (width - 2 * side) * (count - 1)).roundToInt().coerceIn(0, count - 1)

private fun shortFrequency(frequency: Int): String = if (frequency < 1000) {
    frequency.toString()
} else {
    "${(frequency / 100f).roundToInt() / 10f}".removeSuffix(".0") + "k"
}
