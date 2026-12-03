package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FormatUtils
import com.example.data.local.MonitorOrderItem
import com.example.data.local.ProductEntity
import com.example.data.local.RentalMonitorEntity
import com.example.data.sync.BackupJsonCodec
import com.example.ui.components.AlifiaCard
import com.example.ui.components.CheckoutPaymentSelector
import com.example.ui.components.MinimalBalanceCard
import com.example.ui.components.QuickNominalRow
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalAlifiaColors
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.theme.MonoNumberMedium
import com.example.ui.theme.MonoNumberSmall
import com.example.util.RentalAlertHelper
import com.example.viewmodel.AlifiaUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BerandaScreen(
    state: AlifiaUiState,
    nowMillis: Long,
    isWideScreen: Boolean,
    calculateOpenFee: (RentalMonitorEntity, Long) -> Long,
    onStartMonitor: (RentalMonitorEntity, String, Long, Boolean, Int, String) -> Unit,
    onExtendMonitor: (RentalMonitorEntity, Int) -> Unit,
    onAddOrderToMonitor: (RentalMonitorEntity, MonitorOrderItem) -> Unit,
    onRemoveOrderFromMonitor: (RentalMonitorEntity, String, Boolean) -> Unit,
    onMoveMonitor: (RentalMonitorEntity, RentalMonitorEntity) -> Unit,
    onCheckoutMonitor: (RentalMonitorEntity, String, Long, Long, String, String) -> Unit,
    onCancelMonitor: (RentalMonitorEntity) -> Unit,
    onQuickExpense: (String, String, Long) -> Unit,
    onNavigateKasir: () -> Unit,
    onShareWhatsAppRecap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalAlifiaColors.current
    val context = LocalContext.current
    var selectedMonitorId by remember { mutableStateOf<Int?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var notifGranted by remember { mutableStateOf(RentalAlertHelper.hasNotificationPermission(context)) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    val selectedMonitor = state.monitors.firstOrNull { it.monitorId == selectedMonitorId }
    val columns = if (isWideScreen) 3 else 2

    val sparklineValues = remember(state.transactions) {
        val pts = state.transactions
            .filter { it.type == "INCOME" }
            .take(8)
            .reversed()
            .map { it.amount.toFloat() }
        if (pts.size >= 2) pts else listOf(45_000f, 68_000f, 52_000f, 95_000f, 80_000f, 110_000f)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimalist Header directly on clean canvas (like "Dashboard / Welcome back")
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Alifia Station",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "v1.2.0 · Rev ${state.settings.syncRevision} · ${state.settings.themeStyle.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("beranda_quick_expense_button")
                            .clip(CircleShape)
                            .clickable { showExpenseDialog = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = "Catat pengeluaran",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("beranda_share_wa_button")
                            .clip(CircleShape)
                            .clickable(onClick = onShareWhatsAppRecap),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = "Kirim rekap WhatsApp",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                AlifiaCard(modifier = Modifier.fillMaxWidth(), accentColor = extra.warning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = extra.warning,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Aktifkan notifikasi untuk alarm 5 menit & waktu habis.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        ) {
                            Text("Aktifkan", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Minimalist Balance + Sparkline Card (matching Dashboard Earnings card)
        item {
            MinimalBalanceCard(
                netBalance = state.summary.netBalance,
                cashIn = state.summary.totalCashIn,
                qrisIn = state.summary.totalQrisIn,
                expenseOut = state.summary.totalExpense,
                sparklinePoints = sparklineValues,
                activeMonitors = state.activeMonitorCount,
                totalMonitors = state.monitors.size.coerceAtLeast(6),
                pendingSyncCount = state.pendingSyncCount
            )
        }

        // Clean 2-Column Overview Cards (matching Overview & Transactions in reference)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AlifiaCard(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Profit Bersih",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = FormatUtils.formatRupiah(state.summary.estimatedNetProfit),
                            style = MonoNumberMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.transactions.size} catatan kas",
                            style = MaterialTheme.typography.bodySmall,
                            color = extra.success
                        )
                    }
                }
                AlifiaCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("beranda_quick_kasir_button"),
                    onClick = onNavigateKasir
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kasir Kantin",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                Icons.Rounded.AddShoppingCart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "${state.products.size} Menu",
                            style = MonoNumberMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ketuk untuk pesan →",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "6 Monitor Rental",
                subtitle = "1-tap mulai (1j / 2j / Loss) atau ketuk kartu untuk detail"
            )
        }

        // 6 Monitor Grid chunked cleanly inside LazyColumn
        val rows = state.monitors.chunked(columns)
        items(rows) { rowMonitors ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowMonitors.forEach { monitor ->
                    MonitorGridCard(
                        monitor = monitor,
                        nowMillis = nowMillis,
                        estimatedRentalFee = calculateOpenFee(monitor, nowMillis),
                        onClick = { selectedMonitorId = monitor.monitorId },
                        onQuickStart = { isPrepaid, mins ->
                            onStartMonitor(monitor, monitor.consoleType, monitor.hourlyRate, isPrepaid, mins, "")
                        },
                        onQuickExtend = { extraMins ->
                            onExtendMonitor(monitor, extraMins)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowMonitors.size < columns) {
                    repeat(columns - rowMonitors.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    // Monitor Bottom Sheet (Start or Active Detail/Checkout)
    if (selectedMonitor != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedMonitorId = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            if (!selectedMonitor.isActive) {
                StartMonitorSheetContent(
                    monitor = selectedMonitor,
                    ratePs3 = state.settings.ratePs3,
                    ratePs4 = state.settings.ratePs4,
                    ratePs5 = state.settings.ratePs5,
                    onStart = { console, rate, isPrepaid, mins, customer ->
                        onStartMonitor(selectedMonitor, console, rate, isPrepaid, mins, customer)
                        selectedMonitorId = null
                    },
                    onDismiss = { selectedMonitorId = null }
                )
            } else {
                ActiveMonitorSheetContent(
                    monitor = selectedMonitor,
                    allMonitors = state.monitors,
                    products = state.products,
                    nowMillis = nowMillis,
                    estimatedRentalFee = calculateOpenFee(selectedMonitor, nowMillis),
                    onExtend = { extraMins -> onExtendMonitor(selectedMonitor, extraMins) },
                    onAddOrder = { item -> onAddOrderToMonitor(selectedMonitor, item) },
                    onRemoveOrder = { pid, addon -> onRemoveOrderFromMonitor(selectedMonitor, pid, addon) },
                    onMove = { target ->
                        onMoveMonitor(selectedMonitor, target)
                        selectedMonitorId = target.monitorId
                    },
                    onCheckout = { method, fee, splitCash, kasbonName, note ->
                        onCheckoutMonitor(selectedMonitor, method, fee, splitCash, kasbonName, note)
                        selectedMonitorId = null
                    },
                    onCancel = {
                        onCancelMonitor(selectedMonitor)
                        selectedMonitorId = null
                    }
                )
            }
        }
    }

    if (showExpenseDialog) {
        QuickExpenseDialog(
            onDismiss = { showExpenseDialog = false },
            onSave = { title, note, amount ->
                onQuickExpense(title, note, amount)
                showExpenseDialog = false
            }
        )
    }
}

@Composable
private fun MonitorGridCard(
    monitor: RentalMonitorEntity,
    nowMillis: Long,
    estimatedRentalFee: Long,
    onClick: () -> Unit,
    onQuickStart: (Boolean, Int) -> Unit,
    onQuickExtend: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalAlifiaColors.current
    val orders = remember(monitor.ordersJson) { BackupJsonCodec.decodeMonitorOrders(monitor.ordersJson) }
    val ordersTotal = remember(orders) { orders.sumOf { it.subtotal } }

    val elapsedSeconds = if (monitor.isActive && monitor.startTimeMillis > 0L) {
        ((nowMillis - monitor.startTimeMillis) / 1000L).coerceAtLeast(0L)
    } else 0L

    val targetSeconds = monitor.durationMinutes * 60L
    val remainingSeconds = (targetSeconds - elapsedSeconds)
    val isTimeUp = monitor.isActive && monitor.isPrepaid && remainingSeconds <= 0L
    val isEndingSoon = monitor.isActive && monitor.isPrepaid && remainingSeconds in 1L..300L

    // Subtle pulsing emphasis when <5 minutes left or time is up
    val pulseTransition = rememberInfiniteTransition(label = "monitor_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isTimeUp || isEndingSoon) 0.45f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isTimeUp) 550 else 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val accentColor = when {
        !monitor.isActive -> MaterialTheme.colorScheme.outline
        isTimeUp -> extra.danger
        isEndingSoon -> extra.warning
        else -> extra.activeMonitorBorder
    }

    AlifiaCard(
        modifier = modifier.testTag("monitor_card_${monitor.monitorId}"),
        highlighted = monitor.isActive,
        accentColor = accentColor,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (monitor.isActive && extra.isNeon) {
                        Modifier.background(
                            Brush.verticalGradient(
                                listOf(
                                    accentColor.copy(alpha = if (isTimeUp) 0.24f else 0.14f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.0f)
                                )
                            )
                        )
                    } else Modifier
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .alpha(if (isTimeUp || isEndingSoon) pulseAlpha else 1f)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !monitor.isActive -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    isTimeUp -> extra.danger
                                    isEndingSoon -> extra.warning
                                    else -> extra.success
                                }
                            )
                    )
                    Text(
                        text = monitor.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (monitor.isActive) accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = monitor.consoleType,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (monitor.isActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            if (monitor.isActive) {
                val timerText = if (monitor.isPrepaid) {
                    if (isTimeUp) "HABIS!" else FormatUtils.formatDurationSeconds(remainingSeconds)
                } else {
                    FormatUtils.formatDurationSeconds(elapsedSeconds)
                }

                Text(
                    text = timerText,
                    style = MonoNumberLarge,
                    color = when {
                        isTimeUp -> extra.danger
                        isEndingSoon -> extra.warning
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.alpha(if (isTimeUp) pulseAlpha else 1f),
                    maxLines = 1
                )

                Text(
                    text = buildString {
                        append(if (monitor.isPrepaid) "Paket ${monitor.durationMinutes}m" else "Open")
                        if (monitor.customerName.isNotBlank()) {
                            append(" · ")
                            append(monitor.customerName)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = FormatUtils.formatRupiah(estimatedRentalFee + ordersTotal),
                            style = MonoNumberMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (orders.isNotEmpty()) {
                            Text(
                                text = "+${orders.sumOf { it.quantity }} kantin",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Icon(
                        imageVector = if (isTimeUp) Icons.Rounded.WarningAmber else Icons.Rounded.SportsEsports,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Inline 1-tap +30m / +1j quick extend buttons right on active card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickMiniPill(
                        label = "+30m",
                        onClick = { onQuickExtend(30) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickMiniPill(
                        label = "+1j",
                        onClick = { onQuickExtend(60) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = "Siap · ${FormatUtils.formatRupiah(monitor.hourlyRate)}/jam",
                    style = MonoNumberSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                // 1-Tap Quick Start buttons (1j / 2j / Loss) right on the idle card!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    QuickMiniPill(
                        label = "1j",
                        highlighted = true,
                        onClick = { onQuickStart(true, 60) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("monitor_quick_1h_${monitor.monitorId}")
                    )
                    QuickMiniPill(
                        label = "2j",
                        highlighted = true,
                        onClick = { onQuickStart(true, 120) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("monitor_quick_2h_${monitor.monitorId}")
                    )
                    QuickMiniPill(
                        label = "Loss",
                        highlighted = false,
                        onClick = { onQuickStart(false, 0) },
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("monitor_quick_loss_${monitor.monitorId}")
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickMiniPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartMonitorSheetContent(
    monitor: RentalMonitorEntity,
    ratePs3: Long,
    ratePs4: Long,
    ratePs5: Long,
    onStart: (String, Long, Boolean, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var consoleType by remember { mutableStateOf(monitor.consoleType) }
    var hourlyRate by remember { mutableLongStateOf(monitor.hourlyRate) }
    var isPrepaid by remember { mutableStateOf(true) }
    var durationMinutes by remember { mutableIntStateOf(60) }
    var customerName by remember { mutableStateOf("") }

    val previewFee = if (isPrepaid) {
        (kotlin.math.ceil((durationMinutes / 60.0) * hourlyRate / 500.0).toLong() * 500L).coerceAtLeast(1000L)
    } else 0L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Mulai ${monitor.name}", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Pilih konsol, mode billing, dan durasi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup")
            }
        }

        Text("Konsol & Tarif/Jam", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Triple("PS3", ratePs3, "PS3"),
                Triple("PS4", ratePs4, "PS4"),
                Triple("PS5", ratePs5, "PS5")
            ).forEach { (type, rate, label) ->
                FilterChip(
                    selected = consoleType == type,
                    onClick = {
                        consoleType = type
                        hourlyRate = rate
                    },
                    label = { Text("$label · ${FormatUtils.formatRupiah(rate)}", style = MonoNumberSmall) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text("Mode Rental", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = isPrepaid,
                onClick = { isPrepaid = true },
                label = { Text("Paket Waktu (Countdown)") },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !isPrepaid,
                onClick = { isPrepaid = false },
                label = { Text("Open Billing (Loss)") },
                modifier = Modifier.weight(1f)
            )
        }

        if (isPrepaid) {
            Text("Pilih Durasi", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(30 to "30 Menit", 60 to "1 Jam", 120 to "2 Jam", 180 to "3 Jam", 300 to "5 Jam").forEach { (mins, label) ->
                    FilterChip(
                        selected = durationMinutes == mins,
                        onClick = { durationMinutes = mins },
                        label = { Text(label) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = customerName,
            onValueChange = { customerName = it },
            label = { Text("Nama Pemain / Catatan (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPrepaid) "Estimasi Biaya Paket" else "Tarif Open Billing",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = if (isPrepaid) FormatUtils.formatRupiah(previewFee) else "${FormatUtils.formatRupiah(hourlyRate)}/jam",
                    style = MonoNumberMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Button(
            onClick = { onStart(consoleType, hourlyRate, isPrepaid, durationMinutes, customerName) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_monitor_confirm_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Aktifkan ${monitor.name}", style = MaterialTheme.typography.titleSmall)
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveMonitorSheetContent(
    monitor: RentalMonitorEntity,
    allMonitors: List<RentalMonitorEntity>,
    products: List<ProductEntity>,
    nowMillis: Long,
    estimatedRentalFee: Long,
    onExtend: (Int) -> Unit,
    onAddOrder: (MonitorOrderItem) -> Unit,
    onRemoveOrder: (String, Boolean) -> Unit,
    onMove: (RentalMonitorEntity) -> Unit,
    onCheckout: (String, Long, Long, String, String) -> Unit,
    onCancel: () -> Unit
) {
    val extra = LocalAlifiaColors.current
    val orders = remember(monitor.ordersJson) { BackupJsonCodec.decodeMonitorOrders(monitor.ordersJson) }
    val ordersTotal = remember(orders) { orders.sumOf { it.subtotal } }
    val grandTotal = estimatedRentalFee + ordersTotal

    var paymentMethod by remember { mutableStateOf("TUNAI") }
    var cashPaidInput by remember(grandTotal) { mutableStateOf(grandTotal.toString()) }
    var splitCashInput by remember(grandTotal) { mutableStateOf((grandTotal / 2).toString()) }
    var kasbonCustomer by remember(monitor.customerName) { mutableStateOf(monitor.customerName) }
    var checkoutNote by remember { mutableStateOf("") }
    var showAddProductPicker by remember { mutableStateOf(false) }
    var showMovePicker by remember { mutableStateOf(false) }
    var showCancelConfirm by remember { mutableStateOf(false) }

    val elapsedSeconds = ((nowMillis - monitor.startTimeMillis) / 1000L).coerceAtLeast(0L)
    val remainingSeconds = (monitor.durationMinutes * 60L) - elapsedSeconds
    val cashPaid = cashPaidInput.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val changeAmount = (cashPaid - grandTotal).coerceAtLeast(0L)
    val splitCash = (splitCashInput.filter { it.isDigit() }.toLongOrNull() ?: 0L).coerceIn(0L, grandTotal)
    val splitQris = (grandTotal - splitCash).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${monitor.name} · ${monitor.consoleType}",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = buildString {
                        append("Mulai ${FormatUtils.formatTimeOnly(monitor.startTimeMillis)}")
                        if (monitor.customerName.isNotBlank()) append(" · ${monitor.customerName}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = if (monitor.isPrepaid) {
                    if (remainingSeconds <= 0L) "HABIS!" else FormatUtils.formatDurationSeconds(remainingSeconds)
                } else {
                    FormatUtils.formatDurationSeconds(elapsedSeconds)
                },
                style = MonoNumberLarge,
                color = if (monitor.isPrepaid && remainingSeconds <= 0L) extra.danger else MaterialTheme.colorScheme.primary
            )
        }

        // Quick Extend Time & Add Order
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = { onExtend(30) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.MoreTime, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("+30m")
            }
            FilledTonalButton(
                onClick = { onExtend(60) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Text("+1 Jam")
            }
            FilledTonalButton(
                onClick = { showAddProductPicker = !showAddProductPicker },
                modifier = Modifier.weight(1.3f),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Pesanan")
            }
        }

        if (showAddProductPicker) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Tambah Pesanan Kantin ke ${monitor.name}", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        products.filter { it.category != "Bahan Add-on" }.take(12).forEach { prod ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onAddOrder(
                                        MonitorOrderItem(
                                            productId = prod.id,
                                            productName = prod.name,
                                            unitPrice = prod.sellPrice,
                                            quantity = 1,
                                            unitBuyPrice = prod.buyPrice
                                        )
                                    )
                                },
                                label = { Text("${prod.name} (${FormatUtils.formatRupiah(prod.sellPrice)})", style = MaterialTheme.typography.labelSmall) }
                            )
                            if (prod.addonName.isNotBlank() && prod.addonPrice > 0L) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onAddOrder(
                                            MonitorOrderItem(
                                                productId = prod.id,
                                                productName = prod.name,
                                                unitPrice = prod.sellPrice,
                                                quantity = 1,
                                                withAddon = true,
                                                addonName = prod.addonName,
                                                addonPrice = prod.addonPrice,
                                                unitBuyPrice = prod.buyPrice,
                                                addonIngredientProductId = prod.addonIngredientProductId,
                                                addonCostPrice = prod.addonCostPrice
                                            )
                                        )
                                    },
                                    label = {
                                        Text(
                                            "${prod.name}+${prod.addonName} (${FormatUtils.formatRupiah(prod.sellPrice + prod.addonPrice)})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (orders.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tagihan Kantin Terhubung", style = MaterialTheme.typography.titleSmall)
                    orders.forEach { order ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${order.quantity}x ${order.displayTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = FormatUtils.formatRupiah(order.subtotal),
                                style = MonoNumberSmall
                            )
                            IconButton(
                                onClick = { onRemoveOrder(order.productId, order.withAddon) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus item", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Biaya Rental", style = MaterialTheme.typography.bodyMedium)
                    Text(FormatUtils.formatRupiah(estimatedRentalFee), style = MonoNumberSmall)
                }
                if (ordersTotal > 0L) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pesanan Kantin", style = MaterialTheme.typography.bodyMedium)
                        Text(FormatUtils.formatRupiah(ordersTotal), style = MonoNumberSmall)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total Tagihan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        FormatUtils.formatRupiah(grandTotal),
                        style = MonoNumberLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Text("Metode Pembayaran", style = MaterialTheme.typography.titleSmall)
        CheckoutPaymentSelector(selected = paymentMethod, onSelect = { paymentMethod = it })

        when (paymentMethod) {
            "TUNAI" -> {
                OutlinedTextField(
                    value = cashPaidInput,
                    onValueChange = { cashPaidInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Uang Diterima (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                QuickNominalRow(totalDue = grandTotal, onSelectNominal = { cashPaidInput = it.toString() })
                if (cashPaid >= grandTotal && grandTotal > 0L) {
                    Text(
                        text = "Kembalian: ${FormatUtils.formatRupiah(changeAmount)}",
                        style = MonoNumberMedium,
                        color = extra.success
                    )
                }
            }

            "SPLIT" -> {
                OutlinedTextField(
                    value = splitCashInput,
                    onValueChange = { splitCashInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Bagian Tunai (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Sisa via QRIS:", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            FormatUtils.formatRupiah(splitQris),
                            style = MonoNumberMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            "KASBON" -> {
                OutlinedTextField(
                    value = kasbonCustomer,
                    onValueChange = { kasbonCustomer = it },
                    label = { Text("Nama Pelanggan Kasbon") },
                    placeholder = { Text("Contoh: Mas Dani / Langganan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }

        OutlinedTextField(
            value = checkoutNote,
            onValueChange = { checkoutNote = it },
            label = { Text("Catatan Transaksi (Opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )

        val confirmLabel = when (paymentMethod) {
            "KASBON" -> "Simpan ke Kasbon (${FormatUtils.formatRupiah(grandTotal)})"
            "SPLIT" -> "Bayar Split (${FormatUtils.formatRupiah(grandTotal)})"
            else -> "Selesai & Bayar ${FormatUtils.formatRupiah(grandTotal)}"
        }

        Button(
            onClick = { onCheckout(paymentMethod, estimatedRentalFee, splitCash, kasbonCustomer, checkoutNote) },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("checkout_monitor_confirm_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(confirmLabel)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val idleMonitors = allMonitors.filter { !it.isActive && it.monitorId != monitor.monitorId }
            TextButton(
                onClick = { showMovePicker = !showMovePicker },
                enabled = idleMonitors.isNotEmpty()
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pindah Monitor")
            }
            TextButton(
                onClick = { showCancelConfirm = true },
                colors = ButtonDefaults.textButtonColors(contentColor = extra.danger)
            ) {
                Text("Batalkan Sesi")
            }
        }

        if (showMovePicker) {
            val idleMonitors = allMonitors.filter { !it.isActive && it.monitorId != monitor.monitorId }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                idleMonitors.forEach { target ->
                    FilterChip(
                        selected = false,
                        onClick = { onMove(target) },
                        label = { Text("Pindah ke ${target.name}") }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Batalkan Sesi ${monitor.name}?") },
            text = { Text("Sesi akan dihentikan tanpa mencatat pemasukan di Buku Kas.") },
            confirmButton = {
                TextButton(onClick = {
                    showCancelConfirm = false
                    onCancel()
                }) { Text("Ya, Batalkan", color = extra.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) { Text("Kembali") }
            }
        )
    }
}

@Composable
private fun QuickExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pengeluaran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Keperluan (mis. Es batu / Token)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val nominal = amountText.toLongOrNull() ?: 0L
            Button(
                onClick = { onSave(title.ifBlank { "Pengeluaran Operasional" }, note, nominal) },
                enabled = nominal > 0L
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
