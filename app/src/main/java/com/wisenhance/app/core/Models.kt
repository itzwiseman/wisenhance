package com.wisenhance.app.core

/** On-device Real-ESRGAN models bundled in assets/models. */
data class DeviceModel(
    val id: String,
    val name: String,
    val detail: String,
    val binAsset: String,
    val paramAsset: String,
    val scale: Int,
    val prepadding: Int,
)

/** Replicate-hosted models used in cloud mode. */
data class CloudModel(
    val id: String,
    val name: String,
    val detail: String,
    val imageField: String,
    val scaleField: String,
    val scales: List<Int>,
    val faceEnhance: Boolean = false,
)

val DEVICE_MODELS: List<DeviceModel> = listOf(
    DeviceModel(
        id = "anime-fast-x2",
        name = "AnimeVideo ×2",
        detail = "Fast · illustration and anime",
        binAsset = "models/realesr-animevideov3-x2.bin",
        paramAsset = "models/realesr-animevideov3-x2.param",
        scale = 2,
        prepadding = 10,
    ),
    DeviceModel(
        id = "anime-fast-x3",
        name = "AnimeVideo ×3",
        detail = "Fast · illustration and anime",
        binAsset = "models/realesr-animevideov3-x3.bin",
        paramAsset = "models/realesr-animevideov3-x3.param",
        scale = 3,
        prepadding = 10,
    ),
    DeviceModel(
        id = "anime-fast-x4",
        name = "AnimeVideo ×4",
        detail = "Fast · illustration and anime",
        binAsset = "models/realesr-animevideov3-x4.bin",
        paramAsset = "models/realesr-animevideov3-x4.param",
        scale = 4,
        prepadding = 10,
    ),
    DeviceModel(
        id = "anime-plus-x4",
        name = "Real-ESRGAN Anime ×4",
        detail = "Heavier · clean line art",
        binAsset = "models/realesrgan-x4plus-anime.bin",
        paramAsset = "models/realesrgan-x4plus-anime.param",
        scale = 4,
        prepadding = 10,
    ),
    DeviceModel(
        id = "photo-x4",
        name = "Real-ESRGAN Photo ×4",
        detail = "Best detail · photographs",
        binAsset = "models/realesrgan-x4plus.bin",
        paramAsset = "models/realesrgan-x4plus.param",
        scale = 4,
        prepadding = 10,
    ),
)

val CLOUD_MODELS: List<CloudModel> = listOf(
    CloudModel(
        id = "nightmareai/real-esrgan",
        name = "Real-ESRGAN",
        detail = "Upscaler with optional face repair",
        imageField = "image",
        scaleField = "scale",
        scales = listOf(2, 4),
        faceEnhance = true,
    ),
    CloudModel(
        id = "sczhou/codeformer",
        name = "CodeFormer",
        detail = "Face restoration with fidelity control",
        imageField = "image",
        scaleField = "upscale",
        scales = listOf(2),
    ),
    CloudModel(
        id = "tencentarc/gfpgan",
        name = "GFPGAN",
        detail = "Face and detail enhancement",
        imageField = "img",
        scaleField = "scale",
        scales = listOf(2),
    ),
)

fun deviceModel(id: String): DeviceModel = DEVICE_MODELS.firstOrNull { it.id == id } ?: DEVICE_MODELS.last()

fun cloudModel(id: String): CloudModel = CLOUD_MODELS.firstOrNull { it.id == id } ?: CLOUD_MODELS.first()
