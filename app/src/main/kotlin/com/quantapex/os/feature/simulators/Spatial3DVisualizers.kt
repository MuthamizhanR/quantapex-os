package com.quantapex.os.feature.simulators

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.LocalStudioColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ==================== 5. THREE.JS-INSPIRED 3D VOLATILITY SURFACE & GREEKS ====================

@Composable
fun VolSurface3DWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()

    var atmVol by rememberSaveable { mutableFloatStateOf(0.26f) }
    var skew by rememberSaveable { mutableFloatStateOf(-0.22f) }
    var smile by rememberSaveable { mutableFloatStateOf(0.45f) }
    var termSlope by rememberSaveable { mutableFloatStateOf(0.04f) }
    var yaw by rememberSaveable { mutableFloatStateOf(0.62f) }
    var pitch by rememberSaveable { mutableFloatStateOf(0.48f) }

    val mesh = remember(atmVol, skew, smile, termSlope) {
        BlackScholesVolSurfaceEngine.buildSurface(
            atmVol = atmVol.toDouble(),
            skew = skew.toDouble(),
            smileCurvature = smile.toDouble(),
            termSlope = termSlope.toDouble()
        )
    }
    val g = mesh.atmGreeks

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mobile-safe 2x2 or 4-col Greeks KPI strip
        if (isExpandedTablet) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpatialKpiTile("ATM CALL / PUT", String.format(Locale.US, "$%.2f / $%.2f", g.callPrice, g.putPrice), palette.signalCyan, Modifier.weight(1.2f))
                SpatialKpiTile("DELTA Δ", String.format(Locale.US, "%.4f", g.deltaCall), palette.bidEmerald, Modifier.weight(1f))
                SpatialKpiTile("GAMMA Γ", String.format(Locale.US, "%.4f", g.gamma), palette.violet, Modifier.weight(1f))
                SpatialKpiTile("VEGA ν (1%)", String.format(Locale.US, "$%.3f", g.vega), palette.amber, Modifier.weight(1f))
                SpatialKpiTile("THETA Θ / yr", String.format(Locale.US, "$%.2f", g.thetaAnnual), palette.askCrimson, Modifier.weight(1f))
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpatialKpiTile("ATM CALL / PUT", String.format(Locale.US, "$%.2f / $%.2f", g.callPrice, g.putPrice), palette.signalCyan, Modifier.weight(1f))
                SpatialKpiTile("DELTA Δ / Γ", String.format(Locale.US, "%.3f / %.3f", g.deltaCall, g.gamma), palette.bidEmerald, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpatialKpiTile("VEGA ν (1%)", String.format(Locale.US, "$%.3f", g.vega), palette.amber, Modifier.weight(1f))
                SpatialKpiTile("THETA Θ / yr", String.format(Locale.US, "$%.2f", g.thetaAnnual), palette.askCrimson, Modifier.weight(1f))
            }
        }

        // Interactive Drag-to-Orbit 3D Volatility Surface Viewport
        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.signalCyan.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "3D VOLATILITY SURFACE σ(K, T)",
                        style = ApexTabularMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = palette.signalCyan)
                    )
                    ApexBadge(text = "DRAG TO ORBIT 3D", accent = palette.violet)
                }

                val quadPath = remember { Path() }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isExpandedTablet) 300.dp else 255.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(palette.surfaceElevated, palette.codeBackground)
                            )
                        )
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                yaw = (yaw + dragAmount.x * 0.008f)
                                pitch = (pitch + dragAmount.y * 0.007f).coerceIn(0.12f, 1.25f)
                            }
                        }
                ) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.54f
                    val scale = min(size.width, size.height) * 0.36f

                    fun proj(v: Vec3) = Spatial3DProjector.project(v, yaw, pitch, cx, cy, scale)

                    // Draw 3D coordinate axes (Strike X, Implied Vol Y, Maturity Z)
                    val origin = proj(Vec3(-1.2f, -0.75f, -1.05f))
                    val xAxis = proj(Vec3(1.25f, -0.75f, -1.05f))
                    val yAxis = proj(Vec3(-1.2f, 1.05f, -1.05f))
                    val zAxis = proj(Vec3(-1.2f, -0.75f, 1.15f))

                    drawLine(palette.signalCyan.copy(alpha = 0.6f), Offset(origin.sx, origin.sy), Offset(xAxis.sx, xAxis.sy), 1.6f)
                    drawLine(palette.amber.copy(alpha = 0.6f), Offset(origin.sx, origin.sy), Offset(yAxis.sx, yAxis.sy), 1.6f)
                    drawLine(palette.violet.copy(alpha = 0.6f), Offset(origin.sx, origin.sy), Offset(zAxis.sx, zAxis.sy), 1.6f)

                    val lblStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    drawText(textMeasurer.measure("STRIKE K/S", lblStyle.copy(color = palette.signalCyan)), topLeft = Offset(xAxis.sx - 28f, xAxis.sy + 2f))
                    drawText(textMeasurer.measure("IV σ%", lblStyle.copy(color = palette.amber)), topLeft = Offset(yAxis.sx - 12f, yAxis.sy - 14f))
                    drawText(textMeasurer.measure("MATURITY T", lblStyle.copy(color = palette.violet)), topLeft = Offset(zAxis.sx - 22f, zAxis.sy + 2f))

                    // Project all mesh vertices
                    val projected = mesh.points.map { row -> row.map { proj(it) } }
                    val volSpan = max(0.02, mesh.maxVol - mesh.minVol)

                    // Painter's algorithm depth-sorted quad facets
                    data class QuadFacet(val r: Int, val c: Int, val depth: Float, val normVol: Float)
                    val facets = mutableListOf<QuadFacet>()
                    for (r in 0 until mesh.rows - 1) {
                        for (c in 0 until mesh.cols - 1) {
                            val avgD = (projected[r][c].depth + projected[r][c + 1].depth + projected[r + 1][c + 1].depth + projected[r + 1][c].depth) * 0.25f
                            val avgV = (mesh.impliedVols[r][c] + mesh.impliedVols[r][c + 1] + mesh.impliedVols[r + 1][c + 1] + mesh.impliedVols[r + 1][c]) * 0.25
                            val norm = ((avgV - mesh.minVol) / volSpan).toFloat().coerceIn(0f, 1f)
                            facets += QuadFacet(r, c, avgD, norm)
                        }
                    }
                    facets.sortBy { it.depth }

                    facets.forEach { f ->
                        val p00 = projected[f.r][f.c]
                        val p01 = projected[f.r][f.c + 1]
                        val p11 = projected[f.r + 1][f.c + 1]
                        val p10 = projected[f.r + 1][f.c]

                        val facetColor = if (f.normVol < 0.5f) {
                            lerp(palette.signalCyan, palette.violet, f.normVol * 2f)
                        } else {
                            lerp(palette.violet, palette.askCrimson, (f.normVol - 0.5f) * 2f)
                        }

                        quadPath.reset()
                        quadPath.moveTo(p00.sx, p00.sy)
                        quadPath.lineTo(p01.sx, p01.sy)
                        quadPath.lineTo(p11.sx, p11.sy)
                        quadPath.lineTo(p10.sx, p10.sy)
                        quadPath.close()

                        drawPath(quadPath, facetColor.copy(alpha = 0.28f))
                        drawPath(quadPath, facetColor.copy(alpha = 0.85f), style = Stroke(width = 1.25f))
                    }

                    // Legend pill top-right
                    val legend = textMeasurer.measure(
                        String.format(Locale.US, "IV RANGE: %.0f%% .. %.0f%%", mesh.minVol * 100.0, mesh.maxVol * 100.0),
                        lblStyle.copy(color = palette.textPrimary)
                    )
                    drawText(legend, topLeft = Offset(size.width - legend.size.width - 10f, 8f))
                }

                // Controls (stacked cleanly on mobile, 2-col on tablet)
                val leftSliders: @Composable (Modifier) -> Unit = { mod ->
                    Column(modifier = mod) {
                        Text(String.format(Locale.US, "ATM Implied Vol σ = %.1f%%", atmVol * 100f), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = atmVol, onValueChange = { atmVol = it }, valueRange = 0.10f..0.65f)
                        Text(String.format(Locale.US, "Equity Put Skew = %+.2f", skew), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = skew, onValueChange = { skew = it }, valueRange = -0.45f..0.25f)
                    }
                }
                val rightSliders: @Composable (Modifier) -> Unit = { mod ->
                    Column(modifier = mod) {
                        Text(String.format(Locale.US, "Smile Curvature (Vol-of-Vol) = %.2f", smile), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = smile, onValueChange = { smile = it }, valueRange = 0.0f..1.10f)
                        Text(String.format(Locale.US, "Term Structure Slope = %+.2f", termSlope), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = termSlope, onValueChange = { termSlope = it }, valueRange = -0.10f..0.12f)
                    }
                }

                if (isExpandedTablet) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        leftSliders(Modifier.weight(1f))
                        rightSliders(Modifier.weight(1f))
                    }
                } else {
                    leftSliders(Modifier.fillMaxWidth())
                    rightSliders(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

// ==================== 6. 3D EIGENVALUE / SVD LINEAR TRANSFORMATION ====================

@Composable
fun Eigen3DWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()

    var a11 by rememberSaveable { mutableFloatStateOf(1.45f) }
    var a12 by rememberSaveable { mutableFloatStateOf(0.55f) }
    var a21 by rememberSaveable { mutableFloatStateOf(0.35f) }
    var a22 by rememberSaveable { mutableFloatStateOf(0.85f) }
    var yaw by rememberSaveable { mutableFloatStateOf(0.55f) }
    var pitch by rememberSaveable { mutableFloatStateOf(0.52f) }

    val eig = remember(a11, a12, a21, a22) {
        Eigen3DTransformEngine.analyze2x2(a11.toDouble(), a12.toDouble(), a21.toDouble(), a22.toDouble())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpatialKpiTile(
                if (eig.hasRealEigenvalues) "λ1 , λ2" else "COMPLEX λ",
                if (eig.hasRealEigenvalues) String.format(Locale.US, "%.2f , %.2f", eig.lambda1, eig.lambda2)
                else String.format(Locale.US, "%.2f ± %.2fi", eig.lambda1, eig.lambda2),
                palette.violet,
                Modifier.weight(1.2f)
            )
            SpatialKpiTile("det(A)", String.format(Locale.US, "%+.2f", eig.determinant), if (eig.determinant >= 0) palette.bidEmerald else palette.askCrimson, Modifier.weight(0.9f))
            SpatialKpiTile("COND κ(A)", String.format(Locale.US, "%.1f", eig.conditionNumber), palette.amber, Modifier.weight(0.9f))
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.violet.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("3D LINEAR MAP & EIGENVECTOR GEOMETRY", style = ApexTabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.violet))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { a11 = 1.6f; a12 = 0.6f; a21 = 0.6f; a22 = 0.9f },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("PCA Cov", fontSize = 10.sp) }
                        OutlinedButton(
                            onClick = { a11 = 0.7f; a12 = -0.8f; a21 = 0.8f; a22 = 0.7f },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) { Text("Rotate", fontSize = 10.sp) }
                    }
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.codeBackground)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                yaw += drag.x * 0.008f
                                pitch = (pitch + drag.y * 0.007f).coerceIn(0.15f, 1.35f)
                            }
                        }
                ) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.52f
                    val scale = min(size.width, size.height) * 0.32f
                    fun proj(v: Vec3) = Spatial3DProjector.project(v, yaw, pitch, cx, cy, scale)
                    fun transform(x: Float, z: Float): Vec3 {
                        val tx = (a11 * x + a12 * z).coerceIn(-2.4f, 2.4f)
                        val tz = (a21 * x + a22 * z).coerceIn(-2.4f, 2.4f)
                        val ty = (0.25f * (tx * tx + tz * tz) - 0.35f).coerceIn(-0.8f, 1.1f)
                        return Vec3(tx, ty, tz)
                    }

                    // Reference unit circle on XZ plane
                    val steps = 36
                    for (i in 0 until steps) {
                        val t0 = (i.toFloat() / steps) * 2f * PI.toFloat()
                        val t1 = ((i + 1).toFloat() / steps) * 2f * PI.toFloat()
                        val u0 = proj(Vec3(cos(t0), -0.35f, sin(t0)))
                        val u1 = proj(Vec3(cos(t1), -0.35f, sin(t1)))
                        drawLine(palette.textMuted.copy(alpha = 0.35f), Offset(u0.sx, u0.sy), Offset(u1.sx, u1.sy), 1.4f)

                        // Warped ellipse A * u
                        val w0 = proj(transform(cos(t0), sin(t0)))
                        val w1 = proj(transform(cos(t1), sin(t1)))
                        drawLine(palette.signalCyan, Offset(w0.sx, w0.sy), Offset(w1.sx, w1.sy), 2.5f)
                    }

                    // Warped grid lines
                    for (g in -2..2) {
                        val v = g * 0.45f
                        val pA = proj(transform(-1f, v))
                        val pB = proj(transform(1f, v))
                        drawLine(palette.violet.copy(alpha = 0.42f), Offset(pA.sx, pA.sy), Offset(pB.sx, pB.sy), 1.2f)
                        val qA = proj(transform(v, -1f))
                        val qB = proj(transform(v, 1f))
                        drawLine(palette.violet.copy(alpha = 0.42f), Offset(qA.sx, qA.sy), Offset(qB.sx, qB.sy), 1.2f)
                    }

                    // Draw real eigenvectors scaled by eigenvalues
                    val o = proj(Vec3(0f, -0.35f, 0f))
                    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    if (eig.hasRealEigenvalues) {
                        val e1End = proj(transform(eig.eigenVec1.first.toFloat(), eig.eigenVec1.second.toFloat()))
                        drawLine(palette.bidEmerald, Offset(o.sx, o.sy), Offset(e1End.sx, e1End.sy), 3.4f, cap = StrokeCap.Round)
                        drawCircle(palette.bidEmerald, 5f, Offset(e1End.sx, e1End.sy))
                        drawText(textMeasurer.measure(String.format(Locale.US, "v1 (λ=%.2f)", eig.lambda1), style.copy(color = palette.bidEmerald)), topLeft = Offset(e1End.sx + 4f, e1End.sy - 10f))

                        val e2End = proj(transform(eig.eigenVec2.first.toFloat(), eig.eigenVec2.second.toFloat()))
                        drawLine(palette.amber, Offset(o.sx, o.sy), Offset(e2End.sx, e2End.sy), 3.4f, cap = StrokeCap.Round)
                        drawCircle(palette.amber, 5f, Offset(e2End.sx, e2End.sy))
                        drawText(textMeasurer.measure(String.format(Locale.US, "v2 (λ=%.2f)", eig.lambda2), style.copy(color = palette.amber)), topLeft = Offset(e2End.sx + 4f, e2End.sy - 10f))
                    } else {
                        val msg = textMeasurer.measure("ROTATIONAL COMPLEX EIGENVALUES (NO REAL INVARIANT AXES)", style.copy(color = palette.askCrimson))
                        drawText(msg, topLeft = Offset(12f, 10f))
                    }
                }

                // Matrix entry sliders
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "a11 = %+.2f", a11), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = a11, onValueChange = { a11 = it }, valueRange = -2f..2f)
                        Text(String.format(Locale.US, "a21 = %+.2f", a21), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = a21, onValueChange = { a21 = it }, valueRange = -2f..2f)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(String.format(Locale.US, "a12 = %+.2f", a12), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = a12, onValueChange = { a12 = it }, valueRange = -2f..2f)
                        Text(String.format(Locale.US, "a22 = %+.2f", a22), style = ApexTabularMono.copy(fontSize = 11.sp))
                        Slider(value = a22, onValueChange = { a22 = it }, valueRange = -2f..2f)
                    }
                }
            }
        }
    }
}

// ==================== 7. STOCHASTIC ORNSTEIN-UHLENBECK STAT-ARB LAB ====================

@Composable
fun StochasticOUWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()

    var theta by rememberSaveable { mutableFloatStateOf(0.12f) }
    var sigma by rememberSaveable { mutableFloatStateOf(0.35f) }
    var x0 by rememberSaveable { mutableFloatStateOf(2.2f) }
    var seed by rememberSaveable { mutableIntStateOf(42) }

    val sim = remember(theta, sigma, x0, seed) {
        StochasticOUEngine.simulate(theta = theta.toDouble(), mu = 0.0, sigma = sigma.toDouble(), x0 = x0.toDouble(), seed = seed)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpatialKpiTile("HALF-LIFE ln(2)/θ", String.format(Locale.US, "%.1f days", sim.halfLifeDays), palette.bidEmerald, Modifier.weight(1f))
            SpatialKpiTile("STATIONARY σ∞", String.format(Locale.US, "%.3f", sim.stationaryStd), palette.signalCyan, Modifier.weight(1f))
            SpatialKpiTile("ENTRY Z-SCORE", String.format(Locale.US, "%+.2fσ", x0 / max(0.05, sim.stationaryStd)), palette.amber, Modifier.weight(1f))
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.bidEmerald.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("dX_t = θ(μ - X_t)dt + σ dW_t  (±2σ STAT-ARB BANDS)", style = ApexTabularMono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.bidEmerald))
                    OutlinedButton(onClick = { seed += 13 }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        Text("Reseed", fontSize = 11.sp, color = palette.amber)
                    }
                }

                val path = remember { Path() }
                val dash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.codeBackground)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                ) {
                    val padL = 40f
                    val padR = 72f // Reserve right side for stationary density histogram!
                    val padT = 16f
                    val padB = 22f
                    val cw = (size.width - padL - padR).coerceAtLeast(40f)
                    val ch = (size.height - padT - padB).coerceAtLeast(40f)
                    val maxRange = max(3.2f, (sim.stationaryStd * 3.4).toFloat()).coerceAtLeast(kotlin.math.abs(x0) * 1.15f)

                    fun mapY(v: Float): Float = (padT + ch * 0.5f - (v / maxRange) * (ch * 0.48f)).coerceIn(padT, padT + ch)

                    val axisStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.sp, color = palette.textMuted)
                    val band = (2.0 * sim.stationaryStd).toFloat()

                    // Shaded ±2σ band
                    val topBandY = mapY(band)
                    val botBandY = mapY(-band)
                    drawRect(
                        color = palette.bidEmerald.copy(alpha = 0.08f),
                        topLeft = Offset(padL, topBandY),
                        size = Size(cw, (botBandY - topBandY).coerceAtLeast(2f))
                    )
                    drawLine(palette.askCrimson.copy(alpha = 0.7f), Offset(padL, topBandY), Offset(padL + cw, topBandY), 1.3f, pathEffect = dash)
                    drawLine(palette.bidEmerald.copy(alpha = 0.7f), Offset(padL, botBandY), Offset(padL + cw, botBandY), 1.3f, pathEffect = dash)
                    drawLine(palette.textMuted.copy(alpha = 0.6f), Offset(padL, mapY(0f)), Offset(padL + cw, mapY(0f)), 1.2f)

                    drawText(textMeasurer.measure("+2σ", axisStyle.copy(color = palette.askCrimson)), topLeft = Offset(6f, topBandY - 6f))
                    drawText(textMeasurer.measure("μ=0", axisStyle), topLeft = Offset(6f, mapY(0f) - 6f))
                    drawText(textMeasurer.measure("-2σ", axisStyle.copy(color = palette.bidEmerald)), topLeft = Offset(6f, botBandY - 6f))

                    // Draw OU sample paths
                    sim.paths.forEachIndexed { idx, arr ->
                        path.reset()
                        arr.forEachIndexed { t, v ->
                            val sx = padL + (t.toFloat() / max(1, arr.size - 1)) * cw
                            val sy = mapY(v)
                            if (t == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
                        }
                        val c = if (idx == 0) palette.signalCyan else palette.violet.copy(alpha = 0.35f)
                        drawPath(path, c, style = Stroke(width = if (idx == 0) 2.6f else 1.2f))
                    }

                    // Right-side stationary density histogram
                    val histX = padL + cw + 8f
                    val histW = padR - 14f
                    val maxBin = (sim.histogramBins.maxOrNull() ?: 1).coerceAtLeast(1)
                    val binH = ch / sim.histogramBins.size
                    sim.histogramBins.forEachIndexed { bIdx, count ->
                        val barW = (count.toFloat() / maxBin) * histW
                        val by = padT + ch - (bIdx + 1) * binH
                        drawRoundRect(
                            color = palette.signalCyan.copy(alpha = 0.55f),
                            topLeft = Offset(histX, by + 1f),
                            size = Size(barW.coerceAtLeast(2f), (binH - 2f).coerceAtLeast(2f)),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }
                    drawText(textMeasurer.measure("N(μ,σ²∞)", axisStyle.copy(color = palette.signalCyan)), topLeft = Offset(histX, 4f))
                }

                Text(String.format(Locale.US, "Mean-Reversion Speed θ = %.2f", theta), style = ApexTabularMono.copy(fontSize = 11.sp))
                Slider(value = theta, onValueChange = { theta = it }, valueRange = 0.02f..0.45f)
                Text(String.format(Locale.US, "Diffusion Volatility σ = %.2f  |  Initial Spread X0 = %+.1f", sigma, x0), style = ApexTabularMono.copy(fontSize = 11.sp))
                Slider(value = sigma, onValueChange = { sigma = it }, valueRange = 0.10f..0.90f)
            }
        }
    }
}

// ==================== 8. BAYESIAN ADVERSE SELECTION & MARKOV CHAIN ====================

@Composable
fun BayesianMarkovWorkspace(isExpandedTablet: Boolean) {
    val palette = LocalStudioColors.current
    val textMeasurer = rememberTextMeasurer()

    var bullStay by rememberSaveable { mutableFloatStateOf(0.86f) }
    var chopStay by rememberSaveable { mutableFloatStateOf(0.72f) }
    var crashStay by rememberSaveable { mutableFloatStateOf(0.65f) }
    var priorInformed by rememberSaveable { mutableFloatStateOf(0.20f) }
    var likelihoodRatio by rememberSaveable { mutableFloatStateOf(6.0f) }

    val res = remember(bullStay, chopStay, crashStay, priorInformed, likelihoodRatio) {
        BayesianMarkovEngine.analyze(
            bullStay = bullStay.toDouble(),
            chopStay = chopStay.toDouble(),
            crashStay = crashStay.toDouble(),
            priorInformed = priorInformed.toDouble(),
            sweepLikelihoodRatio = likelihoodRatio.toDouble()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SpatialKpiTile("π(BULL)", String.format(Locale.US, "%.1f%%", res.stationaryDist[0] * 100.0), palette.bidEmerald, Modifier.weight(1f))
            SpatialKpiTile("π(CHOP)", String.format(Locale.US, "%.1f%%", res.stationaryDist[1] * 100.0), palette.amber, Modifier.weight(1f))
            SpatialKpiTile("π(CRASH)", String.format(Locale.US, "%.1f%%", res.stationaryDist[2] * 100.0), palette.askCrimson, Modifier.weight(1f))
            SpatialKpiTile("P(INF|SWP)", String.format(Locale.US, "%.1f%%", res.bayesianPosteriorInformed * 100.0), palette.violet, Modifier.weight(1.1f))
        }

        Surface(
            color = palette.surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.amber.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("3-STATE REGIME MARKOV GRAPH (NODE SIZE = STATIONARY π) & BAYES UPDATER", style = ApexTabularMono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.amber))

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.codeBackground)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                ) {
                    val w = size.width
                    val h = size.height
                    val centers = listOf(
                        Offset(w * 0.22f, h * 0.36f),
                        Offset(w * 0.78f, h * 0.36f),
                        Offset(w * 0.50f, h * 0.78f)
                    )
                    val names = listOf("BULL", "CHOP", "CRASH")
                    val colors = listOf(palette.bidEmerald, palette.amber, palette.askCrimson)
                    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)

                    // Transition edges
                    for (i in 0..2) {
                        for (j in 0..2) {
                            if (i == j) continue
                            val prob = res.transitionMatrix[i][j]
                            val p1 = centers[i]
                            val p2 = centers[j]
                            drawLine(
                                color = colors[i].copy(alpha = (0.25f + prob.toFloat()).coerceIn(0.25f, 0.9f)),
                                start = p1,
                                end = p2,
                                strokeWidth = 1.5f + prob.toFloat() * 4f
                            )
                        }
                    }

                    // State nodes
                    for (i in 0..2) {
                        val pi = res.stationaryDist[i].toFloat()
                        val r = 24f + pi * 26f
                        drawCircle(colors[i].copy(alpha = 0.22f), radius = r + 6f, center = centers[i])
                        drawCircle(palette.surfaceElevated, radius = r, center = centers[i])
                        drawCircle(colors[i], radius = r, center = centers[i], style = Stroke(width = 2.6f))

                        val m1 = textMeasurer.measure(names[i], style.copy(color = colors[i]))
                        val m2 = textMeasurer.measure(String.format(Locale.US, "%.0f%%", pi * 100f), style.copy(color = palette.textPrimary))
                        drawText(m1, topLeft = Offset(centers[i].x - m1.size.width * 0.5f, centers[i].y - 11f))
                        drawText(m2, topLeft = Offset(centers[i].x - m2.size.width * 0.5f, centers[i].y + 1f))
                    }
                }

                Text(String.format(Locale.US, "Bull Persistence P(B→B) = %.2f  |  Crash Persistence P(C→C) = %.2f", bullStay, crashStay), style = ApexTabularMono.copy(fontSize = 11.sp))
                Slider(value = bullStay, onValueChange = { bullStay = it }, valueRange = 0.50f..0.95f)
                Slider(value = crashStay, onValueChange = { crashStay = it }, valueRange = 0.30f..0.88f)
                Text(String.format(Locale.US, "Bayes Prior Informed = %.0f%%  |  Sweep Likelihood Ratio = %.1fx → Posterior = %.1f%%", priorInformed * 100f, likelihoodRatio, res.bayesianPosteriorInformed * 100.0), style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.violet))
                Slider(value = likelihoodRatio, onValueChange = { likelihoodRatio = it }, valueRange = 1f..15f, colors = SliderDefaults.colors(thumbColor = palette.violet, activeTrackColor = palette.violet))
            }
        }
    }
}

@Composable
private fun SpatialKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioColors.current
    Surface(
        modifier = modifier,
        color = palette.surfaceElevated.copy(alpha = if (palette.isDark) 0.65f else 0.84f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
            Text(label, maxLines = 1, style = ApexTabularMono.copy(fontSize = 9.5.sp, color = palette.textMuted))
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, maxLines = 1, style = ApexTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent))
        }
    }
}
