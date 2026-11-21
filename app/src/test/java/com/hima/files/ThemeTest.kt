package com.hima.files

import android.app.AppOpsManager
import android.graphics.Color
import android.os.Process
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Theme system: all 11 guide palettes present and valid, user selection
 * persists and applies to C, and the original palette is the default
 * (no theme pre-selected for the user).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeTest {

    @Before fun setUp() {
        MainActivity.forceStorageAccessForTests = true
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("fm_settings", 0).edit().clear().commit()
        ThemeManager.applyPalette(null)
        val ops = app.getSystemService(AppOpsManager::class.java)
        Shadows.shadowOf(ops).setMode("android:manage_external_storage", Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
    }

    @Test fun guideHasElevenValidPalettes() {
        assertEquals(11, ThemeManager.themes.size)
        assertEquals(11, ThemeManager.themes.map { it.id }.distinct().size)
        assertEquals(4, ThemeManager.themes.count { it.dark })
        for (t in ThemeManager.themes) {
            assertTrue(t.nameAr.isNotBlank())
            assertNotEquals(t.bgPrimary, t.textPrimary) // readable contrast sanity
        }
    }

    @Test fun noChoiceKeepsOriginalPalette() {
        val app = RuntimeEnvironment.getApplication()
        assertNull(ThemeManager.savedId(app))
        ThemeManager.applySaved(app)
        assertEquals(Color.parseColor("#F7F7F5"), C.bg)
        assertEquals(Color.parseColor("#0E7A6D"), C.brand)
    }

    @Test fun selectPersistsAndAppliesAndRestores() {
        val app = RuntimeEnvironment.getApplication()
        ThemeManager.select(app, "obsidian_sky")
        assertEquals("obsidian_sky", ThemeManager.savedId(app))
        assertEquals(Color.parseColor("#12161F"), C.bg)
        assertEquals(Color.parseColor("#60A5FA"), C.brand)
        assertEquals(Color.parseColor("#F1F5F9"), C.ink)
        // a fresh applySaved (as a recreated activity would do) keeps the choice
        ThemeManager.applyPalette(null)
        ThemeManager.applySaved(app)
        assertEquals(Color.parseColor("#12161F"), C.bg)
        // back to original
        ThemeManager.select(app, null)
        assertNull(ThemeManager.savedId(app))
        assertEquals(Color.parseColor("#F7F7F5"), C.bg)
    }

    @Test fun filledButtonContrastFollowsBrandLuminance() {
        // dark brand -> white label; light brand (volcanic ash) -> dark label
        assertTrue(luminance(Color.parseColor("#A1A1AA")) > 150)
        assertTrue(luminance(Color.parseColor("#0E7A6D")) <= 150)
    }
}
