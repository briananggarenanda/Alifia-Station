package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import com.example.data.local.StarterDataProvider
import com.example.data.sync.BackupJsonCodec
import com.example.data.sync.BackupPayload

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Alifia Station", appName)
  }

  @Test
  fun `starter data matches v1_2_0 specification and round trips json`() {
    val products = StarterDataProvider.starterProducts()
    val monitors = StarterDataProvider.starterMonitors()
    val cash = StarterDataProvider.starterCashSummary()

    assertEquals(21, products.size)
    assertEquals(6, monitors.size)
    assertEquals(0, products.sumOf { it.stock })

    val indomie = products.first { it.name == "INDOMIE" }
    assertEquals("Telur", indomie.addonName)
    assertEquals(5000L, indomie.addonPrice)

    val gday = products.first { it.name == "G.DAY MERAH" }
    assertEquals("Es", gday.addonName)
    assertEquals(1000L, gday.addonPrice)

    assertEquals(110_000L, cash.first { it.paymentMethod == "TUNAI" && it.type == "INCOME" }.amount)
    assertEquals(80_000L, cash.first { it.paymentMethod == "QRIS" && it.type == "INCOME" }.amount)
    assertEquals(2_000L, cash.first { it.type == "EXPENSE" }.amount)

    val encoded = BackupJsonCodec.encodeBackup(
      BackupPayload(
        revision = 1,
        products = products,
        monitors = monitors,
        transactions = cash,
        archiveEntries = emptyList()
      )
    )
    val decoded = BackupJsonCodec.decodeBackup(encoded)
    assertEquals(21, decoded.products.size)
    assertEquals(6, decoded.monitors.size)
    assertEquals(3, decoded.transactions.size)
  }
}
