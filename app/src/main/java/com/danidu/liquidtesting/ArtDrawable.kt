package com.danidu.liquidtesting

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import java.util.Random
import kotlin.math.min

/** Procedural "fake photo": gradient sky, blobs, sun, mountains and lines. High contrast on purpose. */
class ArtDrawable(seed: Int, private val radius: Float) : Drawable() {

    private class Blob(val x: Float, val y: Float, val r: Float, val color: Int)

    private val rnd = Random(seed.toLong() * 7919L + 13L)
    private val hue = rnd.nextInt(360).toFloat()
    private val c1 = Color.HSVToColor(floatArrayOf(hue, 0.65f, 0.98f))
    private val c2 = Color.HSVToColor(floatArrayOf((hue + 60f + rnd.nextInt(60)) % 360f, 0.85f, 0.60f))
    private val c3 = Color.HSVToColor(floatArrayOf((hue + 200f) % 360f, 0.55f, 0.22f))
    private val blobs = List(5) {
        Blob(
            rnd.nextFloat(), rnd.nextFloat() * 0.7f, 0.10f + rnd.nextFloat() * 0.25f,
            Color.HSVToColor(80 + rnd.nextInt(90), floatArrayOf((hue + rnd.nextInt(140) + 330f) % 360f, 0.7f, 1f))
        )
    }
    private val sunX = 0.2f + rnd.nextFloat() * 0.6f
    private val sunY = 0.15f + rnd.nextFloat() * 0.25f
    private val peak1 = 0.15f + rnd.nextFloat() * 0.3f
    private val peak2 = 0.5f + rnd.nextFloat() * 0.35f
    private val peakH1 = 0.38f + rnd.nextFloat() * 0.2f
    private val peakH2 = 0.45f + rnd.nextFloat() * 0.2f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val far = Path()
    private val near = Path()
    private var bg: Shader? = null

    override fun onBoundsChange(b: android.graphics.Rect) {
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        clip.reset()
        clip.addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW)
        bg = LinearGradient(0f, 0f, w * 0.6f, h, intArrayOf(c1, c2), null, Shader.TileMode.CLAMP)

        far.reset()
        far.moveTo(0f, h)
        far.lineTo(0f, h * 0.72f)
        far.lineTo(w * peak1, h * peakH1)
        far.lineTo(w * (peak1 + 0.3f), h * 0.74f)
        far.lineTo(w * peak2, h * peakH2)
        far.lineTo(w, h * 0.70f)
        far.lineTo(w, h)
        far.close()

        near.reset()
        near.moveTo(0f, h)
        near.lineTo(0f, h * 0.88f)
        near.lineTo(w * (peak2 - 0.35f), h * 0.66f)
        near.lineTo(w * (peak2 - 0.05f), h * 0.86f)
        near.lineTo(w * 0.9f, h * 0.7f)
        near.lineTo(w, h * 0.85f)
        near.lineTo(w, h)
        near.close()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val m = min(w, h)

        canvas.save()
        canvas.translate(b.left.toFloat(), b.top.toFloat())
        canvas.clipPath(clip)

        paint.style = Paint.Style.FILL
        paint.shader = bg
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        for (bl in blobs) {
            paint.color = bl.color
            canvas.drawCircle(bl.x * w, bl.y * h, bl.r * m * 1.6f, paint)
        }

        paint.color = Color.argb(240, 255, 245, 215)
        canvas.drawCircle(sunX * w, sunY * h, 0.09f * m + 6f, paint)

        paint.color = Color.argb(235, min(255, Color.red(c3) + 20), min(255, Color.green(c3) + 20), min(255, Color.blue(c3) + 30))
        canvas.drawPath(far, paint)
        paint.color = c3
        canvas.drawPath(near, paint)

        // thin bright lines: easy to see bending under the glass
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.argb(90, 255, 255, 255)
        for (i in 1..3) canvas.drawLine(0f, h * i / 4f, w, h * i / 4f, paint)
        canvas.drawLine(w * 0.5f, 0f, w * 0.5f, h, paint)

        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
