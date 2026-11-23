package com.hima.files

import android.graphics.Color
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * متصفح التنزيل: a lightweight in-app browser. When a download link is tapped
 * here, the app catches it (WebView DownloadListener), asks where to save it
 * BEFORE anything downloads, and saves it straight into the chosen folder.
 *
 * Honest limits, also told to the user in-app:
 *  - Separate session from Chrome: logins done in Chrome don't carry over;
 *    log in again here when a site needs it.
 *  - Cookie-session downloads may work (the site session cookie is replayed
 *    for the same origin only); POST/CSRF/SSO/blob downloads can fail, and
 *    blob:/data: URLs are refused outright with an explanation.
 *  - Cookies are never forwarded across origins and never logged.
 */
class BrowserScreen(a: MainActivity) : Screen(a) {

    override val title = "متصفح التنزيل"
    private lateinit var web: WebView
    private lateinit var urlInput: EditText
    private lateinit var prog: ProgressBar
    private lateinit var statusArea: LinearLayout
    private lateinit var backB: android.widget.TextView
    private lateinit var fwdB: android.widget.TextView
    private var downloading = false
    @Volatile private var cancelRequested = false

    /**
     * Pages the user actually opened — typed in the address bar or tapped as a
     * link (hasGesture). Ad pages that redirect on their own are NOT recorded,
     * so back can jump straight out of an ad chain to the last real page.
     */
    private val intentional = ArrayList<String>()

    private fun markIntentional(url: String) {
        if (url == "about:blank") return
        if (intentional.lastOrNull() != url) intentional.add(url)
        if (intentional.size > 50) intentional.removeAt(0)
    }

    init {
        val root = col(act, act.dpf(12))

        root.addView(tv(act, "افتح الموقع هنا واضغط على رابط التنزيل — هيسألك عن المجلد قبل ما يبدأ. زرار «رجوع» بيطلعك من أي صفحة إعلانات، وضغطة مطوّلة عليه بترجعك لأول صفحة فتحتها. تسجيل دخولك في Chrome مش بينتقل هنا؛ سجّل من جوه المتصفح ده لو الموقع محتاج.", 12f, C.sub))
        root.addView(spacer(act, 8))

        // Navigation row: on-screen back/forward/reload. The browser is a root
        // tab, so the top bar has no back arrow — without these the user was
        // trapped on ad pages (real phone feedback, 2026-11-22).
        val navRow = row(act)
        backB = navBtn("رجوع")
        fwdB = navBtn("تقدم")
        val reloadB = navBtn("تحديث")
        backB.setOnClickListener { goBack() }
        // long-press: escape the whole chain, back to the first page the user opened
        backB.setOnLongClickListener {
            if (!::web.isInitialized) return@setOnLongClickListener false
            val hist = web.copyBackForwardList()
            val cur = hist.currentIndex
            for (i in 0 until cur) {
                val u = hist.getItemAtIndex(i)?.url ?: continue
                if (intentional.contains(u)) {
                    web.goBackOrForward(i - cur)
                    refreshNavButtons()
                    return@setOnLongClickListener true
                }
            }
            false
        }
        fwdB.setOnClickListener { if (::web.isInitialized && web.canGoForward()) { web.goForward(); refreshNavButtons() } }
        reloadB.setOnClickListener { if (::web.isInitialized) web.reload() }
        navRow.addView(backB)
        navRow.addView(spacerH(act, 8))
        navRow.addView(fwdB)
        navRow.addView(spacerH(act, 8))
        navRow.addView(reloadB)
        root.addView(navRow)
        root.addView(spacer(act, 8))

        // URL row
        val urlRow = row(act)
        urlInput = EditText(act).apply {
            hint = "https://…"
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            setSingleLine()
            setTextColor(C.ink)
            setHintTextColor(C.sub)
            setPadding(act.dpf(12), 0, act.dpf(12), 0)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_LTR
        }
        val urlCard = card(act, pad = 2)
        urlCard.addView(urlInput, lp(-1, -2))
        urlRow.addView(urlCard, lp(0, -2).apply { weight = 1f })
        val go = btn(act, "افتح", true, C.brand)
        go.setOnClickListener { loadTyped() }
        urlRow.addView(go, lpm(-2, -2, 0, 0, act.dpf(8), 0))
        root.addView(urlRow)
        root.addView(spacer(act, 8))

        prog = progress(act)
        prog.visibility = View.GONE
        root.addView(prog, lp(-1, -2))
        root.addView(spacer(act, 6))

        web = WebView(act)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.setSupportZoom(true)
        web.settings.builtInZoomControls = true
        web.settings.displayZoomControls = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val s = request.url.toString()
                if (s.startsWith("http://") || s.startsWith("https://")) {
                    // a real tap on a link: this page is one the user chose
                    if (request.hasGesture()) markIntentional(s)
                    return false
                }
                // block intent:/market:/tel: etc. — this is a download browser, not a launcher
                return true
            }
            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                prog.visibility = View.VISIBLE
                if (url != null && url != "about:blank") urlInput.setText(url)
                refreshNavButtons()
            }
            override fun onPageFinished(view: WebView, url: String?) {
                prog.visibility = View.GONE
                refreshNavButtons()
            }
        }
        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            onDownloadStart(url, userAgent, contentDisposition, mimeType)
        }
        root.addView(web, lp(-1, 0).apply { weight = 1f })

        statusArea = col(act)
        root.addView(statusArea)

        refreshNavButtons()

        addView(root)
    }

    /** Back inside the browser: straight out of any ad chain to the last page
     *  the user actually opened, or one plain step back during normal browsing. */
    fun goBack(): Boolean {
        if (!::web.isInitialized || !web.canGoBack()) return false
        val hist = web.copyBackForwardList()
        val cur = hist.currentIndex
        val target = smartBackTarget((0 until hist.size).map { hist.getItemAtIndex(it)?.url ?: "" }, cur, intentional.toSet())
        if (target != null) web.goBackOrForward(target - cur) else web.goBack()
        refreshNavButtons()
        return true
    }

    private fun navBtn(label: String): android.widget.TextView =
        tv(act, label, 13f, C.ink, true).apply {
            setPadding(act.dpf(14), act.dpf(6), act.dpf(14), act.dpf(6))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = act.dpf(10).toFloat()
                setColor(C.card)
                setStroke(act.dpf(1), C.line)
            }
        }

    private fun refreshNavButtons() {
        if (!::web.isInitialized || !::backB.isInitialized) return
        backB.alpha = if (web.canGoBack()) 1f else 0.35f
        fwdB.alpha = if (web.canGoForward()) 1f else 0.35f
    }

    companion object {
        /**
         * Which history index back should land on: the newest entry below
         * [current] that the user intentionally opened (skipping ad-redirect
         * chains), or null when there is none and back is a plain single step.
         */
        fun smartBackTarget(urls: List<String>, current: Int, intentional: Set<String>): Int? {
            for (i in current - 1 downTo 0) {
                if (urls[i] in intentional) return i
            }
            return null
        }
    }

    override fun onLeave() {
        if (::web.isInitialized) web.onPause()
    }

    override fun onShow() {
        if (::web.isInitialized) web.onResume()
        // A link shared into the app (or sent via "open with") must actually load here;
        // before this fix it was set on the activity but never consumed, so the user
        // still had to paste it by hand (his exact complaint 2026-11-23 01:21).
        val shared = act.pendingShareUrl
        if (!shared.isNullOrBlank() && ::web.isInitialized && ::urlInput.isInitialized) {
            act.pendingShareUrl = null
            urlInput.setText(shared)
            loadTyped()
        }
    }

    private fun loadTyped() {
        var u = urlInput.text.toString().trim()
        if (u.isEmpty()) return
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        markIntentional(u)
        web.loadUrl(u)
    }

    private fun onDownloadStart(url: String?, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        if (url == null) return
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            AlertDialog.Builder(act)
                .setTitle("تحميل غير مدعوم")
                .setMessage("الموقع ده بيولّد الملف جوه الصفحة نفسها (blob)، ودي طريقة المتصفح الداخلي مش بيقدر يمسكها. جرّب تنزله من Chrome وبعدها هتلاقيه في فولدر «التنزيلات» من جوّه التطبيق.")
                .setPositiveButton("تمام", null)
                .show()
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Toast.makeText(act, "نوع الرابط ده مش مدعوم للتنزيل", Toast.LENGTH_SHORT).show()
            return
        }
        val name = FileOps.downloadNameFor(contentDisposition, android.net.Uri.parse(url).path ?: "")
        showSaveSheet(url, userAgent, name)
    }

    /** Folder choice BEFORE the download starts: the interaction the user asked for. */
    private fun showSaveSheet(url: String, userAgent: String?, name: String) {
        val dirs = storageRoot().listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()
        var chosen = dirs.firstOrNull { it.name.equals("Download", true) } ?: dirs.firstOrNull()

        val view = ScrollView(act)
        val body = col(act, act.dpf(16))
        view.addView(body)
        body.addView(tv(act, name, 15f, C.ink, true))
        body.addView(spacer(act, 4))
        body.addView(tv(act, "يتحفظ فين؟", 13f, C.sub))
        body.addView(spacer(act, 10))
        val list = col(act)
        body.addView(list)

        val dlg = AlertDialog.Builder(act).setView(view).create()
        dlg.setOnShowListener {
            // themed surface: the default AlertDialog panel is white, and our C.ink text
            // is near-white - unreadable without this (pixel-review catch 2026-11-23)
            dlg.window?.setBackgroundDrawable(android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = act.dpf(16).toFloat()
                setColor(C.card)
                setStroke(act.dpf(1), C.line)
            })
        }

        fun reload() {
            list.removeAllViews()
            for (d in dirs) {
                val rowC = card(act, pad = 10, bgColor = if (d == chosen) C.brandSoft else C.card)
                val r = row(act)
                r.addView(tv(act, d.name, 14f, C.ink, d == chosen), lp(0, -2).apply { weight = 1f })
                if (d == chosen) r.addView(tv(act, "✓", 15f, C.brand, true))
                rowC.addView(r)
                rowC.setOnClickListener { chosen = d; reload() }
                list.addView(rowC)
                list.addView(spacer(act, 6))
            }
            val newRow = card(act, pad = 10)
            val nr = row(act)
            nr.gravity = android.view.Gravity.CENTER
            nr.addView(tv(act, "+ فولدر جديد", 13f, C.ink, true))
            newRow.addView(nr)
            newRow.setOnClickListener {
                val input = EditText(act).apply { hint = "اسم الفولدر"; layoutDirection = View.LAYOUT_DIRECTION_RTL }
                AlertDialog.Builder(act)
                    .setTitle("فولدر جديد")
                    .setView(input)
                    .setPositiveButton("إضافة") { _, _ ->
                        val n = input.text.toString().trim()
                        if (n.isNotEmpty()) {
                            val (nf, err) = FileOps.createFolder(storageRoot(), n)
                            if (nf != null) { chosen = nf; reload() }
                            else Toast.makeText(act, err ?: "مقدرتش أعمل الفولدر", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .setNegativeButton("إلغاء", null)
                    .show()
            }
            list.addView(newRow)
            list.addView(spacer(act, 12))
            val startBtn = btn(act, "نزّل هنا", true, C.brand)
            startBtn.setOnClickListener {
                val dest = chosen
                if (dest == null) { Toast.makeText(act, "اختار فولدر الأول", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                dlg.dismiss()
                beginDownload(url, userAgent, dest)
            }
            list.addView(startBtn, lp(-1, -2))
        }
        reload()
        dlg.show()
    }

    private fun beginDownload(url: String, userAgent: String?, dest: File) {
        if (downloading) return
        downloading = true
        cancelRequested = false
        statusArea.removeAllViews()
        val pCard = card(act, pad = 10)
        val pv = col(act)
        val label = tv(act, "بينزّل…", 13f, C.ink, true)
        val bar = progress(act)
        pv.addView(label)
        pv.addView(spacer(act, 6))
        pv.addView(bar, lp(-1, -2))
        pv.addView(spacer(act, 6))
        val cancelBtn = btn(act, "إلغاء", false, C.red)
        cancelBtn.setOnClickListener { cancelRequested = true }
        pv.addView(cancelBtn, lp(-2, -2))
        pCard.addView(pv)
        statusArea.addView(pCard)

        // Session cookie for THIS exact origin only (scheme+host+port);
        // FileOps drops it on any cross-origin redirect, and it is never logged.
        val origin = FileOps.originOf(url)
        val cookie = try { CookieManager.getInstance().getCookie(url) } catch (e: Exception) { null }
        val cookieForOrigin = if (origin != null && !cookie.isNullOrBlank()) origin to cookie else null

        CoroutineScope(Dispatchers.Main).launch {
            val result = withContext(Dispatchers.IO) {
                FileOps.download(url, dest, userAgent = userAgent, cookieForOrigin = cookieForOrigin, progress = { done, total ->
                    if (total > 0) {
                        val pct = (done * 100 / total).toInt()
                        CoroutineScope(Dispatchers.Main).launch { bar.progress = pct; label.text = "بينزّل… " + ar("$pct") + "٪" }
                    }
                }, isCancelled = { cancelRequested })
            }
            downloading = false
            statusArea.removeAllViews()
            if (result.ok) {
                val done = card(act, pad = 10, bgColor = C.greenSoft)
                val v = col(act)
                v.addView(tv(act, "✓ خلص — اتحفظ في «${dest.name}»", 14f, C.green, true))
                v.addView(tv(act, (result.file?.name ?: "") + " · " + fmtSize(result.file?.length() ?: 0), 12f, C.sub))
                done.addView(v)
                statusArea.addView(done)
            } else if (!result.cancelled) {
                val err = card(act, pad = 10, bgColor = C.redSoft)
                val v = col(act)
                v.addView(tv(act, "التنزيل فشل", 14f, C.red, true))
                v.addView(tv(act, result.message + " — ممكن الموقع بيحمّل بطريقة غير مدعومة (تسجيل دخول معقّد أو blob).", 12f, C.sub))
                err.addView(v)
                statusArea.addView(err)
            }
        }
    }
}
