package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.FormatUtils
import com.example.ui.theme.LocalAlifiaColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall

@Composable
fun AlifiaCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val extra = LocalAlifiaColors.current
    val borderColor = when {
        highlighted -> accentColor.copy(alpha = if (extra.isMinimal) 0.55f else 0.85f)
        else -> extra.cardBorder.copy(alpha = if (extra.isMinimal) 0.85f else 0.7f)
    }
    val containerColor = if (highlighted && extra.isNeon) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        shadowElevation = if (extra.isMinimal) 1.dp else 0.dp,
        tonalElevation = if (extra.isMinimal) 0.dp else if (highlighted) 3.dp else 1.dp,
        border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, borderColor),
        content = content
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun MetricPillCard(
    label: String,
    amount: Long,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    AlifiaCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = FormatUtils.formatRupiah(amount),
                style = MonoNumberMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean minimalist sparkline chart inspired by the Dashboard / Statistics reference UI.
 */
@Composable
fun MinimalSparklineChart(
    values: List<Float>,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val safeValues = if (values.size >= 2) values else listOf(0.25f, 0.45f, 0.38f, 0.72f, 0.65f, 0.92f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val maxVal = (safeValues.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val minVal = (safeValues.minOrNull() ?: 0f).coerceAtMost(0f)
        val range = (maxVal - minVal).coerceAtLeast(1f)
        val padY = h * 0.14f
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val stepX = w / (safeValues.size - 1).coerceAtLeast(1)

        val points = safeValues.mapIndexed { idx, v ->
            val norm = (v - minVal) / range
            Offset(
                x = idx * stepX,
                y = (h - padY) - (norm * usableH)
            )
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.16f), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

data class DonutSegment(
    val label: String,
    val value: Float,
    val color: Color
)

/**
 * Clean minimalist donut ring chart inspired by the Statistics reference screen.
 */
@Composable
fun MinimalDonutChart(
    segments: List<DonutSegment>,
    ringThickness: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val trackColor = LocalAlifiaColors.current.chartTrack
    val total = segments.sumOf { it.value.toDouble() }.toFloat()

    Canvas(modifier = modifier) {
        val strokePx = ringThickness.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(
            width = (size.width - strokePx).coerceAtLeast(1f),
            height = (size.height - strokePx).coerceAtLeast(1f)
        )
        val topLeft = Offset(inset, inset)

        // Clean background ring
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx)
        )

        if (total > 0f) {
            var startAngle = -90f
            segments.filter { it.value > 0f }.forEach { seg ->
                val sweep = (seg.value / total) * 360f
                drawArc(
                    color = seg.color,
                    startAngle = startAngle,
                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                startAngle += sweep
            }
        }
    }
}

@Composable
fun MinimalBalanceCard(
    netBalance: Long,
    cashIn: Long,
    qrisIn: Long,
    expenseOut: Long,
    sparklinePoints: List<Float>,
    activeMonitors: Int,
    totalMonitors: Int,
    pendingSyncCount: Int,
    modifier: Modifier = Modifier
) {
    val extra = LocalAlifiaColors.current
    AlifiaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Saldo Kas Bersih",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatRupiah(netBalance),
                        style = MonoNumberLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (activeMonitors > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (activeMonitors > 0) extra.success else MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                            Text(
                                text = "$activeMonitors/$totalMonitors Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeMonitors > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (pendingSyncCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CloudQueue,
                                contentDescription = null,
                                tint = extra.warning,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "$pendingSyncCount antrean sync",
                                style = MaterialTheme.typography.labelSmall,
                                color = extra.warning
                            )
                        }
                    }
                }
            }

            MinimalSparklineChart(
                values = sparklinePoints,
                lineColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniStatColumn("Tunai", FormatUtils.formatRupiah(cashIn), extra.success)
                MiniStatColumn("QRIS", FormatUtils.formatRupiah(qrisIn), MaterialTheme.colorScheme.primary)
                MiniStatColumn("Keluar", FormatUtils.formatRupiah(expenseOut), extra.danger, Alignment.End)
            }
        }
    }
}

@Composable
private fun MiniStatColumn(
    label: String,
    value: String,
    dotColor: Color,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MonoNumberSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun PaymentMethodSelector(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val options = listOf(
            "TUNAI" to Icons.Rounded.Payments,
            "QRIS" to Icons.Rounded.QrCode2
        )
        options.forEach { (method, icon) ->
            PaymentMethodTile(
                label = if (method == "TUNAI") "Tunai" else "QRIS",
                icon = icon,
                active = selected == method,
                onClick = { onSelect(method) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("payment_method_${method.lowercase()}")
            )
        }
    }
}

@Composable
fun CheckoutPaymentSelector(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentMethodTile(
                label = "Tunai",
                icon = Icons.Rounded.Payments,
                active = selected == "TUNAI",
                onClick = { onSelect("TUNAI") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("checkout_pay_tunai")
            )
            PaymentMethodTile(
                label = "QRIS",
                icon = Icons.Rounded.QrCode2,
                active = selected == "QRIS",
                onClick = { onSelect("QRIS") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("checkout_pay_qris")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentMethodTile(
                label = "Split Tunai+QRIS",
                icon = Icons.AutoMirrored.Rounded.CallSplit,
                active = selected == "SPLIT",
                onClick = { onSelect("SPLIT") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("checkout_pay_split")
            )
            PaymentMethodTile(
                label = "Kasbon",
                icon = Icons.Rounded.AccountBalanceWallet,
                active = selected == "KASBON",
                onClick = { onSelect("KASBON") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("checkout_pay_kasbon")
            )
        }
    }
}

@Composable
private fun PaymentMethodTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickNominalRow(
    totalDue: Long,
    onSelectNominal: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val nominals = listOf(totalDue, 10_000L, 20_000L, 50_000L, 100_000L)
        .filter { it >= totalDue && it > 0L }
        .distinct()
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        nominals.forEach { nom ->
            FilterChip(
                selected = false,
                onClick = { onSelectNominal(nom) },
                label = {
                    Text(
                        text = if (nom == totalDue) "Uang Pas" else FormatUtils.formatRupiah(nom),
                        style = MonoNumberSmall
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    }
}
