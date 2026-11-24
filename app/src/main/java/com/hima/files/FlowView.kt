package com.hima.files

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator

/**
 * Soft flowing light waves behind the screens (replaces the bubbles). Three translucent sine ribbons
 * in the theme accents drift sideways at different speeds. Purely decorative: not clickable, low alpha
 * so file names stay readable, one static frame when "reduce motion" is on.
 */
class FlowView(ctx: Context, private val t: ThemeManager.P, animate: Boolean) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private var phase = 0f
    private var anim: ValueAnimator? = null
    private var last = 0L
    init {
        isClickable = false; isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        if (animate) {
            last = System.nanoTime()
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
                addUpdateListener {
                    // Decorative drift: ~30 fps is enough and halves the per-frame path work on the UI thread.
                    val now = System.nanoTime()
                    if (now - last < 33_000_000L) return@addUpdateListener
                    phase += (now - last) / 1e9f; last = now
                    invalidate()
                }; start()
            }
        }
    }
    override fun onDetachedFromWindow() { anim?.cancel(); super.onDetachedFromWindow() }

    private data class Band(val y: Float, val amp: Float, val len: Float, val speed: Float, val off: Float, val alpha: Int, val useA2: Boolean)
    private val bands = listOf(
        Band(0.22f, 0.050f, 1.3f, 0.050f, 0.0f, 34, true),
        Band(0.55f, 0.065f, 1.8f, -0.035f, 1.7f, 28, false),
        Band(0.84f, 0.045f, 1.1f, 0.060f, 3.1f, 36, true)
    )

    // One gradient per band, built when the size changes. It used to be allocated 3x per frame.
    private var shaders: List<Shader> = emptyList()
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        val hf = h.toFloat()
        shaders = bands.map { b ->
            val base = hf * b.y; val amp = hf * b.amp
            val col = if (b.useA2) t.accent2 else t.accent
            LinearGradient(0f, base - amp, 0f, base + amp * 2.2f,
                ThemeManager.withAlpha(col, b.alpha), ThemeManager.withAlpha(col, 0), Shader.TileMode.CLAMP)
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (shaders.size != bands.size) onSizeChanged(width, height, width, height)
        for ((bi, b) in bands.withIndex()) {
            val base = h * b.y; val amp = h * b.amp; val k = (2 * Math.PI / (w * b.len)).toFloat()
            path.rewind(); path.moveTo(0f, base + amp * 2.2f)
            var x = 0f
            while (x <= w + 12f) {
                val y = base + amp * Math.sin((x * k + phase * b.speed * 6.28f + b.off).toDouble()).toFloat()
                if (x == 0f) path.lineTo(0f, y) else path.lineTo(x, y)
                x += 12f
            }
            path.lineTo(w, base + amp * 2.2f); path.close()
            paint.shader = shaders[bi]
            c.drawPath(path, paint)
        }
    }
}
