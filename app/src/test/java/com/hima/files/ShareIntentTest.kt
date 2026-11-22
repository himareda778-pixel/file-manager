package com.hima.files

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareIntentTest {

    private fun launchWith(text: String?): MainActivity {
        MainActivity.forceStorageAccessForTests = true
        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
        if (text != null) i.putExtra(Intent.EXTRA_TEXT, text)
        return Robolectric.buildActivity(MainActivity::class.java, i).setup().get()
    }

    private fun topScreen(act: MainActivity): String? {
        val field = MainActivity::class.java.getDeclaredField("stack")
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        val stack = field.get(act) as ArrayList<Pair<String, Screen>>
        return stack.lastOrNull()?.first
    }

    private fun findEdit(act: MainActivity): android.widget.EditText? {
        var e: android.widget.EditText? = null
        fun walk(v: android.view.View) {
            if (v is android.widget.EditText && e == null) e = v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(act.window.decorView.rootView)
        return e
    }

    private fun lastLoadedUrl(act: MainActivity): String? {
        var web: android.webkit.WebView? = null
        fun walk(v: android.view.View) {
            if (v is android.webkit.WebView) web = v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(act.window.decorView.rootView)
        return web?.let { org.robolectric.Shadows.shadowOf(it).lastLoadedUrl }
    }

    @Test fun urlExtractedFromSharedText() {
        val act = launchWith("بص على الملف ده https://example.com/docs/تقرير.pdf?x=1 وقولي")
        assertEquals("browser", topScreen(act))
        assertEquals("urlInput=\"${findEdit(act)?.text}\" loaded=${lastLoadedUrl(act)}", "https://example.com/docs/تقرير.pdf?x=1", lastLoadedUrl(act))
    }

    @Test fun plainTextWithoutUrlUsedAsIs() {
        val act = launchWith("example.com/file.zip")
        assertEquals("browser", topScreen(act))
        assertEquals("https://example.com/file.zip", lastLoadedUrl(act))
    }

    @Test fun blankShareIgnored() {
        val act = launchWith("   ")
        assertNull(act.pendingShareUrl)
        assertEquals("home", topScreen(act))
    }

    @Test fun noExtraIgnored() {
        val act = launchWith(null)
        assertNull(act.pendingShareUrl)
        assertEquals("home", topScreen(act))
    }

    @Test fun viewIntentLinkAccepted() {
        MainActivity.forceStorageAccessForTests = true
        val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com/file.zip"))
        val act = Robolectric.buildActivity(MainActivity::class.java, i).setup().get()
        assertEquals("browser", topScreen(act))
        assertEquals("https://example.com/file.zip", lastLoadedUrl(act))
    }
}
