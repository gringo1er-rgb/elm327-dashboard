package com.elm327.dashboard.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.elm327.dashboard.ui.theme.NeonCyan
import com.elm327.dashboard.ui.theme.TextMuted
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary
import java.util.Locale

enum class MetricSeverity {
    NORMAL,
    WARNING,
    CRITICAL,
}

@Composable
fun TelemetryMetricCard(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    severity: MetricSeverity = MetricSeverity.NORMAL,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val effectiveAccent = when (severity) {
        MetricSeverity.NORMAL -> accentColor
        MetricSeverity.WARNING -> NeonAmber
        MetricSeverity.CRITICAL -> NeonCrimson
    }
    val borderColor = when (severity) {
        MetricSeverity.NORMAL -> CockpitBorder
        MetricSeverity.WARNING -> NeonAmber.copy(alpha = 0.65f)
        MetricSeverity.CRITICAL -> NeonCrimson.copy(alpha = 0.85f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 220),
        label = "metric_progress_$label",
    )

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
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = if (compact) 8.dp else 10.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 22.dp else 24.dp)
                    .clip(CircleShape)
                    .background(effectiveAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = effectiveAccent,
                    modifier = Modifier.size(if (compact) 13.dp else 14.dp),
                )
            }
            Text(
                text = label.uppercase(),
                color = TextSecondary,
                fontSize = if (compact) 9.5.sp else 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                color = if (severity == MetricSeverity.CRITICAL) NeonCrimson else TextPrimary,
                fontSize = if (compact) 18.sp else 21.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    color = TextMuted,
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }

        if (progress != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1D273A)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(effectiveAccent),
                )
            }
        }
    }
}

@Composable
fun GearIndicatorBadge(
    gear: String,
    isRedline: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (isRedline) NeonCrimson else NeonCyan
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A2538), Color(0xFF101622))
                )
            )
            .border(1.2.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "RAPPORT",
            color = TextMuted,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Text(
            text = gear,
            color = accent,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
fun TripSummaryCard(
    distanceKm: Double,
    maxSpeedDisplay: Int,
    speedUnit: String,
    maxRpm: Int,
    elapsedSeconds: Long,
    useMph: Boolean,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val distanceVal = if (useMph) distanceKm * 0.621371 else distanceKm
    val distanceUnit = if (useMph) "mi" else "km"
    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val elapsedStr = String.format(Locale.US, "%02d:%02d", mins, secs)

    if (compact) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CockpitSurface)
                .border(1.dp, CockpitBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TripStatItem(
                    label = "TRAJET",
                    value = String.format(Locale.US, "%.1f %s", distanceVal, distanceUnit),
                    compact = true,
                )
                TripStatItem(
                    label = "TR/MIN MAX",
                    value = "$maxRpm",
                    compact = true,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TripStatItem(
                    label = "V. MAX",
                    value = "$maxSpeedDisplay $speedUnit",
                    compact = true,
                )
                TripStatItem(
                    label = "DURÉE",
                    value = elapsedStr,
                    compact = true,
                )
            }
            IconButton(
                onClick = onResetTrip,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Réinitialiser le trajet",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CockpitSurface)
                .border(1.dp, CockpitBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TripStatItem(
                label = "TRAJET",
                value = String.format(Locale.US, "%.1f %s", distanceVal, distanceUnit),
            )
            TripStatItem(
                label = "V. MAX",
                value = "$maxSpeedDisplay $speedUnit",
            )
            TripStatItem(
                label = "TR/MIN MAX",
                value = "$maxRpm",
            )
            TripStatItem(
                label = "DURÉE",
                value = elapsedStr,
            )
            IconButton(
                onClick = onResetTrip,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Réinitialiser le trajet",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun TripStatItem(
    label: String,
    value: String,
    compact: Boolean = false,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = if (compact) 8.sp else 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = if (compact) 11.5.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}
