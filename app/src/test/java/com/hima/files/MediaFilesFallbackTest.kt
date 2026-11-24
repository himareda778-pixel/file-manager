package com.hima.files

import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaFilesFallbackTest {
    /** Fake MediaStore keyed by whether the query hit the Files table or a typed collection. */
    class Fake(val typed: () -> List<String>, val files: () -> List<String>) : android.content.ContentProvider() {
        var typedCalls = 0; var filesCalls = 0
        var filesSel: String? = null; var filesArgs: Array<String>? = null; var filesExtras: android.os.Bundle? = null
        override fun onCreate() = true
        override fun query(u: Uri, p: Array<String>?, sel: String?, args: Array<String>?, o: String?): android.database.Cursor? {
            val isFiles = u.pathSegments.getOrNull(1) == "file"
            val rows = if (isFiles) { filesCalls++; filesSel = sel; filesArgs = args; files() } else { typedCalls++; typed() }
            val c = MatrixCursor(arrayOf("_data")); rows.forEach { c.addRow(arrayOf(it)) }; return c
        }
        override fun query(u: Uri, p: Array<String>?, extras: android.os.Bundle?, s: android.os.CancellationSignal?): android.database.Cursor? {
            if (u.pathSegments.getOrNull(1) == "file") filesExtras = extras
            return query(u, p, extras?.getString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION), extras?.getStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS), null)
        }
        override fun getType(u: Uri): String? = null
        override fun insert(u: Uri, v: android.content.ContentValues?): Uri? = null
        override fun delete(u: Uri, s: String?, a: Array<String>?) = 0
        override fun update(u: Uri, v: android.content.ContentValues?, s: String?, a: Array<String>?) = 0
    }

    @After fun cleanup() { ShadowContentResolver.reset() }
    private val ctx get() = RuntimeEnvironment.getApplication()
    private fun mk(name: String) = File.createTempFile("mfx", name).also { it.deleteOnExit() }
    private fun install(f: Fake) = ShadowContentResolver.registerProviderInternal("media", f)

    @Test fun typedResultsAreKeptAndFilesTableIsNotQueried() {
        val a = mk(".mp3"); val b = mk(".mp3")
        val f = Fake({ listOf(a.path) }, { listOf(b.path) }); install(f)
        assertEquals(listOf(a), MediaIndex.filesFor(ctx, "audio"))
        assertEquals(0, f.filesCalls)
    }

    @Test fun emptyTypedFallsBackToFilesTableWithTypeAndFilters() {
        val a = mk(".mp3"); val dup = a.path
        val hiddenDir = File(a.parentFile, ".Statuses").also { it.mkdirs() }; val hidden = File(hiddenDir, "h.mp3").also { it.writeText("x"); it.deleteOnExit() }
        val gone = File(a.parentFile, "gone_${System.nanoTime()}.mp3")
        val f = Fake({ emptyList() }, { listOf(a.path, dup, hidden.path, gone.path) }); install(f)
        val r = MediaIndex.filesFor(ctx, "audio")
        assertEquals("dedup, hidden path and missing file dropped", listOf(a), r)
        assertArrayEquals(arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO.toString()), f.filesArgs)
        assertTrue(f.filesSel!!.contains("media_type=?") && f.filesSel!!.contains(MediaStore.Audio.Media.IS_RINGTONE))
        assertEquals("pending excluded explicitly", MediaStore.MATCH_EXCLUDE, f.filesExtras!!.getInt(MediaStore.QUERY_ARG_MATCH_PENDING, -1))
        assertEquals("trashed excluded explicitly", MediaStore.MATCH_EXCLUDE, f.filesExtras!!.getInt(MediaStore.QUERY_ARG_MATCH_TRASHED, -1))
        hiddenDir.deleteRecursively()
    }

    @Test fun imagesAndVideosUseTheirOwnMediaType() {
        val v = mk(".mp4"); val f = Fake({ emptyList() }, { listOf(v.path) }); install(f)
        assertEquals(listOf(v), MediaIndex.filesFor(ctx, "videos"))
        assertArrayEquals(arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()), f.filesArgs)
        assertFalse("no audio-only filters on video", f.filesSel!!.contains(MediaStore.Audio.Media.IS_RINGTONE))
        MediaIndex.filesFor(ctx, "images")
        assertArrayEquals(arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString()), f.filesArgs)
    }

    @Test fun typedSecurityExceptionFallsBackToFilesAndBothFailingIsNull() {
        val a = mk(".mp3")
        install(Fake({ throw SecurityException("no") }, { listOf(a.path) }))
        assertEquals(listOf(a), MediaIndex.filesFor(ctx, "audio"))
        install(Fake({ throw SecurityException("no") }, { throw SecurityException("no") }))
        assertNull("unreadable stays unreadable", MediaIndex.filesFor(ctx, "audio"))
    }

    @Test fun typedEmptyAndFilesFailingStaysEmptyNotUnreadable() {
        install(Fake({ emptyList() }, { throw SecurityException("no") }))
        assertEquals(emptyList<File>(), MediaIndex.filesFor(ctx, "audio"))
    }
}
