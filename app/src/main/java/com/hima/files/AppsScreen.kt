package com.hima.files

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppEntry(val label: String, val pkg: String, var total: Long, var app: Long, var data: Long, var cache: Long)

class AppsScreen(a: MainActivity) : Screen(a) {

    override val title = "مساحة التطبيقات"
    private val body = col(act, act.dpf(16))

    init {
        val scroll = ScrollView(act)
        scroll.addView(body)
        addView(scroll)
    }

    override fun onShow() { load() }

    private fun hasUsageAccess(): Boolean {
        val ops = act.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), act.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), act.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onLeave() { scope.cancel() }

    /** The permission card, kept apart from the list so the async rebuild cannot wipe it. */
    private fun permissionCard(): View {
        val c = card(act, bgColor = C.amberSoft)
        val v = col(act)
        v.addView(tv(act, "صلاحية «الوصول لبيانات الاستخدام»", 16f, C.ink, true))
        v.addView(spacer(act, 8))
        v.addView(tv(act, "عشان أعرض مساحة كل تطبيق بدقة (تطبيق + بيانات + كاش)، أندرويد بيشترط الصلاحية دي من الإعدادات. من غيرها أقدر أعرض أسماء التطبيقات بس.", 14f, C.sub))
        v.addView(spacer(act, 12))
        val b = btn(act, "افتح الإعدادات", true, C.amber)
        b.setOnClickListener { act.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        v.addView(b, lp(-1, -2))
        c.addView(v)
        return c
    }

    private fun load() {
        body.removeAllViews()
        // the card used to be added here and then deleted by removeAllViews() when the list arrived
        if (!hasUsageAccess()) { body.addView(permissionCard()); body.addView(spacer(act, 14)) }
        val listHolder = col(act)
        listHolder.addView(tv(act, "بيتم التحميل…", 14f, C.sub))
        body.addView(listHolder)
        scope.launch {
            val apps = withContext(Dispatchers.IO) { loadApps() }
            listHolder.removeAllViews()
            if (apps.isEmpty()) {
                listHolder.addView(tv(act, "مفيش تطبيقات اتلقت.", 14f, C.sub))
                return@launch
            }
            val withSizes = apps.any { it.total > 0 }
            if (withSizes) buildSummary(apps)
            buildList(apps)
        }
    }

    private fun loadApps(): List<AppEntry> {
        val pm = act.packageManager
        val installed = pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 || it.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0 }
            .filter { it.packageName != act.packageName }
        val stats = act.getSystemService(StorageStatsManager::class.java)
        val usage = hasUsageAccess()
        val out = ArrayList<AppEntry>()
        for (ai in installed) {
            val label = pm.getApplicationLabel(ai).toString()
            var total = 0L; var appB = 0L; var dataB = 0L; var cacheB = 0L
            if (usage) {
                try {
                    val s = stats.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, ai.packageName, Process.myUserHandle())
                    appB = s.appBytes; dataB = s.dataBytes; cacheB = s.cacheBytes
                    total = appB + dataB
                } catch (e: Exception) { }
            }
            out.add(AppEntry(label, ai.packageName, total, appB, dataB, cacheB))
        }
        return if (usage) out.sortedByDescending { it.total } else out.sortedBy { it.label }
    }

    private fun buildSummary(apps: List<AppEntry>) {
        val totalSum = apps.sumOf { it.total }
        val c = card(act)
        val v = col(act)
        v.addView(tv(act, "التطبيقات والبيانات: " + fmtSize(totalSum), 17f, C.ink, true))
        v.addView(tv(act, ar("${apps.size}") + " تطبيق", 13f, C.sub))
        v.addView(spacer(act, 10))
        val top = apps.take(5)
        val max = (top.firstOrNull()?.total ?: 1L).coerceAtLeast(1L)
        val cols = intArrayOf(C.green, C.red, C.amber, C.blue, C.purple)
        top.forEachIndexed { i, ap ->
            val r = row(act)
            r.addView(tv(act, ap.label, 13f, C.ink), lp(act.dpf(90), -2))
            val track = View(act).apply { setBackgroundColor(C.track) }
            val fill = View(act).apply { setBackgroundColor(cols[i % cols.size]) }
            val fl = FrameLayoutTrack(act, track, fill)
            r.addView(fl, lp(0, act.dpf(8)).apply { weight = 1f; marginStart = act.dpf(8) })
            r.addView(tv(act, fmtSize(ap.total), 12f, C.sub), lpm(-2, -2, act.dpf(8), 0, 0, 0))
            v.addView(r)
            v.addView(spacer(act, 6))
            fl.post { fl.setRatio(ap.total.toFloat() / max) }
        }
        c.addView(v)
        body.addView(c)
        body.addView(spacer(act, 14))
    }

    private fun buildList(apps: List<AppEntry>) {
        for (ap in apps) {
            val c = card(act, pad = 12)
            val r = row(act)
            try {
                val ic = ImageView(act).apply { setImageDrawable(act.packageManager.getApplicationIcon(ap.pkg)) }
                r.addView(ic, lp(act.dpf(40), act.dpf(40)))
            } catch (e: Exception) { }
            val t = col(act)
            t.addView(tv(act, ap.label, 15f, C.ink, true))
            t.addView(tv(act, if (ap.total > 0) fmtSize(ap.total) else ap.pkg, 12f, C.sub))
            r.addView(t, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(12) })
            r.addView(tv(act, "‹", 20f, C.sub))
            c.addView(r)
            c.setOnClickListener { act.show("appdetail", ap.pkg) }
            body.addView(c)
            body.addView(spacer(act, 8))
        }
        body.addView(spacer(act, 24))
    }
}

class FrameLayoutTrack(ctx: android.content.Context, private val track: View, private val fill: View) : android.widget.FrameLayout(ctx) {
    init { addView(track); addView(fill) }
    fun setRatio(r: Float) {
        val w = width
        if (w > 0) fill.layoutParams = LayoutParams((w * r).toInt().coerceAtLeast(2), -1)
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (fill.layoutParams.width > 0 && w > 0) {
            val r = fill.layoutParams.width.toFloat() / oldw.coerceAtLeast(1)
            fill.layoutParams = LayoutParams((w * r).toInt(), -1)
        }
    }
}

class AppDetailScreen(a: MainActivity, private val pkg: String) : Screen(a) {
    override val title = "تفاصيل التطبيق"

    init {
        val scroll = ScrollView(a)
        val body = col(a, a.dpf(16))
        scroll.addView(body)
        addView(scroll)

        val pm = a.packageManager
        val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
        val c = card(a)
        val v = col(a)
        val head = row(a)
        try {
            val ic = ImageView(a).apply { setImageDrawable(pm.getApplicationIcon(pkg)) }
            head.addView(ic, lp(a.dpf(48), a.dpf(48)))
        } catch (e: Exception) { }
        val tt = col(a)
        tt.addView(tv(a, label, 18f, C.ink, true))
        tt.addView(tv(a, pkg, 12f, C.sub))
        head.addView(tt, lp(0, -2).apply { weight = 1f; marginStart = a.dpf(12) })
        v.addView(head)
        v.addView(spacer(a, 14))

        // this sheet is its own screen: it cannot borrow AppsScreen's scope
        CoroutineScope(Dispatchers.Main).launch {
            val e = withContext(Dispatchers.IO) { loadSizes() }
            if (e != null) {
                v.addView(tv(a, "التطبيق: " + fmtSize(e.app), 15f, C.ink))
                v.addView(tv(a, "البيانات: " + fmtSize(e.data), 15f, C.ink))
                v.addView(tv(a, "الكاش: " + fmtSize(e.cache), 15f, C.ink))
            } else {
                v.addView(tv(a, "المساحة بالتفصيل محتاجة صلاحية «الوصول لبيانات الاستخدام» من شاشة التطبيقات.", 13f, C.sub))
            }
            v.addView(spacer(a, 14))
            val b = btn(a, "إعدادات التطبيق (تنضيف الكاش من هناك)", true, C.amber)
            b.setOnClickListener {
                act.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
            }
            v.addView(b, lp(-1, -2))
            v.addView(spacer(a, 10))
            v.addView(tv(a, "أندرويد بيقيّد مسح كاش التطبيقات التانية برمجيًا؛ الإعدادات الرسمية هي الطريق المضمون.", 12f, C.sub))
        }
        c.addView(v)
        body.addView(c)
    }

    private fun loadSizes(): AppEntry? {
        return try {
            val stats = act.getSystemService(StorageStatsManager::class.java)
            val s = stats.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, pkg, Process.myUserHandle())
            AppEntry(pkg, pkg, s.appBytes + s.dataBytes, s.appBytes, s.dataBytes, s.cacheBytes)
        } catch (e: Exception) { null }
    }
}
