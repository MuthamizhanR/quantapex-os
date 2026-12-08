package com.quantapex.os.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.model.QuantTrack
import com.quantapex.os.core.prompt.AntigravitySpecGenerator

@Immutable
data class StudioColorPalette(
    val isDark: Boolean = true,
    val obsidian: Color = Color(0xFF0F172A),
    val obsidianDeep: Color = Color(0xFF162033),
    val codeBackground: Color = Color(0xFF0B1220),
    val surface: Color = Color(0xFF162033),
    val surfaceElevated: Color = Color(0xFF1E293B),
    val surfaceHighlight: Color = Color(0xFF283548),
    val border: Color = Color(0xFF334155),
    val bidEmerald: Color = Color(0xFF10B981),
    val bidEmeraldDim: Color = Color(0xFF064E3B),
    val askCrimson: Color = Color(0xFFF43F5E),
    val askCrimsonDim: Color = Color(0xFF4C0519),
    val signalCyan: Color = Color(0xFF38BDF8),
    val signalCyanDim: Color = Color(0xFF0C4A6E),
    val amber: Color = Color(0xFFF59E0B),
    val amberDim: Color = Color(0xFF451A03),
    val violet: Color = Color(0xFF8B5CF6),
    val violetDim: Color = Color(0xFF2E1065),
    val inkWhite: Color = Color(0xFFF8FAFC),
    val textPrimary: Color = Color(0xFFF8FAFC),
    val textSecondary: Color = Color(0xFFCBD5E1),
    val textMuted: Color = Color(0xFF94A3B8)
) {
    fun spatialBackgroundBrush(): Brush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF162033), Color(0xFF0F1D2B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF5F7F8), Color(0xFFEEF2F7), Color(0xFFF8FAFC)))
    }

    fun trackAccent(track: QuantTrack): Color = when (track) {
        QuantTrack.TRACK_PY -> signalCyan
        QuantTrack.TRACK_MATH -> violet
        QuantTrack.TRACK_ML -> amber
        QuantTrack.TRACK_QUANT -> bidEmerald
    }

    fun trackPosterBrush(track: QuantTrack): Brush = when (track) {
        QuantTrack.TRACK_PY -> Brush.linearGradient(listOf(Color(0xFF0C4A6E), Color(0xFF0284C7), Color(0xFF0F172A)))
        QuantTrack.TRACK_MATH -> Brush.linearGradient(listOf(Color(0xFF3B0764), Color(0xFF7C3AED), Color(0xFF0F172A)))
        QuantTrack.TRACK_ML -> Brush.linearGradient(listOf(Color(0xFF78350F), Color(0xFFD97706), Color(0xFF1E1B4B)))
        QuantTrack.TRACK_QUANT -> Brush.linearGradient(listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF0F172A)))
    }

    fun spenSwatches(): List<Color> = listOf(
        textPrimary,
        signalCyan,
        bidEmerald,
        askCrimson,
        amber,
        violet
    )
}

val SpatialDarkStudioColors = StudioColorPalette(isDark = true)

val EditorialLightStudioColors = StudioColorPalette(
    isDark = false,
    obsidian = Color(0xFFF5F7F8),
    obsidianDeep = Color(0xFFEEF2F6),
    codeBackground = Color(0xFFE8EEF5),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F5F9),
    surfaceHighlight = Color(0xFFE2E8F0),
    border = Color(0xFFCBD5E1),
    bidEmerald = Color(0xFF059669),
    bidEmeraldDim = Color(0xFFD1FAE5),
    askCrimson = Color(0xFFE11D48),
    askCrimsonDim = Color(0xFFFFE4E6),
    signalCyan = Color(0xFF0284C7),
    signalCyanDim = Color(0xFFE0F2FE),
    amber = Color(0xFFD97706),
    amberDim = Color(0xFFFEF3C7),
    violet = Color(0xFF7C3AED),
    violetDim = Color(0xFFEDE9FE),
    inkWhite = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF334155),
    textMuted = Color(0xFF64748B)
)

val DefaultStudioColors = SpatialDarkStudioColors

val LocalStudioColors = staticCompositionLocalOf { SpatialDarkStudioColors }

private fun buildApexColorScheme(p: StudioColorPalette) = if (p.isDark) {
    darkColorScheme(
        primary = p.signalCyan,
        onPrimary = p.obsidian,
        secondary = p.bidEmerald,
        onSecondary = p.obsidian,
        tertiary = p.violet,
        background = p.obsidian,
        onBackground = p.textPrimary,
        surface = p.surface,
        onSurface = p.textPrimary,
        surfaceVariant = p.surfaceElevated,
        onSurfaceVariant = p.textSecondary,
        outline = p.border,
        error = p.askCrimson
    )
} else {
    androidx.compose.material3.lightColorScheme(
        primary = p.signalCyan,
        onPrimary = p.inkWhite,
        secondary = p.bidEmerald,
        onSecondary = p.inkWhite,
        tertiary = p.violet,
        background = p.obsidian,
        onBackground = p.textPrimary,
        surface = p.surface,
        onSurface = p.textPrimary,
        surfaceVariant = p.surfaceElevated,
        onSurfaceVariant = p.textSecondary,
        outline = p.border,
        error = p.askCrimson
    )
}

val ApexTabularMono = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
    fontSize = 12.5.sp,
    lineHeight = 17.sp
)

private fun buildApexTypography(p: StudioColorPalette) = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        color = p.textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = p.textPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        color = p.textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = p.textSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        color = p.textMuted
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        color = p.textSecondary
    )
)

@Composable
fun QuantApexTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) SpatialDarkStudioColors else EditorialLightStudioColors
    CompositionLocalProvider(LocalStudioColors provides palette) {
        MaterialTheme(
            colorScheme = buildApexColorScheme(palette),
            typography = buildApexTypography(palette),
            content = content
        )
    }
}

@Composable
fun ApexBadge(
    text: String,
    accent: Color = LocalStudioColors.current.signalCyan,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.apexBrushedMetal(sheenColor = accent, cornerRadius = 6.dp),
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f))
    ) {
        Text(
            text = text,
            style = ApexTabularMono.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent
            ),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        )
    }
}

@Composable
fun ApexSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    accent: Color = LocalStudioColors.current.signalCyan,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            labels.forEachIndexed { idx, label ->
                val active = idx == selectedIndex
                Surface(
                    onClick = { onSelect(idx) },
                    modifier = Modifier.weight(1f),
                    color = if (active) accent.copy(alpha = 0.16f) else Color.Transparent,
                    shape = RoundedCornerShape(7.dp),
                    border = if (active) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            style = ApexTabularMono.copy(
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) accent else palette.textSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}

private sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class CodeFence(val lang: String, val code: String) : MarkdownBlock
    data class Callout(val text: String) : MarkdownBlock
    data class Bullet(val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

private fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val blocks = mutableListOf<MarkdownBlock>()
    val lines = raw.lines()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> i++
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim().ifEmpty { "code" }
                val sb = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    sb.appendLine(lines[i])
                    i++
                }
                if (i < lines.size) i++
                blocks += MarkdownBlock.CodeFence(lang, sb.toString().trimEnd())
            }
            trimmed.startsWith("### ") -> {
                blocks += MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim())
                i++
            }
            trimmed.startsWith("## ") -> {
                blocks += MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim())
                i++
            }
            trimmed.startsWith("# ") -> {
                blocks += MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim())
                i++
            }
            trimmed.startsWith("> ") || trimmed.startsWith("$$") -> {
                val sb = StringBuilder()
                if (trimmed.startsWith("$$") && !trimmed.removePrefix("$$").contains("$$")) {
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("$$")) {
                        sb.appendLine(lines[i].trim())
                        i++
                    }
                    if (i < lines.size) i++
                } else {
                    sb.append(trimmed.removePrefix("> ").removeSurrounding("$$").trim())
                    i++
                }
                blocks += MarkdownBlock.Callout(sb.toString().trim())
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks += MarkdownBlock.Bullet(trimmed.drop(2).trim())
                i++
            }
            else -> {
                val sb = StringBuilder(trimmed)
                i++
                while (
                    i < lines.size &&
                    lines[i].trim().isNotEmpty() &&
                    !lines[i].trim().startsWith("#") &&
                    !lines[i].trim().startsWith("```") &&
                    !lines[i].trim().startsWith("- ") &&
                    !lines[i].trim().startsWith("* ") &&
                    !lines[i].trim().startsWith("> ")
                ) {
                    sb.append(' ').append(lines[i].trim())
                    i++
                }
                blocks += MarkdownBlock.Paragraph(sb.toString())
            }
        }
    }
    return blocks
}

@Composable
fun ApexNativeMarkdown(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineSmall.copy(color = palette.textPrimary)
                        2 -> MaterialTheme.typography.titleMedium.copy(color = palette.signalCyan)
                        else -> MaterialTheme.typography.titleSmall.copy(color = palette.bidEmerald)
                    }
                    Text(
                        text = block.text,
                        style = style,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                is MarkdownBlock.CodeFence -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.codeBackground, RoundedCornerShape(8.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = block.lang.uppercase(),
                                style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.amber)
                            )
                            TextButton(
                                onClick = {
                                    AntigravitySpecGenerator.copyToClipboard(context, "Code Snippet", block.code)
                                }
                            ) {
                                Text("COPY", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.signalCyan))
                            }
                        }
                        Text(
                            text = block.code,
                            style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.textPrimary)
                        )
                    }
                }
                is MarkdownBlock.Callout -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.signalCyanDim.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .border(1.dp, palette.signalCyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = block.text,
                            style = ApexTabularMono.copy(fontSize = 12.5.sp, color = palette.textPrimary)
                        )
                    }
                }
                is MarkdownBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("▸", color = palette.bidEmerald, fontWeight = FontWeight.Bold)
                        Text(
                            text = block.text.replace("**", "").replace("`", ""),
                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                        )
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = block.text.replace("**", ""),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
