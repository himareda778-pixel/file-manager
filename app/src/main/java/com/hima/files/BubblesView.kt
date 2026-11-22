package com.hima.files

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.random.Random

/** فقاعات خلفية هادئة بلون accent2 — نفس لمسة COLTON الحية فوق التدرج. */
class BubblesView(ctx: Context, private val t: ThemeManager.P, animate: Boolean) : View(ctx) {
    private class B(var x: Float, var y: Float, val r: Float, val v: Float, val drift: Float)
    private val bubbles = ArrayList<B>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var anim: ValueAnimator? = null
    private var last = 0L
    init {
        if (animate) {
            last = System.nanoTime()
            anim = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
                addUpdateListener {
                    val now = System.nanoTime(); val dt = (now - last) / 1e9f; last = now
                    bubbles.forEach { b -> b.y -= b.v * dt; b.x += Math.sin((b.y / 90f + b.drift).toDouble()).toFloat() * 0.3f; if (b.y + b.r < 0) b.y = height + b.r }
                    invalidate()
                }; start()
            }
        }
    }
    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        bubbles.clear(); val rnd = Random(7)
        repeat(16) { bubbles.add(B(rnd.nextFloat() * w, rnd.nextFloat() * h, w * (0.012f + rnd.nextFloat() * 0.03f), h * (0.02f + rnd.nextFloat() * 0.04f), rnd.nextFloat() * 6.28f)) }
    }
    override fun onDetachedFromWindow() { anim?.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(c: Canvas) {
        bubbles.forEach { b ->
            paint.style = Paint.Style.FILL; paint.color = ThemeManager.withAlpha(t.accent2, 22); c.drawCircle(b.x, b.y, b.r, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = ThemeManager.withAlpha(t.accent2, 70); c.drawCircle(b.x, b.y, b.r, paint)
        }
    }
}
