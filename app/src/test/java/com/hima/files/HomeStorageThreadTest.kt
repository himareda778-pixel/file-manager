package com.hima.files

import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The real (non-override) storage read must run off the UI thread: it scans every MediaStore row. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeStorageThreadTest {
    @After fun cleanup() { HomeScreen.statOverride = null }

    private fun texts(v: View, out: MutableList<String> = ArrayList()): List<String> {
        if (v is android.widget.TextView) out.add(v.text.toString())
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    @Test fun storageScanRunsOffTheUiThreadAndResolvesTheCard() {
        HomeScreen.statOverride = null
        MainActivity.forceStorageAccessForTests = true
        val act = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup().get()
        val f = MainActivity::class.java.getDeclaredField("stack"); f.isAccessible = true
        @Suppress("UNCHECKED_CAST") val home = (f.get(act) as ArrayList<Pair<String, Screen>>).first { it.first == "home" }.second as HomeScreen
        // Immediately after Home is built the card is in its waiting state, not blocked on the scan.
        assertTrue(texts(act.window.decorView.rootView).any { it.contains("بيقرأ التخزين") || it.contains("المستخدم") || it.contains("غير متاحة") })
        val deadline = System.currentTimeMillis() + 15_000
        while (home.lastScanThread == null && System.currentTimeMillis() < deadline) { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle() }
        val t = home.lastScanThread
        assertNotNull("scan never started", t)
        assertNotSame("scan ran on the UI thread", Looper.getMainLooper().thread, t)
        val end = System.currentTimeMillis() + 15_000
        while (texts(act.window.decorView.rootView).any { it.contains("بيقرأ التخزين") } && System.currentTimeMillis() < end) {
            Thread.sleep(20); shadowOf(Looper.getMainLooper()).idle()
        }
        val now = texts(act.window.decorView.rootView)
        assertFalse("card stuck on waiting text", now.any { it.contains("بيقرأ التخزين") })
        assertTrue("card resolved to neither figures nor the unavailable message", now.any { it.contains("المستخدم") || it.contains("غير متاحة") })
    }
}
