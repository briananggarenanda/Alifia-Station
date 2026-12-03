package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlifiaDao {

    // Products
    @Query("SELECT * FROM products ORDER BY sortOrder ASC, name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY sortOrder ASC, name ASC")
    suspend fun getProductsSnapshot(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProductsIfMissing(products: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceProducts(products: List<ProductEntity>)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProductById(id: String)

    @Query("DELETE FROM products")
    suspend fun clearProducts()

    @Query("UPDATE products SET stock = MAX(0, stock + :delta) WHERE id = :productId")
    suspend fun adjustProductStock(productId: String, delta: Int)

    @Query("UPDATE products SET totalSoldQty = totalSoldQty + :qty WHERE id = :productId")
    suspend fun incrementProductSoldQty(productId: String, qty: Int)

    @Query("UPDATE products SET stock = MAX(0, :newStock) WHERE id = :productId")
    suspend fun setProductStock(productId: String, newStock: Int)

    // Rental Monitors (6 monitors)
    @Query("SELECT * FROM rental_monitors ORDER BY monitorId ASC")
    fun observeMonitors(): Flow<List<RentalMonitorEntity>>

    @Query("SELECT * FROM rental_monitors ORDER BY monitorId ASC")
    suspend fun getMonitorsSnapshot(): List<RentalMonitorEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMonitorsIfMissing(monitors: List<RentalMonitorEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonitor(monitor: RentalMonitorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceMonitors(monitors: List<RentalMonitorEntity>)

    @Update
    suspend fun updateMonitor(monitor: RentalMonitorEntity)

    @Query("DELETE FROM rental_monitors")
    suspend fun clearMonitors()

    // Cashbook Transactions
    @Query("SELECT * FROM cash_transactions ORDER BY timestampMillis DESC, id DESC")
    fun observeTransactions(): Flow<List<CashTransactionEntity>>

    @Query("SELECT * FROM cash_transactions ORDER BY timestampMillis DESC, id DESC")
    suspend fun getTransactionsSnapshot(): List<CashTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: CashTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionsIfMissing(txs: List<CashTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceTransactions(txs: List<CashTransactionEntity>)

    @Query("DELETE FROM cash_transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: String)

    @Query("DELETE FROM cash_transactions")
    suspend fun clearTransactions()

    // Archive Entries (Maboek v1.3)
    @Query("SELECT * FROM archive_entries ORDER BY dateLabel DESC, id DESC")
    fun observeArchiveEntries(): Flow<List<ArchiveEntryEntity>>

    @Query("SELECT * FROM archive_entries ORDER BY dateLabel DESC, id DESC")
    suspend fun getArchiveSnapshot(): List<ArchiveEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceArchiveEntries(entries: List<ArchiveEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArchiveEntriesIfMissing(entries: List<ArchiveEntryEntity>)

    @Query("DELETE FROM archive_entries")
    suspend fun clearArchiveEntries()

    // Kasbon (Customer Credit / Piutang)
    @Query("SELECT * FROM kasbon_entries ORDER BY isSettled ASC, createdAtMillis DESC")
    fun observeKasbon(): Flow<List<KasbonEntity>>

    @Query("SELECT * FROM kasbon_entries ORDER BY isSettled ASC, createdAtMillis DESC")
    suspend fun getKasbonSnapshot(): List<KasbonEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertKasbon(entry: KasbonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replaceKasbon(entries: List<KasbonEntity>)

    @Query("DELETE FROM kasbon_entries WHERE id = :id")
    suspend fun deleteKasbonById(id: String)

    @Query("DELETE FROM kasbon_entries")
    suspend fun clearKasbon()

    // Event-based Sync Outbox
    @Query("SELECT * FROM sync_events WHERE synced = 0 ORDER BY createdAtMillis ASC")
    fun observePendingSyncEvents(): Flow<List<SyncEventEntity>>

    @Query("SELECT * FROM sync_events WHERE synced = 0 ORDER BY createdAtMillis ASC")
    suspend fun getPendingSyncEventsSnapshot(): List<SyncEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncEvent(event: SyncEventEntity)

    @Query("UPDATE sync_events SET synced = 1 WHERE eventId IN (:eventIds)")
    suspend fun markSyncEventsSynced(eventIds: List<String>)

    @Query("DELETE FROM sync_events WHERE synced = 1")
    suspend fun pruneSyncedEvents()

    @Transaction
    suspend fun replaceAllBackupData(
        products: List<ProductEntity>,
        monitors: List<RentalMonitorEntity>,
        transactions: List<CashTransactionEntity>,
        archiveEntries: List<ArchiveEntryEntity>,
        kasbonEntries: List<KasbonEntity>
    ) {
        clearProducts()
        replaceProducts(products)
        if (monitors.isNotEmpty()) {
            clearMonitors()
            replaceMonitors(monitors)
        }
        clearTransactions()
        replaceTransactions(transactions)
        if (archiveEntries.isNotEmpty()) {
            clearArchiveEntries()
            replaceArchiveEntries(archiveEntries)
        }
        clearKasbon()
        if (kasbonEntries.isNotEmpty()) {
            replaceKasbon(kasbonEntries)
        }
    }
}
