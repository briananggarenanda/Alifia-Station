package com.example.data.local

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StarterDataProvider {

    const val STARTER_DATE_LABEL = "2026-12-03"
    private const val STARTER_BASE_MILLIS = 1796281200000L // 2026-12-03

    const val ID_TELUR = "prod_21_telur_bahan"
    const val ID_ES_BATU = "prod_20_es_batu"

    /**
     * 20 starter products (plus TELUR ingredient item for Indomie add-on stock linking)
     * with reference buy price, sell price, zero initial stock, and linked add-on stock:
     * - INDOMIE / INDOMIE GORENG (+Telur Rp5.000, modal Rp2.500 -> cuts TELUR stock)
     * - G.DAY MERAH / dll (+Es Rp1.000, modal Rp500 -> cuts ES BATU CUP stock)
     */
    fun starterProducts(): List<ProductEntity> = listOf(
        ProductEntity(
            id = "prod_01_indomie",
            name = "INDOMIE",
            category = "Makanan",
            buyPrice = 3500L,
            sellPrice = 7000L,
            stock = 0,
            addonName = "Telur",
            addonPrice = 5000L,
            sortOrder = 1,
            addonIngredientProductId = ID_TELUR,
            addonCostPrice = 2500L
        ),
        ProductEntity(
            id = "prod_02_indomie_goreng",
            name = "INDOMIE GORENG",
            category = "Makanan",
            buyPrice = 3500L,
            sellPrice = 7000L,
            stock = 0,
            addonName = "Telur",
            addonPrice = 5000L,
            sortOrder = 2,
            addonIngredientProductId = ID_TELUR,
            addonCostPrice = 2500L
        ),
        ProductEntity(
            id = "prod_03_gday_merah",
            name = "G.DAY MERAH",
            category = "Minuman",
            buyPrice = 2000L,
            sellPrice = 5000L,
            stock = 0,
            addonName = "Es",
            addonPrice = 1000L,
            sortOrder = 3,
            addonIngredientProductId = ID_ES_BATU,
            addonCostPrice = 500L
        ),
        ProductEntity(
            id = "prod_04_gday_capp",
            name = "G.DAY CAPPUCCINO",
            category = "Minuman",
            buyPrice = 2500L,
            sellPrice = 6000L,
            stock = 0,
            addonName = "Es",
            addonPrice = 1000L,
            sortOrder = 4,
            addonIngredientProductId = ID_ES_BATU,
            addonCostPrice = 500L
        ),
        ProductEntity("prod_05_kapal_api", "KAPAL API", "Minuman", 1800L, 4000L, 0, "", 0L, 5),
        ProductEntity("prod_06_kopi_abc", "KOPI ABC SUSU", "Minuman", 2000L, 5000L, 0, "Es", 1000L, 6, ID_ES_BATU, 500L),
        ProductEntity("prod_07_nutrisari", "NUTRISARI", "Minuman", 1700L, 4000L, 0, "Es", 1000L, 7, ID_ES_BATU, 500L),
        ProductEntity("prod_08_es_teh", "ES TEH MANIS", "Minuman", 1500L, 4000L, 0, "", 0L, 8),
        ProductEntity("prod_09_teh_pucuk", "TEH PUCUK", "Minuman", 3200L, 5000L, 0, "", 0L, 9),
        ProductEntity("prod_10_le_minerale", "LE MINERALE 600ML", "Minuman", 2800L, 5000L, 0, "", 0L, 10),
        ProductEntity("prod_11_aqua_gelas", "AQUA GELAS", "Minuman", 700L, 1500L, 0, "", 0L, 11),
        ProductEntity("prod_12_floridina", "FLORIDINA", "Minuman", 3000L, 5000L, 0, "", 0L, 12),
        ProductEntity("prod_13_mizone", "MIZONE", "Minuman", 4200L, 6000L, 0, "", 0L, 13),
        ProductEntity("prod_14_extra_joss", "EXTRA JOSS SUSU", "Minuman", 3000L, 6000L, 0, "", 0L, 14),
        ProductEntity("prod_15_kuku_bima", "KUKU BIMA SUSU", "Minuman", 3000L, 6000L, 0, "", 0L, 15),
        ProductEntity("prod_16_pop_mie", "POP MIE", "Makanan", 5200L, 8000L, 0, "", 0L, 16),
        ProductEntity("prod_17_roti_aoka", "ROTI AOKA", "Makanan", 2200L, 4000L, 0, "", 0L, 17),
        ProductEntity("prod_18_kacang_garuda", "KACANG GARUDA", "Snack & Lainnya", 1500L, 3000L, 0, "", 0L, 18),
        ProductEntity("prod_19_chitato", "CHITATO MINI", "Snack & Lainnya", 2500L, 5000L, 0, "", 0L, 19),
        ProductEntity(ID_ES_BATU, "ES BATU CUP", "Bahan Add-on", 500L, 1000L, 0, "", 0L, 20),
        ProductEntity(ID_TELUR, "TELUR (ADD-ON)", "Bahan Add-on", 2500L, 5000L, 0, "", 0L, 21)
    )

    fun starterMonitors(): List<RentalMonitorEntity> = listOf(
        RentalMonitorEntity(1, "TV 01", RentalPricing.DEFAULT_CONSOLE, RentalPricing.DEFAULT_RATE_1_HOUR),
        RentalMonitorEntity(2, "TV 02", RentalPricing.DEFAULT_CONSOLE, RentalPricing.DEFAULT_RATE_1_HOUR),
        RentalMonitorEntity(3, "TV 03", RentalPricing.DEFAULT_CONSOLE, RentalPricing.DEFAULT_RATE_1_HOUR),
        RentalMonitorEntity(4, "TV 04", RentalPricing.DEFAULT_CONSOLE, RentalPricing.DEFAULT_RATE_1_HOUR),
        RentalMonitorEntity(5, "TV 05", RentalPricing.DEFAULT_CONSOLE, RentalPricing.DEFAULT_RATE_1_HOUR),
        RentalMonitorEntity(6, "TV 06", RentalPricing.DEFAULT_CONSOLE, RentalPricing.DEFAULT_RATE_1_HOUR)
    )

    fun starterCashSummary(): List<CashTransactionEntity> = listOf(
        CashTransactionEntity(
            id = "init_20261203_tunai",
            dateLabel = STARTER_DATE_LABEL,
            timestampMillis = STARTER_BASE_MILLIS + 3000L,
            type = "INCOME",
            paymentMethod = "TUNAI",
            category = "Belum dirinci",
            title = "Ringkasan Pemasukan Tunai (3 Des 2026)",
            note = "Saldo awal ringkasan kas 3 Desember 2026",
            amount = 110_000L,
            isStarterData = true
        ),
        CashTransactionEntity(
            id = "init_20261203_qris",
            dateLabel = STARTER_DATE_LABEL,
            timestampMillis = STARTER_BASE_MILLIS + 2000L,
            type = "INCOME",
            paymentMethod = "QRIS",
            category = "Belum dirinci",
            title = "Ringkasan Pemasukan QRIS (3 Des 2026)",
            note = "Saldo awal ringkasan QRIS 3 Desember 2026",
            amount = 80_000L,
            isStarterData = true
        ),
        CashTransactionEntity(
            id = "init_20261203_keluar",
            dateLabel = STARTER_DATE_LABEL,
            timestampMillis = STARTER_BASE_MILLIS + 1000L,
            type = "EXPENSE",
            paymentMethod = "TUNAI",
            category = "Belum dirinci",
            title = "Ringkasan Pengeluaran (3 Des 2026)",
            note = "Catatan pengeluaran awal 3 Desember 2026",
            amount = 2_000L,
            isStarterData = true
        )
    )
}

object RentalPricing {
    const val DEFAULT_CONSOLE = "PS3"
    const val DEFAULT_RATE_1_HOUR = 6000L
    const val DEFAULT_RATE_2_HOURS = 10000L

    /**
     * Calculates PS3 rental fee using 2-hour bundle blocks (default Rp10.000 / 2 jam)
     * plus hourly pro-rata for remaining minutes (default Rp6.000 / 1 jam, rounded up to Rp500),
     * capping any sub-2-hour remainder at the 2-hour package price.
     */
    fun calculateFee(
        durationMinutes: Int,
        rate1Hour: Long = DEFAULT_RATE_1_HOUR,
        rate2Hours: Long = DEFAULT_RATE_2_HOURS
    ): Long {
        if (durationMinutes <= 0) return 0L
        val safe1h = rate1Hour.coerceAtLeast(1000L)
        val safe2h = rate2Hours.coerceAtLeast(safe1h)

        val twoHourBlocks = durationMinutes / 120
        val remainingMinutes = durationMinutes % 120
        val blockCost = twoHourBlocks * safe2h
        val remainderCost = if (remainingMinutes == 0) {
            0L
        } else {
            val raw = (remainingMinutes / 60.0) * safe1h
            val rounded = (kotlin.math.ceil(raw / 500.0).toLong() * 500L).coerceAtLeast(1000L)
            rounded.coerceAtMost(safe2h)
        }
        return (blockCost + remainderCost).coerceAtLeast(1000L)
    }

    fun calculateOpenFeeMillis(
        elapsedMillis: Long,
        rate1Hour: Long = DEFAULT_RATE_1_HOUR,
        rate2Hours: Long = DEFAULT_RATE_2_HOURS
    ): Long {
        val elapsedMinutes = kotlin.math.ceil(elapsedMillis.coerceAtLeast(60_000L) / 60_000.0).toInt()
        return calculateFee(elapsedMinutes, rate1Hour, rate2Hours)
    }
}

object FormatUtils {
    private val idLocale = Locale("id", "ID")

    fun formatRupiah(amount: Long): String {
        val negative = amount < 0
        val absValue = kotlin.math.abs(amount)
        val formatted = NumberFormat.getNumberInstance(idLocale).format(absValue)
        return if (negative) "-Rp$formatted" else "Rp$formatted"
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun todayDateLabel(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
    }

    fun formatDisplayDateTime(millis: Long): String {
        if (millis <= 0L) return "-"
        return SimpleDateFormat("dd MMM yyyy · HH:mm", idLocale).format(Date(millis))
    }

    fun formatTimeOnly(millis: Long): String {
        if (millis <= 0L) return "-"
        return SimpleDateFormat("HH:mm", idLocale).format(Date(millis))
    }

    fun hourOfDay(millis: Long): Int {
        if (millis <= 0L) return 12
        return SimpleDateFormat("H", Locale.US).format(Date(millis)).toIntOrNull() ?: 12
    }
}
