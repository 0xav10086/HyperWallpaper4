package com.wallpaper4.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wallpaper4.app.data.ImageProcessor
import com.wallpaper4.app.data.Slot
import com.wallpaper4.app.data.SlotState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    states: Map<Slot, SlotState>,
    rootAvailable: Boolean?,
    moduleInstalled: Boolean?,
    vectorInstalled: Boolean?,
    isApplying: Boolean,
    onEditSlot: (Slot) -> Unit,
    onApplyAll: () -> Unit,
    onRestoreStock: () -> Unit,
    onOpenVector: () -> Unit,
    onShowHelp: () -> Unit,
    onRefreshStatus: () -> Unit
) {
    var showRestoreDialog by remember { mutableStateOf(false) }
    val setCount = states.values.count { it.hasImage }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = "四壁纸",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "MIX Fold 3 · 内屏 / 外屏独立",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onShowHelp) {
                        Text("说明")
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
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = onApplyAll,
                        enabled = !isApplying && rootAvailable == true && setCount > 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("应用中…")
                        } else {
                            Text(if (setCount == 4) "应用四张壁纸" else "应用已设置（$setCount/4）")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = { showRestoreDialog = true },
                            enabled = !isApplying
                        ) {
                            Text("恢复原生壁纸")
                        }
                        TextButton(
                            onClick = onOpenVector,
                            enabled = !isApplying
                        ) {
                            Text("打开 Vector")
                        }
                    }
                    Text(
                        text = "应用后会重启壁纸服务；若未立即生效，锁屏再解锁一次。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill("Root", rootAvailable)
                        StatusPill("模块", moduleInstalled)
                        StatusPill("Vector", vectorInstalled)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onRefreshStatus) {
                            Text("重新检测")
                        }
                    }
                    if (moduleInstalled == false) {
                        WarningCard(
                            title = "未检测到 Wallpaper4 模块",
                            message = "请先安装模块，并在 Vector 中启用、勾选壁纸（com.miui.miwallpaper）。",
                            actionLabel = if (vectorInstalled == true) "打开 Vector" else null,
                            onAction = onOpenVector
                        )
                    }
                    if (rootAvailable == false) {
                        WarningCard(
                            title = "未检测到 root",
                            message = "写入系统壁纸需要 KernelSU / Magisk 授权。",
                            actionLabel = null,
                            onAction = {}
                        )
                    }
                }
            }

            item(span = { GridItemSpan(2) }) {
                SectionHeader(
                    title = "内屏",
                    subtitle = "展开时使用 · 1916 × 2160"
                )
            }
            item {
                SlotCard(
                    slot = Slot.INNER_LOCK,
                    state = states[Slot.INNER_LOCK] ?: SlotState(),
                    onClick = { onEditSlot(Slot.INNER_LOCK) }
                )
            }
            item {
                SlotCard(
                    slot = Slot.INNER_HOME,
                    state = states[Slot.INNER_HOME] ?: SlotState(),
                    onClick = { onEditSlot(Slot.INNER_HOME) }
                )
            }

            item(span = { GridItemSpan(2) }) {
                SectionHeader(
                    title = "外屏",
                    subtitle = "折叠时使用 · 1080 × 2520"
                )
            }
            item {
                SlotCard(
                    slot = Slot.OUTER_LOCK,
                    state = states[Slot.OUTER_LOCK] ?: SlotState(),
                    onClick = { onEditSlot(Slot.OUTER_LOCK) }
                )
            }
            item {
                SlotCard(
                    slot = Slot.OUTER_HOME,
                    state = states[Slot.OUTER_HOME] ?: SlotState(),
                    onClick = { onEditSlot(Slot.OUTER_HOME) }
                )
            }

            item(span = { GridItemSpan(2) }) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "静态图片专用",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "当前模块只接管静态壁纸。若系统使用了动态/视频壁纸，模块会回退到原生效果。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("恢复原生壁纸？") },
            text = { Text("将删除系统目录中的四张自定义壁纸并重启壁纸服务。App 里的图片仍会保留，随时可以重新应用。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestoreDialog = false
                        onRestoreStock()
                    }
                ) {
                    Text("恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun StatusPill(label: String, ok: Boolean?) {
    val (container, content) = when (ok) {
        true -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        false -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        null -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content
    ) {
        Text(
            text = "$label ${if (ok == true) "✓" else if (ok == false) "×" else "…"}",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun WarningCard(
    title: String,
    message: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            if (actionLabel != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SlotCard(
    slot: Slot,
    state: SlotState,
    onClick: () -> Unit
) {
    val bitmap = rememberSlotBitmap(state.renderedPath, state.updatedAt)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = slot.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "＋",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "选择图片",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = slot.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = slot.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.hasImage) "点击更换" else "未设置",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun rememberSlotBitmap(path: String?, updatedAt: Long): Bitmap? {
    val bitmap by produceState<Bitmap?>(initialValue = null, path, updatedAt) {
        value = withContext(Dispatchers.IO) {
            ImageProcessor.decodePreview(path, 640)
        }
    }
    return bitmap
}
