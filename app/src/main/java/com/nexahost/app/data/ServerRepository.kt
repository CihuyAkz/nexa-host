package com.nexahost.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ServerRepository {
    private const val PREFS_NAME = "nexahost_data"
    private const val SERVERS_KEY = "servers"

    fun load(context: Context): List<ServerConfig> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(SERVERS_KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        ServerConfig(
                            id = item.getString("id"),
                            name = item.getString("name"),
                            minecraftVersion = item.getString("minecraftVersion"),
                            loader = item.getString("loader"),
                            loaderVersion = item.optString("loaderVersion", "Auto"),
                            resourceProfile = item.getString("resourceProfile"),
                            minRamMb = item.optInt("minRamMb", 512),
                            maxRamMb = item.optInt("maxRamMb", 2048),
                            cpuCores = item.optInt("cpuCores", 2),
                            port = item.optInt("port", 25565),
                            maxPlayers = item.optInt("maxPlayers", 20),
                            iconPath = item.optString("iconPath").takeIf { it.isNotBlank() },
                            serverJarPath = item.optString("serverJarPath").takeIf { it.isNotBlank() },
                            eulaAccepted = item.optBoolean("eulaAccepted", false),
                            isPinned = item.optBoolean("isPinned", false),
                            serverArtifactSource = item.optString("serverArtifactSource").takeIf { it.isNotBlank() },
                            serverArtifactVersion = item.optString("serverArtifactVersion").takeIf { it.isNotBlank() },
                            requiredJavaMajor = item.optInt("requiredJavaMajor", 0).takeIf { it > 0 },
                            serverArtifactSha1 = item.optString("serverArtifactSha1").takeIf { it.isNotBlank() },
                            serverArtifactSha256 = item.optString("serverArtifactSha256").takeIf { it.isNotBlank() },
                            hostTargetId = item.optString("hostTargetId", HostTarget.LOCAL_ID).ifBlank { HostTarget.LOCAL_ID }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, servers: List<ServerConfig>) {
        val array = JSONArray()
        servers.forEach { server ->
            array.put(
                JSONObject()
                    .put("id", server.id)
                    .put("name", server.name)
                    .put("minecraftVersion", server.minecraftVersion)
                    .put("loader", server.loader)
                    .put("loaderVersion", server.loaderVersion)
                    .put("resourceProfile", server.resourceProfile)
                    .put("minRamMb", server.minRamMb)
                    .put("maxRamMb", server.maxRamMb)
                    .put("cpuCores", server.cpuCores)
                    .put("port", server.port)
                    .put("maxPlayers", server.maxPlayers)
                    .put("iconPath", server.iconPath ?: "")
                    .put("serverJarPath", server.serverJarPath ?: "")
                    .put("eulaAccepted", server.eulaAccepted)
                    .put("isPinned", server.isPinned)
                    .put("serverArtifactSource", server.serverArtifactSource ?: "")
                    .put("serverArtifactVersion", server.serverArtifactVersion ?: "")
                    .put("requiredJavaMajor", server.requiredJavaMajor ?: 0)
                    .put("serverArtifactSha1", server.serverArtifactSha1 ?: "")
                    .put("serverArtifactSha256", server.serverArtifactSha256 ?: "")
                    .put("hostTargetId", server.hostTargetId)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SERVERS_KEY, array.toString())
            .apply()
    }
}
