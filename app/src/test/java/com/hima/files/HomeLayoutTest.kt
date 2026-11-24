package com.hima.files

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeLayoutTest {
    private fun launch(): MainActivity {
        HomeScreen.statOverride = StorageModel.Input(128_000_000_000L, 112_700_000_000L, 58_700_000_000L, 55_000_000_000L, 14_000_000_000L, 9_000_000_000L, 3_000_000_000L, 21_000_000_000L)
        MainActivity.forceStorageAccessForTests = true
        return Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup().get()
    }
    private fun top(act: MainActivity): String? {
        val f = MainActivity::class.java.getDeclaredField("stack"); f.isAccessible = true
        @Suppress("UNCHECKED_CAST") return (f.get(act) as ArrayList<Pair<String, Screen>>).lastOrNull()?.first
    }
    private fun all(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i), out); return out
    }
    private fun clickText(act: MainActivity, text: String) {
        val tvv = all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().first { it.text.toString().contains(text) }
        var p: View? = tvv
        while (p != null && !p.hasOnClickListeners()) p = p.parent as? View
        assertNotNull("no clickable ancestor for $text", p); p!!.performClick()
    }
    private fun has(act: MainActivity, text: String) =
        all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().any { it.text.toString().contains(text) }

    @Test fun homeHasSquareSeparateTilesSearchAndNoBottomTabsOrFolderList() {
        val act = launch()
        try {
            assertEquals("home", top(act))
            assertFalse("folder list section must be gone", has(act, "تصفح الجهاز"))
            assertTrue(has(act, "بحث عن ملف أو فولدر"))
            for (n in listOf("الصور", "التنزيلات", "الفيديو", "الصوت", "المستندات", "التطبيقات")) assertTrue(n, has(act, n))
            val squares = all(act.window.decorView.rootView).filterIsInstance<SquareFrame>()
            assertEquals(11, squares.size)
            // bottom tab labels must not exist as a bar
            assertFalse(has(act, "الفولدرات"))
            // each tile is its own container (no shared parent card holding two tiles)
            assertEquals(11, squares.map { it.parent }.size)
            squares.forEach { assertEquals(1, it.childCount) }
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun storageCardOpensFolders() {
        val act = launch()
        try { clickText(act, "المستخدم"); assertEquals("folders", top(act)) } finally { HomeScreen.statOverride = null }
    }

    @Test fun searchBarOpensSearchAndBackReturnsHome() {
        val act = launch()
        try {
            clickText(act, "بحث عن ملف أو فولدر")
            assertEquals("search", top(act))
            act.onBackPressed()
            assertEquals("home", top(act))
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun settingsFromDrawerHasBackToHome() {
        val act = launch()
        try {
            act.openDrawer()
            clickText(act, "الإعدادات")
            assertEquals("settings", top(act))
            act.onBackPressed()
            assertEquals("home", top(act))
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun searchScreenShowsResultsFromStorage() {
        val act = launch()
        try {
            val root = storageRoot(); java.io.File(root, "Qz Folder").mkdirs(); java.io.File(root, "Qz Folder/qz-file.txt").writeText("a")
            act.show("search")
            val s = SearchScreen::class.java
            val scr = (MainActivity::class.java.getDeclaredField("stack").apply { isAccessible = true }.get(act) as ArrayList<Pair<String, Screen>>).last().second as SearchScreen
            scr.run("qz-file", sync = true)
            assertTrue(has(act, "qz-file.txt"))
            scr.run("zzzz-nothing", sync = true)
            assertTrue(has(act, "مفيش نتيجة"))
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun everyTileOpensItsRoute() {
        val expected = mapOf("متصفح التنزيل" to "browser", "التنزيلات" to "folders", "الصور" to "categories", "الفيديو" to "categories",
            "الصوت" to "categories", "المستندات" to "categories", "أرشيف و APK" to "categories", "التطبيقات" to "apps", "التحليل" to "analysis", "المفضلة" to "favorites", "سلة المحذوفات" to "trash")
        for ((label, route) in expected) {
            val act = launch()
            try { clickText(act, label); assertEquals(label, route, top(act)); var n = 0; while (top(act) != "home" && n++ < 4) act.onBackPressed() /* folders browser steps up a directory first */; assertEquals("back from $label", "home", top(act)) }
            finally { HomeScreen.statOverride = null }
        }
    }

    @Test fun noVersionBadgeOnTopBar() {
        val act = launch()
        try { assertFalse(has(act, "١٫٥٫٢")); assertFalse(has(act, "١٫٥٫١")) } finally { HomeScreen.statOverride = null }
    }

    @Test fun backFromFolderReturnsStraightToOriginAfterWalkingDeepInside() {
        val act = launch()
        try {
            val root = storageRoot()
            java.io.File(root, "Qa/Qb/Qc").mkdirs()
            clickText(act, "الصور") // any origin screen: go home -> categories
            act.onBackPressed(); assertEquals("home", top(act))
            act.show("folders", root.absolutePath)
            clickText(act, "Qa"); clickText(act, "Qb"); clickText(act, "Qc")
            assertEquals("folders", top(act))
            act.onBackPressed()
            assertEquals("one Back must leave folders and return to the origin screen", "home", top(act))
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun folderUpRowStillWalksUpOneLevel() {
        val act = launch()
        try {
            val root = storageRoot(); java.io.File(root, "Ua/Ub").mkdirs()
            act.show("folders", java.io.File(root, "Ua/Ub").absolutePath)
            assertTrue(has(act, "Ua › Ub"))
            clickText(act, "فولدر أعلى")
            assertTrue(has(act, "Ua"))
            assertFalse(has(act, "Ua › Ub"))
            assertEquals("folders", top(act))
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun gridModeShowsSquaresInFoldersAndCategoriesAndPersists() {
        val act = launch()
        try {
            val root = storageRoot(); java.io.File(root, "Ga").mkdirs(); java.io.File(root, "Ga/g1.txt").writeText("x"); java.io.File(root, "Ga/g2.txt").writeText("x")
            act.show("folders", java.io.File(root, "Ga").absolutePath)
            assertTrue(has(act, "▦ مربعات"))
            assertEquals(0, all(act.window.decorView.rootView).filterIsInstance<SquareFrame>().size)
            clickText(act, "▦ مربعات")
            assertTrue(ViewMode.isGrid(act))
            assertTrue(has(act, "▣ مربعات كبيرة"))
            assertEquals(2, all(act.window.decorView.rootView).filterIsInstance<SquareFrame>().size)
            assertTrue(has(act, "g1.txt"))
            act.show("categories", "images")
            assertTrue("categories shows the same toggle", has(act, "▣ مربعات كبيرة"))
            clickText(act, "▣ مربعات كبيرة"); clickText(act, "☰ قائمة")
            assertFalse(ViewMode.isGrid(act))
            clickText(act, "▦ مربعات"); clickText(act, "▣ مربعات كبيرة")
            assertEquals("large", ViewMode.mode(act))
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun categoryListHasNoRepeatedFolderLabelAndLongPressOpensFolder() {
        val act = launch()
        try {
            val root = storageRoot(); java.io.File(root, "Lp").mkdirs(); java.io.File(root, "Lp/lp-doc.pdf").writeText("x")
            CategoriesScreen.fixtureRoot = root
            ViewMode.set(act, "list")
            act.show("categories", "docs")
            assertTrue(has(act, "lp-doc.pdf"))
            assertFalse("repeated per-row folder label must be gone", all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().any { it.text.toString() == "الفولدر" })
            var p: View? = all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().first { it.text.toString().contains("lp-doc.pdf") }
            while (p != null && !p.hasOnLongClickListeners()) p = p.parent as? View
            assertNotNull(p); p!!.performLongClick()
            assertEquals("folders", top(act))
            assertTrue(has(act, "Lp"))
        } finally { CategoriesScreen.fixtureRoot = null; HomeScreen.statOverride = null }
    }

    @Test fun foldersViewListsNewestFirstNotAlphabetic() {
        val act = launch()
        try {
            val d = java.io.File(storageRoot(), "Ord"); d.deleteRecursively(); d.mkdirs()
            java.io.File(d, "a-old.txt").apply { writeText("x"); setLastModified(1_000_000_000_000L) }
            java.io.File(d, "z-new.txt").apply { writeText("x"); setLastModified(1_700_000_000_000L) }
            java.io.File(d, "m-mid.txt").apply { writeText("x"); setLastModified(1_300_000_000_000L) }
            ViewMode.set(act, "list")
            act.show("folders", d.absolutePath)
            val names = all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().map { it.text.toString() }
            val ord = names.filter { it.contains(".txt") }.map { Regex("[a-z]-[a-z]+\\.txt").find(it)!!.value }
            assertEquals(listOf("z-new.txt", "m-mid.txt", "a-old.txt"), ord)
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun aboutShowsCreditAndOnlyTheIconsOpenTheUserSuppliedLinks() {
        val act = launch()
        try {
            act.show("about")
            assertTrue(has(act, "Created by Ibrahim Reda"))
            assertTrue(has(act, "@ibrahimreda2215")); assertTrue(has(act, "@himareda660"))
            // no written links anywhere on the screen
            assertFalse(all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().any { it.text.toString().contains("://") || it.text.toString().contains("wa.me") || it.text.toString().contains("201010522958") })
            val icons = all(act.window.decorView.rootView).filter { it.tag == "social_icon" }
            assertEquals(4, icons.size)
            // labels are not clickable
            val labels = all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().filter { it.text.toString().startsWith("@") }
            labels.forEach { assertFalse(it.hasOnClickListeners()) }
            val sh = org.robolectric.Shadows.shadowOf(act)
            val got = icons.map { it.performClick(); sh.nextStartedActivity.data.toString() }
            assertEquals(listOf(AboutScreen.FACEBOOK_URL, AboutScreen.INSTAGRAM_URL, AboutScreen.TIKTOK_URL, AboutScreen.WHATSAPP_URL), got)
            assertEquals("https://www.facebook.com/share/1Edv6ZFFY3/", got[0])
            assertEquals("https://www.instagram.com/ibrahimreda2215?avpt=MTBwNWtmNjFud3AwaA==", got[1])
            assertEquals("https://www.tiktok.com/@himareda660", got[2])
            assertEquals("https://wa.me/201010522958", got[3])
        } finally { HomeScreen.statOverride = null }
    }
}
