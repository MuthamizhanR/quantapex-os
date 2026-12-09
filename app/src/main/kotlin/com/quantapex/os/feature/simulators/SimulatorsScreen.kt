package com.quantapex.os.feature.simulators

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Save
import com.composables.icons.lucide.Terminal
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.UserWorkspaceEditEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexSegmentedTabs
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.model.SimulatorKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SimulatorsScreen(
    isExpandedTablet: Boolean,
    initialSimulator: SimulatorKind = SimulatorKind.SIM_VOL_SURFACE,
    dao: QuantApexDao,
    onOpenInPythonPlayground: (labKey: String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()
    var selectedKind by rememberSaveable(initialSimulator) { mutableStateOf(initialSimulator) }
    var showScenarioEditor by rememberSaveable { mutableStateOf(false) }
    val tabs = SimulatorKind.entries

    val editId = "sim_${selectedKind.name.lowercase()}"
    val savedScenarioEdit by dao.observeWorkspaceEdit(editId).collectAsState(initial = null)
    var scenarioTitleDraft by rememberSaveable(selectedKind, savedScenarioEdit?.title) {
        mutableStateOf(savedScenarioEdit?.title ?: "${selectedKind.title} — Custom Desk Scenario")
    }
    var scenarioNotesDraft by rememberSaveable(selectedKind, savedScenarioEdit?.contentOrJson) {
        mutableStateOf(
            savedScenarioEdit?.contentOrJson
                ?: "Target parameter regime & stress-test notes for ${selectedKind.title}."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 18.dp else 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Decluttered Machined Metal Engine Selector + Scenario Editor + Open Lab Key
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs.size) { idx ->
                    val kind = tabs[idx]
                    val active = selectedKind == kind
                    val pillAccent = when (kind) {
                        SimulatorKind.SIM_VOL_SURFACE -> palette.signalCyan
                        SimulatorKind.SIM_LOB -> palette.bidEmerald
                        SimulatorKind.SIM_MICROGRAD -> palette.violet
                        SimulatorKind.SIM_EIGEN_3D -> palette.violet
                        SimulatorKind.SIM_STOCHASTIC_OU -> palette.bidEmerald
                        SimulatorKind.SIM_CPYTHON_MEMORY -> palette.signalCyan
                        SimulatorKind.SIM_KELLY -> palette.amber
                        SimulatorKind.SIM_BAYES_MARKOV -> palette.amber
                    }
                    Tactile3DChip(
                        label = kind.title,
                        selected = active,
                        onClick = { selectedKind = kind },
                        accent = pillAccent
                    )
                }
            }

            Tactile3DButton(
                text = if (showScenarioEditor) "Hide Note" else "Edit Scenario",
                icon = Lucide.Pencil,
                accent = palette.amber,
                style = Tactile3DButtonStyle.SECONDARY,
                onClick = { showScenarioEditor = !showScenarioEditor },
                modifier = Modifier.testTag("sim_edit_scenario_button")
            )

            Tactile3DButton(
                text = "Code",
                icon = Lucide.Terminal,
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.SECONDARY,
                onClick = {
                    val labKey = when (selectedKind) {
                        SimulatorKind.SIM_LOB -> "lob_matching"
                        SimulatorKind.SIM_MICROGRAD -> "micrograd"
                        SimulatorKind.SIM_CPYTHON_MEMORY -> "cpython_mem"
                        SimulatorKind.SIM_KELLY -> "kelly_statarb"
                        else -> "lob_matching"
                    }
                    onOpenInPythonPlayground(labKey)
                }
            )
        }

        if (showScenarioEditor) {
            Tactile3DSurfaceCard(
                cornerRadius = 10.dp,
                contentPadding = 12.dp,
                accentBorder = palette.amber.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = scenarioTitleDraft,
                            onValueChange = { scenarioTitleDraft = it },
                            singleLine = true,
                            textStyle = ApexTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = palette.codeBackground,
                                unfocusedContainerColor = palette.codeBackground,
                                focusedBorderColor = palette.amber,
                                unfocusedBorderColor = palette.border
                            ),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Tactile3DButton(
                            text = "Save Scenario",
                            icon = Lucide.Save,
                            accent = palette.bidEmerald,
                            style = Tactile3DButtonStyle.PRIMARY,
                            onClick = {
                                scope.launch {
                                    dao.upsertWorkspaceEdit(
                                        UserWorkspaceEditEntity(
                                            itemKey = editId,
                                            sectionTag = "SIMULATORS",
                                            title = scenarioTitleDraft.trim().ifBlank { selectedKind.title },
                                            contentOrJson = scenarioNotesDraft.trim(),
                                            updatedEpochMs = System.currentTimeMillis()
                                        )
                                    )
                                    Toast.makeText(context, "Saved scenario notes for ${selectedKind.title}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.testTag("sim_save_scenario_button")
                        )
                    }

                    OutlinedTextField(
                        value = scenarioNotesDraft,
                        onValueChange = { scenarioNotesDraft = it },
                        minLines = 2,
                        maxLines = 4,
                        textStyle = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.inkWhite),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.codeBackground,
                            unfocusedContainerColor = palette.codeBackground,
                            focusedBorderColor = palette.signalCyan,
                            unfocusedBorderColor = palette.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else if (savedScenarioEdit != null) {
            Surface(
                color = palette.surfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth().clickable { showScenarioEditor = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "★ ${savedScenarioEdit?.title}: ${savedScenarioEdit?.contentOrJson}",
                        maxLines = 1,
                        style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.amber),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "EDIT",
                        style = ApexTabularMono.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedKind) {
                SimulatorKind.SIM_VOL_SURFACE -> VolSurface3DWorkspace(isExpandedTablet)
                SimulatorKind.SIM_LOB -> LobSimulatorWorkspace(isExpandedTablet)
                SimulatorKind.SIM_MICROGRAD -> MicrogradSimulatorWorkspace(isExpandedTablet)
                SimulatorKind.SIM_EIGEN_3D -> Eigen3DWorkspace(isExpandedTablet)
                SimulatorKind.SIM_STOCHASTIC_OU -> StochasticOUWorkspace(isExpandedTablet)
                SimulatorKind.SIM_CPYTHON_MEMORY -> CPythonMemoryWorkspace(isExpandedTablet)
                SimulatorKind.SIM_KELLY -> KellySimulatorWorkspace(isExpandedTablet)
                SimulatorKind.SIM_BAYES_MARKOV -> BayesianMarkovWorkspace(isExpandedTablet)
            }
        }
    }
}

// ==================== 1. INSTITUTIONAL L2 LIMIT ORDER BOOK ====================

@Composable
private fun LobSimulatorWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()
    val engine = remember { IntegerTickLobEngine() }
    var snap by remember { mutableStateOf(engine.snapshot()) }
    var livePoissonFlow by rememberSaveable { mutableStateOf(true) }
    var orderSize by rememberSaveable { mutableFloatStateOf(180f) }
    var limitOffsetTicks by rememberSaveable { mutableFloatStateOf(0f) }
    var lastActionNote by remember { mutableStateOf("Tap any Bid/Ask level below to place a limit order directly on the ladder.") }

    LaunchedEffect(livePoissonFlow) {
        val rng = Random(System.currentTimeMillis())
        while (livePoissonFlow) {
            engine.stepPoissonOrderFlow(rng)
            snap = engine.snapshot()
            delay(260L)
        }
    }

    val totalBidDepth = snap.bids.sumOf { it.second }.coerceAtLeast(1)
    val totalAskDepth = snap.asks.sumOf { it.second }.coerceAtLeast(1)
    val bidShare = totalBidDepth.toFloat() / (totalBidDepth + totalAskDepth).toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // KPI Strip (Responsive 2x2 on mobile, 5-col on tablet)
        if (isExpandedTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile("MID PRICE", String.format(Locale.US, "$%.3f", snap.midPrice), palette.textPrimary, Modifier.weight(1f))
                MetricTile("MICROPRICE", String.format(Locale.US, "$%.4f", snap.microprice), palette.signalCyan, Modifier.weight(1f))
                MetricTile("SPREAD", String.format(Locale.US, "%.2f bps", snap.spreadBps), palette.amber, Modifier.weight(1f))
                MetricTile(
                    "CUM OFI",
                    String.format(Locale.US, "%+d", snap.cumulativeOfi),
                    if (snap.cumulativeOfi >= 0) palette.bidEmerald else palette.askCrimson,
                    Modifier.weight(1f)
                )
                MetricTile(
                    "QUEUE IMB",
                    String.format(Locale.US, "%+.2f", snap.queueImbalance),
                    if (snap.queueImbalance >= 0) palette.bidEmerald else palette.askCrimson,
                    Modifier.weight(0.9f)
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("MID PRICE", String.format(Locale.US, "$%.3f", snap.midPrice), palette.textPrimary, Modifier.weight(1f))
                MetricTile("MICROPRICE", String.format(Locale.US, "$%.4f", snap.microprice), palette.signalCyan, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("SPREAD", String.format(Locale.US, "%.2f bps", snap.spreadBps), palette.amber, Modifier.weight(1f))
                MetricTile(
                    "CUM OFI",
                    String.format(Locale.US, "%+d", snap.cumulativeOfi),
                    if (snap.cumulativeOfi >= 0) palette.bidEmerald else palette.askCrimson,
                    Modifier.weight(1f)
                )
            }
        }

        // Main Split Bento Grid (Depth Wall + Ladder | Order Ticket + Tape)
        val depthAndLadder: @Composable (Modifier) -> Unit = { mod ->
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = mod
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "CUMULATIVE L2 DEPTH WALL (STEPPED STAIRCASE)",
                            style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                        )
                        ApexBadge(
                            text = String.format(Locale.US, "BID %.0f%% / ASK %.0f%%", bidShare * 100f, (1f - bidShare) * 100f),
                            accent = if (bidShare >= 0.5f) palette.bidEmerald else palette.askCrimson
                        )
                    }

                    // Order Book Pressure Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.askCrimson.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(bidShare.coerceIn(0.05f, 0.95f))
                                .background(palette.bidEmerald)
                        )
                    }

                    // Institutional Stepped Depth Chart with Gridlines, Y-Volume & X-Price Ticks
                    val bidFillPath = remember { Path() }
                    val bidStrokePath = remember { Path() }
                    val askFillPath = remember { Path() }
                    val askStrokePath = remember { Path() }
                    val wallStroke = remember { Stroke(width = 2.6f, cap = StrokeCap.Round) }
                    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.codeBackground)
                            .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    ) {
                        val padL = 44f
                        val padR = 14f
                        val padT = 18f
                        val padB = 26f
                        val chartW = (size.width - padL - padR).coerceAtLeast(40f)
                        val chartH = (size.height - padT - padB).coerceAtLeast(40f)
                        val midX = padL + chartW * 0.5f
                        val bottomY = padT + chartH

                        var cumB = 0
                        val bidCum = snap.bids.map { (px, q) -> cumB += q; px to cumB }
                        var cumA = 0
                        val askCum = snap.asks.map { (px, q) -> cumA += q; px to cumA }
                        val maxCum = max(1, max(cumB, cumA)).toFloat() * 1.12f

                        val axisStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.5.sp,
                            color = palette.textMuted
                        )

                        // Horizontal Gridlines + Y-axis Volume Labels
                        for (g in 0..3) {
                            val frac = g / 3f
                            val y = bottomY - frac * chartH
                            drawLine(
                                color = palette.border.copy(alpha = 0.55f),
                                start = Offset(padL, y),
                                end = Offset(padL + chartW, y),
                                strokeWidth = 1f,
                                pathEffect = if (g == 0) null else dashEffect
                            )
                            val volLabel = String.format(Locale.US, "%.1fk", (maxCum * frac) / 1000f)
                            val measured = textMeasurer.measure(volLabel, axisStyle)
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(4f, (y - measured.size.height * 0.5f).coerceIn(2f, bottomY - 12f))
                            )
                        }

                        // True Stepped Bid Staircase (right-to-left from best bid)
                        val halfW = chartW * 0.5f - 8f
                        bidFillPath.reset()
                        bidStrokePath.reset()
                        if (bidCum.isNotEmpty()) {
                            val stepW = halfW / max(1, bidCum.size)
                            var curX = midX - 6f
                            var firstY = bottomY - (bidCum[0].second / maxCum) * chartH
                            bidFillPath.moveTo(curX, bottomY)
                            bidFillPath.lineTo(curX, firstY)
                            bidStrokePath.moveTo(curX, firstY)
                            bidCum.forEachIndexed { idx, (_, cVol) ->
                                val nextX = (midX - 6f) - (idx + 1) * stepW
                                val y = bottomY - (cVol / maxCum) * chartH
                                bidFillPath.lineTo(curX, y)
                                bidFillPath.lineTo(nextX, y)
                                bidStrokePath.lineTo(curX, y)
                                bidStrokePath.lineTo(nextX, y)
                                curX = nextX
                            }
                            bidFillPath.lineTo(curX, bottomY)
                            bidFillPath.close()

                            drawPath(
                                path = bidFillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(palette.bidEmerald.copy(alpha = 0.36f), palette.bidEmerald.copy(alpha = 0.03f)),
                                    startY = padT,
                                    endY = bottomY
                                )
                            )
                            drawPath(bidStrokePath, palette.bidEmerald, style = wallStroke)
                        }

                        // True Stepped Ask Staircase (left-to-right from best ask)
                        askFillPath.reset()
                        askStrokePath.reset()
                        if (askCum.isNotEmpty()) {
                            val stepW = halfW / max(1, askCum.size)
                            var curX = midX + 6f
                            val firstY = bottomY - (askCum[0].second / maxCum) * chartH
                            askFillPath.moveTo(curX, bottomY)
                            askFillPath.lineTo(curX, firstY)
                            askStrokePath.moveTo(curX, firstY)
                            askCum.forEachIndexed { idx, (_, cVol) ->
                                val nextX = (midX + 6f) + (idx + 1) * stepW
                                val y = bottomY - (cVol / maxCum) * chartH
                                askFillPath.lineTo(curX, y)
                                askFillPath.lineTo(nextX, y)
                                askStrokePath.lineTo(curX, y)
                                askStrokePath.lineTo(nextX, y)
                                curX = nextX
                            }
                            askFillPath.lineTo(curX, bottomY)
                            askFillPath.close()

                            drawPath(
                                path = askFillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(palette.askCrimson.copy(alpha = 0.36f), palette.askCrimson.copy(alpha = 0.03f)),
                                    startY = padT,
                                    endY = bottomY
                                )
                            )
                            drawPath(askStrokePath, palette.askCrimson, style = wallStroke)
                        }

                        // Mid-price vertical dashed line + Microprice indicator
                        drawLine(
                            color = palette.amber.copy(alpha = 0.85f),
                            start = Offset(midX, padT),
                            end = Offset(midX, bottomY),
                            strokeWidth = 1.6f,
                            pathEffect = dashEffect
                        )
                        val spreadPill = textMeasurer.measure(
                            String.format(Locale.US, "MID $%.2f  |  %.1fbps", snap.midPrice, snap.spreadBps),
                            axisStyle.copy(color = palette.amber, fontWeight = FontWeight.Bold)
                        )
                        val pillW = spreadPill.size.width + 14f
                        drawRoundRect(
                            color = palette.surfaceElevated.copy(alpha = 0.92f),
                            topLeft = Offset(midX - pillW * 0.5f, 4f),
                            size = Size(pillW, spreadPill.size.height + 6f),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        drawText(spreadPill, topLeft = Offset(midX - spreadPill.size.width * 0.5f, 7f))

                        // X-Axis Price Ticks (Far Bid, Best Bid, Best Ask, Far Ask)
                        val farBidPx = snap.bids.lastOrNull()?.first ?: (snap.bestBidTicks - 5)
                        val farAskPx = snap.asks.lastOrNull()?.first ?: (snap.bestAskTicks + 5)
                        val xLabels = listOf(
                            padL to String.format(Locale.US, "$%.2f", farBidPx * 0.01),
                            (midX - 48f) to String.format(Locale.US, "$%.2f", snap.bestBidTicks * 0.01),
                            (midX + 10f) to String.format(Locale.US, "$%.2f", snap.bestAskTicks * 0.01),
                            (padL + chartW - 44f) to String.format(Locale.US, "$%.2f", farAskPx * 0.01)
                        )
                        xLabels.forEach { (lx, txt) ->
                            val m = textMeasurer.measure(txt, axisStyle)
                            drawText(m, topLeft = Offset(lx.coerceIn(padL, size.width - m.size.width - 4f), bottomY + 6f))
                        }
                    }

                    // Interactive Clickable DOM Ladder Header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("BID SIZE  /  PRICE (TAP TO JOIN)", style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.bidEmerald))
                        Text("PRICE  /  ASK SIZE (TAP TO JOIN)", style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.askCrimson))
                    }

                    val maxLvlVol = max(
                        snap.bids.maxOfOrNull { it.second } ?: 1,
                        snap.asks.maxOfOrNull { it.second } ?: 1
                    ).toFloat()

                    val rows = max(snap.bids.size, snap.asks.size).coerceAtMost(6)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (idx in 0 until rows) {
                            val b = snap.bids.getOrNull(idx)
                            val a = snap.asks.getOrNull(idx)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Clickable Bid Row
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.codeBackground)
                                        .clickable(enabled = b != null) {
                                            if (b != null) {
                                                engine.submitLimitOrder(true, b.first, orderSize.toInt())
                                                snap = engine.snapshot()
                                                lastActionNote = "Joined Bid @ $${String.format(Locale.US, "%.2f", b.first * 0.01)} (+${orderSize.toInt()} sh)"
                                            }
                                        }
                                ) {
                                    if (b != null) {
                                        val frac = (b.second / maxLvlVol).coerceIn(0.06f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .align(Alignment.CenterEnd)
                                                .background(palette.bidEmerald.copy(alpha = 0.22f))
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${b.second}", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textPrimary))
                                            Text(
                                                String.format(Locale.US, "$%.2f", b.first * 0.01),
                                                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.bidEmerald, fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }

                                // Clickable Ask Row
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(26.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.codeBackground)
                                        .clickable(enabled = a != null) {
                                            if (a != null) {
                                                engine.submitLimitOrder(false, a.first, orderSize.toInt())
                                                snap = engine.snapshot()
                                                lastActionNote = "Joined Ask @ $${String.format(Locale.US, "%.2f", a.first * 0.01)} (+${orderSize.toInt()} sh)"
                                            }
                                        }
                                ) {
                                    if (a != null) {
                                        val frac = (a.second / maxLvlVol).coerceIn(0.06f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .align(Alignment.CenterStart)
                                                .background(palette.askCrimson.copy(alpha = 0.22f))
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                String.format(Locale.US, "$%.2f", a.first * 0.01),
                                                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.askCrimson, fontWeight = FontWeight.Bold)
                                            )
                                            Text("${a.second}", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textPrimary))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(lastActionNote, style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.textSecondary))
                }
            }
        }

        val orderTicketCard: @Composable (Modifier) -> Unit = { mod ->
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = mod
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ORDER ENTRY & LIVE TAPE", style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.amber))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("POISSON", style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
                            Switch(checked = livePoissonFlow, onCheckedChange = { livePoissonFlow = it })
                        }
                    }

                    Text("Order Qty: ${orderSize.toInt()} shares", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                    Slider(
                        value = orderSize,
                        onValueChange = { orderSize = it },
                        valueRange = 25f..600f,
                        colors = SliderDefaults.colors(thumbColor = palette.signalCyan, activeTrackColor = palette.signalCyan)
                    )

                    Text("Limit Offset: ${limitOffsetTicks.toInt()} ticks from BBO", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                    Slider(
                        value = limitOffsetTicks,
                        onValueChange = { limitOffsetTicks = it },
                        valueRange = -3f..3f,
                        steps = 5,
                        colors = SliderDefaults.colors(thumbColor = palette.amber, activeTrackColor = palette.amber)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Tactile3DButton(
                            text = "MKT BUY",
                            accent = palette.bidEmerald,
                            style = Tactile3DButtonStyle.PRIMARY,
                            onClick = {
                                engine.submitMarketOrder(true, orderSize.toInt())
                                snap = engine.snapshot()
                                lastActionNote = "Market BUY swept ${orderSize.toInt()} shares"
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Tactile3DButton(
                            text = "MKT SELL",
                            accent = palette.askCrimson,
                            style = Tactile3DButtonStyle.PRIMARY,
                            onClick = {
                                engine.submitMarketOrder(false, orderSize.toInt())
                                snap = engine.snapshot()
                                lastActionNote = "Market SELL hit ${orderSize.toInt()} shares"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Tactile3DButton(
                            text = "LMT BID",
                            accent = palette.bidEmerald,
                            style = Tactile3DButtonStyle.SECONDARY,
                            onClick = {
                                val px = snap.bestBidTicks + limitOffsetTicks.toLong()
                                engine.submitLimitOrder(true, px, orderSize.toInt())
                                snap = engine.snapshot()
                                lastActionNote = "Limit BID ${orderSize.toInt()} @ $${String.format(Locale.US, "%.2f", px * 0.01)}"
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Tactile3DButton(
                            text = "LMT ASK",
                            accent = palette.askCrimson,
                            style = Tactile3DButtonStyle.SECONDARY,
                            onClick = {
                                val px = snap.bestAskTicks + limitOffsetTicks.toLong()
                                engine.submitLimitOrder(false, px, orderSize.toInt())
                                snap = engine.snapshot()
                                lastActionNote = "Limit ASK ${orderSize.toInt()} @ $${String.format(Locale.US, "%.2f", px * 0.01)}"
                            },
                            modifier = Modifier.weight(1f)
                        )

                        Tactile3DButton(
                            text = "RST",
                            accent = palette.amber,
                            style = Tactile3DButtonStyle.SECONDARY,
                            onClick = {
                                engine.resetDefaultBook()
                                snap = engine.snapshot()
                                lastActionNote = "Order book reset to institutional baseline."
                            }
                        )
                    }

                    Text("TIME & SALES TAPE", style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.codeBackground)
                            .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (snap.recentTrades.isEmpty()) {
                            Text("Awaiting aggressive prints...", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textMuted))
                        } else {
                            snap.recentTrades.take(7).forEach { t ->
                                val c = if (t.aggressorSide == "BUY") palette.bidEmerald else palette.askCrimson
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("#${t.seq} ${t.aggressorSide}", style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c))
                                    Text(
                                        String.format(Locale.US, "$%.2f  ×  %d", t.priceTicks * 0.01, t.qty),
                                        style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textPrimary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                depthAndLadder(Modifier.weight(0.62f))
                orderTicketCard(Modifier.weight(0.38f))
            }
        } else {
            depthAndLadder(Modifier.fillMaxWidth())
            orderTicketCard(Modifier.fillMaxWidth())
        }
    }
}

// ==================== 2. MICROGRAD BACKPROP COMPUTATION GRAPH ====================

@Composable
private fun MicrogradSimulatorWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()

    var x1 by rememberSaveable { mutableDoubleStateOf(0.80) }
    var x2 by rememberSaveable { mutableDoubleStateOf(-0.40) }
    var w1 by rememberSaveable { mutableDoubleStateOf(0.45) }
    var w2 by rememberSaveable { mutableDoubleStateOf(-0.65) }
    var b by rememberSaveable { mutableDoubleStateOf(0.10) }
    var target by rememberSaveable { mutableDoubleStateOf(0.75) }
    var lr by rememberSaveable { mutableDoubleStateOf(0.20) }
    var useRelu by rememberSaveable { mutableStateOf(false) }
    var selectedNodeId by rememberSaveable { mutableStateOf("w1") }

    val lossHistory = remember { mutableStateListOf<Float>() }

    val snap = remember(x1, x2, w1, w2, b, target, useRelu) {
        MicrogradDagEvaluator.evaluate(x1, x2, w1, w2, b, target, useRelu)
    }

    LaunchedEffect(Unit) {
        if (lossHistory.isEmpty()) lossHistory.add(snap.loss.toFloat())
    }

    fun stepSgd(iterations: Int) {
        repeat(iterations) {
            val cur = MicrogradDagEvaluator.evaluate(x1, x2, w1, w2, b, target, useRelu)
            val gw1 = cur.nodes.first { it.id == "w1" }.grad
            val gw2 = cur.nodes.first { it.id == "w2" }.grad
            val gb = cur.nodes.first { it.id == "b" }.grad
            w1 = (w1 - lr * gw1).coerceIn(-2.5, 2.5)
            w2 = (w2 - lr * gw2).coerceIn(-2.5, 2.5)
            b = (b - lr * gb).coerceIn(-2.0, 2.0)
            val nextLoss = MicrogradDagEvaluator.evaluate(x1, x2, w1, w2, b, target, useRelu).loss.toFloat()
            lossHistory.add(nextLoss)
            if (lossHistory.size > 40) lossHistory.removeAt(0)
        }
    }

    // Static zero-overhead reverse-gradient marker position along DAG edges
    val pulsePhase = 0.45f

    val selectedNode = snap.nodes.firstOrNull { it.id == selectedNodeId } ?: snap.nodes.first()
    val nodeFormula = when (selectedNode.id) {
        "w1" -> "∂L/∂w1 = (∂L/∂dot) · x1 = ${fmt4(snap.nodes.first { it.id == "s1" }.grad)} × ${fmt4(x1)} = ${fmt4(selectedNode.grad)}"
        "w2" -> "∂L/∂w2 = (∂L/∂dot) · x2 = ${fmt4(snap.nodes.first { it.id == "s1" }.grad)} × ${fmt4(x2)} = ${fmt4(selectedNode.grad)}"
        "b" -> "∂L/∂b = ∂L/∂pre_act = ${fmt4(selectedNode.grad)}"
        "yhat" -> "∂L/∂ŷ = 2 · (ŷ - y) = 2 · (${fmt4(snap.prediction)} - ${fmt4(target)}) = ${fmt4(selectedNode.grad)}"
        "z" -> if (useRelu) "∂L/∂z = (z > 0 ? 1 : 0) · ∂L/∂ŷ = ${fmt4(selectedNode.grad)}"
               else "∂L/∂z = (1 - tanh²(z)) · ∂L/∂ŷ = ${fmt4(selectedNode.grad)}"
        "L" -> "L = (ŷ - y)² = ${fmt4(snap.loss)}  |  Base seed gradient ∂L/∂L = +1.0000"
        else -> "${selectedNode.label}: forward = ${fmt4(selectedNode.data)}, reverse grad ∂L/∂v = ${fmt4(selectedNode.grad)}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isExpandedTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("PREDICTION ŷ", fmt4(snap.prediction), palette.signalCyan, Modifier.weight(1f))
                MetricTile("TARGET y", fmt4(target), palette.textPrimary, Modifier.weight(1f))
                MetricTile("MSE LOSS L", String.format(Locale.US, "%.5f", snap.loss), palette.amber, Modifier.weight(1f))
                MetricTile(
                    "∂L/∂w1 , ∂L/∂w2",
                    String.format(
                        Locale.US,
                        "%+.3f , %+.3f",
                        snap.nodes.first { it.id == "w1" }.grad,
                        snap.nodes.first { it.id == "w2" }.grad
                    ),
                    palette.violet,
                    Modifier.weight(1.35f)
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("PREDICTION ŷ", fmt4(snap.prediction), palette.signalCyan, Modifier.weight(1f))
                MetricTile("TARGET y", fmt4(target), palette.textPrimary, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("MSE LOSS L", String.format(Locale.US, "%.5f", snap.loss), palette.amber, Modifier.weight(1f))
                MetricTile(
                    "∂L/∂w1 , ∂L/∂w2",
                    String.format(
                        Locale.US,
                        "%+.3f , %+.3f",
                        snap.nodes.first { it.id == "w1" }.grad,
                        snap.nodes.first { it.id == "w2" }.grad
                    ),
                    palette.violet,
                    Modifier.weight(1f)
                )
            }
        }

        // Interactive Labeled Computation DAG Canvas
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "COMPUTATION DAG (TAP ANY NODE • PULSES SHOW REVERSE ∂L/∂v FLOW)",
                        style = ApexTabularMono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.violet)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = !useRelu, onClick = { useRelu = false }, label = { Text("tanh", fontSize = 11.sp) })
                        FilterChip(selected = useRelu, onClick = { useRelu = true }, label = { Text("ReLU", fontSize = 11.sp) })
                    }
                }

                val edgePath = remember { Path() }
                var canvasSize by remember { mutableStateOf(Size.Zero) }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.codeBackground)
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .pointerInput(snap) {
                            detectTapGestures { tap ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                val padX = 56f
                                val padY = 30f
                                val hit = snap.nodes.minByOrNull { n ->
                                    val cx = padX + (n.col / 5f) * (w - padX * 2f)
                                    val cy = padY + n.row * (h - padY * 2f)
                                    val dx = tap.x - cx
                                    val dy = tap.y - cy
                                    dx * dx + dy * dy
                                }
                                if (hit != null) selectedNodeId = hit.id
                            }
                        }
                ) {
                    canvasSize = size
                    val w = size.width
                    val h = size.height
                    val padX = 56f
                    val padY = 30f
                    val nodeW = 92f
                    val nodeH = 44f

                    // Subtle blueprint dot grid
                    val gridStep = 28f
                    var gx = gridStep
                    while (gx < w) {
                        var gy = gridStep
                        while (gy < h) {
                            drawCircle(palette.border.copy(alpha = 0.35f), radius = 1f, center = Offset(gx, gy))
                            gy += gridStep
                        }
                        gx += gridStep
                    }

                    val posMap = snap.nodes.associate { n ->
                        val cx = padX + (n.col / 5f) * (w - padX * 2f)
                        val cy = padY + n.row * (h - padY * 2f)
                        n.id to Offset(cx, cy)
                    }

                    // Draw Bezier edges + arrowheads + animated reverse-mode gradient pulses
                    snap.edges.forEach { (u, v) ->
                        val p1 = posMap[u] ?: return@forEach
                        val p2 = posMap[v] ?: return@forEach
                        val start = Offset(p1.x + nodeW * 0.5f, p1.y)
                        val end = Offset(p2.x - nodeW * 0.5f, p2.y)
                        val srcNode = snap.nodes.first { it.id == u }
                        val mag = abs(srcNode.grad).toFloat().coerceIn(0f, 2f)
                        val strokeW = 1.6f + mag * 2.4f
                        val edgeColor = if (srcNode.grad >= 0) palette.bidEmerald else palette.askCrimson

                        val midX = 0.5f * (start.x + end.x)
                        edgePath.reset()
                        edgePath.moveTo(start.x, start.y)
                        edgePath.cubicTo(midX, start.y, midX, end.y, end.x, end.y)
                        drawPath(edgePath, edgeColor.copy(alpha = 0.55f), style = Stroke(width = strokeW))

                        // Forward arrowhead at destination
                        val angle = atan2(end.y - start.y, end.x - midX)
                        val arrowLen = 7f
                        drawLine(
                            color = edgeColor.copy(alpha = 0.8f),
                            start = end,
                            end = Offset(end.x - arrowLen * cos(angle - 0.5f), end.y - arrowLen * sin(angle - 0.5f)),
                            strokeWidth = 1.8f
                        )
                        drawLine(
                            color = edgeColor.copy(alpha = 0.8f),
                            start = end,
                            end = Offset(end.x - arrowLen * cos(angle + 0.5f), end.y - arrowLen * sin(angle + 0.5f)),
                            strokeWidth = 1.8f
                        )

                        // Animated reverse-mode pulse traveling BACKWARD (from end -> start)
                        val t = 1f - pulsePhase
                        val omt = 1f - t
                        val px = omt * omt * omt * start.x + 3 * omt * omt * t * midX + 3 * omt * t * t * midX + t * t * t * end.x
                        val py = omt * omt * omt * start.y + 3 * omt * omt * t * start.y + 3 * omt * t * t * end.y + t * t * t * end.y
                        drawCircle(color = edgeColor.copy(alpha = 0.3f), radius = 6.5f, center = Offset(px, py))
                        drawCircle(color = edgeColor, radius = 3.2f, center = Offset(px, py))
                    }

                    val headerStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    val valStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)

                    // Draw Labeled Institutional Node Cards
                    snap.nodes.forEach { n ->
                        val c = posMap[n.id] ?: return@forEach
                        val isSelected = n.id == selectedNodeId
                        val accent = when (n.op) {
                            "PARAM" -> palette.signalCyan
                            "LOSS" -> palette.amber
                            "ACT" -> palette.violet
                            else -> palette.bidEmerald
                        }
                        val left = c.x - nodeW * 0.5f
                        val top = c.y - nodeH * 0.5f

                        if (isSelected) {
                            drawRoundRect(
                                color = accent.copy(alpha = 0.22f),
                                topLeft = Offset(left - 4f, top - 4f),
                                size = Size(nodeW + 8f, nodeH + 8f),
                                cornerRadius = CornerRadius(9f, 9f)
                            )
                        }

                        drawRoundRect(
                            color = palette.surfaceElevated,
                            topLeft = Offset(left, top),
                            size = Size(nodeW, nodeH),
                            cornerRadius = CornerRadius(7f, 7f)
                        )
                        // Top colored header strip
                        drawRoundRect(
                            color = accent.copy(alpha = 0.22f),
                            topLeft = Offset(left, top),
                            size = Size(nodeW, 14f),
                            cornerRadius = CornerRadius(7f, 7f)
                        )
                        drawRoundRect(
                            color = if (isSelected) accent else accent.copy(alpha = 0.65f),
                            topLeft = Offset(left, top),
                            size = Size(nodeW, nodeH),
                            cornerRadius = CornerRadius(7f, 7f),
                            style = Stroke(width = if (isSelected) 2.4f else 1.2f)
                        )

                        val lblM = textMeasurer.measure(n.label, headerStyle.copy(color = accent))
                        drawText(lblM, topLeft = Offset(left + 5f, top + 1.5f))

                        val dataM = textMeasurer.measure(
                            String.format(Locale.US, "v:%+.2f", n.data),
                            valStyle.copy(color = palette.textPrimary)
                        )
                        drawText(dataM, topLeft = Offset(left + 5f, top + 16f))

                        val gradColor = if (n.grad >= 0) palette.bidEmerald else palette.askCrimson
                        val gradM = textMeasurer.measure(
                            String.format(Locale.US, "∂:%+.2f", n.grad),
                            valStyle.copy(color = gradColor, fontWeight = FontWeight.SemiBold)
                        )
                        drawText(gradM, topLeft = Offset(left + 5f, top + 28f))
                    }
                }

                // Chain-rule inspector strip for tapped node
                Surface(
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.violet.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "CHAIN RULE [${selectedNode.label}]:  $nodeFormula",
                        style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textPrimary),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // SGD Controls + Live Loss Sparkline + Sliders
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { stepSgd(1) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.bidEmerald, contentColor = palette.obsidian)
                    ) { Text("1-Step SGD", fontWeight = FontWeight.Bold, fontSize = 11.5.sp) }

                    OutlinedButton(
                        onClick = { stepSgd(10) },
                        border = BorderStroke(1.dp, palette.signalCyan.copy(alpha = 0.6f))
                    ) { Text("10-Step Converge", fontSize = 11.5.sp, color = palette.signalCyan) }

                    OutlinedButton(
                        onClick = {
                            w1 = 0.45; w2 = -0.65; b = 0.10
                            lossHistory.clear()
                            lossHistory.add(MicrogradDagEvaluator.evaluate(x1, x2, w1, w2, b, target, useRelu).loss.toFloat())
                        }
                    ) { Text("Reset", fontSize = 11.5.sp, color = palette.textSecondary) }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Live Loss Curve Sparkline
                    val sparkPath = remember { Path() }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.codeBackground)
                            .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(4.dp)
                    ) {
                        if (lossHistory.size >= 2) {
                            val maxL = (lossHistory.maxOrNull() ?: 1f).coerceAtLeast(0.05f)
                            sparkPath.reset()
                            lossHistory.forEachIndexed { idx, v ->
                                val sx = (idx.toFloat() / (lossHistory.size - 1)) * size.width
                                val sy = size.height - (v / maxL).coerceIn(0f, 1f) * size.height
                                if (idx == 0) sparkPath.moveTo(sx, sy) else sparkPath.lineTo(sx, sy)
                            }
                            drawPath(sparkPath, palette.amber, style = Stroke(width = 2.2f))
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "w1 = %+.3f", w1), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = w1.toFloat(), onValueChange = { w1 = it.toDouble() }, valueRange = -2f..2f)
                        Text(String.format(Locale.US, "w2 = %+.3f", w2), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = w2.toFloat(), onValueChange = { w2 = it.toDouble() }, valueRange = -2f..2f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "bias b = %+.3f", b), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = b.toFloat(), onValueChange = { b = it.toDouble() }, valueRange = -1.5f..1.5f)
                        Text(String.format(Locale.US, "Target y = %+.2f  |  LR = %.2f", target, lr), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = target.toFloat(), onValueChange = { target = it.toDouble() }, valueRange = -0.95f..0.95f)
                    }
                }
            }
        }
    }
}

// ==================== 3. CPYTHON 64-BIT HEAP VS NUMPY SIMD ARENA ====================

@Composable
private fun CPythonMemoryWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()
    var log10Ticks by rememberSaveable { mutableFloatStateOf(5.0f) }
    val tickCount = 10.0.pow(log10Ticks.toDouble()).toLong()
    val snap = remember(tickCount) { CPythonMemoryModel.compute(tickCount) }

    val simdScan = 0.25f

    fun fmtBytes(bytes: Long): String = when {
        bytes >= 1_048_576L -> String.format(Locale.US, "%.2f MB", bytes / 1_048_576.0)
        bytes >= 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isExpandedTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("TICK COUNT N", String.format(Locale.US, "%,d", snap.tickCount), palette.textPrimary, Modifier.weight(1f))
                MetricTile("PyList + PyFloat", fmtBytes(snap.pyListTotalBytes), palette.askCrimson, Modifier.weight(1.1f))
                MetricTile("NumPy float64", fmtBytes(snap.numpyTotalBytes), palette.bidEmerald, Modifier.weight(1.1f))
                MetricTile("COMPRESSION", String.format(Locale.US, "%.2fx smaller", snap.compressionRatio), palette.signalCyan, Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("TICK COUNT N", String.format(Locale.US, "%,d", snap.tickCount), palette.textPrimary, Modifier.weight(1f))
                MetricTile("COMPRESSION", String.format(Locale.US, "%.2fx smaller", snap.compressionRatio), palette.signalCyan, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile("PyList + PyFloat", fmtBytes(snap.pyListTotalBytes), palette.askCrimson, Modifier.weight(1f))
                MetricTile("NumPy float64", fmtBytes(snap.numpyTotalBytes), palette.bidEmerald, Modifier.weight(1f))
            }
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "TICK BUFFER SCALE (10² .. 5×10⁶ TICKS)",
                        style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                    )
                    ApexBadge(
                        text = "${String.format(Locale.US, "%,d", snap.cacheLinesNumpy)} ARM64 64B CACHE LINES",
                        accent = palette.bidEmerald
                    )
                }

                Slider(
                    value = log10Ticks,
                    onValueChange = { log10Ticks = it },
                    valueRange = 2.0f..6.7f,
                    colors = SliderDefaults.colors(thumbColor = palette.signalCyan, activeTrackColor = palette.signalCyan)
                )

                // Dynamic Proportional RAM Footprint Bar Comparison
                val maxRam = snap.pyDictTotalBytes.toFloat().coerceAtLeast(1f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RamComparisonRow("dict[int, float] (92 B/tick)", fmtBytes(snap.pyDictTotalBytes), snap.pyDictTotalBytes / maxRam, palette.amber)
                    RamComparisonRow("list[float] (33 B/tick: 8B ptr + 24B PyFloat)", fmtBytes(snap.pyListTotalBytes), snap.pyListTotalBytes / maxRam, palette.askCrimson)
                    RamComparisonRow("np.ndarray[float64] (8 B/tick contiguous)", fmtBytes(snap.numpyTotalBytes), snap.numpyTotalBytes / maxRam, palette.bidEmerald)
                }

                // Detailed Labeled Memory Anatomy Canvas with Hex Addresses & Live NEON SIMD Sweep
                val ptrPath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(255.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.codeBackground)
                        .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                ) {
                    val w = size.width
                    val h = size.height
                    val pad = 14f
                    val titleStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    val cellStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)

                    // Section 1: CPython PyListObject -> Scattered Heap PyFloatObjects
                    val topLabel = textMeasurer.measure(
                        "CPYTHON list[float]: ob_item* POINTER ARRAY -> SCATTERED 24-BYTE PyFloatObject HEAP (L1d MISS ~40 cyc)",
                        titleStyle.copy(color = palette.askCrimson)
                    )
                    drawText(topLabel, topLeft = Offset(pad, 8f))

                    val cols = 6
                    val slotW = (w - pad * 2f) / cols
                    val ptrY = 28f
                    val ptrH = 26f
                    val heapBaseY = 92f

                    for (i in 0 until cols) {
                        val px = pad + i * slotW
                        // Pointer array cell
                        drawRoundRect(
                            color = palette.askCrimson.copy(alpha = 0.16f),
                            topLeft = Offset(px, ptrY),
                            size = Size(slotW - 6f, ptrH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = palette.askCrimson.copy(alpha = 0.75f),
                            topLeft = Offset(px, ptrY),
                            size = Size(slotW - 6f, ptrH),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 1.2f)
                        )
                        val addrHex = String.format(Locale.US, "ptr[%d]", i)
                        val addrM = textMeasurer.measure(addrHex, cellStyle.copy(color = palette.textPrimary))
                        drawText(addrM, topLeft = Offset(px + 6f, ptrY + 6f))

                        // Scrambled heap address target
                        val targetIdx = (i * 5 + 1) % cols
                        val hx = pad + targetIdx * slotW
                        val hy = heapBaseY + (i % 2) * 32f

                        val startPt = Offset(px + (slotW - 6f) * 0.5f, ptrY + ptrH)
                        val endPt = Offset(hx + (slotW - 6f) * 0.5f, hy)
                        ptrPath.reset()
                        ptrPath.moveTo(startPt.x, startPt.y)
                        ptrPath.cubicTo(startPt.x, startPt.y + 22f, endPt.x, endPt.y - 22f, endPt.x, endPt.y)
                        drawPath(ptrPath, palette.askCrimson.copy(alpha = 0.58f), style = Stroke(width = 1.5f))

                        drawRoundRect(
                            color = palette.surfaceElevated,
                            topLeft = Offset(hx, hy),
                            size = Size(slotW - 6f, 26f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = palette.askCrimson,
                            topLeft = Offset(hx, hy),
                            size = Size(slotW - 6f, 26f),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 1.4f)
                        )
                        val slabM = textMeasurer.measure("rc|tp|f64", cellStyle.copy(color = palette.askCrimson))
                        drawText(slabM, topLeft = Offset(hx + 5f, hy + 6f))
                    }

                    // Divider
                    val divY = h - 86f
                    drawLine(
                        color = palette.border,
                        start = Offset(pad, divY),
                        end = Offset(w - pad, divY),
                        strokeWidth = 1f
                    )

                    // Section 2: Contiguous 64B Cache-Line Aligned NumPy float64 SIMD Arena
                    val botLabel = textMeasurer.measure(
                        "NUMPY float64 CONTIGUOUS ARENA: 8 × 8B PER 64-BYTE L1d CACHE LINE (ARM64 NEON SIMD HIT ~4 cyc)",
                        titleStyle.copy(color = palette.bidEmerald)
                    )
                    drawText(botLabel, topLeft = Offset(pad, divY + 8f))

                    val arenaY = h - 54f
                    val arenaH = 38f
                    val arenaW = w - pad * 2f
                    val cellCount = 8
                    val f64W = arenaW / cellCount

                    drawRoundRect(
                        color = palette.bidEmerald.copy(alpha = 0.14f),
                        topLeft = Offset(pad, arenaY),
                        size = Size(arenaW, arenaH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )

                    // Animated NEON 256-bit SIMD scanline sweeping 2 doubles at a time
                    val scanW = f64W * 2f
                    val scanX = pad + simdScan * (arenaW - scanW)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                palette.signalCyan.copy(alpha = 0.05f),
                                palette.signalCyan.copy(alpha = 0.42f),
                                palette.signalCyan.copy(alpha = 0.05f)
                            ),
                            startX = scanX,
                            endX = scanX + scanW
                        ),
                        topLeft = Offset(scanX, arenaY),
                        size = Size(scanW, arenaH),
                        cornerRadius = CornerRadius(5f, 5f)
                    )

                    for (i in 0 until cellCount) {
                        val cx = pad + i * f64W
                        drawRoundRect(
                            color = palette.bidEmerald,
                            topLeft = Offset(cx, arenaY),
                            size = Size(f64W - 2f, arenaH),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 1.6f)
                        )
                        val offsetTxt = textMeasurer.measure("+${i * 8}B", cellStyle.copy(color = palette.bidEmerald, fontWeight = FontWeight.Bold))
                        val valTxt = textMeasurer.measure("f64", cellStyle.copy(color = palette.textSecondary))
                        drawText(offsetTxt, topLeft = Offset(cx + 5f, arenaY + 5f))
                        drawText(valTxt, topLeft = Offset(cx + 5f, arenaY + 19f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RamComparisonRow(label: String, sizeText: String, fraction: Float, color: Color) {
    val palette = LocalStudioColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.textSecondary))
            Text(sizeText, style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.codeBackground)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .background(color)
            )
        }
    }
}

// ==================== 4. KELLY CRITERION MONTE CARLO + GROWTH CURVE ====================

@Composable
private fun KellySimulatorWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()
    var winProb by rememberSaveable { mutableFloatStateOf(0.56f) }
    var payoffB by rememberSaveable { mutableFloatStateOf(1.20f) }
    var horizon by rememberSaveable { mutableFloatStateOf(220f) }
    var fatTails by rememberSaveable { mutableStateOf(false) }
    var seed by rememberSaveable { mutableIntStateOf(101) }

    val sim = remember(winProb, payoffB, horizon.toInt(), fatTails, seed) {
        KellyMonteCarloEngine.simulate(
            winProb = winProb.toDouble(),
            payoffB = payoffB.toDouble(),
            horizonTrades = horizon.toInt(),
            includeFatTailShocks = fatTails,
            seed = seed
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("FULL KELLY f*", String.format(Locale.US, "%.2f%%", sim.fullKellyFraction * 100.0), palette.signalCyan, Modifier.weight(1f))
            MetricTile("HALF KELLY (0.5f*)", String.format(Locale.US, "%.2f%%", sim.fullKellyFraction * 50.0), palette.bidEmerald, Modifier.weight(1f))
            MetricTile("MAX LOG GROWTH g(f*)", String.format(Locale.US, "%+.4f / trd", sim.expectedLogGrowthFull), palette.amber, Modifier.weight(1f))
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "LOG10 EQUITY FAN (HALF=EMERALD • FULL=CYAN • 1.85× OVER-KELLY=CRIMSON)",
                        style = ApexTabularMono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                    )
                    OutlinedButton(
                        onClick = { seed += 17 },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Reseed Paths", fontSize = 11.sp, color = palette.amber)
                    }
                }

                // Equity Fan Chart + Concave Growth Curve g(f)
                val curvePath = remember { Path() }
                val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Main Monte Carlo Log-Wealth Chart with Axes & Ruin Zone
                    Canvas(
                        modifier = Modifier
                            .weight(if (isExpandedTablet) 0.68f else 1f)
                            .height(245.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.codeBackground)
                            .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    ) {
                        val padL = 48f
                        val padR = 14f
                        val padT = 14f
                        val padB = 26f
                        val cw = (size.width - padL - padR).coerceAtLeast(40f)
                        val ch = (size.height - padT - padB).coerceAtLeast(40f)
                        val bottomY = padT + ch

                        var minY = -1.2f
                        var maxY = 1.6f
                        sim.summaries.forEach { s ->
                            s.representativePaths.forEach { arr ->
                                arr.forEach { v ->
                                    minY = min(minY, v)
                                    maxY = max(maxY, v)
                                }
                            }
                        }
                        val spanY = max(0.6f, maxY - minY)
                        fun mapY(logVal: Float): Float = (bottomY - ((logVal - minY) / spanY) * ch).coerceIn(padT, bottomY)

                        val axisStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = palette.textMuted)

                        // Shaded Ruin Zone (< 0.2x wealth => log10(0.2) ≈ -0.699)
                        val ruinY = mapY(-0.699f)
                        drawRect(
                            color = palette.askCrimson.copy(alpha = 0.12f),
                            topLeft = Offset(padL, ruinY),
                            size = Size(cw, (bottomY - ruinY).coerceAtLeast(0f))
                        )
                        val ruinLbl = textMeasurer.measure("RUIN ZONE (<0.2x)", axisStyle.copy(color = palette.askCrimson.copy(alpha = 0.85f)))
                        drawText(ruinLbl, topLeft = Offset(padL + 6f, (ruinY + 3f).coerceAtMost(bottomY - 14f)))

                        // Y-axis wealth gridlines (-1=0.1x, 0=1x, +1=10x, +2=100x)
                        val yTicks = listOf(-1f to "0.1x", 0f to "1.0x", 1f to "10x", 2f to "100x")
                        yTicks.forEach { (lv, lbl) ->
                            if (lv in minY..maxY) {
                                val gy = mapY(lv)
                                drawLine(
                                    color = if (lv == 0f) palette.textMuted.copy(alpha = 0.7f) else palette.border.copy(alpha = 0.5f),
                                    start = Offset(padL, gy),
                                    end = Offset(padL + cw, gy),
                                    strokeWidth = if (lv == 0f) 1.5f else 1f,
                                    pathEffect = if (lv == 0f) null else dashEffect
                                )
                                val m = textMeasurer.measure(lbl, axisStyle)
                                drawText(m, topLeft = Offset(6f, (gy - m.size.height * 0.5f).coerceIn(2f, bottomY - 12f)))
                            }
                        }

                        // X-axis Trade Horizon Ticks
                        for (k in 0..4) {
                            val frac = k / 4f
                            val tx = padL + frac * cw
                            val tNum = (horizon.toInt() * frac).toInt()
                            val m = textMeasurer.measure("T=$tNum", axisStyle)
                            drawText(m, topLeft = Offset((tx - m.size.width * 0.5f).coerceIn(padL, size.width - m.size.width - 4f), bottomY + 6f))
                        }

                        // Plot individual Monte Carlo paths + bold Median path for each strategy
                        sim.summaries.forEachIndexed { sIdx, strat ->
                            val c = when (sIdx) {
                                0 -> palette.bidEmerald
                                1 -> palette.signalCyan
                                else -> palette.askCrimson
                            }
                            strat.representativePaths.forEach { arr ->
                                curvePath.reset()
                                val n = max(1, arr.size - 1)
                                arr.forEachIndexed { t, logVal ->
                                    val x = padL + (t.toFloat() / n) * cw
                                    val y = mapY(logVal)
                                    if (t == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
                                }
                                drawPath(curvePath, c.copy(alpha = 0.24f), style = Stroke(width = 1.1f))
                            }

                            // Compute pointwise median curve across representative paths
                            if (strat.representativePaths.isNotEmpty()) {
                                val steps = strat.representativePaths.first().size
                                curvePath.reset()
                                for (t in 0 until steps) {
                                    val valsAtT = strat.representativePaths.map { it[t] }.sorted()
                                    val med = valsAtT[valsAtT.size / 2]
                                    val x = padL + (t.toFloat() / max(1, steps - 1)) * cw
                                    val y = mapY(med)
                                    if (t == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
                                }
                                drawPath(curvePath, c, style = Stroke(width = 2.8f, cap = StrokeCap.Round))
                            }
                        }
                    }

                    // Concave Kelly Growth Parabola g(f) on tablet landscape
                    if (isExpandedTablet) {
                        val gPath = remember { Path() }
                        Canvas(
                            modifier = Modifier
                                .weight(0.32f)
                                .height(245.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.codeBackground)
                                .border(1.dp, palette.border.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        ) {
                            val padL = 16f
                            val padR = 12f
                            val padT = 26f
                            val padB = 26f
                            val cw = (size.width - padL - padR).coerceAtLeast(30f)
                            val ch = (size.height - padT - padB).coerceAtLeast(30f)
                            val bottomY = padT + ch

                            val hdr = textMeasurer.measure(
                                "GROWTH CURVE g(f)",
                                TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = palette.amber)
                            )
                            drawText(hdr, topLeft = Offset(padL, 7f))

                            val fMax = (sim.fullKellyFraction * 2.3).coerceIn(0.25, 0.96)
                            val pts = (0..60).map { i ->
                                val f = (i / 60.0) * fMax
                                val g = winProb * ln(max(1e-5, 1.0 + payoffB * f)) + (1.0 - winProb) * ln(max(1e-5, 1.0 - f))
                                f to g
                            }
                            val gMax = (pts.maxOfOrNull { it.second } ?: 0.01).coerceAtLeast(0.005)
                            val gMin = (pts.minOfOrNull { it.second } ?: -0.02).coerceAtMost(-gMax * 0.5)
                            val gSpan = max(1e-4, gMax - gMin)

                            fun gx(f: Double) = padL + ((f / fMax) * cw).toFloat()
                            fun gy(g: Double) = (bottomY - ((g - gMin) / gSpan) * ch).toFloat().coerceIn(padT, bottomY)

                            // Zero growth line
                            val zY = gy(0.0)
                            drawLine(palette.border, Offset(padL, zY), Offset(padL + cw, zY), strokeWidth = 1.2f)

                            gPath.reset()
                            pts.forEachIndexed { idx, (f, g) ->
                                if (idx == 0) gPath.moveTo(gx(f), gy(g)) else gPath.lineTo(gx(f), gy(g))
                            }
                            drawPath(gPath, palette.amber, style = Stroke(width = 2.4f))

                            // Mark Half-Kelly, Full-Kelly, Over-Kelly dots
                            val markers = listOf(
                                Triple(sim.fullKellyFraction * 0.5, palette.bidEmerald, "0.5f*"),
                                Triple(sim.fullKellyFraction, palette.signalCyan, "f*"),
                                Triple(min(0.95, sim.fullKellyFraction * 1.85), palette.askCrimson, "1.85f*")
                            )
                            markers.forEach { (fm, col, lbl) ->
                                val gm = winProb * ln(max(1e-5, 1.0 + payoffB * fm)) + (1.0 - winProb) * ln(max(1e-5, 1.0 - fm))
                                val mx = gx(fm)
                                val my = gy(gm)
                                drawCircle(col, radius = 5f, center = Offset(mx, my))
                                val m = textMeasurer.measure(lbl, TextStyle(fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, color = col))
                                drawText(m, topLeft = Offset((mx - 10f).coerceIn(padL, size.width - m.size.width - 4f), (my - 15f).coerceIn(padT, bottomY - 12f)))
                            }
                        }
                    }
                }

                // Strategy Summary Cards
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    sim.summaries.forEachIndexed { idx, s ->
                        val accent = when (idx) {
                            0 -> palette.bidEmerald
                            1 -> palette.signalCyan
                            else -> palette.askCrimson
                        }
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(s.label, style = ApexTabularMono.copy(fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold))
                                Text(String.format(Locale.US, "Stake f = %.1f%%", s.fraction * 100.0), style = ApexTabularMono.copy(fontSize = 11.sp))
                                Text(String.format(Locale.US, "Median: %.2fx", s.medianTerminalWealth), style = ApexTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold))
                                Text(String.format(Locale.US, "MaxDD: %.1f%%", s.medianMaxDrawdownPct), style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.amber))
                                Text("Ruin (<0.2x): ${s.ruinCount}/28", style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
                            }
                        }
                    }
                }

                // Interactive Parameter Controls
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "Win Probability p = %.1f%%", winProb * 100f), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = winProb, onValueChange = { winProb = it }, valueRange = 0.44f..0.70f)
                        Text(String.format(Locale.US, "Payoff Asymmetry b = %.2f : 1", payoffB), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = payoffB, onValueChange = { payoffB = it }, valueRange = 0.85f..2.20f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Trade Horizon T = ${horizon.toInt()} trades", style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = horizon, onValueChange = { horizon = it }, valueRange = 60f..360f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("3% Fat-Tail Jump Shocks (-1.45R)", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.askCrimson))
                            Switch(checked = fatTails, onCheckedChange = { fatTails = it })
                        }
                    }
                }
            }
        }
    }
}

private fun fmt4(v: Double): String = String.format(Locale.US, "%+.4f", v)

@Composable
private fun MetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(label, style = ApexTabularMono.copy(fontSize = 9.5.sp, color = palette.textMuted))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                maxLines = 1,
                style = ApexTabularMono.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = valueColor)
            )
        }
    }
}
