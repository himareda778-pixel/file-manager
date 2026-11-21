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
    private lateinit var titleView: TextView
    private lateinit var backBtn: TextView
    private lateinit var navBar: LinearLayout
    private val stack = ArrayList<Pair<String, Screen>>()
    var pendingShareUrl: String? = null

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

        val root = col(this)
        root.background = ThemeManager.rootBackground(this)

        // Top bar (transparent so the themed gradient shows through)
        val top = row(this).apply {
            setPadding(dpf(16), dpf(12), dpf(16), dpf(12))
        }
        backBtn = tv(this, "‹", 28f, C.sub, true).apply {
            visibility = View.GONE
            setOnClickListener { onBackPressed() }
            setPadding(dpf(8), 0, dpf(8), 0)
        }
        titleView = tv(this, "", 20f, C.ink, true)
        // Version badge follows BuildConfig so it can never drift from the release.
        val badge = chip(this, ar(BuildConfig.VERSION_NAME).replace('.', '٫'), C.amber, C.amberSoft)
        // Left-side menu: settings + about
        val menuBtn = tv(this, "☰", 22f, C.sub, true).apply {
            setPadding(dpf(8), 0, dpf(4), 0)
            setOnClickListener { showMainMenu() }
        }
        top.addView(backBtn, lp(-2, -2))
        top.addView(titleView, lp(0, -2).apply { weight = 1f; marginStart = dpf(4) })
        top.addView(badge, lp(-2, -2))
        top.addView(menuBtn, lp(-2, -2))
        root.addView(top, lp(-1, -2))

        container = FrameLayout(this)
        root.addView(container, lp(-1, 0).apply { weight = 1f })

        navBar = row(this).apply {
            setBackgroundColor(C.card)
            setPadding(dpf(6), dpf(6), dpf(6), dpf(6))
            elevation = dpf(8).toFloat()
        }
        addNavTab(navBar, "الرئيسية", "home")
        addNavTab(navBar, "الفولدرات", "folders")
        addNavTab(navBar, "تنزيل", "download")
        addNavTab(navBar, "التطبيقات", "apps")
        addNavTab(navBar, "الإعدادات", "settings")
        root.addView(navBar, lp(-1, -2))

        setContentView(root)

        if (!hasStorageAccess()) {
            showPermissionScreen()
        } else {
            show("home", replace = true)
        }
    }

    private fun showMainMenu() {
        val items = arrayOf("الإعدادات", "الشرح")
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> show("settings")
                    else -> show("about")
                }
            }
            .show()
    }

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
        // tabs map to root screens
        stack.forEach { it.second.onLeave() }
        stack.clear()
        container.removeAllViews()
        show(id, replace = true)
    }

    fun hasStorageAccess(): Boolean =
        if (forceStorageAccessForTests) true
        else if (android.os.Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun requestStorageAccess() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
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
        "recent" -> RecentScreen(this)
        "picker" -> FolderPickerScreen(this, arg)
        "viewer_image" -> ImageViewerScreen(this, arg)
        "viewer_audio" -> AudioPlayerScreen(this, arg)
        "viewer_video" -> VideoPlayerScreen(this, arg)
        "download" -> DownloadScreen(this)
        "apps" -> AppsScreen(this)
        "appdetail" -> AppDetailScreen(this, arg ?: "")
        "analysis" -> AnalysisScreen(this, arg)
        "about" -> AboutScreen(this)
        "settings" -> SettingsScreen(this)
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
        s.alpha = 0f
        s.animate().alpha(1f).setDuration(120).start()
        titleView.text = s.title
        backBtn.visibility = if (stack.size > 1) View.VISIBLE else View.GONE
        if (stack.size == 1) highlightTab(name)
        s.onShow()
    }

    override fun onBackPressed() {
        val cur = stack.lastOrNull()
        if (cur != null && cur.first == "folders" && (cur.second as FoldersScreen).goUp()) return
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
        if (i?.action == Intent.ACTION_SEND) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) {
                val m = Regex("https?://\\S+").find(text)
                pendingShareUrl = m?.value ?: text.trim()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
        if (pendingShareUrl != null) { switchTab("download") }
    }
}
