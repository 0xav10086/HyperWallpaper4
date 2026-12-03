package com.wallpaper4.app.data

enum class FitMode {
    FILL,
    FIT
}

data class CropParams(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotation: Int = 0,
    val fitMode: FitMode = FitMode.FILL,
    val whiteBackground: Boolean = false
)

data class SlotState(
    val sourcePath: String? = null,
    val renderedPath: String? = null,
    val crop: CropParams = CropParams(),
    val updatedAt: Long = 0L
) {
    val hasImage: Boolean
        get() = !renderedPath.isNullOrBlank()
}
