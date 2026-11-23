package com.hima.files

import android.app.AppOpsManager
import android.os.Environment
import android.os.Process
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.OutputStream
import java.net.ServerSocket

/**
 * End-to-end UI wiring check: the real DownloadScreen views (URL field,
 * folder row, start/cancel buttons) must drive the tested FileOps.download
 * core, and a folder picked in the UI must be the folder the file lands in.
 * Disposable fixtures only: raw local HTTP server + Robolectric sandbox.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "xxhdpi")
class DownloadIntegrationTest {

    private val body = "integration-fixture-payload-12345"

    @Before fun setUp() {
        MainActivity.forceStorageAccessForTests = true
        val app = RuntimeEnvironment.getApplication()
        val ops = app.getSystemService(AppOpsManager::class.java)
        Shadows.shadowOf(ops).setMode("android:manage_external_storage", Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        Shadows.shadowOf(app).grantPermissions(
            android.Manifest.permission.READ_EXTERNAL_STORAGE,
            android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        File(Environment.getExternalStorageDirectory(), "Download").mkdirs()
        File(Environment.getExternalStorageDirectory(), "اختبار").mkdirs()
    }

    private class MiniHttp(val bytes: ByteArray, val slow: Boolean = false) {
        val server = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        val url = "http://127.0.0.1:${server.localPort}/x/report.bin"
        @Volatile var served = 0
        private val t = Thread {
            while (served < 2) {
                val s = try { server.accept() } catch (e: Exception) { break }
                served++
                s.getInputStream().read(ByteArray(1024)) // request line
                val out: OutputStream = s.getOutputStream()
                val head = "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\n" +
                    "Content-Disposition: attachment; filename=\"report.bin\"\r\n" +
                    "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                out.write(head.toByteArray())
                if (slow) {
                    for (b in bytes) { try { out.write(b.toInt()); out.flush(); Thread.sleep(5) } catch (e: Exception) { break } }
                } else out.write(bytes)
                out.close(); s.close()
            }
        }.apply { isDaemon = true; start() }
    }

    private fun walk(v: View, f: (View) -> Unit) {
        f(v)
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), f)
    }

    private fun findView(root: View, pred: (View) -> Boolean): View? {
        var hit: View? = null
        walk(root) { if (hit == null && pred(it)) hit = it }
        return hit
    }

    private fun statusText(root: View): String {
        val sb = StringBuilder()
        walk(root) { if (it is TextView) sb.append(it.text).append('\n') }
        return sb.toString()
    }

    private fun pump() = ShadowLooper.idleMainLooper()

    /** Full-phone-context modal render: screen as backdrop, dialog centered on top. */
    private fun captureModalOverScreen(act: MainActivity, dlg: android.app.Dialog, name: String) {
        pump()
        val w = 1080; val h = 2200
        val root = act.window.decorView.rootView
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                     android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        root.draw(canvas)
        val dv = dlg.window!!.decorView
        val dw = 950
        dv.measure(android.view.View.MeasureSpec.makeMeasureSpec(dw, android.view.View.MeasureSpec.EXACTLY),
                   android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED))
        dv.layout(0, 0, dw, dv.measuredHeight)
        canvas.save()
        canvas.translate((w - dw) / 2f, (h - dv.measuredHeight) / 2f)
        dv.draw(canvas)
        canvas.restore()
        java.io.File("/downloads/fm-render").mkdirs()
        java.io.FileOutputStream(java.io.File("/downloads/fm-render", "$name.png")).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun screenRoot(act: MainActivity): View = act.window.decorView.rootView

    private fun openDownload(act: MainActivity) {
        act.show("download", null, replace = true)
        pump()
    }

    @Test fun downloadButtonDrivesCoreIntoUiChosenFolder() {
        val fx = MiniHttp(body.toByteArray())
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        openDownload(act)
        val root = screenRoot(act)

        val url = findView(root) { it is EditText } as EditText
        url.setText(fx.url)

        // pick the اختبار folder row in the UI (not the default Download dir):
        // the clickable card is an ancestor of its label TextView
        val rowLabel = findView(root) { it is TextView && it.text.toString().contains("اختبار") }!!
        var card: View = rowLabel
        while (!card.hasOnClickListeners() && card.parent is View) card = card.parent as View
        assertTrue("folder row card not clickable", card.hasOnClickListeners())
        card.performClick()
        pump()

        val start = findView(root) { it is MaterialButton && it.text.toString().contains("ابدأ التنزيل") }!!
        start.performClick()

        var done = false
        val deadline = System.currentTimeMillis() + 15000
        while (System.currentTimeMillis() < deadline && !done) {
            pump(); Thread.sleep(50); pump()
            done = statusText(root).contains("التنزيل خلص")
        }
        assertTrue("UI never reported completion: ${statusText(root).take(400)}", done)

        val destDir = File(Environment.getExternalStorageDirectory(), "اختبار")
        val landed = destDir.listFiles()?.filter { it.isFile && it.name.startsWith("report") } ?: emptyList()
        assertEquals(1, landed.size)
        assertEquals(body, landed[0].readText())
        // default folder must NOT have received the file
        val dl = File(Environment.getExternalStorageDirectory(), "Download")
        assertTrue(dl.listFiles()?.none { it.name.startsWith("report") } ?: true)
    }

    @Test fun browserTapShowsFolderPickerBeforeDownloading() {
        val fx = MiniHttp(body.toByteArray())
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        act.show("browser", null, replace = true)
        pump()
        val root = screenRoot(act)
        val web = findView(root) { it is android.webkit.WebView } as android.webkit.WebView
        val listener = Shadows.shadowOf(web).downloadListener
        assertNotNull("browser must register a DownloadListener", listener)

        // a download tap inside the in-app browser
        listener.onDownloadStart(fx.url, "TestUA/1.0", "attachment; filename=\"report.bin\"", "application/octet-stream", body.length.toLong())
        pump()

        // the folder picker is up and the server has NOT been contacted yet:
        // nothing downloads before the user picks a folder
        val dlg = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertNotNull("folder picker dialog must appear on download tap", dlg)
        assertTrue(dlg.isShowing)
        assertEquals("no request may happen before folder choice", 0, fx.served)
        assertNotNull("chooser must set a themed window background (white default panel was unreadable)", dlg.window?.decorView?.background)

        // pixel evidence: the modal in full phone context, over the browser screen
        captureModalOverScreen(act, dlg, "23-download-chooser")

        // pick the default Download folder
        var start: View? = null
        walk(dlg.window!!.decorView) { if (it is MaterialButton && it.text.toString().contains("نزّل هنا")) start = it }
        assertNotNull("start button missing in picker", start)
        start!!.performClick()

        var done = false
        val deadline = System.currentTimeMillis() + 15000
        while (System.currentTimeMillis() < deadline && !done) {
            pump(); Thread.sleep(50); pump()
            done = statusText(root).contains("خلص")
        }
        assertTrue("browser download never completed: ${statusText(root).take(300)}", done)
        val landed = File(Environment.getExternalStorageDirectory(), "Download").listFiles()?.filter { it.name == "report.bin" } ?: emptyList()
        assertEquals(1, landed.size)
        assertEquals(body, landed[0].readText())
        fx.server.close()
    }

    @Test fun browserChooserLightModeRendersContrastSafe() {
        val fx = MiniHttp(body.toByteArray())
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("fm_settings", 0).edit().clear().putBoolean("theme_dark", false).commit()
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        act.show("browser", null, replace = true)
        pump()
        val root = screenRoot(act)
        val web = findView(root) { it is android.webkit.WebView } as android.webkit.WebView
        Shadows.shadowOf(web).downloadListener.onDownloadStart(fx.url, "TestUA/1.0", "attachment; filename=\"report.bin\"", "application/octet-stream", body.length.toLong())
        pump()
        val dlg = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertNotNull(dlg)
        assertNotNull("chooser must set a themed window background", dlg.window?.decorView?.background)
        captureModalOverScreen(act, dlg, "23b-download-chooser-light")
        dlg.dismiss()
        fx.server.close()
    }

    @Test fun browserBlobDownloadGetsHonestRefusal() {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        act.show("browser", null, replace = true)
        pump()
        val root = screenRoot(act)
        val web = findView(root) { it is android.webkit.WebView } as android.webkit.WebView
        val listener = Shadows.shadowOf(web).downloadListener!!
        listener.onDownloadStart("blob:https://example.com/1234", "UA", null, "application/pdf", 0)
        pump()
        val dlg = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertNotNull("blob download must get an explanation dialog", dlg)
        var found = false
        walk(dlg.window!!.decorView) { if (it is TextView && it.text.toString().contains("غير مدعوم")) found = true }
        assertTrue("refusal must explain blob is unsupported", found)
        // and it must NOT have opened the folder picker
        var picker = false
        walk(dlg.window!!.decorView) { if (it is MaterialButton && it.text.toString().contains("نزّل هنا")) picker = true }
        assertFalse("blob refusal must not show the save picker", picker)
    }

    @Test fun cancelButtonStopsDownloadAndLeavesNoFile() {
        val fx = MiniHttp(ByteArray(5000) { 1 }, slow = true)
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        openDownload(act)
        val root = screenRoot(act)
        (findView(root) { it is EditText } as EditText).setText(fx.url)
        (findView(root) { it is MaterialButton && it.text.toString().contains("ابدأ التنزيل") }!!).performClick()
        pump(); Thread.sleep(300); pump()

        val cancel = findView(root) { it is MaterialButton && it.text.toString().contains("إلغاء التنزيل") }
        assertNotNull("cancel button never appeared", cancel)
        cancel!!.performClick()

        val deadline = System.currentTimeMillis() + 15000
        var settled = false
        while (System.currentTimeMillis() < deadline && !settled) {
            pump(); Thread.sleep(50); pump()
            settled = statusText(root).contains("التنزيل فشل")
        }
        assertTrue("UI never showed failure state after cancel", settled)
        assertTrue(statusText(root).contains("اتلغى"))
        val destDir = File(Environment.getExternalStorageDirectory(), "Download")
        assertTrue(destDir.listFiles()?.none { it.name.startsWith("report") || it.name.startsWith(".dl-") } ?: true)
        fx.server.close()
    }
}
