package com.elm327.dashboard.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elm327.dashboard.ui.theme.CockpitBorder
import com.elm327.dashboard.ui.theme.NeonAmber
import com.elm327.dashboard.ui.theme.NeonBlue
import com.elm327.dashboard.ui.theme.NeonCrimson
import com.elm327.dashboard.ui.theme.NeonCyan
import com.elm327.dashboard.ui.theme.NeonEmerald
import com.elm327.dashboard.ui.theme.TextMuted
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Modern automotive analog gauge with luminescent needle, glowing sweep arc,
 * redline danger zone, radial labels, and integrated digital display.
 */
@Composable
fun AnalogGauge(
    value: Float,
    minValue: Float = 0f,
    maxValue: Float,
    majorStep: Float,
    minorDivisions: Int = 5,
    title: String,
    unit: String,
    digitalValueText: String,
    modifier: Modifier = Modifier,
    labelFormatter: (Float) -> String = { it.roundToInt().toString() },
    accentColor: Color = NeonCyan,
    secondaryAccentColor: Color = NeonBlue,
    warningStartValue: Float? = null,
    dangerStartValue: Float? = null,
    subBadgeText: String? = null,
) {
    val clampedTarget = value.coerceIn(minValue, maxValue)
    val animatedValue by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "gauge_needle_$title",
    )

    val startAngle = 135f
    val sweepAngle = 270f
    val progress = ((animatedValue - minValue) / (maxValue - minValue).coerceAtLeast(1f)).coerceIn(0f, 1f)

    val isDanger = dangerStartValue != null && animatedValue >= dangerStartValue
    val isWarning = !isDanger && warningStartValue != null && animatedValue >= warningStartValue
    val liveAccent = when {
        isDanger -> NeonCrimson
        isWarning -> NeonAmber
        else -> accentColor
    }

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    BoxWithConstraints(
        modifier = modifier.aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        val diameterDp = minOf(maxWidth, maxHeight)
        val scale = (diameterDp.value / 240f).coerceIn(0.62f, 1.55f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val sizeMin = minOf(size.width, size.height)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = sizeMin / 2f

            // 1. Subtle outer glow behind dial
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        liveAccent.copy(alpha = if (isDanger) 0.22f else 0.12f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius * 1.02f,
                ),
                radius = radius,
                center = center,
            )

            // 2. Machined metallic outer bezel
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF394861),
                        Color(0xFF151C28),
                        Color(0xFF283448),
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height),
                ),
                radius = radius * 0.96f,
                center = center,
            )

            // 3. Deep obsidian dial face
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF182132),
                        Color(0xFF0C1018),
                        Color(0xFF070A10),
                    ),
                    center = Offset(center.x, center.y * 0.85f),
                    radius = radius * 0.93f,
                ),
                radius = radius * 0.915f,
                center = center,
            )

            // Inner subtle ring
            drawCircle(
                color = Color(0xFF1F2B3F),
                radius = radius * 0.89f,
                center = center,
                style = Stroke(width = radius * 0.012f),
            )

            // 4. Background track arc
            val arcRadius = radius * 0.79f
            val arcStroke = radius * 0.068f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            drawArc(
                color = Color(0xFF1A2333),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcStroke, cap = StrokeCap.Round),
            )

            // 5. Warning & Danger zone background arcs
            if (warningStartValue != null) {
                val warnEnd = dangerStartValue ?: maxValue
                val warnStartRatio = ((warningStartValue - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
                val warnEndRatio = ((warnEnd - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
                if (warnEndRatio > warnStartRatio) {
                    drawArc(
                        color = NeonAmber.copy(alpha = 0.30f),
                        startAngle = startAngle + sweepAngle * warnStartRatio,
                        sweepAngle = sweepAngle * (warnEndRatio - warnStartRatio),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = arcStroke, cap = StrokeCap.Butt),
                    )
                }
            }
            if (dangerStartValue != null) {
                val dangerRatio = ((dangerStartValue - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)
                drawArc(
                    color = NeonCrimson.copy(alpha = 0.48f),
                    startAngle = startAngle + sweepAngle * dangerRatio,
                    sweepAngle = sweepAngle * (1f - dangerRatio),
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                )
            }

            // 6. Active glowing value arc
            if (progress > 0.002f) {
                val activeSweep = sweepAngle * progress
                // Outer soft halo
                drawArc(
                    color = liveAccent.copy(alpha = 0.24f),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke * 1.9f, cap = StrokeCap.Round),
                )
                // Core vibrant arc
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(secondaryAccentColor, liveAccent),
                        start = Offset(center.x - arcRadius, center.y + arcRadius),
                        end = Offset(center.x + arcRadius, center.y - arcRadius),
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke * 0.85f, cap = StrokeCap.Round),
                )
            }

            // 7. Graduated major & minor tick marks + radial numeric labels
            val totalMajorCount = ((maxValue - minValue) / majorStep).roundToInt().coerceAtLeast(1)
            val totalTicks = totalMajorCount * minorDivisions
            val tickOuterR = radius * 0.86f

            for (i in 0..totalTicks) {
                val tickRatio = i.toFloat() / totalTicks.toFloat()
                val tickValue = minValue + (maxValue - minValue) * tickRatio
                val angleDeg = startAngle + sweepAngle * tickRatio
                val angleRad = (angleDeg * PI / 180.0).toFloat()

                val isMajor = i % minorDivisions == 0
                val isHalf = !isMajor && minorDivisions % 2 == 0 && i % (minorDivisions / 2) == 0

                val tickLen = when {
                    isMajor -> radius * 0.115f
                    isHalf -> radius * 0.072f
                    else -> radius * 0.045f
                }
                val tickWidth = when {
                    isMajor -> radius * 0.020f
                    isHalf -> radius * 0.012f
                    else -> radius * 0.008f
                }

                val inDanger = dangerStartValue != null && tickValue >= dangerStartValue
                val inWarning = !inDanger && warningStartValue != null && tickValue >= warningStartValue
                val isLit = tickRatio <= progress + 0.004f

                val tickColor = when {
                    inDanger -> if (isLit) NeonCrimson else NeonCrimson.copy(alpha = 0.72f)
                    inWarning -> if (isLit) NeonAmber else NeonAmber.copy(alpha = 0.65f)
                    isMajor && isLit -> TextPrimary
                    isMajor -> Color(0xFFB5C4DA)
                    isLit -> liveAccent.copy(alpha = 0.8f)
                    else -> Color(0xFF475569)
                }

                val pOuter = Offset(
                    x = center.x + cos(angleRad) * tickOuterR,
                    y = center.y + sin(angleRad) * tickOuterR,
                )
                val pInner = Offset(
                    x = center.x + cos(angleRad) * (tickOuterR - tickLen),
                    y = center.y + sin(angleRad) * (tickOuterR - tickLen),
                )
                drawLine(
                    color = tickColor,
                    start = pInner,
                    end = pOuter,
                    strokeWidth = tickWidth,
                    cap = StrokeCap.Round,
                )

                if (isMajor) {
                    val labelR = radius * 0.635f
                    val lx = center.x + cos(angleRad) * labelR
                    val ly = center.y + sin(angleRad) * labelR
                    labelPaint.textSize = radius * 0.115f
                    labelPaint.color = when {
                        inDanger -> NeonCrimson.toArgb()
                        inWarning -> NeonAmber.toArgb()
                        isLit -> TextPrimary.toArgb()
                        else -> Color(0xFF94A3B8).toArgb()
                    }
                    val textMetrics = labelPaint.fontMetrics
                    val baselineY = ly - (textMetrics.ascent + textMetrics.descent) / 2f
                    drawContext.canvas.nativeCanvas.drawText(
                        labelFormatter(tickValue),
                        lx,
                        baselineY,
                        labelPaint,
                    )
                }
            }

            // 8. Tapered 3D luminescent needle
            val needleAngleDeg = startAngle + sweepAngle * progress
            drawGaugeNeedle(
                center = center,
                radius = radius,
                angleDeg = needleAngleDeg,
                needleColor = if (isDanger) NeonCrimson else liveAccent,
            )

            // 9. Machined metallic center hub cap
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF4B5C78), Color(0xFF151C28)),
                    center = Offset(center.x - radius * 0.02f, center.y - radius * 0.02f),
                    radius = radius * 0.12f,
                ),
                radius = radius * 0.095f,
                center = center,
            )
            drawCircle(
                color = liveAccent.copy(alpha = 0.85f),
                radius = radius * 0.036f,
                center = center,
            )
        }

        // Top dial title inside face
        Text(
            text = title.uppercase(),
            color = TextSecondary,
            fontSize = (10.5f * scale).sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = (diameterDp * 0.255f)),
        )

        // Integrated lower-center digital readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (diameterDp * 0.075f)),
        ) {
            Text(
                text = digitalValueText,
                color = if (isDanger) NeonCrimson else TextPrimary,
                fontSize = (28f * scale).sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            )
            Text(
                text = unit,
                color = TextMuted,
                fontSize = (10.5f * scale).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            if (!subBadgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height((3 * scale).dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(liveAccent.copy(alpha = 0.14f))
                        .border(0.75.dp, liveAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = (7 * scale).dp, vertical = (1.5f * scale).dp),
                ) {
                    Text(
                        text = subBadgeText,
                        color = liveAccent,
                        fontSize = (9.5f * scale).sp,
                        fontWeight = FontWeight.Bold,
                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawGaugeNeedle(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    needleColor: Color,
) {
    // Rotate coordinate system so +X points along the needle angle.
    rotate(degrees = angleDeg, pivot = center) {
        val tipX = center.x + radius * 0.77f
        val tailX = center.x - radius * 0.16f
        val baseHalfWidth = radius * 0.030f
        val tipHalfWidth = radius * 0.006f

        val needlePath = Path().apply {
            moveTo(tailX, center.y - baseHalfWidth * 0.55f)
            lineTo(center.x, center.y - baseHalfWidth)
            lineTo(tipX, center.y - tipHalfWidth)
            lineTo(tipX, center.y + tipHalfWidth)
            lineTo(center.x, center.y + baseHalfWidth)
            lineTo(tailX, center.y + baseHalfWidth * 0.55f)
            close()
        }

        // Glow halo under needle
        drawLine(
            color = needleColor.copy(alpha = 0.35f),
            start = Offset(center.x, center.y),
            end = Offset(tipX, center.y),
            strokeWidth = radius * 0.055f,
            cap = StrokeCap.Round,
        )

        // Needle body
        drawPath(
            path = needlePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF2B364A),
                    needleColor,
                    Color.White,
                ),
                startX = tailX,
                endX = tipX,
            ),
        )
    }
}

/**
 * Motorsport-style 12-LED progressive shift-light bar.
 */
@Composable
fun ShiftLightBar(
    rpm: Int,
    redlineRpm: Int,
    maxRpm: Int,
    modifier: Modifier = Modifier,
) {
    val totalLeds = 12
    val startRpm = (redlineRpm * 0.45f).coerceAtLeast(2200f)
    val litRatio = ((rpm - startRpm) / (redlineRpm - startRpm).coerceAtLeast(500f)).coerceIn(0f, 1f)
    val litCount = (litRatio * totalLeds).roundToInt()
    val overRedline = rpm >= redlineRpm && maxRpm > 0

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0D131E))
            .border(1.dp, CockpitBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until totalLeds) {
            val isLit = overRedline || i < litCount
            val ledColor = when {
                overRedline -> NeonCrimson
                i < 5 -> NeonEmerald
                i < 9 -> NeonAmber
                else -> NeonCrimson
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (isLit) ledColor else Color(0xFF1B2435)
                    ),
            )
        }
    }
}
