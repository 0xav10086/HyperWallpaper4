package com.wallpaper4.app.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wallpaper4.app.data.CropParams
import com.wallpaper4.app.data.FitMode
import com.wallpaper4.app.data.ImageProcessor
import com.wallpaper4.app.data.Slot
import com.wallpaper4.app.data.SlotState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropScreen(
    slot: Slot,
    state: SlotState,
    onBack: () -> Unit,
    onPickImage: () -> Unit,
    onConfirm: (SlotState) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var crop by remember { mutableStateOf(state.crop) }
    val cropRef = rememberUpdatedState(crop)
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(state.sourcePath, state.updatedAt) {
        crop = state.crop
        bitmap = withContext(Dispatchers.IO) {
            state.sourcePath?.let { ImageProcessor.decodePreview(it, 3000) }
        }
    }

    fun rotate() {
        val bmp = bitmap ?: return
        crop = ImageProcessor.constrainCrop(
            crop.copy(
                rotation = (crop.rotation + 90) % 360,
                scale = 1f,
                offsetX = 0f,
                offsetY = 0f
            ),
            bmp.width,
            bmp.height,
            slot
        )
    }

    fun reset() {
        crop = CropParams()
    }

    fun confirm() {
        val bmp = bitmap ?: return
        val sourcePath = state.sourcePath
        if (sourcePath.isNullOrBlank()) {
            Toast.makeText(context, "没有可编辑的源图片", Toast.LENGTH_SHORT).show()
            return
        }
        if (isSaving) return
        isSaving = true
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    ImageProcessor.renderToFile(context, slot, sourcePath, crop)
                }
            }
            isSaving = false
            result.onSuccess { path ->
                onConfirm(
                    state.copy(
                        renderedPath = path,
                        crop = crop,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }.onFailure {
                Toast.makeText(context, "保存失败：${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        TextButton(onClick = onBack) {
                            Text("返回")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = slot.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${slot.targetWidth} × ${slot.targetHeight}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { confirm() },
                            enabled = bitmap != null && !isSaving
                        ) {
                            Text("确定")
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 3.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = crop.fitMode == FitMode.FILL,
                                onClick = {
                                    val bmp = bitmap ?: return@FilterChip
                                    crop = ImageProcessor.constrainCrop(
                                        crop.copy(
                                            fitMode = FitMode.FILL,
                                            scale = 1f,
                                            offsetX = 0f,
                                            offsetY = 0f
                                        ),
                                        bmp.width,
                                        bmp.height,
                                        slot
                                    )
                                },
                                label = { Text("填满") }
                            )
                            FilterChip(
                                selected = crop.fitMode == FitMode.FIT,
                                onClick = {
                                    crop = crop.copy(
                                        fitMode = FitMode.FIT,
                                        scale = 1f,
                                        offsetX = 0f,
                                        offsetY = 0f
                                    )
                                },
                                label = { Text("适应") }
                            )
                            if (crop.fitMode == FitMode.FIT) {
                                FilterChip(
                                    selected = crop.whiteBackground,
                                    onClick = {
                                        crop = crop.copy(whiteBackground = !crop.whiteBackground)
                                    },
                                    label = { Text(if (crop.whiteBackground) "白底" else "黑底") }
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onPickImage) {
                                Text("换图")
                            }
                            TextButton(onClick = { rotate() }) {
                                Text("旋转 90°")
                            }
                            TextButton(onClick = { reset() }) {
                                Text("重置")
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = if (crop.fitMode == FitMode.FILL) "填满 · 可拖动/缩放" else "适应 · 留边",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "点“换图”从相册选图；双指缩放、单指拖动调整位置。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        ) { padding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                val aspect = slot.aspectRatio
                val maxW = maxWidth
                val maxH = maxHeight
                val previewWidth = if (maxW / maxH > aspect) maxH * aspect else maxW
                val previewHeight = previewWidth / aspect

                Box(
                    modifier = Modifier
                        .size(previewWidth, previewHeight)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (crop.fitMode == FitMode.FIT && crop.whiteBackground) {
                                Color.White
                            } else {
                                Color.Black
                            }
                        )
                        .onSizeChanged { previewSize = it }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val bmp = bitmap ?: return@detectTransformGestures
                                if (cropRef.value.fitMode != FitMode.FILL) {
                                    return@detectTransformGestures
                                }
                                if (previewSize.width <= 0 || previewSize.height <= 0) {
                                    return@detectTransformGestures
                                }
                                val current = cropRef.value
                                val newScale = (current.scale * zoom).coerceIn(1f, 4f)
                                val panOutX = pan.x * slot.targetWidth / previewSize.width
                                val panOutY = pan.y * slot.targetHeight / previewSize.height
                                crop = ImageProcessor.constrainCrop(
                                    current.copy(
                                        scale = newScale,
                                        offsetX = current.offsetX + panOutX,
                                        offsetY = current.offsetY + panOutY
                                    ),
                                    bmp.width,
                                    bmp.height,
                                    slot
                                )
                            }
                        }
                ) {
                    val bmp = bitmap
                    if (bmp != null) {
                        val image = remember(bmp) { bmp.asImageBitmap() }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val transform = ImageProcessor.computeTransform(
                                sourceWidth = bmp.width,
                                sourceHeight = bmp.height,
                                canvasWidth = slot.targetWidth,
                                canvasHeight = slot.targetHeight,
                                crop = crop
                            )
                            val scale = transform.scale * size.width / slot.targetWidth
                            val offsetX = transform.offsetX * size.width / slot.targetWidth
                            val offsetY = transform.offsetY * size.height / slot.targetHeight
                            withTransform({
                                translate(
                                    left = size.width / 2f + offsetX,
                                    top = size.height / 2f + offsetY
                                )
                                rotate(degrees = transform.rotation.toFloat(), pivot = Offset.Zero)
                                scale(
                                    scaleX = scale,
                                    scaleY = scale,
                                    pivot = Offset.Zero
                                )
                                translate(
                                    left = -bmp.width / 2f,
                                    top = -bmp.height / 2f
                                )
                            }) {
                                drawImage(
                                    image = image,
                                    filterQuality = FilterQuality.High
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Transparent)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 1.dp.toPx()
                                drawRect(
                                    color = Color.White.copy(alpha = 0.25f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
                                )
                                val thirdW = size.width / 3f
                                val thirdH = size.height / 3f
                                val gridColor = Color.White.copy(alpha = 0.12f)
                                for (i in 1..2) {
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(thirdW * i, 0f),
                                        end = Offset(thirdW * i, size.height),
                                        strokeWidth = stroke
                                    )
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, thirdH * i),
                                        end = Offset(size.width, thirdH * i),
                                        strokeWidth = stroke
                                    )
                                }
                            }
                        }
                    } else {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (isSaving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("正在生成壁纸…")
                    }
                }
            }
        }
    }
}
