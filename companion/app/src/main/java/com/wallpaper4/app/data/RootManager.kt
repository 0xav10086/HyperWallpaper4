package com.wallpaper4.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

object RootManager {

    private const val TAG = "Wallpaper4Root"
    private const val SYSTEM_IMAGE_DIR =
        "/data/system/theme_magic/users/0/wallpaper/image"
    private val SU_CANDIDATES = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/debug_ramdisk/su",
        "su"
    )

    private fun suBinary(): String =
        SU_CANDIDATES.firstOrNull { it == "su" || File(it).canExecute() } ?: "su"

    @Volatile
    private var rootChecked: Boolean? = null

    suspend fun isRootAvailable(context: Context, force: Boolean = false): Boolean {
        if (!force) {
            rootChecked?.let { return it }
        }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val process = ProcessBuilder(suBinary(), "-c", "id")
                    .redirectErrorStream(true)
                    .start()
                val output = process.inputStream.bufferedReader().readText()
                val finished = process.waitFor(20, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroy()
                    Log.w(TAG, "root check timeout")
                    false
                } else {
                    val ok = output.contains("uid=0")
                    Log.i(TAG, "root check exit=${process.exitValue()} ok=$ok output=$output")
                    ok
                }
            }.onFailure {
                Log.e(TAG, "root check failed", it)
            }.getOrDefault(false)
        }
        rootChecked = result
        return result
    }

    suspend fun applyAll(
        context: Context,
        states: Map<Slot, SlotState>
    ): Result<String> {
        val files = states.mapNotNull { (slot, state) ->
            val path = state.renderedPath ?: return@mapNotNull null
            val file = File(path)
            if (file.exists()) slot to file else null
        }
        if (files.isEmpty()) {
            return Result.failure(IllegalStateException("还没有可应用的壁纸"))
        }

        val script = buildString {
            appendLine("set -e")
            appendLine("DST='$SYSTEM_IMAGE_DIR'")
            appendLine("mkdir -p \"\$DST\"")
            appendLine("rm -f \"\$DST\"/wallpaper4_*.jpg")
            files.forEach { (slot, file) ->
                appendLine("cp ${shellQuote(file.absolutePath)} \"\$DST/${slot.systemFileName}\"")
            }
            appendLine("chown system:system \"\$DST\"/wallpaper4_*.jpg 2>/dev/null || true")
            appendLine("chmod 644 \"\$DST\"/wallpaper4_*.jpg 2>/dev/null || true")
            appendLine("am force-stop com.miui.miwallpaper 2>/dev/null || true")
            appendLine("echo WALLPAPER4_OK")
        }
        return runRootScript(context, script)
    }

    suspend fun restore(context: Context): Result<String> {
        val script = buildString {
            appendLine("set -e")
            appendLine("DST='$SYSTEM_IMAGE_DIR'")
            appendLine("rm -f \"\$DST\"/wallpaper4_*.jpg")
            appendLine("am force-stop com.miui.miwallpaper 2>/dev/null || true")
            appendLine("echo WALLPAPER4_RESTORED")
        }
        return runRootScript(context, script)
    }

    private suspend fun runRootScript(context: Context, script: String): Result<String> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val scriptFile = File(context.cacheDir, "wallpaper4_apply.sh")
                scriptFile.writeText(script)
                val process = ProcessBuilder(
                    suBinary(),
                    "-c",
                    "sh ${shellQuote(scriptFile.absolutePath)}"
                ).redirectErrorStream(true).start()

                val output = process.inputStream.bufferedReader().readText()
                val finished = process.waitFor(30, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroy()
                    error("root 执行超时")
                }
                val exitCode = process.exitValue()
                Log.i(TAG, "root script exit=$exitCode output=$output")
                if (exitCode != 0) {
                    error("root 执行失败（$exitCode）：$output")
                }
                output
            }
        }
    }

    private fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }
}
