package com.hima.files

import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Environment
import android.os.Looper
import android.view.View
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import android.app.AppOpsManager
import android.os.Process
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class RenderTest {

    private val outDir = File("/downloads/fm-render")

    @Before fun setUp() {
        Work.inlineForTests = true; Thumbs.inlineForTests = true
        MainActivity.forceStorageAccessForTests = true
        val app = RuntimeEnvironment.getApplication()
        val ops = app.getSystemService(AppOpsManager::class.java)
        Shadows.shadowOf(ops).setMode("android:manage_external_storage", Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        Shadows.shadowOf(ops).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        outDir.mkdirs()
        val root = Environment.getExternalStorageDirectory()
        // disposable fixture tree only, inside Robolectric's sandboxed storage
        File(root, "Download").mkdirs()
        File(root, "Download/تقرير.pdf").writeText("fixture-pdf-content")
        copyRes("photo.png", File(root, "Download/صورة.png"))
        copyRes("song.wav", File(root, "Download/أغنية.wav"))
        File(root, "صور").mkdirs()
        File(root, "فيديوهات").mkdirs()
        copyRes("clip.mp4", File(root, "Download/film-old.mp4"))
        File(root, "Download/film-old.mp4").setLastModified(1000000)
        val big = ByteArray(2 * 1024 * 1024) { (it % 251).toByte() }
        File(root, "film-new.mp4").apply { writeBytes(big); setLastModified(2000000) }
    }

    private fun copyRes(name: String, dest: File) {
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!.use { inp ->
            dest.outputStream().use { inp.copyTo(it) }
        }
    }

    private fun capture(v: View, name: String, wrapHeight: Boolean = false) {
        if (wrapHeight) { pump() }
        if (wrapHeight && v.width > 0 && v.height > 0) {
            val bmp0 = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(bmp0))
            FileOutputStream(File(outDir, "$name.png")).use { bmp0.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return
        }
        val w = 1080; val h = 2200
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(h, if (wrapHeight) View.MeasureSpec.AT_MOST else View.MeasureSpec.EXACTLY))
        val hh = if (wrapHeight) v.measuredHeight else h
        if (wrapHeight) dumpTree(v, "POST ")
        v.layout(0, 0, w, hh)
        val bmp = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        FileOutputStream(File(outDir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (!wrapHeight) assertTrue("blank render: $name", File(outDir, "$name.png").length() > 20000)
    }

    private fun dumpTree(v: View, indent: String = "") {
        println("DUMP " + indent + v.javaClass.simpleName + " vis=" + v.visibility + " " + v.measuredWidth + "x" + v.measuredHeight)
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) dumpTree(v.getChildAt(i), indent + "  ")
    }

    private fun pump() {
        ShadowLooper.idleMainLooper()
    }

    private fun activity(): MainActivity {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        pump()
        return act
    }

    private fun currentScreen(act: MainActivity): Screen {
        val f = MainActivity::class.java.getDeclaredField("stack").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val stack = f.get(act) as ArrayList<Pair<String, Screen>>
        return stack.last().second
    }

    private fun findText(v: View, needle: String): Boolean {
        if (v is android.widget.TextView && v.text.toString().contains(needle)) return true
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) if (findText(v.getChildAt(i), needle)) return true
        }
        return false
    }

    @Test fun renderHome() {
        // deterministic nonzero storage fixture: verifies layout/units with real-looking values
        HomeScreen.statOverride = StorageModel.Input(137_438_953_472L, 112_700_000_000L, 58_700_000_000L, 43_500_000_000L, 14_000_000_000L, 9_000_000_000L, 3_000_000_000L, 21_000_000_000L)
        try {
            val act = activity()
            val root = act.window.decorView.rootView
            capture(root, "01-home")
            // user request 2026-11-21: the download organizer card is gone for good
            assertFalse("منظم التنزيلات must not be on home anymore", findText(root, "منظم التنزيلات"))
            // the pre-download route replaces it: browser tile present
            assertFalse("download-browser tile was removed from home on request", findText(root, "متصفح التنزيل"))
            // storage card must explain the total is the userdata partition, not marketed capacity
            assertTrue("device-capacity label must render", findText(root, "السعة المعلنة للجهاز"))
            assertTrue("system line must be labeled as an estimate", findText(root, "النظام والمحجوز (تقدير)"))
            assertTrue("128 GB capacity must render", findText(root, "١٢٨"))
        } finally {
            HomeScreen.statOverride = null
        }
    }

    @Test fun renderHomeScrolledToBottom() {
        HomeScreen.statOverride = StorageModel.Input(128_000_000_000L, 112_700_000_000L, 46_800_000_000L, 43_500_000_000L, 14_000_000_000L, 9_000_000_000L, 3_000_000_000L, 21_000_000_000L)
        try {
            val act = activity()
            val root = act.window.decorView.rootView
            val w = 1080; val h = 1700 // shorter than content so the scroll area must scroll
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)
            val home = (MainActivity::class.java.getDeclaredField("stack").apply { isAccessible = true }.get(act) as ArrayList<Pair<String, Screen>>).last().second as HomeScreen
            val sc = home.scroll
            val content = sc.getChildAt(0)
            assertTrue("content must exceed viewport for this proof", content.height > sc.height)
            sc.scrollTo(0, content.height - sc.height)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            FileOutputStream(File(outDir, "01b-home-scrolled-bottom.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            println("SCROLL viewport=${sc.height} content=${content.height} scrollY=${sc.scrollY}")
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun westSunsetPreview() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("fm_settings", 0).edit().clear().putString("theme_family", "west").putBoolean("theme_dark", true).commit()
        UiPrefs.reduceMotion = true
        try {
            val act = activity()
            capture(act.window.decorView.rootView, "p1-west-home-dark")
            act.show("settings", null, replace = true)
            pump()
            capture(act.window.decorView.rootView, "p2-west-settings-dark")
        } finally {
            UiPrefs.reduceMotion = false
            app.getSharedPreferences("fm_settings", 0).edit().clear().commit()
        }
    }

    @Test fun renderDrawerAndBrowser() {
        UiPrefs.reduceMotion = true // deterministic placement, no animation mid-capture
        try {
            val act = activity()
            act.openDrawer()
            pump()
            assertTrue(act.isDrawerOpen())
            val root = act.window.decorView.rootView
            assertTrue("drawer shows themes", findText(root, "الثيمات"))
            capture(root, "20-drawer")
            // back closes the drawer instead of leaving the screen
            act.onBackPressed()
            pump()
            assertFalse("drawer must close on back", act.isDrawerOpen())
            // in-app download browser screen
            act.show("browser", replace = true)
            pump()
            capture(act.window.decorView.rootView, "21-browser")
            assertEquals("متصفح التنزيل", currentScreen(act).title)
            // 2026-11-22 phone feedback: on-screen navigation must exist —
            // the browser is a root tab, so the top bar has no back arrow
            val bRoot = act.window.decorView.rootView
            assertTrue("browser must show رجوع", findText(bRoot, "رجوع"))
            assertTrue("browser must show تقدم", findText(bRoot, "تقدم"))
            assertTrue("browser must show تحديث", findText(bRoot, "تحديث"))
        } finally {
            UiPrefs.reduceMotion = false
        }
    }

    @Test fun reduceMotionToggleFlipsVisiblyAndPersists() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("fm_settings", 0).edit().clear().commit()
        UiPrefs.applySaved(app)
        assertFalse(UiPrefs.reduceMotion)
        val act = activity()
        act.show("settings", null, replace = true)
        pump()
        // settings shows فاتح/داكن mode pills first, then the two accessibility toggles
        val buttons = ArrayList<com.google.android.material.button.MaterialButton>()
        fun collect(v: View) {
            if (v is com.google.android.material.button.MaterialButton) buttons.add(v)
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i))
        }
        collect(act.window.decorView.rootView)
        assertTrue("settings must show mode pills + both accessibility toggles first", buttons.size >= 4)
        val motionBtn = buttons[3]
        assertEquals("إيقاف", motionBtn.text.toString())
        motionBtn.performClick()
        pump()
        assertTrue("toggle must persist the pref", UiPrefs.isReduceMotion(app))
        assertTrue("toggle must flip the live static", UiPrefs.reduceMotion)
        assertEquals("button must repaint to مفعّل (was stuck before)", "مفعّل", motionBtn.text.toString())
        motionBtn.performClick()
        pump()
        assertFalse(UiPrefs.isReduceMotion(app))
        assertEquals("إيقاف", motionBtn.text.toString())
        app.getSharedPreferences("fm_settings", 0).edit().clear().commit()
        UiPrefs.applySaved(app)
    }

    @Test fun reduceMotionSkipsScreenFade() {
        val act = activity()
        UiPrefs.reduceMotion = true // after onCreate: applySaved() would overwrite the static
        try {
            act.show("settings", null, replace = true)
            // no pump: with reduced motion the new screen is fully visible at once
            assertEquals(1f, currentScreen(act).alpha, 0.001f)
        } finally {
            UiPrefs.reduceMotion = false
        }
    }

    @Test fun accessibilityOptionsApply() {
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("fm_settings", 0).edit().clear().commit()
        UiPrefs.applySaved(app)
        assertEquals(1f, UiPrefs.fontScale, 0.001f)
        UiPrefs.setFontLarge(app, true)
        assertTrue(UiPrefs.fontScale > 1.1f)
        UiPrefs.setFontLarge(app, false)
        val base = tv(app, "x", 10f).textSize
        UiPrefs.setFontLarge(app, true)
        assertTrue(tv(app, "x", 10f).textSize > base)
        // settings screen exposes the accessibility section
        val act = activity()
        act.show("settings", null, replace = true)
        pump()
        assertTrue(findText(act.window.decorView.rootView, "إمكانية الوصول"))
        assertTrue(findText(act.window.decorView.rootView, "الشرح وعن التطبيق"))
        app.getSharedPreferences("fm_settings", 0).edit().clear().commit()
        UiPrefs.applySaved(app)
    }

    @Test fun renderFolders() {
        val act = activity()
        act.show("folders", File(Environment.getExternalStorageDirectory(), "Download").absolutePath, replace = true)
        pump()
        capture(act.window.decorView.rootView, "02-folders")
    }

    @Test fun renderDownloadAppsAbout() {
        val act = activity()
        act.show("download", replace = true); pump()
        capture(act.window.decorView.rootView, "03-download")
        act.show("apps", replace = true); pump()
        capture(act.window.decorView.rootView, "04-apps")
        act.show("about", replace = true); pump()
        capture(act.window.decorView.rootView, "05-about")
    }

    @Test fun renderAnalysisDupes() {
        val act = activity()
        act.show("analysis", "dupes", replace = true)
        // scan runs on Dispatchers.IO; give it bounded time then capture
        var tries = 0
        while (tries++ < 50) { pump(); Thread.sleep(100) }
        capture(act.window.decorView.rootView, "06-analysis-dupes")
    }

    @Test fun renderSettingsThemes() {
        val act = activity()
        act.show("settings", null, replace = true)
        capture(act.window.decorView.rootView, "08-settings-themes", wrapHeight = true)
        // full content pass: the ScrollView's inner column, so the accessibility
        // and about sections below the fold are pixel-verified too. Composited
        // over the app's real background — the detached body itself is transparent.
        val screen = currentScreen(act)
        val scroll = (screen as android.view.ViewGroup).getChildAt(0) as android.widget.ScrollView
        val body = scroll.getChildAt(0)
        captureOverBackground(body, "22-settings-full")
    }

    /** Detached-body capture composited over the actual display background color. */
    private fun captureOverBackground(v: View, name: String) {
        pump()
        val w = 1080
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                  View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val h = v.measuredHeight
        v.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(C.bg)
        v.draw(canvas)
        FileOutputStream(File(outDir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun renderHomeDarkTheme() {
        // user picked the vice family (dark) before launch; activity applies it on create
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("fm_settings", 0).edit()
            .putString("theme_family", "vice").putBoolean("theme_dark", true).commit()
        val act = activity()
        capture(act.window.decorView.rootView, "09-home-vice")
        // restore original palette for any later tests in this JVM
        RuntimeEnvironment.getApplication()
            .getSharedPreferences("fm_settings", 0).edit().clear().commit()
        ThemeManager.applySaved(RuntimeEnvironment.getApplication())
    }

    @Test fun deleteDialogCancelKeepsFile_confirmDeletes() {
        val act = activity()
        val root = Environment.getExternalStorageDirectory()
        val victim = File(root, "Download/تقرير.pdf")
        assertTrue(victim.exists())
        act.show("folders", File(root, "Download").absolutePath, replace = true)
        pump()
        val screen = currentScreen(act) as FoldersScreen
        val m = FoldersScreen::class.java.getDeclaredMethod("deleteDialog", File::class.java).apply { isAccessible = true }

        m.invoke(screen, victim)
        val dlg = ShadowDialog.getLatestDialog() as? androidx.appcompat.app.AlertDialog
        assertNotNull(dlg)
        dumpTree(dlg!!.window!!.decorView)
        capture(dlg.window!!.decorView, "07-delete-confirm", wrapHeight = true)
        dlg.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        pump()
        assertTrue("cancel must leave file untouched", victim.exists())
        assertEquals("fixture-pdf-content", victim.readText())

        m.invoke(screen, victim)
        val dlg2 = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
        dlg2.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        pump()
        assertFalse("confirm must delete", victim.exists())
    }

    @Test fun renderCategories() {
        CategoriesScreen.fixtureRoot = Environment.getExternalStorageDirectory()
        try {
            val act = activity()
            act.show("categories", "images", replace = true); pump()
            capture(act.window.decorView.rootView, "10-categories-images")
            act.show("categories", "videos", replace = true); pump()
            capture(act.window.decorView.rootView, "11-categories-videos")
        } finally {
            CategoriesScreen.fixtureRoot = null
        }
    }

    @Test fun renderCategoryLayouts() {
        CategoriesScreen.fixtureRoot = Environment.getExternalStorageDirectory()
        val app = RuntimeEnvironment.getApplication()
        try {
            val dl = File(Environment.getExternalStorageDirectory(), "Download")
            for (n in listOf("فاتورة نوفمبر.pdf", "عقد الإيجار.docx", "ميزانية.xlsx", "ملاحظات.txt", "كتاب المحاسبة.pdf", "جدول الحصص.pdf", "تقرير المشروع.docx")) File(dl, n).writeText("sample " + n)
            for (m in listOf("list", "grid", "large")) {
                ViewMode.set(app, m)
                val act = activity()
                act.show("categories", "docs", replace = true); pump()
                capture(act.window.decorView.rootView, "20-layout-$m")
            }
        } finally { CategoriesScreen.fixtureRoot = null; ViewMode.set(app, "list") }
    }

    @Test fun renderAbout() {
        val act = activity()
        act.show("about", null, replace = true); pump()
        capture(act.window.decorView.rootView, "30-about")
    }

    @Test fun renderFoldersRootAndCreateDialog() {
        val act = activity()
        val root = Environment.getExternalStorageDirectory()
        act.show("folders", root.absolutePath, replace = true)
        pump()
        capture(act.window.decorView.rootView, "12-folders-root")
        val screen = currentScreen(act) as FoldersScreen
        val m = FoldersScreen::class.java.getDeclaredMethod("createFolderDialog").apply { isAccessible = true }
        m.invoke(screen)
        pump()
        val dlg = ShadowDialog.getLatestDialog() as? androidx.appcompat.app.AlertDialog
        assertNotNull("create-folder dialog must show", dlg)
        capture(dlg!!.window!!.decorView, "13-create-folder-dialog", wrapHeight = true)
    }

    @Test fun navigationNeverStacksOverlays() {
        val act = activity()
        val containerF = MainActivity::class.java.getDeclaredField("container").apply { isAccessible = true }
        val container = containerF.get(act) as android.view.ViewGroup
        val root = Environment.getExternalStorageDirectory()
        // repeated forward navigation: exactly one screen in the container each time
        act.show("categories", "images"); pump()
        assertEquals(1, container.childCount)
        act.show("folders", File(root, "Download").absolutePath); pump()
        assertEquals(1, container.childCount)
        act.show("categories", "videos"); pump()
        assertEquals(1, container.childCount)
        act.show("folders", root.absolutePath); pump()
        assertEquals(1, container.childCount)
        // repeated back: still exactly one screen, and back stack unwinds to home
        // (folders at Download consumes one back as up-navigation to root)
        act.onBackPressed(); pump(); assertEquals(1, container.childCount)
        act.onBackPressed(); pump(); assertEquals(1, container.childCount)
        act.onBackPressed(); pump(); assertEquals(1, container.childCount)
        act.onBackPressed(); pump(); assertEquals(1, container.childCount)
        act.onBackPressed(); pump()
        assertEquals("home screen must be the single remaining screen", 1, container.childCount)
        assertEquals("Malafaty", currentScreen(act).title)
    }

    @Test fun renderCategoryShowMore() {
        val root = Environment.getExternalStorageDirectory()
        val bulk = File(root, "bulk-fixture")
        bulk.mkdirs()
        for (i in 1..12) File(bulk, "img-%03d.jpg".format(i)).writeBytes(ByteArray(64))
        CategoriesScreen.fixtureRoot = bulk
        try {
            val act = activity()
            act.show("categories", "images", replace = true); pump()
            // small page size so the continuation button fits the capture
            val scr = currentScreen(act) as CategoriesScreen
            val shownF = CategoriesScreen::class.java.getDeclaredField("shown").apply { isAccessible = true }
            shownF.setInt(scr, 5)
            val showF = CategoriesScreen::class.java.getDeclaredMethod("showResults", String::class.java).apply { isAccessible = true }
            showF.invoke(scr, "images")
            pump()
            capture(act.window.decorView.rootView, "14-categories-show-more")
        } finally {
            CategoriesScreen.fixtureRoot = null
            bulk.deleteRecursively()
        }
    }

    @Test fun renderViewersAndPicker() {
        val root = Environment.getExternalStorageDirectory()
        val act = activity()
        act.show("viewer_image", File(root, "Download/صورة.png").absolutePath, replace = true); pump()
        capture(act.window.decorView.rootView, "15-viewer-image")
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
            org.robolectric.shadows.util.DataSource.toDataSource(File(root, "Download/أغنية.wav").absolutePath),
            org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(3000, 0))
        act.show("viewer_audio", File(root, "Download/أغنية.wav").absolutePath, replace = true); pump()
        capture(act.window.decorView.rootView, "16-player-audio")
        act.show("viewer_video", File(root, "Download/film-old.mp4").absolutePath, replace = true); pump()
        capture(act.window.decorView.rootView, "17-player-video")
        act.show("picker", File(root, "Download/تقرير.pdf").absolutePath, replace = true); pump()
        capture(act.window.decorView.rootView, "18-picker")
    }

    @Test fun renderLauncherIcon() {
        val act = activity()
        val d = act.resources.getDrawable(R.mipmap.ic_launcher, act.theme)
        val bmp = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 432, 432)
        d.draw(Canvas(bmp))
        FileOutputStream(File(outDir, "19-icon.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val colors = mutableSetOf<Int>()
        for (x in 0 until 432 step 6) for (y in 0 until 432 step 6) colors.add(bmp.getPixel(x, y))
        assertTrue("icon should render a real gradient, got ${colors.size} colors", colors.size > 50)
    }

    @Test fun moveViaFolderPicker() {
        val root = Environment.getExternalStorageDirectory()
        val victim = File(root, "film-new.mp4")
        assertTrue(victim.exists())
        val act = activity()
        act.show("picker", victim.absolutePath, replace = true); pump()
        val scr = currentScreen(act) as FolderPickerScreen
        val pathF = FolderPickerScreen::class.java.getDeclaredField("path").apply { isAccessible = true }
        pathF.set(scr, File(root, "Download").absolutePath)
        val m = FolderPickerScreen::class.java.getDeclaredMethod("pickHere").apply { isAccessible = true }
        m.invoke(scr); pump()
        assertFalse(victim.exists())
        assertTrue(File(root, "Download/film-new.mp4").exists())
    }

    private fun allViews(v: View, out: MutableList<View> = ArrayList()): List<View> {
        out.add(v); if (v is android.view.ViewGroup) for (i in 0 until v.childCount) allViews(v.getChildAt(i), out); return out
    }
    private fun byTag(act: MainActivity, t: String) = allViews(act.window.decorView.rootView).filter { it.tag == t }
    private fun clickTag(act: MainActivity, t: String) { val v = byTag(act, t).first(); v.performClick(); pump() }
    private fun rowFor(act: MainActivity, name: String): View {
        val tvv = allViews(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().first { it.text.toString().contains(name) }
        var p: View? = tvv; while (p != null && !p.hasOnClickListeners()) p = p.parent as? View; return p!!
    }
    private fun openFolders(act: MainActivity, rel: String): File {
        val dir = File(Environment.getExternalStorageDirectory(), rel)
        act.show("folders", dir.absolutePath, replace = true); pump(); return dir
    }
    private fun inline() { Work.inlineForTests = true; Thumbs.inlineForTests = true }

    @Test fun renderHome11Tiles() {
        HomeScreen.statOverride = StorageModel.Input(128_000_000_000L, 112_700_000_000L, 46_800_000_000L, 43_500_000_000L, 14_000_000_000L, 9_000_000_000L, 3_000_000_000L, 21_000_000_000L)
        try {
            val act = activity(); val root = act.window.decorView.rootView
            assertTrue(findText(root, "سلة المحذوفات")); assertTrue(findText(root, "المفضلة"))
            capture(root, "40-home-11")
            val sv = allViews(root).filterIsInstance<android.widget.ScrollView>().firstOrNull()
            sv?.fullScroll(View.FOCUS_DOWN); pump()
            val bmpH = (sv?.getChildAt(0)?.height ?: 0)
            println("HOME content height $bmpH")
        } finally { HomeScreen.statOverride = null }
    }

    @Test fun selectDeleteGoesToTrashThenRestoreFromTrashScreen() {
        inline(); Trash.rootBase = Environment.getExternalStorageDirectory()
        try {
            val act = activity(); val dir = openFolders(act, "Download")
            val target = File(dir, "تقرير.pdf"); assertTrue(target.exists())
            clickTag(act, "select_chip")
            rowFor(act, "تقرير.pdf").performClick(); pump()
            capture(act.window.decorView.rootView, "41-select-bar")
            assertTrue(allViews(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().any { it.text.toString().contains("✓") })
            clickTag(act, "sel_delete"); pump()
            val dlg = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).performClick(); pump()
            assertFalse("moved out", target.exists())
            assertEquals(1, Trash.list().size)
            act.show("trash", null); pump()
            capture(act.window.decorView.rootView, "42-trash")
            clickTag(act, "trash_restore"); pump()
            assertTrue("restored", target.exists()); assertEquals("fixture-pdf-content", target.readText())
            assertEquals(0, Trash.list().size)
        } finally { Trash.rootBase = null; Work.inlineForTests = false; Thumbs.inlineForTests = false }
    }

    @Test fun multiCopyAndMoveThroughPickerKeepOrMoveFiles() {
        inline()
        try {
            val act = activity(); val root = Environment.getExternalStorageDirectory()
            val dest = File(root, "Qdest").also { it.mkdirs() }
            val a = File(root, "Download/تقرير.pdf"); val b = File(root, "Download/صورة.png")
            PickerRequest.files = listOf(a, b); PickerRequest.copy = true
            act.show("picker", "multi", replace = false); pump()
            val scr = currentScreen(act)
            val m = scr.javaClass.getDeclaredField("path").apply { isAccessible = true }; m.set(scr, dest.absolutePath)
            val ph = scr.javaClass.getDeclaredMethod("pickHere").apply { isAccessible = true }; ph.invoke(scr); pump()
            assertTrue(a.exists() && b.exists()); assertTrue(File(dest, "تقرير.pdf").exists() && File(dest, "صورة.png").exists())
            PickerRequest.files = listOf(a, b); PickerRequest.copy = false
            act.show("picker", "multi", replace = false); pump()
            val dest2 = File(root, "Qdest2").also { it.mkdirs() }
            val scr2 = currentScreen(act); m.set(scr2, dest2.absolutePath); ph.invoke(scr2); pump()
            assertFalse(a.exists()); assertFalse(b.exists())
            assertEquals("fixture-pdf-content", File(dest2, "تقرير.pdf").readText()); assertTrue(File(dest2, "صورة.png").exists())
            assertTrue("earlier copies untouched", File(dest, "تقرير.pdf").exists())
        } finally { Work.inlineForTests = false; Thumbs.inlineForTests = false }
    }

    @Test fun gridShowsRealThumbnailForImage() {
        inline()
        try {
            val act = activity(); val dir = openFolders(act, "Download")
            ViewMode.set(act, "large"); act.show("folders", dir.absolutePath, replace = true); pump()
            val imgs = allViews(act.window.decorView.rootView).filterIsInstance<android.widget.ImageView>().filter { it.drawable is androidx.core.graphics.drawable.RoundedBitmapDrawable }
            assertTrue("a real bitmap thumbnail must be set", imgs.isNotEmpty())
            capture(act.window.decorView.rootView, "43-grid-thumbs")
            assertNotNull(Thumbs.decode(File(dir, "صورة.png"), 128))
        } finally { Work.inlineForTests = false; Thumbs.inlineForTests = false }
    }

    @Test fun favoriteFolderToggleAndFavoritesScreenOpensIt() {
        val act = activity(); val dir = openFolders(act, "Download")
        FavStore.toggle(act, dir.absolutePath); assertTrue(FavStore.has(act, dir.absolutePath))
        act.show("favorites", null, replace = false); pump()
        assertTrue(findText(act.window.decorView.rootView, "Download"))
        capture(act.window.decorView.rootView, "44-favorites")
        rowFor(act, "Download").performClick(); pump()
        assertTrue(FavStore.toggle(act, dir.absolutePath).not())
    }

    @Test fun sortChipChangesOrderOfFolderView() {
        val act = activity(); val dir = openFolders(act, "Download")
        SortMode.set(act, "name"); act.show("folders", dir.absolutePath, replace = true); pump()
        val names = allViews(act.window.decorView.rootView).filterIsInstance<android.widget.TextView>().map { it.text.toString() }
        val ia = names.indexOfFirst { it.contains("film-old") }; val ib = names.indexOfFirst { it.contains("تقرير") }
        assertTrue(ia in 0 until ib)
        SortMode.set(act, "new")
    }

    @Test fun videoThumbnailDecodeAttempt() {
        val v = File(Environment.getExternalStorageDirectory(), "Download/film-old.mp4")
        val b = Thumbs.decode(v, 128)
        println("VIDEO_THUMB_RESULT " + (b != null))
        File(outDir, "video-thumb-result.txt").writeText(if (b != null) "decoded ${b.width}x${b.height}" else "null (Robolectric has no video decoder)")
        assertTrue(Thumbs.isMedia(v))
    }

    @Test fun renderSettingsAccessAndOpenChoices() {
        val act = activity(); act.show("settings", replace = true); pump()
        val sv = allViews(act.window.decorView.rootView).filterIsInstance<android.widget.ScrollView>().first()
        val y = allViews(sv).first { it is android.widget.TextView && (it as android.widget.TextView).text.toString().contains("الوصول للبيانات") }
        var top = 0; var p: View = y; while (p !== sv.getChildAt(0)) { top += p.top; p = p.parent as View }
        sv.scrollTo(0, top); pump()
        capture(act.window.decorView.rootView, "50-settings-access-open")
    }

    @Test fun renderStorageDiag() {
        StorageDiagScreen.testRaw = StorageDiagScreen.Raw(112_000_000_000L, 58_000_000_000L, 55_000_000_000L, 137_438_953_472L, 58_700_000_000L)
        try { val act = activity(); act.show("storagediag", replace = true); pump(); capture(act.window.decorView.rootView, "51-storage-diag") } finally { StorageDiagScreen.testRaw = null }
    }

    @Test fun renderOpenWithDialog() {
        val act = activity(); act.openFileSmart(File(Environment.getExternalStorageDirectory(), "Download/صورة.png")); pump()
        val dlg = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
        capture(dlg.window!!.decorView, "52-open-with", wrapHeight = true)
    }

    @Test fun renderCategoriesUnreadableNotice() {
        MediaIndex.testSource = { null }; CategoriesScreen.fixtureRoot = Environment.getExternalStorageDirectory()
        try { val act = activity(); act.show("categories", "audio", replace = true); pump(); capture(act.window.decorView.rootView, "53-categories-unreadable") }
        finally { MediaIndex.testSource = null; CategoriesScreen.fixtureRoot = null }
    }
}
