package com.quantapex.os.feature.simulators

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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.model.SimulatorKind
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

@Composable
fun SimulatorsScreen(
    isExpandedTablet: Boolean,
    initialSimulator: SimulatorKind = SimulatorKind.SIM_LOB,
    onOpenInPythonPlayground: (labKey: String) -> Unit
) {
    val palette = LocalStudioColors.current
    var selectedKind by rememberSaveable(initialSimulator) { mutableStateOf(initialSimulator) }
    val tabs = SimulatorKind.entries

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.obsidian)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "BARE-METAL QUANT & ML SIMULATORS",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "100% Native Hardware-Accelerated Compose Canvas • Anti-Black-Box First Principles",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            OutlinedButton(
                onClick = {
                    val labKey = when (selectedKind) {
                        SimulatorKind.SIM_LOB -> "lob_matching"
                        SimulatorKind.SIM_MICROGRAD -> "micrograd"
                        SimulatorKind.SIM_CPYTHON_MEMORY -> "cpython_mem"
                        SimulatorKind.SIM_KELLY -> "kelly_statarb"
                    }
                    onOpenInPythonPlayground(labKey)
                }
            ) {
                Text("Inspect Python Code →", style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.signalCyan))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        TabRow(
            selectedTabIndex = tabs.indexOf(selectedKind),
            containerColor = palette.surface,
            contentColor = palette.signalCyan
        ) {
            tabs.forEach { kind ->
                Tab(
                    selected = selectedKind == kind,
                    onClick = { selectedKind = kind },
                    text = {
                        Text(
                            text = kind.title,
                            style = ApexTabularMono.copy(
                                fontSize = 11.5.sp,
                                color = if (selectedKind == kind) palette.signalCyan else palette.textMuted
                            )
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedKind) {
            SimulatorKind.SIM_LOB -> LobSimulatorWorkspace(isExpandedTablet)
            SimulatorKind.SIM_MICROGRAD -> MicrogradSimulatorWorkspace(isExpandedTablet)
            SimulatorKind.SIM_CPYTHON_MEMORY -> CPythonMemoryWorkspace(isExpandedTablet)
            SimulatorKind.SIM_KELLY -> KellySimulatorWorkspace(isExpandedTablet)
        }
    }
}

// ==================== 1. L2 LIMIT ORDER BOOK SANDBOX ====================

@Composable
private fun LobSimulatorWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val engine = remember { IntegerTickLobEngine() }
    var snap by remember { mutableStateOf(engine.snapshot()) }
    var livePoissonFlow by rememberSaveable { mutableStateOf(false) }
    var orderSize by rememberSaveable { mutableFloatStateOf(150f) }
    var limitOffsetTicks by rememberSaveable { mutableFloatStateOf(0f) }

    LaunchedEffect(livePoissonFlow) {
        val rng = Random(System.currentTimeMillis())
        while (livePoissonFlow) {
            engine.stepPoissonOrderFlow(rng)
            snap = engine.snapshot()
            delay(170L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Microstructure Metrics Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile("MID PRICE", String.format(Locale.US, "$%.4f", snap.midPrice), palette.textPrimary, Modifier.weight(1f))
            MetricTile("MICROPRICE", String.format(Locale.US, "$%.4f", snap.microprice), palette.signalCyan, Modifier.weight(1f))
            MetricTile("SPREAD", String.format(Locale.US, "%.2f bps", snap.spreadBps), palette.amber, Modifier.weight(1f))
            MetricTile(
                "CUMULATIVE OFI",
                String.format(Locale.US, "%+d", snap.cumulativeOfi),
                if (snap.cumulativeOfi >= 0) palette.bidEmerald else palette.askCrimson,
                Modifier.weight(1f)
            )
            if (isExpandedTablet) {
                MetricTile(
                    "QUEUE IMB",
                    String.format(Locale.US, "%+.3f", snap.queueImbalance),
                    if (snap.queueImbalance >= 0) palette.bidEmerald else palette.askCrimson,
                    Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cumulative Depth Wall Canvas + Price Ladder
            Surface(
                color = palette.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.weight(if (isExpandedTablet) 0.62f else 1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("L2 CUMULATIVE DEPTH WALL & LADDER", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.signalCyan))
                        ApexBadge(text = "INTEGER TICKS (1 tick = \$0.01)", accent = palette.bidEmerald)
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    val bidPath = remember { Path() }
                    val askPath = remember { Path() }
                    val wallStroke = remember { Stroke(width = 3f) }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(175.dp)
                            .background(palette.codeBackground, RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val midX = w * 0.5f

                        var cumBid = 0
                        val bidCumList = snap.bids.map { (px, q) ->
                            cumBid += q
                            px to cumBid
                        }
                        var cumAsk = 0
                        val askCumList = snap.asks.map { (px, q) ->
                            cumAsk += q
                            px to cumAsk
                        }
                        val maxCum = max(1, max(cumBid, cumAsk)).toFloat()

                        // Draw Bid Depth Staircase (left half)
                        bidPath.reset()
                        bidPath.moveTo(midX - 4f, h)
                        bidCumList.forEachIndexed { idx, (_, cVol) ->
                            val x = midX - 8f - (idx + 1).toFloat() / max(1, bidCumList.size) * (midX - 16f)
                            val y = h - (cVol / maxCum) * (h - 12f)
                            bidPath.lineTo(x, y)
                        }
                        bidPath.lineTo(4f, h)
                        bidPath.close()
                        drawPath(bidPath, palette.bidEmerald.copy(alpha = 0.22f))
                        drawPath(bidPath, palette.bidEmerald, style = wallStroke)

                        // Draw Ask Depth Staircase (right half)
                        askPath.reset()
                        askPath.moveTo(midX + 4f, h)
                        askCumList.forEachIndexed { idx, (_, cVol) ->
                            val x = midX + 8f + (idx + 1).toFloat() / max(1, askCumList.size) * (midX - 16f)
                            val y = h - (cVol / maxCum) * (h - 12f)
                            askPath.lineTo(x, y)
                        }
                        askPath.lineTo(w - 4f, h)
                        askPath.close()
                        drawPath(askPath, palette.askCrimson.copy(alpha = 0.22f))
                        drawPath(askPath, palette.askCrimson, style = wallStroke)

                        // Mid-price divider
                        drawLine(
                            color = palette.amber,
                            start = Offset(midX, 0f),
                            end = Offset(midX, h),
                            strokeWidth = 2f
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bid vs Ask Level-2 Rows
                    val maxLvlVol = max(
                        snap.bids.maxOfOrNull { it.second } ?: 1,
                        snap.asks.maxOfOrNull { it.second } ?: 1
                    ).toFloat()

                    val rows = max(snap.bids.size, snap.asks.size).coerceAtMost(6)
                    for (idx in 0 until rows) {
                        val b = snap.bids.getOrNull(idx)
                        val a = snap.asks.getOrNull(idx)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (b != null) {
                                    val frac = (b.second / maxLvlVol).coerceIn(0.05f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(22.dp)
                                            .align(Alignment.CenterEnd)
                                            .background(palette.bidEmerald.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${b.second}", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textSecondary))
                                        Text(
                                            String.format(Locale.US, "%.2f", b.first * 0.01),
                                            style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.bidEmerald, fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                if (a != null) {
                                    val frac = (a.second / maxLvlVol).coerceIn(0.05f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(22.dp)
                                            .align(Alignment.CenterStart)
                                            .background(palette.askCrimson.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            String.format(Locale.US, "%.2f", a.first * 0.01),
                                            style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.askCrimson, fontWeight = FontWeight.Bold)
                                        )
                                        Text("${a.second}", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.textSecondary))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isExpandedTablet) {
                LobControlAndTapeCard(
                    snap = snap,
                    livePoissonFlow = livePoissonFlow,
                    orderSize = orderSize,
                    limitOffsetTicks = limitOffsetTicks,
                    onToggleLive = { livePoissonFlow = it },
                    onSizeChange = { orderSize = it },
                    onOffsetChange = { limitOffsetTicks = it },
                    onMarketBuy = {
                        engine.submitMarketOrder(true, orderSize.toInt())
                        snap = engine.snapshot()
                    },
                    onMarketSell = {
                        engine.submitMarketOrder(false, orderSize.toInt())
                        snap = engine.snapshot()
                    },
                    onLimitBuy = {
                        engine.submitLimitOrder(true, snap.bestBidTicks + limitOffsetTicks.toLong(), orderSize.toInt())
                        snap = engine.snapshot()
                    },
                    onLimitSell = {
                        engine.submitLimitOrder(false, snap.bestAskTicks - limitOffsetTicks.toLong(), orderSize.toInt())
                        snap = engine.snapshot()
                    },
                    onReset = {
                        livePoissonFlow = false
                        engine.resetDefaultBook()
                        snap = engine.snapshot()
                    },
                    modifier = Modifier.weight(0.38f)
                )
            }
        }

        if (!isExpandedTablet) {
            LobControlAndTapeCard(
                snap = snap,
                livePoissonFlow = livePoissonFlow,
                orderSize = orderSize,
                limitOffsetTicks = limitOffsetTicks,
                onToggleLive = { livePoissonFlow = it },
                onSizeChange = { orderSize = it },
                onOffsetChange = { limitOffsetTicks = it },
                onMarketBuy = {
                    engine.submitMarketOrder(true, orderSize.toInt())
                    snap = engine.snapshot()
                },
                onMarketSell = {
                    engine.submitMarketOrder(false, orderSize.toInt())
                    snap = engine.snapshot()
                },
                onLimitBuy = {
                    engine.submitLimitOrder(true, snap.bestBidTicks + limitOffsetTicks.toLong(), orderSize.toInt())
                    snap = engine.snapshot()
                },
                onLimitSell = {
                    engine.submitLimitOrder(false, snap.bestAskTicks - limitOffsetTicks.toLong(), orderSize.toInt())
                    snap = engine.snapshot()
                },
                onReset = {
                    livePoissonFlow = false
                    engine.resetDefaultBook()
                    snap = engine.snapshot()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LobControlAndTapeCard(
    snap: LobSnapshot,
    livePoissonFlow: Boolean,
    orderSize: Float,
    limitOffsetTicks: Float,
    onToggleLive: (Boolean) -> Unit,
    onSizeChange: (Float) -> Unit,
    onOffsetChange: (Float) -> Unit,
    onMarketBuy: () -> Unit,
    onMarketSell: () -> Unit,
    onLimitBuy: () -> Unit,
    onLimitSell: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("ORDER INJECTION & POISSON FLOW", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.amber))
                Switch(checked = livePoissonFlow, onCheckedChange = onToggleLive)
            }

            Text("Order Qty: ${orderSize.toInt()} shares", style = ApexTabularMono.copy(fontSize = 12.sp))
            Slider(value = orderSize, onValueChange = onSizeChange, valueRange = 25f..600f)

            Text(
                text = "Limit Offset vs Best Quote: ${limitOffsetTicks.toInt()} ticks",
                style = ApexTabularMono.copy(fontSize = 12.sp)
            )
            Slider(value = limitOffsetTicks, onValueChange = onOffsetChange, valueRange = -3f..2f, steps = 4)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onMarketBuy,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.bidEmerald, contentColor = palette.obsidian),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(6.dp)
                ) { Text("MKT BUY", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }

                Button(
                    onClick = onMarketSell,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.askCrimson, contentColor = palette.obsidian),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(6.dp)
                ) { Text("MKT SELL", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onLimitBuy, modifier = Modifier.weight(1f)) {
                    Text("+ LIMIT BID", fontSize = 11.sp, color = palette.bidEmerald)
                }
                OutlinedButton(onClick = onLimitSell, modifier = Modifier.weight(1f)) {
                    Text("+ LIMIT ASK", fontSize = 11.sp, color = palette.askCrimson)
                }
                OutlinedButton(onClick = onReset) {
                    Text("RESET", fontSize = 11.sp, color = palette.textSecondary)
                }
            }

            Text("LIVE EXECUTION TAPE", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textMuted))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.codeBackground, RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (snap.recentTrades.isEmpty()) {
                    Text("Inject a Market order or cross the spread to print trades.", style = MaterialTheme.typography.bodySmall)
                } else {
                    snap.recentTrades.take(7).forEach { t ->
                        val c = if (t.aggressorSide == "BUY") palette.bidEmerald else palette.askCrimson
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("#${t.seq} ${t.aggressorSide}", style = ApexTabularMono.copy(fontSize = 11.sp, color = c))
                            Text(
                                String.format(Locale.US, "$%.2f × %d", t.priceTicks * 0.01, t.qty),
                                style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textPrimary)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== 2. MICROGRAD BACKPROP DAG ====================

@Composable
private fun MicrogradSimulatorWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    var x1 by rememberSaveable { mutableDoubleStateOf(0.80) }
    var x2 by rememberSaveable { mutableDoubleStateOf(-0.40) }
    var w1 by rememberSaveable { mutableDoubleStateOf(0.45) }
    var w2 by rememberSaveable { mutableDoubleStateOf(-0.65) }
    var b by rememberSaveable { mutableDoubleStateOf(0.10) }
    var target by rememberSaveable { mutableDoubleStateOf(0.75) }
    var lr by rememberSaveable { mutableDoubleStateOf(0.20) }
    var useRelu by rememberSaveable { mutableStateOf(false) }

    val snap = remember(x1, x2, w1, w2, b, target, useRelu) {
        MicrogradDagEvaluator.evaluate(x1, x2, w1, w2, b, target, useRelu)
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
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("PREDICTION y_hat", String.format(Locale.US, "%+.4f", snap.prediction), palette.signalCyan, Modifier.weight(1f))
            MetricTile("TARGET y", String.format(Locale.US, "%+.4f", target), palette.textPrimary, Modifier.weight(1f))
            MetricTile("MSE LOSS L", String.format(Locale.US, "%.6f", snap.loss), palette.amber, Modifier.weight(1f))
            MetricTile(
                "dL/dw1 , dL/dw2",
                String.format(
                    Locale.US,
                    "%+.3f , %+.3f",
                    snap.nodes.first { it.id == "w1" }.grad,
                    snap.nodes.first { it.id == "w2" }.grad
                ),
                palette.violet,
                Modifier.weight(1.3f)
            )
        }

        // Computational DAG Canvas + Node Table
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "REVERSE-MODE AUTOGRAD COMPUTATIONAL DAG (EDGE WIDTH = |dL/dv|)",
                        style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.signalCyan)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useRelu,
                            onClick = { useRelu = false },
                            label = { Text("tanh", fontSize = 11.sp) }
                        )
                        FilterChip(
                            selected = useRelu,
                            onClick = { useRelu = true },
                            label = { Text("ReLU", fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val edgePath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(palette.codeBackground, RoundedCornerShape(8.dp))
                        .padding(14.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val posMap = snap.nodes.associate { n ->
                        val x = (n.col / 5f) * (w - 60f) + 30f
                        val y = n.row * (h - 28f) + 14f
                        n.id to Offset(x, y)
                    }

                    snap.edges.forEach { (u, v) ->
                        val p1 = posMap[u] ?: return@forEach
                        val p2 = posMap[v] ?: return@forEach
                        val srcNode = snap.nodes.first { it.id == u }
                        val mag = abs(srcNode.grad).toFloat().coerceIn(0f, 2f)
                        val strokeW = 1.8f + mag * 3.0f
                        val edgeColor = if (srcNode.grad >= 0) palette.bidEmerald else palette.askCrimson

                        edgePath.reset()
                        edgePath.moveTo(p1.x, p1.y)
                        val midX = 0.5f * (p1.x + p2.x)
                        edgePath.cubicTo(midX, p1.y, midX, p2.y, p2.x, p2.y)
                        drawPath(edgePath, edgeColor.copy(alpha = 0.72f), style = Stroke(width = strokeW))
                    }

                    snap.nodes.forEach { n ->
                        val center = posMap[n.id] ?: return@forEach
                        val nodeColor = when (n.op) {
                            "PARAM" -> palette.signalCyan
                            "LOSS" -> palette.amber
                            "ACT" -> palette.violet
                            else -> palette.bidEmerald
                        }
                        drawRoundRect(
                            color = palette.surfaceElevated,
                            topLeft = Offset(center.x - 24f, center.y - 14f),
                            size = Size(48f, 28f),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = nodeColor,
                            topLeft = Offset(center.x - 24f, center.y - 14f),
                            size = Size(48f, 28f),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(width = 2f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Exact Forward Data + Backward Gradient Inspector Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    snap.nodes.filter { it.op == "PARAM" || it.op == "ACT" || it.op == "LOSS" }.forEach { n ->
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(n.label, style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.signalCyan))
                                Text(
                                    String.format(Locale.US, "data: %+.4f", n.data),
                                    style = ApexTabularMono.copy(fontSize = 11.sp)
                                )
                                Text(
                                    String.format(Locale.US, "grad: %+.4f", n.grad),
                                    style = ApexTabularMono.copy(
                                        fontSize = 11.sp,
                                        color = if (n.grad >= 0) palette.bidEmerald else palette.askCrimson
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Parameter Sliders + SGD Step Buttons
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { stepSgd(1) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.bidEmerald, contentColor = palette.obsidian)
                    ) { Text("1-Step SGD Update", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                    OutlinedButton(onClick = { stepSgd(10) }) {
                        Text("10-Step Converge", fontSize = 12.sp, color = palette.signalCyan)
                    }

                    OutlinedButton(
                        onClick = {
                            w1 = 0.45
                            w2 = -0.65
                            b = 0.10
                        }
                    ) {
                        Text("Reset Weights", fontSize = 12.sp, color = palette.textSecondary)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "w1 = %+.3f", w1), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = w1.toFloat(), onValueChange = { w1 = it.toDouble() }, valueRange = -2f..2f)
                        Text(String.format(Locale.US, "w2 = %+.3f", w2), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = w2.toFloat(), onValueChange = { w2 = it.toDouble() }, valueRange = -2f..2f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "bias b = %+.3f", b), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = b.toFloat(), onValueChange = { b = it.toDouble() }, valueRange = -1.5f..1.5f)
                        Text(String.format(Locale.US, "Target y = %+.2f  |  LR = %.2f", target, lr), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = target.toFloat(), onValueChange = { target = it.toDouble() }, valueRange = -0.95f..0.95f)
                    }
                }
            }
        }
    }
}

// ==================== 3. CPYTHON 64-BIT HEAP VS NUMPY BUFFER ====================

@Composable
private fun CPythonMemoryWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    var log10Ticks by rememberSaveable { mutableFloatStateOf(5.0f) } // 10^5 = 100,000 ticks
    val tickCount = 10.0.pow(log10Ticks.toDouble()).toLong()
    val snap = remember(tickCount) { CPythonMemoryModel.compute(tickCount) }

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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MetricTile("TICK COUNT N", String.format(Locale.US, "%,d", snap.tickCount), palette.textPrimary, Modifier.weight(1f))
            MetricTile("PyList + PyFloat (33B/tick)", fmtBytes(snap.pyListTotalBytes), palette.askCrimson, Modifier.weight(1.2f))
            MetricTile("NumPy float64 (8B/tick)", fmtBytes(snap.numpyTotalBytes), palette.bidEmerald, Modifier.weight(1.2f))
            MetricTile("RAM COMPRESSION", String.format(Locale.US, "%.2fx smaller", snap.compressionRatio), palette.signalCyan, Modifier.weight(1f))
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Adjust Market Tick Buffer Size (10^2 to 5×10^6 ticks)",
                    style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.signalCyan)
                )
                Slider(value = log10Ticks, onValueChange = { log10Ticks = it }, valueRange = 2.0f..6.7f)

                Text(
                    "ARM64 64-BIT HEAP POINTER INDIRECTION VS 64-BYTE L1d CACHE LINES",
                    style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.amber)
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .background(palette.codeBackground, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    // Top half: Scattered PyListObject -> scattered 24B PyFloatObjects (L1d cache misses)
                    val boxCount = 8
                    val slotW = (w - 24f) / boxCount
                    for (i in 0 until boxCount) {
                        val ptrX = 12f + i * slotW
                        drawRoundRect(
                            color = palette.askCrimson.copy(alpha = 0.25f),
                            topLeft = Offset(ptrX, 12f),
                            size = Size(slotW - 6f, 22f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        // Scrambled heap target slot showing non-contiguous pointer chasing
                        val targetSlot = ((i * 5 + 3) % boxCount)
                        val heapX = 12f + targetSlot * slotW
                        val heapY = 62f + (i % 2) * 14f
                        drawLine(
                            color = palette.askCrimson.copy(alpha = 0.7f),
                            start = Offset(ptrX + (slotW - 6f) * 0.5f, 34f),
                            end = Offset(heapX + (slotW - 6f) * 0.5f, heapY),
                            strokeWidth = 1.8f
                        )
                        drawRoundRect(
                            color = palette.askCrimson,
                            topLeft = Offset(heapX, heapY),
                            size = Size(slotW - 6f, 24f),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 1.6f)
                        )
                    }

                    // Bottom half: Contiguous 64-byte aligned NumPy float64 SIMD arena (8 floats per 64B cache line)
                    val arenaY = h - 46f
                    drawRoundRect(
                        color = palette.bidEmerald.copy(alpha = 0.22f),
                        topLeft = Offset(12f, arenaY),
                        size = Size(w - 24f, 34f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    for (i in 0 until boxCount) {
                        val cellX = 12f + i * slotW
                        drawRoundRect(
                            color = palette.bidEmerald,
                            topLeft = Offset(cellX, arenaY),
                            size = Size(slotW - 2f, 34f),
                            cornerRadius = CornerRadius(4f, 4f),
                            style = Stroke(width = 2f)
                        )
                    }
                }

                Text(
                    text = "Top (Crimson): PyListObject stores 8-byte PyObject* pointers chasing scattered 24-byte PyFloatObjects (8B ob_refcnt + 8B ob_type* + 8B double) -> pointer indirection defeats hardware prefetcher.\n" +
                        "Bottom (Emerald): Contiguous float64 NumPy / Numba ring buffer packs 8 prices per 64-byte ARM64 cache line (${String.format(Locale.US, "%,d", snap.cacheLinesNumpy)} cache lines total) -> NEON SIMD throughput.",
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary)
                )
            }
        }
    }
}

// ==================== 4. KELLY CRITERION MONTE CARLO ====================

@Composable
private fun KellySimulatorWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    var winProb by rememberSaveable { mutableFloatStateOf(0.55f) }
    var payoffB by rememberSaveable { mutableFloatStateOf(1.15f) }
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
            MetricTile("OPTIMAL FULL KELLY f*", String.format(Locale.US, "%.2f%%", sim.fullKellyFraction * 100.0), palette.signalCyan, Modifier.weight(1f))
            MetricTile("RECOMMENDED HALF KELLY", String.format(Locale.US, "%.2f%%", sim.fullKellyFraction * 50.0), palette.bidEmerald, Modifier.weight(1f))
            MetricTile("LOG GROWTH g(f*)", String.format(Locale.US, "%+.4f / trade", sim.expectedLogGrowthFull), palette.amber, Modifier.weight(1f))
        }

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
                        "LOG10 EQUITY FAN: HALF-KELLY (EMERALD) vs FULL-KELLY (CYAN) vs OVER-KELLY RUIN (CRIMSON)",
                        style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.signalCyan)
                    )
                    OutlinedButton(onClick = { seed += 17 }) {
                        Text("Reseed Monte Carlo", fontSize = 11.sp, color = palette.amber)
                    }
                }

                val curvePath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .background(palette.codeBackground, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    var minY = -1.2f
                    var maxY = 1.5f
                    sim.summaries.forEach { s ->
                        s.representativePaths.forEach { arr ->
                            arr.forEach { v ->
                                minY = min(minY, v)
                                maxY = max(maxY, v)
                            }
                        }
                    }
                    val spanY = max(0.5f, maxY - minY)

                    // Zero log-wealth baseline (1.0x starting equity)
                    val zeroY = h - ((0f - minY) / spanY) * h
                    drawLine(
                        color = palette.border,
                        start = Offset(0f, zeroY),
                        end = Offset(w, zeroY),
                        strokeWidth = 1.5f
                    )

                    sim.summaries.forEachIndexed { sIdx, strat ->
                        val c = when (sIdx) {
                            0 -> palette.bidEmerald
                            1 -> palette.signalCyan
                            else -> palette.askCrimson
                        }
                        strat.representativePaths.forEachIndexed { pIdx, arr ->
                            curvePath.reset()
                            val n = max(1, arr.size - 1)
                            arr.forEachIndexed { t, logVal ->
                                val x = (t.toFloat() / n) * w
                                val y = (h - ((logVal - minY) / spanY) * h).coerceIn(0f, h)
                                if (t == 0) curvePath.moveTo(x, y) else curvePath.lineTo(x, y)
                            }
                            drawPath(
                                path = curvePath,
                                color = c.copy(alpha = if (pIdx == 0) 0.92f else 0.34f),
                                style = Stroke(width = if (pIdx == 0) 2.6f else 1.2f)
                            )
                        }
                    }
                }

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
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(s.label, style = ApexTabularMono.copy(fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold))
                                Text(String.format(Locale.US, "Stake f = %.1f%%", s.fraction * 100.0), style = ApexTabularMono.copy(fontSize = 11.sp))
                                Text(String.format(Locale.US, "Median: %.2fx", s.medianTerminalWealth), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                                Text(String.format(Locale.US, "MaxDD: %.1f%%", s.medianMaxDrawdownPct), style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.amber))
                                Text("Ruin (<0.2x): ${s.ruinCount}/28", style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.textMuted))
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "Win Probability p = %.1f%%", winProb * 100f), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = winProb, onValueChange = { winProb = it }, valueRange = 0.44f..0.70f)
                        Text(String.format(Locale.US, "Payoff Asymmetry b = %.2f : 1", payoffB), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = payoffB, onValueChange = { payoffB = it }, valueRange = 0.85f..2.20f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Trade Horizon T = ${horizon.toInt()} trades", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = horizon, onValueChange = { horizon = it }, valueRange = 60f..360f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Inject 3% Fat-Tail Jump Shocks (-1.45R)", style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.askCrimson))
                            Switch(checked = fatTails, onCheckedChange = { fatTails = it })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = ApexTabularMono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = valueColor)
            )
        }
    }
}
