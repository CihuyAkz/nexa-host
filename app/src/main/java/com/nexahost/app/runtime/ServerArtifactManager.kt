package com.nexahost.app.runtime

import android.content.Context
import com.nexahost.app.data.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipFile

data class ServerArtifactInstallResult(
    val filePath: String,
    val source: String,
    val versionLabel: String,
    val resolvedLoaderVersion: String,
    val requiredJavaMajor: Int?,
    val sha1: String?,
    val sha256: String?
)

data class ArtifactDownloadProgress(
    val stage: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null
) {
    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { (downloadedBytes.toFloat() / it).coerceIn(0f, 1f) }
}

object ServerArtifactManager {
    private const val USER_AGENT = "NexaHost/0.1.0 (https://youtube.com/@cihuyakzyt)"
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 90_000
    private const val MAX_ARTIFACT_BYTES = 1_500L * 1024L * 1024L
    private const val MOJANG_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private const val PAPER_BASE = "https://fill.papermc.io/v3/projects"
    private const val PURPUR_BASE = "https://api.purpurmc.org/v2/purpur"
    private const val FABRIC_BASE = "https://meta.fabricmc.net/v2/versions"

    fun supportsAutomaticInstall(loader: String): Boolean = loader in setOf(
        "Vanilla", "Paper", "Folia", "Purpur", "Fabric"
    )

    fun installHelp(loader: String): String = when (loader) {
        "Spigot" -> "Spigot automatic BuildTools compilation is not integrated yet. Import a prebuilt, runnable Spigot server JAR."
        "Forge" -> "Forge installer and generated library launch profiles are not integrated yet. A single imported JAR is usually not sufficient for modern Forge servers."
        "NeoForge" -> "NeoForge installer and generated library launch profiles are not integrated yet. A single imported JAR may not be sufficient for modern NeoForge servers."
        "Quilt" -> "Quilt installer and launch-profile support are not integrated yet. Import a standalone runnable launcher only if your server package supports it."
        else -> "Automatic server download is not available for this loader yet. You can import a compatible server JAR."
    }

    suspend fun availableMinecraftVersions(loader: String): List<String> = withContext(Dispatchers.IO) {
        when (loader) {
            "Paper" -> paperVersions("paper")
            "Folia" -> paperVersions("folia")
            "Purpur" -> purpurVersions()
            "Fabric" -> fabricGameVersions()
            else -> vanillaReleaseVersions()
        }
    }

    suspend fun install(
        context: Context,
        server: ServerConfig,
        onProgress: (ArtifactDownloadProgress) -> Unit = {}
    ): ServerArtifactInstallResult = withContext(Dispatchers.IO) {
        require(!ServerProcessEngine.isRunning(server.id)) { "Stop this server before downloading or replacing its server software." }
        require(supportsAutomaticInstall(server.loader)) {
            installHelp(server.loader)
        }
        require(server.id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "Invalid server identifier." }
        require(server.minecraftVersion.matches(Regex("[A-Za-z0-9._-]{1,40}"))) {
            "Invalid Minecraft version value. Select a version from the catalog."
        }

        onProgress(ArtifactDownloadProgress("Resolving ${server.loader} server artifact"))
        val resolved = resolve(server)
        require(resolved.url.startsWith("https://")) { "The provider returned an insecure download URL." }

        val serverDirectory = File(context.filesDir, "server-data/${server.id}").apply {
            if (!exists() && !mkdirs()) throw IllegalStateException("Could not create the server directory.")
            if (!isDirectory) throw IllegalStateException("The server data path is not a directory.")
        }
        val temporaryFile = File(serverDirectory, ".server.jar.part")
        val targetFile = File(serverDirectory, "server.jar")
        val backupFile = File(serverDirectory, ".server.jar.previous")
        temporaryFile.delete()
        val hadPreviousArtifact = targetFile.isFile
        var previousMoved = false
        var installationCommitted = false

        try {
            download(resolved.url, temporaryFile, onProgress)
            if (!temporaryFile.isFile || temporaryFile.length() < 1024L) {
                throw IllegalStateException("The downloaded artifact is empty or incomplete.")
            }
            val actualSha1 = sha1(temporaryFile)
            val actualSha256 = sha256(temporaryFile)
            if (!resolved.sha1.isNullOrBlank() && !actualSha1.equals(resolved.sha1, ignoreCase = true)) {
                throw IllegalStateException("SHA-1 verification failed. The downloaded file was discarded.")
            }
            if (!resolved.sha256.isNullOrBlank() && !actualSha256.equals(resolved.sha256, ignoreCase = true)) {
                throw IllegalStateException("SHA-256 verification failed. The downloaded file was discarded.")
            }
            validateJar(temporaryFile)
            backupFile.delete()
            if (targetFile.exists()) {
                if (!targetFile.renameTo(backupFile)) {
                    targetFile.copyTo(backupFile, overwrite = true)
                    if (!targetFile.delete()) throw IllegalStateException("Could not stage the existing server JAR for replacement.")
                }
                previousMoved = true
            }
            if (!temporaryFile.renameTo(targetFile)) {
                temporaryFile.copyTo(targetFile, overwrite = true)
                temporaryFile.delete()
            }
            ServerPropertiesWriter.apply(serverDirectory, server)
            server.iconPath?.let { iconPath ->
                val icon = File(iconPath)
                if (icon.isFile) icon.copyTo(File(serverDirectory, "server-icon.png"), overwrite = true)
            }
            JSONObject()
                .put("loader", server.loader)
                .put("minecraftVersion", server.minecraftVersion)
                .put("artifact", resolved.versionLabel)
                .put("downloadSource", resolved.source)
                .put("sha1", actualSha1)
                .put("sha256", actualSha256)
                .put("requiredJavaMajor", resolved.requiredJavaMajor ?: JSONObject.NULL)
                .put("installedAt", System.currentTimeMillis())
                .toString(2)
                .let { File(serverDirectory, "server-install.json").writeText(it) }
            installationCommitted = true
            backupFile.delete()
            onProgress(ArtifactDownloadProgress("Server software installed", targetFile.length(), targetFile.length()))
            ServerArtifactInstallResult(
                filePath = targetFile.absolutePath,
                source = resolved.source,
                versionLabel = resolved.versionLabel,
                resolvedLoaderVersion = resolved.resolvedLoaderVersion,
                requiredJavaMajor = resolved.requiredJavaMajor,
                sha1 = actualSha1,
                sha256 = actualSha256
            )
        } catch (error: Throwable) {
            temporaryFile.delete()
            if (!installationCommitted) {
                if (previousMoved && backupFile.isFile) {
                    targetFile.delete()
                    if (!backupFile.renameTo(targetFile)) backupFile.copyTo(targetFile, overwrite = true)
                } else if (!hadPreviousArtifact) {
                    targetFile.delete()
                }
            }
            throw error
        }
    }

    private data class ResolvedArtifact(
        val url: String,
        val sha1: String?,
        val sha256: String?,
        val source: String,
        val versionLabel: String,
        val resolvedLoaderVersion: String,
        val requiredJavaMajor: Int?
    )

    private fun resolve(server: ServerConfig): ResolvedArtifact {
        val gameVersion = server.minecraftVersion
        if (server.loader == "Vanilla") return resolveVanilla(gameVersion)
        val javaMajor = fetchRequiredJavaMajor(gameVersion)
        return when (server.loader) {
            "Paper", "Folia" -> resolvePaperFamily(server.loader.lowercase(Locale.ROOT), gameVersion, javaMajor)
            "Purpur" -> ResolvedArtifact(
                url = "$PURPUR_BASE/${encode(gameVersion)}/latest/download",
                sha1 = null,
                sha256 = null,
                source = "PurpurMC Downloads API",
                versionLabel = "$gameVersion · latest build",
                resolvedLoaderVersion = "latest",
                requiredJavaMajor = javaMajor
            )
            "Fabric" -> resolveFabric(gameVersion, javaMajor)
            else -> throw IllegalArgumentException(installHelp(server.loader))
        }
    }

    private fun resolvePaperFamily(project: String, gameVersion: String, javaMajor: Int?): ResolvedArtifact {
        val endpoint = "$PAPER_BASE/$project/versions/${encode(gameVersion)}/builds"
        val response = JSONArray(fetchText(endpoint))
        var selected: JSONObject? = null
        var index = 0
        while (index < response.length()) {
            val build = response.optJSONObject(index)
            if (build != null && build.optString("channel") == "STABLE") {
                val downloads = build.optJSONObject("downloads")
                val serverDownload = downloads?.optJSONObject("server:default")
                val downloadUrl = serverDownload?.optString("url").orEmpty()
                val buildId = build.optInt("id", -1)
                val selectedId = selected?.optInt("id", -1) ?: -1
                if (downloadUrl.startsWith("https://") && buildId > selectedId) selected = build
            }
            index += 1
        }
        val build = selected ?: throw IllegalStateException("No stable ${project.replaceFirstChar { it.uppercase() }} build was found for Minecraft $gameVersion.")
        val download = build.getJSONObject("downloads").getJSONObject("server:default")
        val buildId = build.optInt("id", -1)
        val checksums = download.optJSONObject("checksums")
        val checksum = checksums?.optString("sha1")?.takeIf { it.matches(Regex("[a-fA-F0-9]{40}")) }
        return ResolvedArtifact(
            url = download.getString("url"),
            sha1 = checksum,
            sha256 = checksums?.optString("sha256")?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) },
            source = "PaperMC Downloads Service",
            versionLabel = "$gameVersion · build $buildId",
            resolvedLoaderVersion = buildId.takeIf { it >= 0 }?.toString() ?: "stable",
            requiredJavaMajor = javaMajor
        )
    }

    private fun resolveVanilla(gameVersion: String): ResolvedArtifact {
        val manifest = JSONObject(fetchText(MOJANG_MANIFEST))
        val versions = manifest.getJSONArray("versions")
        var metadataUrl: String? = null
        for (index in 0 until versions.length()) {
            val entry = versions.getJSONObject(index)
            if (entry.optString("id") == gameVersion && entry.optString("type") == "release") {
                metadataUrl = entry.optString("url")
                break
            }
        }
        val url = metadataUrl ?: throw IllegalArgumentException("Minecraft release $gameVersion was not found in Mojang's version manifest.")
        val metadata = JSONObject(fetchText(url))
        val server = metadata.optJSONObject("downloads")?.optJSONObject("server")
            ?: throw IllegalStateException("Mojang did not publish a dedicated server JAR for $gameVersion.")
        return ResolvedArtifact(
            url = server.getString("url"),
            sha1 = server.optString("sha1").takeIf { it.matches(Regex("[a-fA-F0-9]{40}")) },
            sha256 = null,
            source = "Mojang Version Manifest",
            versionLabel = gameVersion,
            resolvedLoaderVersion = gameVersion,
            requiredJavaMajor = metadata.optJSONObject("javaVersion")?.optInt("majorVersion")?.takeIf { it > 0 }
        )
    }

    private fun resolveFabric(gameVersion: String, javaMajor: Int?): ResolvedArtifact {
        val loaders = JSONArray(fetchText("$FABRIC_BASE/loader/${encode(gameVersion)}"))
        val loaderVersion = firstStableVersion(loaders, "loader")
            ?: throw IllegalStateException("No stable Fabric Loader is available for Minecraft $gameVersion.")
        val installers = JSONArray(fetchText("$FABRIC_BASE/installer"))
        val installerVersion = firstStableVersion(installers, null)
            ?: throw IllegalStateException("No stable Fabric Installer is available.")
        val url = "https://meta.fabricmc.net/v2/versions/loader/${encode(gameVersion)}/${encode(loaderVersion)}/${encode(installerVersion)}/server/jar"
        return ResolvedArtifact(
            url = url,
            sha1 = null,
            sha256 = null,
            source = "Fabric Meta Server Bootstrap",
            versionLabel = "$gameVersion · Loader $loaderVersion",
            resolvedLoaderVersion = loaderVersion,
            requiredJavaMajor = javaMajor
        )
    }

    private fun firstStableVersion(array: JSONArray, nestedObjectName: String?): String? {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            if (!item.optBoolean("stable", false)) continue
            val value = if (nestedObjectName == null) item.optString("version") else item.optJSONObject(nestedObjectName)?.optString("version")
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun fetchRequiredJavaMajor(gameVersion: String): Int? = runCatching {
        val manifest = JSONObject(fetchText(MOJANG_MANIFEST))
        val versions = manifest.getJSONArray("versions")
        var metadataUrl: String? = null
        for (index in 0 until versions.length()) {
            val entry = versions.getJSONObject(index)
            if (entry.optString("id") == gameVersion && entry.optString("type") == "release") {
                metadataUrl = entry.optString("url")
                break
            }
        }
        val url = metadataUrl ?: return@runCatching null
        JSONObject(fetchText(url)).optJSONObject("javaVersion")?.optInt("majorVersion")?.takeIf { it > 0 }
    }.getOrNull()

    private fun paperVersions(project: String): List<String> {
        val root = JSONObject(fetchText("$PAPER_BASE/$project"))
        val groups = root.optJSONObject("versions") ?: return emptyList()
        val result = mutableListOf<String>()
        val keys = groups.keys()
        while (keys.hasNext()) {
            val group = groups.optJSONArray(keys.next()) ?: continue
            for (index in 0 until group.length()) {
                val version = group.optString(index)
                if (isReleaseVersion(version)) result.add(version)
            }
        }
        return result.distinct()
    }

    private fun purpurVersions(): List<String> {
        val root = JSONObject(fetchText("$PURPUR_BASE/"))
        val versions = root.optJSONArray("versions") ?: return emptyList()
        return (0 until versions.length()).mapNotNull { versions.optString(it).takeIf(String::isNotBlank) }.reversed()
    }

    private fun fabricGameVersions(): List<String> {
        val versions = JSONArray(fetchText("$FABRIC_BASE/game"))
        return buildList {
            for (index in 0 until versions.length()) {
                val item = versions.optJSONObject(index) ?: continue
                if (item.optBoolean("stable", false)) item.optString("version").takeIf(String::isNotBlank)?.let(::add)
            }
        }
    }

    private fun vanillaReleaseVersions(): List<String> {
        val manifest = JSONObject(fetchText(MOJANG_MANIFEST))
        val versions = manifest.optJSONArray("versions") ?: return emptyList()
        return buildList {
            for (index in 0 until versions.length()) {
                val entry = versions.optJSONObject(index) ?: continue
                if (entry.optString("type") == "release") entry.optString("id").takeIf(String::isNotBlank)?.let(::add)
            }
        }
    }

    private fun isReleaseVersion(value: String): Boolean = value.matches(Regex("\\d+(?:\\.\\d+){1,2}"))

    private fun fetchText(urlText: String): String {
        val connection = URL(urlText).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept", "application/json, application/java-archive, */*")
        connection.setRequestProperty("User-Agent", USER_AGENT)
        try {
            val status = connection.responseCode
            if (connection.url.protocol != "https") throw IllegalStateException("The provider redirected to a non-HTTPS URL.")
            val input = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = input?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = body.take(240)
                throw IllegalStateException("Download provider returned HTTP $status${if (detail.isBlank()) "." else ": $detail"}")
            }
            if (body.isBlank()) throw IllegalStateException("The provider returned an empty response.")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun download(
        urlText: String,
        target: File,
        onProgress: (ArtifactDownloadProgress) -> Unit
    ) {
        onProgress(ArtifactDownloadProgress("Downloading server JAR"))
        val connection = URL(urlText).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", "application/java-archive, application/octet-stream, */*")
        try {
            val status = connection.responseCode
            if (connection.url.protocol != "https") throw IllegalStateException("The download redirected to a non-HTTPS URL.")
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty().take(180)
                throw IllegalStateException("Server download failed with HTTP $status${if (detail.isBlank()) "." else ": $detail"}")
            }
            val total = connection.contentLengthLong.takeIf { it > 0L }
            if (total != null && total > MAX_ARTIFACT_BYTES) throw IllegalStateException("The server artifact is larger than the 1.5 GB safety limit.")
            var received = 0L
            connection.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var lastUpdate = System.currentTimeMillis()
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        received += count
                        if (received > MAX_ARTIFACT_BYTES) throw IllegalStateException("The downloaded artifact exceeded the 1.5 GB safety limit.")
                        output.write(buffer, 0, count)
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate >= 250L) {
                            onProgress(ArtifactDownloadProgress("Downloading server JAR", received, total))
                            lastUpdate = now
                        }
                    }
                    output.fd.sync()
                }
            }
            onProgress(ArtifactDownloadProgress("Verifying downloaded server JAR", received, total ?: received))
        } finally {
            connection.disconnect()
        }
    }

    private fun sha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }


    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    private fun validateJar(file: File) {
        try {
            ZipFile(file).use { archive ->
                if (!archive.entries().hasMoreElements()) throw IllegalStateException("The downloaded JAR archive contains no entries.")
            }
        } catch (error: Throwable) {
            throw IllegalStateException("The downloaded file is not a valid Java archive.", error)
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
