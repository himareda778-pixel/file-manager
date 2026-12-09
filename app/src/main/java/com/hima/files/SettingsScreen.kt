package com.hima.files

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView

class SettingsScreen(a: MainActivity) : Screen(a) {

    override val title = "الإعدادات"

    init {
        val scroll = ScrollView(a)
        val body = col(a, a.dpf(16))
        scroll.addView(body)
        addView(scroll)

        // المظهر: نفس عرض COLTON — زر الوضع ثم شبكة السمات بالوضع الحالي
        body.addView(tv(a, "المظهر", 17f, C.ink, true))
        body.addView(spacer(a, 10))
        val dark = ThemeManager.isDark(a)
        val modeRow = row(act)
        val fam = ThemeManager.savedFamily(a)
        val lightBtn = btn(act, "فاتح", !dark)
        lightBtn.setOnClickListener { ThemeManager.select(act, fam, false); act.recreate() }
        val darkBtn = btn(act, "داكن", dark)
        darkBtn.setOnClickListener { ThemeManager.select(act, fam, true); act.recreate() }
        modeRow.addView(lightBtn, lpm(0, -2, 0, 0, act.dpf(8), 0).apply { weight = 1f })
        modeRow.addView(darkBtn, lp(0, -2).apply { weight = 1f })
        body.addView(modeRow, lp(-1, -2))
        body.addView(spacer(a, 10))
        val gridW = act.resources.displayMetrics.widthPixels - act.dpf(32)
        body.addView(ThemeManager.themeGrid(act, 3, gridW) { act.recreate() })
        body.addView(spacer(act, 18))

        // إمكانية الوصول
        body.addView(tv(a, "إمكانية الوصول", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "خيارات تريّح العين وتسهّل القراءة.", 13f, C.sub))
        body.addView(spacer(a, 10))
        body.addView(toggleCard(
            "خط أكبر",
            "تكبير كل النصوص في التطبيق شوية.",
            UiPrefs.isFontLarge(a)
        ) { on -> UiPrefs.setFontLarge(a, on); act.recreate() })
        body.addView(spacer(a, 8))
        body.addView(toggleCard(
            "تقليل الحركة",
            "إيقاف حركات الظهور والضغط والتنقل بين الشاشات لو بتزعجك.",
            UiPrefs.isReduceMotion(a)
        ) { on -> UiPrefs.setReduceMotion(a, on) })
        body.addView(spacer(act, 18))

        // سجل النقل: آخر عمليات النسخ ونتيجتها
        body.addView(tv(a, "سجل النقل", 17f, C.ink, true))
        body.addView(spacer(a, 6))
        val hist = TransferHistory.list(a).reversed()
        if (hist.isEmpty()) body.addView(tv(a, "مفيش عمليات نسخ لسه.", 13f, C.sub))
        hist.take(8).forEach { e ->
            val c = card(act, pad = 10)
            c.addView(tv(act, (if (e.ok) "✓ " else "✗ ") + e.name, 14f, C.ink, true))
            c.addView(tv(act, (if (e.ok) fmtSize(e.bytes) else e.note) + " · " + java.text.SimpleDateFormat("d/M HH:mm", java.util.Locale.US).format(java.util.Date(e.t)), 12f, C.sub))
            body.addView(c); body.addView(spacer(act, 6))
        }
        body.addView(spacer(act, 12))

        // الوصول: حالة صلاحيات الوصول الخاصة، وفتح شاشتها بالظبط في إعدادات أندرويد
        body.addView(tv(a, "الوصول للبيانات", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "دي صلاحيات وصول خاصة بتتفعّل من إعدادات أندرويد نفسها، مش نافذة إذن عادية. التطبيق مش بيقدر يفعّلها لوحده.", 12f, C.sub))
        body.addView(spacer(a, 10))
        fun accessCard(name: String, on: Boolean, tagName: String, open: () -> Unit) {
            val c = card(act, pad = 12); val r = row(act); r.gravity = android.view.Gravity.CENTER_VERTICAL
            val t = col(act)
            t.addView(tv(act, name, 15f, C.ink, true))
            t.addView(tv(act, if (on) "مفعّل" else "مش مفعّل", 12f, if (on) C.green else C.red).apply { tag = tagName + "_state" })
            r.addView(t, lp(0, -2).apply { weight = 1f })
            val b = btn(act, "افتح الشاشة", false, C.brand); b.tag = tagName
            b.setOnClickListener { open() }
            r.addView(b, lp(-2, -2)); c.addView(r)
            body.addView(c); body.addView(spacer(act, 8))
        }
        accessCard("الوصول لكل الملفات", act.hasStorageAccess(), "access_files") { act.openAllFilesAccessSettings() }
        accessCard("الوصول لبيانات الاستخدام (لمساحة التطبيقات)", act.hasUsageAccessNow(), "access_usage") {
            try { act.startActivity(android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (e: Exception) { android.widget.Toast.makeText(act, "مقدرتش أفتح الشاشة", android.widget.Toast.LENGTH_LONG).show() }
        }
        body.addView(spacer(act, 10))

        // فتح الملفات: الاختيار للصوت بس (الصور والفيديو بيفتحوا بقائمة أندرويد نفسها، قرار المستخدم 2026-11-24)
        body.addView(tv(a, "فتح الملفات", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "الاختيار ده للصوت بس: جوه Malafaty ولا في تطبيق تاني. الصور والفيديو بيفتحوا على طول بقائمة أندرويد نفسها (مرة واحدة / دايمًا)، ولو حطيت «دايمًا» هناك بتتغيّر من إعدادات أندرويد > التطبيقات الافتراضية.", 12f, C.sub))
        body.addView(spacer(a, 10))
        val openRows = col(a)
        fun paintOpen() {
            openRows.removeAllViews()
            for ((k, nm) in OpenPrefs.kinds) {
                val c = card(act, pad = 12)
                val r = row(act); r.gravity = android.view.Gravity.CENTER_VERTICAL
                r.addView(tv(act, nm, 15f, C.ink, true), lp(0, -2).apply { weight = 1f })
                val b = btn(act, OpenPrefs.label(OpenPrefs.get(act, k)), false, C.brand)
                b.tag = "open_pref_$k"
                b.setOnClickListener { OpenPrefs.set(act, k, OpenPrefs.next(OpenPrefs.get(act, k))); paintOpen() }
                r.addView(b, lp(-2, -2)); c.addView(r)
                openRows.addView(c); openRows.addView(spacer(act, 8))
            }
            val reset = btn(act, "إعادة ضبط الكل (اسألني كل مرة)", false, C.red); reset.tag = "open_pref_reset"
            reset.setOnClickListener { OpenPrefs.resetAll(act); paintOpen() }
            openRows.addView(reset, lp(-1, -2))
        }
        paintOpen()
        body.addView(openRows)
        body.addView(spacer(act, 18))

        val diagC = card(act, pad = 12); diagC.tag = "storage_diag"
        val diagR = row(act); diagR.gravity = android.view.Gravity.CENTER_VERTICAL
        diagR.addView(tv(act, "تشخيص المساحة (أرقام خام)", 15f, C.ink, true), lp(0, -2).apply { weight = 1f })
        diagR.addView(tv(act, "‹", 18f, C.sub)); diagC.addView(diagR)
        diagC.setOnClickListener { act.show("storagediag") }
        body.addView(diagC); body.addView(spacer(act, 10))

        // عن التطبيق (الشرح): reachable here after it left the top menu
        val aboutC = card(act, pad = 12)
        val aboutR = row(act)
        aboutR.gravity = android.view.Gravity.CENTER_VERTICAL
        aboutR.addView(tv(act, "الشرح وعن التطبيق", 15f, C.ink, true), lp(0, -2).apply { weight = 1f })
        aboutR.addView(tv(act, "‹", 18f, C.sub))
        aboutC.addView(aboutR)
        aboutC.setOnClickListener { act.show("about") }
        body.addView(aboutC)
        body.addView(spacer(act, 24))
    }

    /**
     * Toggle card whose button repaints on every tap. The previous version
     * captured [on] once, so the button label never changed and the toggle
     * looked dead on the phone (real feedback, 2026-11-22).
     */
    private fun toggleCard(title: String, desc: String, on: Boolean, onToggle: (Boolean) -> Unit): View {
        val c = card(act, pad = 12)
        val r = row(act)
        r.gravity = android.view.Gravity.CENTER_VERTICAL
        val texts = col(act)
        texts.addView(tv(act, title, 15f, C.ink, true))
        texts.addView(tv(act, desc, 12f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f })
        var state = on
        val b = btn(act, if (state) "مفعّل" else "إيقاف", state, C.brand)
        b.setOnClickListener {
            state = !state
            onToggle(state)
            paintToggle(b, state)
        }
        r.addView(b, lp(-2, -2))
        c.addView(r)
        return c
    }

    private fun paintToggle(b: com.google.android.material.button.MaterialButton, on: Boolean) {
        b.text = if (on) "مفعّل" else "إيقاف"
        stylePill(b, on, C.brand)
    }
}
