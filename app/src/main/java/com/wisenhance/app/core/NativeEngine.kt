package com.wisenhance.app.core

import android.content.Context
import android.graphics.Bitmap
import com.kaminari.imagine.Engine
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EngineUnavailableException(message: String) : Exception(message)

/**
 * Wraps the shipped libengine_jni.so. One model stays resident at a time, so
 * every call is serialised on a mutex.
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

            // Downscale before allocating anything: the JNI call hands back a
            // byte[] on the Java heap and the result bitmap is another copy, so
            // both are scale^2 times the input pixels.
            val fitted = fitToBudget(context, bitmap, model)
            try {
                val loaded = bridge.loadModel(param.absolutePath, bin.absolutePath, model.scale, 0, model.prepadding)
                if (!loaded) throw IllegalStateException("Could not load ${model.name}.")

                val width = fitted.width
                val height = fitted.height
                if (width <= 0 || height <= 0) throw IllegalArgumentException("Empty image.")
                if (width.toLong() * height.toLong() * 4L > 268_435_456L) {
                    throw IllegalArgumentException("Image is too large for the device engine. Pick a smaller one.")
                }

                val input = ByteArray(width * height * 4)
                fitted.copyPixelsToBuffer(ByteBuffer.wrap(input))

                val output = bridge.processImage(input, width, height, ProgressSink(onProgress))
                    ?: throw IllegalStateException("The engine returned no image.")

                val pixels = width.toLong() * height.toLong()
                val factor = sqrt(output.size.toDouble() / (pixels * 4.0)).roundToInt().coerceAtLeast(1)
                val outWidth = width * factor
                val outHeight = height * factor
                if (output.size != outWidth * outHeight * 4) {
                    throw IllegalStateException("Unexpected output size from the engine.")
                }

                val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
                result.copyPixelsFromBuffer(ByteBuffer.wrap(output))
                result
            } finally {
                if (fitted !== bitmap) fitted.recycle()
            }
        }
    }

    /**
     * Returns an ARGB_8888 bitmap the engine can process. The caller's bitmap is
     * never recycled; a scaled copy is made only when the request would not fit.
     *
     * Two separate budgets, because the two results live in different heaps:
     * the JNI call returns a `byte[]` on the Java heap, while the bitmap it is
     * copied into is native memory. That is how the original app got away with
     * 2048 px in and 8192 px out on x4 — a 256 MB array, which a 512 MB heap
     * will hand out, plus a native bitmap that the heap limit does not touch.
     */
    private fun fitToBudget(context: Context, bitmap: Bitmap, model: DeviceModel): Bitmap {
        val source = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap
        else bitmap.copy(Bitmap.Config.ARGB_8888, false)

        val width = source.width.toLong()
        val height = source.height.toLong()
        if (width <= 0L || height <= 0L) throw IllegalArgumentException("Empty image.")

        val heap = Runtime.getRuntime().maxMemory()
        val arrayBudget = minOf(heap - HEAP_RESERVE_BYTES, JNI_ARRAY_LIMIT)
            .coerceAtLeast(64L * 1024 * 1024)
        val maxOutPixels = minOf(arrayBudget / 4L, NATIVE_BITMAP_PIXELS)

        val scale = model.scale.toLong()
        val maxInPixels = (maxOutPixels / (scale * scale)).coerceAtLeast(1L)
        val edgeLimit = minOf(INPUT_EDGE_LIMIT.toLong(), OUTPUT_EDGE_LIMIT.toLong() / scale)

        val edgeFactor = edgeLimit.toDouble() / maxOf(width, height).toDouble()
        val pixelFactor = sqrt(maxInPixels.toDouble() / (width.toDouble() * height.toDouble()))
        val factor = minOf(1.0, edgeFactor, pixelFactor)

        if (factor >= 0.999) return source

        val targetWidth = (width * factor).toInt().coerceAtLeast(1)
        val targetHeight = (height * factor).toInt().coerceAtLeast(1)
        CrashLog.log(
            context,
            "engine",
            "downscaled ${width}x$height -> ${targetWidth}x$targetHeight for ${model.name} (${model.scale}x)",
        )
        val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        if (scaled !== source && source !== bitmap) source.recycle()
        return scaled
    }

    /**
     * Long edge of the finished image. 8192 on x4 keeps the JNI byte[] at
     * 256 MB, which is the ceiling libengine_jni.so itself enforces.
     */
    private const val OUTPUT_EDGE_LIMIT = 8192

    /** Long edge fed to the engine — the same 2048 the original app decoded to. */
    private const val INPUT_EDGE_LIMIT = 2048

    /** Headroom left to the rest of the app when sizing the result array. */
    private const val HEAP_RESERVE_BYTES = 96L * 1024 * 1024

    /**
     * Ceiling the original app used: 8192 x 8192 x 4. Its own JNI guard rejects
     * an input array over 256 MB, so the result can never be bigger than this.
     */
    private const val JNI_ARRAY_LIMIT = 268_435_456L

    /** 8192 x 8192 pixels of native bitmap memory for the result. */
    private const val NATIVE_BITMAP_PIXELS = 67_108_864L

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
