package com.hima.files

import android.widget.ScrollView

class AboutScreen(a: MainActivity) : Screen(a) {

    override val title = "الشرح"

    init {
        val scroll = ScrollView(a)
        val body = col(a, a.dpf(16))
        scroll.addView(body)
        addView(scroll)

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
        v2.addView(tv(a, "حدود أندرويد الصادقة", 16f, C.ink, true))
        v2.addView(spacer(a, 8))
        v2.addView(tv(a, "· زر التنزيل جوه كروم نفسه مش بيتبدل لأي تطبيق. اللينكات المحمية بتسجيل دخول أو المتولدة جوه الصفحة (blob) مش بتنزل بالطريقة دي.", 13f, C.ink))
        v2.addView(spacer(a, 6))
        v2.addView(tv(a, "· صلاحية «كل الملفات» بتغطي التخزين المشترك، مش المجلدات الخاصة بالتطبيقات التانية.", 13f, C.ink))
        v2.addView(spacer(a, 6))
        v2.addView(tv(a, "· مسح كاش تطبيق تاني مقيّد من أندرويد — التطبيق بيفتح لك شاشة إعداداته وتنضفه بنفسك.", 13f, C.ink))
        c2.addView(v2)
        body.addView(c2)
        body.addView(spacer(a, 14))

        val c3 = card(a)
        val v3 = col(a)
        v3.addView(tv(a, "مدير الملفات", 16f, C.ink, true))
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
