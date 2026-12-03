package com.example.util

import com.example.data.local.CashTransactionEntity
import java.util.Calendar

enum class ReportPeriod(val label: String, val bucketCount: Int) {
    HARI("Harian", 14),
    MINGGU("Mingguan", 8),
    BULAN("Bulanan", 12)
}

/** Rincian keuangan satu periode (satu hari / satu minggu Senin-Minggu / satu bulan). */
data class PeriodBucket(
    val startMillis: Long,
    val endMillis: Long, // eksklusif
    val label: String,
    val subLabel: String,
    val cashIn: Long,
    val qrisIn: Long,
    val expense: Long,
    val cogs: Long,
    val rentalRevenue: Long,
    val canteenRevenue: Long,
    val otherRevenue: Long,
    val exchangeTotal: Long,
    val exchangeCount: Int,
    val incomeCount: Int,
    val transactions: List<CashTransactionEntity>
) {
    val omzet: Long get() = cashIn + qrisIn
    val estimatedProfit: Long get() = omzet - cogs - expense
    val netCash: Long get() = omzet - expense
}

object PeriodReportCalculator {

    private val dayNames = arrayOf("Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab")
    private val monthNames = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    /**
     * Bangun daftar periode dari yang TERBARU ke yang terlama.
     * Periode pertama selalu periode yang sedang berjalan (hari ini / minggu ini / bulan ini),
     * walaupun belum ada transaksi.
     */
    fun build(
        transactions: List<CashTransactionEntity>,
        period: ReportPeriod,
        nowMillis: Long = System.currentTimeMillis()
    ): List<PeriodBucket> {
        val starts = ArrayList<Long>(period.bucketCount + 1)
        var cursor = periodStart(nowMillis, period)
        repeat(period.bucketCount) {
            starts.add(cursor)
            cursor = shift(cursor, period, -1)
        }
        val endOfNewest = shift(starts.first(), period, +1)

        return starts.mapIndexed { index, start ->
            val end = if (index == 0) endOfNewest else starts[index - 1]
            val inRange = transactions
                .filter { it.timestampMillis in start until end }
                .sortedByDescending { it.timestampMillis }
            makeBucket(inRange, period, start, end)
        }
    }

    private fun makeBucket(
        txs: List<CashTransactionEntity>,
        period: ReportPeriod,
        start: Long,
        end: Long
    ): PeriodBucket {
        var cashIn = 0L
        var qrisIn = 0L
        var expense = 0L
        var cogs = 0L
        var rental = 0L
        var canteen = 0L
        var other = 0L
        var exchange = 0L
        var exchangeCount = 0
        var incomeCount = 0

        txs.forEach { tx ->
            when (tx.type) {
                "EXPENSE" -> expense += tx.amount
                "EXCHANGE" -> {
                    // Tukar cash bukan omzet: hanya memindahkan uang QRIS -> tunai.
                    exchange += tx.amount
                    exchangeCount++
                }
                else -> {
                    incomeCount++
                    cogs += tx.costAmount
                    if (tx.paymentMethod == "QRIS") qrisIn += tx.amount else cashIn += tx.amount
                    // Aturan kategori sama persis dengan ringkasan di AlifiaViewModel.computeSummary
                    when {
                        tx.category.contains("Rental", ignoreCase = true) -> rental += tx.amount
                        tx.category.equals("Kasir", ignoreCase = true) -> canteen += tx.amount
                        else -> other += tx.amount
                    }
                }
            }
        }

        return PeriodBucket(
            startMillis = start,
            endMillis = end,
            label = labelFor(period, start),
            subLabel = subLabelFor(period, start),
            cashIn = cashIn,
            qrisIn = qrisIn,
            expense = expense,
            cogs = cogs,
            rentalRevenue = rental,
            canteenRevenue = canteen,
            otherRevenue = other,
            exchangeTotal = exchange,
            exchangeCount = exchangeCount,
            incomeCount = incomeCount,
            transactions = txs
        )
    }

    private fun calendarAt(millis: Long): Calendar =
        Calendar.getInstance().apply { timeInMillis = millis }

    private fun periodStart(millis: Long, period: ReportPeriod): Long {
        val cal = calendarAt(millis)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        when (period) {
            ReportPeriod.HARI -> Unit
            ReportPeriod.MINGGU -> {
                // Minggu dimulai hari Senin
                val daysSinceMonday = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
                cal.add(Calendar.DAY_OF_MONTH, -daysSinceMonday)
            }
            ReportPeriod.BULAN -> cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    private fun shift(startMillis: Long, period: ReportPeriod, direction: Int): Long {
        val cal = calendarAt(startMillis)
        when (period) {
            ReportPeriod.HARI -> cal.add(Calendar.DAY_OF_MONTH, direction)
            ReportPeriod.MINGGU -> cal.add(Calendar.DAY_OF_MONTH, 7 * direction)
            ReportPeriod.BULAN -> cal.add(Calendar.MONTH, direction)
        }
        return cal.timeInMillis
    }

    private fun labelFor(period: ReportPeriod, start: Long): String {
        val cal = calendarAt(start)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = monthNames[cal.get(Calendar.MONTH)]
        return when (period) {
            ReportPeriod.HARI -> "${dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]}, $day $month"
            ReportPeriod.MINGGU -> {
                val endCal = calendarAt(shift(start, period, +1)).apply { add(Calendar.DAY_OF_MONTH, -1) }
                val endDay = endCal.get(Calendar.DAY_OF_MONTH)
                val endMonth = monthNames[endCal.get(Calendar.MONTH)]
                if (endMonth == month) "$day-$endDay $month" else "$day $month - $endDay $endMonth"
            }
            ReportPeriod.BULAN -> "$month ${cal.get(Calendar.YEAR)}"
        }
    }

    private fun subLabelFor(period: ReportPeriod, start: Long): String {
        val cal = calendarAt(start)
        return when (period) {
            ReportPeriod.HARI -> "${cal.get(Calendar.YEAR)}"
            ReportPeriod.MINGGU -> "${cal.get(Calendar.YEAR)}"
            ReportPeriod.BULAN -> "${cal.getActualMaximum(Calendar.DAY_OF_MONTH)} hari"
        }
    }

    /** Label pendek untuk sumbu grafik. */
    fun shortLabel(period: ReportPeriod, start: Long): String {
        val cal = calendarAt(start)
        return when (period) {
            ReportPeriod.HARI -> "${cal.get(Calendar.DAY_OF_MONTH)}"
            ReportPeriod.MINGGU -> "${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}"
            ReportPeriod.BULAN -> monthNames[cal.get(Calendar.MONTH)]
        }
    }
}
