package com.example.data.sync

import com.example.data.local.ArchiveEntryEntity
import com.example.data.local.CashTransactionEntity
import com.example.data.local.KasbonEntity
import com.example.data.local.MonitorOrderItem
import com.example.data.local.ProductEntity
import com.example.data.local.RentalMonitorEntity
import com.example.data.local.SyncEventEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class BackupPayload(
    val appVersion: String = "1.2.0",
    val revision: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val products: List<ProductEntity>,
    val monitors: List<RentalMonitorEntity>,
    val transactions: List<CashTransactionEntity>,
    val archiveEntries: List<ArchiveEntryEntity>,
    val kasbonEntries: List<KasbonEntity> = emptyList()
)

object BackupJsonCodec {

    fun encodeMonitorOrders(items: List<MonitorOrderItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("productId", item.productId)
                    put("productName", item.productName)
                    put("unitPrice", item.unitPrice)
                    put("quantity", item.quantity)
                    put("withAddon", item.withAddon)
                    put("addonName", item.addonName)
                    put("addonPrice", item.addonPrice)
                    put("unitBuyPrice", item.unitBuyPrice)
                    put("addonIngredientProductId", item.addonIngredientProductId)
                    put("addonCostPrice", item.addonCostPrice)
                }
            )
        }
        return arr.toString()
    }

    fun decodeMonitorOrders(json: String?): List<MonitorOrderItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        MonitorOrderItem(
                            productId = o.optString("productId", ""),
                            productName = o.optString("productName", ""),
                            unitPrice = o.optLong("unitPrice", 0L),
                            quantity = o.optInt("quantity", 1),
                            withAddon = o.optBoolean("withAddon", false),
                            addonName = o.optString("addonName", ""),
                            addonPrice = o.optLong("addonPrice", 0L),
                            unitBuyPrice = o.optLong("unitBuyPrice", 0L),
                            addonIngredientProductId = o.optString("addonIngredientProductId", ""),
                            addonCostPrice = o.optLong("addonCostPrice", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSyncEvents(events: List<SyncEventEntity>): JSONArray {
        val arr = JSONArray()
        events.forEach { ev ->
            arr.put(
                JSONObject().apply {
                    put("eventId", ev.eventId)
                    put("entityType", ev.entityType)
                    put("entityId", ev.entityId)
                    put("action", ev.action)
                    put("summary", ev.summary)
                    put("payloadJson", ev.payloadJson)
                    put("createdAtMillis", ev.createdAtMillis)
                }
            )
        }
        return arr
    }

    fun encodeBackup(payload: BackupPayload): String {
        val root = JSONObject().apply {
            put("app", "Alifia Station")
            put("version", payload.appVersion)
            put("revision", payload.revision)
            put("exportedAtMillis", payload.exportedAtMillis)

            val prodArr = JSONArray()
            payload.products.forEach { p ->
                prodArr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("category", p.category)
                        put("buyPrice", p.buyPrice)
                        put("sellPrice", p.sellPrice)
                        put("stock", p.stock)
                        put("addonName", p.addonName)
                        put("addonPrice", p.addonPrice)
                        put("sortOrder", p.sortOrder)
                        put("addonIngredientProductId", p.addonIngredientProductId)
                        put("addonCostPrice", p.addonCostPrice)
                        put("totalSoldQty", p.totalSoldQty)
                    }
                )
            }
            put("products", prodArr)

            val monArr = JSONArray()
            payload.monitors.forEach { m ->
                monArr.put(
                    JSONObject().apply {
                        put("monitorId", m.monitorId)
                        put("name", m.name)
                        put("consoleType", m.consoleType)
                        put("hourlyRate", m.hourlyRate)
                        put("isActive", m.isActive)
                        put("isPrepaid", m.isPrepaid)
                        put("customerName", m.customerName)
                        put("startTimeMillis", m.startTimeMillis)
                        put("durationMinutes", m.durationMinutes)
                        put("prepaidAmount", m.prepaidAmount)
                        put("ordersJson", m.ordersJson)
                        put("totalSessions", m.totalSessions)
                        put("totalRevenue", m.totalRevenue)
                    }
                )
            }
            put("monitors", monArr)

            val txArr = JSONArray()
            payload.transactions.forEach { t ->
                txArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("dateLabel", t.dateLabel)
                        put("timestampMillis", t.timestampMillis)
                        put("type", t.type)
                        put("paymentMethod", t.paymentMethod)
                        put("category", t.category)
                        put("title", t.title)
                        put("note", t.note)
                        put("amount", t.amount)
                        put("isCorrected", t.isCorrected)
                        put("correctionReason", t.correctionReason)
                        put("isStarterData", t.isStarterData)
                        put("costAmount", t.costAmount)
                        put("monitorId", t.monitorId)
                    }
                )
            }
            put("transactions", txArr)

            val kasbonArr = JSONArray()
            payload.kasbonEntries.forEach { k ->
                kasbonArr.put(
                    JSONObject().apply {
                        put("id", k.id)
                        put("customerName", k.customerName)
                        put("title", k.title)
                        put("note", k.note)
                        put("amount", k.amount)
                        put("costAmount", k.costAmount)
                        put("createdAtMillis", k.createdAtMillis)
                        put("isSettled", k.isSettled)
                        put("settledAtMillis", k.settledAtMillis)
                        put("settledMethod", k.settledMethod)
                    }
                )
            }
            put("kasbonEntries", kasbonArr)

            val archArr = JSONArray()
            payload.archiveEntries.forEach { a ->
                archArr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("dateLabel", a.dateLabel)
                        put("source", a.source)
                        put("category", a.category)
                        put("description", a.description)
                        put("cashIn", a.cashIn)
                        put("qrisIn", a.qrisIn)
                        put("expenseOut", a.expenseOut)
                    }
                )
            }
            put("archiveEntries", archArr)
        }
        return root.toString(2)
    }

    fun decodeBackup(rawJson: String): BackupPayload {
        val root = JSONObject(rawJson)
        val dataObj = root.optJSONObject("data") ?: root

        val revision = root.optInt("revision", dataObj.optInt("revision", 1))
        val version = dataObj.optString("version", "1.2.0")

        val products = mutableListOf<ProductEntity>()
        val prodArr = dataObj.optJSONArray("products") ?: dataObj.optJSONArray("produk")
        if (prodArr != null) {
            for (i in 0 until prodArr.length()) {
                val o = prodArr.optJSONObject(i) ?: continue
                products.add(
                    ProductEntity(
                        id = o.optString("id", "prod_${UUID.randomUUID()}"),
                        name = o.optString("name", o.optString("nama", "Produk")),
                        category = o.optString("category", o.optString("kategori", "Lainnya")),
                        buyPrice = o.optLong("buyPrice", o.optLong("hargaBeli", 0L)),
                        sellPrice = o.optLong("sellPrice", o.optLong("hargaJual", 0L)),
                        stock = o.optInt("stock", o.optInt("stok", 0)),
                        addonName = o.optString("addonName", ""),
                        addonPrice = o.optLong("addonPrice", 0L),
                        sortOrder = o.optInt("sortOrder", i + 1),
                        addonIngredientProductId = o.optString("addonIngredientProductId", ""),
                        addonCostPrice = o.optLong("addonCostPrice", 0L),
                        totalSoldQty = o.optInt("totalSoldQty", 0)
                    )
                )
            }
        }

        val monitors = mutableListOf<RentalMonitorEntity>()
        val monArr = dataObj.optJSONArray("monitors")
        if (monArr != null) {
            for (i in 0 until monArr.length()) {
                val o = monArr.optJSONObject(i) ?: continue
                monitors.add(
                    RentalMonitorEntity(
                        monitorId = o.optInt("monitorId", i + 1),
                        name = o.optString("name", "TV 0${i + 1}"),
                        consoleType = o.optString("consoleType", "PS3"),
                        hourlyRate = o.optLong("hourlyRate", 6000L),
                        isActive = o.optBoolean("isActive", false),
                        isPrepaid = o.optBoolean("isPrepaid", true),
                        customerName = o.optString("customerName", ""),
                        startTimeMillis = o.optLong("startTimeMillis", 0L),
                        durationMinutes = o.optInt("durationMinutes", 60),
                        prepaidAmount = o.optLong("prepaidAmount", 0L),
                        ordersJson = o.optString("ordersJson", "[]"),
                        totalSessions = o.optInt("totalSessions", 0),
                        totalRevenue = o.optLong("totalRevenue", 0L)
                    )
                )
            }
        }

        val transactions = mutableListOf<CashTransactionEntity>()
        val txArr = dataObj.optJSONArray("transactions") ?: dataObj.optJSONArray("transaksi")
        if (txArr != null) {
            for (i in 0 until txArr.length()) {
                val o = txArr.optJSONObject(i) ?: continue
                transactions.add(
                    CashTransactionEntity(
                        id = o.optString("id", "tx_${UUID.randomUUID()}"),
                        dateLabel = o.optString("dateLabel", o.optString("tanggal", "2026-12-03")),
                        timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                        type = o.optString("type", "INCOME").uppercase(),
                        paymentMethod = o.optString("paymentMethod", "TUNAI").uppercase(),
                        category = o.optString("category", "Belum dirinci"),
                        title = o.optString("title", o.optString("keterangan", "Transaksi")),
                        note = o.optString("note", o.optString("catatan", "")),
                        amount = o.optLong("amount", o.optLong("nominal", 0L)),
                        isCorrected = o.optBoolean("isCorrected", false),
                        correctionReason = o.optString("correctionReason", ""),
                        isStarterData = o.optBoolean("isStarterData", false),
                        costAmount = o.optLong("costAmount", 0L),
                        monitorId = o.optInt("monitorId", 0)
                    )
                )
            }
        }

        val kasbonEntries = mutableListOf<KasbonEntity>()
        val kasbonArr = dataObj.optJSONArray("kasbonEntries") ?: dataObj.optJSONArray("kasbon")
        if (kasbonArr != null) {
            for (i in 0 until kasbonArr.length()) {
                val o = kasbonArr.optJSONObject(i) ?: continue
                kasbonEntries.add(
                    KasbonEntity(
                        id = o.optString("id", "kb_${UUID.randomUUID()}"),
                        customerName = o.optString("customerName", "Pelanggan"),
                        title = o.optString("title", "Kasbon"),
                        note = o.optString("note", ""),
                        amount = o.optLong("amount", 0L),
                        costAmount = o.optLong("costAmount", 0L),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                        isSettled = o.optBoolean("isSettled", false),
                        settledAtMillis = o.optLong("settledAtMillis", 0L),
                        settledMethod = o.optString("settledMethod", "")
                    )
                )
            }
        }

        val archiveEntries = mutableListOf<ArchiveEntryEntity>()
        val archArr = dataObj.optJSONArray("archiveEntries") ?: dataObj.optJSONArray("arsip")
        if (archArr != null) {
            for (i in 0 until archArr.length()) {
                val o = archArr.optJSONObject(i) ?: continue
                archiveEntries.add(
                    ArchiveEntryEntity(
                        id = o.optString("id", "arch_${i + 1}_${UUID.randomUUID()}"),
                        dateLabel = o.optString("dateLabel", o.optString("tanggal", "")),
                        source = o.optString("source", "Maboek v1.3 · Pemasukan ps.xlsx"),
                        category = o.optString("category", o.optString("kategori", "Arsip Kas")),
                        description = o.optString("description", o.optString("keterangan", "")),
                        cashIn = o.optLong("cashIn", o.optLong("tunai", 0L)),
                        qrisIn = o.optLong("qrisIn", o.optLong("qris", 0L)),
                        expenseOut = o.optLong("expenseOut", o.optLong("pengeluaran", 0L))
                    )
                )
            }
        }

        return BackupPayload(
            appVersion = version,
            revision = revision,
            products = products,
            monitors = monitors,
            transactions = transactions,
            archiveEntries = archiveEntries,
            kasbonEntries = kasbonEntries
        )
    }
}
