package com.buylist.app.data.ffi

import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.RecurrenceMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UniFfiCoreBridgeTest {
    private val bridge = UniFfiCoreBridge()

    @Test
    fun detectStoreNameAndExtractUrlWorkViaRustUniFfi() {
        assertEquals("Amazon", bridge.detectStoreName("https://www.amazon.com.br/dp/B09TEST"))
        assertEquals("Loja", bridge.detectStoreName("https://example.com/product"))

        val extracted = bridge.extractUrlFromSharedText(
            "Olha esse produto incrível https://www.amazon.com.br/dp/B09TEST na promoção",
        )
        assertEquals("https://www.amazon.com.br/dp/B09TEST", extracted)
    }

    @Test
    fun normalizeProductUrlHandlesValidAndInvalidInputs() {
        assertEquals(
            "https://www.amazon.com.br/dp/B09TEST",
            bridge.normalizeProductUrl("  https://www.amazon.com.br/dp/B09TEST  "),
        )
        assertNull(bridge.normalizeProductUrl("   "))
        assertNull(bridge.normalizeProductUrl("not-a-valid-url"))
    }

    @Test
    fun fetchProductPreviewReturnsSuccessForValidUrl() = runTest {
        val result = bridge.fetchProductPreview("Confira https://www.amazon.com.br/dp/B09TEST")
        assertTrue(result.isSuccess)
        val preview = result.getOrThrow()
        assertEquals("https://www.amazon.com.br/dp/B09TEST", preview.normalizedUrl)
        assertEquals("Amazon", preview.storeName)
        assertEquals("BRL", preview.currency)
    }

    @Test
    fun recurrenceTransitionsAndDueChecksWorkViaRustUniFfi() {
        val now = 1_700_000_000_000L
        val tenDaysMs = 10L * 86_400_000L

        val boughtInterval = bridge.computeOnMarkBought(
            kind = ItemKind.RECURRING,
            recurrenceMode = RecurrenceMode.INTERVAL_DAYS,
            intervalDays = 10,
            nowEpochMs = now,
        )
        assertEquals(ItemStatus.BOUGHT, boughtInterval.nextStatus)
        assertEquals(now, boughtInterval.lastBoughtAtMs)
        assertEquals(now + tenDaysMs, boughtInterval.nextDueAtMs)

        assertFalse(
            bridge.isRecurringDue(
                status = ItemStatus.BOUGHT,
                recurrenceMode = RecurrenceMode.INTERVAL_DAYS,
                nextDueAtMs = boughtInterval.nextDueAtMs,
                nowEpochMs = now + tenDaysMs - 1L,
            ),
        )
        assertTrue(
            bridge.isRecurringDue(
                status = ItemStatus.BOUGHT,
                recurrenceMode = RecurrenceMode.INTERVAL_DAYS,
                nextDueAtMs = boughtInterval.nextDueAtMs,
                nowEpochMs = now + tenDaysMs,
            ),
        )

        val depleted = bridge.computeOnDepleted(
            kind = ItemKind.RECURRING,
            recurrenceMode = RecurrenceMode.ON_DEPLETION,
            nowEpochMs = now + 5_000L,
        )
        assertEquals(ItemStatus.ACTIVE, depleted.nextStatus)
        assertNull(depleted.nextDueAtMs)
    }
}
