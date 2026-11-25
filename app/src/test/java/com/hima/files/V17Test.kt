package com.hima.files

import android.app.AlertDialog
import android.content.Intent
import android.database.MatrixCursor
import android.view.View
import android.view.ViewGroup
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V17Test {
    private fun launch(): MainActivity {
        HomeScreen.statOverride = StorageModel.Input(128_000_000_000L, 112_700_000_000L, 58_700_000_000L, 55_000_000_000L, 14_000_000_000L, 9_000_000_000L, 3_000_000_000L, 21_000_000_000L)
        MainActivity.forceStorageAccessForTests = true
        Work.inlineForTests = true; Thumbs.inlineForTests = true
        try { val f = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache"); f.isAccessible = true; (f.get(null) as MutableMap<*, *>).clear() } catch (e: Exception) {}
        return Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup().get()
    }
    @After fun cleanup() { HomeScreen.statOverride = null; MediaIndex.testSource = null; CategoriesScreen.fixtureRoot = null; StorageDiagScreen.testRaw = null; Work.inlineForTests = false; Thumbs.inlineForTests = false }
    private fun all(v: View, out: MutableList<View> = ArrayList()): List<View> { out.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) all(v.getChildAt(i), out); return out }
    private fun texts(act: MainActivity) = all(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().map { it.text.toString() }
    private fun top(act: MainActivity): String? {
        val f = MainActivity::class.java.getDeclaredField("stack"); f.isAccessible = true
        @Suppress("UNCHECKED_CAST") return (f.get(act) as ArrayList<Pair<String, Screen>>).lastOrNull()?.first
    }
    private fun byTag(act: MainActivity, t: String) = all(act.window.decorView.rootView).filter { it.tag == t }
    private fun mk(rel: String, text: String = "x"): File = File(storageRoot(), rel).also { it.parentFile.mkdirs(); it.writeText(text) }

    @Test fun cursorRowsKeepOnlyExistingVisibleFilesOnce() {
        val a = mk("Music/song.mp3"); val hidden = mk("WhatsApp/.Statuses/s.mp4"); val and = mk("Android/data/x/y.mp3")
        val c = MatrixCursor(arrayOf("_data"))
        for (p in listOf(a.absolutePath, a.absolutePath, hidden.absolutePath, and.absolutePath, "/nope/none.mp3")) c.addRow(arrayOf(p))
        assertEquals(listOf(a.absolutePath), MediaIndex.fromCursor(c).map { it.absolutePath })
    }

    @Test fun audioCategoryShowsSongsFromTheMediaIndexEvenOutsideTheWalk() {
        val song = mk("Music/Artist/real-song.mp3"); val other = mk("Download/b.mp3")
        MediaIndex.testSource = { cat -> if (cat == "audio") listOf(song, other) else null }
        val act = launch(); CategoriesScreen.fixtureRoot = File("/nonexistent-root")
        act.show("categories", "audio"); 
        val t = texts(act)
        assertTrue(t.any { it.contains("real-song.mp3") }); assertTrue(t.any { it.contains("من مكتبة الوسائط") })
    }

    @Test fun emptyIndexIsShownAsEmptyAndNeverRepopulatedFromFolders() {
        mk("Download/fallback.mp3"); mk("WhatsApp/Media/voice.opus")
        MediaIndex.testSource = { emptyList() }
        val act = launch(); CategoriesScreen.fixtureRoot = storageRoot()
        act.show("categories", "audio")
        val t = texts(act)
        assertFalse(t.any { it.contains("fallback.mp3") || it.contains("voice.opus") })
        assertTrue(t.any { it.contains("مفيهاش") })
    }

    @Test fun unreadableIndexIsDistinctAndFolderScanIsOptInAndSkipsNoMediaAndHidden() {
        mk("Music/ok.mp3"); mk("WhatsApp/Voice/v.mp3"); mk("WhatsApp/Voice/.nomedia", ""); mk(".hidden/h.mp3")
        MediaIndex.testSource = { null }
        val act = launch(); CategoriesScreen.fixtureRoot = storageRoot()
        act.show("categories", "audio")
        assertTrue(texts(act).any { it.contains("مقدرتش أقرا مكتبة الوسائط") })
        assertFalse(texts(act).any { it.contains("مفيش ملفات") })
        assertFalse(texts(act).any { it.contains("ok.mp3") })
        assertEquals(1, byTag(act, "media_access").size)
        byTag(act, "media_walk").first().performClick()
        val t = texts(act)
        assertTrue(t.any { it.contains("ok.mp3") }); assertFalse(t.any { it.contains("v.mp3") || it.contains("h.mp3") })
    }

    @Test fun settingsShowsAccessStateAndOpensTheSpecialAccessPages() {
        val act = launch(); act.show("settings")
        assertEquals(1, byTag(act, "access_files").size); assertEquals(1, byTag(act, "access_usage").size)
        val sh = Shadows.shadowOf(act)
        byTag(act, "access_files").first().performClick()
        val i = sh.nextStartedActivity
        assertTrue(i.action == android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        assertEquals("package:" + act.packageName, i.dataString)
        byTag(act, "access_usage").first().performClick()
        assertEquals(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS, sh.nextStartedActivity.action)
    }

    @Test fun imageGoesStraightToTheSystemOpenWithNoPickerOfOurOwn() {
        val img = mk("Pictures/p.png"); val act = launch(); val sh = Shadows.shadowOf(act)
        act.openFileSmart(img)
        assertNull("no in-app picker dialog", ShadowDialog.getLatestDialog())
        val i = sh.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action); assertEquals("image/png", i.type)   // plain VIEW: Android shows its own list with Just once / Always
        assertNotEquals(Intent.ACTION_CHOOSER, i.action)
        assertEquals("home", top(act))
    }

    @Test fun malafatyIsListedAsAnImageAndVideoViewerForTheSystem() {
        val act = launch()
        for ((mime, name) in listOf("image/png" to "a.png", "image/jpeg" to "a.jpg", "video/mp4" to "a.mp4")) {
            val i = Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse("content://media/external/file/1"), mime)
            val r = act.packageManager.queryIntentActivities(i, 0)
            assertTrue("$mime handled by Malafaty", r.any { it.activityInfo.packageName == act.packageName })
        }
    }

    @Test fun incomingViewIntentForAnImageOpensTheViewerWithoutNeedingFileAccess() {
        val f = mk("Pictures/in.png")
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.fromFile(f), "image/png")
        MainActivity.forceStorageAccessForTests = true
        val ctl = org.robolectric.Robolectric.buildActivity(MainActivity::class.java, i).setup(); val act = ctl.get()
        assertEquals("viewer_image", top(act))
        val j = Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.fromFile(mk("Movies/in.mp4")), "video/mp4")
        ctl.newIntent(j)
        assertEquals("viewer_video", top(act))
    }

    @Test fun alwaysExternalFiresPlainViewIntentWithoutOurChooserAndOnceUsesChooser() {
        val vid = mk("Movies/v.mp4"); val act = launch(); val sh = Shadows.shadowOf(act)
        act.openFileSmart(vid)
        val i = sh.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action); assertEquals("video/mp4", i.type)
        act.openExternal(vid, chooser = true)
        assertEquals(Intent.ACTION_CHOOSER, sh.nextStartedActivity.action)
    }

    @Test fun onceInternalDoesNotSaveAChoice() {
        val aud = mk("Music/a.mp3"); val act = launch(); act.openFileSmart(aud)
        (ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog).listView.performItemClick(null, 0, 0)
        assertEquals(OpenPrefs.ASK, OpenPrefs.get(act, "audio")); assertEquals("viewer_audio", top(act))
    }

    @Test fun settingsLetsYouCycleAndResetAudioOpenChoice() {
        val act = launch(); act.show("settings")
        assertTrue(byTag(act, "open_pref_images").isEmpty() && byTag(act, "open_pref_videos").isEmpty())
        byTag(act, "open_pref_audio").first().performClick()
        assertEquals(OpenPrefs.INTERNAL, OpenPrefs.get(act, "audio"))
        byTag(act, "open_pref_audio").first().performClick()
        assertEquals(OpenPrefs.EXTERNAL, OpenPrefs.get(act, "audio"))
        byTag(act, "open_pref_reset").first().performClick()
        assertEquals(OpenPrefs.ASK, OpenPrefs.get(act, "audio"))
    }

    @Test fun storageDiagShowsRawBytesAndPowerOfTwoFlag() {
        StorageDiagScreen.testRaw = StorageDiagScreen.Raw(112_000_000_000L, 58_000_000_000L, 55_000_000_000L, 137_438_953_472L, 58_700_000_000L)
        val act = launch(); act.show("storagediag")
        val t = texts(act).joinToString("\n")
        assertTrue(t.contains("137438953472")); assertTrue(t.contains("128.00 GiB")); assertTrue(t.contains("137.44 GB")); assertTrue(t.contains("YES"))
        val u = 137_438_953_472L - 58_700_000_000L
        assertTrue(t.contains("$u"))
    }

    @Test fun bigFolderIsPagedAndShowMoreRevealsTheRest() {
        val d = File(storageRoot(), "Big").also { it.mkdirs() }
        for (i in 0 until 400) File(d, "f$i.txt").writeText("x")
        val act = launch(); act.show("folders", d.absolutePath)
        val rows = texts(act).count { it.contains(".txt") }
        assertEquals(150, rows)
        byTag(act, "show_more").first().performClick()
        assertEquals(300, texts(act).count { it.contains(".txt") })
    }

    @Test fun sortStillCorrectWithCachedStats() {
        val a = mk("S/a.txt", "1").also { it.setLastModified(1000) }; val b = mk("S/b.txt", "12345").also { it.setLastModified(3000) }
        assertEquals(listOf("b.txt", "a.txt"), SortMode.apply(listOf(a, b), "new").map { it.name })
        assertEquals(listOf("b.txt", "a.txt"), SortMode.apply(listOf(a, b), "size").map { it.name })
        assertEquals(listOf("a.txt", "b.txt"), SortMode.apply(listOf(b, a), "old").map { it.name })
    }

    @Test fun folderRowsShowChildCountsFilledInAfterwards() {
        val d = File(storageRoot(), "Cnt").also { it.mkdirs() }; File(d, "sub").mkdirs(); File(d, "sub/a.txt").writeText("1"); File(d, "sub/b.txt").writeText("1")
        val act = launch(); act.show("folders", d.absolutePath)
        assertTrue(texts(act).any { it.contains("٢") && it.contains("عنصر") })
    }
}
