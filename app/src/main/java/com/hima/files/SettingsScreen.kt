package com.hima.files

import android.graphics.drawable.GradientDrawable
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

        body.addView(tv(a, "الثيم", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "اختار من ١١ ثيم هادئ من دليلك، أو سيب الألوان الأصلية.", 13f, C.sub))
        body.addView(spacer(a, 10))

        val current = ThemeManager.savedId(a)

        // entry 0: the app's original palette (no user choice)
        body.addView(themeCard(null, "الأصلي", "ألوان التطبيق الأساسية", false,
            intArrayOf(C.brand, C.amber, C.blue), current == null))
        body.addView(spacer(a, 8))

        for (t in ThemeManager.themes) {
            body.addView(themeCard(t.id, t.nameAr, if (t.dark) "داكن" else "فاتح", t.dark,
                intArrayOf(t.primary, t.accent, t.bgSecondary), current == t.id))
            body.addView(spacer(a, 8))
        }
        body.addView(spacer(a, 24))
    }

    private fun themeCard(id: String?, name: String, mode: String, dark: Boolean, swatches: IntArray, selected: Boolean): View {
        val c = card(act, pad = 12, bgColor = if (selected) C.brandSoft else C.card)
        val r = row(act)
        val texts = col(act)
        texts.addView(tv(act, name, 15f, C.ink, selected))
        texts.addView(tv(act, if (id == null) mode else "ثيم $mode", 12f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f })
        for (s in swatches) {
            val dot = View(act).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(s)
                    setStroke(act.dpf(1), C.line)
                }
            }
            r.addView(dot, lpm(act.dpf(18), act.dpf(18), act.dpf(4), 0, 0, 0))
        }
        if (selected) {
            r.addView(spacerH(act, 8))
            r.addView(tv(act, "✓", 16f, C.brand, true))
        }
        c.addView(r)
        c.setOnClickListener {
            ThemeManager.select(act, id)
            act.recreate()
        }
        return c
    }
}
