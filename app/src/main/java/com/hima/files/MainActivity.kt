package com.hima.files

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

abstract class Screen(ctx: MainActivity) : FrameLayout(ctx) {
    val act: MainActivity = ctx
    abstract val title: String
    open fun onShow() {}
    open fun onLeave() {}
}

class MainActivity : AppCompatActivity() {

    private lateinit var container: FrameLayout
    private var topBar: View? = null
    /** Full-screen media: hides Malafaty's top bar and the system bars; visible=true restores them. */
    fun setChrome(visible: Boolean) {
        topBar?.visibility = if (visible) View.VISIBLE else View.GONE
        val c = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        if (visible) c.show(androidx.core.view.WindowInsetsCompat.Type.systemBars()) else { c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
    }
    private lateinit var titleView: TextView
    private lateinit var backBtn: TextView
    private lateinit var navBar: LinearLayout
    private var drawerLayer: FrameLayout? = null
    private var drawerPanel: LinearLayout? = null
    private val stack = ArrayList<Pair<String, Screen>>()
    var pendingShareUrl: String? = null
    /** Image/video opened from another app (or from Malafaty through the system chooser): viewer name + uri string. */
    var pendingMedia: Pair<String, String>? = null

    companion object {
        // test-only seam: Robolectric's Environment.isExternalStorageManager() is not
        // implemented; production never sets this
        @Volatile var forceStorageAccessForTests = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.applySaved(this)
        handleShare(intent)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        UiPrefs.applySaved(this)
        val pal = ThemeManager.current(this)
        window.statusBarColor = pal.bgTop; window.navigationBarColor = pal.bgBottom
        if (ThemeManager.isLight(pal)) {
            var f = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (android.os.Build.VERSION.SDK_INT >= 26) f = f or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = f
        }
        val base = FrameLayout(this)
        base.background = ThemeManager.rootBackground(this)
        base.addView(FlowView(this, pal, !UiPrefs.reduceMotion), FrameLayout.LayoutParams(-1, -1))
        if (pal.family == "vice") base.addView(ImageView(this).apply {
            setImageResource(R.drawable.bg_palms); alpha = 0.16f; scaleType = ImageView.ScaleType.CENTER_CROP
        }, FrameLayout.LayoutParams(-1, -1))
        val root = col(this)

        // Top bar (transparent so the themed gradient shows through)
        val top = row(this).apply {
            setPadding(dpf(16), dpf(12), dpf(16), dpf(12))
        }
        topBar = top
        backBtn = tv(this, "‹", 28f, C.brand, true).apply {
            visibility = View.GONE
            setOnClickListener { onBackPressed() }
            setPadding(dpf(8), 0, dpf(8), 0)
        }
        titleView = tv(this, "", 20f, C.ink, true)
        // قائمة الثيمات الجانبية (تفتح على الشمال كما طلب المستخدم)
        val menuBtn = tv(this, "☰", 24f, C.brand, true).apply {
            setPadding(dpf(8), 0, dpf(4), 0)
            setOnClickListener { openDrawer() }
        }
        // زر شمس/قمر ثابت: يبدّل نفس العائلة بين فاتح وداكن — نفس سلوك COLTON
        val dk = ThemeManager.isDark(this)
        val darkBtn = tv(this, if (dk) "☀" else "☾", 22f, C.brand, true).apply {
            setPadding(dpf(8), 0, dpf(8), 0)
            setOnClickListener {
                ThemeManager.select(this@MainActivity, ThemeManager.savedFamily(this@MainActivity), !dk)
                recreate()
            }
        }
        top.addView(menuBtn, lp(-2, -2))
        top.addView(backBtn, lp(-2, -2))
        top.addView(titleView, lp(0, -2).apply { weight = 1f; marginStart = dpf(4) })
        top.addView(darkBtn, lp(-2, -2))
        root.addView(top, lp(-1, -2))

        container = FrameLayout(this)
        root.addView(container, lp(-1, 0).apply { weight = 1f })

        // bottom tab bar removed (user, 2026-11-24): home has center buttons, a storage card and a search bar
        navBar = row(this)
        base.addView(root, FrameLayout.LayoutParams(-1, -1))

        setContentView(base)

        if (pendingMedia != null) {
            val (n, u) = pendingMedia!!; pendingMedia = null
            show(n, u, replace = true)
        } else if (!hasStorageAccess()) {
            showPermissionScreen()
        } else if (pendingShareUrl != null) {
            // shared/opened links go straight into the in-app browser, not the paste box
            show("browser", replace = true)
        } else {
            show("home", replace = true)
        }
    }

    /**
     * Left drawer: the theme interface the user asked the ☰ button to open.
     * Current theme on top, the compact theme squares under it. Slides in
     * from the physical left edge; scrim tap or back closes it.
     */
    fun openDrawer() {
        if (drawerLayer != null) return
        val layer = FrameLayout(this)
        val scrim = View(this).apply {
            setBackgroundColor(0x99000000.toInt())
            alpha = 0f
            setOnClickListener { closeDrawer() }
        }
        layer.addView(scrim, FrameLayout.LayoutParams(-1, -1))

        val panelW = (resources.displayMetrics.widthPixels * 0.82f).toInt().coerceAtMost(dpf(340))
        val panel = col(this)
        val panelBg = android.graphics.drawable.GradientDrawable().apply {
            setColor(C.card)
            cornerRadii = floatArrayOf(0f, 0f, dpf(18).toFloat(), dpf(18).toFloat(), dpf(18).toFloat(), dpf(18).toFloat(), 0f, 0f)
        }
        panel.background = panelBg
        panel.elevation = dpf(16).toFloat()

        val inner = col(this, dpf(16))
        val scroll = android.widget.ScrollView(this)
        scroll.addView(inner)
        panel.addView(scroll, lp(-1, -1))

        inner.addView(tv(this, "الثيمات", 19f, C.ink, true))
        inner.addView(spacer(this, 12))
        // نفس شبكة سمات COLTON: مربع بتدرج الوضع الحالي لكل عائلة
        inner.addView(ThemeManager.themeGrid(this, 2, panelW - dpf(32)) { closeDrawer(); recreate() })
        inner.addView(spacer(this, 12))
        val settingsBtn = btn(this, "الإعدادات", false)
        settingsBtn.setOnClickListener { closeDrawer(); show("settings") }
        inner.addView(settingsBtn, lp(-1, -2))
        inner.addView(spacer(this, 24))

        // panel anchored to the physical LEFT edge, as requested ("يفتح على الشمال")
        val plp = FrameLayout.LayoutParams(panelW, -1).apply { gravity = android.view.Gravity.LEFT }
        layer.addView(panel, plp)

        val decor = window.decorView as android.view.ViewGroup
        decor.addView(layer, FrameLayout.LayoutParams(-1, -1))
        drawerLayer = layer
        drawerPanel = panel

        panel.translationX = -panelW.toFloat()
        if (UiPrefs.reduceMotion) {
            panel.translationX = 0f; scrim.alpha = 1f
        } else {
            panel.animate().translationX(0f).setDuration(220).start()
            scrim.animate().alpha(1f).setDuration(220).start()
        }
    }

    fun closeDrawer() {
        val layer = drawerLayer ?: return
        val panel = drawerPanel
        drawerLayer = null
        drawerPanel = null
        val decor = window.decorView as android.view.ViewGroup
        if (UiPrefs.reduceMotion || panel == null) {
            decor.removeView(layer)
        } else {
            panel.animate().translationX(-panel.width.toFloat()).setDuration(180)
                .withEndAction { decor.removeView(layer) }.start()
            layer.getChildAt(0)?.animate()?.alpha(0f)?.setDuration(180)?.start()
        }
    }

    fun isDrawerOpen() = drawerLayer != null

    private fun addNavTab(bar: LinearLayout, label: String, id: String) {
        val t = tv(this, label, 11.5f, C.sub).apply {
            gravity = android.view.Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            maxLines = 1
            setPadding(0, dpf(6), 0, dpf(6))
            setOnClickListener { switchTab(id) }
        }
        bar.addView(t, lp(0, -2).apply { weight = 1f })
        t.tag = id
    }

    private fun highlightTab(id: String) {
        for (i in 0 until navBar.childCount) {
            val c = navBar.getChildAt(i) as TextView
            val active = c.tag == id
            c.setTextColor(if (active) C.brand else C.sub)
            c.setTypeface(null, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    private fun switchTab(id: String) {
        // home is always the root; other destinations sit on top of it so Back returns home
        stack.forEach { it.second.onLeave() }
        stack.clear()
        container.removeAllViews()
        show("home", replace = true)
        if (id != "home") show(id)
    }

    fun hasStorageAccess(): Boolean =
        if (forceStorageAccessForTests) true
        else if (android.os.Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** The exact special-access page for this app; falls back to the general list, then app details. */
    fun openAllFilesAccessSettings() {
        val tries = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        for (i in tries) { try { startActivity(i); return } catch (e: Exception) { } }
        android.widget.Toast.makeText(this, "مقدرتش أفتح شاشة الوصول. افتحها من إعدادات أندرويد > التطبيقات > Malafaty", android.widget.Toast.LENGTH_LONG).show()
    }

    fun hasUsageAccessNow(): Boolean = try {
        val ops = getSystemService(android.app.AppOpsManager::class.java)
        val mode = if (android.os.Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        mode == android.app.AppOpsManager.MODE_ALLOWED
    } catch (e: Exception) { false }

    fun requestStorageAccess() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            openAllFilesAccessSettings()
        } else {
            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 7)
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasStorageAccess() && stack.isEmpty()) show("home", replace = true)
        else if (hasStorageAccess() && stack.size == 1 && stack[0].first == "perm") {
            stack.clear(); container.removeAllViews(); show("home", replace = true)
        }
        stack.lastOrNull()?.second?.onShow()
    }

    private fun showPermissionScreen() {
        val s = object : Screen(this) {
            override val title = "Malafaty"
        }
        val c = col(this, dpf(24))
        c.addView(spacer(this, 60))
        c.addView(tv(this, "Malafaty", 26f, C.ink, true))
        c.addView(spacer(this, 12))
        c.addView(tv(this, "عشان يشتغل، التطبيق محتاج صلاحية الوصول لكل الملفات على التخزين المشترك. من غيرها مش هيقدر يعرض ولا ينظم ملفاتك.", 15f, C.sub))
        c.addView(spacer(this, 20))
        val b = btn(this, "امنح الصلاحية", true, C.amber)
        b.setOnClickListener { requestStorageAccess() }
        c.addView(b, lp(-1, -2))
        s.addView(c)
        stack.add("perm" to s)
        container.addView(s)
        titleView.text = s.title
    }

    fun makeScreen(name: String, arg: String? = null): Screen = when (name) {
        "home" -> HomeScreen(this)
        "folders" -> FoldersScreen(this, arg)
        "categories" -> CategoriesScreen(this, arg)
        "picker" -> FolderPickerScreen(this, arg)
        "viewer_image" -> ImageViewerScreen(this, arg)
        "viewer_audio" -> AudioPlayerScreen(this, arg)
        "viewer_video" -> VideoPlayerScreen(this, arg)
        "download" -> DownloadScreen(this)
        "browser" -> BrowserScreen(this)
        "apps" -> AppsScreen(this)
        "appdetail" -> AppDetailScreen(this, arg ?: "")
        "analysis" -> AnalysisScreen(this, arg)
        "about" -> AboutScreen(this)
        "trash" -> TrashScreen(this)
        "favorites" -> FavoritesScreen(this)
        "settings" -> SettingsScreen(this)
        "storagediag" -> StorageDiagScreen(this)
        "search" -> SearchScreen(this)
        else -> HomeScreen(this)
    }

    /**
     * Full-replacement navigation: the previous screen leaves the container
     * before the new one is added, so destinations never stack or slide over
     * each other. The back stack still remembers the path.
     */
    fun show(name: String, arg: String? = null, replace: Boolean = false) {
        val s = makeScreen(name, arg)
        if (replace && stack.isNotEmpty()) {
            val old = stack.removeAt(stack.size - 1)
            old.second.onLeave()
        }
        stack.lastOrNull()?.second?.onLeave()
        container.removeAllViews()
        stack.add(name to s)
        container.addView(s, FrameLayout.LayoutParams(-1, -1))
        if (UiPrefs.reduceMotion) {
            s.alpha = 1f
        } else {
            s.alpha = 0f
            s.animate().alpha(1f).setDuration(120).start()
        }
        titleView.text = s.title
        backBtn.visibility = if (stack.size > 1) View.VISIBLE else View.GONE
        if (stack.size == 1) highlightTab(name)
        s.onShow()
    }

    override fun onBackPressed() {
        if (isDrawerOpen()) { closeDrawer(); return }
        val cur = stack.lastOrNull()
        if (cur != null && cur.first == "browser" && (cur.second as BrowserScreen).goBack()) return
        // folders: Back returns to the screen that opened it; going up a level uses the in-screen "up" row
        if (cur != null && cur.first == "picker" && (cur.second as FolderPickerScreen).goUp()) return
        if (stack.size > 1) {
            val old = stack.removeAt(stack.size - 1)
            old.second.onLeave()
            container.removeAllViews()
            val top = stack.last()
            container.addView(top.second, FrameLayout.LayoutParams(-1, -1))
            titleView.text = top.second.title
            backBtn.visibility = if (stack.size > 1) View.VISIBLE else View.GONE
            if (stack.size == 1) highlightTab(top.first)
            top.second.onShow()
        } else {
            super.onBackPressed()
        }
    }

    private fun handleShare(i: Intent?) {
        when (i?.action) {
            Intent.ACTION_SEND -> {
                val text = i.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    val m = Regex("https?://\\S+").find(text)
                    pendingShareUrl = m?.value ?: text.trim()
                }
            }
            Intent.ACTION_VIEW -> {
                i.dataString?.takeIf { it.startsWith("http://") || it.startsWith("https://") }?.let { pendingShareUrl = it }
                val d = i.data
                if (d != null && (d.scheme == "content" || d.scheme == "file")) {
                    val mime = i.type ?: contentResolver.getType(d) ?: mimeOf(d.lastPathSegment ?: "")
                    if (mime.startsWith("image/")) pendingMedia = "viewer_image" to d.toString()
                    else if (mime.startsWith("video/")) pendingMedia = "viewer_video" to d.toString()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
        pendingMedia?.let { (n, u) -> pendingMedia = null; show(n, u); return }
        if (pendingShareUrl != null) { switchTab("browser") }
    }
}
