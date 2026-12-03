package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.components.AlifiaCard
import com.example.util.AppUpdater
import com.example.util.UpdateUiState

@Composable
fun UpdateCard(
    state: UpdateUiState,
    onCheck: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val installedName = AppUpdater.installedVersionName(context)
    AlifiaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pembaruan Aplikasi", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Versi terpasang: $installedName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (state) {
                is UpdateUiState.Checking -> Text("Mengecek versi terbaru...", style = MaterialTheme.typography.bodySmall)
                is UpdateUiState.UpToDate -> Text("Sudah versi terbaru.", style = MaterialTheme.typography.bodySmall)
                is UpdateUiState.Error -> Text(
                    state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                is UpdateUiState.Available -> {
                    Text(
                        "Versi ${state.info.versionName} tersedia" +
                            if (state.info.notes.isNotBlank()) ": ${state.info.notes}" else ".",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = onInstall, modifier = Modifier.fillMaxWidth()) { Text("Update Sekarang") }
                }
                is UpdateUiState.Downloading -> {
                    Text("Mengunduh ${state.percent}%", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { state.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                UpdateUiState.Idle -> Unit
            }

            if (state !is UpdateUiState.Available && state !is UpdateUiState.Downloading) {
                OutlinedButton(
                    onClick = onCheck,
                    enabled = state !is UpdateUiState.Checking,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Cek Update") }
            }
        }
    }
}

/** Dialog yang muncul otomatis saat ada versi baru. */
@Composable
fun UpdateAvailableDialog(
    state: UpdateUiState,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val info = when (state) {
        is UpdateUiState.Available -> state.info
        is UpdateUiState.Downloading -> state.info
        else -> return
    }
    val downloading = state is UpdateUiState.Downloading
    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = { Text("Versi baru ${info.versionName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (info.notes.isNotBlank()) Text(info.notes)
                Text(
                    "Data kamu tetap aman. Setelah diunduh, tekan \"Pasang\" di layar yang muncul.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state is UpdateUiState.Downloading) {
                    Text("Mengunduh ${state.percent}%", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { state.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onInstall, enabled = !downloading) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !downloading) { Text("Nanti") }
        }
    )
}
