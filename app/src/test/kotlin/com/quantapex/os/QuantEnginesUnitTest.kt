package com.quantapex.os

import com.quantapex.os.feature.simulators.CPythonMemoryModel
import com.quantapex.os.feature.simulators.IntegerTickLobEngine
import com.quantapex.os.feature.simulators.KellyMonteCarloEngine
import com.quantapex.os.feature.simulators.MicrogradDagEvaluator
import com.quantapex.os.feature.videostudio.UrlSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class QuantEnginesUnitTest {

    @Test
    fun lobEngine_matchesAggressorAndUpdatesOfi() {
        val lob = IntegerTickLobEngine()
        val before = lob.snapshot()
        assertEquals(10000L, before.bestBidTicks)
        assertEquals(10002L, before.bestAskTicks)
        assertTrue(before.spreadBps > 0.0)

        // Sweep the entire best ask (290 qty at 10002)
        lob.submitMarketOrder(isBuy = true, qty = 350)
        val after = lob.snapshot()
        assertTrue(after.bestAskTicks > before.bestAskTicks)
        assertTrue(after.recentTrades.isNotEmpty())
        assertTrue(after.cumulativeOfi > 0L)
    }

    @Test
    fun microgradEvaluator_computesExactReverseModeGradients() {
        val snap = MicrogradDagEvaluator.evaluate(
            x1 = 0.8,
            x2 = -0.5,
            w1 = 0.6,
            w2 = -0.4,
            b = 0.1,
            target = 0.9,
            useRelu = false
        )
        // Numerical finite-difference check on w1
        val eps = 1e-6
        val plus = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6 + eps, -0.4, 0.1, 0.9, false)
        val minus = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6 - eps, -0.4, 0.1, 0.9, false)
        val numericGradW1 = (plus.loss - minus.loss) / (2.0 * eps)
        val analyticGradW1 = snap.nodes.first { it.id == "w1" }.grad

        assertTrue(
            "Analytic grad ($analyticGradW1) must match finite-diff ($numericGradW1)",
            abs(analyticGradW1 - numericGradW1) < 1e-5
        )
    }

    @Test
    fun cpythonMemoryModel_quantifiesOverheadRatio() {
        val mem = CPythonMemoryModel.compute(tickCount = 1_000_000L)
        assertTrue(mem.pyListTotalBytes > mem.numpyTotalBytes * 4L)
        assertTrue(mem.pyDictTotalBytes > mem.pyListTotalBytes)
        assertTrue(mem.compressionRatio > 4.0)
    }

    @Test
    fun kellyMonteCarlo_showsOverKellyDrawdownExceedsHalfKelly() {
        val result = KellyMonteCarloEngine.simulate(
            winProb = 0.56,
            payoffB = 1.25,
            horizonTrades = 120,
            includeFatTailShocks = true,
            seed = 42
        )
        assertEquals(3, result.summaries.size)
        val halfKelly = result.summaries[0]
        val overKelly = result.summaries[2]
        assertTrue(result.fullKellyFraction > 0.0)
        assertTrue(overKelly.medianMaxDrawdownPct >= halfKelly.medianMaxDrawdownPct)
    }

    @Test
    fun urlSanitizer_extractsCleanElevenCharYouTubeId() {
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("aircAruvnKk"))
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("https://www.youtube.com/watch?v=aircAruvnKk&t=10s"))
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("https://youtu.be/aircAruvnKk"))
    }
}
