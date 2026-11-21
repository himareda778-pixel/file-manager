package com.hima.files

import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.SeekBar
import android.widget.VideoView
import java.io.File

/** Native in-app viewers: image, audio, video — no external open intents needed for media. */

class ImageViewerScreen(a: MainActivity, path: String?) : Screen(a) {
    override val title = File(path ?: "").name

    init {
        setBackgroundColor(Color.BLACK)
        val f = File(path ?: "")
        val iv = ImageView(act).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }
        addView(iv, LayoutParams(-1, -1))
        if (f.exists()) {
            // decode bounds first, then downsample to ~2048px so big photos can't OOM
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 2048 || bounds.outHeight / (sample * 2) >= 2048) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(f.absolutePath, opts)
            if (bmp != null) iv.setImageBitmap(bmp)
            else iv.setImageDrawable(null)
        }
    }
}

class AudioPlayerScreen(a: MainActivity, path: String?) : Screen(a), MediaPlayer.OnCompletionListener {
    override val title = File(path ?: "").name
    private val f = File(path ?: "")
    private var player: MediaPlayer? = null
    private val seek = SeekBar(act)
    // elapsed at the start (left) and total at the end (right) of an LTR seek bar:
    // no combined string whose ordering can flip under bidi
    private val elapsedView = tv(act, "0:00", 13f, C.sub)
    private val totalView = tv(act, "0:00", 13f, C.sub)
    private val playBtn = btn(act, "▶ تشغيل", true, C.brand)
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            player?.let { p ->
                if (p.isPlaying) {
                    seek.progress = p.currentPosition
                    updateTime()
                }
            }
            ticker.postDelayed(this, 250)
        }
    }

    init {
        // time + seek stay LTR so elapsed/total read unambiguously inside the RTL layout
        elapsedView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        elapsedView.textDirection = View.TEXT_DIRECTION_LTR
        totalView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        totalView.textDirection = View.TEXT_DIRECTION_LTR
        seek.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val body = col(act, act.dpf(16))
        body.gravity = android.view.Gravity.CENTER
        val c = card(act, pad = 24)
        val v = col(act)
        v.gravity = android.view.Gravity.CENTER_HORIZONTAL
        v.addView(iconView(act, R.drawable.ic_audio, C.brand, 44))
        v.addView(spacer(act, 8))
        v.addView(tv(act, f.name, 16f, C.ink, true))
        v.addView(tv(act, fmtSize(f.length()), 12f, C.sub))
        v.addView(spacer(act, 14))
        v.addView(seek, lp(-1, -2))
        val times = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        times.addView(elapsedView, LinearLayout.LayoutParams(0, -2, 1f))
        totalView.gravity = android.view.Gravity.END
        times.addView(totalView)
        v.addView(times, lp(-1, -2))
        v.addView(spacer(act, 14))
        playBtn.setOnClickListener { toggle() }
        v.addView(playBtn, lp(-1, -2))
        c.addView(v)
        body.addView(c, lp(-1, -2))
        addView(body)
        prepare()
        ticker.post(tick)
    }

    private fun prepare() {
        try {
            val p = MediaPlayer()
            p.setDataSource(f.absolutePath)
            p.setOnCompletionListener(this)
            p.prepare()
            player = p
            seek.max = p.duration
            updateTime()
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) player?.seekTo(progress)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        } catch (e: Exception) {
            elapsedView.text = ""
            totalView.text = "مش قادر أشغّل الملف ده"
        }
    }

    private fun toggle() {
        val p = player ?: return
        if (p.isPlaying) {
            p.pause()
            playBtn.text = "▶ تشغيل"
        } else {
            p.start()
            playBtn.text = "⏸ إيقاف"
        }
    }

    override fun onCompletion(mp: MediaPlayer?) {
        playBtn.text = "▶ تشغيل"
    }

    private fun fmt(ms: Int): String {
        val s = ms / 1000
        return ar("${s / 60}") + ":" + String.format("%02d", s % 60).let { ar(it) }
    }

    private fun updateTime() {
        val p = player
        elapsedView.text = if (p == null) "" else fmt(p.currentPosition)
        if (p != null) totalView.text = fmt(p.duration)
    }

    override fun onLeave() {
        ticker.removeCallbacks(tick)
        player?.let {
            try { if (it.isPlaying) it.stop() } catch (e: Exception) {}
            it.release()
        }
        player = null
    }
}

class VideoPlayerScreen(a: MainActivity, path: String?) : Screen(a) {
    override val title = File(path ?: "").name
    private val video: VideoView

    init {
        setBackgroundColor(Color.BLACK)
        val f = File(path ?: "")
        video = VideoView(act)
        val mc = MediaController(act)
        mc.setAnchorView(video)
        video.setMediaController(mc)
        addView(video, LayoutParams(-1, -1).apply { gravity = android.view.Gravity.CENTER })
        video.setVideoURI(Uri.fromFile(f))
        video.setOnErrorListener { _, _, _ -> true } // stay in-app; never throw at the user
        video.start()
    }

    override fun onLeave() {
        try { video.stopPlayback() } catch (e: Exception) {}
    }
}

/** Route a media file to its in-app viewer; returns true when handled internally. */
fun MainActivity.openInAppViewer(f: File): Boolean {
    return when (FileOps.categoryOf(f.name)) {
        "images" -> { show("viewer_image", f.absolutePath); true }
        "audio" -> { show("viewer_audio", f.absolutePath); true }
        "videos" -> { show("viewer_video", f.absolutePath); true }
        else -> false
    }
}
