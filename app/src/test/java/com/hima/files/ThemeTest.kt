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
        ThemeManager.applySaved(RuntimeEnvironment.getApplication())
        val ops = app.getSystemService(AppOpsManager::class.java)
        Shadows.shadowOf(ops).setMode("android:manage_external_storage", Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
    }

    @Test fun eightPairedFamiliesFromColtonSource() {
        assertEquals(21, ThemeManager.all.size)
        assertEquals(8, ThemeManager.families.size)
        assertEquals(21, ThemeManager.all.map { it.id }.distinct().size)
        for ((family, _) in ThemeManager.families) {
            assertTrue("family $family needs a dark variant", ThemeManager.all.any { it.family == family && it.dark })
            assertTrue("family $family needs a light variant", ThemeManager.all.any { it.family == family && !it.dark })
            assertEquals(ThemeManager.variant(family, true).family, family)
        }
        // exact COLTON 1.2 values, spot-checked
        val sea = ThemeManager.variant("sea", true)
        assertEquals(Color.parseColor("#031722"), sea.bgTop)
        assertEquals(Color.parseColor("#1AA6A9"), sea.bgBottom)
        assertEquals(Color.parseColor("#2BD4D0"), sea.accent)
        val viceLight = ThemeManager.variant("vice", false)
        assertEquals(Color.parseColor("#B3125A"), viceLight.accent)
        for (t in ThemeManager.all) {
            assertTrue(t.nameAr.isNotBlank())
            assertNotEquals(t.bgTop, t.text)
        }
    }

    @Test fun noChoiceDefaultsToSeaDark() {
        // parity with COLTON: the app opens on COLTON's default (sea, dark)
        val app = RuntimeEnvironment.getApplication()
        assertEquals("sea", ThemeManager.savedFamily(app))
        assertTrue(ThemeManager.isDark(app))
        ThemeManager.applySaved(app)
        assertEquals(Color.parseColor("#031722"), C.bg)
        assertEquals(Color.parseColor("#2BD4D0"), C.accent)
    }

    @Test fun selectPersistsFamilyAndModeAndRestores() {
        val app = RuntimeEnvironment.getApplication()
        ThemeManager.select(app, "sea", true)
        assertEquals("sea", ThemeManager.savedFamily(app))
        assertTrue(ThemeManager.isDark(app))
        assertEquals(Color.parseColor("#031722"), C.bg)
        assertEquals(Color.parseColor("#1AA6A9"), C.bgBottom)
        assertEquals(Color.parseColor("#2BD4D0"), C.accent)
        assertEquals(Color.parseColor("#9DF5E4"), C.brand)
        assertEquals(Color.parseColor("#EAFBFA"), C.ink)
        // mode toggle keeps the family
        ThemeManager.select(app, "sea", false)
        assertEquals("sea", ThemeManager.savedFamily(app))
        assertFalse(ThemeManager.isDark(app))
        assertEquals(Color.parseColor("#F2FBFB"), C.bg)
        // a fresh applySaved (as a recreated activity would do) keeps the choice
        ThemeManager.applySaved(app)
        assertEquals(Color.parseColor("#F2FBFB"), C.bg)
    }

    @Test fun legacyThemeIdMigratesToFamily() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("fm_settings", 0).edit().putString("theme_id", "calm_lavender").commit()
        assertEquals("violet", ThemeManager.savedFamily(app))
        assertFalse(ThemeManager.isDark(app))
        // unknown legacy ids fall back to the sea default without crashing
        app.getSharedPreferences("fm_settings", 0).edit().putString("theme_id", "obsidian_sky").commit()
        app.getSharedPreferences("fm_settings", 0).edit().remove("theme_family").commit()
        assertEquals("sea", ThemeManager.savedFamily(app))
    }

    @Test fun filledButtonContrastFollowsBrandLuminance() {
        // dark brand -> white label; light brand -> dark label
        assertTrue(luminance(Color.parseColor("#A1A1AA")) > 150)
        assertTrue(luminance(Color.parseColor("#0E7A6D")) <= 150)
    }
}
