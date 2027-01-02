package com.elm327.dashboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elm327.dashboard.obd.ConnectionState
import com.elm327.dashboard.obd.DashboardSettings
import com.elm327.dashboard.obd.ObdParser
import com.elm327.dashboard.obd.ObdTelemetry
import com.elm327.dashboard.obd.TelemetryDisplayStyle
import com.elm327.dashboard.ui.components.AnalogGauge
import com.elm327.dashboard.ui.components.GearIndicatorBadge
import com.elm327.dashboard.ui.components.MetricSeverity
import com.elm327.dashboard.ui.components.MiniAnalogGauge
import com.elm327.dashboard.ui.components.MiniGaugeMode
import com.elm327.dashboard.ui.components.ShiftLightBar
import com.elm327.dashboard.ui.components.TelemetryMetricCard
import com.elm327.dashboard.ui.components.TripSummaryCard
import com.elm327.dashboard.ui.theme.CockpitBackground
import com.elm327.dashboard.ui.theme.CockpitBorder
import com.elm327.dashboard.ui.theme.CockpitSurface
import com.elm327.dashboard.ui.theme.CockpitSurfaceElevated
import com.elm327.dashboard.ui.theme.ELM327DashTheme
import com.elm327.dashboard.ui.theme.NeonAmber
import com.elm327.dashboard.ui.theme.NeonBlue
import com.elm327.dashboard.ui.theme.NeonCrimson
import com.elm327.dashboard.ui.theme.NeonCyan
import com.elm327.dashboard.ui.theme.NeonEmerald
import com.elm327.dashboard.ui.theme.NeonViolet
import com.elm327.dashboard.ui.theme.TextMuted
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private data class MetricCardSpec(
    val label: String,
    val value: String,
    val unit: String,
    val icon: ImageVector,
    val accent: Color,
    val progress: Float? = null,
    val severity: MetricSeverity = MetricSeverity.NORMAL,
    val onClick: (() -> Unit)? = null,
    // Auxiliary miniature analog gauge configuration
    val rawValue: Float? = null,
    val minValue: Float = 0f,
    val maxValue: Float = 100f,
    val gaugeMode: MiniGaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
    val zeroValue: Float = 0f,
    val negativeAccent: Color = accent,
    val minLabel: String = "",
    val midLabel: String = "",
    val maxLabel: String = "",
    val lowDangerMax: Float? = null,
    val highWarningMin: Float? = null,
    val highDangerMin: Float? = null,
)

@Composable
fun DashboardScreen(
    connectionState: ConnectionState,
    telemetry: ObdTelemetry,
    settings: DashboardSettings,
    onOpenBluetoothPicker: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onOpenDtcDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTelemetryStyle: () -> Unit,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speedDisplay = ObdParser.formatSpeed(telemetry.speedKmh, settings.useMph)
    val maxSpeedDisplay = ObdParser.formatSpeed(telemetry.maxSpeedKmh, settings.useMph)
    val gaugeMaxSpeed = if (settings.useMph) {
        ((settings.maxSpeedKmh * 0.621371f) / 20f).roundToInt() * 20
    } else {
        settings.maxSpeedKmh
    }.coerceAtLeast(140)
    val speedUnit = if (settings.useMph) "mph" else "km/h"
    val tempUnit = if (settings.useFahrenheit) "°F" else "°C"

    val metricCards = buildMetricCards(
        connectionState = connectionState,
        telemetry = telemetry,
        settings = settings,
        tempUnit = tempUnit,
        onOpenSettings = onOpenSettings,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0C121D), CockpitBackground, Color(0xFF07090E))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DashboardTopBar(
                connectionState = connectionState,
                telemetry = telemetry,
                activeVehicleName = settings.activeVehicleName,
                onOpenBluetoothPicker = onOpenBluetoothPicker,
                onToggleDemoMode = onToggleDemoMode,
                onOpenDtcDialog = onOpenDtcDialog,
                onOpenSettings = onOpenSettings,
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                val isLandscape = maxWidth > maxHeight
                val isWideLandscape = isLandscape && maxWidth >= 580.dp

                if (isWideLandscape) {
                    LandscapeCockpitLayout(
                        connectionState = connectionState,
                        telemetry = telemetry,
                        settings = settings,
                        speedDisplay = speedDisplay,
                        maxSpeedDisplay = maxSpeedDisplay,
                        gaugeMaxSpeed = gaugeMaxSpeed,
                        speedUnit = speedUnit,
                        metricCards = metricCards,
                        onOpenBluetoothPicker = onOpenBluetoothPicker,
                        onToggleDemoMode = onToggleDemoMode,
                        onToggleTelemetryStyle = onToggleTelemetryStyle,
                        onResetTrip = onResetTrip,
                    )
                } else {
                    PortraitCockpitLayout(
                        availableWidth = maxWidth,
                        connectionState = connectionState,
                        telemetry = telemetry,
                        settings = settings,
                        speedDisplay = speedDisplay,
                        maxSpeedDisplay = maxSpeedDisplay,
                        gaugeMaxSpeed = gaugeMaxSpeed,
                        speedUnit = speedUnit,
                        metricCards = metricCards,
                        onOpenBluetoothPicker = onOpenBluetoothPicker,
                        onToggleDemoMode = onToggleDemoMode,
                        onToggleTelemetryStyle = onToggleTelemetryStyle,
                        onResetTrip = onResetTrip,
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardTopBar(
    connectionState: ConnectionState,
    telemetry: ObdTelemetry,
    activeVehicleName: String,
    onOpenBluetoothPicker: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onOpenDtcDialog: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val statusColor = when (connectionState) {
        is ConnectionState.Connected -> NeonEmerald
        is ConnectionState.DemoMode -> NeonCyan
        is ConnectionState.Connecting, is ConnectionState.Initializing -> NeonAmber
        is ConnectionState.Error -> NeonCrimson
        is ConnectionState.Disconnected -> TextMuted
    }

    val statusText = when (connectionState) {
        is ConnectionState.Connected -> activeVehicleName.ifBlank { connectionState.deviceName }
        is ConnectionState.DemoMode -> "Mode Démo"
        is ConnectionState.Connecting -> "Connexion…"
        is ConnectionState.Initializing -> connectionState.step
        is ConnectionState.Error -> "Erreur ELM327"
        is ConnectionState.Disconnected -> "ELM327 non connecté"
    }

    val btIcon = when (connectionState) {
        is ConnectionState.Connected -> Icons.Rounded.BluetoothConnected
        is ConnectionState.Connecting, is ConnectionState.Initializing -> Icons.AutoMirrored.Rounded.BluetoothSearching
        else -> Icons.Rounded.Bluetooth
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Connection status pill (clickable to open Bluetooth picker)
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(CockpitSurface)
                .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenBluetoothPicker)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Icon(
                imageVector = btIcon,
                contentDescription = "Bluetooth ELM327",
                tint = statusColor,
                modifier = Modifier.size(16.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusText,
                    color = TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (connectionState.isActive && telemetry.protocolName.isNotBlank()) {
                    val hzPart = if (telemetry.pollingHz > 0.5f) {
                        String.format(Locale.US, " · %.0f Hz", telemetry.pollingHz)
                    } else {
                        ""
                    }
                    Text(
                        text = "${telemetry.protocolName}$hzPart",
                        color = TextMuted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Demo toggle pill
        val isDemo = connectionState is ConnectionState.DemoMode
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isDemo) NeonCyan.copy(alpha = 0.16f) else CockpitSurface)
                .border(
                    1.dp,
                    if (isDemo) NeonCyan.copy(alpha = 0.7f) else CockpitBorder,
                    RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onToggleDemoMode)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isDemo) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = if (isDemo) "Arrêter la démo" else "Mode Démo",
                tint = if (isDemo) NeonCyan else TextSecondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Démo",
                color = if (isDemo) NeonCyan else TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // DTC diagnostic button
        val hasDtcAlert = telemetry.milOn || telemetry.dtcCount > 0
        Box(
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (hasDtcAlert) NeonCrimson.copy(alpha = 0.18f) else CockpitSurface)
                .border(
                    1.dp,
                    if (hasDtcAlert) NeonCrimson else CockpitBorder,
                    RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onOpenDtcDialog)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Codes défauts OBD",
                    tint = if (hasDtcAlert) NeonCrimson else TextSecondary,
                    modifier = Modifier.size(17.dp),
                )
                if (telemetry.dtcCount > 0) {
                    Text(
                        text = telemetry.dtcCount.toString(),
                        color = NeonCrimson,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Settings button
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CockpitSurface)
                .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp)),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Paramètres",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun LandscapeCockpitLayout(
    connectionState: ConnectionState,
    telemetry: ObdTelemetry,
    settings: DashboardSettings,
    speedDisplay: Int,
    maxSpeedDisplay: Int,
    gaugeMaxSpeed: Int,
    speedUnit: String,
    metricCards: List<MetricCardSpec>,
    onOpenBluetoothPicker: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onToggleTelemetryStyle: () -> Unit,
    onResetTrip: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Large Tachometer
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            AnalogGauge(
                value = telemetry.rpm.toFloat(),
                minValue = 0f,
                maxValue = settings.maxRpm.toFloat(),
                majorStep = 1000f,
                minorDivisions = 5,
                title = "Compte-tours",
                unit = "×1000 tr/min",
                digitalValueText = telemetry.rpm.toString(),
                labelFormatter = { (it / 1000f).roundToInt().toString() },
                accentColor = NeonBlue,
                secondaryAccentColor = NeonCyan,
                warningStartValue = (settings.redlineRpm - 1000).coerceAtLeast(3000).toFloat(),
                dangerStartValue = settings.redlineRpm.toFloat(),
                subBadgeText = "MAX ${telemetry.maxRpm}",
                modifier = Modifier.fillMaxSize(0.96f),
            )
        }

        // Center: Shift lights, Gear, Telemetry Grid, Trip
        Column(
            modifier = Modifier
                .widthIn(min = 230.dp, max = 330.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShiftLightBar(
                rpm = telemetry.rpm,
                redlineRpm = settings.redlineRpm,
                maxRpm = settings.maxRpm,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GearIndicatorBadge(
                    gear = telemetry.estimatedGear,
                    isRedline = telemetry.rpm >= settings.redlineRpm,
                )
                if (!connectionState.isActive) {
                    CompactConnectionBanner(
                        connectionState = connectionState,
                        onConnect = onOpenBluetoothPicker,
                        onDemo = onToggleDemoMode,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    TripSummaryCard(
                        distanceKm = telemetry.tripDistanceKm,
                        maxSpeedDisplay = maxSpeedDisplay,
                        speedUnit = speedUnit,
                        maxRpm = telemetry.maxRpm,
                        elapsedSeconds = telemetry.tripElapsedSeconds,
                        useMph = settings.useMph,
                        onResetTrip = onResetTrip,
                        compact = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "TÉLÉMÉTRIE",
                    color = TextMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                TelemetryStyleTogglePill(
                    style = settings.telemetryDisplayStyle,
                    onToggle = onToggleTelemetryStyle,
                    compact = true,
                )
            }

            MetricGrid(
                cards = metricCards,
                columns = 2,
                style = settings.telemetryDisplayStyle,
                compact = true,
            )
        }

        // Right: Large Speedometer
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            AnalogGauge(
                value = speedDisplay.toFloat(),
                minValue = 0f,
                maxValue = gaugeMaxSpeed.toFloat(),
                majorStep = 20f,
                minorDivisions = 4,
                title = "Vitesse",
                unit = speedUnit,
                digitalValueText = speedDisplay.toString(),
                accentColor = NeonCyan,
                secondaryAccentColor = NeonEmerald,
                warningStartValue = gaugeMaxSpeed * 0.72f,
                dangerStartValue = gaugeMaxSpeed * 0.88f,
                subBadgeText = "MAX $maxSpeedDisplay $speedUnit",
                modifier = Modifier.fillMaxSize(0.96f),
            )
        }
    }
}

@Composable
private fun PortraitCockpitLayout(
    availableWidth: androidx.compose.ui.unit.Dp,
    connectionState: ConnectionState,
    telemetry: ObdTelemetry,
    settings: DashboardSettings,
    speedDisplay: Int,
    maxSpeedDisplay: Int,
    gaugeMaxSpeed: Int,
    speedUnit: String,
    metricCards: List<MetricCardSpec>,
    onOpenBluetoothPicker: () -> Unit,
    onToggleDemoMode: () -> Unit,
    onToggleTelemetryStyle: () -> Unit,
    onResetTrip: () -> Unit,
) {
    val gridColumns = when (settings.telemetryDisplayStyle) {
        TelemetryDisplayStyle.CARDS -> if (availableWidth >= 560.dp) 3 else 2
        TelemetryDisplayStyle.MINI_GAUGES -> when {
            availableWidth >= 600.dp -> 4
            availableWidth >= 360.dp -> 3
            else -> 2
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!connectionState.isActive) {
            DisconnectedHeroCard(
                connectionState = connectionState,
                onConnect = onOpenBluetoothPicker,
                onDemo = onToggleDemoMode,
            )
        }

        // Motorsport shift-light strip + Gear pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShiftLightBar(
                rpm = telemetry.rpm,
                redlineRpm = settings.redlineRpm,
                maxRpm = settings.maxRpm,
                modifier = Modifier.weight(1f),
            )
            GearIndicatorBadge(
                gear = telemetry.estimatedGear,
                isRedline = telemetry.rpm >= settings.redlineRpm,
            )
        }

        // Responsive Dual Analog Gauges (side-by-side on standard phones & tablets, stacked on very narrow screens)
        if (availableWidth >= 330.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnalogGauge(
                    value = telemetry.rpm.toFloat(),
                    minValue = 0f,
                    maxValue = settings.maxRpm.toFloat(),
                    majorStep = 1000f,
                    minorDivisions = 5,
                    title = "Compte-tours",
                    unit = "×1000 tr/min",
                    digitalValueText = telemetry.rpm.toString(),
                    labelFormatter = { (it / 1000f).roundToInt().toString() },
                    accentColor = NeonBlue,
                    secondaryAccentColor = NeonCyan,
                    warningStartValue = (settings.redlineRpm - 1000).coerceAtLeast(3000).toFloat(),
                    dangerStartValue = settings.redlineRpm.toFloat(),
                    modifier = Modifier.weight(1f),
                )
                AnalogGauge(
                    value = speedDisplay.toFloat(),
                    minValue = 0f,
                    maxValue = gaugeMaxSpeed.toFloat(),
                    majorStep = 20f,
                    minorDivisions = 4,
                    title = "Vitesse",
                    unit = speedUnit,
                    digitalValueText = speedDisplay.toString(),
                    accentColor = NeonCyan,
                    secondaryAccentColor = NeonEmerald,
                    warningStartValue = gaugeMaxSpeed * 0.72f,
                    dangerStartValue = gaugeMaxSpeed * 0.88f,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnalogGauge(
                    value = speedDisplay.toFloat(),
                    minValue = 0f,
                    maxValue = gaugeMaxSpeed.toFloat(),
                    majorStep = 20f,
                    minorDivisions = 4,
                    title = "Vitesse",
                    unit = speedUnit,
                    digitalValueText = speedDisplay.toString(),
                    accentColor = NeonCyan,
                    secondaryAccentColor = NeonEmerald,
                    modifier = Modifier.fillMaxWidth(0.88f),
                )
                AnalogGauge(
                    value = telemetry.rpm.toFloat(),
                    minValue = 0f,
                    maxValue = settings.maxRpm.toFloat(),
                    majorStep = 1000f,
                    minorDivisions = 5,
                    title = "Compte-tours",
                    unit = "×1000 tr/min",
                    digitalValueText = telemetry.rpm.toString(),
                    labelFormatter = { (it / 1000f).roundToInt().toString() },
                    accentColor = NeonBlue,
                    secondaryAccentColor = NeonCyan,
                    dangerStartValue = settings.redlineRpm.toFloat(),
                    modifier = Modifier.fillMaxWidth(0.88f),
                )
            }
        }

        // Trip stats bar
        TripSummaryCard(
            distanceKm = telemetry.tripDistanceKm,
            maxSpeedDisplay = maxSpeedDisplay,
            speedUnit = speedUnit,
            maxRpm = telemetry.maxRpm,
            elapsedSeconds = telemetry.tripElapsedSeconds,
            useMph = settings.useMph,
            onResetTrip = onResetTrip,
        )

        // Section title + quick display mode toggle (Cartes vs Petits compteurs)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "TÉLÉMÉTRIE MOTEUR",
                color = TextMuted,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
            )
            TelemetryStyleTogglePill(
                style = settings.telemetryDisplayStyle,
                onToggle = onToggleTelemetryStyle,
                compact = false,
            )
        }

        MetricGrid(
            cards = metricCards,
            columns = gridColumns,
            style = settings.telemetryDisplayStyle,
            compact = false,
        )

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun TelemetryStyleTogglePill(
    style: TelemetryDisplayStyle,
    onToggle: () -> Unit,
    compact: Boolean,
) {
    val isGauges = style == TelemetryDisplayStyle.MINI_GAUGES
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CockpitSurface)
            .border(1.dp, CockpitBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        StyleSegment(
            label = "Cartes",
            icon = Icons.Rounded.GridView,
            selected = !isGauges,
            compact = compact,
        )
        StyleSegment(
            label = "Compteurs",
            icon = Icons.Rounded.Speed,
            selected = isGauges,
            compact = compact,
        )
    }
}

@Composable
private fun StyleSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    compact: Boolean,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) NeonCyan.copy(alpha = 0.20f) else Color.Transparent)
            .padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 3.dp else 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) NeonCyan else TextMuted,
            modifier = Modifier.size(if (compact) 12.dp else 13.dp),
        )
        Text(
            text = label,
            color = if (selected) NeonCyan else TextSecondary,
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun MetricGrid(
    cards: List<MetricCardSpec>,
    columns: Int,
    style: TelemetryDisplayStyle,
    compact: Boolean,
) {
    val rows = cards.chunked(columns)
    val gap = if (compact) 6.dp else 8.dp
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        for (rowItems in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (item in rowItems) {
                    if (style == TelemetryDisplayStyle.MINI_GAUGES) {
                        MiniAnalogGauge(
                            label = item.label,
                            rawValue = item.rawValue,
                            displayValue = item.value,
                            unit = item.unit,
                            minValue = item.minValue,
                            maxValue = item.maxValue,
                            mode = item.gaugeMode,
                            accentColor = item.accent,
                            zeroValue = item.zeroValue,
                            negativeAccentColor = item.negativeAccent,
                            minLabel = item.minLabel,
                            midLabel = item.midLabel,
                            maxLabel = item.maxLabel,
                            lowDangerMax = item.lowDangerMax,
                            highWarningMin = item.highWarningMin,
                            highDangerMin = item.highDangerMin,
                            severity = item.severity,
                            compact = compact,
                            onClick = item.onClick,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        TelemetryMetricCard(
                            label = item.label,
                            value = item.value,
                            unit = item.unit,
                            icon = item.icon,
                            accentColor = item.accent,
                            progress = item.progress,
                            severity = item.severity,
                            compact = compact,
                            onClick = item.onClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DisconnectedHeroCard(
    connectionState: ConnectionState,
    onConnect: () -> Unit,
    onDemo: () -> Unit,
) {
    val errorMsg = (connectionState as? ConnectionState.Error)?.message
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF141E30), Color(0xFF101724))
                )
            )
            .border(
                1.dp,
                if (errorMsg != null) NeonCrimson.copy(alpha = 0.6f) else CockpitBorder,
                RoundedCornerShape(16.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = errorMsg ?: "Connectez votre boîtier OBD-II ELM327 Bluetooth ou testez le tableau de bord en mode Démo.",
            color = if (errorMsg != null) NeonCrimson else TextSecondary,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onConnect,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = CockpitBackground,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bluetooth,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Connecter ELM327", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onDemo,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Mode Démo", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CompactConnectionBanner(
    connectionState: ConnectionState,
    onConnect: () -> Unit,
    onDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitSurfaceElevated)
            .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onConnect,
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = CockpitBackground),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = if (connectionState is ConnectionState.Error) "Réessayer" else "ELM327",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        OutlinedButton(
            onClick = onDemo,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text("Démo", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun buildMetricCards(
    connectionState: ConnectionState,
    telemetry: ObdTelemetry,
    settings: DashboardSettings,
    tempUnit: String,
    onOpenSettings: () -> Unit,
): List<MetricCardSpec> {
    val isLiveConnected = connectionState is ConnectionState.Connected
    val hasPidCatalog = isLiveConnected && telemetry.supportedPids.isNotEmpty()

    val coolantC = telemetry.coolantTempC
    val coolantSeverity = when {
        coolantC == null -> MetricSeverity.NORMAL
        coolantC >= 108 -> MetricSeverity.CRITICAL
        coolantC >= 100 -> MetricSeverity.WARNING
        else -> MetricSeverity.NORMAL
    }
    val coolantAccent = when {
        coolantC == null -> NeonCyan
        coolantC < 60 -> NeonBlue
        coolantC < 100 -> NeonEmerald
        coolantC < 108 -> NeonAmber
        else -> NeonCrimson
    }

    val voltage = telemetry.batteryVoltage
    val voltageSeverity = when {
        voltage == null -> MetricSeverity.NORMAL
        voltage < 11.6f || voltage > 15.3f -> MetricSeverity.CRITICAL
        voltage < 12.1f || voltage > 14.9f -> MetricSeverity.WARNING
        else -> MetricSeverity.NORMAL
    }

    val fuel = telemetry.fuelLevelPercent
    val fuelSeverity = when {
        fuel == null -> MetricSeverity.NORMAL
        fuel < 10f -> MetricSeverity.CRITICAL
        fuel < 18f -> MetricSeverity.WARNING
        else -> MetricSeverity.NORMAL
    }
    val fuelLabel = if (telemetry.fuelLevelIsEstimated) "Carburant (est.)" else "Carburant"

    val boostBar = telemetry.boostBar
    val boostText = boostBar?.let {
        val sign = if (it >= 0f) "+" else ""
        String.format(Locale.US, "%s%.2f", sign, it)
    } ?: "--"

    val (consoValue, consoUnit, consoRaw, consoMax, consoMidLabel, consoMaxLabel, consoWarn, consoDanger) = when {
        telemetry.instantConsumptionL100 != null -> {
            Octuple(
                String.format(Locale.US, "%.1f", telemetry.instantConsumptionL100),
                "L/100",
                telemetry.instantConsumptionL100,
                20f,
                "10",
                "20",
                12f,
                16f,
            )
        }
        telemetry.instantFuelRateLPerHour != null -> {
            Octuple(
                String.format(Locale.US, "%.1f", telemetry.instantFuelRateLPerHour),
                "L/h",
                telemetry.instantFuelRateLPerHour,
                4f,
                "2",
                "4",
                2.5f,
                3.5f,
            )
        }
        else -> Octuple("--", "L/100", null, 20f, "10", "20", 12f, 16f)
    }

    val coolantDisplayVal = coolantC?.let { ObdParser.formatTemp(it, settings.useFahrenheit) }
    val coolantMin = if (settings.useFahrenheit) 100f else 40f
    val coolantMax = if (settings.useFahrenheit) 265f else 130f
    val coolantMidLabel = if (settings.useFahrenheit) "185" else "85"
    val coolantWarn = if (settings.useFahrenheit) 212f else 100f
    val coolantDanger = if (settings.useFahrenheit) 226f else 108f

    val intakeDisplayVal = telemetry.intakeAirTempC?.let { ObdParser.formatTemp(it, settings.useFahrenheit) }
    val intakeMin = if (settings.useFahrenheit) -20f else -30f
    val intakeZero = if (settings.useFahrenheit) 32f else 0f
    val intakeMax = if (settings.useFahrenheit) 140f else 60f
    val intakeMinLabel = if (settings.useFahrenheit) "-20" else "-30"
    val intakeZeroLabel = if (settings.useFahrenheit) "32°" else "0°"
    val intakeMaxLabel = if (settings.useFahrenheit) "+140" else "+60"
    val intakeWarn = if (settings.useFahrenheit) 113f else 45f

    val list = mutableListOf(
        MetricCardSpec(
            label = "Temp. Moteur",
            value = coolantDisplayVal?.toString() ?: "--",
            unit = tempUnit,
            icon = Icons.Rounded.DeviceThermostat,
            accent = coolantAccent,
            progress = coolantC?.let { ((it - 30f) / 95f).coerceIn(0f, 1f) },
            severity = coolantSeverity,
            rawValue = coolantDisplayVal?.toFloat(),
            minValue = coolantMin,
            maxValue = coolantMax,
            gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
            minLabel = coolantMin.roundToInt().toString(),
            midLabel = coolantMidLabel,
            maxLabel = coolantMax.roundToInt().toString(),
            highWarningMin = coolantWarn,
            highDangerMin = coolantDanger,
        ),
        MetricCardSpec(
            label = "Batterie",
            value = voltage?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            unit = "V",
            icon = Icons.Rounded.BatteryChargingFull,
            accent = NeonEmerald,
            progress = voltage?.let { ((it - 10.5f) / 4.5f).coerceIn(0f, 1f) },
            severity = voltageSeverity,
            rawValue = voltage,
            minValue = 10.5f,
            maxValue = 15.5f,
            gaugeMode = MiniGaugeMode.CENTER_ZERO,
            zeroValue = 13.0f,
            negativeAccent = NeonAmber,
            minLabel = "10.5",
            midLabel = "13V",
            maxLabel = "15.5",
            lowDangerMax = 11.6f,
            highDangerMin = 15.1f,
        ),
    )

    if (!hasPidCatalog || "0104" in telemetry.supportedPids || telemetry.engineLoadPercent != null) {
        list.add(
            MetricCardSpec(
                label = "Charge Moteur",
                value = telemetry.engineLoadPercent?.roundToInt()?.toString() ?: "--",
                unit = "%",
                icon = Icons.Rounded.Speed,
                accent = NeonBlue,
                progress = telemetry.engineLoadPercent?.let { it / 100f },
                rawValue = telemetry.engineLoadPercent,
                minValue = 0f,
                maxValue = 100f,
                gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
                minLabel = "0",
                midLabel = "50",
                maxLabel = "100",
                highWarningMin = 85f,
            )
        )
    }

    if (!isLiveConnected || telemetry.throttleSupported || telemetry.throttlePercent != null) {
        list.add(
            MetricCardSpec(
                label = telemetry.throttleLabel,
                value = telemetry.throttlePercent?.roundToInt()?.toString() ?: "--",
                unit = "%",
                icon = Icons.Rounded.Tune,
                accent = NeonCyan,
                progress = telemetry.throttlePercent?.let { it / 100f },
                rawValue = telemetry.throttlePercent,
                minValue = 0f,
                maxValue = 100f,
                gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
                minLabel = "0",
                midLabel = "50",
                maxLabel = "100",
            )
        )
    }

    if (!hasPidCatalog || "010B" in telemetry.supportedPids || telemetry.intakeManifoldKpa != null) {
        list.add(
            MetricCardSpec(
                label = "Turbo / MAP",
                value = boostText,
                unit = "bar",
                icon = Icons.Rounded.Compress,
                accent = NeonViolet,
                progress = telemetry.intakeManifoldKpa?.let { ((it - 25f) / 200f).coerceIn(0f, 1f) },
                rawValue = boostBar,
                minValue = -1.0f,
                maxValue = 1.5f,
                gaugeMode = MiniGaugeMode.CENTER_ZERO,
                zeroValue = 0.0f,
                negativeAccent = NeonCyan,
                minLabel = "-1",
                midLabel = "0",
                maxLabel = "+1.5",
                highWarningMin = 1.1f,
                highDangerMin = 1.35f,
            )
        )
    }

    list.add(
        MetricCardSpec(
            label = fuelLabel,
            value = fuel?.roundToInt()?.toString() ?: "Régler",
            unit = if (fuel != null) "%" else "",
            icon = Icons.Rounded.LocalGasStation,
            accent = NeonAmber,
            progress = fuel?.let { it / 100f },
            severity = fuelSeverity,
            onClick = if (fuel == null || telemetry.fuelLevelIsEstimated) onOpenSettings else null,
            rawValue = fuel,
            minValue = 0f,
            maxValue = 100f,
            gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
            minLabel = "E",
            midLabel = "½",
            maxLabel = "F",
            lowDangerMax = 15f,
        )
    )

    list.add(
        MetricCardSpec(
            label = "Conso Inst.",
            value = consoValue,
            unit = consoUnit,
            icon = Icons.Rounded.WaterDrop,
            accent = NeonEmerald,
            rawValue = consoRaw,
            minValue = 0f,
            maxValue = consoMax,
            gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
            minLabel = "0",
            midLabel = consoMidLabel,
            maxLabel = consoMaxLabel,
            highWarningMin = consoWarn,
            highDangerMin = consoDanger,
        )
    )

    if (!hasPidCatalog || "010F" in telemetry.supportedPids || telemetry.intakeAirTempC != null) {
        list.add(
            MetricCardSpec(
                label = "Air Admission",
                value = intakeDisplayVal?.toString() ?: "--",
                unit = tempUnit,
                icon = Icons.Rounded.Air,
                accent = NeonCyan,
                rawValue = intakeDisplayVal?.toFloat(),
                minValue = intakeMin,
                maxValue = intakeMax,
                gaugeMode = MiniGaugeMode.CENTER_ZERO,
                zeroValue = intakeZero,
                negativeAccent = NeonBlue,
                minLabel = intakeMinLabel,
                midLabel = intakeZeroLabel,
                maxLabel = intakeMaxLabel,
                highWarningMin = intakeWarn,
            )
        )
    }

    telemetry.averageConsumptionL100?.let { avgL100 ->
        list.add(
            MetricCardSpec(
                label = "Conso Moy.",
                value = String.format(Locale.US, "%.1f", avgL100),
                unit = "L/100",
                icon = Icons.Rounded.WaterDrop,
                accent = NeonCyan,
                rawValue = avgL100,
                minValue = 0f,
                maxValue = 20f,
                gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
                minLabel = "0",
                midLabel = "10",
                maxLabel = "20",
                highWarningMin = 12f,
            )
        )
    }

    telemetry.oilTempC?.let { oilC ->
        val oilDisplay = ObdParser.formatTemp(oilC, settings.useFahrenheit)
        val oilMin = if (settings.useFahrenheit) 120f else 50f
        val oilMax = if (settings.useFahrenheit) 300f else 150f
        list.add(
            MetricCardSpec(
                label = "Temp. Huile",
                value = oilDisplay.toString(),
                unit = tempUnit,
                icon = Icons.Rounded.DeviceThermostat,
                accent = if (oilC > 125) NeonCrimson else NeonAmber,
                progress = ((oilC - 40f) / 100f).coerceIn(0f, 1f),
                severity = if (oilC > 125) MetricSeverity.CRITICAL else MetricSeverity.NORMAL,
                rawValue = oilDisplay.toFloat(),
                minValue = oilMin,
                maxValue = oilMax,
                gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
                minLabel = oilMin.roundToInt().toString(),
                midLabel = if (settings.useFahrenheit) "210" else "100",
                maxLabel = oilMax.roundToInt().toString(),
                highWarningMin = if (settings.useFahrenheit) 240f else 115f,
                highDangerMin = if (settings.useFahrenheit) 257f else 125f,
            )
        )
    }

    telemetry.mafGramsPerSec?.let { maf ->
        list.add(
            MetricCardSpec(
                label = "Débit Air",
                value = String.format(Locale.US, "%.1f", maf),
                unit = "g/s",
                icon = Icons.Rounded.Air,
                accent = NeonBlue,
                rawValue = maf,
                minValue = 0f,
                maxValue = 150f,
                gaugeMode = MiniGaugeMode.LEFT_TO_RIGHT,
                minLabel = "0",
                midLabel = "75",
                maxLabel = "150",
            )
        )
    }

    return list
}

private data class Octuple<A, B, C, D, E, F, G, H>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F,
    val seventh: G,
    val eighth: H,
)

private val PreviewTelemetry = ObdTelemetry(
    rpm = 4350,
    speedKmh = 128,
    coolantTempC = 91,
    engineLoadPercent = 64f,
    throttlePercent = 52f,
    intakeAirTempC = 28,
    intakeManifoldKpa = 165,
    fuelLevelPercent = 68f,
    batteryVoltage = 14.2f,
    mafGramsPerSec = 42.6f,
    oilTempC = 98,
    estimatedGear = "4",
    instantConsumptionL100 = 7.4f,
    averageConsumptionL100 = 6.2f,
    protocolName = "ISO 15765-4 CAN",
    pollingHz = 18f,
    tripDistanceKm = 24.7,
    maxSpeedKmh = 152,
    maxRpm = 6400,
    tripElapsedSeconds = 1142,
)

@Preview(name = "Portrait Phone", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun DashboardPortraitPreview() {
    ELM327DashTheme {
        DashboardScreen(
            connectionState = ConnectionState.Connected("OBDII ELM327 v1.5", "ISO 15765-4 CAN"),
            telemetry = PreviewTelemetry,
            settings = DashboardSettings(),
            onOpenBluetoothPicker = {},
            onToggleDemoMode = {},
            onOpenDtcDialog = {},
            onOpenSettings = {},
            onToggleTelemetryStyle = {},
            onResetTrip = {},
        )
    }
}

@Preview(name = "Portrait Mini Gauges", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun DashboardPortraitMiniGaugesPreview() {
    ELM327DashTheme {
        DashboardScreen(
            connectionState = ConnectionState.Connected("OBDII ELM327 v1.5", "ISO 15765-4 CAN"),
            telemetry = PreviewTelemetry.copy(
                intakeManifoldKpa = 68, // -0.33 bar (left of vertical zero!)
                intakeAirTempC = -4,    // -4 °C (left of vertical zero!)
            ),
            settings = DashboardSettings(
                activeVehicleName = "Twingo 2",
                telemetryDisplayStyle = TelemetryDisplayStyle.MINI_GAUGES,
            ),
            onOpenBluetoothPicker = {},
            onToggleDemoMode = {},
            onOpenDtcDialog = {},
            onOpenSettings = {},
            onToggleTelemetryStyle = {},
            onResetTrip = {},
        )
    }
}

@Preview(name = "Landscape Cluster", widthDp = 891, heightDp = 412, showBackground = true)
@Composable
fun DashboardLandscapePreview() {
    ELM327DashTheme {
        DashboardScreen(
            connectionState = ConnectionState.DemoMode,
            telemetry = PreviewTelemetry.copy(rpm = 6750, speedKmh = 176, estimatedGear = "5"),
            settings = DashboardSettings(),
            onOpenBluetoothPicker = {},
            onToggleDemoMode = {},
            onOpenDtcDialog = {},
            onOpenSettings = {},
            onToggleTelemetryStyle = {},
            onResetTrip = {},
        )
    }
}

@Preview(name = "Landscape Mini Gauges", widthDp = 891, heightDp = 412, showBackground = true)
@Composable
fun DashboardLandscapeMiniGaugesPreview() {
    ELM327DashTheme {
        DashboardScreen(
            connectionState = ConnectionState.DemoMode,
            telemetry = PreviewTelemetry.copy(
                rpm = 6750,
                speedKmh = 176,
                estimatedGear = "5",
                intakeManifoldKpa = 188, // +0.87 bar (right of vertical zero!)
            ),
            settings = DashboardSettings(
                telemetryDisplayStyle = TelemetryDisplayStyle.MINI_GAUGES,
            ),
            onOpenBluetoothPicker = {},
            onToggleDemoMode = {},
            onOpenDtcDialog = {},
            onOpenSettings = {},
            onToggleTelemetryStyle = {},
            onResetTrip = {},
        )
    }
}
