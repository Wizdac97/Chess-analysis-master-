package com.offlinechess.review.ui.render

/**
 * Platform-neutral vector primitives used by the premium piece artwork.
 *
 * Artwork is authored once against [RenderSurface] and rasterised on-device through
 * an android.graphics backed surface (see AndroidRenderSurface). Keeping this layer free
 * of Android/Compose types lets the exact same artwork be previewed and regression-checked
 * off-device.
 */
class VPath {
    sealed class Cmd {
        data class Move(val x: Float, val y: Float) : Cmd()
        data class Line(val x: Float, val y: Float) : Cmd()
        data class Quad(val x1: Float, val y1: Float, val x: Float, val y: Float) : Cmd()
        data class Cubic(
            val x1: Float, val y1: Float,
            val x2: Float, val y2: Float,
            val x: Float, val y: Float
        ) : Cmd()
        object Close : Cmd()
    }

    val commands = ArrayList<Cmd>()

    var minX = Float.MAX_VALUE; private set
    var minY = Float.MAX_VALUE; private set
    var maxX = -Float.MAX_VALUE; private set
    var maxY = -Float.MAX_VALUE; private set

    val width: Float get() = maxX - minX
    val height: Float get() = maxY - minY
    val centerX: Float get() = (minX + maxX) / 2f

    private fun track(x: Float, y: Float) {
        if (x < minX) minX = x
        if (x > maxX) maxX = x
        if (y < minY) minY = y
        if (y > maxY) maxY = y
    }

    fun moveTo(x: Float, y: Float) = apply { commands += Cmd.Move(x, y); track(x, y) }
    fun lineTo(x: Float, y: Float) = apply { commands += Cmd.Line(x, y); track(x, y) }
    fun quadTo(x1: Float, y1: Float, x: Float, y: Float) = apply {
        commands += Cmd.Quad(x1, y1, x, y); track(x, y)
    }
    fun cubicTo(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = apply {
        commands += Cmd.Cubic(x1, y1, x2, y2, x, y); track(x, y)
    }
    fun close() = apply { commands += Cmd.Close }

    companion object {
        private const val K = 0.5522848f

        fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): VPath = VPath().apply {
            moveTo(cx + rx, cy)
            cubicTo(cx + rx, cy + ry * K, cx + rx * K, cy + ry, cx, cy + ry)
            cubicTo(cx - rx * K, cy + ry, cx - rx, cy + ry * K, cx - rx, cy)
            cubicTo(cx - rx, cy - ry * K, cx - rx * K, cy - ry, cx, cy - ry)
            cubicTo(cx + rx * K, cy - ry, cx + rx, cy - ry * K, cx + rx, cy)
            close()
        }

        fun circle(cx: Float, cy: Float, r: Float): VPath = ellipse(cx, cy, r, r)

        fun roundRect(x0: Float, y0: Float, x1: Float, y1: Float, r: Float): VPath = VPath().apply {
            val rr = minOf(r, (x1 - x0) / 2f, (y1 - y0) / 2f)
            moveTo(x0 + rr, y0)
            lineTo(x1 - rr, y0)
            cubicTo(x1 - rr + rr * K, y0, x1, y0 + rr - rr * K, x1, y0 + rr)
            lineTo(x1, y1 - rr)
            cubicTo(x1, y1 - rr + rr * K, x1 - rr + rr * K, y1, x1 - rr, y1)
            lineTo(x0 + rr, y1)
            cubicTo(x0 + rr - rr * K, y1, x0, y1 - rr + rr * K, x0, y1 - rr)
            lineTo(x0, y0 + rr)
            cubicTo(x0, y0 + rr - rr * K, x0 + rr - rr * K, y0, x0 + rr, y0)
            close()
        }

        /** Turned "torus" ring in profile: a fully rounded horizontal pill. */
        fun pill(x0: Float, y0: Float, x1: Float, y1: Float): VPath =
            roundRect(x0, y0, x1, y1, (y1 - y0) / 2f)
    }
}

/**
 * Builds a perfectly symmetric lathe-turned silhouette from its right-hand profile.
 * The profile starts on the centre line at the top and walks down the right side,
 * finishing back on the centre line at the bottom. The left side is mirrored around [axis].
 */
class LatheBuilder(private val axis: Float = 50f) {
    private sealed class Seg {
        abstract val x0: Float
        abstract val y0: Float
        abstract val x: Float
        abstract val y: Float

        data class L(override val x0: Float, override val y0: Float, override val x: Float, override val y: Float) : Seg()
        data class C(
            override val x0: Float, override val y0: Float,
            val x1: Float, val y1: Float, val x2: Float, val y2: Float,
            override val x: Float, override val y: Float
        ) : Seg()
    }

    private val segs = ArrayList<Seg>()
    private var cx = axis
    private var cy = 0f

    fun start(y: Float) = apply { cx = axis; cy = y }
    fun line(x: Float, y: Float) = apply { segs += Seg.L(cx, cy, x, y); cx = x; cy = y }
    fun curve(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) = apply {
        segs += Seg.C(cx, cy, x1, y1, x2, y2, x, y); cx = x; cy = y
    }

    fun build(): VPath {
        val first = segs.first()
        val p = VPath().moveTo(first.x0, first.y0)
        for (s in segs) when (s) {
            is Seg.L -> p.lineTo(s.x, s.y)
            is Seg.C -> p.cubicTo(s.x1, s.y1, s.x2, s.y2, s.x, s.y)
        }
        fun m(x: Float) = 2f * axis - x
        for (s in segs.asReversed()) when (s) {
            is Seg.L -> p.lineTo(m(s.x0), s.y0)
            is Seg.C -> p.cubicTo(m(s.x2), s.y2, m(s.x1), s.y1, m(s.x0), s.y0)
        }
        return p.close()
    }
}

sealed class VPaint {
    data class Solid(val argb: Int) : VPaint()

    class Linear(
        val x0: Float, val y0: Float, val x1: Float, val y1: Float,
        val colors: IntArray, val stops: FloatArray
    ) : VPaint()

    class Radial(
        val cx: Float, val cy: Float, val radius: Float,
        val colors: IntArray, val stops: FloatArray
    ) : VPaint()
}

/** Minimal immediate-mode drawing contract implemented per platform. */
interface RenderSurface {
    fun save()
    fun restore()
    fun translate(dx: Float, dy: Float)
    fun scale(sx: Float, sy: Float)
    fun rotate(degrees: Float, px: Float, py: Float)
    fun clipPath(path: VPath)
    fun fill(path: VPath, paint: VPaint)
    fun stroke(path: VPath, width: Float, paint: VPaint)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, width: Float, argb: Int)
}

/** Small ARGB helpers shared by the procedural generators. */
object Argb {
    fun a(c: Int) = (c ushr 24) and 0xFF
    fun r(c: Int) = (c shr 16) and 0xFF
    fun g(c: Int) = (c shr 8) and 0xFF
    fun b(c: Int) = c and 0xFF

    fun of(a: Int, r: Int, g: Int, b: Int): Int =
        (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    fun withAlpha(c: Int, alpha: Float): Int =
        (c and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt() shl 24)

    fun lerp(c0: Int, c1: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        return of(
            (a(c0) + (a(c1) - a(c0)) * k).toInt(),
            (r(c0) + (r(c1) - r(c0)) * k).toInt(),
            (g(c0) + (g(c1) - g(c0)) * k).toInt(),
            (b(c0) + (b(c1) - b(c0)) * k).toInt()
        )
    }

    fun shade(c: Int, factor: Float): Int = of(
        a(c),
        (r(c) * factor).toInt(),
        (g(c) * factor).toInt(),
        (b(c) * factor).toInt()
    )
}
