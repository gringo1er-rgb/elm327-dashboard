package com.elm327.dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elm327.dashboard.obd.DashboardSettings
import com.elm327.dashboard.obd.FuelType
import com.elm327.dashboard.obd.ObdTelemetry
import com.elm327.dashboard.obd.TelemetryDisplayStyle
import com.elm327.dashboard.obd.VehicleProfile
import com.elm327.dashboard.ui.theme.CockpitBackground
import com.elm327.dashboard.ui.theme.CockpitBorder
import com.elm327.dashboard.ui.theme.CockpitSurface
import com.elm327.dashboard.ui.theme.CockpitSurfaceElevated
import com.elm327.dashboard.ui.theme.NeonAmber
import com.elm327.dashboard.ui.theme.NeonCrimson
import com.elm327.dashboard.ui.theme.NeonCyan
import com.elm327.dashboard.ui.theme.NeonEmerald
import com.elm327.dashboard.ui.theme.TextMuted
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: DashboardSettings,
    vehicles: List<VehicleProfile>,
    telemetry: ObdTelemetry,
    onDismiss: () -> Unit,
    onUpdateSettings: ((DashboardSettings) -> DashboardSettings) -> Unit,
    onSelectVehicle: (String) -> Unit,
    onCreateVehicle: () -> Unit,
    onRenameActiveVehicle: (String) -> Unit,
    onDeleteVehicle: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameDraft by remember(settings.activeVehicleId, settings.activeVehicleName) {
        mutableStateOf(settings.activeVehicleName)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CockpitSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Paramètres & Véhicules",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            // Multi-vehicle offline VIN profiles
            SettingsSectionLabel("MES VÉHICULES (DÉTECTION VIN HORS-LIGNE)")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                vehicles.forEach { vehicle ->
                    val isSelected = vehicle.id == settings.activeVehicleId
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) NeonCyan else CockpitSurfaceElevated)
                            .border(
                                1.dp,
                                if (isSelected) NeonCyan else CockpitBorder,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { onSelectVehicle(vehicle.id) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = if (isSelected) CockpitBackground else TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = vehicle.name,
                            color = if (isSelected) CockpitBackground else TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(CockpitSurfaceElevated)
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onCreateVehicle)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Ajouter un véhicule",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Ajouter",
                        color = NeonCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Active vehicle details & rename
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CockpitSurfaceElevated)
                    .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { value ->
                            nameDraft = value
                            if (value.isNotBlank()) {
                                onRenameActiveVehicle(value)
                            }
                        },
                        label = { Text("Nom du véhicule", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = CockpitBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = NeonCyan,
                            unfocusedLabelColor = TextMuted,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (vehicles.size > 1) {
                        IconButton(onClick = { onDeleteVehicle(settings.activeVehicleId) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Supprimer ce profil",
                                tint = NeonCrimson,
                            )
                        }
                    }
                }

                val vinLine = when {
                    settings.activeVehicleVin != null && settings.activeVehicleManufacturer != null ->
                        "VIN : ${settings.activeVehicleVin} · ${settings.activeVehicleManufacturer}"
                    settings.activeVehicleVin != null ->
                        "VIN : ${settings.activeVehicleVin}"
                    else ->
                        "VIN non associé — sera détecté automatiquement à la connexion (0902)."
                }
                Text(
                    text = vinLine,
                    color = if (settings.activeVehicleVin != null) NeonEmerald else TextMuted,
                    fontSize = 11.5.sp,
                )

                // Live detected sensors summary when connected
                if (telemetry.supportedPids.isNotEmpty() || telemetry.consumptionSource.isNotBlank()) {
                    val throttleInfo = telemetry.activeThrottlePid ?: "Non supporté"
                    val consoInfo = telemetry.consumptionSource.ifBlank { "--" }
                    Text(
                        text = "Capteurs : ${telemetry.supportedPids.size} PIDs · Papillon $throttleInfo · Conso $consoInfo",
                        color = TextSecondary,
                        fontSize = 11.sp,
                    )
                }
            }

            // Engine profile for active vehicle (Speed-Density consumption)
            SettingsSectionLabel("MOTORISATION DE « ${settings.activeVehicleName.uppercase()} »")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FuelType.entries.forEach { fuel ->
                    SelectableChip(
                        label = fuel.label,
                        selected = settings.fuelType == fuel,
                        onClick = { onUpdateSettings { it.copy(fuelType = fuel) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(1.0f, 1.2f, 1.5f, 1.6f, 2.0f, 3.0f).forEach { liters ->
                    SelectableChip(
                        label = String.format(Locale.US, "%.1fL", liters),
                        selected = abs(settings.engineDisplacementLiters - liters) < 0.05f,
                        onClick = { onUpdateSettings { it.copy(engineDisplacementLiters = liters) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Virtual Fuel Tank for active vehicle
            SettingsSectionLabel("JAUGE CARBURANT VIRTUELLE (SANS PID 012F)")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CockpitSurfaceElevated)
                    .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val currentVirt = settings.virtualFuelRemainingLiters
                val statusText = if (currentVirt != null && settings.tankCapacityLiters > 0f) {
                    val pct = ((currentVirt / settings.tankCapacityLiters) * 100f).roundToInt().coerceIn(0, 100)
                    String.format(Locale.US, "Estimé : %d %% (%.1f / %.0f L)", pct, currentVirt, settings.tankCapacityLiters)
                } else {
                    "Indépendant par véhicule : indiquez votre plein si le calculateur ne transmet pas le PID 012F (ex. Renault / Nissan)."
                }
                Text(
                    text = statusText,
                    color = if (currentVirt != null) NeonEmerald else TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(40f, 45f, 50f, 60f).forEach { cap ->
                        SelectableChip(
                            label = "${cap.toInt()} L",
                            selected = abs(settings.tankCapacityLiters - cap) < 2.5f,
                            onClick = {
                                onUpdateSettings { prev ->
                                    val newRem = prev.virtualFuelRemainingLiters?.coerceAtMost(cap)
                                    prev.copy(tankCapacityLiters = cap, virtualFuelRemainingLiters = newRem)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "25 %" to 0.25f,
                        "50 %" to 0.50f,
                        "75 %" to 0.75f,
                        "Plein" to 1.00f,
                    ).forEach { (label, frac) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (frac >= 0.99f) NeonAmber else CockpitSurface)
                                .border(
                                    1.dp,
                                    if (frac >= 0.99f) NeonAmber else CockpitBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable {
                                    onUpdateSettings { prev ->
                                        prev.copy(virtualFuelRemainingLiters = prev.tankCapacityLiters * frac)
                                    }
                                }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (frac >= 0.99f) CockpitBackground else TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (currentVirt != null) {
                    TextButton(
                        onClick = { onUpdateSettings { it.copy(virtualFuelRemainingLiters = null) } },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text("Désactiver la jauge virtuelle", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }

            // Tachometer scale (per vehicle)
            SettingsSectionLabel("ÉCHELLE COMPTE-TOURS (TR/MIN)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    6000 to 4500,
                    7000 to 5800,
                    8000 to 6500,
                    9000 to 7500,
                ).forEach { (maxRpm, defaultRedline) ->
                    SelectableChip(
                        label = "${maxRpm / 1000}k",
                        selected = settings.maxRpm == maxRpm,
                        onClick = {
                            onUpdateSettings {
                                it.copy(maxRpm = maxRpm, redlineRpm = defaultRedline)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Speedometer scale (per vehicle)
            SettingsSectionLabel("ÉCHELLE VITESSE MAX (KM/H)")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(200, 240, 260, 300).forEach { maxSpeed ->
                    SelectableChip(
                        label = "$maxSpeed",
                        selected = settings.maxSpeedKmh == maxSpeed,
                        onClick = { onUpdateSettings { it.copy(maxSpeedKmh = maxSpeed) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Telemetry display mode (Cards vs Mini Analog Gauges)
            SettingsSectionLabel("AFFICHAGE DES VALEURS SECONDAIRES")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectableChip(
                    label = "Cartes numériques",
                    selected = settings.telemetryDisplayStyle == TelemetryDisplayStyle.CARDS,
                    onClick = {
                        onUpdateSettings { it.copy(telemetryDisplayStyle = TelemetryDisplayStyle.CARDS) }
                    },
                    modifier = Modifier.weight(1f),
                )
                SelectableChip(
                    label = "Petits compteurs",
                    selected = settings.telemetryDisplayStyle == TelemetryDisplayStyle.MINI_GAUGES,
                    onClick = {
                        onUpdateSettings { it.copy(telemetryDisplayStyle = TelemetryDisplayStyle.MINI_GAUGES) }
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // Global Units
            SettingsSectionLabel("UNITÉS GLOBALES")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectableChip(
                    label = "km/h",
                    selected = !settings.useMph,
                    onClick = { onUpdateSettings { it.copy(useMph = false) } },
                    modifier = Modifier.weight(1f),
                )
                SelectableChip(
                    label = "mph",
                    selected = settings.useMph,
                    onClick = { onUpdateSettings { it.copy(useMph = true) } },
                    modifier = Modifier.weight(1f),
                )
                SelectableChip(
                    label = "°C",
                    selected = !settings.useFahrenheit,
                    onClick = { onUpdateSettings { it.copy(useFahrenheit = false) } },
                    modifier = Modifier.weight(1f),
                )
                SelectableChip(
                    label = "°F",
                    selected = settings.useFahrenheit,
                    onClick = { onUpdateSettings { it.copy(useFahrenheit = true) } },
                    modifier = Modifier.weight(1f),
                )
            }

            // Global Behavior switches
            SettingsSectionLabel("CONDUITE & CONNEXION")
            SettingsSwitchRow(
                title = "Garder l'écran allumé",
                subtitle = "Empêche la mise en veille pendant la conduite",
                checked = settings.keepScreenOn,
                onCheckedChange = { enabled -> onUpdateSettings { it.copy(keepScreenOn = enabled) } },
            )
            SettingsSwitchRow(
                title = "Reconnexion automatique",
                subtitle = settings.lastDeviceName?.let { "Dernier boîtier : $it" }
                    ?: "Reconnecter le dernier ELM327 au démarrage",
                checked = settings.autoReconnect,
                onCheckedChange = { enabled -> onUpdateSettings { it.copy(autoReconnect = enabled) } },
            )
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp,
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) NeonCyan else CockpitSurfaceElevated)
            .border(1.dp, if (selected) NeonCyan else CockpitBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) CockpitBackground else TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CockpitSurfaceElevated)
            .border(1.dp, CockpitBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
        ) {
            Text(text = title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = TextSecondary, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CockpitBackground,
                checkedTrackColor = NeonCyan,
            ),
        )
    }
}
