package org.kaziprst.bready.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.cos
import kotlin.math.sin

/**
 * Subtle decorative backdrop rendering stylized wheat stalks and wheat berries
 * in low-contrast alpha so all foreground text and controls remain crisp.
 */
@Composable
fun WheatBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val stalkColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.08f else 0.065f)
    val berryFill = MaterialTheme.colorScheme.secondary.copy(alpha = if (isDark) 0.075f else 0.06f)
    val creaseColor = MaterialTheme.colorScheme.background.copy(alpha = if (isDark) 0.35f else 0.45f)

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Bottom-left wheat stalk cluster
            drawWheatStalk(
                base = Offset(w * 0.08f, h * 1.02f),
                length = h * 0.36f,
                angleDeg = 18f,
                curveBias = 0.14f,
                berryCount = 7,
                stalkColor = stalkColor,
                berryColor = berryFill,
                creaseColor = creaseColor
            )
            drawWheatStalk(
                base = Offset(w * 0.22f, h * 1.03f),
                length = h * 0.28f,
                angleDeg = 30f,
                curveBias = 0.18f,
                berryCount = 6,
                stalkColor = stalkColor,
                berryColor = berryFill,
                creaseColor = creaseColor
            )

            // Top-right wheat stalk cluster (arching downward/inward)
            drawWheatStalk(
                base = Offset(w * 0.94f, h * 0.02f),
                length = h * 0.34f,
                angleDeg = 198f,
                curveBias = 0.14f,
                berryCount = 7,
                stalkColor = stalkColor,
                berryColor = berryFill,
                creaseColor = creaseColor
            )
            drawWheatStalk(
                base = Offset(w * 0.80f, -h * 0.01f),
                length = h * 0.25f,
                angleDeg = 212f,
                curveBias = 0.16f,
                berryCount = 5,
                stalkColor = stalkColor,
                berryColor = berryFill,
                creaseColor = creaseColor
            )

            // Scattered loose wheat berries in gentle open positions
            drawLooseWheatBerry(
                center = Offset(w * 0.14f, h * 0.22f),
                radiusX = w * 0.018f,
                radiusY = w * 0.032f,
                rotationDeg = -26f,
                fillColor = berryFill,
                creaseColor = creaseColor
            )
            drawLooseWheatBerry(
                center = Offset(w * 0.88f, h * 0.68f),
                radiusX = w * 0.016f,
                radiusY = w * 0.028f,
                rotationDeg = 32f,
                fillColor = berryFill,
                creaseColor = creaseColor
            )
            drawLooseWheatBerry(
                center = Offset(w * 0.82f, h * 0.74f),
                radiusX = w * 0.014f,
                radiusY = w * 0.024f,
                rotationDeg = -14f,
                fillColor = berryFill,
                creaseColor = creaseColor
            )
        }

        content()
    }
}

private fun DrawScope.drawWheatStalk(
    base: Offset,
    length: Float,
    angleDeg: Float,
    curveBias: Float,
    berryCount: Int,
    stalkColor: Color,
    berryColor: Color,
    creaseColor: Color
) {
    withTransform({
        translate(left = base.x, top = base.y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        val stemWidth = (size.minDimension * 0.0055f).coerceIn(2f, 5f)
        val tipY = -length
        val ctrlX = length * curveBias
        val ctrlY = -length * 0.55f

        val stemPath = Path().apply {
            moveTo(0f, 0f)
            quadraticTo(ctrlX, ctrlY, ctrlX * 0.65f, tipY)
        }
        drawPath(
            path = stemPath,
            color = stalkColor,
            style = Stroke(width = stemWidth, cap = StrokeCap.Round)
        )

        // Draw alternating wheat berries along the upper 45% of the stalk
        val headStartT = 0.50f
        val headEndT = 0.96f
        val baseBerryLen = (length * 0.085f).coerceIn(16f, 44f)
        val baseBerryWidth = baseBerryLen * 0.52f

        for (i in 0 until berryCount) {
            val frac = i.toFloat() / (berryCount - 1).coerceAtLeast(1)
            val t = headStartT + (headEndT - headStartT) * frac
            val oneMinusT = 1f - t
            // Point along quadratic Bezier
            val px = 2f * oneMinusT * t * ctrlX + t * t * (ctrlX * 0.65f)
            val py = 2f * oneMinusT * t * ctrlY + t * t * tipY

            val taper = 1f - frac * 0.30f
            val berryLen = baseBerryLen * taper
            val berryW = baseBerryWidth * taper

            for (side in listOf(-1f, 1f)) {
                val offsetAngle = side * 32f
                val berryCenter = Offset(
                    x = px + side * berryW * 0.42f,
                    y = py - berryLen * 0.18f
                )
                withTransform({
                    translate(left = berryCenter.x, top = berryCenter.y)
                    rotate(degrees = offsetAngle, pivot = Offset.Zero)
                }) {
                    drawOval(
                        color = berryColor,
                        topLeft = Offset(-berryW / 2f, -berryLen / 2f),
                        size = Size(berryW, berryLen)
                    )
                    // Delicate wheat awn (whisker) extending from the berry tip
                    val awnLen = berryLen * 0.95f
                    drawLine(
                        color = stalkColor,
                        start = Offset(0f, -berryLen * 0.48f),
                        end = Offset(side * berryW * 0.25f, -berryLen * 0.48f - awnLen),
                        strokeWidth = stemWidth * 0.55f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Terminal berry at the apex
        val apexX = ctrlX * 0.65f
        val apexY = tipY - baseBerryLen * 0.35f
        drawLooseWheatBerry(
            center = Offset(apexX, apexY),
            radiusX = baseBerryWidth * 0.34f,
            radiusY = baseBerryLen * 0.42f,
            rotationDeg = 6f,
            fillColor = berryColor,
            creaseColor = creaseColor
        )
    }
}

private fun DrawScope.drawLooseWheatBerry(
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    rotationDeg: Float,
    fillColor: Color,
    creaseColor: Color
) {
    val rx = radiusX.coerceAtLeast(4f)
    val ry = radiusY.coerceAtLeast(7f)
    withTransform({
        translate(left = center.x, top = center.y)
        rotate(degrees = rotationDeg, pivot = Offset.Zero)
    }) {
        drawOval(
            color = fillColor,
            topLeft = Offset(-rx, -ry),
            size = Size(rx * 2f, ry * 2f)
        )
        // Subtle characteristic wheat grain crease down the center
        val angleRad = Math.toRadians(0.0)
        val dx = (sin(angleRad) * ry * 0.65f).toFloat()
        val dy = (cos(angleRad) * ry * 0.65f).toFloat()
        drawLine(
            color = creaseColor,
            start = Offset(-dx, -dy),
            end = Offset(dx, dy),
            strokeWidth = (rx * 0.22f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }
}
