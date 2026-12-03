package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.FormatUtils
import com.example.data.local.RentalPricing
import com.example.data.sync.GoogleSheetsSyncClient
import com.example.ui.components.AlifiaCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.LocalAlifiaColors
import com.example.ui.theme.MonoNumberSmall
import com.example.viewmodel.AlifiaUiState

@Composable
fun MenuScreen(
    state: AlifiaUiState,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSaveSyncConfig: (String, String) -> Unit,
    onPushSync: () -> Unit,
    onPullSync: () -> Unit,
    onExportJson: () -> Unit,
    onRequestRestoreJson: () -> Unit,
    onAddStarterData: () -> Unit,
    onSaveRentalRates: (Long, Long) -> Unit,
    updateState: com.example.util.UpdateUiState,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalAlifiaColors.current
    val clipboard = LocalClipboardManager.current

    var syncUrl by remember(state.settings.syncUrl) { mutableStateOf(state.settings.syncUrl) }
    var syncToken by remember(state.settings.syncToken) { mutableStateOf(state.settings.syncToken) }
    var showToken by remember { mutableStateOf(false) }

    var ratePs3OneHour by remember(state.settings.ratePs3) { mutableStateOf(state.settings.ratePs3.toString()) }
    var ratePs3TwoHours by remember(state.settings.ratePs3TwoHours) { mutableStateOf(state.settings.ratePs3TwoHours.toString()) }

    var showAppsScriptDialog by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showPullConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Pengaturan",
                subtitle = "Alifia Station v1.2.0 · ${state.settings.themeStyle.label}"
            )
        }

        item {
            UpdateCard(state = updateState, onCheck = onCheckUpdate, onInstall = onInstallUpdate)
        }

        // 1. Gaya Tampilan (Minimalist UI, Rental Neon, Kasir Biru, Warung Hangat)
        item {
            AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Gaya Tampilan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Minimalist UI (default), Rental Neon, Kasir Biru, atau Warung Hangat",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AppThemeStyle.entries.forEach { style ->
                        val active = state.settings.themeStyle == style
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_option_${style.id}")
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectTheme(style) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                if (active) 1.5.dp else 1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Swatch preview dots
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(style.previewBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(style.previewPrimary)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(style.previewSecondary)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(style.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        style.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (active) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Aktif",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Cadangan & Sync (Google Sheets + Apps Script + JSON)
        item {
            AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Cadangan & Sync", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Revisi ${state.settings.syncRevision}",
                                style = MonoNumberSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Status: ${state.settings.lastSyncStatus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Terakhir sinkron: ${FormatUtils.formatDisplayDateTime(state.settings.lastSyncMillis)}",
                                style = MonoNumberSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Antrean event lokal: ${state.pendingSyncCount} perubahan belum terkirim",
                                style = MonoNumberSmall,
                                color = if (state.pendingSyncCount > 0) extra.warning else extra.success,
                                fontWeight = FontWeight.Bold
                            )
                            if (state.pendingSyncEvents.isNotEmpty()) {
                                val recent = state.pendingSyncEvents.takeLast(3).reversed()
                                recent.forEach { ev ->
                                    Text(
                                        text = "• ${ev.summary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = syncUrl,
                        onValueChange = { syncUrl = it },
                        label = { Text("Alamat Web App Google Apps Script") },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_url_input"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    OutlinedTextField(
                        value = syncToken,
                        onValueChange = { syncToken = it },
                        label = { Text("ALIFIA_TOKEN (Properti Skrip)") },
                        placeholder = { Text("Masukkan kunci privat ALIFIA_TOKEN") },
                        singleLine = true,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Tampilkan token"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_token_input"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    Button(
                        onClick = { onSaveSyncConfig(syncUrl, syncToken) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_save_config_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Pengaturan")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onPushSync,
                            enabled = !state.isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sync_push_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sinkron (Kirim)")
                        }
                        OutlinedButton(
                            onClick = { showPullConfirm = true },
                            enabled = !state.isSyncing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("sync_pull_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ambil Sheets")
                        }
                    }

                    TextButton(
                        onClick = { showAppsScriptDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lihat Template Alifia-Apps-Script.gs")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Cadangan Lokal (JSON)", style = MaterialTheme.typography.titleSmall)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExportJson,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("backup_export_json_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ekspor JSON")
                        }
                        OutlinedButton(
                            onClick = onRequestRestoreJson,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("backup_restore_json_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pulihkan JSON")
                        }
                    }

                    OutlinedButton(
                        onClick = onAddStarterData,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_starter_data_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Dataset, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tambahkan Data Awal (20 Produk & Kas 3 Des)")
                    }
                }
            }
        }

        // 3. Pengaturan Tarif Rental PS3 (1 Jam & Paket 2 Jam)
        item {
            val preview1h = ratePs3OneHour.toLongOrNull() ?: RentalPricing.DEFAULT_RATE_1_HOUR
            val preview2h = ratePs3TwoHours.toLongOrNull() ?: RentalPricing.DEFAULT_RATE_2_HOURS
            val preview3h = RentalPricing.calculateFee(180, preview1h, preview2h)
            val preview4h = RentalPricing.calculateFee(240, preview1h, preview2h)

            AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.SportsEsports, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Tarif Rental PS3", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Berlaku untuk seluruh 6 monitor (TV 01 – TV 06)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = ratePs3OneHour,
                            onValueChange = { ratePs3OneHour = it.filter { c -> c.isDigit() } },
                            label = { Text("1 Jam (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rate_ps3_1h_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = ratePs3TwoHours,
                            onValueChange = { ratePs3TwoHours = it.filter { c -> c.isDigit() } },
                            label = { Text("Paket 2 Jam (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rate_ps3_2h_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Skema otomatis: 1j ${FormatUtils.formatRupiah(preview1h)} · 2j ${FormatUtils.formatRupiah(preview2h)} · 3j ${FormatUtils.formatRupiah(preview3h)} · 4j ${FormatUtils.formatRupiah(preview4h)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            onSaveRentalRates(
                                ratePs3OneHour.toLongOrNull() ?: RentalPricing.DEFAULT_RATE_1_HOUR,
                                ratePs3TwoHours.toLongOrNull() ?: RentalPricing.DEFAULT_RATE_2_HOURS
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_ps3_rates_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Simpan Tarif PS3")
                    }
                }
            }
        }

        // 4. Panduan Penggunaan Alifia Station
        item {
            AlifiaCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showGuideDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Panduan Alifia Station", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Cara pakai kasir, 6 monitor rental, stok fisik, koreksi transaksi, dan Google Sheets sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showPullConfirm) {
        AlertDialog(
            onDismissRequest = { showPullConfirm = false },
            title = { Text("Ambil Cadangan dari Google Sheets?") },
            text = { Text("Data lokal pada perangkat akan diganti dengan salinan terakhir dari spreadsheet Alifia Station.") },
            confirmButton = {
                Button(onClick = {
                    showPullConfirm = false
                    onPullSync()
                }) { Text("Ya, Ambil Data") }
            },
            dismissButton = {
                TextButton(onClick = { showPullConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (showAppsScriptDialog) {
        AlertDialog(
            onDismissRequest = { showAppsScriptDialog = false },
            title = { Text("Alifia-Apps-Script.gs") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = GoogleSheetsSyncClient.APPS_SCRIPT_TEMPLATE,
                        style = MonoNumberSmall
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboard.setText(AnnotatedString(GoogleSheetsSyncClient.APPS_SCRIPT_TEMPLATE))
                    showAppsScriptDialog = false
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Kode")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppsScriptDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text("Panduan Alifia Station v1.2.0") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("1. Beranda (6 Monitor Rental)", style = MaterialTheme.typography.titleSmall)
                    Text("Ketuk TV 01–TV 06 untuk mulai Paket Waktu (countdown) atau Open Billing. Tambahkan waktu, pesanan kasir, pindah monitor, atau Selesai & Bayar (Tunai/QRIS).", style = MaterialTheme.typography.bodySmall)
                    Text("2. Kasir & Add-on", style = MaterialTheme.typography.titleSmall)
                    Text("Pilih produk seperti INDOMIE (+Telur Rp5.000) atau G.DAY MERAH (+Es Rp1.000). Keranjang bisa dibayar langsung atau dimasukkan ke tagihan monitor yang sedang aktif.", style = MaterialTheme.typography.bodySmall)
                    Text("3. Stok Fisik", style = MaterialTheme.typography.titleSmall)
                    Text("20 produk awal dimulai dari stok 0. Ketuk angka stok atau tombol +/- untuk menyesuaikan stok fisik dan pantau margin keuntungan.", style = MaterialTheme.typography.bodySmall)
                    Text("4. Buku Kas & Koreksi Transaksi", style = MaterialTheme.typography.titleSmall)
                    Text("Ketuk transaksi mana pun untuk mengoreksi nominal, metode bayar, atau kategori beserta alasan koreksi. Gunakan tab Arsip Maboek untuk mengimpor arsip JSON.", style = MaterialTheme.typography.bodySmall)
                    Text("5. Sinkronisasi Google Sheets", style = MaterialTheme.typography.titleSmall)
                    Text("Isi URL Web App Apps Script dan ALIFIA_TOKEN dari Properti Skrip project Alifia Station Sync, lalu tekan Simpan Pengaturan → Sinkron (Kirim).", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = { showGuideDialog = false }) { Text("Mengerti") }
            }
        )
    }
}
