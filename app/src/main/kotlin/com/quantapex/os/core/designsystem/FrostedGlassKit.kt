package com.quantapex.os.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Compatibility bridge forwarding legacy kit composables to the Tactile 3D Hardware Design System.
 */

@Composable
fun FrostedAuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalStudioColors.current
    val mineralBrush = androidx.compose.runtime.remember(palette.isDark) {
        ProceduralSlateTextures.mineralSlateBrush(palette.isDark)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(mineralBrush)
    ) {
        content()
    }
}

@Composable
fun FrostedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    accent: Color = LocalStudioColors.current.signalCyan,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Tactile3DSurfaceCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        contentPadding = contentPadding,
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
    Tactile3DButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        accent = accent,
        style = if (filled) Tactile3DButtonStyle.PRIMARY else Tactile3DButtonStyle.SECONDARY,
        enabled = enabled
    )
}

@Composable
fun GlassIconOrb(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    accent: Color = LocalStudioColors.current.signalCyan,
    size: Dp = 44.dp
) {
    Tactile3DIconButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = onClick,
        accent = accent,
        size = size
    )
}

@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = LocalStudioColors.current.signalCyan,
    icon: ImageVector? = null
) {
    Tactile3DChip(
        label = label,
        selected = selected,
        onClick = onClick,
        accent = accent,
        icon = icon
    )
}

@Composable
fun GlassSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    RecessedSearchWell(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        modifier = modifier
    )
}
