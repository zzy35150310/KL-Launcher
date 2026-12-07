package com.kl.launcher.data.library

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.kl.launcher.data.db.LibraryDao
import com.kl.launcher.data.db.LibraryEntity
import com.kl.launcher.data.db.ResourceCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class ImportOutcome(
    val ok: Boolean,
    val message: String,
    val entity: LibraryEntity? = null,
    val inspection: ZipInspection? = null
)

enum class InstallChannel { DIRECT_MINECRAFT, TARGET_MINECRAFT, CHOOSER, FAILED }

data class InstallOutcome(val channel: InstallChannel, val message: String)

class LibraryManager(
    private val context: Context,
    private val dao: LibraryDao,
    private val minecraftPackage: String
) {

    private val libraryDir: File
        get() = File(context.filesDir, "library").apply { mkdirs() }

    private val iconDir: File
        get() = File(libraryDir, "icons").apply { mkdirs() }

    suspend fun import(uri: Uri, fallbackName: String? = null): ImportOutcome = withContext(Dispatchers.IO) {
        val name = resolveName(uri) ?: fallbackName ?: "imported_${System.currentTimeMillis()}"
        val safeName = sanitize(name)
        val temp = File(libraryDir, ".tmp_${System.currentTimeMillis()}_$safeName")
        var sha: String? = null
        try {
            sha = copyAndHash(context.contentResolver.openInputStream(uri)
                ?: return@withContext ImportOutcome(false, "无法读取该文件"), temp)
        } catch (e: Exception) {
            temp.delete()
            return@withContext ImportOutcome(false, "读取文件失败：${e.message}")
        }
        if (temp.length() == 0L) {
            temp.delete()
            return@withContext ImportOutcome(false, "文件为空")
        }
        val inspection = ZipInspector.inspect(temp, safeName)
        if (!inspection.valid) {
            temp.delete()
            return@withContext ImportOutcome(false, inspection.reason ?: "文件校验未通过", inspection = inspection)
        }

        val finalFile = uniqueTarget(safeName)
        if (!temp.renameTo(finalFile)) {
            temp.copyTo(finalFile, overwrite = true)
            temp.delete()
        }
        var iconPath: String? = null
        inspection.iconBytes?.let { bytes ->
            val icon = File(iconDir, "${sha?.take(16) ?: System.currentTimeMillis()}.png")
            runCatching { icon.writeBytes(bytes) }.onSuccess { iconPath = icon.absolutePath }
        }

        val entity = LibraryEntity(
            title = inspection.title.ifBlank { safeName.substringBeforeLast('.') },
            fileName = finalFile.name,
            category = inspection.category,
            localPath = finalFile.absolutePath,
            sizeBytes = finalFile.length(),
            sha256 = sha,
            packVersion = inspection.version,
            minEngine = inspection.minEngine,
            iconPath = iconPath
        )
        return@withContext try {
            val id = dao.insert(entity)
            ImportOutcome(true, "已导入：${entity.title}", entity.copy(id = id), inspection)
        } catch (e: Exception) {
            finalFile.delete()
            ImportOutcome(false, "写入资源库失败：${e.message}", inspection = inspection)
        }
    }

    suspend fun importLocal(source: File, displayName: String? = null): ImportOutcome = withContext(Dispatchers.IO) {
        if (!source.exists() || source.length() == 0L) return@withContext ImportOutcome(false, "文件不存在或为空")
        val name = sanitize(displayName ?: source.name)
        val inspection = ZipInspector.inspect(source, name)
        if (!inspection.valid) return@withContext ImportOutcome(false, inspection.reason ?: "文件校验未通过", inspection = inspection)
        val target = uniqueTarget(name)
        val sha = try {
            source.inputStream().use { ins ->
                val digest = MessageDigest.getInstance("SHA-256")
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    while (ins.read(buf).also { read = it } > 0) {
                        digest.update(buf, 0, read)
                        out.write(buf, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (e: Exception) {
            target.delete()
            return@withContext ImportOutcome(false, "复制文件失败：${e.message}")
        }
        var iconPath: String? = null
        inspection.iconBytes?.let { bytes ->
            val icon = File(iconDir, "${sha.take(16)}.png")
            runCatching { icon.writeBytes(bytes) }.onSuccess { iconPath = icon.absolutePath }
        }
        val entity = LibraryEntity(
            title = inspection.title.ifBlank { name.substringBeforeLast('.') },
            fileName = target.name,
            category = inspection.category,
            localPath = target.absolutePath,
            sizeBytes = target.length(),
            sha256 = sha,
            packVersion = inspection.version,
            minEngine = inspection.minEngine,
            iconPath = iconPath
        )
        try {
            val id = dao.insert(entity)
            ImportOutcome(true, "已导入：${entity.title}", entity.copy(id = id), inspection)
        } catch (e: Exception) {
            target.delete()
            ImportOutcome(false, "写入资源库失败：${e.message}", inspection = inspection)
        }
    }

    fun install(entity: LibraryEntity): InstallOutcome {
        val file = File(entity.localPath)
        if (!file.exists()) return InstallOutcome(InstallChannel.FAILED, "源文件已丢失，请重新导入")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = mimeFor(entity.fileName)
        val clip = ClipData.newRawUri(entity.fileName, uri)

        // 1. 直接定向到 Minecraft 的 VIEW
        val direct = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = clip
            setPackage(minecraftPackage)
        }
        if (tryStart(direct)) {
            return InstallOutcome(InstallChannel.DIRECT_MINECRAFT, "已交给 Minecraft 导入，请在游戏内查看提示")
        }

        // 2. 不带包名的 VIEW（交给系统选择）
        val open = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = clip
        }
        if (tryStart(open)) {
            return InstallOutcome(InstallChannel.CHOOSER, "已打开系统应用选择器，请选择 Minecraft")
        }

        // 3. SEND 定向
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = clip
            setPackage(minecraftPackage)
        }
        if (tryStart(send)) {
            return InstallOutcome(InstallChannel.TARGET_MINECRAFT, "已通过分享接口发送给 Minecraft")
        }

        // 4. SEND 选择器
        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = clip
            },
            "用 Minecraft 打开 ${entity.fileName}"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (tryStart(chooser)) {
            InstallOutcome(InstallChannel.CHOOSER, "已打开分享面板，请选择 Minecraft")
        } else {
            InstallOutcome(InstallChannel.FAILED, "系统没有可处理该文件的应用，请使用“导出文件”后在文件管理器中点击")
        }
    }

    fun shareIntent(entity: LibraryEntity): Intent? {
        val file = File(entity.localPath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = mimeFor(entity.fileName)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(entity.fileName, uri)
            },
            "分享 ${entity.fileName}"
        )
    }

    fun exportIntent(entity: LibraryEntity): Intent {
        val mime = mimeFor(entity.fileName)
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, entity.fileName)
        }
    }

    suspend fun delete(entity: LibraryEntity): Boolean = withContext(Dispatchers.IO) {
        runCatching { File(entity.localPath).delete() }
        entity.iconPath?.let { runCatching { File(it).delete() } }
        dao.delete(entity.id)
        true
    }

    suspend fun toggleFavorite(entity: LibraryEntity) {
        dao.setFavorite(entity.id, !entity.favorite)
    }

    fun mimeFor(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "mcpack" -> "application/x-minecraft-mcpack"
        "mcaddon" -> "application/x-minecraft-mcaddon"
        "mcworld" -> "application/x-minecraft-mcworld"
        "zip" -> "application/zip"
        else -> "application/octet-stream"
    }

    private fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    private fun uniqueTarget(name: String): File {
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var target = File(libraryDir, name)
        var index = 1
        while (target.exists()) {
            val suffix = "_$index" + if (ext.isNotEmpty()) ".$ext" else ""
            target = File(libraryDir, "$base$suffix")
            index++
        }
        return target
    }

    private fun resolveName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        } catch (e: Exception) {
            uri.lastPathSegment
        }
    }

    private fun sanitize(name: String): String {
        val cleaned = name.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_").trim()
        return cleaned.take(120).ifBlank { "resource_${System.currentTimeMillis()}.bin" }
    }

    private fun copyAndHash(input: InputStream, target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        input.use { ins ->
            target.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var read: Int
                while (ins.read(buf).also { read = it } > 0) {
                    digest.update(buf, 0, read)
                    out.write(buf, 0, read)
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun categoryLabel(category: String) = ResourceCategory.label(category)
}
