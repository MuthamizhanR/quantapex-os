package com.quantapex.os.core.designsystem

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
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
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.R
import com.quantapex.os.core.model.QuantTrack
import com.quantapex.os.core.prompt.AntigravitySpecGenerator

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

/**
 * Architectural Obsidian Slate & Machined Anodized Metal Color + Texture System.
 * Replaces cartoonish saturated button blocks with authentic mineral slate grain,
 * brushed gunmetal plates, 1px specular top bevels, and precision status indicators.
 */
@Immutable
data class StudioColorPalette(
    val isDark: Boolean = true,
    val obsidian: Color = Color(0xFF080A0F),
    val obsidianDeep: Color = Color(0xFF05070B),
    val codeBackground: Color = Color(0xFF06080D),
    val chassisWell: Color = Color(0xFF06080D),
    val surface: Color = Color(0xFF10141D),
    val surfaceElevated: Color = Color(0xFF161B26),
    val surfaceHighlight: Color = Color(0xFF1D2433),
    val keycapFaceTop: Color = Color(0xFF1E2534),
    val keycapFaceBottom: Color = Color(0xFF131822),
    val keycapSkirt: Color = Color(0xFF04060A),
    val keycapSpecularRim: Color = Color(0xFF3E4C66),
    val cardShadowEdge: Color = Color(0xFF040508),
    val border: Color = Color(0xFF232B3B),
    val bidEmerald: Color = Color(0xFF10B981),
    val bidEmeraldDim: Color = Color(0xFF064E3B),
    val askCrimson: Color = Color(0xFFF43F5E),
    val askCrimsonDim: Color = Color(0xFF4C0519),
    val progressCrimson: Color = Color(0xFFEF4444),
    val signalCyan: Color = Color(0xFF38BDF8),
    val signalCyanDim: Color = Color(0xFF0C4A6E),
    val amber: Color = Color(0xFFF59E0B),
    val amberDim: Color = Color(0xFF451A03),
    val violet: Color = Color(0xFFA78BFA),
    val violetDim: Color = Color(0xFF2E1065),
    val inkWhite: Color = Color(0xFFF8FAFC),
    val textPrimary: Color = Color(0xFFF1F5F9),
    val textSecondary: Color = Color(0xFFCBD5E1),
    val textMuted: Color = Color(0xFF7E8CA3)
) {
    fun skirtColorFor(accent: Color): Color = Color(
        red = (accent.red * 0.35f).coerceIn(0f, 1f),
        green = (accent.green * 0.35f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.35f).coerceIn(0f, 1f),
        alpha = 1f
    )

    fun topHighlightFor(accent: Color): Color = Color(
        red = (accent.red + (1f - accent.red) * 0.25f).coerceIn(0f, 1f),
        green = (accent.green + (1f - accent.green) * 0.25f).coerceIn(0f, 1f),
        blue = (accent.blue + (1f - accent.blue) * 0.25f).coerceIn(0f, 1f),
        alpha = 1f
    )

    fun faceBottomFor(accent: Color): Color = Color(
        red = (accent.red * 0.24f + keycapFaceBottom.red * 0.76f).coerceIn(0f, 1f),
        green = (accent.green * 0.24f + keycapFaceBottom.green * 0.76f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.24f + keycapFaceBottom.blue * 0.76f).coerceIn(0f, 1f),
        alpha = 1f
    )

    fun machinedActiveTopFor(accent: Color): Color = Color(
        red = (accent.red * 0.32f + keycapFaceTop.red * 0.68f).coerceIn(0f, 1f),
        green = (accent.green * 0.32f + keycapFaceTop.green * 0.68f).coerceIn(0f, 1f),
        blue = (accent.blue * 0.32f + keycapFaceTop.blue * 0.68f).coerceIn(0f, 1f),
        alpha = 1f
    )

    fun spatialBackgroundBrush(): Brush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF080A0F), Color(0xFF0C1018)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFEDF1F7), Color(0xFFE2E8F2)))
    }

    fun trackAccent(track: QuantTrack): Color = when (track) {
        QuantTrack.TRACK_PY -> signalCyan
        QuantTrack.TRACK_MATH -> violet
        QuantTrack.TRACK_ML -> amber
        QuantTrack.TRACK_QUANT -> bidEmerald
    }

    fun trackPosterBrush(track: QuantTrack): Brush = when (track) {
        QuantTrack.TRACK_PY -> Brush.linearGradient(listOf(Color(0xFF091D2E), Color(0xFF0E2A42), Color(0xFF080A0F)))
        QuantTrack.TRACK_MATH -> Brush.linearGradient(listOf(Color(0xFF1A1136), Color(0xFF271852), Color(0xFF080A0F)))
        QuantTrack.TRACK_ML -> Brush.linearGradient(listOf(Color(0xFF291507), Color(0xFF3D1F09), Color(0xFF080A0F)))
        QuantTrack.TRACK_QUANT -> Brush.linearGradient(listOf(Color(0xFF072920), Color(0xFF0B3B2E), Color(0xFF080A0F)))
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

/**
 * Cached procedural mineral slate grain & brushed anodized metal texture engine.
 * Synthesizes 96x96 tileable BitmapShader brushes once in memory for authentic
 * physical surface texture with zero per-frame allocation overhead.
 */
object ProceduralSlateTextures {
    @Volatile
    private var darkMineralBrush: ShaderBrush? = null

    @Volatile
    private var lightMineralBrush: ShaderBrush? = null

    @Volatile
    private var darkBrushedMetalBrush: ShaderBrush? = null

    @Volatile
    private var lightBrushedMetalBrush: ShaderBrush? = null

    fun mineralSlateBrush(isDark: Boolean): ShaderBrush {
        if (isDark) {
            darkMineralBrush?.let { return it }
        } else {
            lightMineralBrush?.let { return it }
        }
        val size = 96
        val pixels = IntArray(size * size)
        val baseR = if (isDark) 9 else 236
        val baseG = if (isDark) 12 else 240
        val baseB = if (isDark) 17 else 246

        for (y in 0 until size) {
            for (x in 0 until size) {
                // Deterministic 2D hash + subtle diagonal mineral foliation
                val h1 = ((x * 73856093) xor (y * 19349663) xor ((x + y) * 83492791)) and 0x7FFFFFFF
                val grain = (h1 % 11) - 5 // -5..+5 micro-grain
                val vein = if (((x * 3 + y * 5) % 29) == 0) (if (isDark) 3 else -3) else 0
                val delta = grain + vein
                val r = (baseR + delta).coerceIn(0, 255)
                val g = (baseG + delta).coerceIn(0, 255)
                val b = (baseB + delta + (if (isDark) 1 else 0)).coerceIn(0, 255)
                pixels[y * size + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val brush = ShaderBrush(shader)
        if (isDark) darkMineralBrush = brush else lightMineralBrush = brush
        return brush
    }

    fun brushedMetalOverlayBrush(isDark: Boolean): ShaderBrush {
        if (isDark) {
            darkBrushedMetalBrush?.let { return it }
        } else {
            lightBrushedMetalBrush?.let { return it }
        }
        val size = 64
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            // Horizontal brushed-metal striation per scanline + micro speck
            val lineHash = ((y * 1597334677) xor (y shl 7)) and 0x7FFFFFFF
            val lineAlpha = (lineHash % 10) + 3 // 3..12 alpha out of 255 (~1.5% - 4.5% subtle grain)
            val isHighlight = (y % 3) != 0
            for (x in 0 until size) {
                val ptHash = ((x * 374761393) xor (y * 668265263)) and 0x7FFFFFFF
                val speck = (ptHash % 7)
                val alpha = (lineAlpha + speck).coerceIn(0, 20)
                val shade = if (isDark) {
                    if (isHighlight) 235 else 15
                } else {
                    if (isHighlight) 255 else 45
                }
                pixels[y * size + x] = (alpha shl 24) or (shade shl 16) or (shade shl 8) or shade
            }
        }
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val brush = ShaderBrush(shader)
        if (isDark) darkBrushedMetalBrush = brush else lightBrushedMetalBrush = brush
        return brush
    }
}

val SpatialDarkStudioColors = StudioColorPalette(isDark = true)

val EditorialLightStudioColors = StudioColorPalette(
    isDark = false,
    obsidian = Color(0xFFEDF1F7),
    obsidianDeep = Color(0xFFE1E7F0),
    codeBackground = Color(0xFF0B0F17),
    chassisWell = Color(0xFFDCE3EE),
    surface = Color(0xFFF8FAFC),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceHighlight = Color(0xFFE8EEF7),
    keycapFaceTop = Color(0xFFFFFFFF),
    keycapFaceBottom = Color(0xFFEEF2F8),
    keycapSkirt = Color(0xFFB7C3D4),
    keycapSpecularRim = Color(0xFFFFFFFF),
    cardShadowEdge = Color(0xFFC2CEDE),
    border = Color(0xFFC6D1E0),
    bidEmerald = Color(0xFF059669),
    bidEmeraldDim = Color(0xFFD1FAE5),
    askCrimson = Color(0xFFE11D48),
    askCrimsonDim = Color(0xFFFFE4E6),
    progressCrimson = Color(0xFFDC2626),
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
    lightColorScheme(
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
    fontFamily = JetBrainsMonoFamily,
    fontFeatureSettings = "tnum",
    fontSize = 12.5.sp,
    lineHeight = 18.sp
)

private fun buildApexTypography(p: StudioColorPalette) = Typography(
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = p.textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        color = p.textPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = p.textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        color = p.textSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = p.textMuted
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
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
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier,
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = ApexTabularMono.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent
            ),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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
    Tactile3DSegmentedKeybed(
        items = labels.map { TerminalSubModeItem(label = it, accent = accent) },
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier
    )
}

data class TerminalSubModeItem(
    val label: String,
    val badge: String? = null,
    val icon: ImageVector? = null,
    val accent: Color? = null
)

@Composable
fun TerminalSubModeBar(
    items: List<TerminalSubModeItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Tactile3DSegmentedKeybed(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier
    )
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
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            .background(Color(0xFF06090F), RoundedCornerShape(6.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = block.lang.uppercase(),
                                style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.amber, fontWeight = FontWeight.Bold)
                            )
                            TextButton(
                                onClick = {
                                    AntigravitySpecGenerator.copyToClipboard(context, "Code Snippet", block.code)
                                }
                            ) {
                                Text("COPY", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.signalCyan, fontWeight = FontWeight.Bold))
                            }
                        }
                        Text(
                            text = block.code,
                            style = ApexTabularMono.copy(fontSize = 12.sp, color = Color(0xFFF8FAFC))
                        )
                    }
                }
                is MarkdownBlock.Callout -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.signalCyan.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                            .border(1.dp, palette.signalCyan.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                            .padding(12.dp)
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
                        Text("▪", color = palette.signalCyan, fontWeight = FontWeight.Bold)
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
