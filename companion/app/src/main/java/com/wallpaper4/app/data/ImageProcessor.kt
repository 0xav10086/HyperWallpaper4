package com.wallpaper4.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import java.io.File
import kotlin.math.max
import kotlin.math.min

object ImageProcessor {

    private const val MAX_SOURCE_DIMENSION = 3000
    private const val MAX_USER_SCALE = 4f

    data class Transform(
        val scale: Float,
        val offsetX: Float,
        val offsetY: Float,
        val rotation: Int
    )

    suspend fun importFromUri(context: Context, uri: Uri, slot: Slot): SlotState {
        val sourceBitmap = decodeUri(context, uri)
        try {
            val sourceFile = File(context.filesDir, "sources/${slot.key}.jpg")
            sourceFile.parentFile?.mkdirs()
            saveBitmap(sourceBitmap, sourceFile, 95)

            val renderedBitmap = renderBitmap(sourceBitmap, slot, CropParams())
            try {
                val renderedFile = File(context.filesDir, "rendered/${slot.key}.jpg")
                renderedFile.parentFile?.mkdirs()
                saveBitmap(renderedBitmap, renderedFile, 92)
                return SlotState(
                    sourcePath = sourceFile.absolutePath,
                    renderedPath = renderedFile.absolutePath,
                    crop = CropParams(),
                    updatedAt = System.currentTimeMillis()
                )
            } finally {
                renderedBitmap.recycle()
            }
        } finally {
            sourceBitmap.recycle()
        }
    }

    suspend fun renderToFile(
        context: Context,
        slot: Slot,
        sourcePath: String,
        crop: CropParams
    ): String {
        val sourceBitmap = BitmapFactory.decodeFile(sourcePath)
            ?: throw IllegalStateException("源图片不存在或无法解码")
        try {
            val rendered = renderBitmap(sourceBitmap, slot, crop)
            try {
                val renderedFile = File(context.filesDir, "rendered/${slot.key}.jpg")
                renderedFile.parentFile?.mkdirs()
                saveBitmap(rendered, renderedFile, 92)
                return renderedFile.absolutePath
            } finally {
                rendered.recycle()
            }
        } finally {
            sourceBitmap.recycle()
        }
    }

    fun constrainCrop(
        crop: CropParams,
        sourceWidth: Int,
        sourceHeight: Int,
        slot: Slot
    ): CropParams {
        if (crop.fitMode == FitMode.FIT) {
            return crop.copy(scale = 1f, offsetX = 0f, offsetY = 0f)
        }
        val rotation = normalizeRotation(crop.rotation)
        val effWidth = if (rotation % 180 == 0) sourceWidth else sourceHeight
        val effHeight = if (rotation % 180 == 0) sourceHeight else sourceWidth
        val baseScale = max(
            slot.targetWidth.toFloat() / effWidth,
            slot.targetHeight.toFloat() / effHeight
        )
        val scale = baseScale * crop.scale.coerceIn(1f, MAX_USER_SCALE)
        val drawWidth = effWidth * scale
        val drawHeight = effHeight * scale
        val maxOffsetX = max(0f, (drawWidth - slot.targetWidth) / 2f)
        val maxOffsetY = max(0f, (drawHeight - slot.targetHeight) / 2f)
        return crop.copy(
            scale = crop.scale.coerceIn(1f, MAX_USER_SCALE),
            offsetX = crop.offsetX.coerceIn(-maxOffsetX, maxOffsetX),
            offsetY = crop.offsetY.coerceIn(-maxOffsetY, maxOffsetY)
        )
    }

    fun computeTransform(
        sourceWidth: Int,
        sourceHeight: Int,
        canvasWidth: Int,
        canvasHeight: Int,
        crop: CropParams
    ): Transform {
        val rotation = normalizeRotation(crop.rotation)
        val effWidth = if (rotation % 180 == 0) sourceWidth else sourceHeight
        val effHeight = if (rotation % 180 == 0) sourceHeight else sourceWidth

        val baseScale = if (crop.fitMode == FitMode.FILL) {
            max(canvasWidth.toFloat() / effWidth, canvasHeight.toFloat() / effHeight)
        } else {
            min(canvasWidth.toFloat() / effWidth, canvasHeight.toFloat() / effHeight)
        }
        val scale = if (crop.fitMode == FitMode.FILL) {
            baseScale * crop.scale.coerceIn(1f, MAX_USER_SCALE)
        } else {
            baseScale
        }

        var offsetX = if (crop.fitMode == FitMode.FILL) crop.offsetX else 0f
        var offsetY = if (crop.fitMode == FitMode.FILL) crop.offsetY else 0f
        if (crop.fitMode == FitMode.FILL) {
            val drawWidth = effWidth * scale
            val drawHeight = effHeight * scale
            val maxOffsetX = max(0f, (drawWidth - canvasWidth) / 2f)
            val maxOffsetY = max(0f, (drawHeight - canvasHeight) / 2f)
            offsetX = offsetX.coerceIn(-maxOffsetX, maxOffsetX)
            offsetY = offsetY.coerceIn(-maxOffsetY, maxOffsetY)
        }

        return Transform(scale, offsetX, offsetY, rotation)
    }

    fun renderBitmap(source: Bitmap, slot: Slot, crop: CropParams): Bitmap {
        val constrained = constrainCrop(crop, source.width, source.height, slot)
        val transform = computeTransform(
            sourceWidth = source.width,
            sourceHeight = source.height,
            canvasWidth = slot.targetWidth,
            canvasHeight = slot.targetHeight,
            crop = constrained
        )

        val output = Bitmap.createBitmap(
            slot.targetWidth,
            slot.targetHeight,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val useWhite = constrained.fitMode == FitMode.FIT && constrained.whiteBackground
        canvas.drawColor(if (useWhite) Color.WHITE else Color.BLACK)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.save()
        canvas.translate(
            output.width / 2f + transform.offsetX,
            output.height / 2f + transform.offsetY
        )
        canvas.rotate(transform.rotation.toFloat())
        canvas.scale(transform.scale, transform.scale)
        canvas.drawBitmap(source, -source.width / 2f, -source.height / 2f, paint)
        canvas.restore()
        return output
    }

    fun decodePreview(path: String?, maxSize: Int = 640): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, options)
        }.getOrNull()
    }

    fun normalizeRotation(rotation: Int): Int {
        val normalized = ((rotation % 360) + 360) % 360
        return when (normalized) {
            90, 180, 270 -> normalized
            else -> 0
        }
    }

    private fun decodeUri(context: Context, uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            val height = info.size.height
            val maxDimension = max(width, height)
            if (maxDimension > MAX_SOURCE_DIMENSION && width > 0 && height > 0) {
                val ratio = MAX_SOURCE_DIMENSION.toFloat() / maxDimension
                decoder.setTargetSize(
                    (width * ratio).toInt().coerceAtLeast(1),
                    (height * ratio).toInt().coerceAtLeast(1)
                )
            }
        }
    }

    private fun saveBitmap(bitmap: Bitmap, file: File, quality: Int) {
        file.parentFile?.mkdirs()
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                "图片保存失败"
            }
        }
    }
}
