package com.quantapex.os.feature.simulators

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// ==================== THREE.JS-INSPIRED 3D PERSPECTIVE CAMERA ====================

data class Vec3(val x: Float, val y: Float, val z: Float)

data class ProjectedPoint(val sx: Float, val sy: Float, val depth: Float)

object Spatial3DProjector {
    /**
     * Rotates a 3D point around Y (yaw) and X (pitch) and projects with perspective foreshortening.
     */
    fun project(
        p: Vec3,
        yawRad: Float,
        pitchRad: Float,
        centerX: Float,
        centerY: Float,
        scale: Float,
        cameraDist: Float = 4.2f
    ): ProjectedPoint {
        val cy = cos(yawRad)
        val sy = sin(yawRad)
        val cp = cos(pitchRad)
        val sp = sin(pitchRad)

        // Yaw around Y axis
        val x1 = p.x * cy - p.z * sy
        val z1 = p.x * sy + p.z * cy
        // Pitch around X axis
        val y2 = p.y * cp - z1 * sp
        val z2 = p.y * sp + z1 * cp

        val denom = max(0.6f, cameraDist - z2)
        val perspective = cameraDist / denom
        return ProjectedPoint(
            sx = centerX + x1 * scale * perspective,
            sy = centerY - y2 * scale * perspective,
            depth = z2
        )
    }
}

// ==================== 5. BLACK-SCHOLES GREEKS & 3D VOLATILITY SURFACE ====================

data class BlackScholesGreeks(
    val callPrice: Double,
    val putPrice: Double,
    val deltaCall: Double,
    val gamma: Double,
    val vega: Double,
    val thetaAnnual: Double
)

data class VolSurfaceMesh(
    val cols: Int,
    val rows: Int,
    val points: List<List<Vec3>>,
    val impliedVols: List<List<Double>>,
    val minVol: Double,
    val maxVol: Double,
    val atmGreeks: BlackScholesGreeks
)

object BlackScholesVolSurfaceEngine {
    // Abramowitz-Stegun 7.1.26 erf approximation (max error < 1.5e-7)
    fun normalCdf(x: Double): Double {
        val sign = if (x < 0.0) -1.0 else 1.0
        val ax = abs(x) / sqrt(2.0)
        val t = 1.0 / (1.0 + 0.3275911 * ax)
        val poly = (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t
        val erf = 1.0 - poly * exp(-ax * ax)
        return 0.5 * (1.0 + sign * erf)
    }

    fun normalPdf(x: Double): Double = exp(-0.5 * x * x) / sqrt(2.0 * PI)

    fun computeGreeks(
        spot: Double,
        strike: Double,
        timeYears: Double,
        rate: Double,
        sigma: Double
    ): BlackScholesGreeks {
        val t = max(1e-4, timeYears)
        val v = max(1e-4, sigma)
        val sqrtT = sqrt(t)
        val d1 = (ln(spot / strike) + (rate + 0.5 * v * v) * t) / (v * sqrtT)
        val d2 = d1 - v * sqrtT

        val nd1 = normalCdf(d1)
        val nd2 = normalCdf(d2)
        val pdfD1 = normalPdf(d1)
        val disc = exp(-rate * t)

        val call = spot * nd1 - strike * disc * nd2
        val put = call - spot + strike * disc // Exact Put-Call Parity
        val gamma = pdfD1 / (spot * v * sqrtT)
        val vega = spot * pdfD1 * sqrtT * 0.01 // per 1% vol move
        val theta = -(spot * pdfD1 * v) / (2.0 * sqrtT) - rate * strike * disc * nd2

        return BlackScholesGreeks(
            callPrice = call,
            putPrice = put,
            deltaCall = nd1,
            gamma = gamma,
            vega = vega,
            thetaAnnual = theta
        )
    }

    fun buildSurface(
        atmVol: Double,
        skew: Double,
        smileCurvature: Double,
        termSlope: Double,
        spot: Double = 100.0,
        rate: Double = 0.045
    ): VolSurfaceMesh {
        val cols = 13 // Strike moneyness K/S from 0.70 to 1.30
        val rows = 9  // Maturity T from 0.08y (1m) to 2.0y
        val gridPts = mutableListOf<List<Vec3>>()
        val gridVols = mutableListOf<List<Double>>()
        var minV = Double.MAX_VALUE
        var maxV = Double.MIN_VALUE

        for (r in 0 until rows) {
            val tFrac = r.toDouble() / (rows - 1)
            val maturity = 0.08 + tFrac * 1.92
            val zCoord = (-1.0 + 2.0 * tFrac).toFloat()
            val rowPts = mutableListOf<Vec3>()
            val rowVols = mutableListOf<Double>()

            for (c in 0 until cols) {
                val kFrac = c.toDouble() / (cols - 1)
                val logMoneyness = -0.35 + kFrac * 0.70 // ln(K/S)
                val xCoord = (-1.15 + 2.30 * kFrac).toFloat()

                // Parametric SABR/SVI-inspired implied vol surface
                val skewTerm = skew * logMoneyness / sqrt(maturity + 0.15)
                val smileTerm = smileCurvature * logMoneyness * logMoneyness / sqrt(maturity + 0.25)
                val termAdj = termSlope * (maturity - 0.5)
                val iv = (atmVol + skewTerm + smileTerm + termAdj).coerceIn(0.06, 1.10)

                minV = min(minV, iv)
                maxV = max(maxV, iv)
                val yCoord = ((iv - 0.28) * 2.2).toFloat().coerceIn(-0.9f, 1.15f)
                rowPts += Vec3(xCoord, yCoord, zCoord)
                rowVols += iv
            }
            gridPts += rowPts
            gridVols += rowVols
        }

        val atmGreeks = computeGreeks(
            spot = spot,
            strike = spot,
            timeYears = 0.5,
            rate = rate,
            sigma = atmVol
        )

        return VolSurfaceMesh(
            cols = cols,
            rows = rows,
            points = gridPts,
            impliedVols = gridVols,
            minVol = minV,
            maxVol = maxV,
            atmGreeks = atmGreeks
        )
    }
}

// ==================== 6. 3D EIGENVALUE / SVD LINEAR TRANSFORMATION ENGINE ====================

data class EigenAnalysisResult(
    val a11: Double,
    val a12: Double,
    val a21: Double,
    val a22: Double,
    val trace: Double,
    val determinant: Double,
    val hasRealEigenvalues: Boolean,
    val lambda1: Double,
    val lambda2: Double,
    val eigenVec1: Pair<Double, Double>,
    val eigenVec2: Pair<Double, Double>,
    val conditionNumber: Double
)

object Eigen3DTransformEngine {
    fun analyze2x2(a11: Double, a12: Double, a21: Double, a22: Double): EigenAnalysisResult {
        val tr = a11 + a22
        val det = a11 * a22 - a12 * a21
        val disc = tr * tr - 4.0 * det
        val hasReal = disc >= -1e-9

        val l1: Double
        val l2: Double
        val v1: Pair<Double, Double>
        val v2: Pair<Double, Double>

        if (hasReal) {
            val s = sqrt(max(0.0, disc))
            l1 = 0.5 * (tr + s)
            l2 = 0.5 * (tr - s)
            v1 = solveEigenVector(a11, a12, a21, a22, l1)
            v2 = solveEigenVector(a11, a12, a21, a22, l2)
        } else {
            l1 = 0.5 * tr
            l2 = 0.5 * sqrt(-disc) // imaginary magnitude
            v1 = 1.0 to 0.0
            v2 = 0.0 to 1.0
        }

        // Singular values from A^T A
        val s11 = a11 * a11 + a21 * a21
        val s12 = a11 * a12 + a21 * a22
        val s22 = a12 * a12 + a22 * a22
        val sTr = s11 + s22
        val sDet = s11 * s22 - s12 * s12
        val sDisc = sqrt(max(0.0, sTr * sTr - 4.0 * sDet))
        val sigmaMax = sqrt(max(1e-9, 0.5 * (sTr + sDisc)))
        val sigmaMin = sqrt(max(1e-9, 0.5 * (sTr - sDisc)))
        val cond = (sigmaMax / sigmaMin).coerceAtMost(999.0)

        return EigenAnalysisResult(
            a11 = a11,
            a12 = a12,
            a21 = a21,
            a22 = a22,
            trace = tr,
            determinant = det,
            hasRealEigenvalues = hasReal,
            lambda1 = l1,
            lambda2 = l2,
            eigenVec1 = v1,
            eigenVec2 = v2,
            conditionNumber = cond
        )
    }

    private fun solveEigenVector(a: Double, b: Double, c: Double, d: Double, lam: Double): Pair<Double, Double> {
        val vx: Double
        val vy: Double
        if (abs(b) > 1e-6) {
            vx = b
            vy = lam - a
        } else if (abs(c) > 1e-6) {
            vx = lam - d
            vy = c
        } else {
            return if (abs(lam - a) <= abs(lam - d)) (1.0 to 0.0) else (0.0 to 1.0)
        }
        val norm = sqrt(vx * vx + vy * vy).coerceAtLeast(1e-9)
        return (vx / norm) to (vy / norm)
    }
}

// ==================== 7. STOCHASTIC ORNSTEIN-UHLENBECK MEAN-REVERSION ENGINE ====================

data class OUSimulationResult(
    val theta: Double,
    val mu: Double,
    val sigma: Double,
    val halfLifeDays: Double,
    val stationaryStd: Double,
    val paths: List<FloatArray>,
    val histogramBins: IntArray
)

object StochasticOUEngine {
    fun simulate(
        theta: Double,
        mu: Double,
        sigma: Double,
        x0: Double,
        steps: Int = 180,
        seed: Int = 77
    ): OUSimulationResult {
        val th = max(0.01, theta)
        val sig = max(0.02, sigma)
        val dt = 1.0
        val halfLife = ln(2.0) / th
        val statStd = sig / sqrt(2.0 * th)
        val rng = Random(seed)

        val numPaths = 8
        val paths = mutableListOf<FloatArray>()
        val terminalSamples = mutableListOf<Double>()

        fun nextGaussian(): Double {
            val u1 = rng.nextDouble().coerceIn(1e-9, 1.0 - 1e-9)
            val u2 = rng.nextDouble()
            return sqrt(-2.0 * ln(u1)) * cos(2.0 * PI * u2)
        }

        val expDecay = exp(-th * dt)
        val stepStd = statStd * sqrt(max(1e-9, 1.0 - exp(-2.0 * th * dt)))

        for (p in 0 until numPaths) {
            val arr = FloatArray(steps + 1)
            var x = x0
            arr[0] = x.toFloat()
            for (t in 1..steps) {
                x = mu + (x - mu) * expDecay + stepStd * nextGaussian()
                arr[t] = x.toFloat()
                if (t > steps / 2) terminalSamples += x
            }
            paths += arr
        }

        // 12-bin empirical stationary histogram over [mu - 3*statStd, mu + 3*statStd]
        val bins = IntArray(12)
        val lo = mu - 3.0 * statStd
        val hi = mu + 3.0 * statStd
        val span = max(1e-6, hi - lo)
        terminalSamples.forEach { v ->
            val b = (((v - lo) / span) * 12).toInt().coerceIn(0, 11)
            bins[b]++
        }

        return OUSimulationResult(
            theta = th,
            mu = mu,
            sigma = sig,
            halfLifeDays = halfLife,
            stationaryStd = statStd,
            paths = paths,
            histogramBins = bins
        )
    }
}

// ==================== 8. BAYESIAN ADVERSE SELECTION & 3-STATE MARKOV CHAIN ====================

data class MarkovRegimeResult(
    val transitionMatrix: List<List<Double>>, // 3x3: BULL, CHOP, CRASH
    val stationaryDist: List<Double>,
    val stepHistory: List<List<Double>>, // distribution evolution t=0..15
    val bayesianPosteriorInformed: Double
)

object BayesianMarkovEngine {
    fun analyze(
        bullStay: Double,
        chopStay: Double,
        crashStay: Double,
        priorInformed: Double,
        sweepLikelihoodRatio: Double
    ): MarkovRegimeResult {
        val p00 = bullStay.coerceIn(0.40, 0.96)
        val p11 = chopStay.coerceIn(0.30, 0.92)
        val p22 = crashStay.coerceIn(0.25, 0.90)

        val p = listOf(
            listOf(p00, (1.0 - p00) * 0.80, (1.0 - p00) * 0.20),
            listOf((1.0 - p11) * 0.55, p11, (1.0 - p11) * 0.45),
            listOf((1.0 - p22) * 0.25, (1.0 - p22) * 0.75, p22)
        )

        // Power iteration from initial state [1, 0, 0] (starts in BULL)
        val history = mutableListOf<List<Double>>()
        var dist = listOf(1.0, 0.0, 0.0)
        history += dist
        for (step in 1..20) {
            val next = MutableList(3) { 0.0 }
            for (i in 0..2) {
                for (j in 0..2) {
                    next[j] += dist[i] * p[i][j]
                }
            }
            val sum = next.sum().coerceAtLeast(1e-9)
            dist = next.map { it / sum }
            if (step <= 15) history += dist
        }
        // Further converge for exact stationary eigenvector pi * P = pi
        var pi = dist
        repeat(60) {
            val next = MutableList(3) { 0.0 }
            for (i in 0..2) {
                for (j in 0..2) {
                    next[j] += pi[i] * p[i][j]
                }
            }
            val sum = next.sum().coerceAtLeast(1e-9)
            pi = next.map { it / sum }
        }

        // Exact Bayes posterior odds update
        val prior = priorInformed.coerceIn(0.01, 0.99)
        val priorOdds = prior / (1.0 - prior)
        val postOdds = priorOdds * max(0.1, sweepLikelihoodRatio)
        val postProb = postOdds / (1.0 + postOdds)

        return MarkovRegimeResult(
            transitionMatrix = p,
            stationaryDist = pi,
            stepHistory = history,
            bayesianPosteriorInformed = postProb
        )
    }
}
