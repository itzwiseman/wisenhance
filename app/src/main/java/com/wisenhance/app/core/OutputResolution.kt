package com.wisenhance.app.core

import android.graphics.Bitmap

/**
 * The original app's "custom resolution" escape hatch: an optional `WxH` that
 * the finished image is resampled to, so a x4 run can be pinned to a sane size
 * instead of whatever the model produces. Same rules as the shipped build —
 * anything unparseable, non-positive, identical to the result, or over 256 MB
 * is ignored and the model output is kept untouched.
 */
object OutputResolution {

    private val PATTERN = Regex("""(\d+)\s*[xX×]\s*(\d+)""")

    private const val MAX_TARGET_BYTES = 268_435_456L

    data class Size(val width: Int, val height: Int)

    fun parse(spec: String): Size? {
        val match = PATTERN.find(spec.trim()) ?: return null
        val width = match.groupValues[1].toIntOrNull() ?: return null
        val height = match.groupValues[2].toIntOrNull() ?: return null
        if (width <= 0 || height <= 0) return null
        if (width.toLong() * height.toLong() * 4L > MAX_TARGET_BYTES) return null
        return Size(width, height)
    }

    /** Returns [bitmap] itself when nothing should change. */
    fun apply(bitmap: Bitmap, spec: String, enabled: Boolean): Bitmap {
        if (!enabled) return bitmap
        val target = parse(spec) ?: return bitmap
        if (target.width == bitmap.width && target.height == bitmap.height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, target.width, target.height, true)
    }

    fun describe(spec: String, enabled: Boolean): String {
        if (!enabled) return "Model output"
        val target = parse(spec)
        return if (target == null) "Model output" else "${target.width} × ${target.height}"
    }
}
