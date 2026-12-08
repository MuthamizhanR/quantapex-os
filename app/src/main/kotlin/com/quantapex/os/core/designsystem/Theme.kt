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
    val obsidian: Color = Color(0xFF070A0F),
    val codeBackground: Color = Color(0xFF05080C),
    val surface: Color = Color(0xFF0E141D),
    val surfaceElevated: Color = Color(0xFF151E2B),
    val surfaceHighlight: Color = Color(0xFF1C2838),
    val border: Color = Color(0xFF223146),
    val bidEmerald: Color = Color(0xFF00E676),
    val bidEmeraldDim: Color = Color(0xFF0A3624),
    val askCrimson: Color = Color(0xFFFF5252),
    val askCrimsonDim: Color = Color(0xFF3E141A),
    val signalCyan: Color = Color(0xFF00B0FF),
    val signalCyanDim: Color = Color(0xFF0A2E46),
    val amber: Color = Color(0xFFFFD740),
    val amberDim: Color = Color(0xFF3B2F0B),
    val violet: Color = Color(0xFFB388FF),
    val violetDim: Color = Color(0xFF291B45),
    val inkWhite: Color = Color(0xFFF5F8FC),
    val textPrimary: Color = Color(0xFFEBF1F8),
    val textSecondary: Color = Color(0xFFAAB8CA),
    val textMuted: Color = Color(0xFF71839B)
) {
    fun trackAccent(track: QuantTrack): Color = when (track) {
        QuantTrack.TRACK_PY -> signalCyan
        QuantTrack.TRACK_MATH -> violet
        QuantTrack.TRACK_ML -> amber
        QuantTrack.TRACK_QUANT -> bidEmerald
    }

    fun trackPosterBrush(track: QuantTrack): Brush = when (track) {
        QuantTrack.TRACK_PY -> Brush.linearGradient(listOf(Color(0xFF071A2C), Color(0xFF004C73), Color(0xFF0A131F)))
        QuantTrack.TRACK_MATH -> Brush.linearGradient(listOf(Color(0xFF190E33), Color(0xFF3E1F78), Color(0xFF0A111D)))
        QuantTrack.TRACK_ML -> Brush.linearGradient(listOf(Color(0xFF2B1A06), Color(0xFF6B3808), Color(0xFF120D18)))
        QuantTrack.TRACK_QUANT -> Brush.linearGradient(listOf(Color(0xFF052417), Color(0xFF095237), Color(0xFF07131D)))
    }

    fun spenSwatches(): List<Color> = listOf(
        inkWhite,
        signalCyan,
        bidEmerald,
        askCrimson,
        amber,
        violet
    )
}

val DefaultStudioColors = StudioColorPalette()

val LocalStudioColors = staticCompositionLocalOf { DefaultStudioColors }

private val ApexColorScheme = darkColorScheme(
    primary = DefaultStudioColors.signalCyan,
    onPrimary = DefaultStudioColors.obsidian,
    secondary = DefaultStudioColors.bidEmerald,
    onSecondary = DefaultStudioColors.obsidian,
    tertiary = DefaultStudioColors.amber,
    background = DefaultStudioColors.obsidian,
    onBackground = DefaultStudioColors.textPrimary,
    surface = DefaultStudioColors.surface,
    onSurface = DefaultStudioColors.textPrimary,
    surfaceVariant = DefaultStudioColors.surfaceElevated,
    onSurfaceVariant = DefaultStudioColors.textSecondary,
    outline = DefaultStudioColors.border,
    error = DefaultStudioColors.askCrimson
)

val ApexTabularMono = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
    color = DefaultStudioColors.textPrimary,
    fontSize = 13.sp,
    lineHeight = 18.sp
)

val ApexTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 26.sp,
        color = DefaultStudioColors.textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = DefaultStudioColors.textPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = DefaultStudioColors.textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = DefaultStudioColors.textSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = DefaultStudioColors.textMuted
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = DefaultStudioColors.textSecondary
    )
)

@Composable
fun QuantApexTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStudioColors provides DefaultStudioColors) {
        MaterialTheme(
            colorScheme = ApexColorScheme,
            typography = ApexTypography,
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
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = ApexTabularMono.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent
            ),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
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
