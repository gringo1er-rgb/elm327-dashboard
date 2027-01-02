package com.elm327.dashboard.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elm327.dashboard.ui.theme.CockpitBorder
import com.elm327.dashboard.ui.theme.CockpitSurface
import com.elm327.dashboard.ui.theme.CockpitSurfaceElevated
import com.elm327.dashboard.ui.theme.NeonAmber
import com.elm327.dashboard.ui.theme.NeonCrimson
import com.elm327.dashboard.ui.theme.TextMuted
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MiniGaugeMode {
    /** Rises clockwise from the left (8 o'clock -> 4 o'clock). */
    LEFT_TO_RIGHT,

    /** Vertical 12 o'clock zero/reference; swings left for < zeroValue and right for > zeroValue. */
    CENTER_ZERO,
}

/**
 * Pure angle math helper for miniature auxiliary gauges (240° sweep: 150° left -> 270° top -> 390° right).
 */
object MiniGaugeMath {
    const val START_ANGLE = 150f
    const val CENTER_ANGLE = 270f
    const val END_ANGLE = 390f
    const val TOTAL_SWEEP = 240f
    const val HALF_SWEEP = 120f

    fun valueToAngle(
        value: Float,
        minValue: Float,
        maxValue: Float,
        mode: MiniGaugeMode,
        zeroValue: Float = 0f,
    ): Float {
        val clamped = value.coerceIn(minValue, maxValue)
        return when (mode) {
            MiniGaugeMode.LEFT_TO_RIGHT -> {
                val span = (maxValue - minValue).coerceAtLeast(0.0001f)
                val ratio = ((clamped - minValue) / span).coerceIn(0f, 1f)
                START_ANGLE + TOTAL_SWEEP * ratio
            }

            MiniGaugeMode.CENTER_ZERO -> {
                if (clamped < zeroValue) {
                    val leftSpan = (zeroValue - minValue).coerceAtLeast(0.0001f)
                    val leftRatio = ((zeroValue - clamped) / leftSpan).coerceIn(0f, 1f)
                    CENTER_ANGLE - HALF_SWEEP * leftRatio
                } else {
                    val rightSpan = (maxValue - zeroValue).coerceAtLeast(0.0001f)
                    val rightRatio = ((clamped - zeroValue) / rightSpan).coerceIn(0f, 1f)
                    CENTER_ANGLE + HALF_SWEEP * rightRatio
                }
            }
        }
    }

    /** Returns Pair(startAngle, sweepAngle) for the active glowing value arc. */
    fun activeArc(
        value: Float,
        minValue: Float,
        maxValue: Float,
        mode: MiniGaugeMode,
        zeroValue: Float = 0f,
    ): Pair<Float, Float> {
        val angle = valueToAngle(value, minValue, maxValue, mode, zeroValue)
        return when (mode) {
            MiniGaugeMode.LEFT_TO_RIGHT -> START_ANGLE to (angle - START_ANGLE)
            MiniGaugeMode.CENTER_ZERO -> CENTER_ANGLE to (angle - CENTER_ANGLE)
        }
    }
}

/**
 * Compact automotive auxiliary dial with animated needle, glowing arc,
 * optional warning/danger segments, and integrated digital readout.
 */
@Composable
fun MiniAnalogGauge(
    label: String,
    rawValue: Float?,
    displayValue: String,
    unit: String,
    minValue: Float,
    maxValue: Float,
    mode: MiniGaugeMode,
    accentColor: Color,
    modifier: Modifier = Modifier,
    zeroValue: Float = 0f,
    negativeAccentColor: Color = accentColor,
    minLabel: String = "",
    midLabel: String = "",
    maxLabel: String = "",
    lowDangerMax: Float? = null,
    highWarningMin: Float? = null,
    highDangerMin: Float? = null,
    severity: MetricSeverity = MetricSeverity.NORMAL,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val restingValue = if (mode == MiniGaugeMode.CENTER_ZERO) zeroValue else minValue
    val targetValue = (rawValue ?: restingValue).coerceIn(minValue, maxValue)

    val animatedValue by animateFloatAsState(
        targetValue = targetValue,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "mini_gauge_$label",
    )

    val isNegativeSide = mode == MiniGaugeMode.CENTER_ZERO && rawValue != null && animatedValue < zeroValue
    val liveAccent = when {
        severity == MetricSeverity.CRITICAL -> NeonCrimson
        severity == MetricSeverity.WARNING -> NeonAmber
        isNegativeSide -> negativeAccentColor
        else -> accentColor
    }
    val borderColor = when (severity) {
        MetricSeverity.NORMAL -> CockpitBorder
        MetricSeverity.WARNING -> NeonAmber.copy(alpha = 0.65f)
        MetricSeverity.CRITICAL -> NeonCrimson.copy(alpha = 0.85f)
    }

    val labelPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(CockpitSurfaceElevated, CockpitSurface)
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 6.dp else 8.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.08f),
            contentAlignment = Alignment.Center,
        ) {
            val dialDp = minOf(maxWidth, maxHeight)
            val scale = (dialDp.value / 115f).coerceIn(0.70f, 1.45f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = minOf(size.width, size.height)
                val radius = minDim * 0.49f
                val center = Offset(size.width / 2f, size.height * 0.54f)

                // 1. Subtle metallic bezel + obsidian dial face
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF34435C), Color(0xFF141B27), Color(0xFF253247)),
                        start = Offset(center.x - radius, center.y - radius),
                        end = Offset(center.x + radius, center.y + radius),
                    ),
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF172030), Color(0xFF0A0E16), Color(0xFF070A10)),
                        center = Offset(center.x, center.y * 0.90f),
                        radius = radius * 0.94f,
                    ),
                    radius = radius * 0.93f,
                    center = center,
                )

                val arcRadius = radius * 0.78f
                val arcStroke = radius * 0.105f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

                // 2. Background track arc (240°: 150° -> 390°)
                drawArc(
                    color = Color(0xFF1D2739),
                    startAngle = MiniGaugeMath.START_ANGLE,
                    sweepAngle = MiniGaugeMath.TOTAL_SWEEP,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                )

                // 3. Optional low/high warning & danger reference zones on track
                if (lowDangerMax != null && lowDangerMax > minValue) {
                    val endAng = MiniGaugeMath.valueToAngle(lowDangerMax, minValue, maxValue, mode, zeroValue)
                    drawArc(
                        color = NeonCrimson.copy(alpha = 0.42f),
                        startAngle = MiniGaugeMath.START_ANGLE,
                        sweepAngle = (endAng - MiniGaugeMath.START_ANGLE).coerceAtLeast(0f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                    )
                }
                if (highWarningMin != null && highWarningMin < maxValue) {
                    val warnStart = MiniGaugeMath.valueToAngle(highWarningMin, minValue, maxValue, mode, zeroValue)
                    val warnEnd = if (highDangerMin != null && highDangerMin > highWarningMin) {
                        MiniGaugeMath.valueToAngle(highDangerMin, minValue, maxValue, mode, zeroValue)
                    } else {
                        MiniGaugeMath.END_ANGLE
                    }
                    if (warnEnd > warnStart) {
                        drawArc(
                            color = NeonAmber.copy(alpha = 0.34f),
                            startAngle = warnStart,
                            sweepAngle = warnEnd - warnStart,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = arcStroke, cap = StrokeCap.Butt),
                        )
                    }
                }
                if (highDangerMin != null && highDangerMin < maxValue) {
                    val dangerStart = MiniGaugeMath.valueToAngle(highDangerMin, minValue, maxValue, mode, zeroValue)
                    drawArc(
                        color = NeonCrimson.copy(alpha = 0.48f),
                        startAngle = dangerStart,
                        sweepAngle = (MiniGaugeMath.END_ANGLE - dangerStart).coerceAtLeast(0f),
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                    )
                }

                // 4. Active glowing value arc (either from left or from vertical 12 o'clock zero)
                if (rawValue != null) {
                    val (activeStart, activeSweep) = MiniGaugeMath.activeArc(
                        value = animatedValue,
                        minValue = minValue,
                        maxValue = maxValue,
                        mode = mode,
                        zeroValue = zeroValue,
                    )
                    if (kotlin.math.abs(activeSweep) > 0.6f) {
                        drawArc(
                            color = liveAccent.copy(alpha = 0.24f),
                            startAngle = activeStart,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = arcStroke * 1.85f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = liveAccent,
                            startAngle = activeStart,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = Stroke(width = arcStroke * 0.85f, cap = StrokeCap.Round),
                        )
                    }
                }

                // 5. Graduated tick marks (9 ticks = 8 segments; index 4 is exact 12 o'clock vertical!)
                val totalTicks = 8
                val tickOuter = radius * 0.88f
                for (i in 0..totalTicks) {
                    val angleDeg = MiniGaugeMath.START_ANGLE + (MiniGaugeMath.TOTAL_SWEEP * i / totalTicks)
                    val angleRad = (angleDeg * PI / 180.0).toFloat()
                    val isCenterTick = (i == totalTicks / 2)
                    val isMajor = (i % 2 == 0)

                    val tickLen = when {
                        isCenterTick && mode == MiniGaugeMode.CENTER_ZERO -> radius * 0.18f
                        isMajor -> radius * 0.14f
                        else -> radius * 0.085f
                    }
                    val tickWidth = when {
                        isCenterTick && mode == MiniGaugeMode.CENTER_ZERO -> radius * 0.036f
                        isMajor -> radius * 0.025f
                        else -> radius * 0.015f
                    }
                    val tickColor = when {
                        isCenterTick && mode == MiniGaugeMode.CENTER_ZERO -> Color.White
                        isMajor -> Color(0xFFB7C6DC)
                        else -> Color(0xFF4C5B73)
                    }

                    val pOut = Offset(
                        center.x + cos(angleRad) * tickOuter,
                        center.y + sin(angleRad) * tickOuter,
                    )
                    val pIn = Offset(
                        center.x + cos(angleRad) * (tickOuter - tickLen),
                        center.y + sin(angleRad) * (tickOuter - tickLen),
                    )
                    drawLine(
                        color = tickColor,
                        start = pIn,
                        end = pOut,
                        strokeWidth = tickWidth,
                        cap = StrokeCap.Round,
                    )
                }

                // 6. Scale labels (left min, top vertical mid/zero, right max)
                labelPaint.textSize = radius * 0.142f
                val fm = labelPaint.fontMetrics
                val baselineShift = -(fm.ascent + fm.descent) / 2f

                fun drawScaleText(text: String, angleDeg: Float, distFactor: Float, color: Color) {
                    if (text.isEmpty()) return
                    val rad = (angleDeg * PI / 180.0).toFloat()
                    val tx = center.x + cos(rad) * (radius * distFactor)
                    val ty = center.y + sin(rad) * (radius * distFactor) + baselineShift
                    labelPaint.color = color.toArgb()
                    drawContext.canvas.nativeCanvas.drawText(text, tx, ty, labelPaint)
                }

                drawScaleText(minLabel, MiniGaugeMath.START_ANGLE + 22f, 0.56f, TextMuted)
                drawScaleText(
                    midLabel,
                    MiniGaugeMath.CENTER_ANGLE,
                    0.54f,
                    if (mode == MiniGaugeMode.CENTER_ZERO) TextPrimary else TextMuted,
                )
                drawScaleText(maxLabel, MiniGaugeMath.END_ANGLE - 22f, 0.56f, TextMuted)

                // 7. Tapered luminescent needle + center hub cap
                val needleAngle = MiniGaugeMath.valueToAngle(
                    value = animatedValue,
                    minValue = minValue,
                    maxValue = maxValue,
                    mode = mode,
                    zeroValue = zeroValue,
                )
                drawMiniNeedle(
                    center = center,
                    radius = radius,
                    angleDeg = needleAngle,
                    needleColor = if (rawValue != null) liveAccent else TextMuted.copy(alpha = 0.45f),
                    glowAlpha = if (rawValue != null) 0.34f else 0.0f,
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF4F6280), Color(0xFF151C29)),
                        center = Offset(center.x - radius * 0.02f, center.y - radius * 0.02f),
                        radius = radius * 0.14f,
                    ),
                    radius = radius * 0.115f,
                    center = center,
                )
                drawCircle(
                    color = if (rawValue != null) liveAccent else TextMuted.copy(alpha = 0.5f),
                    radius = radius * 0.048f,
                    center = center,
                )
            }

            // Bottom integrated digital value + unit
            val valueFontSize = if (displayValue.length >= 5) 13.5f else 15.0f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (dialDp * 0.01f)),
            ) {
                Text(
                    text = displayValue,
                    color = if (severity == MetricSeverity.CRITICAL) NeonCrimson else TextPrimary,
                    fontSize = (valueFontSize * scale).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                if (unit.isNotEmpty()) {
                    Text(
                        text = unit,
                        color = TextMuted,
                        fontSize = (8.8f * scale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        Text(
            text = label.uppercase(),
            color = TextSecondary,
            fontSize = if (compact) 8.5.sp else 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun DrawScope.drawMiniNeedle(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    needleColor: Color,
    glowAlpha: Float,
) {
    rotate(degrees = angleDeg, pivot = center) {
        val tipX = center.x + radius * 0.78f
        val tailX = center.x - radius * 0.17f
        val baseHalf = radius * 0.042f
        val tipHalf = radius * 0.010f

        val needlePath = Path().apply {
            moveTo(tailX, center.y - baseHalf * 0.55f)
            lineTo(center.x, center.y - baseHalf)
            lineTo(tipX, center.y - tipHalf)
            lineTo(tipX, center.y + tipHalf)
            lineTo(center.x, center.y + baseHalf)
            lineTo(tailX, center.y + baseHalf * 0.55f)
            close()
        }

        if (glowAlpha > 0f) {
            drawLine(
                color = needleColor.copy(alpha = glowAlpha),
                start = center,
                end = Offset(tipX, center.y),
                strokeWidth = radius * 0.085f,
                cap = StrokeCap.Round,
            )
        }

        drawPath(
            path = needlePath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF2B374B), needleColor, Color.White),
                startX = tailX,
                endX = tipX,
            ),
        )
    }
}
