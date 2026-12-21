package com.buylist.app

import com.buylist.app.data.backup.BuyListBackupManager
import com.buylist.app.data.backup.BuyListBackupPayload
import com.buylist.app.data.ffi.fallbackComputeMonthlyRecurringCostCents
import com.buylist.app.data.ffi.fallbackSimulateBudget
import com.buylist.app.data.preferences.ColorSchemeMode
import com.buylist.app.model.BudgetStrategy
import com.buylist.app.model.BuyItem
import com.buylist.app.model.Category
import com.buylist.app.model.ItemKind
import com.buylist.app.model.PriceSnapshot
import com.buylist.app.model.RecurrenceMode
import com.buylist.app.ui.components.computePriceDeltaPercent
import com.buylist.app.ui.theme.storeBrandColor
import com.buylist.app.ui.theme.swatchColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BuyListPowerPackTests {

    private fun sampleItem(
        id: Long,
        title: String,
        priceCents: Long?,
        kind: ItemKind = ItemKind.NEED,
        priorityRank: Int = 0,
        quantity: Int = 1,
        targetPriceCents: Long? = null,
        recurrenceIntervalDays: Int? = null,
    ): BuyItem = BuyItem(
        id = id,
        title = title,
        url = "https://www.amazon.com.br/dp/B00$id",
        storeName = "Amazon",
        imageUrl = null,
        priceCents = priceCents,
        targetPriceCents = targetPriceCents,
        currency = "BRL",
        quantity = quantity,
        kind = kind,
        categoryId = 1L,
        priorityRank = priorityRank,
        recurrenceMode = if (recurrenceIntervalDays != null) RecurrenceMode.INTERVAL_DAYS else RecurrenceMode.NONE,
        recurrenceIntervalDays = recurrenceIntervalDays,
        createdAt = 1_000L,
        updatedAt = 2_000L,
    )

    @Test
    fun backupJsonRoundTripPreservesItemsCategoriesAndSnapshots() {
        val payload = BuyListBackupPayload(
            exportedAtMs = 1_700_000_000_000L,
            categories = listOf(Category(id = 1L, name = "Casa", iconName = "home", colorHex = "#0E6B47")),
            items = listOf(
                sampleItem(
                    id = 42L,
                    title = "Café Especial",
                    priceCents = 4_990L,
                    targetPriceCents = 3_990L,
                    kind = ItemKind.RECURRING,
                    recurrenceIntervalDays = 30,
                ),
            ),
            priceSnapshots = listOf(
                PriceSnapshot(itemId = 42L, priceCents = 5_490L, recordedAt = 1_000L),
                PriceSnapshot(itemId = 42L, priceCents = 4_990L, recordedAt = 2_000L),
            ),
        )

        val encoded = BuyListBackupManager.encodeToJson(payload)
        val decoded = BuyListBackupManager.decodeFromJson(encoded).getOrThrow()

        assertEquals(1, decoded.categories.size)
        assertEquals("Casa", decoded.categories.first().name)
        assertEquals(1, decoded.items.size)
        assertEquals("Café Especial", decoded.items.first().title)
        assertEquals(3_990L, decoded.items.first().targetPriceCents)
        assertEquals(2, decoded.priceSnapshots.size)
        assertEquals(4_990L, decoded.priceSnapshots.last().priceCents)
    }

    @Test
    fun backupDecodeRejectsInvalidSchemaVersionAndEmptyInput() {
        assertTrue(BuyListBackupManager.decodeFromJson("").isFailure)
        assertTrue(BuyListBackupManager.decodeFromJson("""{"schemaVersion":99}""").isFailure)
    }

    @Test
    fun formatQueueForShareIncludesItemsLinksAndTotal() {
        val text = BuyListBackupManager.formatQueueForShare(
            listOf(
                sampleItem(id = 1L, title = "Teclado", priceCents = 20_000L),
                sampleItem(id = 2L, title = "Mouse", priceCents = 10_000L, quantity = 2),
            ),
        )
        assertTrue(text.contains("1. Teclado"))
        assertTrue(text.contains("2. Mouse (×2)"))
        assertTrue(text.contains("https://www.amazon.com.br/dp/B001"))
        assertTrue(text.contains("Total estimado"))
    }

    @Test
    fun computePriceDeltaPercentHandlesDropRiseAndShortHistory() {
        assertNull(computePriceDeltaPercent(emptyList()))
        assertNull(computePriceDeltaPercent(listOf(PriceSnapshot(itemId = 1, priceCents = 10_000, recordedAt = 1))))
        assertEquals(
            -20,
            computePriceDeltaPercent(
                listOf(
                    PriceSnapshot(itemId = 1, priceCents = 10_000, recordedAt = 1),
                    PriceSnapshot(itemId = 1, priceCents = 8_000, recordedAt = 2),
                ),
            ),
        )
        assertEquals(
            15,
            computePriceDeltaPercent(
                listOf(
                    PriceSnapshot(itemId = 1, priceCents = 10_000, recordedAt = 1),
                    PriceSnapshot(itemId = 1, priceCents = 11_500, recordedAt = 2),
                ),
            ),
        )
    }

    @Test
    fun budgetSimulatorAndRecurringMonthlyCostMatchExpectations() {
        val items = listOf(
            sampleItem(id = 1, title = "A", priceCents = 30_000, kind = ItemKind.WANT, priorityRank = 0),
            sampleItem(id = 2, title = "B", priceCents = 10_000, kind = ItemKind.RECURRING, priorityRank = 1, recurrenceIntervalDays = 15),
            sampleItem(id = 3, title = "C", priceCents = 12_000, kind = ItemKind.NEED, priorityRank = 2),
        )

        val byEssentials = fallbackSimulateBudget(25_000, BudgetStrategy.ESSENTIALS_FIRST, items)
        assertEquals(setOf(2L, 3L), byEssentials.includedIds)
        assertEquals(22_000L, byEssentials.spentCents)
        assertEquals(3_000L, byEssentials.remainingCents)

        val monthly = fallbackComputeMonthlyRecurringCostCents(items)
        // R$ 100 every 15 days = R$ 200 / month
        assertEquals(20_000L, monthly)
    }

    @Test
    fun themesCountAndStoreBrandColorsAreConsistent() {
        assertEquals(13, ColorSchemeMode.entries.size)
        assertEquals(12, ColorSchemeMode.staticPalettes.size)
        ColorSchemeMode.entries.forEach { mode ->
            assertNotNull(mode.swatchColors())
            assertEquals(mode, ColorSchemeMode.fromStorageKey(mode.storageKey))
        }

        assertNotNull(storeBrandColor("Shopee", darkTheme = false))
        assertNotNull(storeBrandColor("AliExpress", darkTheme = true))
        assertNotNull(storeBrandColor("Amazon", darkTheme = false))
        assertNotNull(storeBrandColor("Mercado Livre", darkTheme = true))
        assertNotNull(storeBrandColor("Loja Qualquer", darkTheme = false))
        assertNull(storeBrandColor("   ", darkTheme = false))
    }

    @Test
    fun backupPreservesOutOfStockAndLastCheckedAt() {
        val payload = BuyListBackupPayload(
            exportedAtMs = 1_700_000_000_000L,
            categories = emptyList(),
            items = listOf(
                sampleItem(id = 7L, title = "GPU RTX", priceCents = 250_000L).copy(
                    isOutOfStock = true,
                    lastCheckedAt = 1_700_000_000_500L,
                ),
            ),
            priceSnapshots = emptyList(),
        )
        val decoded = BuyListBackupManager.decodeFromJson(BuyListBackupManager.encodeToJson(payload)).getOrThrow()
        assertTrue(decoded.items.single().isOutOfStock)
        assertEquals(1_700_000_000_500L, decoded.items.single().lastCheckedAt)
    }
}
