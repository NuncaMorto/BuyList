package com.buylist.app.ui

import androidx.compose.ui.graphics.Color
import com.buylist.app.ui.components.SegmentedCardPosition
import com.buylist.app.ui.components.linkExtractionMicrocopy
import com.buylist.app.ui.components.segmentedCardPosition
import com.buylist.app.ui.theme.BuyListDarkColorScheme
import com.buylist.app.ui.theme.BuyListLightColorScheme
import com.buylist.app.ui.theme.DarkBuyListSemantics
import com.buylist.app.ui.theme.LightBuyListSemantics
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpressiveBrandHelpersTest {

    @Test
    fun segmentedCardPositionMapsSingleAndMultiItemGroups() {
        assertEquals(SegmentedCardPosition.SINGLE, segmentedCardPosition(0, 1))
        assertEquals(SegmentedCardPosition.FIRST, segmentedCardPosition(0, 3))
        assertEquals(SegmentedCardPosition.MIDDLE, segmentedCardPosition(1, 3))
        assertEquals(SegmentedCardPosition.LAST, segmentedCardPosition(2, 3))
        assertEquals(SegmentedCardPosition.FIRST, segmentedCardPosition(0, 2))
        assertEquals(SegmentedCardPosition.LAST, segmentedCardPosition(1, 2))
    }

    @Test
    fun linkExtractionMicrocopyDetectsKnownStoresAndFallbacks() {
        assertEquals("Lendo link da Amazon...", linkExtractionMicrocopy("https://www.amazon.com.br/dp/B09G3HRMVB"))
        assertEquals("Lendo link da Amazon...", linkExtractionMicrocopy("https://amzn.to/abc123"))
        assertEquals("Lendo link do Mercado Livre...", linkExtractionMicrocopy("https://produto.mercadolivre.com.br/MLB-123"))
        assertEquals("Lendo link da Shopee...", linkExtractionMicrocopy("https://shopee.com.br/item-i.1.2"))
        assertEquals("Lendo link da loja...", linkExtractionMicrocopy("https://www.lojasrenner.com.br/p/camiseta"))
        assertEquals("Extraindo dados do link...", linkExtractionMicrocopy(""))
    }

    @Test
    fun emeraldExpressiveColorTokensMatchBrandIdentitySpec() {
        // Light tokens
        assertEquals(Color(0xFF0E6B47), BuyListLightColorScheme.primary)
        assertEquals(Color(0xFF9CEBC6), BuyListLightColorScheme.primaryContainer)
        assertEquals(Color(0xFF4A6358), BuyListLightColorScheme.secondary)
        assertEquals(Color(0xFF006874), BuyListLightColorScheme.tertiary)
        assertEquals(Color(0xFF9EEFFD), BuyListLightColorScheme.tertiaryContainer)
        assertEquals(Color(0xFFF3F8F4), BuyListLightColorScheme.background)
        assertEquals(Color(0xFFFFFFFF), BuyListLightColorScheme.surfaceContainerLowest)
        assertEquals(Color(0xFFECF3EE), BuyListLightColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFFE1EBE4), BuyListLightColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFFC84B37), LightBuyListSemantics.wantAccent)
        assertEquals(Color(0xFFFFDAD4), LightBuyListSemantics.wantContainer)
        assertEquals(Color(0xFF3E0500), LightBuyListSemantics.onWantContainer)

        // Dark tokens
        assertEquals(Color(0xFF8AD6B3), BuyListDarkColorScheme.primary)
        assertEquals(Color(0xFF005138), BuyListDarkColorScheme.primaryContainer)
        assertEquals(Color(0xFFB2CCC0), BuyListDarkColorScheme.secondary)
        assertEquals(Color(0xFF4FD8EB), BuyListDarkColorScheme.tertiary)
        assertEquals(Color(0xFF004F58), BuyListDarkColorScheme.tertiaryContainer)
        assertEquals(Color(0xFF0F1512), BuyListDarkColorScheme.background)
        assertEquals(Color(0xFF0A100D), BuyListDarkColorScheme.surfaceContainerLowest)
        assertEquals(Color(0xFF171D1A), BuyListDarkColorScheme.surfaceContainerLow)
        assertEquals(Color(0xFF252B28), BuyListDarkColorScheme.surfaceContainerHigh)
        assertEquals(Color(0xFFFFB4A8), DarkBuyListSemantics.wantAccent)
        assertEquals(Color(0xFF7D2B1F), DarkBuyListSemantics.wantContainer)
        assertEquals(Color(0xFFFFDAD4), DarkBuyListSemantics.onWantContainer)
    }
}
