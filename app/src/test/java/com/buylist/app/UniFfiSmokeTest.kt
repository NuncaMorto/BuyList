package com.buylist.app

import org.junit.Assert.assertEquals
import org.junit.Test
import uniffi.buylist_core.detectStoreName

class UniFfiSmokeTest {
    @Test
    fun detectStoreNameWorksOverUniFfi() {
        assertEquals("Amazon", detectStoreName("https://www.amazon.com.br/dp/B09"))
    }
}
