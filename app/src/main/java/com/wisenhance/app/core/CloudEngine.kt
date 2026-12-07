package com.wisenhance.app.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CloudException(message: String) : Exception(message)

/**
 * Replicate client: upload -> resolve latest version -> create prediction ->
 * poll -> download. Same flow the original app used, with the same model ids.
 */
class ReplicateClient(private val token: String) {

    private val json = "application/json".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun enhance(
        bitmap: Bitmap,
        model: CloudModel,
        scale: Int,
        onStatus: (String) -> Unit,
    ): Bitmap = withContext(Dispatchers.IO) {
        if (token.isBlank()) throw CloudException("Add your Replicate API token first.")

        val jpeg = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
            out.toByteArray()
        }

        onStatus("Uploading image…")
        val imageUrl = uploadImage(jpeg)

        onStatus("Queued on cloud GPU…")
        val version = resolveVersion(model.id)
        val prediction = createPrediction(version, model, imageUrl, scale)

        val predictionId = prediction.optString("id")
        if (predictionId.isBlank()) throw CloudException("Replicate did not return a prediction id.")

        val outputUrl = poll(predictionId, onStatus)

        onStatus("Downloading result…")
        download(outputUrl)
    }

    // ---------------------------------------------------------------- upload

    private fun uploadImage(bytes: ByteArray): String {
        return try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("content", "image.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
                .build()
            val request = Request.Builder()
                .url("$BASE_URL/files")
                .header("Authorization", "Bearer $token")
                .post(body)
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw CloudException(readError(text, response.code))
                val get = JSONObject(text).optJSONObject("urls")?.optString("get").orEmpty()
                if (get.isBlank()) throw CloudException("Upload did not return a file URL.")
                get
            }
        } catch (e: CloudException) {
            // Older accounts or restricted keys: inline the bytes instead.
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }

    private fun resolveVersion(modelId: String): String {
        val request = Request.Builder()
            .url("$BASE_URL/models/$modelId")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw CloudException(readError(text, response.code))
            val version = JSONObject(text).optJSONObject("latest_version")?.optString("id").orEmpty()
            if (version.isBlank()) throw CloudException("No published version for $modelId.")
            return version
        }
    }

    private fun createPrediction(version: String, model: CloudModel, imageUrl: String, scale: Int): JSONObject {
        val input = JSONObject()
            .put(model.imageField, imageUrl)
            .put(model.scaleField, scale)
        if (model.faceEnhance) input.put("face_enhance", true)

        val payload = JSONObject()
            .put("version", version)
            .put("input", input)

        val request = Request.Builder()
            .url("$BASE_URL/predictions")
            .header("Authorization", "Bearer $token")
            .post(payload.toString().toRequestBody(json))
            .build()

        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw CloudException(readError(text, response.code))
            return JSONObject(text)
        }
    }

    private suspend fun poll(predictionId: String, onStatus: (String) -> Unit): String {
        val deadline = System.currentTimeMillis() + 5 * 60 * 1000L
        while (System.currentTimeMillis() < deadline) {
            val request = Request.Builder()
                .url("$BASE_URL/predictions/$predictionId")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            val body = client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw CloudException(readError(text, response.code))
                JSONObject(text)
            }

            when (body.optString("status")) {
                "succeeded" -> {
                    val output = body.opt("output")
                    val url = when (output) {
                        is String -> output
                        is JSONArray -> if (output.length() > 0) output.optString(0) else ""
                        is JSONObject -> output.optString("url")
                        else -> ""
                    }
                    if (url.isBlank()) throw CloudException("Replicate finished without an output image.")
                    return url
                }

                "failed", "canceled" -> {
                    val error = body.optString("error")
                    throw CloudException(error.ifBlank { "The cloud run failed." })
                }

                "starting" -> onStatus("Warming up…")
                "processing" -> onStatus("Enhancing on cloud GPU…")
                else -> onStatus("Queued…")
            }
            delay(1500)
        }
        throw CloudException("Timed out waiting for Replicate.")
    }

    private fun download(url: String): Bitmap {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw CloudException("Could not download the result (${response.code}).")
            val body = response.body ?: throw CloudException("Empty result body.")
            val declared = body.contentLength()
            if (declared > MAX_RESULT_BYTES) throw CloudException("Result is too large to download.")
            val stream = body.byteStream()
            val bytes = stream.readBounded(MAX_RESULT_BYTES)
            return decodeResult(bytes)
        }
    }

    /** Decodes a returned image, subsampling so the bitmap stays inside the heap. */
    private fun decodeResult(bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw CloudException("Result was not a readable image.")
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw CloudException("Result was not a readable image.")
    }

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (maxOf(w, h) > RESULT_EDGE_LIMIT) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    private fun java.io.InputStream.readBounded(limit: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw CloudException("Result is too large to download.")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun readError(body: String, code: Int): String {
        if (body.isNotBlank()) {
            try {
                val obj = JSONObject(body)
                obj.optString("detail").takeIf { it.isNotBlank() }?.let { return it }
                obj.optString("error").takeIf { it.isNotBlank() }?.let { return it }
            } catch (_: Exception) {
                // Fall through to the raw body.
            }
            if (body.length < 300) return body
        }
        return when (code) {
            401 -> "Replicate rejected the token (401)."
            402 -> "Replicate needs billing set up for this model (402)."
            429 -> "Rate limited by Replicate (429)."
            else -> "Replicate error $code."
        }
    }

    companion object {
        private const val BASE_URL = "https://api.replicate.com/v1"
        private const val MAX_RESULT_BYTES = 96L * 1024 * 1024
        private const val RESULT_EDGE_LIMIT = 4096
    }
}
