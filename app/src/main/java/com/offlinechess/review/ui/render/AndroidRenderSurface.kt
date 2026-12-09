package com.offlinechess.review.ui.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.offlinechess.review.ui.BoardTheme

/**
 * Android Canvas implementation of [RenderSurface] used to rasterize [PieceArtwork]
 * onto high-DPI offscreen bitmaps (for zero-jank 120Hz physics animations) or directly
 * into a Compose DrawScope's nativeCanvas.
 */
class AndroidRenderSurface(private val canvas: Canvas) : RenderSurface {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        isDither = true
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
    }

    private fun toAndroidPath(p: VPath): Path {
        val out = Path()
        for (c in p.commands) when (c) {
            is VPath.Cmd.Move -> out.moveTo(c.x, c.y)
            is VPath.Cmd.Line -> out.lineTo(c.x, c.y)
            is VPath.Cmd.Quad -> out.quadTo(c.x1, c.y1, c.x, c.y)
            is VPath.Cmd.Cubic -> out.cubicTo(c.x1, c.y1, c.x2, c.y2, c.x, c.y)
            is VPath.Cmd.Close -> out.close()
        }
        return out
    }

    private fun applyPaint(target: Paint, vpaint: VPaint) {
        when (vpaint) {
            is VPaint.Solid -> {
                target.shader = null
                target.color = vpaint.argb
            }
            is VPaint.Linear -> {
                val dx = vpaint.x1 - vpaint.x0
                val dy = vpaint.y1 - vpaint.y0
                if (dx * dx + dy * dy < 1e-4f) {
                    target.shader = null
                    target.color = vpaint.colors.first()
                } else {
                    target.color = 0xFFFFFFFF.toInt()
                    target.shader = LinearGradient(
                        vpaint.x0, vpaint.y0, vpaint.x1, vpaint.y1,
                        vpaint.colors, vpaint.stops, Shader.TileMode.CLAMP
                    )
                }
            }
            is VPaint.Radial -> {
                target.color = 0xFFFFFFFF.toInt()
                target.shader = RadialGradient(
                    vpaint.cx, vpaint.cy, vpaint.radius.coerceAtLeast(0.1f),
                    vpaint.colors, vpaint.stops, Shader.TileMode.CLAMP
                )
            }
        }
    }

    override fun save() {
        canvas.save()
    }

    override fun restore() {
        canvas.restore()
    }

    override fun translate(dx: Float, dy: Float) {
        canvas.translate(dx, dy)
    }

    override fun scale(sx: Float, sy: Float) {
        canvas.scale(sx, sy)
    }

    override fun rotate(degrees: Float, px: Float, py: Float) {
        canvas.rotate(degrees, px, py)
    }

    override fun clipPath(path: VPath) {
        canvas.clipPath(toAndroidPath(path))
    }

    override fun fill(path: VPath, paint: VPaint) {
        applyPaint(fillPaint, paint)
        canvas.drawPath(toAndroidPath(path), fillPaint)
    }

    override fun stroke(path: VPath, width: Float, paint: VPaint) {
        applyPaint(strokePaint, paint)
        strokePaint.strokeWidth = width
        canvas.drawPath(toAndroidPath(path), strokePaint)
    }

    override fun line(x0: Float, y0: Float, x1: Float, y1: Float, width: Float, argb: Int) {
        strokePaint.shader = null
        strokePaint.color = argb
        strokePaint.strokeWidth = width
        canvas.drawLine(x0, y0, x1, y1, strokePaint)
    }
}

/**
 * Bounded in-memory cache of procedurally generated board textures ([BoardTextureGenerator]).
 * Textures are computed once per (theme, boardPx, framePx) off the main thread and reused
 * immediately on every frame and theme revisit.
 */
object BoardTextureCache {
    private data class Key(val theme: BoardTheme, val boardPx: Int, val framePx: Int)
    private const val MAX_CACHE_KB = 16 * 1024 // 16 MiB cap across board previews & active board

    private val cache = object : LruCache<Key, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: Key, value: ImageBitmap): Int {
            val bytes = value.width.toLong() * value.height.toLong() * 4L
            return (bytes / 1024L).toInt().coerceAtLeast(1)
        }
    }

    fun getCached(theme: BoardTheme, boardPx: Int, framePx: Int): ImageBitmap? {
        val fpx = if (theme.hasFrame) framePx else 0
        return synchronized(cache) { cache.get(Key(theme, boardPx, fpx)) }
    }

    fun clear() {
        synchronized(cache) { cache.evictAll() }
    }

    fun getOrRender(theme: BoardTheme, boardPx: Int, framePx: Int): ImageBitmap {
        val fpx = if (theme.hasFrame) framePx else 0
        val key = Key(theme, boardPx, fpx)
        synchronized(cache) {
            cache.get(key)?.let { return it }
        }

        val total = boardPx + fpx * 2
        val pixels = BoardTextureGenerator.render(
            theme = theme,
            boardPx = boardPx,
            framePx = fpx,
            parallel = boardPx >= 384
        )
        val bmp = Bitmap.createBitmap(total, total, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, total, 0, 0, total, total)
        val image = bmp.asImageBitmap()
        synchronized(cache) {
            cache.put(key, image)
        }
        return image
    }
}
