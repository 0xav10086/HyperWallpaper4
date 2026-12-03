package com.wallpaper4.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.wallpaper4.app.data.ImageProcessor
import com.wallpaper4.app.data.ModuleUtil
import com.wallpaper4.app.data.RootManager
import com.wallpaper4.app.data.Slot
import com.wallpaper4.app.data.SlotState
import com.wallpaper4.app.ui.CropScreen
import com.wallpaper4.app.ui.HomeScreen
import com.wallpaper4.app.ui.Wallpaper4Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Wallpaper4Theme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as Wallpaper4App
    val states by app.repository.state.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingSlotKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showHelp by remember { mutableStateOf(false) }
    var isApplying by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }
    var pendingPickSlotKey by rememberSaveable { mutableStateOf<String?>(null) }
    var rootAvailable by remember { mutableStateOf<Boolean?>(null) }
    var moduleInstalled by remember { mutableStateOf<Boolean?>(null) }
    var vectorInstalled by remember { mutableStateOf<Boolean?>(null) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slot = pendingPickSlotKey?.let { Slot.fromKey(it) }
        pendingPickSlotKey = null
        if (uri == null || slot == null) return@rememberLauncherForActivityResult
        scope.launch {
            isImporting = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    ImageProcessor.importFromUri(context, uri, slot)
                }
            }
            isImporting = false
            result.onSuccess { imported ->
                android.util.Log.i("Wallpaper4Import", "imported: $imported")
                app.repository.updateSlot(slot, imported)
                editingSlotKey = slot.key
                snackbarHostState.showSnackbar("已导入新图，可继续裁剪")
            }.onFailure {
                android.util.Log.e("Wallpaper4Import", "import failed: $uri", it)
                snackbarHostState.showSnackbar("导入失败：${it.message}")
            }
        }
    }

    fun refreshStatus() {
        rootAvailable = null
        moduleInstalled = null
        vectorInstalled = null
        scope.launch {
            rootAvailable = RootManager.isRootAvailable(context, force = true)
            moduleInstalled = ModuleUtil.isInstalled(context, ModuleUtil.MODULE_PACKAGE)
            vectorInstalled = ModuleUtil.isInstalled(context, ModuleUtil.VECTOR_PACKAGE)
        }
    }

    LaunchedEffect(Unit) {
        refreshStatus()
    }

    val editingSlot = editingSlotKey?.let { Slot.fromKey(it) }

    fun applyAll() {
        if (isApplying) return
        if (rootAvailable != true) {
            scope.launch {
                snackbarHostState.showSnackbar("未检测到 root，无法写入系统壁纸")
            }
            return
        }
        scope.launch {
            isApplying = true
            val result = RootManager.applyAll(context, states)
            isApplying = false
            result.onSuccess {
                snackbarHostState.showSnackbar("已应用四张壁纸；如未生效，锁屏/解锁一次")
            }.onFailure {
                snackbarHostState.showSnackbar("应用失败：${it.message}")
            }
        }
    }

    fun restoreStock() {
        if (isApplying) return
        scope.launch {
            isApplying = true
            val result = RootManager.restore(context)
            isApplying = false
            result.onSuccess {
                snackbarHostState.showSnackbar("已移除自定义壁纸，恢复原生壁纸")
            }.onFailure {
                snackbarHostState.showSnackbar("恢复失败：${it.message}")
            }
        }
    }

    fun openVector() {
        if (!ModuleUtil.openPackage(context, ModuleUtil.VECTOR_PACKAGE)) {
            scope.launch {
                snackbarHostState.showSnackbar("没有找到 Vector 管理器")
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (editingSlot != null && editingSlotKey != null) {
            val slotState = states[editingSlot] ?: SlotState()
            CropScreen(
                slot = editingSlot,
                state = slotState,
                onBack = { editingSlotKey = null },
                onPickImage = {
                    pendingPickSlotKey = editingSlot.key
                    pickImageLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onConfirm = { updated ->
                    app.repository.updateSlot(editingSlot, updated)
                    editingSlotKey = null
                    scope.launch {
                        snackbarHostState.showSnackbar("已保存 ${editingSlot.title}，点“应用全部”生效")
                    }
                }
            )
        } else {
            HomeScreen(
                states = states,
                rootAvailable = rootAvailable,
                moduleInstalled = moduleInstalled,
                vectorInstalled = vectorInstalled,
                isApplying = isApplying,
                onEditSlot = { slot -> editingSlotKey = slot.key },
                onApplyAll = { applyAll() },
                onRestoreStock = { restoreStock() },
                onOpenVector = { openVector() },
                onShowHelp = { showHelp = true },
                onRefreshStatus = { refreshStatus() }
            )
        }

        if (isImporting) {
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
                        Text("正在导入图片…")
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("使用说明") },
            text = {
                Text(
                    "1. 在 Vector 中启用 Wallpaper4 模块，并勾选 com.miui.miwallpaper。\n\n" +
                        "2. 点任意卡片进入裁剪；点右上角“换图”可从相册选择新图片。\n\n" +
                        "3. 双指缩放/拖动裁剪，点“确定”保存。\n\n" +
                        "4. 点“应用四张壁纸”，首次会请求 root 授权。\n\n" +
                        "5. 若未立即生效，锁屏再解锁一次。\n\n" +
                        "当前只接管静态图片壁纸；动态/视频壁纸会回退原生效果。"
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text("知道了")
                }
            }
        )
    }
}
