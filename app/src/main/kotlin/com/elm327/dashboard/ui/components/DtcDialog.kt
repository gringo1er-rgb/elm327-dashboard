package com.elm327.dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.elm327.dashboard.ui.DtcUiState
import com.elm327.dashboard.ui.theme.CockpitBackground
import com.elm327.dashboard.ui.theme.CockpitBorder
import com.elm327.dashboard.ui.theme.CockpitSurface
import com.elm327.dashboard.ui.theme.CockpitSurfaceElevated
import com.elm327.dashboard.ui.theme.NeonAmber
import com.elm327.dashboard.ui.theme.NeonCrimson
import com.elm327.dashboard.ui.theme.NeonCyan
import com.elm327.dashboard.ui.theme.NeonEmerald
import com.elm327.dashboard.ui.theme.TextPrimary
import com.elm327.dashboard.ui.theme.TextSecondary

@Composable
fun DtcDialog(
    dtcState: DtcUiState,
    isConnectedOrDemo: Boolean,
    onDismiss: () -> Unit,
    onReadDtcs: () -> Unit,
    onClearDtcs: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CockpitSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = NeonAmber,
                )
                Text("Diagnostic OBD (Codes défauts)", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isConnectedOrDemo) {
                    Text(
                        text = "Connectez d'abord votre adaptateur ELM327 Bluetooth (ou activez le mode Démo) pour lire les codes défauts.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                    )
                } else {
                    if (dtcState.isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = NeonCyan,
                                strokeWidth = 2.dp,
                            )
                            Text("Lecture du calculateur moteur…", color = TextPrimary, fontSize = 13.sp)
                        }
                    }

                    dtcState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            color = NeonCrimson,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NeonCrimson.copy(alpha = 0.12f))
                                .padding(10.dp),
                        )
                    }

                    dtcState.statusMessage?.let { status ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (dtcState.codes.isEmpty()) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = NeonEmerald,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(text = status, color = TextSecondary, fontSize = 12.5.sp)
                        }
                    }

                    if (dtcState.codes.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(dtcState.codes, key = { it.code }) { dtc ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(CockpitSurfaceElevated)
                                        .border(1.dp, NeonCrimson.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = dtc.code,
                                        color = NeonCrimson,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                    )
                                    Text(
                                        text = dtc.description,
                                        color = TextPrimary,
                                        fontSize = 12.5.sp,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onReadDtcs,
                            enabled = !dtcState.isLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = CockpitBackground),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Scanner", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                        if (dtcState.codes.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { confirmClear = true },
                                enabled = !dtcState.isLoading,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = NeonCrimson,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Effacer", color = NeonCrimson, fontSize = 12.5.sp)
                            }
                        }
                    }

                    if (confirmClear) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NeonCrimson.copy(alpha = 0.14f))
                                .border(1.dp, NeonCrimson.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Confirmer l'effacement des codes défauts (Mode 04) ? Le voyant moteur sera réinitialisé.",
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { confirmClear = false }) {
                                        Text("Annuler", color = TextSecondary)
                                    }
                                    Button(
                                        onClick = {
                                            confirmClear = false
                                            onClearDtcs()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCrimson),
                                    ) {
                                        Text("Confirmer", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer", color = NeonCyan, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
