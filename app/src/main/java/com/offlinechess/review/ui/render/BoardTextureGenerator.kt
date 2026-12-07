package com.offlinechess.review.ui.render

import com.offlinechess.review.ui.BoardTheme
import com.offlinechess.review.ui.FrameStyle
import com.offlinechess.review.ui.SquareFinish
import com.offlinechess.review.ui.SquareMaterial
import java.util.stream.IntStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Procedurally grows a photographic-quality board texture (squares + optional mitred frame)
 * as a packed ARGB array. Every square is cut from its own virtual plank / slab so no two
 * squares share figure, exactly like a hand-inlaid tournament board.
 *
 * Output layout: (boardPx + 2 * framePx) squared. The playable 8x8 grid occupies the inner
 * [framePx, framePx + boardPx) region.
 */
object BoardTextureGenerator {

    fun render(theme: BoardTheme, boardPx: Int, framePx: Int = 0, parallel: Boolean = true): IntArray {
        val fpx = if (theme.frame == FrameStyle.NONE) 0 else framePx.coerceAtLeast(0)
        val total = boardPx + fpx * 2
        val out = IntArray(total * total)
        val noise = PerlinNoise(theme.seed)
        val sq = boardPx / 8f

        val rowJob = java.util.function.IntConsumer { y ->
            val rowBase = y * total
            for (x in 0 until total) {
                val bx = x - fpx
                val by = y - fpx
                out[rowBase + x] = if (bx in 0 until boardPx && by in 0 until boardPx) {
                    boardPixel(theme, noise, bx, by, boardPx, sq, fpx)
                } else {
                    framePixel(theme, noise, x, y, total, fpx)
                }
            }
        }
        if (parallel) IntStream.range(0, total).parallel().forEach(rowJob)
        else for (y in 0 until total) rowJob.accept(y)
        return out
    }

    // ---------------------------------------------------------------- squares

    private fun boardPixel(
        theme: BoardTheme,
        noise: PerlinNoise,
        x: Int,
        y: Int,
        boardPx: Int,
        sq: Float,
        framePx: Int
    ): Int {
        val col = min(7, (x / sq).toInt())
        val row = min(7, (y / sq).toInt())
        val isLight = ((col + row) and 1) == 0
        val finish = if (isLight) theme.light else theme.dark
        val lx = (x - col * sq) / sq
        val ly = (y - row * sq) / sq
        val sqIndex = row * 8 + col

        var c = when (finish.material) {
            SquareMaterial.FLAT -> flat(finish, noise, x, y, lx, ly, sqIndex)
            SquareMaterial.WOOD -> wood(finish, noise, lx, ly, sqIndex, isLight)
            SquareMaterial.MARBLE -> marble(finish, noise, lx, ly, sqIndex)
            SquareMaterial.BRUSHED_METAL -> brushed(finish, noise, lx, ly, sqIndex)
            SquareMaterial.STONE -> stone(finish, noise, x, y, lx, ly, sqIndex)
        }

        // Inlaid tile bevel: light catches top/left edges, bottom/right fall into shadow.
        if (theme.bevel) {
            val bw = max(1.2f, sq * 0.022f)
            val dl = lx * sq
            val dt = ly * sq
            val dr = (1f - lx) * sq
            val db = (1f - ly) * sq
            var f = 1f
            if (dt < bw) f += 0.10f * (1f - dt / bw)
            if (dl < bw) f += 0.07f * (1f - dl / bw)
            if (db < bw) f -= 0.13f * (1f - db / bw)
            if (dr < bw) f -= 0.10f * (1f - dr / bw)
            c = Argb.shade(c, f)
        }

        if (finish.material != SquareMaterial.FLAT) {
            // Key light from the upper-left with a gentle vignette.
            val nx = x / boardPx.toFloat()
            val ny = y / boardPx.toFloat()
            val key = 1.035f - 0.07f * (nx * 0.45f + ny * 0.55f)
            val dx = nx - 0.5f
            val dy = ny - 0.5f
            val vig = 1f - 0.10f * (dx * dx + dy * dy) * 2f
            c = Argb.shade(c, key * vig)

            if (theme.gloss > 0f) {
                // Broad diagonal lacquer reflection + faint secondary streak.
                val d = nx - ny
                val band = exp(-((d + 0.38f) * (d + 0.38f)) / 0.018f) * 0.11f +
                    exp(-((d + 0.05f) * (d + 0.05f)) / 0.004f) * 0.035f
                c = Argb.lerp(c, 0xFFFFFFFF.toInt(), band * theme.gloss)
            }
        }

        // Soft contact shadow cast by the frame lip onto the playing surface.
        if (framePx > 0) {
            val e = min(min(x, y), min(boardPx - 1 - x, boardPx - 1 - y)).toFloat()
            val sw = framePx * 0.42f
            if (e < sw) {
                val k = 1f - e / sw
                c = Argb.shade(c, 1f - 0.38f * k * k)
            }
        }
        return c
    }

    private fun flat(f: SquareFinish, n: PerlinNoise, px: Int, py: Int, lx: Float, ly: Float, sq: Int): Int {
        val grain = (hash01(px, py) - 0.5f) * 0.018f
        val cloud = n.fbm(lx * 1.6f + sq * 3.1f, ly * 1.6f + sq * 1.7f, 2) * 0.012f
        return Argb.shade(f.base, 1f + grain + cloud)
    }

    private fun wood(f: SquareFinish, n: PerlinNoise, lx: Float, ly: Float, sq: Int, isLight: Boolean): Int {
        val ox = hash01(sq, 11) * 97f
        val oy = hash01(sq, 23) * 89f
        // Parquet-style alternating grain direction with subtle natural plank angle.
        val ang = (if (isLight) 0f else (PI / 2).toFloat()) + (hash01(sq, 37) - 0.5f) * 0.045f
        val ca = cos(ang)
        val sa = sin(ang)
        val u = lx * ca + ly * sa   // along the grain
        val v = -lx * sa + ly * ca  // across the grain

        // Smooth elongated growth-ring warp (real quarter-sawn / crown-cut veneer).
        val ringFreq = 11.5f + hash01(sq, 41) * 6.5f
        val slowWarp = n.fbm(u * 0.55f + ox, v * 1.45f + oy, 3)
        val fineWarp = n.fbm(u * 1.4f + oy, v * 3.2f + ox, 2)
        val g = (v + slowWarp * 0.13f + fineWarp * 0.032f) * ringFreq
        val t = g - floor(g)
        // Delicate latewood ring: soft leading edge, smooth fade into earlywood.
        val late = smoothstep(0.02f, 0.18f, t) * (1f - smoothstep(0.26f, 0.78f, t))
        // Secondary faint micro-striation inside the wood grain.
        val subRing = sin((v + slowWarp * 0.11f) * ringFreq * 2.0f * PI.toFloat()) * 0.5f + 0.5f

        val fiber = n.noise(u * 5.5f + ox, v * 165f + oy)
        val fiber2 = n.noise(u * 2.1f + oy, v * 58f + ox)
        val pore = n.noise(u * 28f + ox, v * 280f + oy)
        // Subtle per-tile tonal variation like hand-matched marquetry squares.
        val tileTone = 1f + (hash01(sq, 53) - 0.5f) * 0.065f +
            n.fbm(lx * 1.1f + ox, ly * 1.1f + oy, 2) * 0.04f

        val grainWeight = (late * 0.42f + subRing * 0.12f + (fiber * 0.5f + 0.5f) * 0.11f) * f.intensity
        var c = Argb.lerp(f.base, f.accent, grainWeight)
        if (fiber2 > 0f) c = Argb.lerp(c, f.accent2, fiber2 * 0.26f * f.intensity)
        if (pore > 0.62f) {
            c = Argb.lerp(c, f.accent, ((pore - 0.62f) * 1.7f).coerceAtMost(0.38f) * f.intensity)
        }
        // Silky wood chatoyance across the grain.
        val chatoy = sin((u * 1.8f + slowWarp * 0.9f) * PI.toFloat()) * 0.025f
        return Argb.shade(c, tileTone + chatoy)
    }

    private fun marble(f: SquareFinish, n: PerlinNoise, lx: Float, ly: Float, sq: Int): Int {
        val ox = hash01(sq, 101) * 71f
        val oy = hash01(sq, 103) * 67f
        val ang = 0.45f + hash01(sq, 107) * 0.85f
        val ca = cos(ang)
        val sa = sin(ang)
        // Anisotropic coordinates flowing diagonally across the stone slab.
        val u = lx * ca + ly * sa
        val v = -lx * sa + ly * ca

        // Smooth domain-warped FBM produces organic flowing Italian marble veins (never jagged).
        val wx = n.fbm(u * 1.35f + ox, v * 1.35f + oy, 4)
        val wy = n.fbm(u * 1.35f + oy + 19.3f, v * 1.35f + ox + 7.1f, 4)
        val detailWarp = n.fbm((u + wx * 0.65f) * 2.8f + ox, (v + wy * 0.65f) * 2.8f + oy, 3)

        // Primary sweeping vein ribbon + soft translucent subsurface halo.
        val wave1 = sin((v * 2.15f + wx * 1.95f + detailWarp * 0.55f) * PI.toFloat())
        val veinHalo = (1f - abs(wave1)).pow(3.5f)
        val veinCore = (1f - abs(wave1)).pow(16f)

        // Secondary delicate cross-vein.
        val wave2 = sin(((v * 0.72f + u * 0.58f) * 3.4f + wy * 2.2f + detailWarp * 0.65f) * PI.toFloat())
        val fineVein = (1f - abs(wave2)).pow(22f)

        // Cloudy crystalline mineral body.
        val cloud = n.fbm((lx + wx * 0.3f) * 2.2f + ox, (ly + wy * 0.3f) * 2.2f + oy, 4) * 0.5f + 0.5f
        val haze = n.fbm(lx * 0.9f + oy, ly * 0.9f + ox, 2)

        var c = Argb.lerp(f.base, f.accent2, cloud * 0.36f * f.intensity)
        c = Argb.lerp(c, f.accent, (veinHalo * 0.22f + veinCore * 0.52f + fineVein * 0.34f) * f.intensity)
        return Argb.shade(c, 1f + haze * 0.032f)
    }

    private fun brushed(f: SquareFinish, n: PerlinNoise, lx: Float, ly: Float, sq: Int): Int {
        val ox = hash01(sq, 211) * 50f
        val oy = hash01(sq, 223) * 50f
        val streak = n.noise(lx * 2.4f + ox, ly * 220f + oy) * 0.55f +
            n.noise(lx * 1.0f + oy, ly * 78f + ox) * 0.45f
        var c = if (streak > 0f) Argb.lerp(f.base, f.accent, streak * 0.46f * f.intensity)
        else Argb.lerp(f.base, f.accent2, -streak * 0.46f * f.intensity)
        // Anisotropic satin sheen running along the brush direction.
        val sheen = exp(-((ly - 0.34f) * (ly - 0.34f)) / 0.045f) * 0.11f
        c = Argb.lerp(c, f.accent, sheen)
        val cloud = n.fbm(lx * 1.2f + ox, ly * 1.2f + oy, 2)
        return Argb.shade(c, 1f + cloud * 0.035f)
    }

    private fun stone(f: SquareFinish, n: PerlinNoise, px: Int, py: Int, lx: Float, ly: Float, sq: Int): Int {
        val ox = hash01(sq, 307) * 60f
        val oy = hash01(sq, 311) * 60f
        val wx = n.fbm(lx * 1.5f + ox, ly * 1.5f + oy, 3)
        val wy = n.fbm(lx * 1.5f + oy + 11.7f, ly * 1.5f + ox + 5.3f, 3)
        val m = n.fbm((lx + wx * 0.25f) * 2.6f + ox, (ly + wy * 0.25f) * 2.6f + oy, 4) * 0.5f + 0.5f
        var c = Argb.lerp(f.base, f.accent, m.pow(1.4f) * 0.72f * f.intensity)

        // Delicate mineral hair-vein flowing through polished dark obsidian/slate.
        val ang = 0.55f + hash01(sq, 317) * 0.7f
        val p = lx * cos(ang) + ly * sin(ang)
        val wave = sin((p * 2.2f + wx * 1.85f + wy * 0.55f) * PI.toFloat())
        val veinHalo = (1f - abs(wave)).pow(6f)
        val veinLine = (1f - abs(wave)).pow(26f)
        c = Argb.lerp(c, f.accent2, (veinHalo * 0.09f + veinLine * 0.28f) * f.intensity)
        // Subtle fine crystalline grain (never distracting starry dots).
        val micro = (hash01(px * 3 + sq, py * 5 + sq) - 0.5f) * 0.018f
        return Argb.shade(c, 1f + micro)
    }

    // ---------------------------------------------------------------- frame

    private fun framePixel(theme: BoardTheme, n: PerlinNoise, x: Int, y: Int, total: Int, fpx: Int): Int {
        val dl = x
        val dr = total - 1 - x
        val dt = y
        val db = total - 1 - y
        val m = min(min(dl, dr), min(dt, db))
        // 0 = top, 1 = right, 2 = bottom, 3 = left (mitred at 45° corners)
        val side = when (m) {
            dt -> 0
            dr -> 1
            db -> 2
            else -> 3
        }
        val across = m / fpx.toFloat() // 0 outer edge -> 1 inner edge
        val along = (if (side == 0 || side == 2) x else y) / fpx.toFloat()

        val outer = theme.frameOuterArgb.toInt()
        val inner = theme.frameInnerArgb.toInt()
        val inlay = theme.frameInlayArgb.toInt()

        var c = when (theme.frame) {
            FrameStyle.WOOD -> {
                val g = (across * 2.2f + n.fbm(along * 0.35f + side * 9f, across * 1.4f, 3) * 0.9f) * 3.1f
                val t = g - floor(g)
                val late = smoothstep(0f, 0.12f, t) * (1f - smoothstep(0.3f, 0.95f, t))
                val fiber = n.noise(along * 1.2f + side * 5f, across * 26f) * 0.5f + 0.5f
                Argb.lerp(inner, outer, late * 0.6f + fiber * 0.2f)
            }
            FrameStyle.STONE -> {
                val turb = n.turbulence(along * 0.4f + side * 7f, across * 0.9f, 4)
                val vein = (1f - abs(sin((along * 0.25f + turb * 2.4f) * PI.toFloat()))).pow(12f)
                Argb.lerp(Argb.lerp(outer, inner, n.fbm(along * 0.5f, across * 0.8f + side, 3) * 0.5f + 0.5f), inlay, vein * 0.35f)
            }
            FrameStyle.METAL -> {
                val streak = n.noise(along * 0.15f + side * 3f, across * 9f + along * 0.02f)
                Argb.lerp(outer, inner, 0.55f + streak * 0.45f)
            }
            FrameStyle.NONE -> outer
        }

        // Raised moulding profile, lit from the upper-left.
        val profile = 0.82f + 0.30f * sin(PI.toFloat() * across.coerceIn(0f, 1f))
        val sideLight = when (side) { 0 -> 1.12f; 3 -> 1.06f; 1 -> 0.9f; else -> 0.84f }
        c = Argb.shade(c, profile * sideLight)

        // Fine precious-metal inlay line.
        if (across in 0.58f..0.70f) {
            val k = 1f - abs(across - 0.64f) / 0.06f
            c = Argb.lerp(c, Argb.shade(inlay, sideLight), smoothstep(0f, 0.45f, k) * 0.92f)
        }
        // Crisp outer arris highlight / shadow.
        if (across < 0.07f) {
            c = if (side == 0 || side == 3) Argb.lerp(c, 0xFFFFFFFF.toInt(), 0.18f) else Argb.shade(c, 0.75f)
        }
        // Step down into the playing field.
        if (across > 0.9f) c = Argb.shade(c, 1f - (across - 0.9f) * 3.2f)
        return c
    }
}
