package com.wisenhance.app.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

object ImageStore {

    /**
     * Long edge of the decoded photo. The engine tiles whatever it gets, so this
     * is a memory cap rather than a quality cap: 4096² × 4 = 67 MB of source
     * bitmap, and the tiled pass keeps the real detail the old 2048 cap threw
     * away.
     */
    private const val MAX_EDGE = 4096

    /** Long edge of the bitmap handed to Compose — a texture, not a file. */
    private const val PREVIEW_EDGE = 1600

    /** Decodes a picked image, applies EXIF rotation and caps the long edge. */
    fun load(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(resolver, uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalArgumentException("That file is not a readable image.")
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_EDGE)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = open(resolver, uri).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        } ?: throw IllegalArgumentException("That image could not be decoded.")

        val rotation = try {
            open(resolver, uri).use { readRotation(it) }
        } catch (_: Exception) {
            0f
        }
        val upright = if (rotation == 0f) decoded else rotate(decoded, rotation)
        return scaleToMax(upright, MAX_EDGE)
    }

    /** inSampleSize only halves, so the decoded bitmap can still overshoot. */
    private fun scaleToMax(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxEdge) return source
        val factor = maxEdge.toFloat() / longest
        val targetWidth = (source.width * factor).roundToInt().coerceAtLeast(1)
        val targetHeight = (source.height * factor).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        if (scaled !== source) source.recycle()
        return scaled
    }

    /**
     * Display copy for Compose. An 8192 px result is a 256 MB texture: the
     * first draw uploads all of it and every slider frame samples from VRAM
     * that does not fit the cache, which is the stutter. The UI draws this
     * copy instead; save and share keep the full bitmap.
     *
     * Halves first, then does the final resize — a single pass from 8192 to
     * 1600 aliases badly on a comparison slider.
     */
    fun preview(bitmap: Bitmap, maxEdge: Int = PREVIEW_EDGE): Bitmap {
        var current = bitmap
        while (maxOf(current.width, current.height) / 2 >= maxEdge) {
            val half = Bitmap.createScaledBitmap(
                current,
                (current.width / 2).coerceAtLeast(1),
                (current.height / 2).coerceAtLeast(1),
                true,
            )
            if (current !== bitmap) current.recycle()
            current = half
        }
        val longest = maxOf(current.width, current.height)
        val result = if (longest <= maxEdge) {
            current
        } else {
            val factor = maxEdge.toFloat() / longest
            Bitmap.createScaledBitmap(
                current,
                (current.width * factor).roundToInt().coerceAtLeast(1),
                (current.height * factor).roundToInt().coerceAtLeast(1),
                true,
            )
        }
        if (result !== current && current !== bitmap) current.recycle()
        return result
    }

    private fun open(
        resolver: android.content.ContentResolver,
        uri: Uri,
    ): InputStream = resolver.openInputStream(uri)
        ?: throw IllegalArgumentException("Cannot open that image.")


    private fun sampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= maxEdge && h / 2 >= maxEdge) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    private fun readRotation(stream: InputStream): Float = try {
        when (
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Exception) {
        0f
    }

    private fun rotate(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (rotated !== source) source.recycle()
        return rotated
    }

    /** Saves into Pictures/Wisenhance and returns the resulting uri. */
    fun saveToGallery(context: Context, bitmap: Bitmap, displayName: String, format: String): Uri {
        val jpeg = format == "jpg"
        val extension = if (jpeg) "jpg" else "png"
        val mime = if (jpeg) "image/jpeg" else "image/png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.$extension")
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Wisenhance")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create the gallery entry.")
            resolver.openOutputStream(uri).use { stream ->
                requireNotNull(stream) { "Could not open the gallery file." }
                bitmap.compress(compressFormat(jpeg), compressQuality(jpeg), stream)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        }

        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Wisenhance")
        if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("Could not create Pictures/Wisenhance.")
        val file = File(dir, "$displayName.$extension")
        FileOutputStream(file).use { stream ->
            bitmap.compress(compressFormat(jpeg), compressQuality(jpeg), stream)
        }
        android.media.MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
        @Suppress("DEPRECATION")
        return Uri.fromFile(file)
    }

    /** Writes a shareable copy into cache and returns its content uri. */
    fun shareableCopy(context: Context, bitmap: Bitmap, displayName: String, format: String): Uri {
        val jpeg = format == "jpg"
        val extension = if (jpeg) "jpg" else "png"
        val dir = File(context.cacheDir, "shared")
        if (!dir.exists()) dir.mkdirs()
        dir.listFiles()?.forEach { if (it.lastModified() < System.currentTimeMillis() - 86_400_000L) it.delete() }
        val file = File(dir, "$displayName.$extension")
        FileOutputStream(file).use { stream ->
            bitmap.compress(compressFormat(jpeg), compressQuality(jpeg), stream)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun compressFormat(jpeg: Boolean): Bitmap.CompressFormat =
        if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG

    /** PNG ignores the quality argument; 95 is visually lossless for JPEG. */
    private fun compressQuality(jpeg: Boolean): Int = if (jpeg) 95 else 100
}
