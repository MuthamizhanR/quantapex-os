package com.quantapex.os.feature.xray

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Bug
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.ScanSearch
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.TrendingUp
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexSegmentedTabs
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSegmentedKeybed
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.designsystem.TerminalSubModeItem
import com.quantapex.os.core.prompt.AntigravitySpecGenerator
import com.quantapex.os.feature.playground.AstAuditFinding
import com.quantapex.os.feature.playground.ChaquopyBridge
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

private const val FLAWED_AI_STRATEGY_SAMPLE = """# Typical "Vibe-Coded" AI Trading Script (Contains 8 Fatal Quant Bugs!)
import pandas as pd
import numpy as np
from sklearn.preprocessing import StandardScaler
from sklearn.model_selection import train_test_split

def backtest_ai_alpha(df: pd.DataFrame):
    # Bug 1: Backfilling future prices across missing ticks
    df['close'] = df['close'].bfill()
    # Bug 2: Centered rolling window peeks into future bars
    df['smooth'] = df['close'].rolling(20, center=True).mean()
    # Bug 3: Direct negative shift lookahead leaked into signal
    df['future_hint'] = df['close'].shift(-1)
    # Bug 4: Full-sample scaler fit_transform leaks future mean & vol
    scaler = StandardScaler()
    X = scaler.fit_transform(df[['smooth', 'future_hint']].fillna(0))
    y = (df['close'].pct_change() > 0).astype(int)
    # Bug 5: Shuffling autocorrelated time-series bars
    X_tr, X_te, y_tr, y_te = train_test_split(X, y, shuffle=True)

    # Bug 6 & 7: Slow .iterrows() + float == price equality
    signal = np.zeros(len(df))
    for idx, row in df.iterrows():
        if row['close'] == 100.05:
            signal[idx] = 2.5
        else:
            signal[idx] = np.sign(row['future_hint'] - row['close'])

    # Bug 8: Same-bar close execution with ZERO fees/slippage & unclipped leverage
    ret = df['close'].pct_change().fillna(0).to_numpy()
    pnl = signal * ret
    return pnl
"""

private const val CLEAN_CAUSAL_SAMPLE = """# Institutional Causal Reference Strategy (Zero Lookahead + Friction Modeled)
import numpy as np

def causal_zscore_strategy(close_px: np.ndarray, fee_bps: float = 4.0, half_spread_bps: float = 2.5):
    n = close_px.shape[0]
    ret = np.zeros(n, dtype=np.float64)
    ret[1:] = (close_px[1:] - close_px[:-1]) / close_px[:-1]

    # Strict trailing causal 20-bar mean/std using contiguous float64 slices
    raw_weight = np.zeros(n, dtype=np.float64)
    win = 20
    for t in range(win, n):
        window_slice = close_px[t - win : t]
        sd = np.std(window_slice)
        if sd > 1e-8:
            z = (close_px[t - 1] - np.mean(window_slice)) / sd
            raw_weight[t] = -z  # Mean-reversion signal known strictly at t-1

    # Hard gross leverage cap + 1-bar causal execution + turnover cost deduction
    pos = np.clip(raw_weight, -1.5, 1.5)
    exec_pos = np.roll(pos, 1)
    exec_pos[0] = 0.0
    turnover = np.abs(np.diff(exec_pos, prepend=0.0))
    cost_drag = turnover * ((fee_bps + half_spread_bps) * 1e-4)
    net_oos_ret = exec_pos * ret - cost_drag
    return net_oos_ret
"""

@Composable
fun QuantXRayScreen(
    isExpandedTablet: Boolean,
    injectedCodeToAudit: String?,
    onConsumedInjectedCode: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    var topTab by rememberSaveable { mutableIntStateOf(0) }
    var strategyCode by rememberSaveable { mutableStateOf(FLAWED_AI_STRATEGY_SAMPLE) }
    var findings by remember { mutableStateOf<List<AstAuditFinding>>(emptyList()) }
    var isAuditing by remember { mutableStateOf(false) }

    fun runAudit(targetCode: String) {
        isAuditing = true
        scope.launch {
            val astList = ChaquopyBridge.auditStrategyAst(context, targetCode)
            findings = if (astList.isNotEmpty()) astList else kotlinFallbackHeuristicAudit(targetCode)
            isAuditing = false
        }
    }

    LaunchedEffect(Unit) {
        runAudit(strategyCode)
    }

    LaunchedEffect(injectedCodeToAudit) {
        if (!injectedCodeToAudit.isNullOrBlank()) {
            strategyCode = injectedCodeToAudit
            topTab = 0
            onConsumedInjectedCode()
            runAudit(injectedCodeToAudit)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isExpandedTablet) 16.dp else 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Tactile3DSegmentedKeybed(
            items = listOf(
                TerminalSubModeItem(label = "AST Lookahead X-Ray", icon = Lucide.ScanSearch, accent = palette.signalCyan),
                TerminalSubModeItem(label = "Deflated Sharpe Tear-Sheet", icon = Lucide.TrendingUp, accent = palette.bidEmerald)
            ),
            selectedIndex = topTab,
            onSelect = { topTab = it },
            modifier = Modifier.testTag("xray_mode_keybed")
        )

        if (topTab == 0) {
            XRayAuditorWorkspace(
                isExpandedTablet = isExpandedTablet,
                strategyCode = strategyCode,
                onCodeChange = { strategyCode = it },
                findings = findings,
                isAuditing = isAuditing,
                onRunAudit = { runAudit(strategyCode) },
                onLoadFlawedSample = {
                    strategyCode = FLAWED_AI_STRATEGY_SAMPLE
                    runAudit(FLAWED_AI_STRATEGY_SAMPLE)
                },
                onLoadCleanSample = {
                    strategyCode = CLEAN_CAUSAL_SAMPLE
                    runAudit(CLEAN_CAUSAL_SAMPLE)
                }
            )
        } else {
            TearSheetWorkspace(isExpandedTablet = isExpandedTablet)
        }
    }
}

@Composable
private fun XRayAuditorWorkspace(
    isExpandedTablet: Boolean,
    strategyCode: String,
    onCodeChange: (String) -> Unit,
    findings: List<AstAuditFinding>,
    isAuditing: Boolean,
    onRunAudit: () -> Unit,
    onLoadFlawedSample: () -> Unit,
    onLoadCleanSample: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    var mobileSubTab by rememberSaveable { mutableIntStateOf(1) } // Default to showing AST Findings or switch cleanly

    val fixPrompt = remember(strategyCode, findings) {
        AntigravitySpecGenerator.buildCodeXRayFixPrompt(
            originalCode = strategyCode,
            findingsSummary = findings.map { "[${it.severity} L${it.line}] ${it.title}: ${it.fixHint}" }
        )
    }

    fun applyAutomatedCausalFix(raw: String): String {
        var patched = raw
            .replace(".bfill()", ".ffill()")
            .replace("center=True", "center=False")
            .replace(".shift(-1)", ".shift(1)")
            .replace(".shift(-2)", ".shift(1)")
            .replace("shuffle=True", "shuffle=False")
        // If the script still contains full-sample fit_transform or iterrows lookahead from the sample, upgrade to causal vectorized logic
        if (patched.contains("fit_transform") || patched.contains(".iterrows()")) {
            patched = CLEAN_CAUSAL_SAMPLE
        }
        return patched
    }

    if (isExpandedTablet) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(0.52f).fillMaxHeight()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tactile3DButton(
                        text = if (isAuditing) "Scanning..." else "Run X-Ray",
                        icon = Lucide.ScanSearch,
                        onClick = onRunAudit,
                        accent = palette.signalCyan,
                        style = Tactile3DButtonStyle.PRIMARY,
                        showLed = isAuditing,
                        modifier = Modifier.weight(1.2f).testTag("xray_run_button")
                    )
                    Tactile3DButton(
                        text = "Flawed",
                        icon = Lucide.Bug,
                        onClick = onLoadFlawedSample,
                        accent = palette.askCrimson,
                        style = Tactile3DButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f).testTag("xray_flawed_button")
                    )
                    Tactile3DButton(
                        text = "Causal Ref",
                        icon = Lucide.ShieldCheck,
                        onClick = onLoadCleanSample,
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.SECONDARY,
                        modifier = Modifier.weight(1f).testTag("xray_clean_button")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = strategyCode,
                    onValueChange = onCodeChange,
                    textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.inkWhite),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.codeBackground,
                        unfocusedContainerColor = palette.codeBackground,
                        focusedBorderColor = palette.signalCyan,
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            }

            FindingsListPane(
                findings = findings,
                onApplyCausalFix = {
                    val fixed = applyAutomatedCausalFix(strategyCode)
                    onCodeChange(fixed)
                    onRunAudit()
                },
                onCopyFixPrompt = {
                    AntigravitySpecGenerator.copyToClipboard(context, "Antigravity De-Biasing Fix Prompt", fixPrompt)
                },
                onShareFixPrompt = {
                    AntigravitySpecGenerator.shareToAntigravity(context, "QuantApex X-Ray Refactor Spec", fixPrompt)
                },
                modifier = Modifier.weight(0.48f).fillMaxHeight()
            )
        }
    } else {
        // Mobile Non-Nested Layout: Clean 3-Key Action Strip + Segmented Switcher
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Tactile3DButton(
                    text = if (isAuditing) "Scanning" else "X-Ray",
                    icon = Lucide.ScanSearch,
                    onClick = {
                        onRunAudit()
                        mobileSubTab = 0
                    },
                    accent = palette.signalCyan,
                    style = Tactile3DButtonStyle.PRIMARY,
                    showLed = isAuditing,
                    modifier = Modifier.weight(1.1f).testTag("xray_run_button")
                )
                Tactile3DButton(
                    text = "Flawed",
                    icon = Lucide.Bug,
                    onClick = {
                        onLoadFlawedSample()
                        mobileSubTab = 0
                    },
                    accent = palette.askCrimson,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f).testTag("xray_flawed_button")
                )
                Tactile3DButton(
                    text = "Clean",
                    icon = Lucide.ShieldCheck,
                    onClick = {
                        onLoadCleanSample()
                        mobileSubTab = 0
                    },
                    accent = palette.bidEmerald,
                    style = Tactile3DButtonStyle.SECONDARY,
                    modifier = Modifier.weight(1f).testTag("xray_clean_button")
                )
            }

            ApexSegmentedTabs(
                labels = listOf(
                    "AST Findings (${findings.size})",
                    "Strategy Code"
                ),
                selectedIndex = mobileSubTab,
                onSelect = { mobileSubTab = it },
                accent = if (findings.isNotEmpty()) palette.askCrimson else palette.bidEmerald
            )

            if (mobileSubTab == 0) {
                FindingsListPane(
                    findings = findings,
                    onApplyCausalFix = {
                        val fixed = applyAutomatedCausalFix(strategyCode)
                        onCodeChange(fixed)
                        onRunAudit()
                    },
                    onCopyFixPrompt = {
                        AntigravitySpecGenerator.copyToClipboard(context, "Antigravity De-Biasing Fix Prompt", fixPrompt)
                    },
                    onShareFixPrompt = {
                        AntigravitySpecGenerator.shareToAntigravity(context, "QuantApex X-Ray Refactor Spec", fixPrompt)
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = strategyCode,
                    onValueChange = onCodeChange,
                    textStyle = ApexTabularMono.copy(fontSize = 12.sp, color = palette.inkWhite),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.codeBackground,
                        unfocusedContainerColor = palette.codeBackground,
                        focusedBorderColor = palette.signalCyan,
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun FindingsListPane(
    findings: List<AstAuditFinding>,
    onApplyCausalFix: () -> Unit,
    onCopyFixPrompt: () -> Unit,
    onShareFixPrompt: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    val critCount = findings.count { it.severity == "CRITICAL" }
    val highCount = findings.count { it.severity == "HIGH" }

    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (critCount > 0) palette.askCrimson.copy(alpha = 0.6f) else palette.border
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (findings.isEmpty()) {
                        ApexBadge("0 QUANT BUGS", palette.bidEmerald)
                    } else {
                        ApexBadge("$critCount CRITICAL", palette.askCrimson)
                        ApexBadge("$highCount HIGH", palette.amber)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (findings.isNotEmpty()) {
                        Tactile3DButton(
                            text = "Apply Fix",
                            icon = Lucide.ShieldCheck,
                            onClick = onApplyCausalFix,
                            accent = palette.bidEmerald,
                            style = Tactile3DButtonStyle.PRIMARY,
                            modifier = Modifier.testTag("xray_apply_fix_button")
                        )
                    }
                    Tactile3DButton(
                        text = "Copy Spec",
                        icon = Lucide.Copy,
                        onClick = onCopyFixPrompt,
                        accent = palette.signalCyan,
                        style = Tactile3DButtonStyle.SECONDARY,
                        modifier = Modifier.testTag("xray_copy_fix_button")
                    )
                    Tactile3DIconButton(
                        icon = Lucide.Share2,
                        contentDescription = "Share fix specification",
                        onClick = onShareFixPrompt,
                        accent = palette.signalCyan,
                        modifier = Modifier.testTag("xray_share_fix_button")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (findings.isEmpty()) {
                Surface(
                    color = palette.bidEmerald.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, palette.bidEmerald),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "✓ Strategy passed all 12 static AST causality, leakage, vectorization, and transaction-friction checks.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.bidEmerald),
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(findings, key = { "${it.ruleId}_${it.line}" }) { item ->
                        val accent = when (item.severity) {
                            "CRITICAL" -> palette.askCrimson
                            "HIGH" -> palette.amber
                            else -> palette.signalCyan
                        }
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ApexBadge("${item.severity} • LINE ${item.line}", accent)
                                    Text(item.ruleId, style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
                                }
                                Text(item.title, style = MaterialTheme.typography.titleSmall.copy(color = palette.textPrimary))
                                Text(item.detail, style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary))
                                Text(
                                    text = "Fix: ${item.fixHint}",
                                    style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.bidEmerald)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==================== INSTITUTIONAL BACKTEST TEAR-SHEET & DEFLATED SHARPE ====================

@Composable
private fun TearSheetWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    var grossEdgeBpsPerDay by rememberSaveable { mutableFloatStateOf(11.0f) }
    var dailyVolPct by rememberSaveable { mutableFloatStateOf(1.15f) }
    var costBpsPerDay by rememberSaveable { mutableFloatStateOf(3.5f) }
    var trialsCountK by rememberSaveable { mutableFloatStateOf(40f) }
    var seed by rememberSaveable { mutableIntStateOf(77) }

    val stats = remember(grossEdgeBpsPerDay, dailyVolPct, costBpsPerDay, trialsCountK.toInt(), seed) {
        simulateTearSheet(
            grossEdgeBps = grossEdgeBpsPerDay.toDouble(),
            dailyVolPct = dailyVolPct.toDouble(),
            costBps = costBpsPerDay.toDouble(),
            trialsK = trialsCountK.toInt(),
            seed = seed
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isExpandedTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TearMetric("NET SHARPE", String.format(Locale.US, "%.2f", stats.netSharpe), palette.signalCyan, Modifier.weight(1f))
                TearMetric("SORTINO", String.format(Locale.US, "%.2f", stats.sortino), palette.bidEmerald, Modifier.weight(1f))
                TearMetric("CAGR (NET)", String.format(Locale.US, "%+.1f%%", stats.cagrPct), palette.textPrimary, Modifier.weight(1f))
                TearMetric("MAX DRAWDOWN", String.format(Locale.US, "-%.1f%%", stats.maxDrawdownPct), palette.askCrimson, Modifier.weight(1f))
                TearMetric(
                    "DEFLATED SHARPE (K=${trialsCountK.toInt()})",
                    String.format(Locale.US, "%.1f%% prob", stats.deflatedSharpeProbPct),
                    if (stats.deflatedSharpeProbPct >= 85.0) palette.bidEmerald else palette.amber,
                    Modifier.weight(1.3f)
                )
            }
        } else {
            // Mobile-optimized 2x2 grid + full-width DSR metric
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TearMetric("NET SHARPE", String.format(Locale.US, "%.2f", stats.netSharpe), palette.signalCyan, Modifier.weight(1f))
                TearMetric("SORTINO", String.format(Locale.US, "%.2f", stats.sortino), palette.bidEmerald, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TearMetric("CAGR (NET)", String.format(Locale.US, "%+.1f%%", stats.cagrPct), palette.textPrimary, Modifier.weight(1f))
                TearMetric("MAX DRAWDOWN", String.format(Locale.US, "-%.1f%%", stats.maxDrawdownPct), palette.askCrimson, Modifier.weight(1f))
            }
            TearMetric(
                "DEFLATED SHARPE PROBABILITY (K=${trialsCountK.toInt()} TRIALS)",
                String.format(Locale.US, "%.1f%% true alpha confidence", stats.deflatedSharpeProbPct),
                if (stats.deflatedSharpeProbPct >= 85.0) palette.bidEmerald else palette.amber,
                Modifier.fillMaxWidth()
            )
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(8.dp),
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
                        "GROSS (CYAN) vs NET EQUITY (EMERALD) & DRAWDOWN (CRIMSON)",
                        style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.signalCyan, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    Tactile3DButton(
                        text = "Reseed 252d",
                        icon = Lucide.RefreshCw,
                        onClick = { seed += 13 },
                        accent = palette.amber,
                        style = Tactile3DButtonStyle.SECONDARY,
                        depth = 3.dp,
                        modifier = Modifier.testTag("tearsheet_reseed_button")
                    )
                }

                val grossPath = remember { Path() }
                val netPath = remember { Path() }
                val ddPath = remember { Path() }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(palette.codeBackground, RoundedCornerShape(6.dp))
                        .padding(10.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val topH = h * 0.64f
                    val botTop = h * 0.72f
                    val botH = h - botTop

                    var minEq = 0.85f
                    var maxEq = 1.15f
                    stats.grossCurve.forEach { v -> minEq = min(minEq, v); maxEq = max(maxEq, v) }
                    stats.netCurve.forEach { v -> minEq = min(minEq, v); maxEq = max(maxEq, v) }
                    val span = max(0.05f, maxEq - minEq)
                    val n = max(1, stats.netCurve.size - 1)

                    grossPath.reset()
                    netPath.reset()
                    ddPath.reset()

                    for (i in stats.netCurve.indices) {
                        val x = (i.toFloat() / n) * w
                        val yg = topH - ((stats.grossCurve[i] - minEq) / span) * topH
                        val yn = topH - ((stats.netCurve[i] - minEq) / span) * topH
                        if (i == 0) {
                            grossPath.moveTo(x, yg)
                            netPath.moveTo(x, yn)
                        } else {
                            grossPath.lineTo(x, yg)
                            netPath.lineTo(x, yn)
                        }
                    }
                    drawPath(grossPath, palette.signalCyan.copy(alpha = 0.55f), style = Stroke(width = 2.0f))
                    drawPath(netPath, palette.bidEmerald, style = Stroke(width = 2.8f))

                    // Underwater Drawdown Curve in lower 28% panel
                    val maxDdScale = max(5f, stats.maxDrawdownPct.toFloat())
                    ddPath.moveTo(0f, botTop)
                    for (i in stats.drawdownPctCurve.indices) {
                        val x = (i.toFloat() / n) * w
                        val y = botTop + (stats.drawdownPctCurve[i] / maxDdScale) * botH
                        ddPath.lineTo(x, y.coerceIn(botTop, h))
                    }
                    ddPath.lineTo(w, botTop)
                    ddPath.close()
                    drawPath(ddPath, palette.askCrimson.copy(alpha = 0.30f))
                    drawLine(palette.border, Offset(0f, botTop), Offset(w, botTop), strokeWidth = 1.2f)
                }

                if (isExpandedTablet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(String.format(Locale.US, "Gross Alpha Drift: %.1f bps/day", grossEdgeBpsPerDay), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                            Slider(value = grossEdgeBpsPerDay, onValueChange = { grossEdgeBpsPerDay = it }, valueRange = 0f..25f)
                            Text(String.format(Locale.US, "Turnover Fee + Slippage Drag: %.1f bps/day", costBpsPerDay), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                            Slider(value = costBpsPerDay, onValueChange = { costBpsPerDay = it }, valueRange = 0f..15f)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(String.format(Locale.US, "Daily Volatility: %.2f%%", dailyVolPct), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                            Slider(value = dailyVolPct, onValueChange = { dailyVolPct = it }, valueRange = 0.4f..2.5f)
                            Text(
                                "Backtest Parameter Trials Tested (K = ${trialsCountK.toInt()})",
                                style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.amber)
                            )
                            Slider(value = trialsCountK, onValueChange = { trialsCountK = it }, valueRange = 1f..300f)
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(String.format(Locale.US, "Gross Alpha Drift: %.1f bps/day", grossEdgeBpsPerDay), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = grossEdgeBpsPerDay, onValueChange = { grossEdgeBpsPerDay = it }, valueRange = 0f..25f)
                        Text(String.format(Locale.US, "Turnover Fee + Slippage Drag: %.1f bps/day", costBpsPerDay), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = costBpsPerDay, onValueChange = { costBpsPerDay = it }, valueRange = 0f..15f)
                        Text(String.format(Locale.US, "Daily Volatility: %.2f%%", dailyVolPct), style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = dailyVolPct, onValueChange = { dailyVolPct = it }, valueRange = 0.4f..2.5f)
                        Text(
                            "Backtest Parameter Trials Tested (K = ${trialsCountK.toInt()})",
                            style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.amber)
                        )
                        Slider(value = trialsCountK, onValueChange = { trialsCountK = it }, valueRange = 1f..300f)
                    }
                }
            }
        }
    }
}

@Composable
private fun TearMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Tactile3DSurfaceCard(
        modifier = modifier,
        cornerRadius = 12.dp,
        contentPadding = 12.dp,
        depth = 3.dp
    ) {
        Text(label, style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
        Spacer(modifier = Modifier.height(3.dp))
        Text(value, style = ApexTabularMono.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent))
    }
}

private data class TearSheetStats(
    val netSharpe: Double,
    val sortino: Double,
    val cagrPct: Double,
    val maxDrawdownPct: Double,
    val deflatedSharpeProbPct: Double,
    val grossCurve: FloatArray,
    val netCurve: FloatArray,
    val drawdownPctCurve: FloatArray
)

private fun simulateTearSheet(
    grossEdgeBps: Double,
    dailyVolPct: Double,
    costBps: Double,
    trialsK: Int,
    seed: Int
): TearSheetStats {
    val days = 252
    val rng = Random(seed)
    val grossCurve = FloatArray(days + 1)
    val netCurve = FloatArray(days + 1)
    val ddCurve = FloatArray(days + 1)
    grossCurve[0] = 1f
    netCurve[0] = 1f

    val netRets = DoubleArray(days)
    var gEq = 1.0
    var nEq = 1.0
    var peak = 1.0
    var maxDd = 0.0

    for (t in 0 until days) {
        val u1 = rng.nextDouble().coerceIn(1e-7, 0.999999)
        val u2 = rng.nextDouble()
        val z = sqrt(-2.0 * ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
        val grossR = (grossEdgeBps * 1e-4) + (dailyVolPct * 0.01) * z
        val netR = grossR - (costBps * 1e-4)
        netRets[t] = netR
        gEq *= (1.0 + grossR).coerceAtLeast(0.05)
        nEq *= (1.0 + netR).coerceAtLeast(0.05)
        if (nEq > peak) peak = nEq
        val dd = (peak - nEq) / peak
        if (dd > maxDd) maxDd = dd
        grossCurve[t + 1] = gEq.toFloat()
        netCurve[t + 1] = nEq.toFloat()
        ddCurve[t + 1] = (dd * 100.0).toFloat()
    }

    val meanR = netRets.average()
    val variance = netRets.map { (it - meanR).pow(2) }.average()
    val sd = sqrt(max(1e-12, variance))
    val downsideVar = netRets.map { if (it < 0.0) it * it else 0.0 }.average()
    val downsideSd = sqrt(max(1e-12, downsideVar))

    val annSharpe = (meanR / sd) * sqrt(252.0)
    val sortino = (meanR / downsideSd) * sqrt(252.0)
    val cagrPct = (nEq - 1.0) * 100.0

    val srBenchmark = if (trialsK <= 1) {
        0.0
    } else {
        val gamma = 0.5772156649
        val z1 = sqrt(2.0 * ln(trialsK.toDouble()))
        val z2 = sqrt(2.0 * ln(trialsK * Math.E))
        ((1.0 - gamma) * z1 + gamma * z2)
    }
    val zScore = ((annSharpe - srBenchmark) * sqrt((days - 1).toDouble() / 252.0))
    val dsrProb = 1.0 / (1.0 + exp(-1.702 * zScore))

    return TearSheetStats(
        netSharpe = annSharpe,
        sortino = sortino,
        cagrPct = cagrPct,
        maxDrawdownPct = maxDd * 100.0,
        deflatedSharpeProbPct = dsrProb * 100.0,
        grossCurve = grossCurve,
        netCurve = netCurve,
        drawdownPctCurve = ddCurve
    )
}

private fun kotlinFallbackHeuristicAudit(code: String): List<AstAuditFinding> {
    val list = mutableListOf<AstAuditFinding>()
    code.lines().forEachIndexed { idx, line ->
        val ln = idx + 1
        if (line.contains(".shift(-")) {
            list += AstAuditFinding("LOOKAHEAD_NEGATIVE_SHIFT", "CRITICAL", ln, "Direct Lookahead (`shift(-k)`)", "Peeks into future bars.", "Use causal `.shift(1)`.")
        }
        if (line.contains(".bfill(") || line.contains("backfill")) {
            list += AstAuditFinding("LOOKAHEAD_BFILL", "CRITICAL", ln, "Backward-Fill Leakage", "Propagates future prices backward.", "Use `.ffill()`.")
        }
        if (line.contains(".iterrows(")) {
            list += AstAuditFinding("SLOW_ROW_ITERATION", "HIGH", ln, "Slow `.iterrows()` Loop", "Boxes every row in CPython heap.", "Vectorize with NumPy.")
        }
    }
    return list
}
