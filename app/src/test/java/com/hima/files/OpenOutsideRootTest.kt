package com.hima.files

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenOutsideRootTest {
    private fun launch(): MainActivity {
        MainActivity.forceStorageAccessForTests = true; Work.inlineForTests = true; Thumbs.inlineForTests = true
        return Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup().get()
    }

    @org.junit.After fun cleanup() { Work.inlineForTests = false; Thumbs.inlineForTests = false; MainActivity.forceStorageAccessForTests = false
        // The fake MediaStore and androidx FileProvider's static path cache must not leak into other classes.
        org.robolectric.shadows.ShadowContentResolver.reset()
        try { val f = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache"); f.isAccessible = true; (f.get(null) as MutableMap<*, *>).clear() } catch (e: Exception) { }
    }

    /** Fake MediaStore: records selection args and only returns the row whose DATA equals the selection arg. */
    class FakeMedia(val rows: Map<String, Long>, val fail: Boolean = false) : android.content.ContentProvider() {
        var lastArgs: Array<String>? = null; var lastUri: android.net.Uri? = null
        override fun onCreate() = true
        override fun query(u: android.net.Uri, p: Array<String>?, sel: String?, args: Array<String>?, o: String?): android.database.Cursor? {
            if (fail) throw SecurityException("no permission")
            lastArgs = args; lastUri = u
            val c = android.database.MatrixCursor(arrayOf("_id"))
            rows[args?.firstOrNull()]?.let { c.addRow(arrayOf(it)) }
            return c
        }
        override fun getType(u: android.net.Uri): String? = null
        override fun insert(u: android.net.Uri, v: android.content.ContentValues?): android.net.Uri? = null
        override fun delete(u: android.net.Uri, s: String?, a: Array<String>?) = 0
        override fun update(u: android.net.Uri, v: android.content.ContentValues?, s: String?, a: Array<String>?) = 0
    }
    private fun install(f: FakeMedia) = org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("media", f)

    @Test fun mediaStoreFallbackUsesExactPathVolumeAndKind() {
        val act = launch(); val a = File("/tmp/sdcard_a.mp4"); val b = File("/tmp/sdcard_b.mp4")
        val fake = FakeMedia(mapOf(a.absolutePath to 42L, b.absolutePath to 43L)); install(fake)
        val u = act.uriForOpen(a)
        assertEquals("content://media/external/video/media/42", u.toString())
        assertArrayEquals(arrayOf(a.absolutePath), fake.lastArgs)
        assertEquals("video queried on the video collection", "content://media/external/video/media", fake.lastUri.toString())
        assertEquals("content://media/external/video/media/43", act.uriForOpen(b).toString())
        assertEquals("audio kind uses the audio collection", "content://media/external/audio/media/42", run { install(FakeMedia(mapOf("/tmp/s.mp3" to 42L))); act.uriForOpen(File("/tmp/s.mp3")).toString() })
    }

    @Test fun mediaStoreFallbackMissingRowAndPermissionFailureGiveNoUri() {
        val act = launch(); val f = File("/tmp/sdcard_c.mp4")
        install(FakeMedia(emptyMap())); assertNull(act.uriForOpen(f))
        install(FakeMedia(mapOf(f.absolutePath to 1L), fail = true)); assertNull(act.uriForOpen(f))
        install(FakeMedia(mapOf("/tmp/other.mp4" to 9L))); assertNull("a different file's row is never returned", act.uriForOpen(f))
        assertNull("documents are never looked up in MediaStore", act.mediaStoreUriFor(File("/tmp/x.pdf")))
    }

    @Test fun openUsesMediaStoreUriWithReadGrantAndMime() {
        val act = launch(); val sh = Shadows.shadowOf(act); val f = File("/tmp/sdcard_d.mp4")
        install(FakeMedia(mapOf(f.absolutePath to 7L)))
        assertTrue(act.openExternal(f, chooser = false))
        val i = sh.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action); assertEquals("video/mp4", i.type)
        assertEquals("content://media/external/video/media/7", i.data.toString())
        assertTrue(i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun openOutsideFileProviderRootFailsCleanlyWithDistinctMessage() {
        val act = launch(); val sh = Shadows.shadowOf(act)
        install(FakeMedia(emptyMap()))
        val outside = File.createTempFile("sdcard", ".mp4", File("/tmp")) // not under external-path, like an SD card
        try {
            assertFalse(act.openExternal(outside, chooser = false))
            assertNull("nothing launched without a usable URI", sh.nextStartedActivity)
            assertEquals("creation failure message, not the no-handler one", "مقدرتش أجهّز الملف ده للفتح (ممكن يكون على كارت تخزين). جرّب تنسخه للذاكرة الداخلية.", org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        } finally { outside.delete() }
    }
}
