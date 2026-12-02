package com.nexahost.app.data

import android.content.Context
import com.nexahost.app.security.SecretStore
import org.json.JSONArray
import org.json.JSONObject

object HostTargetRepository {
    private const val PREFS_NAME = "nexahost_hosts"
    private const val TARGETS_KEY = "targets"

    fun load(context: Context): List<HostTarget> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(TARGETS_KEY, "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        HostTarget(
                            id = item.getString("id"),
                            name = item.getString("name"),
                            host = item.getString("host"),
                            port = item.optInt("port", 22),
                            username = item.getString("username"),
                            auth = runCatching { HostAuth.valueOf(item.optString("auth", "PASSWORD")) }.getOrDefault(HostAuth.PASSWORD),
                            javaCommand = item.optString("javaCommand", "java").ifBlank { "java" },
                            remoteDirectory = item.optString("remoteDirectory", "nexahost").ifBlank { "nexahost" },
                            hostKeyFingerprint = item.optString("hostKeyFingerprint").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, targets: List<HostTarget>) {
        val array = JSONArray()
        targets.forEach { target ->
            array.put(
                JSONObject()
                    .put("id", target.id)
                    .put("name", target.name)
                    .put("host", target.host)
                    .put("port", target.port)
                    .put("username", target.username)
                    .put("auth", target.auth.name)
                    .put("javaCommand", target.javaCommand)
                    .put("remoteDirectory", target.remoteDirectory)
                    .put("hostKeyFingerprint", target.hostKeyFingerprint ?: "")
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(TARGETS_KEY, array.toString())
            .apply()
    }

    fun emptySecrets(): HostSecrets = HostSecrets()

    fun secrets(context: Context, targetId: String): HostSecrets = HostSecrets(
        password = SecretStore.get(context, "host.$targetId.password"),
        privateKey = SecretStore.get(context, "host.$targetId.key"),
        passphrase = SecretStore.get(context, "host.$targetId.passphrase")
    )

    fun saveSecrets(context: Context, targetId: String, auth: HostAuth, secrets: HostSecrets) {
        when (auth) {
            HostAuth.PASSWORD -> {
                if (!secrets.password.isNullOrEmpty()) SecretStore.put(context, "host.$targetId.password", secrets.password)
                SecretStore.remove(context, "host.$targetId.key")
                SecretStore.remove(context, "host.$targetId.passphrase")
            }
            HostAuth.KEY -> {
                if (!secrets.privateKey.isNullOrBlank()) SecretStore.put(context, "host.$targetId.key", secrets.privateKey)
                if (!secrets.passphrase.isNullOrEmpty()) SecretStore.put(context, "host.$targetId.passphrase", secrets.passphrase)
                SecretStore.remove(context, "host.$targetId.password")
            }
        }
    }

    fun deleteSecrets(context: Context, targetId: String) {
        SecretStore.remove(context, "host.$targetId.password")
        SecretStore.remove(context, "host.$targetId.key")
        SecretStore.remove(context, "host.$targetId.passphrase")
    }
}
