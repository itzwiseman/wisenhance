package com.wisenhance.app.core

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("wisenhance", Context.MODE_PRIVATE)

    var token: String
        get() = sp.getString(KEY_TOKEN, "").orEmpty()
        set(value) = sp.edit().putString(KEY_TOKEN, value).apply()

    var mode: String
        get() = sp.getString(KEY_MODE, "device").orEmpty()
        set(value) = sp.edit().putString(KEY_MODE, value).apply()

    var deviceModelId: String
        get() = sp.getString(KEY_DEVICE_MODEL, "photo-x4").orEmpty()
        set(value) = sp.edit().putString(KEY_DEVICE_MODEL, value).apply()

    var cloudModelId: String
        get() = sp.getString(KEY_CLOUD_MODEL, "nightmareai/real-esrgan").orEmpty()
        set(value) = sp.edit().putString(KEY_CLOUD_MODEL, value).apply()

    var cloudScale: Int
        get() = sp.getInt(KEY_CLOUD_SCALE, 4)
        set(value) = sp.edit().putInt(KEY_CLOUD_SCALE, value).apply()

    var customOutputEnabled: Boolean
        get() = sp.getBoolean(KEY_CUSTOM_OUTPUT, false)
        set(value) = sp.edit().putBoolean(KEY_CUSTOM_OUTPUT, value).apply()

    var customOutputSize: String
        get() = sp.getString(KEY_CUSTOM_SIZE, "").orEmpty()
        set(value) = sp.edit().putString(KEY_CUSTOM_SIZE, value).apply()

    var saveFormat: String
        get() = sp.getString(KEY_SAVE_FORMAT, "png").orEmpty()
        set(value) = sp.edit().putString(KEY_SAVE_FORMAT, value).apply()

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_MODE = "mode"
        const val KEY_DEVICE_MODEL = "device_model"
        const val KEY_CLOUD_MODEL = "cloud_model"
        const val KEY_CLOUD_SCALE = "cloud_scale"
        const val KEY_CUSTOM_OUTPUT = "custom_output"
        const val KEY_CUSTOM_SIZE = "custom_size"
        const val KEY_SAVE_FORMAT = "save_format"
    }
}
