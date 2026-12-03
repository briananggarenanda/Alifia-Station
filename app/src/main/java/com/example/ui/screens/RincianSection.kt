package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.FormatUtils
import com.example.ui.components.AlifiaCard
import com.example.ui.theme.LocalAlifiaColors
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.util.PeriodBucket
import com.example.util.PeriodReportCalculator
import com.example.util.ReportPeriod

/**
 * Tab "Rincian" di Buku Kas: rincian keuangan harian / mingguan / bulanan.
 * State (periode terpilih & bucket terpilih) dipegang oleh pemanggil.
 */
fun LazyListScope.rincianSection(
    buckets: List<PeriodBucket>,
    period: ReportPeriod,
    onPeriodChange: (ReportPeriod) -> Unit,
    selectedStartMillis: Long?,
    onSelectBucket: (Long) -> Unit,
    onOpenTransaction: (com.example.data.local.CashTransactionEntity) -> Unit
) {
    // Bucket terpilih; default = periode berjalan (paling baru)
    val selected = buckets.firstOrNull { it.startMillis == selectedStartMillis } ?: buckets.first()

    item {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReportPeriod.values().forEach { p ->
                FilterChip(
                    selected = p == period,
                    onClick = { onPeriodChange(p) },
                    label = { Text(p.label) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rincian_period_${p.name}")
                )
            }
        }
    }

    item { PeriodBarChart(buckets, period, selected.startMillis, onSelectBucket) }

    item { PeriodDetailCard(selected, isCurrent = selected.startMillis == buckets.first().startMillis) }

    item {
        Text(
            text = "Riwayat ${period.label.lowercase()}",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    items(buckets, key = { "bucket_${it.startMillis}" }) { b ->
        PeriodRow(
            bucket = b,
            isSelected = b.startMillis == selected.startMillis,
            onClick = { onSelectBucket(b.startMillis) }
        )
    }

    item {
        Text(
            text = "Transaksi ${selected.label} (${selected.transactions.size})",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 6.dp)
        )
    }

    if (selected.transactions.isEmpty()) {
        item {
            Text(
                text = "Belum ada transaksi di periode ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        items(selected.transactions, key = { "rincian_tx_${it.id}" }) { tx ->
            val extra = LocalAlifiaColors.current
            val sign: String
            val color: Color
            when (tx.type) {
                "EXPENSE" -> { sign = "-"; color = extra.danger }
                "EXCHANGE" -> { sign = "⇄ "; color = MaterialTheme.colorScheme.primary }
                else -> { sign = "+"; color = extra.success }
            }
            AlifiaCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenTransaction(tx) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(
                            text = "${FormatUtils.formatTimeOnly(tx.timestampMillis)} · ${tx.category} · ${tx.paymentMethod}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$sign${FormatUtils.formatRupiah(tx.amount)}",
                        style = MonoNumberSmall,
                        color = color
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodBarChart(
    buckets: List<PeriodBucket>,
    period: ReportPeriod,
    selectedStart: Long,
    onSelect: (Long) -> Unit
) {
    val extra = LocalAlifiaColors.current
    val chronological = buckets.reversed() // kiri = lama, kanan = baru
    val maxValue = chronological.maxOf { maxOf(it.omzet, it.expense) }.coerceAtLeast(1L)
    val chartHeight = 110.dp

    AlifiaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(MaterialTheme.colorScheme.primary, "Omzet")
                LegendDot(extra.danger, "Pengeluaran")
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState(Int.MAX_VALUE)),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chronological.forEach { b ->
                    val isSel = b.startMillis == selectedStart
                    Column(
                        modifier = Modifier
                            .width(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                else Color.Transparent
                            )
                            .clickable { onSelect(b.startMillis) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.height(chartHeight),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Bar(b.omzet, maxValue, chartHeight, MaterialTheme.colorScheme.primary)
                            Bar(b.expense, maxValue, chartHeight, extra.danger)
                        }
                        Text(
                            text = PeriodReportCalculator.shortLabel(period, b.startMillis),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Bar(value: Long, max: Long, fullHeight: androidx.compose.ui.unit.Dp, color: Color) {
    val h = if (value <= 0L) 2.dp else (fullHeight * (value.toFloat() / max.toFloat())).coerceAtLeast(3.dp)
    Box(
        modifier = Modifier
            .width(12.dp)
            .height(h)
            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
            .background(if (value <= 0L) color.copy(alpha = 0.25f) else color)
    )
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .width(10.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PeriodDetailCard(b: PeriodBucket, isCurrent: Boolean) {
    val extra = LocalAlifiaColors.current
    AlifiaCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(b.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isCurrent) "Periode berjalan · ${b.subLabel}" else b.subLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Est. Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        FormatUtils.formatRupiah(b.estimatedProfit),
                        style = MonoNumberMedium,
                        color = if (b.estimatedProfit >= 0) extra.success else extra.danger
                    )
                }
            }

            DetailLine("Omzet", b.omzet, bold = true)
            DetailLine("   Tunai", b.cashIn)
            DetailLine("   QRIS", b.qrisIn)
            DetailLine("Pengeluaran", b.expense, valueColor = extra.danger)
            DetailLine("HPP Kantin", b.cogs)
            DetailLine("Saldo (Omzet - Pengeluaran)", b.netCash, bold = true)

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Asal omzet", style = MaterialTheme.typography.labelMedium)
                    DetailLine("Rental", b.rentalRevenue)
                    DetailLine("Kantin", b.canteenRevenue)
                    DetailLine("Lainnya", b.otherRevenue)
                }
            }

            if (b.exchangeCount > 0) {
                DetailLine(
                    label = "Tukar cash (${b.exchangeCount}x, di luar omzet)",
                    value = b.exchangeTotal,
                    valueColor = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "${b.incomeCount} transaksi pemasukan",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: Long,
    bold: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = FormatUtils.formatRupiah(value),
            style = MonoNumberSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = valueColor
        )
    }
}

@Composable
private fun PeriodRow(bucket: PeriodBucket, isSelected: Boolean, onClick: () -> Unit) {
    val extra = LocalAlifiaColors.current
    AlifiaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rincian_row_${bucket.startMillis}"),
        highlighted = isSelected,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(bucket.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Keluar ${FormatUtils.formatRupiah(bucket.expense)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(FormatUtils.formatRupiah(bucket.omzet), style = MonoNumberSmall)
                Text(
                    text = "Profit ${FormatUtils.formatRupiah(bucket.estimatedProfit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bucket.estimatedProfit >= 0) extra.success else extra.danger
                )
            }
        }
    }
}
