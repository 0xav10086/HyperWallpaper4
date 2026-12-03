package com.wallpaper4.app.data

enum class Slot(
    val key: String,
    val title: String,
    val section: String,
    val subtitle: String,
    val targetWidth: Int,
    val targetHeight: Int,
    val isInner: Boolean,
    val isLock: Boolean
) {
    INNER_LOCK(
        key = "inner_lock",
        title = "内屏锁屏",
        section = "内屏",
        subtitle = "展开 · 1916 × 2160",
        targetWidth = 1916,
        targetHeight = 2160,
        isInner = true,
        isLock = true
    ),
    INNER_HOME(
        key = "inner_home",
        title = "内屏桌面",
        section = "内屏",
        subtitle = "展开 · 1916 × 2160",
        targetWidth = 1916,
        targetHeight = 2160,
        isInner = true,
        isLock = false
    ),
    OUTER_LOCK(
        key = "outer_lock",
        title = "外屏锁屏",
        section = "外屏",
        subtitle = "折叠 · 1080 × 2520",
        targetWidth = 1080,
        targetHeight = 2520,
        isInner = false,
        isLock = true
    ),
    OUTER_HOME(
        key = "outer_home",
        title = "外屏桌面",
        section = "外屏",
        subtitle = "折叠 · 1080 × 2520",
        targetWidth = 1080,
        targetHeight = 2520,
        isInner = false,
        isLock = false
    );

    val aspectRatio: Float
        get() = targetWidth.toFloat() / targetHeight.toFloat()

    val systemFileName: String
        get() = "wallpaper4_${key}.jpg"

    companion object {
        fun fromKey(key: String): Slot? = entries.firstOrNull { it.key == key }
    }
}
