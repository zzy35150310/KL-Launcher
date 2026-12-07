package com.kl.launcher.data.library

import com.kl.launcher.data.db.ResourceCategory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

data class ZipInspection(
    val valid: Boolean,
    val reason: String? = null,
    val category: String = ResourceCategory.OTHER,
    val title: String,
    val version: String? = null,
    val minEngine: String? = null,
    val entryCount: Int = 0,
    val unpackedBytes: Long = 0,
    val iconBytes: ByteArray? = null,
    val hasManifest: Boolean = false,
    val hasWorldData: Boolean = false,
    val warnings: List<String> = emptyList()
)

/**
 * 只读检查压缩包，不解压全部内容，避免 ZIP 炸弹与路径遍历。
 */
object ZipInspector {

    private const val MAX_ENTRIES = 6000
    private const val MAX_UNPACKED = 1_500L * 1024 * 1024
    private const val MAX_MANIFEST = 4L * 1024 * 1024
    private const val MAX_ICON = 2L * 1024 * 1024

    fun inspect(file: File, originalName: String): ZipInspection {
        val fallbackTitle = originalName.substringBeforeLast('.').ifBlank { "未命名资源" }
        if (!file.exists() || file.length() == 0L) {
            return ZipInspection(false, "文件为空或不存在", title = fallbackTitle)
        }
        val zip = try {
            ZipFile(file)
        } catch (e: Exception) {
            return ZipInspection(false, "不是有效的 ZIP 压缩包（mcpack/mcaddon/mcworld 本质都是 ZIP）", title = fallbackTitle)
        }
        return zip.use { z ->
            var count = 0
            var total = 0L
            val names = ArrayList<String>()
            val warnings = ArrayList<String>()
            val entries = z.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                count++
                if (count > MAX_ENTRIES) {
                    return@use ZipInspection(false, "压缩包条目超过 $MAX_ENTRIES 个，已拒绝处理", title = fallbackTitle)
                }
                val name = e.name
                if (!isSafeEntryName(name)) {
                    return@use ZipInspection(false, "压缩包包含非法路径：$name", title = fallbackTitle)
                }
                total += if (e.size > 0) e.size else 0L
                if (total > MAX_UNPACKED) {
                    return@use ZipInspection(false, "解压后体积超过 1.5GB，疑似异常压缩包", title = fallbackTitle)
                }
                if (e.compressedSize > 0 && e.size > 0 && e.size / e.compressedSize > 200 && e.size > 20L * 1024 * 1024) {
                    return@use ZipInspection(false, "压缩比异常（疑似 ZIP 炸弹），已拒绝处理", title = fallbackTitle)
                }
                if (e.method != java.util.zip.ZipEntry.STORED && e.method != java.util.zip.ZipEntry.DEFLATED) {
                    warnings += "包含非标准压缩方式的条目：$name"
                }
                names += name
            }

            val manifestEntry = names.firstOrNull {
                it.equals("manifest.json", true) ||
                    (it.count { c -> c == '/' } <= 1 && it.endsWith("/manifest.json", true))
            }
            val worldEntry = names.firstOrNull {
                it.equals("level.dat", true) || it.equals("levelname.txt", true) ||
                    ((it.count { c -> c == '/' } <= 1) && (it.endsWith("/level.dat", true) || it.endsWith("/levelname.txt", true)))
            }
            val hasManifest = manifestEntry != null
            val hasWorld = worldEntry != null

            var title = fallbackTitle
            var version: String? = null
            var minEngine: String? = null
            var category = ResourceCategory.OTHER
            var iconBytes: ByteArray? = null

            if (manifestEntry != null) {
                val entry = z.getEntry(manifestEntry)
                if (entry.size > MAX_MANIFEST) {
                    return@use ZipInspection(false, "manifest.json 过大（>4MB）", title = fallbackTitle)
                }
                val text = z.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
                val json = try {
                    JSONObject(text)
                } catch (e: Exception) {
                    return@use ZipInspection(false, "manifest.json 不是合法 JSON", title = fallbackTitle)
                }
                val header = json.optJSONObject("header")
                title = header?.optString("name")?.takeIf { it.isNotBlank() } ?: fallbackTitle
                version = header?.opt("version")?.let { versionToString(it) }
                minEngine = header?.opt("min_engine_version")?.let { versionToString(it) }
                val modules = json.optJSONArray("modules")
                category = detectCategory(modules)

                val folder = manifestEntry.substringBeforeLast('/', "")
                val iconName = if (folder.isEmpty()) "pack_icon.png" else "$folder/pack_icon.png"
                val iconEntry = z.getEntry(iconName)
                if (iconEntry != null && iconEntry.size in 1..MAX_ICON) {
                    iconBytes = z.getInputStream(iconEntry).use { it.readBytes() }
                }
            } else if (hasWorld) {
                category = ResourceCategory.MAP
                val nameEntry = names.firstOrNull { it.endsWith("levelname.txt", true) }
                if (nameEntry != null) {
                    runCatching {
                        val txt = z.getInputStream(z.getEntry(nameEntry)).use { it.readBytes().toString(Charsets.UTF_8) }
                        if (txt.isNotBlank()) title = txt.trim().take(80)
                    }
                }
            }

            val ext = originalName.substringAfterLast('.', "").lowercase()
            category = when {
                ext == "mcworld" -> ResourceCategory.MAP
                ext == "mcaddon" && category == ResourceCategory.OTHER -> ResourceCategory.ADDON
                else -> category
            }
            if (ext == "zip" && !hasManifest && !hasWorld) {
                warnings += "普通 ZIP：未检测到 manifest.json 或世界数据，可能不是可直接安装的基岩版资源"
            }
            if (!hasManifest && !hasWorld) {
                return@use ZipInspection(
                    valid = true,
                    reason = "未检测到 manifest.json / level.dat，将按“其他资源”归档",
                    category = ResourceCategory.OTHER,
                    title = fallbackTitle,
                    entryCount = count,
                    unpackedBytes = total,
                    warnings = warnings
                )
            }
            ZipInspection(
                valid = true,
                category = category,
                title = title,
                version = version,
                minEngine = minEngine,
                entryCount = count,
                unpackedBytes = total,
                iconBytes = iconBytes,
                hasManifest = hasManifest,
                hasWorldData = hasWorld,
                warnings = warnings
            )
        }
    }

    private fun detectCategory(modules: JSONArray?): String {
        if (modules == null) return ResourceCategory.MOD
        var hasResources = false
        var hasData = false
        for (i in 0 until modules.length()) {
            val type = modules.optJSONObject(i)?.optString("type")?.lowercase() ?: continue
            when {
                type.contains("resource") || type == "skin" -> hasResources = true
                type.contains("data") || type.contains("script") -> hasData = true
            }
        }
        return when {
            hasData && !hasResources -> ResourceCategory.ADDON
            hasResources && !hasData -> ResourceCategory.TEXTURE
            hasData && hasResources -> ResourceCategory.ADDON
            else -> ResourceCategory.MOD
        }
    }

    private fun versionToString(value: Any?): String? = when (value) {
        is JSONArray -> (0 until value.length()).joinToString(".") { value.opt(it).toString() }
        is String -> value
        is Number -> value.toString()
        else -> null
    }

    /**
     * 拒绝绝对路径、..、反斜杠、控制字符，防止解压时越界写入。
     */
    fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.length > 512) return false
        if (name.startsWith("/") || name.startsWith("\\")) return false
        if (name.contains('\\')) return false
        if (name.any { it.code < 0x20 }) return false
        val parts = name.split('/')
        return parts.none { it == ".." }
    }
}
