package com.wallpaper4.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File

class AppRepository(private val context: Context) {

    private val stateFile = File(context.filesDir, "wallpaper4_state.json")
    private val prefs = context.getSharedPreferences("wallpaper4", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<Map<Slot, SlotState>> = _state.asStateFlow()

    fun sourceFile(slot: Slot): File =
        File(context.filesDir, "sources/${slot.key}.jpg")

    fun renderedFile(slot: Slot): File =
        File(context.filesDir, "rendered/${slot.key}.jpg")

    @Synchronized
    fun updateSlot(slot: Slot, slotState: SlotState) {
        val next = _state.value.toMutableMap()
        next[slot] = slotState
        _state.value = next
        persist(next)
    }

    @Synchronized
    fun clearAll() {
        _state.value = emptyMap()
        persist(emptyMap())
    }

    /**
     * Copies the four bundled sample images into app storage once, so a fresh
     * install immediately shows content. The user can replace any slot later.
     */
    @Synchronized
    fun ensureDefaults() {
        if (prefs.getBoolean("defaults_done", false)) return

        val next = _state.value.toMutableMap()
        Slot.entries.forEach { slot ->
            val existing = next[slot]
            if (existing?.renderedPath?.let { File(it).exists() } == true) return@forEach

            val rendered = renderedFile(slot)
            val source = sourceFile(slot)
            rendered.parentFile?.mkdirs()
            source.parentFile?.mkdirs()

            runCatching {
                context.assets.open("defaults/${slot.key}.jpg").use { input ->
                    rendered.outputStream().use { output -> input.copyTo(output) }
                }
                rendered.copyTo(source, overwrite = true)
                next[slot] = SlotState(
                    sourcePath = source.absolutePath,
                    renderedPath = rendered.absolutePath,
                    crop = CropParams(),
                    updatedAt = System.currentTimeMillis()
                )
            }
        }

        _state.value = next
        persist(next)
        prefs.edit().putBoolean("defaults_done", true).apply()
    }

    private fun load(): Map<Slot, SlotState> {
        if (!stateFile.exists()) return emptyMap()
        return runCatching {
            val root = JSONObject(stateFile.readText())
            val result = mutableMapOf<Slot, SlotState>()
            Slot.entries.forEach { slot ->
                val item = root.optJSONObject(slot.key) ?: return@forEach
                val cropObject = item.optJSONObject("crop")
                val crop = CropParams(
                    scale = cropObject?.optDouble("scale", 1.0)?.toFloat() ?: 1f,
                    offsetX = cropObject?.optDouble("offsetX", 0.0)?.toFloat() ?: 0f,
                    offsetY = cropObject?.optDouble("offsetY", 0.0)?.toFloat() ?: 0f,
                    rotation = cropObject?.optInt("rotation", 0) ?: 0,
                    fitMode = runCatching {
                        FitMode.valueOf(cropObject?.optString("fitMode", FitMode.FILL.name) ?: FitMode.FILL.name)
                    }.getOrDefault(FitMode.FILL),
                    whiteBackground = cropObject?.optBoolean("whiteBackground", false) ?: false
                )
                result[slot] = SlotState(
                    sourcePath = item.optString("sourcePath").takeUnless { it.isBlank() },
                    renderedPath = item.optString("renderedPath").takeUnless { it.isBlank() },
                    crop = crop,
                    updatedAt = item.optLong("updatedAt", 0L)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    @Synchronized
    private fun persist(state: Map<Slot, SlotState>) {
        runCatching {
            val root = JSONObject()
            state.forEach { (slot, slotState) ->
                val item = JSONObject()
                item.put("sourcePath", slotState.sourcePath ?: "")
                item.put("renderedPath", slotState.renderedPath ?: "")
                item.put("updatedAt", slotState.updatedAt)
                item.put("crop", JSONObject().apply {
                    put("scale", slotState.crop.scale.toDouble())
                    put("offsetX", slotState.crop.offsetX.toDouble())
                    put("offsetY", slotState.crop.offsetY.toDouble())
                    put("rotation", slotState.crop.rotation)
                    put("fitMode", slotState.crop.fitMode.name)
                    put("whiteBackground", slotState.crop.whiteBackground)
                })
                root.put(slot.key, item)
            }
            val tmp = File(context.filesDir, "wallpaper4_state.json.tmp")
            tmp.writeText(root.toString(2))
            if (!tmp.renameTo(stateFile)) {
                stateFile.writeText(root.toString(2))
                tmp.delete()
            }
        }
    }
}
