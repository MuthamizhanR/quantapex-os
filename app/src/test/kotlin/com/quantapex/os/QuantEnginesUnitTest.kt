package com.quantapex.os

import com.quantapex.os.feature.simulators.BayesianMarkovEngine
import com.quantapex.os.feature.simulators.BlackScholesVolSurfaceEngine
import com.quantapex.os.feature.simulators.CPythonMemoryModel
import com.quantapex.os.feature.simulators.Eigen3DTransformEngine
import com.quantapex.os.feature.simulators.IntegerTickLobEngine
import com.quantapex.os.feature.simulators.KellyMonteCarloEngine
import com.quantapex.os.feature.simulators.MicrogradDagEvaluator
import com.quantapex.os.feature.simulators.Spatial3DProjector
import com.quantapex.os.feature.simulators.StochasticOUEngine
import com.quantapex.os.feature.simulators.Vec3
import com.quantapex.os.feature.videostudio.UrlSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

class QuantEnginesUnitTest {

    // ---- 1. L2 LIMIT ORDER BOOK ----
    @Test
    fun lobEngine_matchesAggressorAndUpdatesOfi() {
        val lob = IntegerTickLobEngine()
        val before = lob.snapshot()
        assertEquals(10000L, before.bestBidTicks)
        assertEquals(10002L, before.bestAskTicks)
        assertTrue(before.spreadBps > 0.0)

        lob.submitMarketOrder(isBuy = true, qty = 350)
        val after = lob.snapshot()
        assertTrue(after.bestAskTicks > before.bestAskTicks)
        assertTrue(after.recentTrades.isNotEmpty())
        assertTrue(after.cumulativeOfi > 0L)
    }

    @Test
    fun lobEngine_limitOrderInsideSpreadTightensBbo() {
        val lob = IntegerTickLobEngine()
        lob.submitLimitOrder(isBuy = true, priceTicks = 10001L, qty = 100)
        val snap = lob.snapshot()
        assertEquals(10001L, snap.bestBidTicks)
        assertEquals(10002L, snap.bestAskTicks)
        assertTrue(snap.microprice > snap.bestBidTicks * 0.01 && snap.microprice < snap.bestAskTicks * 0.01)
    }

    // ---- 2. MICROGRAD AUTOGRAD DAG ----
    @Test
    fun microgradEvaluator_computesExactReverseModeGradientsTanh() {
        val snap = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6, -0.4, 0.1, 0.9, false)
        val eps = 1e-6
        val plus = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6 + eps, -0.4, 0.1, 0.9, false)
        val minus = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6 - eps, -0.4, 0.1, 0.9, false)
        val numericGradW1 = (plus.loss - minus.loss) / (2.0 * eps)
        val analyticGradW1 = snap.nodes.first { it.id == "w1" }.grad
        assertTrue(abs(analyticGradW1 - numericGradW1) < 1e-5)
    }

    @Test
    fun microgradEvaluator_computesExactReverseModeGradientsRelu() {
        val snap = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6, -0.4, 0.2, 0.9, true)
        val eps = 1e-6
        val plus = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6, -0.4 + eps, 0.2, 0.9, true)
        val minus = MicrogradDagEvaluator.evaluate(0.8, -0.5, 0.6, -0.4 - eps, 0.2, 0.9, true)
        val numericGradW2 = (plus.loss - minus.loss) / (2.0 * eps)
        val analyticGradW2 = snap.nodes.first { it.id == "w2" }.grad
        assertTrue(abs(analyticGradW2 - numericGradW2) < 1e-5)
    }

    // ---- 3. CPYTHON MEMORY MODEL ----
    @Test
    fun cpythonMemoryModel_quantifiesOverheadRatio() {
        val mem = CPythonMemoryModel.compute(tickCount = 1_000_000L)
        assertTrue(mem.pyListTotalBytes > mem.numpyTotalBytes * 4L)
        assertTrue(mem.pyDictTotalBytes > mem.pyListTotalBytes)
        assertTrue(mem.compressionRatio > 4.0)
        assertEquals(125_000L, mem.cacheLinesNumpy)
    }

    // ---- 4. KELLY CRITERION MONTE CARLO ----
    @Test
    fun kellyMonteCarlo_showsOverKellyDrawdownExceedsHalfKelly() {
        val result = KellyMonteCarloEngine.simulate(0.56, 1.25, 120, true, 42)
        assertEquals(3, result.summaries.size)
        assertTrue(result.fullKellyFraction > 0.0)
        assertTrue(result.summaries[2].medianMaxDrawdownPct >= result.summaries[0].medianMaxDrawdownPct)
    }

    // ---- 5. BLACK-SCHOLES GREEKS & 3D VOL SURFACE ----
    @Test
    fun blackScholes_satisfiesExactPutCallParityAndGreeksBounds() {
        val s = 100.0
        val k = 105.0
        val t = 0.75
        val r = 0.05
        val sig = 0.25
        val g = BlackScholesVolSurfaceEngine.computeGreeks(s, k, t, r, sig)
        val parityDiff = abs((g.callPrice - g.putPrice) - (s - k * exp(-r * t)))
        assertTrue("Put-Call parity diff=$parityDiff", parityDiff < 1e-6)
        assertTrue(g.deltaCall in 0.0..1.0)
        assertTrue(g.gamma > 0.0)
        assertTrue(g.vega > 0.0)
    }

    @Test
    fun volSurface3D_buildsValid13x9Mesh() {
        val mesh = BlackScholesVolSurfaceEngine.buildSurface(0.25, -0.20, 0.40, 0.03)
        assertEquals(13, mesh.cols)
        assertEquals(9, mesh.rows)
        assertEquals(9, mesh.points.size)
        assertEquals(13, mesh.points[0].size)
        assertTrue(mesh.maxVol > mesh.minVol)
    }

    @Test
    fun spatial3DProjector_preservesOriginAtCenter() {
        val p = Spatial3DProjector.project(Vec3(0f, 0f, 0f), 0.7f, 0.4f, 200f, 150f, 100f)
        assertEquals(200f, p.sx, 1e-4f)
        assertEquals(150f, p.sy, 1e-4f)
        assertEquals(0f, p.depth, 1e-4f)
    }

    // ---- 6. 3D EIGENVALUE / SVD ENGINE ----
    @Test
    fun eigenEngine_matchesTraceAndDeterminantInvariants() {
        val res = Eigen3DTransformEngine.analyze2x2(1.6, 0.6, 0.6, 0.9)
        assertTrue(res.hasRealEigenvalues)
        assertEquals(res.trace, res.lambda1 + res.lambda2, 1e-6)
        assertEquals(res.determinant, res.lambda1 * res.lambda2, 1e-6)
        assertTrue(res.conditionNumber >= 1.0)
    }

    @Test
    fun eigenEngine_detectsComplexRotationMatrix() {
        val res = Eigen3DTransformEngine.analyze2x2(0.0, -1.0, 1.0, 0.0)
        assertFalse(res.hasRealEigenvalues)
        assertEquals(1.0, res.determinant, 1e-6)
    }

    // ---- 7. STOCHASTIC ORNSTEIN-UHLENBECK ----
    @Test
    fun stochasticOU_matchesAnalyticalHalfLifeAndStationaryStd() {
        val theta = 0.10
        val sigma = 0.40
        val sim = StochasticOUEngine.simulate(theta = theta, mu = 0.0, sigma = sigma, x0 = 2.0, steps = 120, seed = 7)
        assertEquals(ln(2.0) / theta, sim.halfLifeDays, 1e-6)
        assertEquals(sigma / sqrt(2.0 * theta), sim.stationaryStd, 1e-6)
        assertEquals(8, sim.paths.size)
        assertEquals(12, sim.histogramBins.size)
        assertTrue(sim.histogramBins.sum() > 0)
    }

    // ---- 8. BAYESIAN ADVERSE SELECTION & MARKOV CHAIN ----
    @Test
    fun markovEngine_convergesToExactStationaryEigenvector() {
        val res = BayesianMarkovEngine.analyze(0.85, 0.70, 0.60, 0.20, 8.0)
        // Stationary distribution sums to 1 and satisfies pi * P = pi
        assertEquals(1.0, res.stationaryDist.sum(), 1e-6)
        for (j in 0..2) {
            var piPj = 0.0
            for (i in 0..2) piPj += res.stationaryDist[i] * res.transitionMatrix[i][j]
            assertEquals(res.stationaryDist[j], piPj, 1e-5)
        }
        // Prior 20% (odds 1:4) * LR 8 = odds 2:1 => posterior = 2/3 = 0.6667
        assertEquals(2.0 / 3.0, res.bayesianPosteriorInformed, 1e-5)
    }

    // ---- 9. URL SANITIZER ----
    @Test
    fun urlSanitizer_extractsCleanElevenCharYouTubeId() {
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("aircAruvnKk"))
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("https://www.youtube.com/watch?v=aircAruvnKk&t=10s"))
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("https://youtu.be/aircAruvnKk"))
        assertEquals("aircAruvnKk", UrlSanitizer.cleanYouTubeId("https://www.youtube-nocookie.com/embed/aircAruvnKk?rel=0"))
    }
}
