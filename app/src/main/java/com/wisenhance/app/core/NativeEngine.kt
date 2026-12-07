package com.wisenhance.app.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.kaminari.imagine.Engine
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EngineUnavailableException(message: String) : Exception(message)

/**
 * Wraps the shipped libengine_jni.so. One model stays resident at a time, so
 * every call is serialised on a mutex.
 *
 * The engine is fed 512 px tiles with a 32 px halo instead of one big image.
 * Every tile carries real context across its border, so the copy inside the
 * halo has no seam, and the per-tile byte[] stays at a few megabytes no matter
 * how large the photo is. The finished canvas is capped at 8192 px because that
 * is the largest bitmap this app can hold, and each tile is drawn into it at
 * its global position — the grid is computed from the source size, so adjacent
 * tiles land on the same pixel boundary.
 */
object NativeEngine {

    private val bridge = Engine()
    private val lock = Mutex()

    @Volatile
    private var gpuReady = false

    val available: Boolean
        get() = Engine.load()

    fun gpuCount(): Int = try {
        if (available) bridge.gpuCount() else 0
    } catch (t: Throwable) {
        0
    }

    /** Any object exposing `fun onProgress(Float)` is a valid native sink. */
    private class ProgressSink(private val callback: (Float) -> Unit) {
        @Suppress("unused", "UNUSED_PARAMETER")
        fun onProgress(fraction: Float) {
            callback(fraction)
        }
    }

    suspend fun enhance(
        context: Context,
        bitmap: Bitmap,
        model: DeviceModel,
        onProgress: (Float) -> Unit,
    ): Bitmap = lock.withLock {
        withContext(Dispatchers.Default) {
            if (!Engine.load()) throw EngineUnavailableException("Native engine is not available on this device.")

            if (!gpuReady) {
                val ok = try {
                    bridge.initGpu()
                } catch (t: Throwable) {
                    false
                }
                if (!ok) throw EngineUnavailableException("GPU init failed. This device has no usable Vulkan GPU — use cloud mode.")
                gpuReady = true
            }

            val param = ensureAsset(context, model.paramAsset)
            val bin = ensureAsset(context, model.binAsset)

            val loaded = bridge.loadModel(param.absolutePath, bin.absolutePath, model.scale, 0, model.prepadding)
            if (!loaded) throw IllegalStateException("Could not load ${model.name}.")

            val source = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap
            else bitmap.copy(Bitmap.Config.ARGB_8888, false)

            try {
                val plan = buildPlan(source, model.scale)
                CrashLog.log(
                    context,
                    "engine",
                    "tiling ${source.width}x${source.height} -> ${plan.outWidth}x${plan.outHeight} " +
                        "in ${plan.tiles.size} tiles for ${model.name}",
                )
                render(source, plan, model.scale, onProgress)
            } finally {
                if (source !== bitmap) source.recycle()
            }
        }
    }

    private suspend fun render(
        source: Bitmap,
        plan: TilePlan,
        scale: Int,
        onProgress: (Float) -> Unit,
    ): Bitmap {
        val result = Bitmap.createBitmap(plan.outWidth, plan.outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        val total = plan.tiles.size

        try {
            plan.tiles.forEachIndexed { index, tile ->
                coroutineContext.ensureActive()

                val pieceWidth = tile.src.width()
                val pieceHeight = tile.src.height()
                val piece = Bitmap.createBitmap(source, tile.src.left, tile.src.top, pieceWidth, pieceHeight)
                try {
                    val input = ByteArray(pieceWidth * pieceHeight * 4)
                    piece.copyPixelsToBuffer(ByteBuffer.wrap(input))

                    val output = bridge.processImage(
                        input,
                        pieceWidth,
                        pieceHeight,
                        ProgressSink { value ->
                            val inner = if (value > 1f) value / 100f else value
                            onProgress(((index + inner.coerceIn(0f, 1f)) / total).coerceIn(0f, 1f))
                        },
                    ) ?: throw IllegalStateException("The engine returned no image.")

                    val factor = sqrt(
                        output.size.toDouble() / (pieceWidth.toDouble() * pieceHeight.toDouble() * 4.0),
                    ).roundToInt()
                    if (factor != scale) {
                        throw IllegalStateException("Engine returned a ${factor}× tile, expected ${scale}×.")
                    }
                    val tileWidth = pieceWidth * scale
                    val tileHeight = pieceHeight * scale
                    if (output.size != tileWidth * tileHeight * 4) {
                        throw IllegalStateException("Unexpected tile size from the engine.")
                    }

                    val tileBitmap = Bitmap.createBitmap(tileWidth, tileHeight, Bitmap.Config.ARGB_8888)
                    try {
                        tileBitmap.copyPixelsFromBuffer(ByteBuffer.wrap(output))
                        val crop = Rect(
                            (tile.inner.left - tile.src.left) * scale,
                            (tile.inner.top - tile.src.top) * scale,
                            (tile.inner.right - tile.src.left) * scale,
                            (tile.inner.bottom - tile.src.top) * scale,
                        )
                        canvas.drawBitmap(tileBitmap, crop, tile.dst, paint)
                    } finally {
                        tileBitmap.recycle()
                    }
                } finally {
                    if (piece !== source) piece.recycle()
                }

                onProgress((index + 1).toFloat() / total)
            }
            return result
        } catch (t: Throwable) {
            result.recycle()
            throw t
        }
    }

    /**
     * Grid over the source in [TILE] steps, each tile padded by [HALO] and
     * clamped to the image. The destination rect is computed from the source
     * coordinates, not accumulated, so neighbours share an exact boundary even
     * when the output is scaled down to fit the pixel cap.
     */
    private fun buildPlan(source: Bitmap, scale: Int): TilePlan {
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) throw IllegalArgumentException("Empty image.")

        val desiredWidth = width.toDouble() * scale
        val desiredHeight = height.toDouble() * scale
        val fit = minOf(
            1.0,
            sqrt(MAX_OUTPUT_PIXELS / (desiredWidth * desiredHeight)),
            MAX_OUTPUT_EDGE / maxOf(desiredWidth, desiredHeight),
        )
        val outWidth = (desiredWidth * fit).roundToInt().coerceAtLeast(1)
        val outHeight = (desiredHeight * fit).roundToInt().coerceAtLeast(1)

        val tiles = ArrayList<TilePlan.Tile>()
        var y = 0
        while (y < height) {
            val y1 = min(y + TILE, height)
            var x = 0
            while (x < width) {
                val x1 = min(x + TILE, width)
                val src = Rect(
                    (x - HALO).coerceAtLeast(0),
                    (y - HALO).coerceAtLeast(0),
                    (x1 + HALO).coerceAtMost(width),
                    (y1 + HALO).coerceAtMost(height),
                )
                val inner = Rect(x, y, x1, y1)
                val dst = RectF(
                    x.toFloat() * outWidth / width,
                    y.toFloat() * outHeight / height,
                    x1.toFloat() * outWidth / width,
                    y1.toFloat() * outHeight / height,
                )
                tiles.add(TilePlan.Tile(src, inner, dst))
                x = x1
            }
            y = y1
        }
        return TilePlan(outWidth, outHeight, tiles)
    }

    private class TilePlan(
        val outWidth: Int,
        val outHeight: Int,
        val tiles: List<Tile>,
    ) {
        class Tile(val src: Rect, val inner: Rect, val dst: RectF)
    }

    /** Inner tile edge in source pixels. */
    private const val TILE = 512

    /** Real pixels of context around every tile, so the seam lands inside the halo. */
    private const val HALO = 32

    /** Largest finished bitmap: 8192² × 4 = 256 MB of native memory. */
    private const val MAX_OUTPUT_EDGE = 8192.0
    private const val MAX_OUTPUT_PIXELS = 67_108_864.0

    fun release() {
        try {
            if (Engine.load()) bridge.destroy()
        } catch (t: Throwable) {
            // Nothing useful to do on teardown.
        }
    }

    /** Copies an asset into filesDir/models once and returns the extracted file. */
    private fun ensureAsset(context: Context, assetPath: String): File {
        val dir = File(context.filesDir, "models")
        if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("Cannot create the model directory.")
        val target = File(dir, File(assetPath).name)
        if (target.exists() && target.length() > 0L) return target

        val temp = File(dir, target.name + ".part")
        context.assets.open(assetPath).use { input ->
            temp.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        return target
    }
}
