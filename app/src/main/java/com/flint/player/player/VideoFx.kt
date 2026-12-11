// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.player

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import kotlin.math.cos
import kotlin.math.sin

/**
 * Picture adjustments for the video. Every value is stored in the units the sheet shows:
 * percent for brightness / contrast / saturation, degrees for hue, a plain factor for gamma.
 */
@Immutable
data class ColorAdjust(
    /** -100..100, 0 = unchanged */
    val brightness: Int = 0,
    /** 50..200 percent, 100 = unchanged */
    val contrast: Int = 100,
    /** 0..200 percent, 100 = unchanged, 0 = black and white */
    val saturation: Int = 100,
    /** 0.5..2.0, 1 = unchanged, higher = brighter mid-tones */
    val gamma: Float = 1f,
    /** -180..180 degrees, 0 = unchanged */
    val hue: Int = 0,
    /** -100..100, negative = cooler (blue), positive = warmer (orange) */
    val warmth: Int = 0,
    /** -100..100, negative = green, positive = magenta */
    val tint: Int = 0,
    /** 0..100 percent of a sepia tone */
    val sepia: Int = 0,
    /** Negative picture */
    val invert: Boolean = false,
    /** 0..100, edge sharpening (Android 13+) */
    val sharpen: Int = 0,
    /** 0 = off, 2..16 colour levels per channel (Android 13+) */
    val posterize: Int = 0
) {
    val isDefault: Boolean get() = this == ColorAdjust()
}

/**
 * Draws the adjustments on the video. libVLC's own "adjust" filter can't be driven live from
 * Java, so the video is shown in a TextureView while an adjustment is active, and the GPU
 * colors it as Android draws it:
 *  - Android 13+: one small AGSL shader does brightness, contrast, saturation, hue and gamma.
 *  - Older: a color matrix does everything except gamma (a curve can't be a matrix).
 * This also works with hardware decoding, where libVLC's CPU filters can't touch the picture.
 */
internal object VideoFx {

    /** Gamma, sharpen and posterize need the shader path. */
    val gammaSupported: Boolean get() = Build.VERSION.SDK_INT >= 33
    val shaderSupported: Boolean get() = gammaSupported

    fun findTexture(root: View): TextureView? {
        if (root is TextureView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findTexture(root.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    /**
     * Shows either the video SurfaceView (with its subtitle layer) or the TextureView and hides
     * the other, so the unused one doesn't sit on top of the picture.
     */
    fun showSurface(root: View, texture: Boolean) {
        when (root) {
            is TextureView -> root.visibility = if (texture) View.VISIBLE else View.GONE
            is SurfaceView -> root.visibility = if (texture) View.GONE else View.VISIBLE
            is ViewGroup -> for (i in 0 until root.childCount) showSurface(root.getChildAt(i), texture)
            else -> Unit
        }
    }

    fun apply(root: View, adjust: ColorAdjust) {
        val texture = findTexture(root) ?: return
        runCatching {
            when {
                adjust.isDefault -> clear(texture)
                Build.VERSION.SDK_INT >= 33 -> Agsl.apply(texture, adjust)
                else -> {
                    val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix(adjust)) }
                    texture.setLayerPaint(paint)
                }
            }
        }
    }

    private fun clear(texture: TextureView) {
        texture.setLayerPaint(null)
        if (Build.VERSION.SDK_INT >= 33) texture.setRenderEffect(null)
    }

    // ---------- Color matrix (4x5, translate column in 0..255 like android.graphics.ColorMatrix) ----------

    internal fun matrix(a: ColorAdjust): ColorMatrix {
        val m = ColorMatrix()
        if (a.hue != 0) m.postConcat(hueMatrix(a.hue))
        m.postConcat(ColorMatrix().apply { setSaturation(a.saturation / 100f) })

        if (a.sepia > 0) {
            val t = a.sepia / 100f
            val s = floatArrayOf(
                0.393f, 0.769f, 0.189f,
                0.349f, 0.686f, 0.168f,
                0.272f, 0.534f, 0.131f
            )
            val arr = FloatArray(20)
            for (row in 0 until 3) for (col in 0 until 3) {
                arr[row * 5 + col] = s[row * 3 + col] * t + (if (row == col) 1f - t else 0f)
            }
            arr[18] = 1f
            m.postConcat(ColorMatrix(arr))
        }

        if (a.warmth != 0 || a.tint != 0) {
            // Warmth pushes red up and blue down; tint moves green against magenta
            val w = a.warmth / 100f * 0.25f
            val g = 1f - a.tint / 100f * 0.25f
            m.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        1f + w, 0f, 0f, 0f, 0f,
                        0f, g, 0f, 0f, 0f,
                        0f, 0f, 1f - w, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        if (a.invert) {
            m.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }

        // out = (in - 0.5) * contrast + 0.5 + brightness, written as scale and offset
        val k = a.contrast / 100f
        val b = a.brightness / 100f * 0.4f
        val t = 255f * (0.5f - 0.5f * k + b)
        m.postConcat(
            ColorMatrix(
                floatArrayOf(
                    k, 0f, 0f, 0f, t,
                    0f, k, 0f, 0f, t,
                    0f, 0f, k, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        return m
    }

    /** Rotates the colors around the gray axis. */
    private fun hueMatrix(degrees: Int): ColorMatrix {
        val r = Math.toRadians(degrees.toDouble())
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return ColorMatrix(
            floatArrayOf(
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }

    // ---------- Android 13+: one shader for everything, gamma included ----------

    @RequiresApi(33)
    private object Agsl {
        private const val SOURCE = """
            uniform shader image;
            uniform half4 mr;
            uniform half4 mg;
            uniform half4 mb;
            uniform half gammaInv;
            uniform half sharpen;
            uniform half levels;
            half4 main(float2 xy) {
                half4 c = image.eval(xy);
                half3 p = c.rgb;
                if (sharpen > 0.0) {
                    // Unsharp mask from the four neighbours
                    half3 n = image.eval(xy + float2(1.0, 0.0)).rgb + image.eval(xy - float2(1.0, 0.0)).rgb
                            + image.eval(xy + float2(0.0, 1.0)).rgb + image.eval(xy - float2(0.0, 1.0)).rgb;
                    p = p + sharpen * (4.0 * p - n);
                }
                half3 q = half3(dot(p, mr.rgb) + mr.a, dot(p, mg.rgb) + mg.a, dot(p, mb.rgb) + mb.a);
                q = clamp(q, 0.0, 1.0);
                q = pow(q, half3(gammaInv));
                if (levels > 1.0) {
                    q = floor(q * (levels - 1.0) + 0.5) / (levels - 1.0);
                }
                return half4(q, c.a);
            }
        """

        // Compiling the shader is the slow part: do it once, then only change its numbers
        private var shader: RuntimeShader? = null

        fun apply(texture: TextureView, a: ColorAdjust) {
            val m = matrix(a).array
            val s = shader ?: RuntimeShader(SOURCE).also { shader = it }
            // The matrix translate column is 0..255, the shader works in 0..1
            s.setFloatUniform("mr", m[0], m[1], m[2], m[4] / 255f)
            s.setFloatUniform("mg", m[5], m[6], m[7], m[9] / 255f)
            s.setFloatUniform("mb", m[10], m[11], m[12], m[14] / 255f)
            s.setFloatUniform("gammaInv", 1f / a.gamma.coerceIn(0.1f, 5f))
            s.setFloatUniform("sharpen", a.sharpen / 100f * 0.8f)
            s.setFloatUniform("levels", if (a.posterize >= 2) a.posterize.toFloat() else 0f)
            texture.setLayerPaint(null)
            texture.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s, "image"))
        }
    }
}
