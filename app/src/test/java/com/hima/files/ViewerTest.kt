package com.hima.files

import android.app.AppOpsManager
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.os.Environment
import android.os.Process
import android.view.View
import android.widget.ImageView
import android.widget.VideoView
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowVideoView
import org.robolectric.shadows.util.DataSource

/**
 * Media routing + viewer behavior with REAL media fixtures (valid PNG / WAV / MP4 bytes).
 * Source checks (headers, decode bounds, routing) are asserted separately from playback
 * state, which is simulated through Robolectric's ShadowMediaPlayer / ShadowVideoView —
 * real audio/video output is not exercisable in this environment.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ViewerTest {

    private lateinit var root: File

    @Before fun setUp() {
        MainActivity.forceStorageAccessForTests = true
        val app = RuntimeEnvironment.getApplication()
        val ops = app.getSystemService(AppOpsManager::class.java)
        Shadows.shadowOf(ops).setMode("android:manage_external_storage", Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        root = Environment.getExternalStorageDirectory()
        File(root, "Download").mkdirs()
        copyRes("photo.png", File(root, "Download/صورة.png"))
        copyRes("song.wav", File(root, "Download/أغنية.wav"))
        copyRes("clip.mp4", File(root, "Download/clip.mp4"))
    }

    private fun copyRes(name: String, dest: File) {
        javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!.use { inp ->
            dest.outputStream().use { inp.copyTo(it) }
        }
    }

    private fun activity(): MainActivity {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        ShadowLooper.idleMainLooper()
        return act
    }

    private fun currentScreen(act: MainActivity): Screen {
        val f = MainActivity::class.java.getDeclaredField("stack").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val stack = f.get(act) as ArrayList<Pair<String, Screen>>
        return stack.last().second
    }

    @Test fun imageViewerDecodesRealPixels() {
        val f = File(root, "Download/صورة.png")
        // source check: the fixture is a valid 640x480 PNG
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, bounds)
        assertEquals(640, bounds.outWidth)
        assertEquals(480, bounds.outHeight)
        // routing: openInAppViewer handles images internally
        val act = activity()
        assertTrue(act.openInAppViewer(f))
        ShadowLooper.idleMainLooper()
        // the screen decoded real pixels into its ImageView (no downsample needed under 2048px)
        val scr = currentScreen(act) as ImageViewerScreen
        var iv: ImageView? = null
        for (i in 0 until scr.childCount) if (scr.getChildAt(i) is ImageView) iv = scr.getChildAt(i) as ImageView
        assertNotNull(iv)
        assertNotNull("image viewer must show decoded pixels, not a black box", iv!!.drawable)
        assertEquals(640, iv!!.drawable.intrinsicWidth)
        assertEquals(480, iv!!.drawable.intrinsicHeight)
    }

    @Test fun audioPlayerSourceAndPlaybackState() {
        val f = File(root, "Download/أغنية.wav")
        // source check: valid RIFF/WAVE header
        val head = ByteArray(12)
        f.inputStream().use { it.read(head) }
        assertEquals("RIFF", String(head, 0, 4))
        assertEquals("WAVE", String(head, 8, 4))
        // simulated playback path: give the shadow a known duration for this source
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(f.absolutePath), ShadowMediaPlayer.MediaInfo(3000, 0))
        val act = activity()
        assertTrue(act.openInAppViewer(f))
        ShadowLooper.idleMainLooper()
        val scr = currentScreen(act) as AudioPlayerScreen
        val pF = AudioPlayerScreen::class.java.getDeclaredField("player").apply { isAccessible = true }
        val p = pF.get(scr) as MediaPlayer?
        assertNotNull("player must prepare successfully for a valid WAV", p)
        val sh = Shadows.shadowOf(p)
        assertTrue(sh.isPrepared)
        assertEquals(3000, p!!.duration)
        // elapsed/total sit at the two ends of an LTR row: left = elapsed, right = total
        val eF = AudioPlayerScreen::class.java.getDeclaredField("elapsedView").apply { isAccessible = true }
        val tF = AudioPlayerScreen::class.java.getDeclaredField("totalView").apply { isAccessible = true }
        val elapsedView = eF.get(scr) as android.widget.TextView
        val totalView = tF.get(scr) as android.widget.TextView
        assertEquals(View.LAYOUT_DIRECTION_LTR, elapsedView.layoutDirection)
        assertEquals(View.LAYOUT_DIRECTION_LTR, totalView.layoutDirection)
        assertEquals("٠:٠٠", elapsedView.text.toString())
        assertEquals("٠:٠٣", totalView.text.toString())
        // play via the actual button
        val bF = AudioPlayerScreen::class.java.getDeclaredField("playBtn").apply { isAccessible = true }
        val playBtn = bF.get(scr) as android.widget.Button
        playBtn.performClick()
        ShadowLooper.idleMainLooper()
        assertTrue("simulated playback must be running after تشغيل", p.isPlaying)
        assertEquals("⏸ إيقاف", playBtn.text.toString())
        // seek tracks position
        p.seekTo(1500)
        ShadowLooper.idleMainLooper()
        assertEquals(1500, sh.currentPositionRaw)
        // completion resets the button
        sh.invokeCompletionListener()
        ShadowLooper.idleMainLooper()
        assertEquals("▶ تشغيل", playBtn.text.toString())
        // leaving the screen releases the player (lifecycle)
        act.show("home", null, replace = true)
        ShadowLooper.idleMainLooper()
        assertNull(pF.get(scr))
    }

    @Test fun videoPlayerRoutingAndLifecycle() {
        val f = File(root, "Download/clip.mp4")
        // source check: ISO BMFF 'ftyp' box near the start
        val head = ByteArray(16)
        f.inputStream().use { it.read(head) }
        assertEquals("ftyp", String(head, 4, 4))
        val act = activity()
        assertTrue(act.openInAppViewer(f))
        ShadowLooper.idleMainLooper()
        val scr = currentScreen(act) as VideoPlayerScreen
        val vF = VideoPlayerScreen::class.java.getDeclaredField("video").apply { isAccessible = true }
        val vv = vF.get(scr) as VideoView
        val sh = Shadows.shadowOf(vv)
        assertEquals(Uri.fromFile(f).toString(), sh.videoURIString)
        assertEquals("video must start playback", ShadowVideoView.START, sh.currentVideoState)
        // leaving stops playback (lifecycle)
        act.show("home", null, replace = true)
        ShadowLooper.idleMainLooper()
        assertEquals(ShadowVideoView.STOP, sh.currentVideoState)
        // non-media files are NOT routed to viewers
        assertFalse(act.openInAppViewer(File(root, "Download/x.pdf")))
    }
}
