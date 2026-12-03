package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CashTransactionEntity
import com.example.data.local.FormatUtils
import com.example.data.local.KasbonEntity
import com.example.ui.components.AlifiaCard
import com.example.ui.components.DonutSegment
import com.example.ui.components.MetricPillCard
import com.example.ui.components.MinimalDonutChart
import com.example.ui.components.MinimalSparklineChart
import com.example.ui.components.PaymentMethodSelector
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAlifiaColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.util.PeriodReportCalculator
import com.example.util.ReportPeriod
import com.example.viewmodel.AlifiaUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BukuKasScreen(
    state: AlifiaUiState,
    onRecordManualTx: (String, String, String, String, String, Long) -> Unit,
    onCorrectTx: (CashTransactionEntity, String, String, String, String, String, Long, String) -> Unit,
    onDeleteTx: (CashTransactionEntity) -> Unit,
    onSettleKasbon: (KasbonEntity, String) -> Unit,
    onDeleteKasbon: (KasbonEntity) -> Unit,
    onTriggerImportArchiveJson: () -> Unit,
    onShareWhatsAppRecap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalAlifiaColors.current
    // 0 = Kas Aktif, 1 = Kasbon, 2 = Insight, 3 = Arsip, 4 = Rincian (harian/mingguan/bulanan)
    var activeTab by remember { mutableIntStateOf(0) }
    var reportPeriod by remember { mutableStateOf(ReportPeriod.HARI) }
    var selectedBucketStart by remember { mutableStateOf<Long?>(null) }
    var filterChip by remember { mutableStateOf("Semua") }
    var archiveSearch by remember { mutableStateOf("") }
    var showAddCashSheet by remember { mutableStateOf(false) }
    var correctingTx by remember { mutableStateOf<CashTransactionEntity?>(null) }

    val filteredTx = remember(state.transactions, filterChip) {
        state.transactions.filter { tx ->
            when (filterChip) {
                "Pemasukan" -> tx.type == "INCOME"
                "Pengeluaran" -> tx.type == "EXPENSE"
                "Tukar Cash" -> tx.type == "EXCHANGE"
                "Tunai" -> tx.paymentMethod == "TUNAI"
                "QRIS" -> tx.paymentMethod == "QRIS"
                "Belum dirinci" -> tx.category.equals("Belum dirinci", ignoreCase = true)
                else -> true
            }
        }
    }

    // Hanya dihitung saat tab Rincian dibuka
    val reportBuckets = remember(state.transactions, reportPeriod, activeTab) {
        if (activeTab == 4) PeriodReportCalculator.build(state.transactions, reportPeriod) else emptyList()
    }

    val filteredArchive = remember(state.archiveEntries, archiveSearch) {
        state.archiveEntries.filter { entry ->
            archiveSearch.isBlank() ||
                entry.description.contains(archiveSearch, ignoreCase = true) ||
                entry.dateLabel.contains(archiveSearch, ignoreCase = true) ||
                entry.category.contains(archiveSearch, ignoreCase = true)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Statistik & Kas",
                    subtitle = "Buku kas aktif, kasbon, analitik omzet, & arsip"
                )
            }

            item {
                val tabs = listOf(
                    "Kas",
                    if (state.summary.unpaidKasbonCount > 0) "Kasbon (${state.summary.unpaidKasbonCount})" else "Kasbon",
                    "Statistik",
                    "Arsip",
                    "Rincian"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            modifier = Modifier.testTag("bukukas_tab_$idx")
                        ) {
                            Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            when (activeTab) {
                0 -> {
                    // KAS AKTIF
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricPillCard(
                                label = "Tunai",
                                amount = state.summary.totalCashIn,
                                accentColor = extra.success,
                                icon = Icons.Rounded.Payments,
                                modifier = Modifier.weight(1f)
                            )
                            MetricPillCard(
                                label = "QRIS",
                                amount = state.summary.totalQrisIn,
                                accentColor = MaterialTheme.colorScheme.primary,
                                icon = Icons.Rounded.QrCode2,
                                modifier = Modifier.weight(1f)
                            )
                            MetricPillCard(
                                label = "Keluar",
                                amount = state.summary.totalExpense,
                                accentColor = extra.danger,
                                icon = Icons.Rounded.ArrowDownward,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Net Profit Strip (Omzet - HPP - Pengeluaran)
                    item {
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Est. Profit Bersih (setelah HPP)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        FormatUtils.formatRupiah(state.summary.estimatedNetProfit),
                                        style = MonoNumberMedium,
                                        color = extra.success
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("HPP Modal Kantin", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(FormatUtils.formatRupiah(state.summary.totalCogs), style = MonoNumberSmall)
                                }
                            }
                        }
                    }

                    // Posisi uang menurut catatan (tunai di laci vs saldo QRIS), termasuk tukar cash
                    item {
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Posisi Uang (menurut catatan)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Tunai di laci", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            FormatUtils.formatRupiah(state.summary.cashDrawerBalance),
                                            style = MonoNumberMedium,
                                            color = if (state.summary.cashDrawerBalance >= 0) extra.success else extra.danger
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Saldo QRIS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(FormatUtils.formatRupiah(state.summary.qrisBalance), style = MonoNumberMedium)
                                    }
                                }
                                if (state.summary.exchangeCount > 0) {
                                    Text(
                                        text = "Tukar cash: ${state.summary.exchangeCount}x · ${FormatUtils.formatRupiah(state.summary.totalExchange)} (bukan omzet)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (state.summary.unitemizedCashIn > 0L || state.summary.unitemizedQrisIn > 0L || state.summary.unitemizedExpense > 0L) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Bagian \"Belum dirinci\" (Ringkasan 3 Des 2026)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Tunai ${FormatUtils.formatRupiah(state.summary.unitemizedCashIn)} · QRIS ${FormatUtils.formatRupiah(state.summary.unitemizedQrisIn)} · Pengeluaran ${FormatUtils.formatRupiah(state.summary.unitemizedExpense)}",
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Semua", "Pemasukan", "Pengeluaran", "Tukar Cash", "Tunai", "QRIS", "Belum dirinci").forEach { chip ->
                                FilterChip(
                                    selected = filterChip == chip,
                                    onClick = { filterChip = chip },
                                    label = { Text(chip) }
                                )
                            }
                        }
                    }

                    items(filteredTx, key = { it.id }) { tx ->
                        val isExpense = tx.type == "EXPENSE"
                        val isExchange = tx.type == "EXCHANGE"
                        val amountColor = when {
                            isExchange -> MaterialTheme.colorScheme.primary
                            isExpense -> extra.danger
                            else -> extra.success
                        }

                        AlifiaCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_card_${tx.id}"),
                            onClick = { correctingTx = tx }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${tx.dateLabel} · ${FormatUtils.formatTimeOnly(tx.timestampMillis)}",
                                            style = MonoNumberSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${if (isExchange) "⇄ " else if (isExpense) "-" else "+"}${FormatUtils.formatRupiah(tx.amount)}",
                                        style = MonoNumberMedium,
                                        color = amountColor
                                    )
                                }

                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = tx.paymentMethod,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    ) {
                                        Text(
                                            text = tx.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (tx.costAmount > 0L) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = extra.success.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "HPP ${FormatUtils.formatRupiah(tx.costAmount)}",
                                                style = MonoNumberSmall,
                                                color = extra.success,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (tx.isCorrected) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = extra.warning.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = "Dikoreksi",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extra.warning,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // KASBON (PIUTANG PELANGGAN)
                    item {
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Total Kasbon Belum Lunas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        FormatUtils.formatRupiah(state.summary.unpaidKasbonTotal),
                                        style = MonoNumberLarge,
                                        color = if (state.summary.unpaidKasbonTotal > 0L) extra.warning else extra.success
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = extra.warning.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${state.summary.unpaidKasbonCount} Aktif",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extra.warning,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (state.kasbonEntries.isEmpty()) {
                        item {
                            AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text("Belum ada catatan kasbon", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Saat checkout Monitor atau Kasir, pilih metode \"Kasbon\" untuk mencatat piutang pelanggan.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.kasbonEntries, key = { it.id }) { kb ->
                            AlifiaCard(
                                modifier = Modifier.fillMaxWidth(),
                                highlighted = !kb.isSettled,
                                accentColor = extra.warning
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(kb.customerName, style = MaterialTheme.typography.titleMedium)
                                            Text(kb.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (kb.note.isNotBlank()) {
                                                Text(kb.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(
                                                FormatUtils.formatDisplayDateTime(kb.createdAtMillis),
                                                style = MonoNumberSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                FormatUtils.formatRupiah(kb.amount),
                                                style = MonoNumberMedium,
                                                color = if (kb.isSettled) extra.success else extra.warning
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = if (kb.isSettled) extra.success.copy(alpha = 0.16f) else extra.warning.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = if (kb.isSettled) "Lunas (${kb.settledMethod})" else "Belum Lunas",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (kb.isSettled) extra.success else extra.warning,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (!kb.isSettled) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            FilledTonalButton(
                                                onClick = { onSettleKasbon(kb, "TUNAI") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("kasbon_settle_tunai_${kb.id}")
                                            ) {
                                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Lunasi Tunai")
                                            }
                                            OutlinedButton(
                                                onClick = { onSettleKasbon(kb, "QRIS") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("kasbon_settle_qris_${kb.id}")
                                            ) {
                                                Text("Lunasi QRIS")
                                            }
                                        }
                                    } else {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { onDeleteKasbon(kb) },
                                                colors = ButtonDefaults.textButtonColors(contentColor = extra.danger)
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Hapus Riwayat")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // INSIGHT OWNER + SHARE WHATSAPP REKAP
                    item {
                        Button(
                            onClick = onShareWhatsAppRecap,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("insight_share_wa_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kirim Rekap Harian ke WhatsApp (1 Klik)")
                        }
                    }

                    // Minimalist Donut Chart Card (matching Statistics phone #3)
                    item {
                        val rental = state.summary.rentalRevenue
                        val canteen = state.summary.canteenRevenue
                        val other = state.summary.otherRevenue
                        val totalAll = (rental + canteen + other).coerceAtLeast(1L)
                        val rentalPct = ((rental * 100) / totalAll).toInt()
                        val canteenPct = ((canteen * 100) / totalAll).toInt()
                        val otherPct = if (rental + canteen + other == 0L) 0 else (100 - rentalPct - canteenPct).coerceAtLeast(0)

                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text("Distribusi Omzet", style = MaterialTheme.typography.titleMedium)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                            Column {
                                                Text("Rental — $rentalPct%", style = MaterialTheme.typography.labelMedium)
                                                Text(FormatUtils.formatRupiah(rental), style = MonoNumberSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(MaterialTheme.colorScheme.tertiary)
                                            )
                                            Column {
                                                Text("Kantin — $canteenPct%", style = MaterialTheme.typography.labelMedium)
                                                Text(FormatUtils.formatRupiah(canteen), style = MonoNumberSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(extra.chartTrack)
                                            )
                                            Column {
                                                Text("Lainnya — $otherPct%", style = MaterialTheme.typography.labelMedium)
                                                Text(FormatUtils.formatRupiah(other), style = MonoNumberSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }

                                    MinimalDonutChart(
                                        segments = listOf(
                                            DonutSegment("Rental", rental.toFloat(), MaterialTheme.colorScheme.primary),
                                            DonutSegment("Kantin", canteen.toFloat(), MaterialTheme.colorScheme.tertiary),
                                            DonutSegment("Lainnya", other.toFloat(), extra.chartTrack)
                                        ),
                                        ringThickness = 18.dp,
                                        modifier = Modifier.size(104.dp)
                                    )
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("HPP Modal Kantin", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(FormatUtils.formatRupiah(state.summary.totalCogs), style = MonoNumberSmall)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Pengeluaran", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(FormatUtils.formatRupiah(state.summary.totalExpense), style = MonoNumberSmall, color = extra.danger)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Estimasi Profit Bersih", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        FormatUtils.formatRupiah(state.summary.estimatedNetProfit),
                                        style = MonoNumberMedium,
                                        color = extra.success
                                    )
                                }
                            }
                        }
                    }

                    // Minimalist Peak-Hour Trend Line Card (matching bottom chart in Statistics phone #3)
                    item {
                        val peakValues = state.insights.peakHours.map { it.revenue.toFloat() }
                        val hasPeakData = peakValues.any { it > 0f }
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Column {
                                        Text("Tren Jam Ramai", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(FormatUtils.formatRupiah(state.summary.totalIncome), style = MonoNumberLarge)
                                    }
                                    Text(
                                        text = "${state.transactions.count { it.type == "INCOME" }} transaksi",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                MinimalSparklineChart(
                                    values = if (hasPeakData) peakValues else listOf(10f, 35f, 28f, 68f, 52f),
                                    lineColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(74.dp)
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    listOf("Pagi", "Siang", "Sore", "Malam", "Larut").forEach { lbl ->
                                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // TV Paling Cuan Leaderboard
                    item {
                        val maxTvRev = state.insights.topMonitors.maxOfOrNull { it.totalRevenue }?.coerceAtLeast(1L) ?: 1L
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Tv, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text("Performa 6 Monitor", style = MaterialTheme.typography.titleMedium)
                                }
                                state.insights.topMonitors.forEach { mon ->
                                    val fraction = (mon.totalRevenue.toFloat() / maxTvRev.toFloat()).coerceIn(0.04f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${mon.name} (${mon.consoleType}) · ${mon.totalSessions} sesi", style = MaterialTheme.typography.bodySmall)
                                            Text(FormatUtils.formatRupiah(mon.totalRevenue), style = MonoNumberSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(if (mon.totalRevenue > 0L) fraction else 0f)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Produk Kantin Terlaris
                    item {
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text("Menu Kantin Terlaris", style = MaterialTheme.typography.titleMedium)
                                }
                                if (state.insights.topProducts.isEmpty()) {
                                    Text(
                                        "Belum ada penjualan kantin tercatat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    state.insights.topProducts.forEachIndexed { idx, prod ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("${idx + 1}. ${prod.name}", style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                "${prod.totalSoldQty}x terjual",
                                                style = MonoNumberSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    rincianSection(
                        buckets = reportBuckets,
                        period = reportPeriod,
                        onPeriodChange = {
                            reportPeriod = it
                            selectedBucketStart = null
                        },
                        selectedStartMillis = selectedBucketStart,
                        onSelectBucket = { selectedBucketStart = it },
                        onOpenTransaction = { correctingTx = it }
                    )
                }

                else -> {
                    // ARSIP MABOEK v1.3
                    item {
                        AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Arsip Buku Kas Maboek v1.3", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Cocokkan & impor berkas arsip JSON (308 entri Maboek v1.3 / Pemasukan ps.xlsx) atau tarik dari Google Sheets.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val archCash = state.archiveEntries.sumOf { it.cashIn }
                                val archQris = state.archiveEntries.sumOf { it.qrisIn }
                                val archExp = state.archiveEntries.sumOf { it.expenseOut }
                                if (state.archiveEntries.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Text(
                                        text = "${state.archiveEntries.size} entri · Tunai ${FormatUtils.formatRupiah(archCash)} · QRIS ${FormatUtils.formatRupiah(archQris)} · Keluar ${FormatUtils.formatRupiah(archExp)}",
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onTriggerImportArchiveJson,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Impor Arsip JSON (Maboek v1.3)")
                                }
                            }
                        }
                    }

                    if (state.archiveEntries.isNotEmpty()) {
                        item {
                            OutlinedTextField(
                                value = archiveSearch,
                                onValueChange = { archiveSearch = it },
                                placeholder = { Text("Cari tanggal atau keterangan arsip...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        items(filteredArchive, key = { it.id }) { arch ->
                            AlifiaCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(arch.dateLabel, style = MonoNumberSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(arch.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(arch.description.ifBlank { arch.source }, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Tunai ${FormatUtils.formatRupiah(arch.cashIn)} · QRIS ${FormatUtils.formatRupiah(arch.qrisIn)} · Keluar ${FormatUtils.formatRupiah(arch.expenseOut)}",
                                        style = MonoNumberSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            FloatingActionButton(
                onClick = { showAddCashSheet = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("bukukas_add_tx_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Catat transaksi kas")
            }
        }
    }

    if (showAddCashSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddCashSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ManualCashEntrySheet(
                cashDrawerBalance = state.summary.cashDrawerBalance,
                onSave = { type, method, cat, title, note, amount ->
                    onRecordManualTx(type, method, cat, title, note, amount)
                    showAddCashSheet = false
                }
            )
        }
    }

    if (correctingTx != null) {
        val tx = correctingTx!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { correctingTx = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            TransactionCorrectionSheet(
                tx = tx,
                onSaveCorrection = { type, method, cat, title, note, amount, reason ->
                    onCorrectTx(tx, type, method, cat, title, note, amount, reason)
                    correctingTx = null
                },
                onDelete = {
                    onDeleteTx(tx)
                    correctingTx = null
                }
            )
        }
    }
}

@Composable
private fun ManualCashEntrySheet(
    cashDrawerBalance: Long,
    onSave: (String, String, String, String, String, Long) -> Unit
) {
    var type by remember { mutableStateOf("INCOME") }
    var paymentMethod by remember { mutableStateOf("TUNAI") }
    var category by remember { mutableStateOf("Operasional") }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Catat Transaksi Kas", style = MaterialTheme.typography.headlineSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(
                selected = type == "INCOME",
                onClick = { type = "INCOME" },
                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Pemasukan") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = type == "EXPENSE",
                onClick = { type = "EXPENSE" },
                leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Pengeluaran") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = type == "EXCHANGE",
                onClick = { type = "EXCHANGE" },
                label = { Text("Tukar Cash") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bukukas_type_exchange")
            )
        }

        if (type == "EXCHANGE") {
            Text(
                text = "Customer transfer (QRIS) ke kita, lalu ambil uang tunai dari laci. Tidak dihitung sebagai omzet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            PaymentMethodSelector(selected = paymentMethod, onSelect = { paymentMethod = it })

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Rental", "Kasir", "Operasional", "Belum dirinci").forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
            label = { Text(if (type == "EXCHANGE") "Nominal yang ditukar (Rp)" else "Nominal (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (type == "EXCHANGE") "Nama customer (opsional)" else "Keterangan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Catatan Tambahan (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        val amount = amountText.toLongOrNull() ?: 0L
        if (type == "EXCHANGE" && amount > cashDrawerBalance) {
            Text(
                text = "Perhatian: tunai tercatat di laci hanya ${FormatUtils.formatRupiah(cashDrawerBalance)}. Pastikan uang tunainya memang cukup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Button(
            onClick = {
                val finalTitle = if (type == "EXCHANGE") {
                    if (title.isBlank()) "Tukar Cash" else "Tukar Cash - ${title.trim()}"
                } else title
                onSave(type, paymentMethod, category, finalTitle, note, amount)
            },
            enabled = amount > 0L,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Simpan ke Buku Kas")
        }
        Spacer(modifier = Modifier.height(18.dp))
    }
}

@Composable
private fun TransactionCorrectionSheet(
    tx: CashTransactionEntity,
    onSaveCorrection: (String, String, String, String, String, Long, String) -> Unit,
    onDelete: () -> Unit
) {
    val extra = LocalAlifiaColors.current
    var type by remember { mutableStateOf(tx.type) }
    var paymentMethod by remember { mutableStateOf(tx.paymentMethod) }
    var category by remember { mutableStateOf(tx.category) }
    var title by remember { mutableStateOf(tx.title) }
    var note by remember { mutableStateOf(tx.note) }
    var amountText by remember { mutableStateOf(tx.amount.toString()) }
    var reason by remember { mutableStateOf(tx.correctionReason) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isExchange = tx.type == "EXCHANGE"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Koreksi Transaksi", style = MaterialTheme.typography.headlineSmall)
        }

        if (isExchange) {
            Text(
                text = "Tukar cash: QRIS masuk, tunai keluar. Tipe dan metode tidak bisa diubah, cukup koreksi nominal atau keterangan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = type == "INCOME",
                    onClick = { type = "INCOME" },
                    label = { Text("Pemasukan") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = type == "EXPENSE",
                    onClick = { type = "EXPENSE" },
                    label = { Text("Pengeluaran") },
                    modifier = Modifier.weight(1f)
                )
            }

            PaymentMethodSelector(selected = paymentMethod, onSelect = { paymentMethod = it })

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Rental", "Kasir", "Rental + Kasir", "Pelunasan Kasbon", "Operasional", "Belum dirinci").forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
            label = { Text("Nominal Koreksi (Rp)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Keterangan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Catatan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Alasan Koreksi (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        Button(
            onClick = {
                onSaveCorrection(
                    type,
                    paymentMethod,
                    category,
                    title,
                    note,
                    amountText.toLongOrNull() ?: tx.amount,
                    reason
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Simpan Koreksi")
        }

        TextButton(
            onClick = { showDeleteConfirm = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(contentColor = extra.danger)
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Hapus Transaksi")
        }

        Spacer(modifier = Modifier.height(18.dp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Transaksi?") },
            text = { Text("Catatan \"${tx.title}\" sebesar ${FormatUtils.formatRupiah(tx.amount)} akan dihapus permanen dari buku kas lokal.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("Hapus", color = extra.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }
}
