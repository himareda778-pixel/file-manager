package com.hima.files

import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import java.io.File

/** Native in-app viewers: image, audio, video — no external open intents needed for media. */

class ImageViewerScreen(a: MainActivity, path: String?) : Screen(a) {
    override val title = (path ?: "").let { if (it.startsWith("content://") || it.startsWith("file://")) (Uri.parse(it).lastPathSegment ?: "").substringAfterLast('/') else File(it).name }

    init {
        setBackgroundColor(Color.BLACK)
        val f = File(path ?: "")
        val iv = ImageView(act).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
        }
        addView(iv, LayoutParams(-1, -1))
        if (path != null && path.startsWith("content://")) {
            val uri = Uri.parse(path)
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                act.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= 2048 || bounds.outHeight / (sample * 2) >= 2048) sample *= 2
                val bmp = act.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                if (bmp != null) iv.setImageBitmap(bmp)
            } catch (e: Exception) { iv.setImageDrawable(null) }
        } else if (f.exists()) {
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
    private val isUri = path != null && (path.startsWith("content://") || path.startsWith("file://"))
    private val file = File(path ?: "")
    private val uri: Uri = if (isUri) Uri.parse(path) else Uri.fromFile(file)
    override val title = if (isUri) (uri.lastPathSegment ?: "").substringAfterLast('/') else file.name
    private var player: androidx.media3.exoplayer.ExoPlayer? = null
    private var zoomFill = false

    init {
        setBackgroundColor(Color.BLACK)
        val pv = androidx.media3.ui.PlayerView(act).apply {
            resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShutterBackgroundColor(Color.BLACK); controllerShowTimeoutMs = 3000
        }
        addView(pv, LayoutParams(-1, -1))
        // Audio focus + normal media volume; a decoder that can't play the file reports instead of showing a silent black frame.
        val p = androidx.media3.exoplayer.ExoPlayer.Builder(act).build().also { player = it }
        p.setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        p.volume = 1f
        pv.player = p
        val err = tv(act, "", 14f, Color.WHITE).apply { visibility = View.GONE; gravity = android.view.Gravity.CENTER; setPadding(act.dpf(24), 0, act.dpf(24), 0) }
        addView(err, LayoutParams(-1, -2).apply { gravity = android.view.Gravity.CENTER })
        p.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlayerError(e: androidx.media3.common.PlaybackException) {
                err.text = "مقدرتش أشغّل الفيديو ده (" + (e.errorCodeName) + "). جرّب تفتحه بتطبيق تاني من اختيار الفتح."
                err.visibility = View.VISIBLE
            }
        })
        p.setMediaItem(androidx.media3.common.MediaItem.fromUri(uri)); p.prepare(); p.playWhenReady = true

        // name: small overlay, top right, inside the video; tap = details
        val name = tv(act, title, 12f, Color.WHITE).apply {
            setBackgroundColor(0x88000000.toInt()); setPadding(act.dpf(8), act.dpf(4), act.dpf(8), act.dpf(4))
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.MIDDLE; tag = "video_name"
            setOnClickListener { showDetails() }
        }
        addView(name, LayoutParams(-2, -2).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.END; topMargin = act.dpf(12); marginEnd = act.dpf(12); width = act.dpf(180) })
        // rotate + fill buttons, bottom right, above the seek bar
        fun round(label: String, t: String, onClick: () -> Unit) = tv(act, label, 20f, Color.WHITE, true).apply {
            gravity = android.view.Gravity.CENTER; setBackgroundColor(0x88000000.toInt()); tag = t; setOnClickListener { onClick() }
        }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        col.addView(round("⟳", "video_rotate") { rotate() }, LinearLayout.LayoutParams(act.dpf(44), act.dpf(44)).apply { bottomMargin = act.dpf(8) })
        col.addView(round("⤢", "video_fill") { zoomFill = !zoomFill; pv.resizeMode = if (zoomFill) androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM else androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT }, LinearLayout.LayoutParams(act.dpf(44), act.dpf(44)))
        addView(col, LayoutParams(-2, -2).apply { gravity = android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL; marginEnd = act.dpf(12) })
    }

    private fun rotate() {
        val landscape = act.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        act.requestedOrientation = if (landscape) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }

    private fun showDetails() {
        val sb = StringBuilder()
        sb.append("الاسم: ").append(title).append('\n')
        if (!isUri && file.exists()) {
            sb.append("الحجم: ").append(fmtSize(file.length())).append('\n')
            sb.append("المكان: ").append(file.parent ?: "").append('\n')
            sb.append("آخر تعديل: ").append(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(file.lastModified()))).append('\n')
        }
        player?.let { p ->
            if (p.duration > 0) { val s = p.duration / 1000; sb.append("المدة: ").append(if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)).append('\n') }
            val vs = p.videoSize; if (vs.width > 0) sb.append("الأبعاد: ").append(vs.width).append("×").append(vs.height).append('\n')
            p.videoFormat?.let { f -> f.sampleMimeType?.let { sb.append("ترميز الفيديو: ").append(it).append('\n') } }
            p.audioFormat?.let { f -> f.sampleMimeType?.let { sb.append("ترميز الصوت: ").append(it).append('\n') } } ?: sb.append("الصوت: مفيش مسار صوت في الملف\n")
        }
        androidx.appcompat.app.AlertDialog.Builder(act).setTitle("تفاصيل الفيديو").setMessage(sb.toString().trim()).setPositiveButton("تمام", null).show()
    }

    override fun onShow() { act.setChrome(false) }
    override fun onLeave() {
        try { player?.release() } catch (e: Exception) {}
        player = null
        act.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        act.setChrome(true)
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
