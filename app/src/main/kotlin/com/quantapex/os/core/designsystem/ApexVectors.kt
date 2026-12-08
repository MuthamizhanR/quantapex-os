package com.quantapex.os.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom hand-crafted thin-stroke geometric vector icon library (24dp optical grid, 1.75dp strokes,
 * rounded caps & joins) replacing stock Material icons across QuantApex Frosted Glass OS.
 */
object ApexVectors {

    private fun buildIcon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()
    }

    private val stroke = SolidColor(Color.White)

    // 1. 3D Volatility Surface / Saddle Mesh
    val VolSurface3D: ImageVector by lazy {
        buildIcon("VolSurface3D") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 15f)
                curveTo(7f, 9f, 11f, 17f, 15f, 11f)
                curveTo(17f, 8f, 19.5f, 7.5f, 21f, 9f)
                moveTo(3f, 19f)
                curveTo(7f, 13f, 11f, 21f, 15f, 15f)
                curveTo(17f, 12f, 19.5f, 11.5f, 21f, 13f)
                moveTo(6f, 12f); lineTo(6f, 16f)
                moveTo(12f, 14f); lineTo(12f, 18f)
                moveTo(18f, 9.5f); lineTo(18f, 13.5f)
            }
        }
    }

    // 2. Stepped L2 Order Book
    val OrderBook: ImageVector by lazy {
        buildIcon("OrderBook") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 18f); lineTo(7f, 18f); lineTo(7f, 13f); lineTo(10.5f, 13f); lineTo(10.5f, 8f)
                moveTo(21f, 18f); lineTo(17f, 18f); lineTo(17f, 12f); lineTo(13.5f, 12f); lineTo(13.5f, 7f)
                moveTo(12f, 4f); lineTo(12f, 20f)
            }
        }
    }

    // 3. Micrograd Neural DAG
    val NeuralDag: ImageVector by lazy {
        buildIcon("NeuralDag") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 7f); lineTo(11f, 11f)
                moveTo(6.5f, 17f); lineTo(11f, 13f)
                moveTo(14f, 12f); lineTo(17.5f, 12f)
                // Left top node
                moveTo(6.5f, 7f); arcTo(2f, 2f, 0f, true, true, 2.5f, 7f); arcTo(2f, 2f, 0f, true, true, 6.5f, 7f)
                // Left bottom node
                moveTo(6.5f, 17f); arcTo(2f, 2f, 0f, true, true, 2.5f, 17f); arcTo(2f, 2f, 0f, true, true, 6.5f, 17f)
                // Center node
                moveTo(14f, 12f); arcTo(2f, 2f, 0f, true, true, 10f, 12f); arcTo(2f, 2f, 0f, true, true, 14f, 12f)
                // Right output node
                moveTo(21.5f, 12f); arcTo(2f, 2f, 0f, true, true, 17.5f, 12f); arcTo(2f, 2f, 0f, true, true, 21.5f, 12f)
            }
        }
    }

    // 4. 3D Isometric Eigen Cube
    val EigenCube: ImageVector by lazy {
        buildIcon("EigenCube") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(20f, 7.5f); lineTo(20f, 16.5f); lineTo(12f, 21f); lineTo(4f, 16.5f); lineTo(4f, 7.5f); close()
                moveTo(12f, 12f); lineTo(20f, 7.5f)
                moveTo(12f, 12f); lineTo(4f, 7.5f)
                moveTo(12f, 12f); lineTo(12f, 21f)
            }
        }
    }

    // 5. Video Studio Cinema Prism
    val VideoPrism: ImageVector by lazy {
        buildIcon("VideoPrism") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 4f); lineTo(19f, 4f); quadTo(21f, 4f, 21f, 6f); lineTo(21f, 18f); quadTo(21f, 20f, 19f, 20f)
                lineTo(5f, 20f); quadTo(3f, 20f, 3f, 18f); lineTo(3f, 6f); quadTo(3f, 4f, 5f, 4f); close()
                moveTo(10f, 8.5f); lineTo(16f, 12f); lineTo(10f, 15.5f); close()
            }
        }
    }

    // 6. Visual Math Sigma
    val MathSigma: ImageVector by lazy {
        buildIcon("MathSigma") {
            path(stroke = stroke, strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(18f, 5f); lineTo(6f, 5f); lineTo(13f, 12f); lineTo(6f, 19f); lineTo(18f, 19f)
            }
        }
    }

    // 7. Bare-Metal Python Kernel
    val PythonKernel: ImageVector by lazy {
        buildIcon("PythonKernel") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8f, 8f); lineTo(4f, 12f); lineTo(8f, 16f)
                moveTo(16f, 8f); lineTo(20f, 12f); lineTo(16f, 16f)
                moveTo(13.5f, 6f); lineTo(10.5f, 18f)
            }
        }
    }

    // 8. Code X-Ray Lens
    val XRayLens: ImageVector by lazy {
        buildIcon("XRayLens") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(16.5f, 10.5f); arcTo(6f, 6f, 0f, true, true, 4.5f, 10.5f); arcTo(6f, 6f, 0f, true, true, 16.5f, 10.5f)
                moveTo(15f, 15f); lineTo(20f, 20f)
                moveTo(8f, 10.5f); lineTo(13f, 10.5f)
                moveTo(10.5f, 8f); lineTo(10.5f, 13f)
            }
        }
    }

    // 9. Test Packs Stack
    val TestPack: ImageVector by lazy {
        buildIcon("TestPack") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(21f, 8f); lineTo(12f, 13f); lineTo(3f, 8f); close()
                moveTo(3f, 12.5f); lineTo(12f, 17.5f); lineTo(21f, 12.5f)
                moveTo(3f, 16.5f); lineTo(12f, 21.5f); lineTo(21f, 16.5f)
            }
        }
    }

    // 10. Jane Street Arena Probability Diamond
    val ArenaDiamond: ImageVector by lazy {
        buildIcon("ArenaDiamond") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3f); lineTo(21f, 12f); lineTo(12f, 21f); lineTo(3f, 12f); close()
                moveTo(12f, 8f); lineTo(16f, 12f); lineTo(12f, 16f); lineTo(8f, 12f); close()
            }
        }
    }

    // 11. Live Scout Radar
    val RadarScout: ImageVector by lazy {
        buildIcon("RadarScout") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 12f); arcTo(8f, 8f, 0f, true, true, 4f, 12f); arcTo(8f, 8f, 0f, true, true, 20f, 12f)
                moveTo(16f, 12f); arcTo(4f, 4f, 0f, true, true, 8f, 12f); arcTo(4f, 4f, 0f, true, true, 16f, 12f)
                moveTo(12f, 12f); lineTo(17.5f, 6.5f)
            }
        }
    }

    // 12. Wacom S-Pen Stylus
    val StylusPen: ImageVector by lazy {
        buildIcon("StylusPen") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(16.5f, 3.5f); lineTo(20.5f, 7.5f); lineTo(8.5f, 19.5f); lineTo(3.5f, 20.5f); lineTo(4.5f, 15.5f); close()
                moveTo(14f, 6f); lineTo(18f, 10f)
            }
        }
    }

    // 13. Floating Dock Grid
    val DockGrid: ImageVector by lazy {
        buildIcon("DockGrid") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
                moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
                moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
                moveTo(14f, 14f); lineTo(20f, 14f); lineTo(20f, 20f); lineTo(14f, 20f); close()
            }
        }
    }

    // 14. Luminous Theme Orb (Sun / Crescent)
    val ThemeSun: ImageVector by lazy {
        buildIcon("ThemeSun") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round) {
                moveTo(16f, 12f); arcTo(4f, 4f, 0f, true, true, 8f, 12f); arcTo(4f, 4f, 0f, true, true, 16f, 12f)
                moveTo(12f, 3f); lineTo(12f, 5f)
                moveTo(12f, 19f); lineTo(12f, 21f)
                moveTo(3f, 12f); lineTo(5f, 12f)
                moveTo(19f, 12f); lineTo(21f, 12f)
                moveTo(5.6f, 5.6f); lineTo(7.1f, 7.1f)
                moveTo(16.9f, 16.9f); lineTo(18.4f, 18.4f)
                moveTo(18.4f, 5.6f); lineTo(16.9f, 7.1f)
                moveTo(7.1f, 16.9f); lineTo(5.6f, 18.4f)
            }
        }
    }

    val ThemeMoon: ImageVector by lazy {
        buildIcon("ThemeMoon") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 14.5f)
                arcTo(8f, 8f, 0f, true, true, 9.5f, 4f)
                arcTo(6.5f, 6.5f, 0f, false, false, 20f, 14.5f)
                close()
            }
        }
    }

    // 15. Search Magnifier
    val SearchGlass: ImageVector by lazy {
        buildIcon("SearchGlass") {
            path(stroke = stroke, strokeLineWidth = 1.75f, strokeLineCap = StrokeCap.Round) {
                moveTo(17f, 11f); arcTo(6f, 6f, 0f, true, true, 5f, 11f); arcTo(6f, 6f, 0f, true, true, 17f, 11f)
                moveTo(15.5f, 15.5f); lineTo(20.5f, 20.5f)
            }
        }
    }
}
