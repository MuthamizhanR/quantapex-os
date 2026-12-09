package com.quantapex.os.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Optimized Institutional Terminal Rendering Primitives.
 * Replaces continuous infinite border-beam transitions with zero-overhead static terminal hairlines
 * while keeping on-demand loading indicators (ApexThinkingOrbs) strictly scoped to active tasks.
 */

fun Modifier.apexBorderBeam(
    enabled: Boolean = true,
    beamColor: Color,
    cornerRadius: Dp = 8.dp,
    strokeWidth: Dp = 1.5.dp,
    durationMs: Int = 3600
): Modifier {
    if (!enabled) return this
    return this.drawWithContent {
        drawContent()
        val radiusPx = cornerRadius.toPx()
        drawRoundRect(
            color = beamColor.copy(alpha = 0.75f),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = strokeWidth.toPx())
        )
    }
}

fun Modifier.apexBrushedMetal(
    sheenColor: Color,
    cornerRadius: Dp = 6.dp
): Modifier = this.drawWithContent {
    drawContent()
    val rPx = cornerRadius.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                sheenColor.copy(alpha = 0.0f),
                sheenColor.copy(alpha = 0.10f),
                sheenColor.copy(alpha = 0.0f)
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        ),
        cornerRadius = CornerRadius(rPx, rPx)
    )
}

@Composable
fun ApexThinkingOrbs(
    primaryColor: Color = LocalStudioColors.current.signalCyan,
    secondaryColor: Color = LocalStudioColors.current.bidEmerald,
    modifier: Modifier = Modifier.size(24.dp)
) {
    val transition = rememberInfiniteTransition(label = "apex_thinking_orbs")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val orbitR = size.minDimension * 0.28f
        val baseOrbR = size.minDimension * 0.13f

        for (i in 0 until 3) {
            val phi = angle + i * (2.0 * PI / 3.0).toFloat()
            val ox = cx + orbitR * cos(phi)
            val oy = cy + orbitR * sin(phi)
            val c = if (i % 2 == 0) primaryColor else secondaryColor
            drawCircle(
                color = c,
                radius = baseOrbR,
                center = Offset(ox, oy)
            )
        }
    }
}

@Composable
fun ApexPixelMosaicBackdrop(
    accentColor: Color,
    baseColor: Color = LocalStudioColors.current.surfaceElevated,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cols = 12
        val rows = 7
        val cellW = size.width / cols
        val cellH = size.height / rows
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val hash = ((r * 17 + c * 31) % 7) / 7f
                drawRect(
                    color = if ((r + c) % 3 == 0) accentColor.copy(alpha = 0.06f + hash * 0.10f) else baseColor,
                    topLeft = Offset(c * cellW, r * cellH),
                    size = Size(cellW - 1f, cellH - 1f)
                )
            }
        }
    }
}
