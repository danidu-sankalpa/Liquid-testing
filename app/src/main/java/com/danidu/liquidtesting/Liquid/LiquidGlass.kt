package com.danidu.liquidtesting.liquid

// Rendering approach and the AGSL lens shader below are adapted from
// FletchMcKee/liquid (https://github.com/FletchMcKee/liquid)
// Copyright 2025 Colin McKee, licensed under the Apache License, Version 2.0.
// Ported from Compose Multiplatform modifier nodes to plain Android Views.

import android.animation.ValueAnimator
import android.annotation.TargetApi
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import kotlin.math.max
import kotlin.math.min

/**
 * Mirrors LiquidScope of the original library (same names, same meaning, same units).
 *
 *  frostDp     blur radius behind the glass (dp). < 1 px = no blur.
 *  refraction  WIDTH of the lens band, as a fraction of the shorter side. 0 = no lens.
 *  curve       how far the lens pulls pixels, as a fraction of the shorter side. 0 = no lens.
 *  edge        width of the rim light, fraction of the shorter side. 0 = none.
 *  dispersion  chromatic aberration (grows toward the edges, 0 at the centre).
 *  saturation / contrast  colour adjustments of the sampled backdrop (1 = unchanged).
 *  tint        colour mixed over the backdrop (alpha = amount).
 */
class LiquidStyle(
    var frostDp: Float = 8f,
    var refraction: Float = 0.2f,
    var curve: Float = 0.25f,
    var edge: Float = 0.04f,
    var dispersion: Float = 0.05f,
    var saturation: Float = 1.3f,
    var contrast: Float = 1.0f,
    var tint: Int = Color.argb(45, 255, 255, 255)
)

enum class LiquidShape { AUTO, CIRCLE, CAPSULE, ROUNDED_RECTANGLE }

class LiquidState {
    /** The view whose pixels the glass samples. Must NOT contain the glass views. */
    var source: View? = null
    val style = LiquidStyle()
    var shapeMode: LiquidShape = LiquidShape.AUTO
        private set

    /** Re-record the backdrop every frame. Simple and robust; set false to save battery. */
    var live = false

    private val glass = ArrayList<LiquidGlassView>()
    internal fun register(v: LiquidGlassView) { if (!glass.contains(v)) glass.add(v) }
    internal fun unregister(v: LiquidGlassView) { glass.remove(v) }
    fun notifyChanged() { for (g in glass) g.invalidate() }
    fun setShapeMode(mode: LiquidShape) {
        if (shapeMode == mode) return
        shapeMode = mode
        for (g in glass) g.animateShapeChange()
    }
}

class LiquidGlassView(context: Context, private val state: LiquidState) : FrameLayout(context) {

    /** < 0 means capsule / circle. */
    var cornerRadiusDp = -1f
    /** Optional per-view override of the shared style. */
    var style: LiquidStyle? = null

    private val density = resources.displayMetrics.density
    private var press = 0f
    private var pressAnim: ValueAnimator? = null
    private var shapeAnim: ValueAnimator? = null
    private var animatedRadiusPx: Float? = null
    private val renderer: BackdropRenderer? =
        if (Build.VERSION.SDK_INT >= 31) BackdropRenderer() else null
    private var renderFailed = false
    private val params = GlassParams()

    private val clipPath = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f * density
    }

    init {
        setWillNotDraw(false)
        clipChildren = false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        state.register(this)
    }

    override fun onDetachedFromWindow() {
        shapeAnim?.cancel()
        pressAnim?.cancel()
        state.unregister(this)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            shapeAnim?.cancel()
            animatedRadiusPx = targetRadiusPx()
            invalidate()
        }
    }

    internal fun animateShapeChange() {
        if (width <= 0 || height <= 0) return
        val start = animatedRadiusPx ?: targetRadiusPx()
        val end = targetRadiusPx()
        shapeAnim?.cancel()
        shapeAnim = ValueAnimator.ofFloat(start, end).apply {
            duration = 420L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                animatedRadiusPx = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun targetRadiusPx(): Float {
        val maxRadius = min(width, height) / 2f
        return when (state.shapeMode) {
            LiquidShape.AUTO -> if (cornerRadiusDp < 0f) maxRadius
                else min(cornerRadiusDp * density, maxRadius)
            LiquidShape.CIRCLE, LiquidShape.CAPSULE -> maxRadius
            LiquidShape.ROUNDED_RECTANGLE -> min(24f * density, maxRadius)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isClickable) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> pressFx(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pressFx(false)
            }
        }
        return super.onTouchEvent(event)
    }

    private fun pressFx(down: Boolean) {
        pressAnim?.cancel()
        pressAnim = ValueAnimator.ofFloat(press, if (down) 1f else 0f).apply {
            duration = if (down) 140 else 280
            addUpdateListener { press = it.animatedValue as Float; invalidate() }
            start()
        }
        val s = if (down) 1.08f else 1f
        animate().scaleX(s).scaleY(s)
            .setDuration(if (down) 140 else 320)
            .setInterpolator(if (down) DecelerateInterpolator() else OvershootInterpolator(2.2f))
            .start()
    }

    /** Position of this view inside [ancestor], ignoring our own scale. */
    private fun offsetIn(ancestor: View): FloatArray? {
        var x = 0f
        var y = 0f
        var v: View = this
        while (v !== ancestor) {
            x += v.left + v.translationX
            y += v.top + v.translationY
            val p = v.parent as? View ?: return null
            if (p !== ancestor) { x -= p.scrollX; y -= p.scrollY }
            v = p
        }
        return floatArrayOf(x, y)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width
        val h = height
        if (w <= 0 || h <= 0) return

        val s = style ?: state.style
        val r = (animatedRadiusPx ?: targetRadiusPx()).coerceIn(0f, min(w, h) / 2f)

        var shaderDone = false
        val src = state.source
        val rd = renderer
        val anc = src?.parent as? View
        if (!renderFailed && rd != null && src != null && anc != null &&
            src.width > 0 && canvas.isHardwareAccelerated) {
            val mine = offsetIn(anc)
            if (mine != null) {
                try {
                    val p = params
                    p.w = w; p.h = h
                    p.dx = mine[0] - (src.left + src.translationX)
                    p.dy = mine[1] - (src.top + src.translationY)
                    p.radius = r
                    p.blur = max(0f, s.frostDp) * density
                    p.press = press
                    p.style = s
                    rd.draw(canvas, src, p)
                    shaderDone = Build.VERSION.SDK_INT >= 33
                } catch (t: Throwable) {
                    renderFailed = true
                    android.util.Log.e("LiquidGlass", "backdrop failed, using fallback", t)
                }
            }
        }
        if (!shaderDone) drawFallback(canvas, w, h, r, s)
        if (state.live) postInvalidateOnAnimation()
    }

    /**
     * Same idea as the original library's LiquidBackupElement: tint fill plus a light at the
     * top-left and bottom-right corners. Used below API 33 (and for the tint/edge on API 31-32).
     */
    private fun drawFallback(canvas: Canvas, w: Int, h: Int, r: Float, s: LiquidStyle) {
        clipPath.reset()
        clipPath.addRoundRect(0f, 0f, w.toFloat(), h.toFloat(), r, r, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)

        var a = Color.alpha(s.tint)
        if (renderer == null) a = max(a, 56)   // no blur below API 31, so be a bit more solid
        a = min(255, a + (press * 30).toInt())
        if (a > 0) {
            fill.color = Color.argb(a, Color.red(s.tint), Color.green(s.tint), Color.blue(s.tint))
            canvas.drawPath(clipPath, fill)
        }

        if (s.edge > 0f) {
            val radius = min(w, h).toFloat()
            val c0 = Color.argb(0x4D, 255, 255, 255)
            val c1 = Color.argb(0, 255, 255, 255)
            stroke.shader = RadialGradient(0f, 0f, radius, c0, c1, Shader.TileMode.CLAMP)
            canvas.drawPath(clipPath, stroke)
            stroke.shader = RadialGradient(w.toFloat(), h.toFloat(), radius, c0, c1, Shader.TileMode.CLAMP)
            canvas.drawPath(clipPath, stroke)
        }
        canvas.restore()
    }
}

// ───────────────────────── internals ─────────────────────────

internal class GlassParams {
    var w = 0; var h = 0
    var dx = 0f; var dy = 0f
    var radius = 0f; var blur = 0f
    var press = 0f
    var style = LiquidStyle()
}

/**
 * Records the source view into a RenderNode the size of the glass (like the library's per-node
 * GraphicsLayer), applies a RenderEffect and draws it.
 */
@TargetApi(31)
internal class BackdropRenderer {
    private val node = RenderNode("liquid-backdrop")
    private val clip = Path()
    private var agsl: AgslGlass? = null

    fun draw(canvas: Canvas, src: View, p: GlassParams) {
        node.setPosition(0, 0, p.w, p.h)
        val rc = node.beginRecording(p.w, p.h)
        try {
            rc.translate(-p.dx, -p.dy)
            src.draw(rc)
        } finally {
            node.endRecording()
        }
        node.setRenderEffect(buildEffect(p))

        val saved = canvas.save()
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                canvas.clipRect(0, 0, p.w, p.h)
            } else {
                clip.reset()
                clip.addRoundRect(0f, 0f, p.w.toFloat(), p.h.toFloat(), p.radius, p.radius, Path.Direction.CW)
                canvas.clipPath(clip)
            }
            canvas.drawRenderNode(node)
        } finally {
            canvas.restoreToCount(saved)
        }
    }

    private fun buildEffect(p: GlassParams): RenderEffect? {
        if (Build.VERSION.SDK_INT >= 33) {
            val g = agsl ?: AgslGlass().also { agsl = it }
            return g.build(p)
        }
        // API 31-32: blur + colour matrix only, lens/dispersion are unavailable (same as the library).
        val st = p.style
        val blur = if (p.blur >= 1f) RenderEffect.createBlurEffect(p.blur, p.blur, Shader.TileMode.CLAMP) else null
        val cf = colorAdjust(st.saturation, st.contrast)?.let { RenderEffect.createColorFilterEffect(it) }
        return when {
            blur != null && cf != null -> RenderEffect.createChainEffect(cf, blur)
            blur != null -> blur
            else -> cf
        }
    }

    private fun colorAdjust(saturation: Float, contrast: Float): ColorFilter? {
        if (saturation == 1f && contrast == 1f) return null
        val m = ColorMatrix().apply { setSaturation(saturation) }
        val t = 0.5f * (1f - contrast) * 255f
        m.postConcat(ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, t,
            0f, contrast, 0f, 0f, t,
            0f, 0f, contrast, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )))
        return ColorMatrixColorFilter(m)
    }
}

@TargetApi(33)
internal class AgslGlass {
    private val shader = RuntimeShader(SRC)

    fun build(p: GlassParams): RenderEffect {
        val s = p.style
        val minDim = min(p.w, p.h).toFloat()
        val rn = (p.radius / minDim).coerceIn(0f, 0.5f)
        val boost = 1f + 0.4f * p.press                       // small extra lens while pressed
        val tintA = min(255, Color.alpha(s.tint) + (p.press * 30).toInt())

        shader.setFloatUniform("size", p.w.toFloat(), p.h.toFloat())
        shader.setFloatUniform("cornerRadii", rn, rn, rn, rn)
        shader.setFloatUniform("refraction", s.refraction)
        shader.setFloatUniform("curve", s.curve * boost)
        shader.setFloatUniform("edge", s.edge)
        shader.setColorUniform("tint", Color.argb(tintA, Color.red(s.tint), Color.green(s.tint), Color.blue(s.tint)))
        shader.setFloatUniform("saturation", s.saturation)
        shader.setFloatUniform("dispersion", s.dispersion)
        shader.setFloatUniform("contrast", s.contrast)

        val lens = RenderEffect.createRuntimeShaderEffect(shader, "content")
        return if (p.blur >= 1f) {
            RenderEffect.createChainEffect(
                lens, RenderEffect.createBlurEffect(p.blur, p.blur, Shader.TileMode.CLAMP)
            )
        } else lens
    }

    companion object {
        // Adapted from io.github.fletchmckee.liquid.internal.LiquidShader
        // Copyright 2025, Colin McKee. SPDX-License-Identifier: Apache-2.0
        private const val SRC = """
  uniform shader content;
  uniform float2 size;
  uniform float4 cornerRadii;
  uniform float refraction;
  uniform float curve;
  uniform float edge;
  layout(color) uniform half4 tint;
  uniform float saturation;
  uniform float dispersion;
  uniform float contrast;

  const float AA_WIDTH_PX = 1.5;

  float computeSdf(in float2 p, in float2 b, in half4 r) {
    r.xy = (p.x > 0.0) ? r.xy : r.zw;
    r.x = (p.y > 0.0) ? r.x : r.y;
    float2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
  }

  float2 computeSdfNormal(float2 pos, float2 shapeSize, half4 vr) {
    vr.xy = (pos.x > 0.0) ? vr.xy : vr.zw;
    vr.x = (pos.y > 0.0) ? vr.x : vr.y;
    float r = vr.x;
    float2 w = abs(pos) - (shapeSize - r);
    float2 s = float2(pos.x < 0.0 ? -1.0 : 1.0, pos.y < 0.0 ? -1.0 : 1.0);
    float g = max(w.x, w.y);
    float2 q = max(w, 0.0);
    float l = length(q);
    return s * ((g > 0.0) ? q / l : ((w.x > w.y) ? float2(1.0, 0.0) : float2(0.0, 1.0)));
  }

  half3 applyColorAdjustments(half3 color) {
    float lum = dot(color, half3(0.2126, 0.7152, 0.0722));
    color = saturate(mix(half3(lum), color, saturation));
    return saturate((color - 0.5) * contrast + 0.5);
  }

  half4 main(float2 fragCoord) {
    float minDimension = min(size.x, size.y);
    float2 center = size * 0.5;
    float2 shapeCoord = (fragCoord - center) / minDimension;
    float2 shapeSize = size / minDimension;
    float2 halfShapeSize = shapeSize * 0.5;
    half4 shapeVr = half4(cornerRadii);
    float shapeSdf = computeSdf(shapeCoord, halfShapeSize, shapeVr);

    float aaWidth = AA_WIDTH_PX / minDimension;
    if (shapeSdf > aaWidth) {
      return half4(0.0);
    }

    half4 lensVr = min(shapeVr * 1.5, half4(min(shapeSize.x, shapeSize.y) * 0.5));
    float2 sdfNormal = computeSdfNormal(shapeCoord, halfShapeSize, lensVr);

    half4 fragColor;
    float2 baseCoord = fragCoord;
    if (refraction > 0.0 && curve > 0.0) {
      float lensDepth = 1.0 - saturate(-shapeSdf / refraction);
      float distortion = 1.0 - sqrt(1.0 - lensDepth * lensDepth);
      float normalDisplacement = distortion * -curve * minDimension;
      baseCoord = fragCoord + normalDisplacement * sdfNormal;
    }

    if (dispersion > 0.0) {
      float2 distFromCenter = (fragCoord - center) / size;
      float2 aberration = dispersion * distFromCenter * distFromCenter * distFromCenter * minDimension;

      float2 coordR = baseCoord - aberration;
      float2 coordG = baseCoord;
      float2 coordB = baseCoord + aberration;

      float2 shapeCoordR = (coordR - center) / minDimension;
      float2 shapeCoordB = (coordB - center) / minDimension;
      bool validR = computeSdf(shapeCoordR, halfShapeSize, shapeVr) <= 0.0;
      bool validB = computeSdf(shapeCoordB, halfShapeSize, shapeVr) <= 0.0;

      half4 colorG = content.eval(coordG);
      half4 colorR = validR ? content.eval(coordR) : colorG;
      half4 colorB = validB ? content.eval(coordB) : colorG;
      fragColor = half4(colorR.r, colorG.g, colorB.b, colorG.a);
    } else {
      fragColor = content.eval(baseCoord);
    }

    if (fragColor.a <= 0.0) {
      fragColor = content.eval(fragCoord);
    }

    fragColor.rgb = applyColorAdjustments(fragColor.rgb);
    fragColor.rgb = mix(fragColor.rgb, tint.rgb, tint.a);

    float edgeSmooth = smoothstep(-edge, 0.0, shapeSdf);
    float2 lightDirection = float2(-0.15, -0.15);
    float nDotL = abs(dot(sdfNormal, lightDirection));
    float edgeLighting = edgeSmooth * nDotL;
    fragColor.rgb += edgeLighting;

    float aaAlpha = 1.0 - smoothstep(-aaWidth * 0.5, aaWidth * 0.5, shapeSdf);
    return fragColor * aaAlpha;
  }
"""
    }
}
