package com.hima.files

import org.junit.Assert.*
import org.junit.Test

/**
 * Smart-back logic for the in-app download browser: one tap on رجوع must
 * escape a whole ad-redirect chain and land on the last page the user
 * actually opened (typed or tapped), not on the previous ad.
 * Real phone feedback 2026-11-22: ad pages trapped the user with no way back.
 */
class BrowserNavTest {

    @Test fun normalBrowsingStepsBackOnePage() {
        val urls = listOf("https://a.com", "https://b.com")
        val intentional = setOf("https://a.com", "https://b.com")
        assertEquals(0, BrowserScreen.smartBackTarget(urls, 1, intentional))
    }

    @Test fun adChainIsSkippedToLastIntentionalPage() {
        val urls = listOf(
            "https://site.com/get-file",
            "https://ad1.example/x",
            "https://ad2.example/y",
            "https://ad3.example/z"
        )
        val intentional = setOf("https://site.com/get-file")
        assertEquals(0, BrowserScreen.smartBackTarget(urls, 3, intentional))
    }

    @Test fun midChainLandsOnMostRecentIntentionalPage() {
        val urls = listOf("https://a.com", "https://b.com", "https://ad.example/1")
        val intentional = setOf("https://a.com", "https://b.com")
        assertEquals(1, BrowserScreen.smartBackTarget(urls, 2, intentional))
    }

    @Test fun noIntentionalPageMeansPlainSingleStepBack() {
        val urls = listOf("https://ad1.example", "https://ad2.example")
        assertNull(BrowserScreen.smartBackTarget(urls, 1, emptySet()))
    }

    @Test fun firstEntryHasNoBackTarget() {
        val urls = listOf("https://a.com")
        assertNull(BrowserScreen.smartBackTarget(urls, 0, setOf("https://a.com")))
    }

    @Test fun versionBumpMakesTheUpdateVisibleOnPhone() {
        // 2026-11-22 feedback: the resent build looked like "same version,
        // no update". The badge reads BuildConfig, so pin the new version here.
        assertEquals("1.7.2", BuildConfig.VERSION_NAME)
    }
}
