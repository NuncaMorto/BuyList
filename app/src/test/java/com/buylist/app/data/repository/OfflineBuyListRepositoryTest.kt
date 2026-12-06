package com.buylist.app.data.repository

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.buylist.app.data.ffi.CoreBridge
import com.buylist.app.data.ffi.RecurrenceTransitionResult
import com.buylist.app.data.local.BuyListDatabase
import com.buylist.app.model.BuyItemDraft
import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.LinkPreviewResult
import com.buylist.app.model.RecurrenceMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineBuyListRepositoryTest {
    private lateinit var database: BuyListDatabase
    private lateinit var repository: OfflineBuyListRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, BuyListDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OfflineBuyListRepository(
            buyItemDao = database.buyItemDao(),
            categoryDao = database.categoryDao(),
            coreBridge = FakeCoreBridge(),
            transactionRunner = object : TransactionRunner {
                override suspend fun <T> run(block: suspend () -> T): T =
                    database.withTransaction { block() }
            },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ensureDefaultsSeedsSevenBrazilianCategoriesIdempotently() = runTest {
        val firstResurrected = repository.ensureDefaultsAndRefreshDueItems(nowEpochMs = 1_000L)
        assertEquals(0, firstResurrected)

        val categoriesAfterFirst = repository.observeCategories().first()
        assertEquals(7, categoriesAfterFirst.size)
        assertEquals(
            listOf("Mercado", "Casa", "Tech", "Moda", "Saúde & Farmácia", "Esporte", "Lazer"),
            categoriesAfterFirst.map { it.name },
        )

        val secondResurrected = repository.ensureDefaultsAndRefreshDueItems(nowEpochMs = 2_000L)
        assertEquals(0, secondResurrected)
        assertEquals(7, repository.observeCategories().first().size)
    }

    @Test
    fun saveItemInsertsNormalizedItemAndEditPreservesRankAndMetadata() = runTest {
        val firstId = repository.saveItem(
            draft = BuyItemDraft(
                title = "  Café Especial 500g  ",
                url = "  https://www.amazon.com.br/dp/B09CAFE?tag=foo  ",
                storeName = "   ",
                imageUrl = " https://img.example.com/cafe.jpg ",
                priceCents = 4290L,
                kind = ItemKind.NEED,
                notes = "  Moído para coador  ",
            ),
            nowEpochMs = 10_000L,
        )

        val secondId = repository.saveItem(
            draft = BuyItemDraft(
                title = "Filtro de Papel",
                url = "https://www.mercadolivre.com.br/filtro",
                storeName = "Mercado Livre",
                imageUrl = null,
                priceCents = 1500L,
                kind = ItemKind.NEED,
            ),
            nowEpochMs = 11_000L,
        )

        val queueBeforeEdit = repository.observePriorityQueue().first()
        assertEquals(listOf(firstId, secondId), queueBeforeEdit.map { it.id })
        assertEquals(0, queueBeforeEdit[0].priorityRank)
        assertEquals(1, queueBeforeEdit[1].priorityRank)
        assertEquals("Café Especial 500g", queueBeforeEdit[0].title)
        assertEquals("https://www.amazon.com.br/dp/B09CAFE", queueBeforeEdit[0].url)
        assertEquals("Amazon", queueBeforeEdit[0].storeName)
        assertEquals("Moído para coador", queueBeforeEdit[0].notes)

        repository.saveItem(
            draft = BuyItemDraft(
                id = firstId,
                title = "Café Especial 1kg",
                url = "https://www.amazon.com.br/dp/B09CAFE",
                storeName = "Amazon BR",
                imageUrl = null,
                priceCents = 7990L,
                kind = ItemKind.RECURRING,
                recurrenceMode = RecurrenceMode.INTERVAL_DAYS,
                recurrenceIntervalDays = 30,
            ),
            nowEpochMs = 20_000L,
        )

        val queueAfterEdit = repository.observePriorityQueue().first()
        assertEquals(listOf(firstId, secondId), queueAfterEdit.map { it.id })
        val edited = queueAfterEdit.first { it.id == firstId }
        assertEquals("Café Especial 1kg", edited.title)
        assertEquals(0, edited.priorityRank)
        assertEquals(10_000L, edited.createdAt)
        assertEquals(20_000L, edited.updatedAt)
        assertEquals(ItemStatus.ACTIVE, edited.status)
    }

    @Test
    fun updatePriorityOrderPersistsDragAndDropOrder() = runTest {
        val a = repository.saveItem(
            BuyItemDraft(title = "Item A", url = "https://a.com", storeName = "A", imageUrl = null, priceCents = null),
            nowEpochMs = 1_000L,
        )
        val b = repository.saveItem(
            BuyItemDraft(title = "Item B", url = "https://b.com", storeName = "B", imageUrl = null, priceCents = null),
            nowEpochMs = 2_000L,
        )
        val c = repository.saveItem(
            BuyItemDraft(title = "Item C", url = "https://c.com", storeName = "C", imageUrl = null, priceCents = null),
            nowEpochMs = 3_000L,
        )

        repository.updatePriorityOrder(listOf(c, a, b))

        val reordered = repository.observePriorityQueue().first()
        assertEquals(listOf(c, a, b), reordered.map { it.id })
        assertEquals(listOf(0, 1, 2), reordered.map { it.priorityRank })
    }

    @Test
    fun intervalDaysMarkAsBoughtResurrectsToTopWhenDue() = runTest {
        val t0 = 1_700_000_000_000L
        val oneDayMs = 86_400_000L

        val activeId = repository.saveItem(
            BuyItemDraft(
                title = "Teclado",
                url = "https://www.amazon.com.br/dp/B01",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 25000L,
                kind = ItemKind.WANT,
            ),
            nowEpochMs = t0,
        )
        val recurringId = repository.saveItem(
            BuyItemDraft(
                title = "Ração 15kg",
                url = "https://www.amazon.com.br/dp/B02",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 19990L,
                kind = ItemKind.RECURRING,
                recurrenceMode = RecurrenceMode.INTERVAL_DAYS,
                recurrenceIntervalDays = 15,
            ),
            nowEpochMs = t0 + 1_000L,
        )

        repository.markAsBought(recurringId, nowEpochMs = t0 + 2_000L)

        val boughtRecurring = repository.observeBoughtRecurringItems().first()
        assertEquals(1, boughtRecurring.size)
        assertEquals(recurringId, boughtRecurring.first().id)
        assertEquals(t0 + 2_000L + 15 * oneDayMs, boughtRecurring.first().nextDueAt)

        // Not due yet after 10 days
        val resurrectedEarly = repository.ensureDefaultsAndRefreshDueItems(nowEpochMs = t0 + 10 * oneDayMs)
        assertEquals(0, resurrectedEarly)

        // Due after 15 days
        val resurrected = repository.ensureDefaultsAndRefreshDueItems(nowEpochMs = t0 + 2_000L + 15 * oneDayMs)
        assertEquals(1, resurrected)

        val queue = repository.observePriorityQueue().first()
        assertEquals(listOf(recurringId, activeId), queue.map { it.id })
        assertTrue(queue[0].priorityRank < queue[1].priorityRank)
        assertNull(queue[0].nextDueAt)
        assertEquals(ItemStatus.ACTIVE, queue[0].status)
    }

    @Test
    fun onDepletionMarkAsBoughtAndMarkRecurringDepletedReturnsToTop() = runTest {
        val t0 = 1_700_000_000_000L

        val existingActiveId = repository.saveItem(
            BuyItemDraft(
                title = "Monitor",
                url = "https://www.amazon.com.br/dp/MON",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 120000L,
                kind = ItemKind.WANT,
            ),
            nowEpochMs = t0,
        )
        val soapId = repository.saveItem(
            BuyItemDraft(
                title = "Sabão Líquido 3L",
                url = "https://www.amazon.com.br/dp/SOAP",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 3490L,
                kind = ItemKind.RECURRING,
                recurrenceMode = RecurrenceMode.ON_DEPLETION,
            ),
            nowEpochMs = t0 + 1_000L,
        )

        repository.markAsBought(soapId, nowEpochMs = t0 + 5_000L)

        val boughtRecurring = repository.observeBoughtRecurringItems().first()
        assertEquals(listOf(soapId), boughtRecurring.map { it.id })
        assertNull(boughtRecurring.first().nextDueAt)
        assertTrue(repository.observeBoughtHistory().first().isEmpty())

        repository.markRecurringDepleted(soapId, sendToTop = true, nowEpochMs = t0 + 10_000L)

        val queue = repository.observePriorityQueue().first()
        assertEquals(listOf(soapId, existingActiveId), queue.map { it.id })
        assertTrue(queue[0].priorityRank < queue[1].priorityRank)
        assertEquals(ItemStatus.ACTIVE, queue[0].status)
    }

    @Test
    fun restoreBoughtItemToQueueMovesItemToBottomOfActiveQueue() = runTest {
        val t0 = 1_700_000_000_000L
        val firstId = repository.saveItem(
            BuyItemDraft(title = "Fone", url = "https://a.com/1", storeName = "A", imageUrl = null, priceCents = null),
            nowEpochMs = t0,
        )
        val secondId = repository.saveItem(
            BuyItemDraft(title = "Mouse", url = "https://a.com/2", storeName = "A", imageUrl = null, priceCents = null),
            nowEpochMs = t0 + 1_000L,
        )

        repository.markAsBought(firstId, nowEpochMs = t0 + 2_000L)
        repository.restoreBoughtItemToQueue(firstId, nowEpochMs = t0 + 3_000L)

        val queue = repository.observePriorityQueue().first()
        assertEquals(listOf(secondId, firstId), queue.map { it.id })
    }

    @Test
    fun boughtHistoryContainsOnlyNonRecurringItemsWithoutDuplicates() = runTest {
        val t0 = 1_700_000_000_000L
        val recurringId = repository.saveItem(
            BuyItemDraft(
                title = "Detergente",
                url = "https://www.amazon.com.br/dp/DET",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 990L,
                kind = ItemKind.RECURRING,
                recurrenceMode = RecurrenceMode.ON_DEPLETION,
            ),
            nowEpochMs = t0,
        )
        val needId = repository.saveItem(
            BuyItemDraft(
                title = "Cabo USB-C",
                url = "https://www.amazon.com.br/dp/USB",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 3500L,
                kind = ItemKind.NEED,
            ),
            nowEpochMs = t0 + 1_000L,
        )
        val wantId = repository.saveItem(
            BuyItemDraft(
                title = "Luminária",
                url = "https://www.amazon.com.br/dp/LUM",
                storeName = "Amazon",
                imageUrl = null,
                priceCents = 8900L,
                kind = ItemKind.WANT,
            ),
            nowEpochMs = t0 + 2_000L,
        )

        repository.markAsBought(recurringId, nowEpochMs = t0 + 5_000L)
        repository.markAsBought(needId, nowEpochMs = t0 + 6_000L)
        repository.markAsBought(wantId, nowEpochMs = t0 + 7_000L)

        val boughtRecurring = repository.observeBoughtRecurringItems().first()
        val boughtHistory = repository.observeBoughtHistory().first()

        assertEquals(listOf(recurringId), boughtRecurring.map { it.id })
        assertEquals(listOf(wantId, needId), boughtHistory.map { it.id })
    }

    @Test
    fun saveItemPersistsQuantityAndClampsBelowOne() = runTest {
        val id = repository.saveItem(
            BuyItemDraft(
                title = "Pilha AA",
                url = "",
                storeName = "Mercado",
                imageUrl = null,
                priceCents = 1990L,
                quantity = 4,
                kind = ItemKind.RECURRING,
            ),
            nowEpochMs = 1_000L,
        )

        val saved = repository.observePriorityQueue().first().single { it.id == id }
        assertEquals(4, saved.quantity)

        repository.saveItem(
            BuyItemDraft(
                id = id,
                title = "Pilha AA",
                url = "",
                storeName = "Mercado",
                imageUrl = null,
                priceCents = 1990L,
                quantity = 0,
                kind = ItemKind.RECURRING,
            ),
            nowEpochMs = 2_000L,
        )
        val clamped = repository.observePriorityQueue().first().single { it.id == id }
        assertEquals(1, clamped.quantity)
    }

    @Test
    fun createAndDeleteCustomCategoryPreservesLinkedItems() = runTest {
        repository.ensureDefaultsAndRefreshDueItems(nowEpochMs = 1_000L)
        val petsId = repository.createCategory(
            name = "  Pets  ",
            iconName = "pets",
            colorHex = "#EF6C00",
        )

        val categories = repository.observeCategories().first()
        val created = categories.firstOrNull { it.id == petsId }
        assertEquals("Pets", created?.name)
        assertEquals("pets", created?.iconName)

        val itemId = repository.saveItem(
            BuyItemDraft(
                title = "Ração 10kg",
                url = "",
                storeName = "Petz",
                imageUrl = null,
                priceCents = 15900L,
                quantity = 2,
                kind = ItemKind.RECURRING,
                categoryId = petsId,
            ),
            nowEpochMs = 2_000L,
        )

        repository.deleteCategory(petsId)
        val afterDeleteCategories = repository.observeCategories().first()
        assertTrue(afterDeleteCategories.none { it.id == petsId })

        val linkedItem = repository.observePriorityQueue().first().single { it.id == itemId }
        assertNull(linkedItem.categoryId)
        assertEquals(2, linkedItem.quantity)
    }
}

private class FakeCoreBridge : CoreBridge {
    override suspend fun fetchProductPreview(rawUrlOrSharedText: String): Result<LinkPreviewResult> {
        val normalized = normalizeProductUrl(rawUrlOrSharedText) ?: rawUrlOrSharedText.trim()
        return Result.success(
            LinkPreviewResult(
                normalizedUrl = normalized,
                storeName = detectStoreName(normalized),
                title = "Preview Title",
                imageUrl = null,
                priceCents = null,
            ),
        )
    }

    override suspend fun parseProductHtml(url: String, html: String): Result<LinkPreviewResult> =
        fetchProductPreview(url)

    override fun extractUrlFromSharedText(sharedText: String): String? =
        sharedText.split(Regex("\\s+")).firstOrNull { it.startsWith("http://") || it.startsWith("https://") }

    override fun normalizeProductUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.substringBefore("?tag=")
    }

    override fun detectStoreName(url: String): String =
        if (url.contains("amazon.com.br", ignoreCase = true)) "Amazon" else "Loja"

    override fun computeOnMarkBought(
        kind: ItemKind,
        recurrenceMode: RecurrenceMode,
        intervalDays: Int?,
        nowEpochMs: Long,
    ): RecurrenceTransitionResult {
        val nextDue = if (kind == ItemKind.RECURRING && recurrenceMode == RecurrenceMode.INTERVAL_DAYS) {
            nowEpochMs + requireNotNull(intervalDays).toLong() * 86_400_000L
        } else {
            null
        }
        return RecurrenceTransitionResult(
            nextStatus = ItemStatus.BOUGHT,
            lastBoughtAtMs = nowEpochMs,
            nextDueAtMs = nextDue,
        )
    }

    override fun computeOnDepleted(
        kind: ItemKind,
        recurrenceMode: RecurrenceMode,
        nowEpochMs: Long,
    ): RecurrenceTransitionResult {
        require(kind == ItemKind.RECURRING)
        return RecurrenceTransitionResult(
            nextStatus = ItemStatus.ACTIVE,
            lastBoughtAtMs = null,
            nextDueAtMs = null,
        )
    }

    override fun isRecurringDue(
        status: ItemStatus,
        recurrenceMode: RecurrenceMode,
        nextDueAtMs: Long?,
        nowEpochMs: Long,
    ): Boolean =
        status == ItemStatus.BOUGHT &&
            recurrenceMode == RecurrenceMode.INTERVAL_DAYS &&
            nextDueAtMs != null &&
            nextDueAtMs <= nowEpochMs
}
