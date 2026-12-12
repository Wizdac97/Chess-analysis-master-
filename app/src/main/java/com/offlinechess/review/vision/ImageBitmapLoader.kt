package com.offlinechess.review.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedScanBitmap(
    val bitmap: Bitmap,
    val pixelImage: PixelImage
)

/**
 * Memory-safe downscaled Android Bitmap loader and PixelImage converter for
 * screenshots and camera photos shared or chosen via Android Photo Picker.
 */
object ImageBitmapLoader {

    private const val MAX_WORKING_DIMENSION = 1600

    fun loadScaledFromUri(context: Context, uri: Uri): LoadedScanBitmap? = try {
        loadScaledFromUriInternal(context, uri)
    } catch (_: Throwable) {
        null
    }

    private fun loadScaledFromUriInternal(context: Context, uri: Uri): LoadedScanBitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW / sampleSize, rawH / sampleSize) > MAX_WORKING_DIMENSION * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = readExifOrientation(context, uri)
        val oriented = applyExifOrientation(decoded, orientation)

        val currentMax = max(oriented.width, oriented.height)
        val finalBitmap = if (currentMax > MAX_WORKING_DIMENSION) {
            val scale = MAX_WORKING_DIMENSION.toFloat() / currentMax.toFloat()
            val dstW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
            val dstH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(oriented, dstW, dstH, true)
            if (scaled !== oriented) oriented.recycle()
            scaled
        } else {
            oriented
        }

        val argbBitmap = if (finalBitmap.config != Bitmap.Config.ARGB_8888) {
            val copy = finalBitmap.copy(Bitmap.Config.ARGB_8888, false)
            finalBitmap.recycle()
            copy ?: return null
        } else {
            finalBitmap
        }

        val w = argbBitmap.width
        val h = argbBitmap.height
        val pixels = IntArray(w * h)
        argbBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        return LoadedScanBitmap(
            bitmap = argbBitmap,
            pixelImage = PixelImage(width = w, height = h, argb = pixels)
        )
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }
}
