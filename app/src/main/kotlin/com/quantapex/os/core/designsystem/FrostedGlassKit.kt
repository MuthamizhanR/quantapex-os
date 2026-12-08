package com.quantapex.os.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * QuantApex Frosted Glass OS — VisionOS × Three.js Crystalline Glassmorphism Component Kit.
 * Every backdrop, card, button, chip, input, and floating dock uses translucent frosted fills,
 * directional specular glass rim borders, tactile spring compression, and zero boxy Material chrome.
 */

@Composable
fun FrostedAuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalStudioColors.current
    val transition = rememberInfiniteTransition(label = "frosted_aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "aurora_theta"
    )

    Box(modifier = modifier.fillMaxSize().background(palette.spatialBackgroundBrush())) {
        // 60fps animated aurora luminescence orbs read strictly inside Canvas draw phase
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val orbAlpha = if (palette.isDark) 0.22f else 0.18f

            val c1 = Offset(w * (0.22f + 0.08f * cos(phase)), h * (0.18f + 0.06f * sin(phase)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.signalCyan.copy(alpha = orbAlpha), Color.Transparent),
                    center = c1,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c1
            )

            val c2 = Offset(w * (0.82f + 0.07f * sin(phase * 0.8f)), h * (0.42f + 0.08f * cos(phase * 0.8f)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.violet.copy(alpha = orbAlpha * 0.95f), Color.Transparent),
                    center = c2,
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = c2
            )

            val c3 = Offset(w * (0.45f + 0.09f * cos(phase * 1.2f)), h * (0.84f + 0.05f * sin(phase * 1.2f)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.bidEmerald.copy(alpha = orbAlpha * 0.72f), Color.Transparent),
                    center = c3,
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = c3
            )
        }
        content()
    }
}

@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    accent: Color = LocalStudioColors.current.signalCyan,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val glassFill = if (palette.isDark) {
        Brush.linearGradient(
            colors = listOf(
                palette.surfaceElevated.copy(alpha = 0.72f),
                palette.surface.copy(alpha = 0.58f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                palette.surface.copy(alpha = 0.86f),
                palette.surfaceElevated.copy(alpha = 0.72f)
            )
        )
    }
    val specularRim = Brush.linearGradient(
        colors = listOf(
            palette.inkWhite.copy(alpha = if (palette.isDark) 0.28f else 0.85f),
            palette.border.copy(alpha = 0.35f),
            accent.copy(alpha = 0.32f)
        )
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(glassFill)
            .border(width = 1.dp, brush = specularRim, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = LocalStudioColors.current.signalCyan,
    filled: Boolean = false,
    enabled: Boolean = true
) {
    val palette = LocalStudioColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "glass_btn_scale"
    )
    val shape = RoundedCornerShape(999.dp)
    val bgBrush = if (filled) {
        Brush.horizontalGradient(
            listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.72f))
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                accent.copy(alpha = if (palette.isDark) 0.18f else 0.14f),
                palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.60f else 0.78f)
            )
        )
    }
    val rimBrush = Brush.linearGradient(
        listOf(
            palette.inkWhite.copy(alpha = if (filled) 0.45f else 0.28f),
            accent.copy(alpha = 0.60f)
        )
    )
    val labelColor = if (filled) palette.obsidian else accent

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, rimBrush, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = labelColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            maxLines = 1,
            style = ApexTabularMono.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = labelColor
            )
        )
    }
}

@Composable
fun GlassIconOrb(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    accent: Color = LocalStudioColors.current.signalCyan,
    size: Dp = 38.dp
) {
    val palette = LocalStudioColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "glass_orb_scale"
    )

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = if (palette.isDark) 0.22f else 0.16f),
                        palette.surfaceElevated.copy(alpha = 0.68f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(listOf(palette.inkWhite.copy(alpha = 0.35f), accent.copy(alpha = 0.5f))),
                CircleShape
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = LocalStudioColors.current.signalCyan,
    icon: ImageVector? = null
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(999.dp)
    val bg = if (selected) {
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.12f)))
    } else {
        Brush.horizontalGradient(listOf(palette.surfaceElevated.copy(alpha = 0.60f), palette.surface.copy(alpha = 0.45f)))
    }
    val rim = if (selected) {
        Brush.linearGradient(listOf(palette.inkWhite.copy(alpha = 0.42f), accent.copy(alpha = 0.85f)))
    } else {
        Brush.linearGradient(listOf(palette.inkWhite.copy(alpha = 0.16f), palette.border.copy(alpha = 0.5f)))
    }

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, rim, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (selected) accent else palette.textMuted, modifier = Modifier.size(14.dp))
        } else if (selected) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
        }
        Text(
            text = label,
            maxLines = 1,
            style = ApexTabularMono.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else palette.textSecondary
            )
        )
    }
}

@Composable
fun GlassSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(999.dp)

    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.65f else 0.85f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(palette.inkWhite.copy(alpha = 0.25f), palette.signalCyan.copy(alpha = 0.4f))),
                shape
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(ApexVectors.SearchGlass, contentDescription = null, tint = palette.signalCyan, modifier = Modifier.size(16.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textMuted), maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.textPrimary),
                cursorBrush = SolidColor(palette.signalCyan),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
