package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val buyPrice: Long,
    val sellPrice: Long,
    val stock: Int = 0,
    val addonName: String = "",
    val addonPrice: Long = 0L,
    val sortOrder: Int = 0,
    val addonIngredientProductId: String = "",
    val addonCostPrice: Long = 0L,
    val totalSoldQty: Int = 0
)

@Entity(tableName = "rental_monitors")
data class RentalMonitorEntity(
    @PrimaryKey val monitorId: Int,
    val name: String,
    val consoleType: String,
    val hourlyRate: Long,
    val isActive: Boolean = false,
    val isPrepaid: Boolean = true,
    val customerName: String = "",
    val startTimeMillis: Long = 0L,
    val durationMinutes: Int = 60,
    val prepaidAmount: Long = 0L,
    val ordersJson: String = "[]",
    val totalSessions: Int = 0,
    val totalRevenue: Long = 0L,
    val warnedFiveMin: Boolean = false,
    val notifiedTimeUp: Boolean = false
)

@Entity(tableName = "cash_transactions")
data class CashTransactionEntity(
    @PrimaryKey val id: String,
    val dateLabel: String,
    val timestampMillis: Long,
    val type: String,          // "INCOME", "EXPENSE", or "EXCHANGE" (tukar cash: QRIS masuk, tunai keluar, bukan omzet)
    val paymentMethod: String, // "TUNAI" or "QRIS"
    val category: String,      // "Rental", "Kasir", "Rental + Kasir", "Pelunasan Kasbon", "Operasional", "Belum dirinci"
    val title: String,
    val note: String = "",
    val amount: Long,
    val isCorrected: Boolean = false,
    val correctionReason: String = "",
    val isStarterData: Boolean = false,
    val costAmount: Long = 0L,
    val monitorId: Int = 0
)

@Entity(tableName = "archive_entries")
data class ArchiveEntryEntity(
    @PrimaryKey val id: String,
    val dateLabel: String,
    val source: String,
    val category: String,
    val description: String,
    val cashIn: Long = 0L,
    val qrisIn: Long = 0L,
    val expenseOut: Long = 0L
)

@Entity(tableName = "kasbon_entries")
data class KasbonEntity(
    @PrimaryKey val id: String,
    val customerName: String,
    val title: String,
    val note: String = "",
    val amount: Long,
    val costAmount: Long = 0L,
    val createdAtMillis: Long,
    val isSettled: Boolean = false,
    val settledAtMillis: Long = 0L,
    val settledMethod: String = ""
)

@Entity(tableName = "sync_events")
data class SyncEventEntity(
    @PrimaryKey val eventId: String,
    val entityType: String,   // "TX", "PRODUCT", "KASBON", "MONITOR"
    val entityId: String,
    val action: String,       // "UPSERT", "DELETE", "STOCK_ADJUST", "SETTLE"
    val summary: String,
    val payloadJson: String,
    val createdAtMillis: Long,
    val synced: Boolean = false
)

data class MonitorOrderItem(
    val productId: String,
    val productName: String,
    val unitPrice: Long,
    val quantity: Int,
    val withAddon: Boolean = false,
    val addonName: String = "",
    val addonPrice: Long = 0L,
    val unitBuyPrice: Long = 0L,
    val addonIngredientProductId: String = "",
    val addonCostPrice: Long = 0L
) {
    val lineUnitPrice: Long get() = unitPrice + if (withAddon && addonName.isNotBlank()) addonPrice else 0L
    val subtotal: Long get() = lineUnitPrice * quantity
    val lineUnitCost: Long get() = unitBuyPrice + if (withAddon && addonName.isNotBlank()) addonCostPrice else 0L
    val totalCost: Long get() = lineUnitCost * quantity
    val displayTitle: String
        get() = if (withAddon && addonName.isNotBlank()) "$productName + $addonName" else productName
}
