package com.kaminari.imagine

/**
 * JNI bridge for libengine_jni.so (Real-ESRGAN + ncnn).
 *
 * The native library links by symbol name, i.e. it exports
 * `Java_com_kaminari_imagine_Engine_loadModel`, `..._processImage`,
 * `..._initGpu`, `..._gpuCount` and `..._destroy`. The class therefore has to
 * keep this package and these exact signatures. Everything above it lives in
 * com.wisenhance.app.
 *
 * Contract taken from the shipped library:
 *  - loadModel(paramPath, binPath, scale, gpuId, prepadding) -> loaded
 *  - processImage(rgbaBytes, width, height, sink) -> rgbaBytes
 *    rgbaBytes is ARGB_8888 raw memory (Bitmap.copyPixelsToBuffer order),
 *    sink is any object exposing `fun onProgress(fraction: Float)`.
 *  - initGpu() must succeed once before loadModel().
 */
class Engine {

    external fun loadModel(
        paramPath: String,
        binPath: String,
        scale: Int,
        gpuId: Int,
        prepadding: Int,
    ): Boolean

    external fun processImage(
        pixels: ByteArray,
        width: Int,
        height: Int,
        sink: Any,
    ): ByteArray?

    external fun initGpu(): Boolean

    external fun gpuCount(): Int

    external fun destroy()

    companion object {
        @Volatile
        var available: Boolean = false
            private set

        @Volatile
        private var attempted = false

        /** Loads libengine_jni.so once. Safe to call from any thread. */
        @Synchronized
        fun load(): Boolean {
            if (attempted) return available
            attempted = true
            available = try {
                System.loadLibrary("engine_jni")
                true
            } catch (t: Throwable) {
                false
            }
            return available
        }
    }
}
