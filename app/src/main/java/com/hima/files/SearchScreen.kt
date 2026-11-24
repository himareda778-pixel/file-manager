package com.hima.files

import android.content.Intent
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** Search by file or folder NAME across the phone's storage (not file contents). */
class SearchScreen(a: MainActivity) : Screen(a) {
    override val title = "بحث"
    private val input = EditText(act)
    private val results = col(act, act.dpf(16))
    private val status = tv(act, "اكتب اسم ملف أو فولدر", 13f, C.sub)
    @Volatile private var token = 0
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var pending: Runnable? = null

    init {
        val outer = col(act)
        input.apply {
            hint = "اسم ملف أو فولدر"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine(true)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setTextColor(C.ink); setHintTextColor(C.sub)
            setPadding(act.dpf(16), act.dpf(12), act.dpf(16), act.dpf(12))
        }
        outer.addView(input, lpm(-1, -2, act.dpf(16), act.dpf(8), act.dpf(16), 0))
        val sc = ScrollView(act)
        results.addView(status)
        sc.addView(results)
        outer.addView(sc, lp(-1, 0).apply { weight = 1f })
        addView(outer, LayoutParams(-1, -1))
        input.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { schedule() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }

    override fun onShow() {
        input.requestFocus()
        input.post {
            val imm = act.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            imm?.showSoftInput(input, 0)
        }
    }

    override fun onLeave() { token++; pending?.let { handler.removeCallbacks(it) } }

    private fun schedule() {
        pending?.let { handler.removeCallbacks(it) }
        val r = Runnable { run(input.text.toString()) }
        pending = r
        handler.postDelayed(r, 250)
    }

    /** Runs the search now (also used directly by tests). [sync] runs on the caller thread. */
    fun run(q: String, sync: Boolean = false) {
        val my = ++token
        if (q.isBlank()) { show(emptyList(), "اكتب اسم ملف أو فولدر"); return }
        status.text = "\u2068بدور...\u2069"
        val work = {
            val found = FileOps.searchByName(storageRoot(), q, 300) { token != my }
            if (token == my) found else null
        }
        if (sync) { work()?.let { show(it, null) }; return }
        Thread {
            val found = work()
            if (found != null) act.runOnUiThread { if (token == my) show(found, null) }
        }.start()
    }

    private fun show(list: List<File>, msg: String?) {
        results.removeAllViews()
        if (list.isEmpty()) {
            results.addView(tv(act, msg ?: "مفيش نتيجة بالاسم ده", 13f, C.sub)); return
        }
        val root = storageRootPath()
        results.addView(tv(act, ar("${list.size}") + (if (list.size >= 300) "+" else "") + " نتيجة", 13f, C.sub))
        results.addView(spacer(act, 8))
        for (f in list) {
            val c = card(act)
            val r = row(act)
            r.addView(iconView(act, if (f.isDirectory) R.drawable.ic_folder else R.drawable.ic_file, if (f.isDirectory) C.amber else C.sub, 22))
            val t = col(act)
            t.addView(tv(act, f.name, 14f, C.ink, true))
            t.addView(tv(act, (f.parent ?: "").removePrefix(root).ifEmpty { "/" }, 11f, C.sub))
            r.addView(t, lp(0, -2).apply { weight = 1f; marginStart = act.dpf(10) })
            c.addView(r)
            c.setOnClickListener { if (f.isDirectory) act.show("folders", f.absolutePath) else open(f) }
            results.addView(c)
            results.addView(spacer(act, 6))
        }
    }

    private fun open(f: File) {
        if (act.openInAppViewer(f)) return
        try {
            val uri = FileProvider.getUriForFile(act, "com.hima.files.provider", f)
            val mime = act.contentResolver.getType(uri) ?: "*/*"
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            act.startActivity(Intent.createChooser(i, "افتح بـ"))
        } catch (e: Exception) {
            Toast.makeText(act, "مفيش تطبيق يفتح النوع ده", Toast.LENGTH_SHORT).show()
        }
    }
}
