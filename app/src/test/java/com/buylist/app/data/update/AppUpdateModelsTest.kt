package com.buylist.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateModelsTest {

    @Test
    fun semVerComparatorDetectsNewerVersions() {
        assertTrue(SemVerComparator.isNewer("v0.2.0", "0.1.0"))
        assertTrue(SemVerComparator.isNewer("1.0.0", "0.9.9"))
        assertTrue(SemVerComparator.isNewer("v0.1.1", "0.1.0"))
        assertFalse(SemVerComparator.isNewer("v0.1.0", "0.1.0"))
        assertFalse(SemVerComparator.isNewer("0.1.0", "0.2.0"))
        assertFalse(SemVerComparator.isNewer("v0.1.0-beta.1", "0.1.0"))
    }

    @Test
    fun sha256SumsParserExtractsMatchingHash() {
        val hash = "a".repeat(64)
        val content = """
            $hash  BuyList-v0.2.0.apk
            ${"b".repeat(64)} *BuyList-v0.1.0.apk
        """.trimIndent()

        assertEquals(hash, Sha256SumsParser.findSha256ForFile(content, "BuyList-v0.2.0.apk"))
        assertEquals("b".repeat(64), Sha256SumsParser.findSha256ForFile(content, "BuyList-v0.1.0.apk"))
        assertNull(Sha256SumsParser.findSha256ForFile(content, "Other.apk"))
    }
}
