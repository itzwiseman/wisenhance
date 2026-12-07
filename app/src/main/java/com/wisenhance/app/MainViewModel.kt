package com.wisenhance.app

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wisenhance.app.core.CLOUD_MODELS
import com.wisenhance.app.core.CloudException
import com.wisenhance.app.core.CrashLog
import com.wisenhance.app.core.DEVICE_MODELS
import com.wisenhance.app.core.ImageStore
import com.wisenhance.app.core.NativeEngine
import com.wisenhance.app.core.OutputResolution
import com.wisenhance.app.core.Prefs
import com.wisenhance.app.core.ReplicateClient
import com.wisenhance.app.core.cloudModel
import com.wisenhance.app.core.deviceModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Mode { Device, Cloud }

data class UiState(
    val tab: Int = 0,
    val mode: Mode = Mode.Device,
    val source: Bitmap? = null,
    val sourcePreview: Bitmap? = null,
    val result: Bitmap? = null,
    val resultPreview: Bitmap? = null,
    val busy: Boolean = false,
    val progress: Float = 0f,
    val status: String = "",
    val error: String? = null,
    val notice: String? = null,
    val shareRequest: Uri? = null,
    val deviceModelId: String = DEVICE_MODELS.last().id,
    val cloudModelId: String = CLOUD_MODELS.first().id,
    val cloudScale: Int = 4,
    val token: String = "",
    val engineReady: Boolean = false,
    val gpuCount: Int = 0,
    val customOutputEnabled: Boolean = false,
    val customOutputSize: String = "",
    val saveFormat: String = "png",
) {
    val deviceModels get() = DEVICE_MODELS
    val cloudModels get() = CLOUD_MODELS
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = Prefs(application)

    private var enhanceJob: Job? = null

    private val _state = MutableStateFlow(
        UiState(
            mode = if (prefs.mode == "cloud") Mode.Cloud else Mode.Device,
            deviceModelId = prefs.deviceModelId,
            cloudModelId = prefs.cloudModelId,
            cloudScale = prefs.cloudScale,
            token = prefs.token,
            customOutputEnabled = prefs.customOutputEnabled,
            customOutputSize = prefs.customOutputSize,
            saveFormat = prefs.saveFormat,
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        CrashLog.install(application)
        viewModelScope.launch {
            val ready = withContext(Dispatchers.IO) { NativeEngine.available }
            val gpus = withContext(Dispatchers.IO) { NativeEngine.gpuCount() }
            _state.update { it.copy(engineReady = ready, gpuCount = gpus) }
        }
    }

    fun setTab(tab: Int) = _state.update { it.copy(tab = tab) }

    fun setMode(mode: Mode) {
        prefs.mode = if (mode == Mode.Cloud) "cloud" else "device"
        _state.update { it.copy(mode = mode) }
    }

    fun selectDeviceModel(id: String) {
        prefs.deviceModelId = id
        _state.update { it.copy(deviceModelId = id) }
    }

    fun selectCloudModel(id: String) {
        prefs.cloudModelId = id
        val model = cloudModel(id)
        val scale = prefs.cloudScale.takeIf { it in model.scales } ?: model.scales.first()
        prefs.cloudScale = scale
        _state.update { it.copy(cloudModelId = id, cloudScale = scale) }
    }

    fun setCloudScale(scale: Int) {
        prefs.cloudScale = scale
        _state.update { it.copy(cloudScale = scale) }
    }

    fun setToken(token: String) {
        prefs.token = token.trim()
        _state.update { it.copy(token = token.trim()) }
    }

    fun setCustomOutput(enabled: Boolean, size: String) {
        val trimmed = size.trim()
        prefs.customOutputEnabled = enabled
        prefs.customOutputSize = trimmed
        _state.update { it.copy(customOutputEnabled = enabled, customOutputSize = trimmed) }
    }

    fun setSaveFormat(format: String) {
        val normalised = if (format == "jpg") "jpg" else "png"
        prefs.saveFormat = normalised
        _state.update { it.copy(saveFormat = normalised) }
    }

    fun setImage(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = "Loading photo…", error = null) }
            try {
                val bitmap = withContext(Dispatchers.IO) { ImageStore.load(app, uri) }
                val preview = withContext(Dispatchers.Default) { ImageStore.preview(bitmap) }
                _state.update {
                    it.copy(
                        source = bitmap,
                        sourcePreview = preview,
                        result = null,
                        resultPreview = null,
                        busy = false,
                        status = "",
                        progress = 0f,
                    )
                }
            } catch (t: Throwable) {
                CrashLog.log(app, "image", "load failed", t)
                _state.update {
                    it.copy(busy = false, status = "", error = t.message ?: "Could not open that image.")
                }
            }
        }
    }

    fun enhance() {
        val snapshot = _state.value
        val source = snapshot.source ?: return
        if (snapshot.busy) return
        val app = getApplication<Application>()

        enhanceJob = viewModelScope.launch {
            _state.update {
                it.copy(busy = true, progress = 0f, status = "Preparing…", result = null, error = null)
            }
            try {
                val raw = when (snapshot.mode) {
                    Mode.Device -> NativeEngine.enhance(app, source, deviceModel(snapshot.deviceModelId)) { value ->
                        val fraction = if (value > 1f) value / 100f else value
                        _state.update {
                            it.copy(
                                progress = fraction.coerceIn(0f, 1f),
                                status = "Enhancing on device…",
                            )
                        }
                    }

                    Mode.Cloud -> {
                        if (snapshot.token.isBlank()) {
                            throw CloudException("Add your Replicate token in Settings first.")
                        }
                        val model = cloudModel(snapshot.cloudModelId)
                        val scale = snapshot.cloudScale.coerceIn(model.scales.first(), model.scales.last())
                        ReplicateClient(snapshot.token).enhance(source, model, scale) { message ->
                            _state.update { it.copy(status = message) }
                        }
                    }
                }

                // Same escape hatch the original shipped with: an optional WxH the
                // finished image is resampled to, so a x4 run can be pinned to a
                // size the phone can actually hold.
                val output = withContext(Dispatchers.Default) {
                    OutputResolution.apply(raw, snapshot.customOutputSize, snapshot.customOutputEnabled)
                }
                if (output !== raw) raw.recycle()

                // The full bitmap is kept for save and share; Compose gets a
                // texture-sized copy so an 8192 px result does not stall the UI.
                val preview = withContext(Dispatchers.Default) { ImageStore.preview(output) }

                _state.update {
                    it.copy(
                        busy = false,
                        progress = 1f,
                        result = output,
                        resultPreview = preview,
                        status = "",
                    )
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                CrashLog.log(app, "enhance", "failed", t)
                _state.update {
                    it.copy(
                        busy = false,
                        progress = 0f,
                        status = "",
                        error = t.message ?: "Enhancement failed.",
                    )
                }
            }
        }
    }

    /**
     * Cooperative: the engine checks for cancellation between tiles, so the
     * running tile finishes and the rest are skipped.
     */
    fun cancelEnhance() {
        val job = enhanceJob
        enhanceJob = null
        job?.cancel()
        _state.update {
            it.copy(busy = false, progress = 0f, status = "", notice = "Cancelled")
        }
    }

    fun saveResult() {
        val snapshot = _state.value
        val bitmap = snapshot.result ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                val name = "wisenhance_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                withContext(Dispatchers.IO) { ImageStore.saveToGallery(app, bitmap, name, snapshot.saveFormat) }
                _state.update { it.copy(notice = "Saved to Pictures/Wisenhance") }
            } catch (t: Throwable) {
                CrashLog.log(app, "save", "failed", t)
                _state.update { it.copy(error = t.message ?: "Could not save the image.") }
            }
        }
    }

    fun shareResult() {
        val snapshot = _state.value
        val bitmap = snapshot.result ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                val name = "wisenhance_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val uri = withContext(Dispatchers.IO) {
                    ImageStore.shareableCopy(app, bitmap, name, snapshot.saveFormat)
                }
                _state.update { it.copy(shareRequest = uri) }
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: "Could not prepare the share.") }
            }
        }
    }

    fun consumeShare() = _state.update { it.copy(shareRequest = null) }

    fun clearResult() = _state.update { it.copy(result = null, resultPreview = null, progress = 0f) }

    fun clearPhoto() = _state.update {
        it.copy(source = null, sourcePreview = null, result = null, resultPreview = null, progress = 0f, status = "")
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    override fun onCleared() {
        NativeEngine.release()
        super.onCleared()
    }
}
