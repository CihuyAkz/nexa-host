package com.nexahost.app.data

enum class HostAuth { PASSWORD, KEY }

data class HostTarget(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val auth: HostAuth = HostAuth.PASSWORD,
    val javaCommand: String = "java",
    val remoteDirectory: String = "nexahost",
    val hostKeyFingerprint: String? = null
) {
    companion object {
        const val LOCAL_ID = "local"
        const val LOCAL_NAME = "This device (Local)"
    }
}

data class HostSecrets(
    val password: String? = null,
    val privateKey: String? = null,
    val passphrase: String? = null
)
