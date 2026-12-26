package com.elm327.dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elm327.dashboard.obd.DashboardSettings
import com.elm327.dashboard.ui.theme.CockpitBackground
import com.elm327.dashboard.ui.theme.CockpitBorder
import com.elm327.dashboard.ui.theme.CockpitSurface
import com.elm327.dashboard.ui.theme.CockpitSurfaceElevated
import com.elm327.dashboard.ui.theme.NeonCyan
import com.elm327.dashboard.ui.theme.TextMuted
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: DashboardSettings,
    onDismiss: () -> Unit,
    onUpdateSettings: ((DashboardSettings) -> DashboardSettings) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                text = "Paramètres du tableau de bord",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            // Units
            SettingsSectionLabel("UNITÉS")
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

            // Tachometer scale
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

            // Speedometer scale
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

            // Behavior switches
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
            fontSize = 13.sp,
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
