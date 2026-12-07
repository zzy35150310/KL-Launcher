package com.kl.launcher.data.server

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 我自己添加的服务器。
 *
 * 只是「地址 + 端口 + 一个记得住的名字」，存在本地 SharedPreferences 里，
 * 不上传、不同步。连接时仍然走 minecraft:// 深链交给游戏。
 */
data class SavedServer(
    val id: Long,
    val name: String,
    val host: String,
    val port: Int
) {
    /** 拼成 host:port，交给 MinecraftManager.openServer 解析 */
    fun address(): String = if (port == 19132) host else "$host:$port"

    fun display(): String = "$host:$port"
}

class SavedServers(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("kl_saved_servers", Context.MODE_PRIVATE)

    fun all(): List<SavedServer> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val host = o.optString("host").trim()
                if (host.isBlank()) return@mapNotNull null
                SavedServer(
                    id = o.optLong("id", System.currentTimeMillis()),
                    name = o.optString("name").trim().ifBlank { host },
                    host = host,
                    port = o.optInt("port", 19132).let { if (it in 1..65535) it else 19132 }
                )
            }
        }.getOrDefault(emptyList())
    }

    /** 同名同地址视为同一台，覆盖而不重复 */
    fun add(name: String, host: String, port: Int): SavedServer? {
        val cleanHost = host.trim()
            .removePrefix("minecraft://")
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
            .trim()
        if (cleanHost.isBlank()) return null
        val safePort = if (port in 1..65535) port else 19132
        val entry = SavedServer(
            id = System.currentTimeMillis(),
            name = name.trim().ifBlank { cleanHost },
            host = cleanHost,
            port = safePort
        )
        val list = all().filterNot { it.host == entry.host && it.port == entry.port } + entry
        write(list)
        return entry
    }

    fun remove(id: Long) {
        write(all().filterNot { it.id == id })
    }

    private fun write(list: List<SavedServer>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("host", s.host)
                put("port", s.port)
            })
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "servers"
    }
}
