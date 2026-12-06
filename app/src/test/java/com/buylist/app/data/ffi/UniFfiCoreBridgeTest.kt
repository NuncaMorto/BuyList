package com.buylist.app.data.ffi

import com.buylist.app.model.ItemKind
import com.buylist.app.model.ItemStatus
import com.buylist.app.model.RecurrenceMode
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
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
        assertEquals(
            "Mercado Livre",
            bridge.detectStoreName("https://produto.mercadolivre.com.br/MLB-123456"),
        )
        assertEquals("example.com", bridge.detectStoreName("https://example.com/product"))
        assertEquals("Loja", bridge.detectStoreName(""))

        val extracted = bridge.extractUrlFromSharedText(
            "Olha esse produto incrível https://www.amazon.com.br/dp/B09TEST na promoção",
        )
        assertEquals("https://www.amazon.com.br/dp/B09TEST", extracted)
    }

    @Test
    fun normalizeProductUrlHandlesValidAndInvalidInputs() {
        assertEquals(
            "https://www.amazon.com.br/dp/B09TEST",
            bridge.normalizeProductUrl("  https://www.amazon.com.br/dp/B09TEST?utm_source=ig&tag=abc  "),
        )
        assertNull(bridge.normalizeProductUrl("   "))
        assertNull(bridge.normalizeProductUrl("not-a-valid-url"))
    }

    @Test
    fun fetchProductPreviewParsesLoopbackHtmlAndRejectsInvalidInput() = runTest {
        val html = """
            <!doctype html>
            <html>
              <head>
                <meta property="og:title" content="Cafeteira Italiana 6 Xícaras" />
                <meta property="og:image" content="https://cdn.example.com/cafeteira.jpg" />
                <meta property="product:price:amount" content="189.90" />
                <meta property="product:price:currency" content="BRL" />
              </head>
              <body><h1>Cafeteira Italiana 6 Xícaras</h1></body>
            </html>
        """.trimIndent()
        val bodyBytes = html.toByteArray(Charsets.UTF_8)

        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
            val port = server.localPort
            val serverThread = thread(start = true, isDaemon = true) {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val headers = "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: text/html; charset=utf-8\r\n" +
                        "Content-Length: ${bodyBytes.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    val out = socket.getOutputStream()
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    out.write(bodyBytes)
                    out.flush()
                }
            }

            val url = "http://127.0.0.1:$port/produto"
            val result = bridge.fetchProductPreview("Confira $url")
            serverThread.join(5_000L)

            assertTrue("Expected success, got: ${result.exceptionOrNull()}", result.isSuccess)
            val preview = result.getOrThrow()
            assertEquals(url, preview.normalizedUrl)
            assertEquals("Cafeteira Italiana 6 Xícaras", preview.title)
            assertEquals("https://cdn.example.com/cafeteira.jpg", preview.imageUrl)
            assertEquals(18990L, preview.priceCents)
            assertEquals("BRL", preview.currency)
        }

        val invalidResult = bridge.fetchProductPreview("   ")
        assertTrue(invalidResult.isFailure)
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

    @Test
    fun parseProductHtmlAndMergeWebViewFallbackWithShareHintsWorkTogether() = runTest {
        val shellPreview = bridge.parseProductHtml(
            url = "https://s.shopee.com.br/LpMsGlBpD",
            html = """
                <html>
                  <head>
                    <title>Shopee Brasil | Ofertas incríveis. Melhore suas compras</title>
                    <meta property="og:image" content="https://deo.shopeemobile.com/shopee/shopee-pcmall-live-sg/assets/logo.png" />
                  </head>
                  <body></body>
                </html>
            """.trimIndent(),
        ).getOrThrow()

        assertNull(shellPreview.title)
        assertNull(shellPreview.imageUrl)
        assertTrue(needsWebViewFallback(shellPreview))

        val renderedPreview = bridge.parseProductHtml(
            url = "https://shopee.com.br/Fone-Bluetooth-QCY-T13-i.100.200",
            html = """
                <html>
                  <head></head>
                  <body>
                    <h1 data-testid="pdp-product-title">Fone Bluetooth QCY T13 ANC</h1>
                    <div class="IZPeQz">R$ 139,90</div>
                    <img src="https://down-br.img.susercontent.com/file/br-11134207-qcy-t13.jpg" />
                  </body>
                </html>
            """.trimIndent(),
        ).getOrThrow()

        val merged = mergePreviews(primary = shellPreview, secondary = renderedPreview)
        assertEquals("https://shopee.com.br/Fone-Bluetooth-QCY-T13-i.100.200", merged.normalizedUrl)
        assertEquals("Shopee", merged.storeName)
        assertEquals("Fone Bluetooth QCY T13 ANC", merged.title)
        assertEquals("https://down-br.img.susercontent.com/file/br-11134207-qcy-t13.jpg", merged.imageUrl)
        assertEquals(13990L, merged.priceCents)
        assertFalse(merged.isPartial)

        val aliFallback = bridge.parseProductHtml(
            url = "https://a.aliexpress.com/_mLfD8nh",
            html = "<html><head><title>AliExpress</title></head><body></body></html>",
        ).getOrThrow()
        val hints = com.buylist.app.share.ShareIntentParser.extractSharedHints(
            "Acabei de encontrar isso no AliExpress:  Xcartoys 1:64 Lamborghini Centenario https://a.aliexpress.com/_mLfD8nh",
        ) { bridge.extractUrlFromSharedText(it) }
        val enriched = applySharedTextHints(aliFallback, hints)
        assertEquals("Xcartoys 1:64 Lamborghini Centenario", enriched.title)
        assertEquals("AliExpress", enriched.storeName)
        assertEquals("share_text_hint", enriched.extractionSource)
    }
}
