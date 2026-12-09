package com.quantapex.os.feature.mathlab

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.testTag
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Save
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.UserWorkspaceEditEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Serializable
data class VisualMathProblem(
    val id: String,
    val category: String,
    val title: String,
    val visualType: String, // PAYOFF_CURVE, NORMAL_TAIL, EIGEN_TRANSFORM, MARKOV_GRAPH, OU_MEAN_REVERSION, PROBABILITY_TREE, VOL_SMILE, KELLY_CURVE, LOB_SNAPSHOT, GRADIENT_SURFACE
    val visualParams: List<Double> = listOf(1.0, 0.5, 0.2, 0.0),
    val visualCaption: String,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val derivation: String
)

private val mathJson = Json { ignoreUnknownKeys = true; isLenient = true }

private suspend fun loadVisualMathBank(context: Context): List<VisualMathProblem> = withContext(Dispatchers.IO) {
    runCatching {
        val raw = context.assets.open("math_problems/visual_math_bank.json").bufferedReader().use { it.readText() }
        mathJson.decodeFromString<List<VisualMathProblem>>(raw)
    }.getOrElse { emptyList() }
}

@Composable
fun VisualMathLabScreen(
    isExpandedTablet: Boolean,
    dao: QuantApexDao
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    var problems by remember { mutableStateOf<List<VisualMathProblem>>(emptyList()) }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    var isEditingDerivation by rememberSaveable { mutableStateOf(false) }
    val selectedAnswers = remember { mutableStateMapOf<String, Int>() }

    LaunchedEffect(Unit) {
        problems = loadVisualMathBank(context)
    }

    val categories = remember(problems) {
        listOf("ALL") + problems.map { it.category }.distinct()
    }
    val filtered = remember(problems, selectedCategory) {
        if (selectedCategory == "ALL") problems else problems.filter { it.category == selectedCategory }
    }
    val safeIndex = currentIndex.coerceIn(0, max(0, filtered.size - 1))
    val activeProblem = filtered.getOrNull(safeIndex)
    val solvedCount = selectedAnswers.count { (id, ans) ->
        problems.firstOrNull { it.id == id }?.correctIndex == ans
    }

    val editId = "math_${activeProblem?.id ?: "default"}"
    val savedMathEdit by dao.observeWorkspaceEdit(editId).collectAsState(initial = null)
    var derivationDraft by rememberSaveable(activeProblem?.id, savedMathEdit?.contentOrJson) {
        mutableStateOf(savedMathEdit?.contentOrJson ?: (activeProblem?.derivation ?: ""))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 16.dp else 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Machined Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "VISUAL MATH LAB",
                    style = ApexTabularMono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                )
                ApexBadge(text = "${problems.size} VISUALS", accent = palette.violet)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ApexBadge(text = "SOLVED $solvedCount/${problems.size}", accent = palette.bidEmerald)
                Tactile3DButton(
                    text = if (isEditingDerivation) "Close Edit" else "Edit Proof",
                    icon = Lucide.Pencil,
                    accent = palette.amber,
                    style = Tactile3DButtonStyle.SECONDARY,
                    onClick = { isEditingDerivation = !isEditingDerivation },
                    modifier = Modifier.testTag("math_edit_proof_button")
                )
            }
        }

        // Machined Category Keys
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(categories) { cat ->
                Tactile3DChip(
                    label = cat,
                    selected = selectedCategory == cat,
                    onClick = {
                        selectedCategory = cat
                        currentIndex = 0
                    },
                    accent = palette.signalCyan
                )
            }
        }

        if (activeProblem == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading visual quant math bank...", style = ApexTabularMono.copy(color = palette.textMuted))
            }
            return
        }

        val chosen = selectedAnswers[activeProblem.id]
        val isAnswered = chosen != null
        val displayDerivation = savedMathEdit?.contentOrJson ?: activeProblem.derivation

        val visualCard: @Composable (Modifier) -> Unit = { mod ->
            Tactile3DSurfaceCard(
                modifier = mod,
                cornerRadius = 12.dp,
                accentBorder = palette.signalCyan.copy(alpha = 0.45f),
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ApexBadge(text = activeProblem.visualType.replace("_", " "), accent = palette.signalCyan)
                        Text(
                            "#${safeIndex + 1} / ${filtered.size}",
                            style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textMuted)
                        )
                    }

                    VisualMathDiagramCanvas(
                        problem = activeProblem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isExpandedTablet) 240.dp else 195.dp)
                    )

                    Text(
                        text = activeProblem.visualCaption,
                        style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textSecondary)
                    )
                }
            }
        }

        val questionCard: @Composable (Modifier) -> Unit = { mod ->
            Tactile3DSurfaceCard(
                modifier = mod,
                cornerRadius = 12.dp,
                accentBorder = palette.violet.copy(alpha = 0.45f),
                contentPadding = 14.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = activeProblem.title,
                        style = ApexTabularMono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    )
                    Text(
                        text = activeProblem.question,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        activeProblem.options.forEachIndexed { idx, opt ->
                            val isSelected = chosen == idx
                            val isCorrect = idx == activeProblem.correctIndex
                            val borderColor = when {
                                isAnswered && isCorrect -> palette.bidEmerald
                                isAnswered && isSelected && !isCorrect -> palette.askCrimson
                                isSelected -> palette.signalCyan
                                else -> palette.border
                            }
                            val bgColor = when {
                                isAnswered && isCorrect -> palette.bidEmerald.copy(alpha = 0.20f)
                                isAnswered && isSelected && !isCorrect -> palette.askCrimson.copy(alpha = 0.20f)
                                else -> palette.surfaceElevated
                            }
                            Surface(
                                onClick = { selectedAnswers[activeProblem.id] = idx },
                                color = bgColor,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(if (isAnswered && (isCorrect || isSelected)) 1.5.dp else 1.dp, borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${('A' + idx)}",
                                        style = ApexTabularMono.copy(fontWeight = FontWeight.Bold, color = borderColor)
                                    )
                                    Text(
                                        text = opt,
                                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                                    )
                                }
                            }
                        }
                    }

                    if (isEditingDerivation) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "EDIT DERIVATION & PERSONAL PROOF NOTES",
                                style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.amber)
                            )
                            OutlinedTextField(
                                value = derivationDraft,
                                onValueChange = { derivationDraft = it },
                                minLines = 3,
                                maxLines = 6,
                                textStyle = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.inkWhite),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = palette.codeBackground,
                                    unfocusedContainerColor = palette.codeBackground,
                                    focusedBorderColor = palette.amber,
                                    unfocusedBorderColor = palette.border
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Tactile3DButton(
                                text = "Save Proof Note",
                                icon = Lucide.Save,
                                accent = palette.bidEmerald,
                                style = Tactile3DButtonStyle.PRIMARY,
                                onClick = {
                                    scope.launch {
                                        dao.upsertWorkspaceEdit(
                                            UserWorkspaceEditEntity(
                                                itemKey = editId,
                                                sectionTag = "VISUAL_MATH",
                                                title = activeProblem.title,
                                                contentOrJson = derivationDraft.trim(),
                                                updatedEpochMs = System.currentTimeMillis()
                                            )
                                        )
                                        isEditingDerivation = false
                                        Toast.makeText(context, "Saved derivation proof note", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.testTag("math_save_proof_button")
                            )
                        }
                    } else if (isAnswered || savedMathEdit != null) {
                        val correct = chosen == activeProblem.correctIndex
                        Surface(
                            color = (if (correct) palette.bidEmerald else palette.amber).copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, (if (correct) palette.bidEmerald else palette.amber).copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = if (correct) "EXACT DERIVATION VERIFIED ✓" else "DERIVATION WALKTHROUGH",
                                    style = ApexTabularMono.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (correct) palette.bidEmerald else palette.amber
                                    )
                                )
                                Text(
                                    text = displayDerivation,
                                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Tactile3DButton(
                            text = "Previous",
                            icon = Lucide.ChevronLeft,
                            onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                            enabled = safeIndex > 0,
                            accent = palette.signalCyan,
                            style = Tactile3DButtonStyle.SECONDARY,
                            modifier = Modifier.weight(1f)
                        )

                        Tactile3DButton(
                            text = "Next Visual",
                            icon = Lucide.ChevronRight,
                            onClick = { currentIndex = (safeIndex + 1) % max(1, filtered.size) },
                            accent = palette.signalCyan,
                            style = Tactile3DButtonStyle.PRIMARY,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isExpandedTablet) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    visualCard(Modifier.weight(0.48f))
                    questionCard(Modifier.weight(0.52f))
                }
            } else {
                visualCard(Modifier.fillMaxWidth())
                questionCard(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun VisualMathDiagramCanvas(
    problem: VisualMathProblem,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()
    val path = remember { Path() }
    val fillPath = remember { Path() }
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.codeBackground)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
    ) {
        val w = size.width
        val h = size.height
        val padL = 38f
        val padR = 16f
        val padT = 18f
        val padB = 24f
        val cw = (w - padL - padR).coerceAtLeast(30f)
        val ch = (h - padT - padB).coerceAtLeast(30f)
        val bottomY = padT + ch
        val axisStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = palette.textMuted)
        val p0 = problem.visualParams.getOrElse(0) { 1.0 }
        val p1 = problem.visualParams.getOrElse(1) { 0.5 }
        val p2 = problem.visualParams.getOrElse(2) { 0.2 }

        when (problem.visualType) {
            "PAYOFF_CURVE" -> {
                val zeroY = padT + ch * 0.62f
                drawLine(palette.border, Offset(padL, zeroY), Offset(padL + cw, zeroY), 1.5f)
                drawText(textMeasurer.measure("PnL=0", axisStyle), topLeft = Offset(4f, zeroY - 6f))

                // Straddle or Call Spread hockey stick
                val isStraddle = p2 > 0.5
                path.reset()
                for (i in 0..80) {
                    val f = i / 80f
                    val s = 70f + f * 60f
                    val k = 100f
                    val pnl = if (isStraddle) (kotlin.math.abs(s - k) - 10f) else (max(0f, s - k) - max(0f, s - 115f) - 5f)
                    val sx = padL + f * cw
                    val sy = (zeroY - (pnl / 25f) * (ch * 0.45f)).coerceIn(padT, bottomY)
                    if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                }
                drawPath(path, palette.bidEmerald, style = Stroke(width = 3f, cap = StrokeCap.Round))
                val atmX = padL + cw * 0.5f
                drawLine(palette.amber.copy(alpha = 0.7f), Offset(atmX, padT), Offset(atmX, bottomY), 1.3f, pathEffect = dash)
                drawText(textMeasurer.measure("K=100", axisStyle.copy(color = palette.amber)), topLeft = Offset(atmX - 16f, bottomY + 4f))
                drawText(textMeasurer.measure("S_T", axisStyle), topLeft = Offset(w - 28f, bottomY + 4f))
            }

            "NORMAL_TAIL" -> {
                val cutoffZ = p0.toFloat().coerceIn(-2.5f, -0.8f)
                path.reset()
                fillPath.reset()
                var startedTail = false
                for (i in 0..90) {
                    val f = i / 90f
                    val z = -3.4f + f * 6.8f
                    val pdf = exp(-0.5 * z * z).toFloat()
                    val sx = padL + f * cw
                    val sy = bottomY - pdf * (ch * 0.88f)
                    if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                    if (z <= cutoffZ) {
                        if (!startedTail) {
                            fillPath.moveTo(sx, bottomY)
                            startedTail = true
                        }
                        fillPath.lineTo(sx, sy)
                    }
                }
                val cutX = padL + ((cutoffZ + 3.4f) / 6.8f) * cw
                fillPath.lineTo(cutX, bottomY)
                fillPath.close()
                drawPath(fillPath, palette.askCrimson.copy(alpha = 0.35f))
                drawPath(path, palette.signalCyan, style = Stroke(width = 2.8f))
                drawLine(palette.askCrimson, Offset(cutX, padT), Offset(cutX, bottomY), 1.8f, pathEffect = dash)
                drawText(textMeasurer.measure("VaR / CVaR TAIL", axisStyle.copy(color = palette.askCrimson)), topLeft = Offset(padL + 4f, padT + 2f))
                drawText(textMeasurer.measure("z=${String.format(Locale.US, "%.2f", cutoffZ)}", axisStyle.copy(color = palette.amber)), topLeft = Offset(cutX - 16f, bottomY + 4f))
            }

            "EIGEN_TRANSFORM" -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val r = min(cw, ch) * 0.34f
                val a11 = p0.toFloat().coerceIn(0.4f, 1.8f)
                val a12 = p1.toFloat().coerceIn(-0.8f, 0.8f)
                val a22 = p2.toFloat().coerceIn(0.4f, 1.6f)
                drawCircle(palette.textMuted.copy(alpha = 0.35f), radius = r, center = Offset(cx, cy), style = Stroke(1.4f, pathEffect = dash))
                path.reset()
                for (i in 0..64) {
                    val t = (i / 64f) * 2f * PI.toFloat()
                    val ux = cos(t)
                    val uy = sin(t)
                    val tx = cx + (a11 * ux + a12 * uy) * r
                    val ty = cy - (a12 * ux + a22 * uy) * r
                    if (i == 0) path.moveTo(tx, ty) else path.lineTo(tx, ty)
                }
                path.close()
                drawPath(path, palette.violet.copy(alpha = 0.22f))
                drawPath(path, palette.violet, style = Stroke(2.6f))
                drawLine(palette.bidEmerald, Offset(cx, cy), Offset(cx + a11 * r, cy - a12 * r), 3f)
                drawLine(palette.amber, Offset(cx, cy), Offset(cx + a12 * r, cy - a22 * r), 3f)
                drawText(textMeasurer.measure("λ1 v1", axisStyle.copy(color = palette.bidEmerald)), topLeft = Offset(cx + a11 * r + 4f, cy - a12 * r - 10f))
                drawText(textMeasurer.measure("UNIT CIRCLE → A·u", axisStyle.copy(color = palette.violet)), topLeft = Offset(10f, 8f))
            }

            "MARKOV_GRAPH" -> {
                val c1 = Offset(w * 0.24f, h * 0.48f)
                val c2 = Offset(w * 0.76f, h * 0.48f)
                val c3 = Offset(w * 0.50f, h * 0.78f)
                drawLine(palette.bidEmerald, c1, c2, 2.4f)
                drawLine(palette.amber, c2, c3, 2.4f)
                drawLine(palette.askCrimson, c3, c1, 2.4f)
                listOf(Triple(c1, "S1", palette.bidEmerald), Triple(c2, "S2", palette.amber), Triple(c3, "S3", palette.violet)).forEach { (pt, lbl, col) ->
                    drawCircle(palette.surfaceElevated, 22f, pt)
                    drawCircle(col, 22f, pt, style = Stroke(2.4f))
                    val m = textMeasurer.measure(lbl, axisStyle.copy(color = col, fontWeight = FontWeight.Bold))
                    drawText(m, topLeft = Offset(pt.x - m.size.width * 0.5f, pt.y - m.size.height * 0.5f))
                }
                drawText(textMeasurer.measure("π · P = π  (STATIONARY REGIMES)", axisStyle.copy(color = palette.signalCyan)), topLeft = Offset(10f, 8f))
            }

            "PROBABILITY_TREE" -> {
                val root = Offset(padL + 10f, h * 0.5f)
                val up = Offset(w * 0.46f, h * 0.26f)
                val dn = Offset(w * 0.46f, h * 0.74f)
                val u1 = Offset(w * 0.84f, h * 0.16f)
                val u2 = Offset(w * 0.84f, h * 0.36f)
                val d1 = Offset(w * 0.84f, h * 0.64f)
                val d2 = Offset(w * 0.84f, h * 0.84f)
                drawLine(palette.askCrimson, root, up, 2.4f)
                drawLine(palette.bidEmerald, root, dn, 2.4f)
                drawLine(palette.askCrimson.copy(alpha = 0.75f), up, u1, 2f)
                drawLine(palette.textMuted, up, u2, 1.5f)
                drawLine(palette.amber, dn, d1, 2f)
                drawLine(palette.bidEmerald.copy(alpha = 0.75f), dn, d2, 1.5f)
                listOf(root, up, dn, u1, u2, d1, d2).forEach { drawCircle(palette.signalCyan, 5f, it) }
                drawText(textMeasurer.measure("Informed (p)", axisStyle.copy(color = palette.askCrimson)), topLeft = Offset(up.x - 28f, up.y - 16f))
                drawText(textMeasurer.measure("Noise (1-p)", axisStyle.copy(color = palette.bidEmerald)), topLeft = Offset(dn.x - 28f, dn.y + 8f))
                drawText(textMeasurer.measure("Sweep", axisStyle.copy(color = palette.amber)), topLeft = Offset(u1.x - 36f, u1.y - 12f))
            }

            "VOL_SMILE", "KELLY_CURVE", "GRADIENT_SURFACE" -> {
                val isConcave = problem.visualType == "KELLY_CURVE"
                path.reset()
                for (i in 0..80) {
                    val f = i / 80f
                    val xNorm = -1f + 2f * f
                    val yVal = if (isConcave) {
                        val frac = 0.01 + f * 0.90
                        (0.55 * ln(1.0 + 1.2 * frac) + 0.45 * ln(max(0.05, 1.0 - frac))).toFloat() * 12f + 0.5f
                    } else {
                        0.22f + 0.55f * xNorm * xNorm - 0.18f * xNorm
                    }
                    val sx = padL + f * cw
                    val sy = (bottomY - yVal.coerceIn(0.05f, 0.95f) * ch).coerceIn(padT, bottomY)
                    if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                }
                val accent = if (isConcave) palette.amber else palette.signalCyan
                drawPath(path, accent, style = Stroke(width = 3f, cap = StrokeCap.Round))
                val peakX = padL + cw * (if (isConcave) 0.36f else 0.52f)
                drawLine(palette.violet, Offset(peakX, padT), Offset(peakX, bottomY), 1.4f, pathEffect = dash)
                val title = if (isConcave) "CONCAVE GROWTH g(f) — PEAK AT f*" else "IMPLIED VOLATILITY SKEW / SMILE σ(K)"
                drawText(textMeasurer.measure(title, axisStyle.copy(color = accent)), topLeft = Offset(padL, 6f))
            }

            else -> {
                // OU_MEAN_REVERSION / LOB_SNAPSHOT default rich wave + bands
                val midY = padT + ch * 0.5f
                drawLine(palette.border, Offset(padL, midY), Offset(padL + cw, midY), 1.4f)
                drawLine(palette.askCrimson.copy(alpha = 0.6f), Offset(padL, padT + ch * 0.2f), Offset(padL + cw, padT + ch * 0.2f), 1.2f, pathEffect = dash)
                drawLine(palette.bidEmerald.copy(alpha = 0.6f), Offset(padL, padT + ch * 0.8f), Offset(padL + cw, padT + ch * 0.8f), 1.2f, pathEffect = dash)
                path.reset()
                for (i in 0..80) {
                    val f = i / 80f
                    val decay = exp(-2.5 * f).toFloat()
                    val v = decay * cos(f * 16f) + 0.18f * sin(f * 28f)
                    val sx = padL + f * cw
                    val sy = (midY - v * ch * 0.34f).coerceIn(padT, bottomY)
                    if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                }
                drawPath(path, palette.bidEmerald, style = Stroke(width = 2.6f))
                drawText(textMeasurer.measure("MEAN-REVERTING SPREAD / MICROSTRUCTURE", axisStyle.copy(color = palette.bidEmerald)), topLeft = Offset(padL, 6f))
            }
        }
    }
}
