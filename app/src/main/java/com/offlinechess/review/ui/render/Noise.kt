package com.offlinechess.review.ui.render

import kotlin.math.abs
import kotlin.math.floor

/**
 * Deterministic, allocation-free 2D gradient (Perlin) noise and fractal helpers used
 * to grow wood grain, marble veining, brushed metal and stone mottling procedurally.
 */
class PerlinNoise(seed: Int) {
    private val perm = IntArray(512)

    init {
        val p = IntArray(256) { it }
        var s = seed.toLong() * 6364136223846793005L + 1442695040888963407L
        for (i in 255 downTo 1) {
            s = s * 6364136223846793005L + 1442695040888963407L
            val j = ((s ushr 33) % (i + 1)).toInt()
            val t = p[i]; p[i] = p[j]; p[j] = t
        }
        for (i in 0 until 512) perm[i] = p[i and 255]
    }

    private fun fade(t: Float) = t * t * t * (t * (t * 6f - 15f) + 10f)

    private fun grad(hash: Int, x: Float, y: Float): Float = when (hash and 7) {
        0 -> x + y
        1 -> -x + y
        2 -> x - y
        3 -> -x - y
        4 -> x
        5 -> -x
        6 -> y
        else -> -y
    }

    /** Returns noise in roughly [-1, 1]. */
    fun noise(x: Float, y: Float): Float {
        val fx = floor(x)
        val fy = floor(y)
        val xi = fx.toInt() and 255
        val yi = fy.toInt() and 255
        val xf = x - fx
        val yf = y - fy
        val u = fade(xf)
        val v = fade(yf)
        val aa = perm[perm[xi] + yi]
        val ab = perm[perm[xi] + yi + 1]
        val ba = perm[perm[xi + 1] + yi]
        val bb = perm[perm[xi + 1] + yi + 1]
        val x1 = grad(aa, xf, yf) + u * (grad(ba, xf - 1f, yf) - grad(aa, xf, yf))
        val x2 = grad(ab, xf, yf - 1f) + u * (grad(bb, xf - 1f, yf - 1f) - grad(ab, xf, yf - 1f))
        return (x1 + v * (x2 - x1)) * 0.7071f * 1.41f
    }

    fun fbm(x: Float, y: Float, octaves: Int, lacunarity: Float = 2.03f, gain: Float = 0.5f): Float {
        var sum = 0f
        var amp = 1f
        var fx = x
        var fy = y
        var norm = 0f
        for (o in 0 until octaves) {
            sum += noise(fx, fy) * amp
            norm += amp
            amp *= gain
            fx *= lacunarity
            fy *= lacunarity
        }
        return sum / norm
    }

    fun turbulence(x: Float, y: Float, octaves: Int): Float {
        var sum = 0f
        var amp = 1f
        var fx = x
        var fy = y
        var norm = 0f
        for (o in 0 until octaves) {
            sum += abs(noise(fx, fy)) * amp
            norm += amp
            amp *= 0.5f
            fx *= 2.07f
            fy *= 2.07f
        }
        return sum / norm
    }
}

internal fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun hash01(a: Int, b: Int): Float {
    var h = a * 374761393 + b * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7FFFFFFF) / 2147483647f
}
