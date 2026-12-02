package com.nexahost.app.data

data class ServerConfig(
    val id: String,
    val name: String,
    val minecraftVersion: String,
    val loader: String,
    val loaderVersion: String,
    val resourceProfile: String,
    val minRamMb: Int,
    val maxRamMb: Int,
    val cpuCores: Int,
    val port: Int,
    val maxPlayers: Int,
    val iconPath: String?,
    val serverJarPath: String? = null,
    val eulaAccepted: Boolean = false,
    val isPinned: Boolean = false,
    val serverArtifactSource: String? = null,
    val serverArtifactVersion: String? = null,
    val requiredJavaMajor: Int? = null,
    val serverArtifactSha1: String? = null,
    val serverArtifactSha256: String? = null,
    val hostTargetId: String = HostTarget.LOCAL_ID
)

data class ResourceProfile(
    val name: String,
    val description: String,
    val minRamMb: Int,
    val maxRamMb: Int,
    val cpuCores: Int
)

val resourceProfiles = listOf(
    ResourceProfile("Eco", "Lower resource target for lighter servers", 512, 1024, 1),
    ResourceProfile("Balanced", "A general-purpose starting profile", 512, 2048, 2),
    ResourceProfile("Performance", "Higher resource target when the device has enough headroom", 1024, 3072, 3),
    ResourceProfile("Custom", "Choose the resource values yourself", 512, 2048, 2)
)

val minecraftVersions = listOf(
    "26.3",
    "26.2",
    "26.1.2",
    "1.21.11",
    "1.21.10",
    "1.21.9",
    "1.21.8",
    "1.21.7",
    "1.21.6",
    "1.21.5",
    "1.21.4",
    "1.21.1",
    "1.20.6",
    "1.20.4",
    "1.20.1",
    "1.19.4",
    "1.18.2"
)

val serverLoaders = listOf(
    "Paper",
    "Vanilla",
    "Spigot",
    "Purpur",
    "Folia",
    "Fabric",
    "Forge",
    "NeoForge",
    "Quilt"
)
