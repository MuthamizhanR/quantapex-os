package com.quantapex.os.feature.simulators

import java.util.TreeMap
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh
import kotlin.random.Random

// ==================== 1. INTEGER-TICK LEVEL-2 LIMIT ORDER BOOK ENGINE ====================

data class TradePrint(
    val seq: Long,
    val aggressorSide: String,
    val priceTicks: Long,
    val qty: Int
)

data class LobSnapshot(
    val bids: List<Pair<Long, Int>>, // descending priceTicks -> totalQty
    val asks: List<Pair<Long, Int>>, // ascending priceTicks -> totalQty
    val bestBidTicks: Long,
    val bestAskTicks: Long,
    val midPrice: Double,
    val microprice: Double,
    val spreadBps: Double,
    val queueImbalance: Double,
    val cumulativeOfi: Long,
    val recentTrades: List<TradePrint>
)

class IntegerTickLobEngine {
    // Tick size = $0.01 (10000 ticks = $100.00)
    private val bids = TreeMap<Long, Int>(compareByDescending { it })
    private val asks = TreeMap<Long, Int>()
    private val trades = ArrayDeque<TradePrint>()
    private var tradeSeq = 1L
    private var cumulativeOfi = 0L
    private var prevBestBid = 10000L
    private var prevBestBidVol = 0
    private var prevBestAsk = 10002L
    private var prevBestAskVol = 0

    init {
        resetDefaultBook()
    }

    fun resetDefaultBook() {
        bids.clear()
        asks.clear()
        trades.clear()
        cumulativeOfi = 0L
        bids[10000L] = 380
        bids[9999L] = 520
        bids[9998L] = 640
        bids[9997L] = 810
        bids[9996L] = 950
        bids[9995L] = 1100

        asks[10002L] = 290
        asks[10003L] = 430
        asks[10004L] = 600
        asks[10005L] = 770
        asks[10006L] = 920
        asks[10007L] = 1050

        syncPrevTop()
    }

    private fun syncPrevTop() {
        prevBestBid = bids.firstKeyOrNull() ?: 9999L
        prevBestBidVol = bids[prevBestBid] ?: 0
        prevBestAsk = asks.firstKeyOrNull() ?: 10001L
        prevBestAskVol = asks[prevBestAsk] ?: 0
    }

    private fun <K, V> TreeMap<K, V>.firstKeyOrNull(): K? = if (isEmpty()) null else firstKey()

    fun submitLimitOrder(isBuy: Boolean, priceTicks: Long, qty: Int) {
        if (qty <= 0) return
        var rem = qty
        if (isBuy) {
            while (rem > 0 && asks.isNotEmpty() && asks.firstKey() <= priceTicks) {
                val askPx = asks.firstKey()
                val avail = asks[askPx] ?: 0
                val fill = min(rem, avail)
                rem -= fill
                recordTrade("BUY", askPx, fill)
                if (avail - fill <= 0) asks.remove(askPx) else asks[askPx] = avail - fill
            }
            if (rem > 0) {
                bids[priceTicks] = (bids[priceTicks] ?: 0) + rem
            }
        } else {
            while (rem > 0 && bids.isNotEmpty() && bids.firstKey() >= priceTicks) {
                val bidPx = bids.firstKey()
                val avail = bids[bidPx] ?: 0
                val fill = min(rem, avail)
                rem -= fill
                recordTrade("SELL", bidPx, fill)
                if (avail - fill <= 0) bids.remove(bidPx) else bids[bidPx] = avail - fill
            }
            if (rem > 0) {
                asks[priceTicks] = (asks[priceTicks] ?: 0) + rem
            }
        }
        ensureLiquidityFloor()
        updateOfi()
    }

    fun submitMarketOrder(isBuy: Boolean, qty: Int) {
        val extremeTicks = if (isBuy) 20000L else 1000L
        submitLimitOrder(isBuy, extremeTicks, qty)
    }

    fun stepPoissonOrderFlow(rng: Random) {
        val bb = bids.firstKeyOrNull() ?: 10000L
        val ba = asks.firstKeyOrNull() ?: (bb + 2L)
        val roll = rng.nextDouble()
        val size = rng.nextInt(40, 220)
        when {
            roll < 0.32 -> submitLimitOrder(isBuy = true, priceTicks = bb - rng.nextInt(0, 3), qty = size)
            roll < 0.64 -> submitLimitOrder(isBuy = false, priceTicks = ba + rng.nextInt(0, 3), qty = size)
            roll < 0.80 -> submitMarketOrder(isBuy = true, qty = rng.nextInt(50, 180))
            roll < 0.96 -> submitMarketOrder(isBuy = false, qty = rng.nextInt(50, 180))
            else -> {
                // Quote inside spread if spread >= 2 ticks
                if (ba - bb >= 2L) {
                    submitLimitOrder(isBuy = rng.nextBoolean(), priceTicks = bb + 1L, qty = size)
                }
            }
        }
    }

    private fun ensureLiquidityFloor() {
        if (bids.isEmpty()) bids[9998L] = 400
        if (asks.isEmpty()) asks[(bids.firstKey() + 2L)] = 400
    }

    private fun recordTrade(side: String, px: Long, qty: Int) {
        trades.addFirst(TradePrint(tradeSeq++, side, px, qty))
        while (trades.size > 16) trades.removeLast()
    }

    private fun updateOfi() {
        val curBid = bids.firstKey()
        val curBidVol = bids[curBid] ?: 0
        val curAsk = asks.firstKey()
        val curAskVol = asks[curAsk] ?: 0

        // Cont-Kukanov-Stoikov (2014) Order Flow Imbalance increment e_n
        val bidDelta = when {
            curBid > prevBestBid -> curBidVol
            curBid == prevBestBid -> curBidVol - prevBestBidVol
            else -> -prevBestBidVol
        }
        val askDelta = when {
            curAsk < prevBestAsk -> curAskVol
            curAsk == prevBestAsk -> curAskVol - prevBestAskVol
            else -> -prevBestAskVol
        }
        cumulativeOfi += (bidDelta - askDelta).toLong()
        prevBestBid = curBid
        prevBestBidVol = curBidVol
        prevBestAsk = curAsk
        prevBestAskVol = curAskVol
    }

    fun snapshot(): LobSnapshot {
        ensureLiquidityFloor()
        val bb = bids.firstKey()
        val ba = asks.firstKey()
        val vb = (bids[bb] ?: 1).toDouble()
        val va = (asks[ba] ?: 1).toDouble()
        val pb = bb * 0.01
        val pa = ba * 0.01
        val mid = 0.5 * (pb + pa)
        val micro = (vb * pa + va * pb) / max(1.0, vb + va)
        val spreadBps = 10000.0 * (pa - pb) / max(0.01, mid)
        val imb = (vb - va) / max(1.0, vb + va)

        return LobSnapshot(
            bids = bids.entries.take(8).map { it.key to it.value },
            asks = asks.entries.take(8).map { it.key to it.value },
            bestBidTicks = bb,
            bestAskTicks = ba,
            midPrice = mid,
            microprice = micro,
            spreadBps = spreadBps,
            queueImbalance = imb,
            cumulativeOfi = cumulativeOfi,
            recentTrades = trades.toList()
        )
    }
}

// ==================== 2. MICROGRAD REVERSE-MODE DAG ENGINE ====================

data class MicrogradNodeView(
    val id: String,
    val label: String,
    val op: String,
    val data: Double,
    val grad: Double,
    val col: Int,
    val row: Float
)

data class MicrogradGraphSnapshot(
    val nodes: List<MicrogradNodeView>,
    val edges: List<Pair<String, String>>,
    val prediction: Double,
    val loss: Double
)

object MicrogradDagEvaluator {
    fun evaluate(
        x1: Double,
        x2: Double,
        w1: Double,
        w2: Double,
        b: Double,
        target: Double,
        useRelu: Boolean
    ): MicrogradGraphSnapshot {
        // Forward Pass
        val x1w1 = x1 * w1
        val x2w2 = x2 * w2
        val sum12 = x1w1 + x2w2
        val preAct = sum12 + b
        val pred = if (useRelu) max(0.0, preAct) else tanh(preAct)
        val err = pred - target
        val loss = err * err

        // Exact Reverse-Mode Partial Derivatives (dL/dNode)
        val gLoss = 1.0
        val gPred = 2.0 * err * gLoss
        val localActDeriv = if (useRelu) (if (preAct > 0.0) 1.0 else 0.0) else (1.0 - pred * pred)
        val gPreAct = localActDeriv * gPred
        val gSum12 = gPreAct
        val gB = gPreAct
        val gX1W1 = gSum12
        val gX2W2 = gSum12
        val gX1 = w1 * gX1W1
        val gW1 = x1 * gX1W1
        val gX2 = w2 * gX2W2
        val gW2 = x2 * gX2W2

        val nodes = listOf(
            MicrogradNodeView("x1", "x1 (OFI)", "IN", x1, gX1, 0, 0.12f),
            MicrogradNodeView("w1", "w1", "PARAM", w1, gW1, 0, 0.34f),
            MicrogradNodeView("x2", "x2 (Skew)", "IN", x2, gX2, 0, 0.62f),
            MicrogradNodeView("w2", "w2", "PARAM", w2, gW2, 0, 0.84f),
            MicrogradNodeView("m1", "x1*w1", "MUL", x1w1, gX1W1, 1, 0.23f),
            MicrogradNodeView("m2", "x2*w2", "MUL", x2w2, gX2W2, 1, 0.73f),
            MicrogradNodeView("b", "bias b", "PARAM", b, gB, 1, 0.93f),
            MicrogradNodeView("s1", "dot", "ADD", sum12, gSum12, 2, 0.46f),
            MicrogradNodeView("z", "pre_act", "ADD", preAct, gPreAct, 3, 0.56f),
            MicrogradNodeView("yhat", if (useRelu) "ReLU" else "tanh", "ACT", pred, gPred, 4, 0.56f),
            MicrogradNodeView("L", "MSE Loss", "LOSS", loss, gLoss, 5, 0.56f)
        )

        val edges = listOf(
            "x1" to "m1",
            "w1" to "m1",
            "x2" to "m2",
            "w2" to "m2",
            "m1" to "s1",
            "m2" to "s1",
            "s1" to "z",
            "b" to "z",
            "z" to "yhat",
            "yhat" to "L"
        )
        return MicrogradGraphSnapshot(nodes, edges, pred, loss)
    }
}

// ==================== 3. CPYTHON 64-BIT MEMORY FOOTPRINT CALCULATOR ====================

data class MemoryComparisonSnapshot(
    val tickCount: Long,
    val pyListTotalBytes: Long,
    val pyDictTotalBytes: Long,
    val numpyTotalBytes: Long,
    val compressionRatio: Double,
    val cacheLinesNumpy: Long,
    val estimatedPointerMissFactor: Double
)

object CPythonMemoryModel {
    fun compute(tickCount: Long): MemoryComparisonSnapshot {
        // ARM64 64-bit CPython 3.12 exact struct model:
        // PyListObject = 56B header + 8B * over_allocated_pointers + N * 24B PyFloatObject
        val overAlloc = (tickCount * 9L) / 8L + 6L
        val pyList = 56L + 8L * overAlloc + 24L * tickCount
        // dict[int, float] = 240B base + ~40B entry table + 28B PyLong + 24B PyFloat
        val pyDict = 240L + 92L * tickCount
        // numpy.ndarray[float64] = 112B PyArrayObject header + 8B * N contiguous IEEE-754 doubles
        val numpyBytes = 112L + 8L * tickCount
        val ratio = pyList.toDouble() / max(1.0, numpyBytes.toDouble())
        val cacheLines = (8L * tickCount + 63L) / 64L
        return MemoryComparisonSnapshot(
            tickCount = tickCount,
            pyListTotalBytes = pyList,
            pyDictTotalBytes = pyDict,
            numpyTotalBytes = numpyBytes,
            compressionRatio = ratio,
            cacheLinesNumpy = cacheLines,
            estimatedPointerMissFactor = 38.5
        )
    }
}

// ==================== 4. KELLY CRITERION & ERGODICITY MONTE CARLO ====================

data class KellyStrategySummary(
    val label: String,
    val multiplier: Double,
    val fraction: Double,
    val medianTerminalWealth: Double,
    val meanTerminalWealth: Double,
    val medianMaxDrawdownPct: Double,
    val ruinCount: Int,
    val representativePaths: List<FloatArray>
)

data class KellySimulationResult(
    val fullKellyFraction: Double,
    val expectedLogGrowthFull: Double,
    val summaries: List<KellyStrategySummary>
)

object KellyMonteCarloEngine {
    fun simulate(
        winProb: Double,
        payoffB: Double,
        horizonTrades: Int,
        includeFatTailShocks: Boolean,
        seed: Int
    ): KellySimulationResult {
        val fStar = max(0.01, winProb - (1.0 - winProb) / max(0.1, payoffB))
        val logGrowth = winProb * ln(max(1e-6, 1.0 + payoffB * fStar)) +
            (1.0 - winProb) * ln(max(1e-6, 1.0 - fStar))

        val rng = Random(seed)
        val totalPaths = 28
        // Generate shared outcome matrix so all Kelly fractions face identical market draws
        val outcomes = Array(totalPaths) {
            DoubleArray(horizonTrades) {
                if (includeFatTailShocks && rng.nextDouble() < 0.03) {
                    -1.45 // Fat-tail gap shock exceeding normal 1R stop
                } else if (rng.nextDouble() < winProb) {
                    payoffB
                } else {
                    -1.0
                }
            }
        }

        val configs = listOf(
            "0.5x Half-Kelly" to 0.5,
            "1.0x Full-Kelly" to 1.0,
            "1.85x Over-Kelly" to 1.85
        )

        val summaries = configs.map { (label, mult) ->
            val f = min(0.95, fStar * mult)
            val terminals = DoubleArray(totalPaths)
            val maxDds = DoubleArray(totalPaths)
            var ruinCount = 0
            val plottedPaths = mutableListOf<FloatArray>()

            for (pIdx in 0 until totalPaths) {
                var eq = 1.0
                var peak = 1.0
                var worstDd = 0.0
                val curve = FloatArray(horizonTrades + 1)
                curve[0] = 0f // log10(1.0)
                for (t in 0 until horizonTrades) {
                    val stepMult = 1.0 + f * outcomes[pIdx][t]
                    eq = if (stepMult <= 0.02) 0.02 else (eq * stepMult).coerceAtMost(1e6)
                    if (eq > peak) peak = eq
                    val dd = (peak - eq) / peak
                    if (dd > worstDd) worstDd = dd
                    curve[t + 1] = (ln(eq) / ln(10.0)).toFloat()
                }
                terminals[pIdx] = eq
                maxDds[pIdx] = worstDd * 100.0
                if (eq < 0.20) ruinCount++
                if (pIdx < 9) plottedPaths += curve
            }

            val sortedTerm = terminals.sorted()
            val sortedDd = maxDds.sorted()
            KellyStrategySummary(
                label = label,
                multiplier = mult,
                fraction = f,
                medianTerminalWealth = sortedTerm[totalPaths / 2],
                meanTerminalWealth = terminals.average(),
                medianMaxDrawdownPct = sortedDd[totalPaths / 2],
                ruinCount = ruinCount,
                representativePaths = plottedPaths
            )
        }

        return KellySimulationResult(
            fullKellyFraction = fStar,
            expectedLogGrowthFull = logGrowth,
            summaries = summaries
        )
    }
}
