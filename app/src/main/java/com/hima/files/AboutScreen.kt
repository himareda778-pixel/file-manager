package com.hima.files

import android.widget.ScrollView

class AboutScreen(a: MainActivity) : Screen(a) {

    companion object {
        // Links supplied by the user himself (WhatsApp, 2026-11-24), used exactly as given.
        const val INSTAGRAM_URL = "https://www.instagram.com/ibrahimreda2215?avpt=MTBwNWtmNjFud3AwaA=="
        const val FACEBOOK_URL = "https://www.facebook.com/share/1Edv6ZFFY3/"
        const val TIKTOK_URL = "https://www.tiktok.com/@himareda660"
        // His own number, explicitly authorized by him for the app credit (verified phone). Opens a chat, sends nothing.
        const val WHATSAPP_URL = "https://wa.me/201010522958"
    }

    override val title = "الشرح"

    init {
        val scroll = ScrollView(a)
        val body = col(a, a.dpf(16))
        scroll.addView(body)
        addView(scroll)

        val cc = card(a)
        val vc = col(a)
        vc.addView(tv(a, "Created by Ibrahim Reda", 17f, C.ink, true).apply { layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR; textDirection = android.view.View.TEXT_DIRECTION_LTR })
        vc.addView(spacer(a, 10))
        val links = row(a)
        links.gravity = android.view.Gravity.CENTER
        // Only the round icon is clickable; the account name under it is plain text.
        fun social(icon: Int, bg: Int, name: String, url: String, desc: String) {
            val colm = col(a)
            colm.gravity = android.view.Gravity.CENTER_HORIZONTAL
            val tile = android.widget.FrameLayout(a).apply {
                background = android.graphics.drawable.GradientDrawable().apply { cornerRadius = a.dpf(16).toFloat(); setColor(bg); setStroke(a.dpf(2), android.graphics.Color.WHITE) }
                isClickable = true
                contentDescription = desc
                setOnClickListener {
                    try { a.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    catch (e: Exception) { android.widget.Toast.makeText(a, "مفيش تطبيق يفتح الرابط", android.widget.Toast.LENGTH_SHORT).show() }
                }
                tag = "social_icon"
            }
            tile.addView(iconView(a, icon, android.graphics.Color.WHITE, 30).apply { setPadding(a.dpf(2), a.dpf(2), a.dpf(2), a.dpf(2)) },
                android.widget.FrameLayout.LayoutParams(a.dpf(34), a.dpf(34), android.view.Gravity.CENTER))
            colm.addView(tile, lp(a.dpf(56), a.dpf(56)))
            colm.addView(tv(a, name, 11f, C.sub).apply {
                gravity = android.view.Gravity.CENTER; maxLines = 2; textSize = 10f
                layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR; textDirection = android.view.View.TEXT_DIRECTION_LTR
            }, lpm(-1, -2, 0, a.dpf(4), 0, 0))
            links.gravity = android.view.Gravity.TOP
            links.addView(colm, lp(0, -2).apply { weight = 1f })
        }
        social(R.drawable.ic_social_facebook, android.graphics.Color.parseColor("#1877F2"), "Ibrahim Reda", FACEBOOK_URL, "Facebook")
        social(R.drawable.ic_social_instagram, android.graphics.Color.parseColor("#C13584"), "@ibrahimreda2215", INSTAGRAM_URL, "Instagram")
        social(R.drawable.ic_social_tiktok, android.graphics.Color.parseColor("#111111"), "@himareda660", TIKTOK_URL, "TikTok")
        social(R.drawable.ic_social_whatsapp, android.graphics.Color.parseColor("#25D366"), "Ibrahim Reda", WHATSAPP_URL, "WhatsApp")
        vc.addView(links, lp(-1, -2))
        cc.addView(vc)
        body.addView(cc)
        body.addView(spacer(a, 14))

        val c1 = card(a)
        val v1 = col(a)
        v1.addView(tv(a, "إزاي تستخدمه", 17f, C.ink, true))
        v1.addView(spacer(a, 8))
        v1.addView(tv(a, "· شارك أي رابط تحميل من المتصفح للتطبيق، يختار الفولدر الأول وبعدين ينزّل الملف فيه (روابط http/https العادية).", 14f, C.ink))
        v1.addView(spacer(a, 6))
        v1.addView(tv(a, "· من شاشة «تنزيل» تحط الرابط بنفسك وتختار المكان.", 14f, C.ink))
        v1.addView(spacer(a, 6))
        v1.addView(tv(a, "· «الفولدرات» تصفح حقيقي للتخزين المشترك: إنشاء فولدرات، نقل، إعادة تسمية، حذف، وفتح الملفات بتطبيقاتك.", 14f, C.ink))
        v1.addView(spacer(a, 6))
        v1.addView(tv(a, "· «التطبيقات» مساحة كل تطبيق بالتفصيل بعد ما تدي صلاحية «الوصول لبيانات الاستخدام».", 14f, C.ink))
        v1.addView(spacer(a, 6))
        v1.addView(tv(a, "· «التحليل» يلقط أكبر الملفات والنسخ المكررة.", 14f, C.ink))
        c1.addView(v1)
        body.addView(c1)
        body.addView(spacer(a, 14))

        val c2 = card(a, bgColor = C.amberSoft)
        val v2 = col(a)
        v2.addView(tv(a, "حدود أندرويد الصادقة", 16f, AMBER_INK, true))
        v2.addView(spacer(a, 8))
        v2.addView(tv(a, "· زر التنزيل جوه كروم نفسه مش بيتبدل لأي تطبيق. اللينكات المحمية بتسجيل دخول أو المتولدة جوه الصفحة (blob) مش بتنزل بالطريقة دي.", 13f, AMBER_INK))
        v2.addView(spacer(a, 6))
        v2.addView(tv(a, "· صلاحية «كل الملفات» بتغطي التخزين المشترك، مش المجلدات الخاصة بالتطبيقات التانية.", 13f, AMBER_INK))
        v2.addView(spacer(a, 6))
        v2.addView(tv(a, "· مسح كاش تطبيق تاني مقيّد من أندرويد — التطبيق بيفتح لك شاشة إعداداته وتنضفه بنفسك.", 13f, AMBER_INK))
        c2.addView(v2)
        body.addView(c2)
        body.addView(spacer(a, 14))

        val c3 = card(a)
        val v3 = col(a)
        v3.addView(tv(a, "Malafaty", 16f, C.ink, true))
        v3.addView(tv(a, "الإصدار ١٫١", 13f, C.sub))
        v3.addView(spacer(a, 10))
        val setBtn = btn(a, "الإعدادات والثيمات", false, C.brand)
        setBtn.setOnClickListener { a.show("settings") }
        v3.addView(setBtn, lp(-2, -2))
        c3.addView(v3)
        body.addView(c3)
        body.addView(spacer(a, 24))
    }
}

/** amberSoft is a light fill in every theme, so text on it must be dark. */
private const val AMBER_INK = 0xFF3B2A00.toInt()
