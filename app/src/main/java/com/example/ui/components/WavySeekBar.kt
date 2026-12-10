package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun WavySeekBar(
    progress: Float,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    thumbColor: Color,
    onSeekPreview: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }

    val displayProgress = (if (isDragging) dragFraction else progress).coerceIn(0f, 1f)

    val waveAmplitude by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "wave_amplitude"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "wave_phase")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase_shift"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .testTag("wavy_seek_bar")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    dragFraction = fraction
                    onSeekPreview(fraction)
                    onSeekFinished(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = fraction
                        onSeekPreview(fraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = fraction
                        onSeekPreview(fraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        onSeekFinished(dragFraction)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
    ) {
        val centerY = size.height / 2f
        val thumbHalfWidth = 3.dp.toPx()
        val usableWidth = (size.width - thumbHalfWidth * 2).coerceAtLeast(1f)
        val thumbX = thumbHalfWidth + usableWidth * displayProgress
        val trackStroke = 4.dp.toPx()

        // 1. Inactive straight glass track (Apple Music clean rail)
        if (thumbX < size.width - thumbHalfWidth) {
            drawLine(
                color = inactiveColor,
                start = Offset(thumbX + 4.dp.toPx(), centerY),
                end = Offset(size.width - thumbHalfWidth, centerY),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round
            )
        }

        // 2. Active PixelPlay expressive sinusoidal wave track
        val activeEndX = (thumbX - 4.dp.toPx()).coerceAtLeast(thumbHalfWidth)
        if (activeEndX > thumbHalfWidth) {
            val maxAmpPx = 4.5.dp.toPx() * waveAmplitude
            val wavelengthPx = 28.dp.toPx()
            val path = Path()
            val stepPx = 3f
            var x = thumbHalfWidth
            var started = false
            while (x <= activeEndX) {
                val angle = ((x - thumbHalfWidth) / wavelengthPx) * (2f * PI.toFloat()) - phase
                val y = centerY + sin(angle) * maxAmpPx
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
                x += stepPx
            }
            val endAngle = ((activeEndX - thumbHalfWidth) / wavelengthPx) * (2f * PI.toFloat()) - phase
            path.lineTo(activeEndX, centerY + sin(endAngle) * maxAmpPx)

            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
            )
        }

        // 3. Expressive vertical pill thumb (PixelPlay M3 Expressive)
        val thumbHeight = if (isDragging) 24.dp.toPx() else 18.dp.toPx()
        val thumbWidth = if (isDragging) 7.dp.toPx() else 5.5.dp.toPx()
        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(thumbX - thumbWidth / 2f, centerY - thumbHeight / 2f),
            size = Size(thumbWidth, thumbHeight),
            cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f)
        )
    }
}
