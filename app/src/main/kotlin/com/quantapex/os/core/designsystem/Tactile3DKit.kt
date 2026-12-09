package com.quantapex.os.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X

/**
 * QuantApex Machined Metal & Architectural Obsidian Slate Component Kit.
 *
 * Replaces thick, cartoonish 3D block skirts and saturated neon fills with:
 * - Authentic brushed anodized metal faces overlaid with procedural micro-grain (`ProceduralSlateTextures`).
 * - Precision 1px top specular bevel catchlights and 1px dark machined bottom seams.
 * - Subtle 1dp physical micro-shift on touch.
 * - Crisp accent LED indicators and hairline edge accents.
 */

enum class Tactile3DButtonStyle {
    PRIMARY,
    SECONDARY,
    GHOST
}

@Composable
fun Tactile3DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = LocalStudioColors.current.signalCyan,
    style: Tactile3DButtonStyle = Tactile3DButtonStyle.SECONDARY,
    enabled: Boolean = true,
    showLed: Boolean = false,
    cornerRadius: Dp = 8.dp,
    depth: Dp = 1.dp
) {
    val palette = LocalStudioColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val grainBrush = remember(palette.isDark) {
        ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
    }

    val travel by animateDpAsState(
        targetValue = if (isPressed && enabled) 1.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "machined_btn_travel"
    )

    val shape = RoundedCornerShape(cornerRadius)

    // Machined metallic gradient — never cartoonish solid neon block
    val faceBrush = when {
        !enabled -> Brush.verticalGradient(
            listOf(palette.surfaceElevated.copy(alpha = 0.5f), palette.surface.copy(alpha = 0.5f))
        )
        style == Tactile3DButtonStyle.PRIMARY -> Brush.verticalGradient(
            listOf(
                palette.machinedActiveTopFor(accent),
                palette.faceBottomFor(accent)
            )
        )
        style == Tactile3DButtonStyle.SECONDARY -> Brush.verticalGradient(
            listOf(palette.keycapFaceTop, palette.keycapFaceBottom)
        )
        else -> Brush.verticalGradient(
            listOf(palette.surfaceElevated, palette.surface)
        )
    }

    val borderColor = when {
        !enabled -> palette.border.copy(alpha = 0.35f)
        style == Tactile3DButtonStyle.PRIMARY -> accent.copy(alpha = 0.72f)
        else -> palette.border
    }

    val topBevelColor = when {
        !enabled -> palette.border.copy(alpha = 0.2f)
        style == Tactile3DButtonStyle.PRIMARY -> accent.copy(alpha = 0.65f)
        else -> palette.keycapSpecularRim.copy(alpha = if (palette.isDark) 0.55f else 0.85f)
    }

    val bottomSeamColor = palette.cardShadowEdge

    val contentColor = when {
        !enabled -> palette.textMuted
        style == Tactile3DButtonStyle.PRIMARY -> palette.textPrimary
        else -> palette.textPrimary
    }

    val iconTint = when {
        !enabled -> palette.textMuted
        else -> accent
    }

    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .offset(y = travel)
            .clip(shape)
            .background(faceBrush)
            .border(1.dp, borderColor, shape)
            .drawWithContent {
                // Render brushed metal micro-grain across the button surface
                drawRect(brush = grainBrush)
                drawContent()
                val inset = cornerRadius.toPx() * 0.35f
                // 1px Top Specular Bevel
                drawLine(
                    color = topBevelColor,
                    start = Offset(inset, 1.dp.toPx()),
                    end = Offset(size.width - inset, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                // 1px Bottom Machined Seam
                drawLine(
                    color = bottomSeamColor,
                    start = Offset(inset, size.height - 1.dp.toPx()),
                    end = Offset(size.width - inset, size.height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                // Subtle left edge accent bar for PRIMARY buttons
                if (style == Tactile3DButtonStyle.PRIMARY && enabled) {
                    drawLine(
                        color = accent,
                        start = Offset(1.5.dp.toPx(), size.height * 0.24f),
                        end = Offset(1.5.dp.toPx(), size.height * 0.76f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent),
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showLed || style == Tactile3DButtonStyle.PRIMARY) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (enabled) accent else palette.textMuted)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = ApexTabularMono.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        )
    }
}

@Composable
fun Tactile3DIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = LocalStudioColors.current.signalCyan,
    active: Boolean = false,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    cornerRadius: Dp = 8.dp,
    depth: Dp = 1.dp
) {
    val palette = LocalStudioColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val grainBrush = remember(palette.isDark) {
        ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
    }

    val travel by animateDpAsState(
        targetValue = if (isPressed && enabled) 1.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "machined_icon_travel"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val faceBrush = when {
        !enabled -> Brush.verticalGradient(
            listOf(palette.surfaceElevated.copy(alpha = 0.45f), palette.surface.copy(alpha = 0.45f))
        )
        active -> Brush.verticalGradient(
            listOf(palette.machinedActiveTopFor(accent), palette.faceBottomFor(accent))
        )
        else -> Brush.verticalGradient(listOf(palette.keycapFaceTop, palette.keycapFaceBottom))
    }
    val iconTint = when {
        !enabled -> palette.textMuted
        active -> accent
        else -> accent.copy(alpha = 0.9f)
    }
    val topBevel = if (active) accent.copy(alpha = 0.65f) else palette.keycapSpecularRim.copy(alpha = 0.55f)

    Box(
        modifier = modifier
            .size(size)
            .offset(y = travel)
            .clip(shape)
            .background(faceBrush)
            .border(
                width = 1.dp,
                color = if (active) accent.copy(alpha = 0.72f) else palette.border,
                shape = shape
            )
            .drawWithContent {
                drawRect(brush = grainBrush)
                drawContent()
                val inset = cornerRadius.toPx() * 0.35f
                drawLine(
                    color = topBevel,
                    start = Offset(inset, 1.dp.toPx()),
                    end = Offset(this.size.width - inset, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = palette.cardShadowEdge,
                    start = Offset(inset, this.size.height - 1.dp.toPx()),
                    end = Offset(this.size.width - inset, this.size.height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent),
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size((size.value * 0.42f).dp.coerceIn(15.dp, 20.dp))
        )
    }
}

@Composable
fun Tactile3DChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = LocalStudioColors.current.signalCyan,
    icon: ImageVector? = null
) {
    val palette = LocalStudioColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val grainBrush = remember(palette.isDark) {
        ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
    }

    val travel by animateDpAsState(
        targetValue = if (isPressed) 1.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "machined_chip_travel"
    )

    val shape = RoundedCornerShape(7.dp)
    val faceBrush = if (selected) {
        Brush.verticalGradient(listOf(palette.machinedActiveTopFor(accent), palette.faceBottomFor(accent)))
    } else {
        Brush.verticalGradient(listOf(palette.keycapFaceTop, palette.keycapFaceBottom))
    }
    val textColor = if (selected) palette.textPrimary else palette.textSecondary

    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .offset(y = travel)
            .clip(shape)
            .background(faceBrush)
            .border(
                width = 1.dp,
                color = if (selected) accent.copy(alpha = 0.72f) else palette.border,
                shape = shape
            )
            .drawWithContent {
                drawRect(brush = grainBrush)
                drawContent()
                drawLine(
                    color = if (selected) accent.copy(alpha = 0.6f) else palette.keycapSpecularRim.copy(alpha = 0.48f),
                    start = Offset(4.dp.toPx(), 1.dp.toPx()),
                    end = Offset(size.width - 4.dp.toPx(), 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent),
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else palette.textMuted,
                modifier = Modifier.size(13.5.dp)
            )
        }
        Text(
            text = label,
            maxLines = 1,
            style = ApexTabularMono.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textColor
            )
        )
    }
}

@Composable
fun Tactile3DSurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    contentPadding: Dp = 14.dp,
    accentBorder: Color? = null,
    depth: Dp = 1.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val grainBrush = remember(palette.isDark) {
        ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
    }

    val travel by animateDpAsState(
        targetValue = if (onClick != null && isPressed) 1.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "machined_card_travel"
    )

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = accentBorder ?: palette.signalCyan),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = travel)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(palette.surfaceElevated, palette.surface)
                )
            )
            .border(
                width = 1.dp,
                color = accentBorder?.copy(alpha = 0.65f) ?: palette.border,
                shape = shape
            )
            .drawWithContent {
                drawRect(brush = grainBrush)
                drawContent()
                val inset = cornerRadius.toPx() * 0.35f
                // 1px Top Specular Bevel
                drawLine(
                    color = (accentBorder ?: palette.keycapSpecularRim).copy(alpha = if (palette.isDark) 0.45f else 0.8f),
                    start = Offset(inset, 1.dp.toPx()),
                    end = Offset(size.width - inset, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                // 1px Bottom Machined Shadow Seam
                drawLine(
                    color = palette.cardShadowEdge,
                    start = Offset(inset, size.height - 1.dp.toPx()),
                    end = Offset(size.width - inset, size.height - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .then(clickableModifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun Tactile3DSegmentedKeybed(
    items: List<TerminalSubModeItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val trayShape = RoundedCornerShape(9.dp)
    val grainBrush = remember(palette.isDark) {
        ProceduralSlateTextures.brushedMetalOverlayBrush(palette.isDark)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trayShape)
            .background(palette.chassisWell)
            .border(1.dp, palette.border, trayShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { idx, item ->
            val selected = idx == selectedIndex
            val accent = item.accent ?: palette.signalCyan
            val keyShape = RoundedCornerShape(6.dp)
            val interactionSource = remember { MutableInteractionSource() }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(keyShape)
                    .background(
                        if (selected) {
                            Brush.verticalGradient(
                                listOf(palette.machinedActiveTopFor(accent), palette.faceBottomFor(accent))
                            )
                        } else {
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .then(
                        if (selected) {
                            Modifier
                                .border(1.dp, accent.copy(alpha = 0.65f), keyShape)
                                .drawWithContent {
                                    drawRect(brush = grainBrush)
                                    drawContent()
                                    drawLine(
                                        color = accent.copy(alpha = 0.55f),
                                        start = Offset(5.dp.toPx(), 1.dp.toPx()),
                                        end = Offset(size.width - 5.dp.toPx(), 1.dp.toPx()),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = accent),
                        onClick = { onSelect(idx) }
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                if (item.icon != null) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (selected) accent else palette.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = item.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = ApexTabularMono.copy(
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) palette.textPrimary else palette.textMuted
                    )
                )
            }
        }
    }
}

@Composable
fun RecessedSearchWell(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val shape = RoundedCornerShape(8.dp)
    val slateBrush = remember(palette.isDark) {
        ProceduralSlateTextures.mineralSlateBrush(palette.isDark)
    }

    Row(
        modifier = modifier
            .height(42.dp)
            .clip(shape)
            .background(palette.chassisWell)
            .border(1.dp, palette.border, shape)
            .drawWithContent {
                drawRect(brush = slateBrush, alpha = 0.5f)
                drawContent()
                drawLine(
                    color = palette.cardShadowEdge,
                    start = Offset(4.dp.toPx(), 1.dp.toPx()),
                    end = Offset(size.width - 4.dp.toPx(), 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Lucide.Search,
            contentDescription = null,
            tint = palette.signalCyan,
            modifier = Modifier.size(15.dp)
        )
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
        if (value.isNotEmpty()) {
            Icon(
                imageVector = Lucide.X,
                contentDescription = "Clear search",
                tint = palette.textMuted,
                modifier = Modifier
                    .size(16.dp)
                    .clickable { onValueChange("") }
            )
        }
    }
}

@Composable
fun TactileWatchProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp,
    completed: Boolean = false
) {
    val palette = LocalStudioColors.current
    val clamped = progress.coerceIn(0f, 1f)
    val barColor = if (completed) palette.bidEmerald else palette.progressCrimson

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(palette.chassisWell.copy(alpha = 0.9f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .background(barColor)
        )
    }
}
