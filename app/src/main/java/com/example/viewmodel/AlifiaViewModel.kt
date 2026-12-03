package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlifiaRepository
import com.example.data.local.AlifiaDatabase
import com.example.data.local.ArchiveEntryEntity
import com.example.data.local.CashTransactionEntity
import com.example.data.local.FormatUtils
import com.example.data.local.KasbonEntity
import com.example.data.local.MonitorOrderItem
import com.example.data.local.ProductEntity
import com.example.data.local.RentalMonitorEntity
import com.example.data.local.RentalPricing
import com.example.data.local.SyncEventEntity
import com.example.data.prefs.AppSettings
import com.example.data.prefs.AppSettingsStore
import com.example.data.sync.BackupJsonCodec
import com.example.data.sync.SyncResponse
import com.example.ui.theme.AppThemeStyle
import com.example.util.RentalAlertHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.util.AppUpdater
import com.example.util.PeriodReportCalculator
import com.example.util.ReportPeriod
import com.example.util.UpdateUiState
import java.util.UUID
import kotlin.math.ceil

data class CashSummaryStats(
    val totalCashIn: Long = 0L,
    val totalQrisIn: Long = 0L,
    val totalExpense: Long = 0L,
    val totalCogs: Long = 0L,
    val unitemizedCashIn: Long = 0L,
    val unitemizedQrisIn: Long = 0L,
    val unitemizedExpense: Long = 0L,
    val rentalRevenue: Long = 0L,
    val canteenRevenue: Long = 0L,
    val otherRevenue: Long = 0L,
    val unpaidKasbonTotal: Long = 0L,
    val unpaidKasbonCount: Int = 0,
    val cashExpense: Long = 0L,
    val qrisExpense: Long = 0L,
    val totalExchange: Long = 0L,
    val exchangeCount: Int = 0
) {
    val totalIncome: Long get() = totalCashIn + totalQrisIn
    /** Posisi tunai di laci menurut catatan: tunai masuk - pengeluaran tunai - tunai yang ditukarkan. */
    val cashDrawerBalance: Long get() = totalCashIn - cashExpense - totalExchange
    /** Posisi saldo QRIS menurut catatan: QRIS masuk - pengeluaran QRIS + transferan tukar cash. */
    val qrisBalance: Long get() = totalQrisIn - qrisExpense + totalExchange
    val netBalance: Long get() = totalIncome - totalExpense
    val estimatedNetProfit: Long get() = totalIncome - totalCogs - totalExpense
}

data class PeakHourStat(
    val hourLabel: String,
    val txCount: Int,
    val revenue: Long
)

data class OwnerInsightStats(
    val topMonitors: List<RentalMonitorEntity> = emptyList(),
    val topProducts: List<ProductEntity> = emptyList(),
    val peakHours: List<PeakHourStat> = emptyList()
)

data class AlifiaUiState(
    val products: List<ProductEntity> = emptyList(),
    val monitors: List<RentalMonitorEntity> = emptyList(),
    val transactions: List<CashTransactionEntity> = emptyList(),
    val archiveEntries: List<ArchiveEntryEntity> = emptyList(),
    val kasbonEntries: List<KasbonEntity> = emptyList(),
    val pendingSyncEvents: List<SyncEventEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val cartItems: List<MonitorOrderItem> = emptyList(),
    val summary: CashSummaryStats = CashSummaryStats(),
    val insights: OwnerInsightStats = OwnerInsightStats(),
    val isSyncing: Boolean = false,
    val isInitialized: Boolean = false
) {
    val activeMonitorCount: Int get() = monitors.count { it.isActive }
    val cartTotal: Long get() = cartItems.sumOf { it.subtotal }
    val cartItemCount: Int get() = cartItems.sumOf { it.quantity }
    val pendingSyncCount: Int get() = pendingSyncEvents.size
}

class AlifiaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = AlifiaRepository(
        dao = AlifiaDatabase.getInstance(application).alifiaDao(),
        settingsStore = AppSettingsStore(application)
    )

    private val _cartItems = MutableStateFlow<List<MonitorOrderItem>>(emptyList())
    private val _isSyncing = MutableStateFlow(false)
    private val _isInitialized = MutableStateFlow(false)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()
    private var startupUpdateChecked = false

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val coreDataFlow = combine(
        repository.productsFlow,
        repository.monitorsFlow,
        repository.transactionsFlow,
        repository.archiveFlow,
        repository.kasbonFlow
    ) { products, monitors, transactions, archive, kasbon ->
        CoreBundle(products, monitors, transactions, archive, kasbon)
    }

    private val metaDataFlow = combine(
        repository.pendingSyncEventsFlow,
        repository.settingsFlow,
        _cartItems,
        _isSyncing,
        _isInitialized
    ) { pendingEvents, settings, cart, syncing, initialized ->
        MetaBundle(pendingEvents, settings, cart, syncing, initialized)
    }

    val uiState: StateFlow<AlifiaUiState> = combine(coreDataFlow, metaDataFlow) { core, meta ->
        val summary = computeSummary(core.transactions, core.kasbon)
        val insights = computeInsights(core.monitors, core.products, core.transactions)
        AlifiaUiState(
            products = core.products,
            monitors = core.monitors,
            transactions = core.transactions,
            archiveEntries = core.archive,
            kasbonEntries = core.kasbon,
            pendingSyncEvents = meta.pendingEvents,
            settings = meta.settings,
            cartItems = meta.cart,
            summary = summary,
            insights = insights,
            isSyncing = meta.isSyncing,
            isInitialized = meta.isInitialized
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AlifiaUiState()
    )

    init {
        RentalAlertHelper.ensureChannel(appContext)
        viewModelScope.launch {
            repository.ensureInitialized()
            _isInitialized.value = true
        }
        viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                checkMonitorTimerAlerts(now)
            }
        }
    }

    private suspend fun checkMonitorTimerAlerts(now: Long) {
        val activePrepaid = uiState.value.monitors.filter { it.isActive && it.isPrepaid && it.startTimeMillis > 0L }
        activePrepaid.forEach { mon ->
            val elapsedSec = ((now - mon.startTimeMillis) / 1000L).coerceAtLeast(0L)
            val remainingSec = (mon.durationMinutes * 60L) - elapsedSec
            if (remainingSec <= 0L && !mon.notifiedTimeUp) {
                repository.updateMonitor(mon.copy(notifiedTimeUp = true, warnedFiveMin = true))
                RentalAlertHelper.notifyTimerFinished(appContext, mon.monitorId, mon.name, mon.customerName)
                postMessage("WAKTU HABIS: ${mon.name}!")
            } else if (remainingSec in 1L..300L && !mon.warnedFiveMin) {
                repository.updateMonitor(mon.copy(warnedFiveMin = true))
                RentalAlertHelper.notifyTimerWarning(appContext, mon.monitorId, mon.name, mon.customerName)
                postMessage("${mon.name} tinggal kurang dari 5 menit.")
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun computeSummary(
        transactions: List<CashTransactionEntity>,
        kasbon: List<KasbonEntity>
    ): CashSummaryStats {
        var cashIn = 0L
        var qrisIn = 0L
        var expense = 0L
        var totalCogs = 0L
        var unCash = 0L
        var unQris = 0L
        var unExp = 0L
        var rentalRev = 0L
        var canteenRev = 0L
        var otherRev = 0L
        var cashExpense = 0L
        var qrisExpense = 0L
        var exchangeTotal = 0L
        var exchangeCount = 0

        transactions.forEach { tx ->
            val isUnitemized = tx.category.equals("Belum dirinci", ignoreCase = true)
            if (tx.type == "EXCHANGE") {
                // Tukar cash: QRIS masuk, tunai keluar. Bukan omzet dan bukan pengeluaran.
                exchangeTotal += tx.amount
                exchangeCount++
            } else if (tx.type == "EXPENSE") {
                expense += tx.amount
                if (tx.paymentMethod == "QRIS") qrisExpense += tx.amount else cashExpense += tx.amount
                if (isUnitemized) unExp += tx.amount
            } else {
                totalCogs += tx.costAmount
                if (tx.paymentMethod == "QRIS") {
                    qrisIn += tx.amount
                    if (isUnitemized) unQris += tx.amount
                } else {
                    cashIn += tx.amount
                    if (isUnitemized) unCash += tx.amount
                }
                when {
                    tx.category.contains("Rental", ignoreCase = true) -> rentalRev += tx.amount
                    tx.category.equals("Kasir", ignoreCase = true) -> canteenRev += tx.amount
                    else -> otherRev += tx.amount
                }
            }
        }
        val unpaid = kasbon.filter { !it.isSettled }
        return CashSummaryStats(
            totalCashIn = cashIn,
            totalQrisIn = qrisIn,
            totalExpense = expense,
            totalCogs = totalCogs,
            unitemizedCashIn = unCash,
            unitemizedQrisIn = unQris,
            unitemizedExpense = unExp,
            rentalRevenue = rentalRev,
            canteenRevenue = canteenRev,
            otherRevenue = otherRev,
            unpaidKasbonTotal = unpaid.sumOf { it.amount },
            unpaidKasbonCount = unpaid.size,
            cashExpense = cashExpense,
            qrisExpense = qrisExpense,
            totalExchange = exchangeTotal,
            exchangeCount = exchangeCount
        )
    }

    private fun computeInsights(
        monitors: List<RentalMonitorEntity>,
        products: List<ProductEntity>,
        transactions: List<CashTransactionEntity>
    ): OwnerInsightStats {
        val topMonitors = monitors.sortedByDescending { it.totalRevenue }
        val topProducts = products
            .filter { it.totalSoldQty > 0 }
            .sortedByDescending { it.totalSoldQty }
            .take(6)

        val buckets = mapOf(
            "Pagi (08-11)" to (8..11),
            "Siang (12-15)" to (12..15),
            "Sore (16-18)" to (16..18),
            "Malam (19-21)" to (19..21),
            "Larut (22-03)" to listOf(22, 23, 0, 1, 2, 3)
        )
        val incomeTxs = transactions.filter { it.type == "INCOME" && !it.isStarterData }
        val peakHours = buckets.map { (label, hours) ->
            val matched = incomeTxs.filter { FormatUtils.hourOfDay(it.timestampMillis) in hours }
            PeakHourStat(
                hourLabel = label,
                txCount = matched.size,
                revenue = matched.sumOf { it.amount }
            )
        }
        return OwnerInsightStats(
            topMonitors = topMonitors,
            topProducts = topProducts,
            peakHours = peakHours
        )
    }

    fun buildWhatsAppDailyRecap(): String {
        val s = uiState.value
        val today = PeriodReportCalculator
            .build(s.transactions, ReportPeriod.HARI)
            .first()
        val sum = CashSummaryStats(
            totalCashIn = today.cashIn,
            totalQrisIn = today.qrisIn,
            totalExpense = today.expense,
            totalCogs = today.cogs,
            rentalRevenue = today.rentalRevenue,
            canteenRevenue = today.canteenRevenue,
            otherRevenue = today.otherRevenue,
            unpaidKasbonTotal = s.summary.unpaidKasbonTotal,
            unpaidKasbonCount = s.summary.unpaidKasbonCount,
            totalExchange = today.exchangeTotal,
            exchangeCount = today.exchangeCount
        )
        val topTv = s.insights.topMonitors.firstOrNull { it.totalRevenue > 0L }
        val topProd = s.insights.topProducts.firstOrNull()
        val peak = s.insights.peakHours.maxByOrNull { it.revenue }?.takeIf { it.revenue > 0L }

        return buildString {
            appendLine("*REKAP ALIFIA STATION*")
            appendLine("Tanggal: ${FormatUtils.todayDateLabel()}")
            appendLine("-------------------------")
            appendLine("Tunai Masuk : ${FormatUtils.formatRupiah(sum.totalCashIn)}")
            appendLine("QRIS Masuk  : ${FormatUtils.formatRupiah(sum.totalQrisIn)}")
            appendLine("Total Omzet : ${FormatUtils.formatRupiah(sum.totalIncome)}")
            appendLine("Pengeluaran : ${FormatUtils.formatRupiah(sum.totalExpense)}")
            appendLine("Saldo Kas   : ${FormatUtils.formatRupiah(sum.netBalance)}")
            appendLine("HPP Kantin  : ${FormatUtils.formatRupiah(sum.totalCogs)}")
            appendLine("Est. Profit : ${FormatUtils.formatRupiah(sum.estimatedNetProfit)}")
            if (sum.exchangeCount > 0) {
                appendLine("Tukar Cash  : ${sum.exchangeCount}x (${FormatUtils.formatRupiah(sum.totalExchange)})")
            }
            if (sum.unpaidKasbonCount > 0) {
                appendLine("Kasbon Aktif: ${sum.unpaidKasbonCount} org (${FormatUtils.formatRupiah(sum.unpaidKasbonTotal)})")
            }
            appendLine("-------------------------")
            appendLine("Rental      : ${FormatUtils.formatRupiah(sum.rentalRevenue)}")
            appendLine("Kantin      : ${FormatUtils.formatRupiah(sum.canteenRevenue)}")
            if (topTv != null) {
                appendLine("TV Paling Cuan: ${topTv.name} (${topTv.totalSessions} sesi · ${FormatUtils.formatRupiah(topTv.totalRevenue)})")
            }
            if (topProd != null) {
                appendLine("Menu Terlaris : ${topProd.name} (${topProd.totalSoldQty}x)")
            }
            if (peak != null) {
                appendLine("Jam Ramai     : ${peak.hourLabel} (${FormatUtils.formatRupiah(peak.revenue)})")
            }
            appendLine("-------------------------")
            append("Revisi Sync: Rev ${s.settings.syncRevision} (${s.pendingSyncCount} antrean)")
        }
    }

    // --- Rental Monitor Computation & Actions ---

    fun calculateOpenRentalFee(monitor: RentalMonitorEntity, now: Long): Long {
        if (!monitor.isActive || monitor.startTimeMillis <= 0L) return 0L
        if (monitor.isPrepaid) return monitor.prepaidAmount
        val elapsedMillis = (now - monitor.startTimeMillis).coerceAtLeast(60_000L)
        val settings = uiState.value.settings
        val rate1h = monitor.hourlyRate.takeIf { it > 0L } ?: settings.ratePs3
        return RentalPricing.calculateOpenFeeMillis(
            elapsedMillis = elapsedMillis,
            rate1Hour = rate1h,
            rate2Hours = settings.ratePs3TwoHours
        )
    }

    fun startMonitor(
        monitor: RentalMonitorEntity,
        consoleType: String,
        hourlyRate: Long,
        isPrepaid: Boolean,
        durationMinutes: Int,
        customerName: String
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val settings = uiState.value.settings
            val activeRate1h = hourlyRate.takeIf { it > 0L } ?: settings.ratePs3
            val prepaidCost = if (isPrepaid) {
                RentalPricing.calculateFee(
                    durationMinutes = durationMinutes,
                    rate1Hour = activeRate1h,
                    rate2Hours = settings.ratePs3TwoHours
                )
            } else {
                0L
            }
            repository.updateMonitor(
                monitor.copy(
                    consoleType = consoleType.ifBlank { RentalPricing.DEFAULT_CONSOLE },
                    hourlyRate = activeRate1h,
                    isActive = true,
                    isPrepaid = isPrepaid,
                    customerName = customerName.trim(),
                    startTimeMillis = now,
                    durationMinutes = if (isPrepaid) durationMinutes else 0,
                    prepaidAmount = prepaidCost,
                    ordersJson = "[]",
                    warnedFiveMin = false,
                    notifiedTimeUp = false
                )
            )
            val label = if (isPrepaid) {
                "${durationMinutes} mnt · ${FormatUtils.formatRupiah(prepaidCost)}"
            } else {
                "Open Billing"
            }
            postMessage("${monitor.name} aktif ($label).")
        }
    }

    fun extendMonitorTime(monitor: RentalMonitorEntity, extraMinutes: Int) {
        viewModelScope.launch {
            val settings = uiState.value.settings
            val rate1h = monitor.hourlyRate.takeIf { it > 0L } ?: settings.ratePs3
            val newTotalMinutes = monitor.durationMinutes + extraMinutes
            val newPrepaid = RentalPricing.calculateFee(
                durationMinutes = newTotalMinutes,
                rate1Hour = rate1h,
                rate2Hours = settings.ratePs3TwoHours
            )
            repository.updateMonitor(
                monitor.copy(
                    isPrepaid = true,
                    durationMinutes = newTotalMinutes,
                    prepaidAmount = newPrepaid,
                    warnedFiveMin = false,
                    notifiedTimeUp = false
                )
            )
            postMessage("${monitor.name} ditambah +$extraMinutes mnt (Total ${FormatUtils.formatRupiah(newPrepaid)}).")
        }
    }

    fun addOrderToMonitor(monitor: RentalMonitorEntity, item: MonitorOrderItem) {
        viewModelScope.launch {
            val current = BackupJsonCodec.decodeMonitorOrders(monitor.ordersJson).toMutableList()
            val idx = current.indexOfFirst {
                it.productId == item.productId && it.withAddon == item.withAddon
            }
            if (idx >= 0) {
                val existing = current[idx]
                current[idx] = existing.copy(quantity = existing.quantity + item.quantity)
            } else {
                current.add(item)
            }
            repository.updateMonitor(monitor.copy(ordersJson = BackupJsonCodec.encodeMonitorOrders(current)))
            postMessage("${item.displayTitle} masuk tagihan ${monitor.name}.")
        }
    }

    fun removeOrderFromMonitor(monitor: RentalMonitorEntity, productId: String, withAddon: Boolean) {
        viewModelScope.launch {
            val current = BackupJsonCodec.decodeMonitorOrders(monitor.ordersJson)
                .filterNot { it.productId == productId && it.withAddon == withAddon }
            repository.updateMonitor(monitor.copy(ordersJson = BackupJsonCodec.encodeMonitorOrders(current)))
        }
    }

    fun moveMonitorSession(fromMonitor: RentalMonitorEntity, targetMonitor: RentalMonitorEntity) {
        viewModelScope.launch {
            if (targetMonitor.isActive) {
                postMessage("${targetMonitor.name} sedang terisi.")
                return@launch
            }
            repository.updateMonitor(
                targetMonitor.copy(
                    isActive = true,
                    isPrepaid = fromMonitor.isPrepaid,
                    customerName = fromMonitor.customerName,
                    startTimeMillis = fromMonitor.startTimeMillis,
                    durationMinutes = fromMonitor.durationMinutes,
                    prepaidAmount = fromMonitor.prepaidAmount,
                    ordersJson = fromMonitor.ordersJson,
                    warnedFiveMin = fromMonitor.warnedFiveMin,
                    notifiedTimeUp = fromMonitor.notifiedTimeUp
                )
            )
            repository.updateMonitor(
                fromMonitor.copy(
                    isActive = false,
                    customerName = "",
                    startTimeMillis = 0L,
                    durationMinutes = 60,
                    prepaidAmount = 0L,
                    ordersJson = "[]",
                    warnedFiveMin = false,
                    notifiedTimeUp = false
                )
            )
            postMessage("Sesi dipindah dari ${fromMonitor.name} ke ${targetMonitor.name}.")
        }
    }

    /**
     * Supports TUNAI, QRIS, SPLIT (Tunai + QRIS), and KASBON (Piutang pelanggan).
     */
    fun checkoutMonitor(
        monitor: RentalMonitorEntity,
        paymentMethod: String,
        rentalFee: Long,
        splitCashAmount: Long = 0L,
        kasbonCustomerName: String = "",
        extraNote: String = ""
    ) {
        viewModelScope.launch {
            val orders = BackupJsonCodec.decodeMonitorOrders(monitor.ordersJson)
            val ordersTotal = orders.sumOf { it.subtotal }
            val totalCost = orders.sumOf { it.totalCost }
            val grandTotal = (rentalFee + ordersTotal).coerceAtLeast(0L)
            val now = System.currentTimeMillis()
            val today = FormatUtils.todayDateLabel(now)

            val orderSummary = if (orders.isNotEmpty()) {
                orders.joinToString(", ") { "${it.quantity}x ${it.displayTitle}" }
            } else ""
            val customerLabel = kasbonCustomerName.trim().ifBlank { monitor.customerName.trim() }
            val customerPart = if (customerLabel.isNotBlank()) " ($customerLabel)" else ""
            val title = "Rental ${monitor.name} ${monitor.consoleType}$customerPart"
            val noteParts = listOfNotNull(
                if (monitor.isPrepaid) "Paket ${monitor.durationMinutes} mnt" else "Open Billing",
                orderSummary.takeIf { it.isNotBlank() }?.let { "Kasir: $it" },
                extraNote.trim().takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            val category = if (orders.isEmpty()) "Rental" else "Rental + Kasir"

            when (paymentMethod) {
                "KASBON" -> {
                    val debtor = customerLabel.ifBlank { "Pelanggan ${monitor.name}" }
                    repository.recordKasbonAndDeductStock(
                        kasbon = KasbonEntity(
                            id = "kb_${UUID.randomUUID()}",
                            customerName = debtor,
                            title = title,
                            note = noteParts,
                            amount = grandTotal,
                            costAmount = totalCost,
                            createdAtMillis = now
                        ),
                        soldItems = orders
                    )
                    postMessage("Masuk Kasbon $debtor (${FormatUtils.formatRupiah(grandTotal)}).")
                }

                "SPLIT" -> {
                    val cashPart = splitCashAmount.coerceIn(0L, grandTotal)
                    val qrisPart = (grandTotal - cashPart).coerceAtLeast(0L)
                    val txs = buildList {
                        if (cashPart > 0L) {
                            add(
                                CashTransactionEntity(
                                    id = "tx_${UUID.randomUUID()}",
                                    dateLabel = today,
                                    timestampMillis = now,
                                    type = "INCOME",
                                    paymentMethod = "TUNAI",
                                    category = category,
                                    title = "$title [Split Tunai]",
                                    note = noteParts,
                                    amount = cashPart,
                                    costAmount = totalCost,
                                    monitorId = monitor.monitorId
                                )
                            )
                        }
                        if (qrisPart > 0L) {
                            add(
                                CashTransactionEntity(
                                    id = "tx_${UUID.randomUUID()}",
                                    dateLabel = today,
                                    timestampMillis = now + 1L,
                                    type = "INCOME",
                                    paymentMethod = "QRIS",
                                    category = category,
                                    title = "$title [Split QRIS]",
                                    note = noteParts,
                                    amount = qrisPart,
                                    costAmount = if (cashPart == 0L) totalCost else 0L,
                                    monitorId = monitor.monitorId
                                )
                            )
                        }
                    }
                    repository.recordTransactionsAndDeductStock(txs, orders)
                    postMessage("Split bayar ${monitor.name}: Tunai ${FormatUtils.formatRupiah(cashPart)} + QRIS ${FormatUtils.formatRupiah(qrisPart)}.")
                }

                else -> {
                    val tx = CashTransactionEntity(
                        id = "tx_${UUID.randomUUID()}",
                        dateLabel = today,
                        timestampMillis = now,
                        type = "INCOME",
                        paymentMethod = paymentMethod,
                        category = category,
                        title = title,
                        note = noteParts,
                        amount = grandTotal,
                        costAmount = totalCost,
                        monitorId = monitor.monitorId
                    )
                    repository.recordTransactionsAndDeductStock(listOf(tx), orders)
                    postMessage("Checkout ${monitor.name} lunas (${FormatUtils.formatRupiah(grandTotal)} · $paymentMethod).")
                }
            }

            repository.updateMonitor(
                monitor.copy(
                    isActive = false,
                    customerName = "",
                    startTimeMillis = 0L,
                    durationMinutes = 60,
                    prepaidAmount = 0L,
                    ordersJson = "[]",
                    totalSessions = monitor.totalSessions + 1,
                    totalRevenue = monitor.totalRevenue + grandTotal,
                    warnedFiveMin = false,
                    notifiedTimeUp = false
                )
            )
        }
    }

    fun cancelMonitor(monitor: RentalMonitorEntity) {
        viewModelScope.launch {
            repository.updateMonitor(
                monitor.copy(
                    isActive = false,
                    customerName = "",
                    startTimeMillis = 0L,
                    durationMinutes = 60,
                    prepaidAmount = 0L,
                    ordersJson = "[]",
                    warnedFiveMin = false,
                    notifiedTimeUp = false
                )
            )
            postMessage("Sesi ${monitor.name} dibatalkan.")
        }
    }

    // --- Kasir Cart Actions ---

    fun addToCart(product: ProductEntity, withAddon: Boolean = false) {
        val useAddon = withAddon && product.addonName.isNotBlank() && product.addonPrice > 0L
        _cartItems.update { list ->
            val mutable = list.toMutableList()
            val idx = mutable.indexOfFirst { it.productId == product.id && it.withAddon == useAddon }
            if (idx >= 0) {
                val existing = mutable[idx]
                mutable[idx] = existing.copy(quantity = existing.quantity + 1)
            } else {
                mutable.add(
                    MonitorOrderItem(
                        productId = product.id,
                        productName = product.name,
                        unitPrice = product.sellPrice,
                        quantity = 1,
                        withAddon = useAddon,
                        addonName = product.addonName,
                        addonPrice = product.addonPrice,
                        unitBuyPrice = product.buyPrice,
                        addonIngredientProductId = product.addonIngredientProductId,
                        addonCostPrice = product.addonCostPrice
                    )
                )
            }
            mutable
        }
    }

    fun updateCartItemQuantity(productId: String, withAddon: Boolean, delta: Int) {
        _cartItems.update { list ->
            list.mapNotNull { item ->
                if (item.productId == productId && item.withAddon == withAddon) {
                    val nextQty = item.quantity + delta
                    if (nextQty <= 0) null else item.copy(quantity = nextQty)
                } else {
                    item
                }
            }
        }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun checkoutCartDirect(
        paymentMethod: String,
        splitCashAmount: Long = 0L,
        kasbonCustomerName: String = "",
        note: String = ""
    ) {
        val items = _cartItems.value
        if (items.isEmpty()) return
        viewModelScope.launch {
            val total = items.sumOf { it.subtotal }
            val totalCost = items.sumOf { it.totalCost }
            val now = System.currentTimeMillis()
            val today = FormatUtils.todayDateLabel(now)
            val itemText = items.joinToString(", ") { "${it.quantity}x ${it.displayTitle}" }
            val combinedNote = listOf(itemText, note.trim()).filter { it.isNotBlank() }.joinToString(" · ")

            when (paymentMethod) {
                "KASBON" -> {
                    val debtor = kasbonCustomerName.trim().ifBlank { "Pelanggan Kasir" }
                    repository.recordKasbonAndDeductStock(
                        kasbon = KasbonEntity(
                            id = "kb_${UUID.randomUUID()}",
                            customerName = debtor,
                            title = "Kasir · ${items.sumOf { it.quantity }} item",
                            note = combinedNote,
                            amount = total,
                            costAmount = totalCost,
                            createdAtMillis = now
                        ),
                        soldItems = items
                    )
                    postMessage("Kasir masuk Kasbon $debtor (${FormatUtils.formatRupiah(total)}).")
                }

                "SPLIT" -> {
                    val cashPart = splitCashAmount.coerceIn(0L, total)
                    val qrisPart = (total - cashPart).coerceAtLeast(0L)
                    val txs = buildList {
                        if (cashPart > 0L) {
                            add(
                                CashTransactionEntity(
                                    id = "tx_${UUID.randomUUID()}",
                                    dateLabel = today,
                                    timestampMillis = now,
                                    type = "INCOME",
                                    paymentMethod = "TUNAI",
                                    category = "Kasir",
                                    title = "Kasir · ${items.sumOf { it.quantity }} item [Split Tunai]",
                                    note = combinedNote,
                                    amount = cashPart,
                                    costAmount = totalCost
                                )
                            )
                        }
                        if (qrisPart > 0L) {
                            add(
                                CashTransactionEntity(
                                    id = "tx_${UUID.randomUUID()}",
                                    dateLabel = today,
                                    timestampMillis = now + 1L,
                                    type = "INCOME",
                                    paymentMethod = "QRIS",
                                    category = "Kasir",
                                    title = "Kasir · ${items.sumOf { it.quantity }} item [Split QRIS]",
                                    note = combinedNote,
                                    amount = qrisPart,
                                    costAmount = if (cashPart == 0L) totalCost else 0L
                                )
                            )
                        }
                    }
                    repository.recordTransactionsAndDeductStock(txs, items)
                    postMessage("Kasir split: Tunai ${FormatUtils.formatRupiah(cashPart)} + QRIS ${FormatUtils.formatRupiah(qrisPart)}.")
                }

                else -> {
                    val tx = CashTransactionEntity(
                        id = "tx_${UUID.randomUUID()}",
                        dateLabel = today,
                        timestampMillis = now,
                        type = "INCOME",
                        paymentMethod = paymentMethod,
                        category = "Kasir",
                        title = "Kasir · ${items.sumOf { it.quantity }} item",
                        note = combinedNote,
                        amount = total,
                        costAmount = totalCost
                    )
                    repository.recordTransactionsAndDeductStock(listOf(tx), items)
                    postMessage("Transaksi kasir berhasil (${FormatUtils.formatRupiah(total)} · $paymentMethod).")
                }
            }
            _cartItems.value = emptyList()
        }
    }

    fun sendCartToMonitor(monitor: RentalMonitorEntity) {
        val items = _cartItems.value
        if (items.isEmpty()) return
        viewModelScope.launch {
            val current = BackupJsonCodec.decodeMonitorOrders(monitor.ordersJson).toMutableList()
            items.forEach { incoming ->
                val idx = current.indexOfFirst {
                    it.productId == incoming.productId && it.withAddon == incoming.withAddon
                }
                if (idx >= 0) {
                    val ex = current[idx]
                    current[idx] = ex.copy(quantity = ex.quantity + incoming.quantity)
                } else {
                    current.add(incoming)
                }
            }
            repository.updateMonitor(monitor.copy(ordersJson = BackupJsonCodec.encodeMonitorOrders(current)))
            _cartItems.value = emptyList()
            postMessage("${items.sumOf { it.quantity }} item dimasukkan ke tagihan ${monitor.name}.")
        }
    }

    // --- Kasbon Pelunasan ---

    fun settleKasbon(kasbon: KasbonEntity, paymentMethod: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val tx = CashTransactionEntity(
                id = "tx_${UUID.randomUUID()}",
                dateLabel = FormatUtils.todayDateLabel(now),
                timestampMillis = now,
                type = "INCOME",
                paymentMethod = paymentMethod,
                category = "Pelunasan Kasbon",
                title = "Lunas Kasbon · ${kasbon.customerName}",
                note = listOf(kasbon.title, kasbon.note).filter { it.isNotBlank() }.joinToString(" · "),
                amount = kasbon.amount,
                costAmount = kasbon.costAmount
            )
            repository.settleKasbon(kasbon, paymentMethod, tx)
            postMessage("Kasbon ${kasbon.customerName} lunas (${FormatUtils.formatRupiah(kasbon.amount)} · $paymentMethod).")
        }
    }

    fun deleteKasbon(kasbon: KasbonEntity) {
        viewModelScope.launch {
            repository.deleteKasbon(kasbon.id)
            postMessage("Kasbon ${kasbon.customerName} dihapus.")
        }
    }

    // --- Stock & Products Actions (with Add-on Ingredient Link) ---

    fun saveProduct(
        existingId: String?,
        name: String,
        category: String,
        buyPrice: Long,
        sellPrice: Long,
        stock: Int,
        addonName: String,
        addonPrice: Long,
        addonIngredientProductId: String,
        addonCostPrice: Long
    ) {
        viewModelScope.launch {
            val id = existingId ?: "prod_${UUID.randomUUID()}"
            val existing = uiState.value.products.firstOrNull { it.id == existingId }
            val sortOrder = existing?.sortOrder ?: (uiState.value.products.size + 1)
            repository.upsertProduct(
                ProductEntity(
                    id = id,
                    name = name.trim().uppercase(),
                    category = category,
                    buyPrice = buyPrice.coerceAtLeast(0L),
                    sellPrice = sellPrice.coerceAtLeast(0L),
                    stock = stock.coerceAtLeast(0),
                    addonName = addonName.trim(),
                    addonPrice = if (addonName.isBlank()) 0L else addonPrice.coerceAtLeast(0L),
                    sortOrder = sortOrder,
                    addonIngredientProductId = if (addonName.isBlank()) "" else addonIngredientProductId,
                    addonCostPrice = if (addonName.isBlank()) 0L else addonCostPrice.coerceAtLeast(0L),
                    totalSoldQty = existing?.totalSoldQty ?: 0
                )
            )
            postMessage("Produk ${name.trim().uppercase()} disimpan.")
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product.id, product.name)
            postMessage("Produk ${product.name} dihapus.")
        }
    }

    fun adjustStock(productId: String, delta: Int) {
        viewModelScope.launch { repository.adjustStock(productId, delta) }
    }

    fun setStock(productId: String, newStock: Int) {
        viewModelScope.launch {
            repository.setStock(productId, newStock)
            postMessage("SO stok fisik diperbarui menjadi $newStock.")
        }
    }

    // --- Cashbook & Transaction Correction Actions ---

    fun recordManualTransaction(
        type: String,
        paymentMethod: String,
        category: String,
        title: String,
        note: String,
        amount: Long
    ) {
        if (amount <= 0L) return
        val isExchange = type == "EXCHANGE"
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repository.upsertTransaction(
                CashTransactionEntity(
                    id = "tx_${UUID.randomUUID()}",
                    dateLabel = FormatUtils.todayDateLabel(now),
                    timestampMillis = now,
                    type = type,
                    paymentMethod = if (isExchange) "QRIS" else paymentMethod,
                    category = if (isExchange) "Tukar Cash" else category,
                    title = title.trim().ifBlank {
                        when (type) {
                            "EXPENSE" -> "Pengeluaran"
                            "EXCHANGE" -> "Tukar Cash"
                            else -> "Pemasukan"
                        }
                    },
                    note = note.trim(),
                    amount = amount
                )
            )
            postMessage(
                if (type == "EXCHANGE") "Tukar cash ${FormatUtils.formatRupiah(amount)} dicatat."
                else "Catatan kas disimpan (${FormatUtils.formatRupiah(amount)})."
            )
        }
    }

    fun correctTransaction(
        original: CashTransactionEntity,
        newType: String,
        newPaymentMethod: String,
        newCategory: String,
        newTitle: String,
        newNote: String,
        newAmount: Long,
        correctionReason: String
    ) {
        viewModelScope.launch {
            repository.upsertTransaction(
                original.copy(
                    type = newType,
                    paymentMethod = newPaymentMethod,
                    category = newCategory,
                    title = newTitle.trim().ifBlank { original.title },
                    note = newNote.trim(),
                    amount = newAmount.coerceAtLeast(0L),
                    isCorrected = true,
                    correctionReason = correctionReason.trim().ifBlank { "Koreksi nominal/rincian" }
                )
            )
            postMessage("Koreksi transaksi berhasil disimpan.")
        }
    }

    fun deleteTransaction(tx: CashTransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx.id)
            postMessage("Transaksi dihapus dari buku kas.")
        }
    }

    // --- Settings, Theme, Backup & Google Sheets Sync ---

    fun setThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch {
            repository.setThemeStyle(style)
            postMessage("Tema aktif: ${style.label}")
        }
    }

    fun saveSyncConfig(url: String, token: String) {
        viewModelScope.launch {
            repository.saveSyncConfig(url, token)
            postMessage("Pengaturan sinkronisasi Google Sheets disimpan.")
        }
    }

    fun savePs3Rates(rate1Hour: Long, rate2Hours: Long) {
        viewModelScope.launch {
            repository.savePs3RatesAndUpdateMonitors(rate1Hour, rate2Hours)
            postMessage(
                "Tarif PS3 disimpan: 1 jam ${FormatUtils.formatRupiah(rate1Hour)} · 2 jam ${FormatUtils.formatRupiah(rate2Hours)}."
            )
        }
    }

    // --- Cek & pasang update aplikasi (GitHub Releases) ---

    /** Cek diam-diam sekali per peluncuran; hanya memunculkan dialog kalau ada versi baru. */
    fun checkForUpdateOnStartup() {
        if (startupUpdateChecked) return
        startupUpdateChecked = true
        checkForUpdate(silent = true)
    }

    fun checkForUpdate(silent: Boolean = false) {
        val current = _updateState.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) return
        if (!silent) _updateState.value = UpdateUiState.Checking
        viewModelScope.launch {
            AppUpdater.fetchLatest()
                .onSuccess { info ->
                    val installed = AppUpdater.installedVersionCode(appContext)
                    _updateState.value = when {
                        info != null && info.versionCode > installed -> UpdateUiState.Available(info)
                        silent -> UpdateUiState.Idle
                        else -> UpdateUiState.UpToDate(AppUpdater.installedVersionName(appContext))
                    }
                }
                .onFailure { e ->
                    _updateState.value = if (silent) UpdateUiState.Idle
                    else UpdateUiState.Error("Gagal cek update: ${e.localizedMessage ?: "tidak ada koneksi"}")
                }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = when (val st = _updateState.value) {
            is UpdateUiState.Available -> st.info
            else -> return
        }
        if (!AppUpdater.canInstallPackages(appContext)) {
            AppUpdater.openInstallPermissionSettings(appContext)
            postMessage("Izinkan Alifia Station memasang aplikasi, lalu tekan Update lagi.")
            return
        }
        _updateState.value = UpdateUiState.Downloading(info, 0)
        viewModelScope.launch {
            AppUpdater.download(appContext, info) { percent ->
                _updateState.value = UpdateUiState.Downloading(info, percent)
            }.onSuccess { apk ->
                _updateState.value = UpdateUiState.Available(info)
                AppUpdater.installApk(appContext, apk)
            }.onFailure { e ->
                _updateState.value = UpdateUiState.Error("Gagal mengunduh: ${e.localizedMessage ?: "koneksi terputus"}")
            }
        }
    }

    fun addMissingStarterData() {
        viewModelScope.launch {
            val result = repository.addMissingStarterData()
            postMessage(result)
        }
    }

    fun prepareBackupJson(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val json = repository.exportBackupJson()
            onResult(json)
        }
    }

    fun restoreBackupFromJson(rawJson: String) {
        viewModelScope.launch {
            repository.restoreFromJson(rawJson)
                .onSuccess { postMessage(it) }
                .onFailure { postMessage("Gagal memulihkan JSON: ${it.localizedMessage ?: "Format tidak valid"}") }
        }
    }

    fun importArchiveFromJson(rawJson: String) {
        viewModelScope.launch {
            repository.importArchiveFromJson(rawJson)
                .onSuccess { postMessage(it) }
                .onFailure { postMessage("Gagal impor arsip: ${it.localizedMessage ?: "Format tidak valid"}") }
        }
    }

    fun syncPushToGoogleSheets() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            when (val res = repository.syncPushToGoogleSheets()) {
                is SyncResponse.PushSuccess -> postMessage(res.message)
                is SyncResponse.Error -> postMessage(res.message)
                else -> Unit
            }
            _isSyncing.value = false
        }
    }

    fun syncPullFromGoogleSheets() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            when (val res = repository.syncPullFromGoogleSheets()) {
                is SyncResponse.PullSuccess -> postMessage(res.message)
                is SyncResponse.Error -> postMessage(res.message)
                else -> Unit
            }
            _isSyncing.value = false
        }
    }

    private data class CoreBundle(
        val products: List<ProductEntity>,
        val monitors: List<RentalMonitorEntity>,
        val transactions: List<CashTransactionEntity>,
        val archive: List<ArchiveEntryEntity>,
        val kasbon: List<KasbonEntity>
    )

    private data class MetaBundle(
        val pendingEvents: List<SyncEventEntity>,
        val settings: AppSettings,
        val cart: List<MonitorOrderItem>,
        val isSyncing: Boolean,
        val isInitialized: Boolean
    )
}
