package com.buylist.app.share

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShareIntentParserTest {

    @Test
    fun extractsAmazonUrlFromMessyShareText() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Confira Kindle 11ª Geração na Amazon! https://a.co/d/7xYz123.",
            )
        }

        assertEquals("https://a.co/d/7xYz123", ShareIntentParser.extractSharedPayload(intent))
    }

    @Test
    fun extractsMercadoLivreUrlFromShareText() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_SUBJECT,
                "Cafeteira Italiana Bialetti",
            )
            putExtra(
                Intent.EXTRA_TEXT,
                "Olha o que eu encontrei no Mercado Livre: https://produto.mercadolivre.com.br/MLB-123456789-cafeteira",
            )
        }

        assertEquals(
            "https://produto.mercadolivre.com.br/MLB-123456789-cafeteira",
            ShareIntentParser.extractSharedPayload(intent),
        )
    }

    @Test
    fun extractsShopeeUrlFromMessyShareText() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "🔥 Oferta imperdível na Shopee Brasil! https://shp.ee/abc1234) corre antes que acabe!",
            )
        }

        assertEquals("https://shp.ee/abc1234", ShareIntentParser.extractSharedPayload(intent))
    }

    @Test
    fun fallsBackToExtraSubjectOrRawTextWhenNeeded() {
        val subjectUrlIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "https://www.magazineluiza.com.br/p/12345")
            putExtra(Intent.EXTRA_TEXT, "Produto legal sem link no corpo")
        }
        assertEquals(
            "https://www.magazineluiza.com.br/p/12345",
            ShareIntentParser.extractSharedPayload(subjectUrlIntent),
        )

        val plainTextIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "  Comprar detergente no mercado  ")
        }
        assertEquals(
            "Comprar detergente no mercado",
            ShareIntentParser.extractSharedPayload(plainTextIntent),
        )
    }

    @Test
    fun returnsNullForNonSendIntentOrUnsupportedMimeOrBlankExtras() {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            putExtra(Intent.EXTRA_TEXT, "https://www.amazon.com.br/dp/B09")
        }
        assertNull(ShareIntentParser.extractSharedPayload(viewIntent))

        val imageSendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_TEXT, "https://www.amazon.com.br/dp/B09")
        }
        assertNull(ShareIntentParser.extractSharedPayload(imageSendIntent))

        val emptySendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "   ")
        }
        assertNull(ShareIntentParser.extractSharedPayload(emptySendIntent))
        assertNull(ShareIntentParser.extractSharedPayload(null))
    }

    @Test
    fun regexFallbackExtractsUrlWhenNativeLibUnavailable() {
        val extracted = ShareIntentParser.extractUrlSafe(
            text = "Veja este item: https://www.amazon.com.br/dp/B09FALLBACK!",
            ffiExtractor = { throw UnsatisfiedLinkError("native lib missing") },
        )
        assertEquals("https://www.amazon.com.br/dp/B09FALLBACK", extracted)
    }

    @Test
    fun extractsTitleHintFromRealAliExpressShareText() {
        val raw = "Acabei de encontrar isso no AliExpress:  Xcartoys 1:64 Lamborghini Centenario, modelo de carro em metal fundido, supercarro em fibra de carbono, peça de coleção, ornamento para exibição, presente https://a.aliexpress.com/_mLfD8nh"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, raw)
        }

        assertEquals(raw, ShareIntentParser.extractSharedRawText(intent))

        val hints = ShareIntentParser.extractSharedHints(raw) { null }
        assertEquals("https://a.aliexpress.com/_mLfD8nh", hints.url)
        assertEquals(
            "Xcartoys 1:64 Lamborghini Centenario, modelo de carro em metal fundido, supercarro em fibra de carbono, peça de coleção, ornamento para exibição, presente",
            hints.titleHint,
        )
        assertNull(hints.priceCentsHint)
    }

    @Test
    fun extractsTitleAndPriceHintsFromShopeeShareText() {
        val raw = "Olha o que eu encontrei na Shopee! Cabo USB-C Baseus 100W por R$ 49,90! https://s.shopee.com.br/LpMsGlBpD"
        val hints = ShareIntentParser.extractSharedHints(raw) { null }

        assertEquals("https://s.shopee.com.br/LpMsGlBpD", hints.url)
        assertEquals("Cabo USB-C Baseus 100W", hints.titleHint)
        assertEquals(4990L, hints.priceCentsHint)
        assertEquals("BRL", hints.currencyHint)
    }
}
