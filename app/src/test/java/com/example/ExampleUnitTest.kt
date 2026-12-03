package com.example

import com.example.data.local.FormatUtils
import com.example.data.local.MonitorOrderItem
import com.example.data.local.RentalPricing
import com.example.data.local.StarterDataProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun starterDataAndIngredientLinksMatchSpec() {
        val products = StarterDataProvider.starterProducts()
        val monitors = StarterDataProvider.starterMonitors()
        val cash = StarterDataProvider.starterCashSummary()

        assertEquals(21, products.size)
        assertEquals(6, monitors.size)
        assertTrue(monitors.all { it.consoleType == "PS3" && it.hourlyRate == 6000L })
        assertEquals(0, products.sumOf { it.stock })

        val indomie = products.first { it.name == "INDOMIE" }
        assertEquals("Telur", indomie.addonName)
        assertEquals(5000L, indomie.addonPrice)
        assertEquals(StarterDataProvider.ID_TELUR, indomie.addonIngredientProductId)
        assertEquals(2500L, indomie.addonCostPrice)

        val gday = products.first { it.name == "G.DAY MERAH" }
        assertEquals("Es", gday.addonName)
        assertEquals(1000L, gday.addonPrice)
        assertEquals(StarterDataProvider.ID_ES_BATU, gday.addonIngredientProductId)
        assertEquals(500L, gday.addonCostPrice)

        val order = MonitorOrderItem(
            productId = indomie.id,
            productName = indomie.name,
            unitPrice = indomie.sellPrice,
            quantity = 2,
            withAddon = true,
            addonName = indomie.addonName,
            addonPrice = indomie.addonPrice,
            unitBuyPrice = indomie.buyPrice,
            addonIngredientProductId = indomie.addonIngredientProductId,
            addonCostPrice = indomie.addonCostPrice
        )
        assertEquals(24_000L, order.subtotal)
        assertEquals(12_000L, order.totalCost)

        assertEquals(110_000L, cash.first { it.paymentMethod == "TUNAI" && it.type == "INCOME" }.amount)
        assertEquals(80_000L, cash.first { it.paymentMethod == "QRIS" && it.type == "INCOME" }.amount)
        assertEquals(2_000L, cash.first { it.type == "EXPENSE" }.amount)
        assertEquals("01:05:09", FormatUtils.formatDurationSeconds(3909L))
    }

    @Test
    fun ps3BundlePricingCalculatesOneAndTwoHourRatesCorrectly() {
        assertEquals(3_000L, RentalPricing.calculateFee(30))
        assertEquals(6_000L, RentalPricing.calculateFee(60))
        assertEquals(9_000L, RentalPricing.calculateFee(90))
        assertEquals(10_000L, RentalPricing.calculateFee(110)) // capped at 2-hour rate
        assertEquals(10_000L, RentalPricing.calculateFee(120))
        assertEquals(16_000L, RentalPricing.calculateFee(180)) // 2h (10k) + 1h (6k)
        assertEquals(20_000L, RentalPricing.calculateFee(240)) // 2x 2h (20k)
        assertEquals(26_000L, RentalPricing.calculateFee(300)) // 2x 2h (20k) + 1h (6k)
    }
}
