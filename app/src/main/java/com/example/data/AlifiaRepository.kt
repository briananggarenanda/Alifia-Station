package com.example.data

import com.example.data.local.AlifiaDao
import com.example.data.local.ArchiveEntryEntity
import com.example.data.local.CashTransactionEntity
import com.example.data.local.KasbonEntity
import com.example.data.local.MonitorOrderItem
import com.example.data.local.ProductEntity
import com.example.data.local.RentalMonitorEntity
import com.example.data.local.StarterDataProvider
import com.example.data.local.SyncEventEntity
import com.example.data.prefs.AppSettings
import com.example.data.prefs.AppSettingsStore
import com.example.data.sync.BackupJsonCodec
import com.example.data.sync.BackupPayload
import com.example.data.sync.GoogleSheetsSyncClient
import com.example.data.sync.SyncResponse
import com.example.ui.theme.AppThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID

class AlifiaRepository(
    private val dao: AlifiaDao,
    private val settingsStore: AppSettingsStore,
    private val syncClient: GoogleSheetsSyncClient = GoogleSheetsSyncClient()
) {
    val productsFlow: Flow<List<ProductEntity>> = dao.observeProducts()
    val monitorsFlow: Flow<List<RentalMonitorEntity>> = dao.observeMonitors()
    val transactionsFlow: Flow<List<CashTransactionEntity>> = dao.observeTransactions()
    val archiveFlow: Flow<List<ArchiveEntryEntity>> = dao.observeArchiveEntries()
    val kasbonFlow: Flow<List<KasbonEntity>> = dao.observeKasbon()
    val pendingSyncEventsFlow: Flow<List<SyncEventEntity>> = dao.observePendingSyncEvents()
    val settingsFlow: Flow<AppSettings> = settingsStore.settingsFlow

    suspend fun ensureInitialized() {
        val existingMonitors = dao.getMonitorsSnapshot()
        val settings = settingsStore.settingsFlow.first()
        if (existingMonitors.isEmpty()) {
            dao.insertMonitorsIfMissing(StarterDataProvider.starterMonitors())
            settingsStore.markPs3PricingMigrated()
        } else if (!settings.ps3PricingMigrated) {
            // Migrate existing TV 01–TV 06 units to PS3 with Rp6.000/jam default
            existingMonitors.forEach { mon ->
                dao.upsertMonitor(
                    mon.copy(
                        consoleType = "PS3",
                        hourlyRate = if (mon.isActive) mon.hourlyRate else settings.ratePs3
                    )
                )
            }
            settingsStore.markPs3PricingMigrated()
        }
        if (!settings.starterSeeded) {
            val existingProducts = dao.getProductsSnapshot()
            val existingTx = dao.getTransactionsSnapshot()
            if (existingProducts.isEmpty()) {
                dao.insertProductsIfMissing(StarterDataProvider.starterProducts())
            }
            if (existingTx.isEmpty()) {
                dao.insertTransactionsIfMissing(StarterDataProvider.starterCashSummary())
            }
            settingsStore.markStarterSeeded()
        } else {
            // Ensure TELUR ingredient product exists when upgrading from v1
            dao.insertProductsIfMissing(
                StarterDataProvider.starterProducts().filter { it.id == StarterDataProvider.ID_TELUR }
            )
            // Link default ingredient IDs on starter Indomie/G.Day if still blank
            val existing = dao.getProductsSnapshot()
            existing.forEach { prod ->
                if (prod.addonName.equals("Telur", true) && prod.addonIngredientProductId.isBlank()) {
                    dao.upsertProduct(
                        prod.copy(
                            addonIngredientProductId = StarterDataProvider.ID_TELUR,
                            addonCostPrice = if (prod.addonCostPrice > 0L) prod.addonCostPrice else 2500L
                        )
                    )
                } else if (prod.addonName.equals("Es", true) && prod.addonIngredientProductId.isBlank()) {
                    dao.upsertProduct(
                        prod.copy(
                            addonIngredientProductId = StarterDataProvider.ID_ES_BATU,
                            addonCostPrice = if (prod.addonCostPrice > 0L) prod.addonCostPrice else 500L
                        )
                    )
                }
            }
        }
    }

    private suspend fun enqueueEvent(
        entityType: String,
        entityId: String,
        action: String,
        summary: String,
        payloadJson: String = "{}"
    ) {
        dao.insertSyncEvent(
            SyncEventEntity(
                eventId = "ev_${UUID.randomUUID()}",
                entityType = entityType,
                entityId = entityId,
                action = action,
                summary = summary,
                payloadJson = payloadJson,
                createdAtMillis = System.currentTimeMillis(),
                synced = false
            )
        )
    }

    suspend fun addMissingStarterData(): String {
        val beforeProducts = dao.getProductsSnapshot().size
        val beforeTx = dao.getTransactionsSnapshot().size
        dao.insertProductsIfMissing(StarterDataProvider.starterProducts())
        dao.insertMonitorsIfMissing(StarterDataProvider.starterMonitors())
        dao.insertTransactionsIfMissing(StarterDataProvider.starterCashSummary())
        settingsStore.markStarterSeeded()
        val addedProducts = (dao.getProductsSnapshot().size - beforeProducts).coerceAtLeast(0)
        val addedTx = (dao.getTransactionsSnapshot().size - beforeTx).coerceAtLeast(0)
        return if (addedProducts == 0 && addedTx == 0) {
            "Semua produk & ringkasan kas awal sudah tersedia."
        } else {
            "Ditambahkan $addedProducts produk dan $addedTx catatan kas awal."
        }
    }

    suspend fun upsertProduct(product: ProductEntity) {
        dao.upsertProduct(product)
        enqueueEvent("PRODUCT", product.id, "UPSERT", "Produk ${product.name} (Stok ${product.stock})")
    }

    suspend fun deleteProduct(productId: String, name: String) {
        dao.deleteProductById(productId)
        enqueueEvent("PRODUCT", productId, "DELETE", "Hapus produk $name")
    }

    suspend fun adjustStock(productId: String, delta: Int) {
        dao.adjustProductStock(productId, delta)
        enqueueEvent("PRODUCT", productId, "STOCK_ADJUST", "Ubah stok $productId (${if (delta >= 0) "+$delta" else "$delta"})")
    }

    suspend fun setStock(productId: String, stock: Int) {
        dao.setProductStock(productId, stock)
        enqueueEvent("PRODUCT", productId, "STOCK_OPNAME", "SO stok $productId = $stock")
    }

    suspend fun updateMonitor(monitor: RentalMonitorEntity) = dao.upsertMonitor(monitor)

    /**
     * Deducts stock for sold items AND automatically deducts linked add-on ingredient stock
     * (e.g. INDOMIE + Telur deducts both INDOMIE and TELUR; G.DAY MERAH + Es deducts both G.DAY and ES BATU CUP).
     */
    suspend fun deductSoldItemsStock(soldItems: List<MonitorOrderItem>) {
        soldItems.forEach { item ->
            if (item.productId.isNotBlank() && item.quantity > 0) {
                dao.adjustProductStock(item.productId, -item.quantity)
                dao.incrementProductSoldQty(item.productId, item.quantity)
            }
            if (item.withAddon && item.addonIngredientProductId.isNotBlank() && item.quantity > 0) {
                dao.adjustProductStock(item.addonIngredientProductId, -item.quantity)
                dao.incrementProductSoldQty(item.addonIngredientProductId, item.quantity)
            }
        }
    }

    suspend fun recordTransactionsAndDeductStock(
        txList: List<CashTransactionEntity>,
        soldItems: List<MonitorOrderItem> = emptyList()
    ) {
        txList.forEach { tx ->
            dao.upsertTransaction(tx)
            enqueueEvent("TX", tx.id, "UPSERT", "${tx.title} (${tx.paymentMethod} Rp${tx.amount})")
        }
        if (soldItems.isNotEmpty()) {
            deductSoldItemsStock(soldItems)
        }
    }

    suspend fun recordKasbonAndDeductStock(
        kasbon: KasbonEntity,
        soldItems: List<MonitorOrderItem> = emptyList()
    ) {
        dao.upsertKasbon(kasbon)
        enqueueEvent("KASBON", kasbon.id, "UPSERT", "Kasbon ${kasbon.customerName}: Rp${kasbon.amount}")
        if (soldItems.isNotEmpty()) {
            deductSoldItemsStock(soldItems)
        }
    }

    suspend fun settleKasbon(
        kasbon: KasbonEntity,
        paymentMethod: String,
        cashTx: CashTransactionEntity
    ) {
        val updated = kasbon.copy(
            isSettled = true,
            settledAtMillis = cashTx.timestampMillis,
            settledMethod = paymentMethod
        )
        dao.upsertKasbon(updated)
        dao.upsertTransaction(cashTx)
        enqueueEvent("KASBON", kasbon.id, "SETTLE", "Lunas kasbon ${kasbon.customerName} ($paymentMethod Rp${kasbon.amount})")
    }

    suspend fun deleteKasbon(id: String) {
        dao.deleteKasbonById(id)
        enqueueEvent("KASBON", id, "DELETE", "Hapus kasbon $id")
    }

    suspend fun upsertTransaction(tx: CashTransactionEntity) {
        dao.upsertTransaction(tx)
        enqueueEvent("TX", tx.id, "UPSERT", "${tx.title} (Rp${tx.amount})")
    }

    suspend fun deleteTransaction(id: String) {
        dao.deleteTransactionById(id)
        enqueueEvent("TX", id, "DELETE", "Hapus transaksi $id")
    }

    suspend fun setThemeStyle(style: AppThemeStyle) = settingsStore.setThemeStyle(style)
    suspend fun saveSyncConfig(url: String, token: String) = settingsStore.saveSyncConfig(url, token)

    suspend fun savePs3RatesAndUpdateMonitors(rate1Hour: Long, rate2Hours: Long) {
        val safe1h = rate1Hour.coerceAtLeast(1000L)
        val safe2h = rate2Hours.coerceAtLeast(safe1h)
        settingsStore.savePs3Rates(safe1h, safe2h)
        val monitors = dao.getMonitorsSnapshot()
        monitors.forEach { mon ->
            dao.upsertMonitor(
                mon.copy(
                    consoleType = "PS3",
                    hourlyRate = if (mon.isActive) mon.hourlyRate else safe1h
                )
            )
        }
    }

    suspend fun exportBackupJson(): String {
        val settings = settingsStore.settingsFlow.first()
        val payload = BackupPayload(
            appVersion = "1.2.0",
            revision = settings.syncRevision,
            exportedAtMillis = System.currentTimeMillis(),
            products = dao.getProductsSnapshot(),
            monitors = dao.getMonitorsSnapshot(),
            transactions = dao.getTransactionsSnapshot(),
            archiveEntries = dao.getArchiveSnapshot(),
            kasbonEntries = dao.getKasbonSnapshot()
        )
        return BackupJsonCodec.encodeBackup(payload)
    }

    suspend fun restoreFromJson(rawJson: String): Result<String> = runCatching {
        val payload = BackupJsonCodec.decodeBackup(rawJson)
        val monitorsToUse = payload.monitors.ifEmpty { StarterDataProvider.starterMonitors() }
        dao.replaceAllBackupData(
            products = payload.products,
            monitors = monitorsToUse,
            transactions = payload.transactions,
            archiveEntries = payload.archiveEntries,
            kasbonEntries = payload.kasbonEntries
        )
        settingsStore.updateSyncResult(
            revision = payload.revision,
            status = "Dipulihkan dari JSON (${payload.products.size} produk, ${payload.transactions.size} kas)",
            timestampMillis = System.currentTimeMillis()
        )
        "Pemulihan berhasil: ${payload.products.size} produk, ${payload.transactions.size} kas, ${payload.kasbonEntries.size} kasbon, ${payload.archiveEntries.size} arsip."
    }

    suspend fun importArchiveFromJson(rawJson: String): Result<String> = runCatching {
        val payload = BackupJsonCodec.decodeBackup(rawJson)
        if (payload.archiveEntries.isEmpty()) {
            error("File JSON tidak berisi array 'archiveEntries' atau 'arsip'.")
        }
        dao.insertArchiveEntriesIfMissing(payload.archiveEntries)
        "Berhasil mengimpor ${payload.archiveEntries.size} entri arsip Maboek v1.3."
    }

    suspend fun syncPushToGoogleSheets(): SyncResponse {
        val settings = settingsStore.settingsFlow.first()
        val pendingEvents = dao.getPendingSyncEventsSnapshot()
        val payloadJson = exportBackupJson()
        val response = syncClient.pushBackupWithEvents(
            syncUrl = settings.syncUrl,
            token = settings.syncToken,
            revision = settings.syncRevision,
            payloadJson = payloadJson,
            pendingEvents = pendingEvents
        )
        if (response is SyncResponse.PushSuccess) {
            if (pendingEvents.isNotEmpty()) {
                dao.markSyncEventsSynced(pendingEvents.map { it.eventId })
                dao.pruneSyncedEvents()
            }
            settingsStore.updateSyncResult(
                revision = response.newRevision,
                status = response.message,
                timestampMillis = System.currentTimeMillis()
            )
        }
        return response
    }

    suspend fun syncPullFromGoogleSheets(): SyncResponse {
        val settings = settingsStore.settingsFlow.first()
        val response = syncClient.pullBackup(
            syncUrl = settings.syncUrl,
            token = settings.syncToken
        )
        if (response is SyncResponse.PullSuccess) {
            val payload = response.payload
            val monitorsToUse = payload.monitors.ifEmpty {
                dao.getMonitorsSnapshot().ifEmpty { StarterDataProvider.starterMonitors() }
            }
            dao.replaceAllBackupData(
                products = payload.products.ifEmpty { dao.getProductsSnapshot() },
                monitors = monitorsToUse,
                transactions = payload.transactions,
                archiveEntries = payload.archiveEntries,
                kasbonEntries = payload.kasbonEntries
            )
            settingsStore.updateSyncResult(
                revision = payload.revision,
                status = response.message,
                timestampMillis = System.currentTimeMillis()
            )
        }
        return response
    }
}
