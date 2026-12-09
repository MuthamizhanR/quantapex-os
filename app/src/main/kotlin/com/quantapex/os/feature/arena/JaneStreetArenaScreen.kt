package com.quantapex.os.feature.arena

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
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
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Save
import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.UserWorkspaceEditEntity
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

data class ArenaDrill(
    val category: String,
    val title: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val derivation: String
)

private val CURATED_ARENA_DRILLS = listOf(
    ArenaDrill(
        category = "BAYESIAN TOXICITY",
        title = "Informed Sweep Posterior Odds",
        prompt = "Prior probability that an institutional counterparty is 'Informed' (knows next earnings jump) is 20% (Prior Odds 1 : 4). An informed trader sweeps your entire top-of-book ask with probability 0.80, whereas a noise liquidity trader sweeps with probability 0.10. You just got swept on the ask. What is the posterior probability that the trader was Informed?",
        options = listOf("44.4%", "50.0%", "66.7%", "80.0%"),
        correctIndex = 2,
        derivation = "Likelihood Ratio LR = P(Sweep | Informed) / P(Sweep | Noise) = 0.80 / 0.10 = 8. Posterior Odds = Prior Odds (1/4) * LR (8) = 2 : 1 => Posterior Probability = 2 / (2 + 1) = 66.7%. Immediately skew your mid upward!"
    ),
    ArenaDrill(
        category = "OPTIONALITY & STOPPING",
        title = "Two-Roll Fair Die Stopping Value",
        prompt = "You roll a fair 6-sided die ($1..$6 payout). After Roll 1, you may either cash out or forfeit Roll 1 and take Roll 2. What is your optimal threshold on Roll 1 and exact Expected Value of the game?",
        options = listOf(
            "Keep 4, 5, 6 -> EV = $4.25",
            "Keep 5, 6 -> EV = $4.25",
            "Keep 4, 5, 6 -> EV = $4.50",
            "Keep 3, 4, 5, 6 -> EV = $4.00"
        ),
        correctIndex = 0,
        derivation = "Continuation EV of Roll 2 is E[X] = $3.50. Therefore on Roll 1, keep iff X > 3.50 -> keep {4, 5, 6} (prob 1/2, conditional mean $5.00) and reroll {1, 2, 3} (prob 1/2, EV $3.50). Total EV = 0.5 * 5.00 + 0.5 * 3.50 = $4.25."
    ),
    ArenaDrill(
        category = "ADVERSE SELECTION",
        title = "Mystery Asset Acquisition (Winner's Curse)",
        prompt = "A counterparty holds a mineral lease worth V ~ Uniform[$0, $100M], known to them. Under your firm's tech, it is worth 1.4 * V. They accept any cash offer B >= V. What bid B maximizes your expected profit?",
        options = listOf("$0M (Do not bid positive)", "$40M", "$50M", "$70M"),
        correctIndex = 0,
        derivation = "Conditioned on fill (V <= B), E[V | V <= B] = B / 2. Your expected value is 1.4 * (B / 2) = 0.70 * B. Expected PnL = P(V <= B) * (0.70*B - B) = (B/100) * (-0.30*B) < 0 for all B > 0!"
    ),
    ArenaDrill(
        category = "BAYESIAN REGIMES",
        title = "Biased Coin Martingale Inference",
        prompt = "A bag has 1 Fair coin (P(H)=0.5) and 1 Momentum coin (P(H)=0.8). You draw one at random and flip 3 Heads in a row (HHH). What is the probability you hold the Momentum coin?",
        options = listOf("64.0%", "76.2%", "80.3%", "88.9%"),
        correctIndex = 2,
        derivation = "P(HHH | Fair) = 0.5^3 = 0.125. P(HHH | Mom) = 0.8^3 = 0.512. With equal 1:1 prior odds, Posterior = 0.512 / (0.512 + 0.125) = 512 / 637 = 80.38%."
    ),
    ArenaDrill(
        category = "KELLY & EDGE",
        title = "Asymmetric Binary Option Sizing",
        prompt = "A binary event contract trades at $0.40 (pays $1.00 if Yes, $0.00 if No -> net win odds b = 0.60 / 0.40 = 1.50 : 1). Your model estimates true probability p = 0.52. What is exact Full-Kelly fraction f* of bankroll to stake?",
        options = listOf("12.0%", "15.0%", "20.0%", "26.0%"),
        correctIndex = 2,
        derivation = "f* = p - (1 - p) / b = 0.52 - 0.48 / 1.50 = 0.52 - 0.32 = 0.20 (20.0% Full Kelly; institutional desks typically deploy Half-Kelly = 10.0%)."
    ),
    ArenaDrill(
        category = "OPTIONALITY",
        title = "Max of Two Uniform Draws Pricing",
        prompt = "A structured note pays max(U_1, U_2) * $100 where U_1, U_2 are independent Uniform[0, 1]. What is the risk-neutral fair mid price?",
        options = listOf("$50.00", "$62.50", "$66.67", "$75.00"),
        correctIndex = 2,
        derivation = "CDF of M = max(U_1, U_2) is F(m) = m^2 on [0, 1], so PDF is f(m) = 2m. E[M] = integral_0^1 m * (2m) dm = [2/3 m^3]_0^1 = 2/3 -> $66.67."
    )
)

@Composable
fun JaneStreetArenaScreen(
    isExpandedTablet: Boolean,
    dao: QuantApexDao
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showArenaNoteEditor by rememberSaveable { mutableStateOf(false) }

    val editId = "arena_tab_$tabIndex"
    val savedArenaNote by dao.observeWorkspaceEdit(editId).collectAsState(initial = null)
    var arenaNoteDraft by rememberSaveable(tabIndex, savedArenaNote?.contentOrJson) {
        mutableStateOf(
            savedArenaNote?.contentOrJson
                ?: if (tabIndex == 0) "Avellaneda-Stoikov rule: widen half-spread h when toxic flow > 35% and skew -0.015 per inventory lot."
                else "Bayesian interview rule: convert prior probability to Prior Odds, multiply by Likelihood Ratio, then convert back."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "JANE STREET EV & MARKET-MAKING ARENA",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Live Bid/Ask quoting under adverse selection + Bayesian updating & optionality drills",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Tactile3DButton(
                text = if (showArenaNoteEditor) "Hide Rule" else "Edit Rule",
                icon = Lucide.Pencil,
                accent = palette.amber,
                style = Tactile3DButtonStyle.SECONDARY,
                onClick = { showArenaNoteEditor = !showArenaNoteEditor },
                modifier = Modifier.testTag("arena_edit_rule_button")
            )
        }

        if (showArenaNoteEditor) {
            Tactile3DSurfaceCard(
                cornerRadius = 10.dp,
                contentPadding = 12.dp,
                accentBorder = palette.amber.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = arenaNoteDraft,
                        onValueChange = { arenaNoteDraft = it },
                        minLines = 2,
                        maxLines = 4,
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
                        text = "Save Desk Playbook Note",
                        icon = Lucide.Save,
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY,
                        onClick = {
                            scope.launch {
                                dao.upsertWorkspaceEdit(
                                    UserWorkspaceEditEntity(
                                        itemKey = editId,
                                        sectionTag = "JANE_STREET_ARENA",
                                        title = if (tabIndex == 0) "Market-Making Desk Rule" else "Bayesian EV Playbook",
                                        contentOrJson = arenaNoteDraft.trim(),
                                        updatedEpochMs = System.currentTimeMillis()
                                    )
                                )
                                showArenaNoteEditor = false
                                Toast.makeText(context, "Saved Arena playbook rule", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("arena_save_rule_button")
                    )
                }
            }
        }

        TabRow(
            selectedTabIndex = tabIndex,
            containerColor = palette.surface,
            contentColor = palette.signalCyan
        ) {
            Tab(
                selected = tabIndex == 0,
                onClick = { tabIndex = 0 },
                text = { Text("1. Live Adverse-Selection Market Maker", style = ApexTabularMono.copy(fontSize = 12.sp)) }
            )
            Tab(
                selected = tabIndex == 1,
                onClick = { tabIndex = 1 },
                text = { Text("2. EV, Bayesian & Optionality Drills", style = ApexTabularMono.copy(fontSize = 12.sp)) }
            )
        }

        if (tabIndex == 0) {
            MarketMakingDeskSim(isExpandedTablet = isExpandedTablet)
        } else {
            BayesianAndEvDrillDeck()
        }
    }
}

@Composable
private fun MarketMakingDeskSim(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    var publicSignal by rememberSaveable { mutableDoubleStateOf(100.00) }
    var hiddenTrueValue by rememberSaveable { mutableDoubleStateOf(100.04) }
    var inventory by rememberSaveable { mutableIntStateOf(0) }
    var cash by rememberSaveable { mutableDoubleStateOf(0.0) }
    var halfSpread by rememberSaveable { mutableFloatStateOf(0.08f) }
    var quoteSkew by rememberSaveable { mutableFloatStateOf(0.00f) }
    var toxicRatio by rememberSaveable { mutableFloatStateOf(0.30f) }
    var roundNum by rememberSaveable { mutableIntStateOf(0) }
    var eventLog by remember { mutableStateOf(listOf("Desk ready. Set your Half-Spread & Inventory Skew, then execute incoming flow.")) }

    // Avellaneda-Stoikov reservation price r = s - q * gamma * sigma^2
    val avellanedaReservation = publicSignal - inventory * 0.015
    val myCenter = publicSignal + quoteSkew.toDouble()
    val myBid = myCenter - halfSpread.toDouble()
    val myAsk = myCenter + halfSpread.toDouble()
    val markToMarketPnl = cash + inventory * hiddenTrueValue

    fun stepOrderFlow(steps: Int) {
        val rng = Random(System.currentTimeMillis() + roundNum)
        val logs = eventLog.toMutableList()
        repeat(steps) {
            roundNum++
            // Hidden true value jump-diffusion + noisy public tape signal
            val jump = (rng.nextDouble() - 0.5) * 0.16
            hiddenTrueValue = (hiddenTrueValue + jump).coerceIn(80.0, 120.0)
            publicSignal = hiddenTrueValue + (rng.nextDouble() - 0.5) * 0.10

            val c = publicSignal + quoteSkew.toDouble()
            val bid = c - halfSpread.toDouble()
            val ask = c + halfSpread.toDouble()

            val isInformed = rng.nextDouble() < toxicRatio.toDouble()
            if (isInformed) {
                when {
                    hiddenTrueValue > ask -> {
                        inventory -= 1
                        cash += ask
                        logs.add(0, "R$roundNum [TOXIC LIFT]: Informed bought your Ask @ ${fmt(ask)} (True V=${fmt(hiddenTrueValue)})")
                    }
                    hiddenTrueValue < bid -> {
                        inventory += 1
                        cash -= bid
                        logs.add(0, "R$roundNum [TOXIC HIT]: Informed sold to your Bid @ ${fmt(bid)} (True V=${fmt(hiddenTrueValue)})")
                    }
                    else -> {
                        logs.add(0, "R$roundNum [SPREAD DEFENDED]: Informed passed (True V=${fmt(hiddenTrueValue)} inside [${fmt(bid)}, ${fmt(ask)}])")
                    }
                }
            } else {
                val fillProb = (0.85f - halfSpread * 3.0f).coerceIn(0.10f, 0.85f)
                if (rng.nextFloat() < fillProb) {
                    if (rng.nextBoolean()) {
                        inventory -= 1
                        cash += ask
                        logs.add(0, "R$roundNum [NOISE LIFT]: Uninformed bought Ask @ ${fmt(ask)} (+spread captured)")
                    } else {
                        inventory += 1
                        cash -= bid
                        logs.add(0, "R$roundNum [NOISE HIT]: Uninformed sold Bid @ ${fmt(bid)} (+spread captured)")
                    }
                } else {
                    logs.add(0, "R$roundNum [TOO WIDE]: Noise trader routed away (spread ${fmt(2.0 * halfSpread)} too wide)")
                }
            }
        }
        eventLog = logs.take(10)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isExpandedTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ArenaStat("PUBLIC SIGNAL s_t", fmt(publicSignal), palette.textPrimary, Modifier.weight(1f))
                ArenaStat("YOUR BID / ASK", "${fmt(myBid)} / ${fmt(myAsk)}", palette.signalCyan, Modifier.weight(1.3f))
                ArenaStat(
                    "INVENTORY q_t",
                    "$inventory lots",
                    if (kotlin.math.abs(inventory) <= 3) palette.bidEmerald else palette.amber,
                    Modifier.weight(1f)
                )
                ArenaStat(
                    "MARK-TO-TRUE PnL",
                    String.format(Locale.US, "%+.2f", markToMarketPnl),
                    if (markToMarketPnl >= 0.0) palette.bidEmerald else palette.askCrimson,
                    Modifier.weight(1f)
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ArenaStat("PUBLIC SIGNAL s_t", fmt(publicSignal), palette.textPrimary, Modifier.weight(1f))
                ArenaStat("YOUR BID / ASK", "${fmt(myBid)} / ${fmt(myAsk)}", palette.signalCyan, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ArenaStat(
                    "INVENTORY q_t",
                    "$inventory lots",
                    if (kotlin.math.abs(inventory) <= 3) palette.bidEmerald else palette.amber,
                    Modifier.weight(1f)
                )
                ArenaStat(
                    "MARK-TO-TRUE PnL",
                    String.format(Locale.US, "%+.2f", markToMarketPnl),
                    if (markToMarketPnl >= 0.0) palette.bidEmerald else palette.askCrimson,
                    Modifier.weight(1f)
                )
            }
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
                        "AVELLANEDA-STOIKOV RESERVATION: ${fmt(avellanedaReservation)} (Skew = ${fmt(avellanedaReservation - publicSignal)})",
                        style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.violet),
                        modifier = Modifier.weight(1f)
                    )
                    Tactile3DButton(
                        text = "Auto-Skew",
                        accent = palette.violet,
                        style = Tactile3DButtonStyle.SECONDARY,
                        onClick = {
                            quoteSkew = (avellanedaReservation - publicSignal).toFloat().coerceIn(-0.15f, 0.15f)
                        }
                    )
                }

                if (isExpandedTablet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quoted Half-Spread h = $${String.format(Locale.US, "%.3f", halfSpread)}", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                            Slider(value = halfSpread, onValueChange = { halfSpread = it }, valueRange = 0.01f..0.22f)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quote Skew Offset = ${String.format(Locale.US, "%+.3f", quoteSkew)}", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                            Slider(value = quoteSkew, onValueChange = { quoteSkew = it }, valueRange = -0.15f..0.15f)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Informed Toxic Flow = ${(toxicRatio * 100).toInt()}%", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.askCrimson))
                            Slider(value = toxicRatio, onValueChange = { toxicRatio = it }, valueRange = 0.05f..0.65f)
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("Quoted Half-Spread h = $${String.format(Locale.US, "%.3f", halfSpread)}", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = halfSpread, onValueChange = { halfSpread = it }, valueRange = 0.01f..0.22f)
                        Text("Quote Skew Offset = ${String.format(Locale.US, "%+.3f", quoteSkew)}", style = ApexTabularMono.copy(fontSize = 11.5.sp))
                        Slider(value = quoteSkew, onValueChange = { quoteSkew = it }, valueRange = -0.15f..0.15f)
                        Text("Informed Toxic Flow = ${(toxicRatio * 100).toInt()}%", style = ApexTabularMono.copy(fontSize = 11.5.sp, color = palette.askCrimson))
                        Slider(value = toxicRatio, onValueChange = { toxicRatio = it }, valueRange = 0.05f..0.65f)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Tactile3DButton(
                        text = "1 Arrival",
                        icon = Lucide.Play,
                        accent = palette.bidEmerald,
                        style = Tactile3DButtonStyle.PRIMARY,
                        onClick = { stepOrderFlow(1) },
                        modifier = Modifier.weight(1f)
                    )

                    Tactile3DButton(
                        text = "10 Burst",
                        accent = palette.signalCyan,
                        style = Tactile3DButtonStyle.SECONDARY,
                        onClick = { stepOrderFlow(10) },
                        modifier = Modifier.weight(1f)
                    )

                    Tactile3DButton(
                        text = "Reset",
                        icon = Lucide.RefreshCw,
                        accent = palette.amber,
                        style = Tactile3DButtonStyle.SECONDARY,
                        onClick = {
                            inventory = 0
                            cash = 0.0
                            roundNum = 0
                            publicSignal = 100.00
                            hiddenTrueValue = 100.00
                            eventLog = listOf("Reset desk PnL & flat inventory.")
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.codeBackground, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    eventLog.forEach { line ->
                        val col = when {
                            line.contains("TOXIC") -> palette.askCrimson
                            line.contains("NOISE") -> palette.bidEmerald
                            line.contains("DEFENDED") -> palette.signalCyan
                            else -> palette.textSecondary
                        }
                        Text(line, style = ApexTabularMono.copy(fontSize = 11.5.sp, color = col))
                    }
                }
            }
        }
    }
}

@Composable
private fun BayesianAndEvDrillDeck() {
    val palette = LocalStudioColors.current
    var drillIdx by rememberSaveable { mutableIntStateOf(0) }
    var chosenOpt by rememberSaveable { mutableStateOf<Int?>(null) }

    // Procedural Bayesian Coin Generator state
    var procHeads by rememberSaveable { mutableIntStateOf(4) }
    var procTails by rememberSaveable { mutableIntStateOf(1) }
    var showProcAnswer by rememberSaveable { mutableStateOf(false) }

    val drill = CURATED_ARENA_DRILLS[drillIdx % CURATED_ARENA_DRILLS.size]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ApexBadge("${drill.category} • DRILL ${drillIdx + 1}/${CURATED_ARENA_DRILLS.size}", palette.amber)
                    Tactile3DButton(
                        text = "Next Problem",
                        accent = palette.signalCyan,
                        style = Tactile3DButtonStyle.SECONDARY,
                        onClick = {
                            drillIdx = (drillIdx + 1) % CURATED_ARENA_DRILLS.size
                            chosenOpt = null
                        }
                    )
                }

                Text(drill.title, style = MaterialTheme.typography.titleMedium)
                Text(drill.prompt, style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary))

                drill.options.forEachIndexed { idx, opt ->
                    val isPicked = chosenOpt == idx
                    val isRight = idx == drill.correctIndex
                    val border = when {
                        chosenOpt == null -> palette.border
                        isRight -> palette.bidEmerald
                        isPicked -> palette.askCrimson
                        else -> palette.border
                    }
                    Surface(
                        color = palette.surfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { chosenOpt = idx }
                    ) {
                        Text(
                            text = "${('A' + idx)}.  $opt",
                            style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (chosenOpt != null) {
                    Surface(
                        color = palette.signalCyanDim.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, palette.signalCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = drill.derivation,
                            style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.textPrimary),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Unlimited Procedural Bayesian Odds Drill Generator
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            val lFair = Math.pow(0.5, (procHeads + procTails).toDouble())
            val lEdge = Math.pow(0.75, procHeads.toDouble()) * Math.pow(0.25, procTails.toDouble())
            val postEdge = lEdge / (lEdge + lFair)
            val nextHeadEv = postEdge * 0.75 + (1.0 - postEdge) * 0.50

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ApexBadge("INFINITE PROCEDURAL BAYES GENERATOR", palette.violet)
                    Tactile3DButton(
                        text = "Randomize Draw",
                        icon = Lucide.RefreshCw,
                        accent = palette.violet,
                        style = Tactile3DButtonStyle.SECONDARY,
                        onClick = {
                            val r = Random(System.currentTimeMillis())
                            procHeads = r.nextInt(1, 7)
                            procTails = r.nextInt(0, 5)
                            showProcAnswer = false
                        }
                    )
                }

                Text(
                    text = "Prior: 50% Fair Regime (p=0.50) vs 50% Bull Alpha Regime (p=0.75). Observed sequence: $procHeads Up-Ticks and $procTails Down-Ticks. Compute Posterior P(Bull Regime) and Fair Bid for next Up-Tick ($1 binary):",
                    style = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary)
                )

                Tactile3DButton(
                    text = if (showProcAnswer) "Hide Solution" else "Reveal Exact Posterior & Fair Price",
                    accent = palette.violet,
                    style = Tactile3DButtonStyle.PRIMARY,
                    onClick = { showProcAnswer = !showProcAnswer }
                )

                if (showProcAnswer) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Likelihood Ratio = (0.75^%d * 0.25^%d) / (0.50^%d) = %.3f\nPosterior P(Bull Alpha) = %.2f%%  |  Fair Next-Tick Contract Value = $%.4f",
                            procHeads,
                            procTails,
                            procHeads + procTails,
                            lEdge / lFair,
                            postEdge * 100.0,
                            nextHeadEv
                        ),
                        style = ApexTabularMono.copy(fontSize = 12.sp, color = palette.bidEmerald)
                    )
                }
            }
        }
    }
}

@Composable
private fun ArenaStat(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(9.dp)) {
            Text(label, style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.textMuted))
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = ApexTabularMono.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = accent))
        }
    }
}

private fun fmt(v: Double): String = String.format(Locale.US, "$%.3f", v)
