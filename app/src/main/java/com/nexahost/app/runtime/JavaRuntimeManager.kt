package com.nexahost.app.runtime

import android.content.Context
import android.net.Uri
import android.os.Build
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.Properties
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class JavaRuntime(
    val id: String,
    val name: String,
    val homePath: String,
    val javaPath: String,
    val versionText: String,
    val majorVersion: Int
)

object JavaRuntimeManager {
    private const val RUNTIME_FOLDER = "runtimes"
    private const val MAX_ENTRIES = 100_000
    private const val MAX_UNPACKED_BYTES = 1_500L * 1024L * 1024L

    fun installed(context: Context): List<JavaRuntime> {
        val root = File(context.filesDir, RUNTIME_FOLDER)
        if (!root.exists()) return emptyList()
        return root.listFiles()?.filter { it.isDirectory }?.mapNotNull { directory ->
            val executable = findJavaExecutable(directory) ?: return@mapNotNull null
            val metadata = Properties()
            runCatching { File(directory, "runtime.properties").inputStream().use(metadata::load) }
            JavaRuntime(
                id = directory.name,
                name = metadata.getProperty("name", directory.name),
                homePath = executable.parentFile?.parentFile?.absolutePath ?: directory.absolutePath,
                javaPath = executable.absolutePath,
                versionText = metadata.getProperty("version", "Installed runtime"),
                majorVersion = metadata.getProperty("major", "0").toIntOrNull() ?: 0
            )
        }?.sortedBy { it.name } ?: emptyList()
    }

    fun importZip(context: Context, source: Uri): JavaRuntime {
        val root = File(context.filesDir, RUNTIME_FOLDER).apply { mkdirs() }
        val id = "runtime-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}"
        val staging = File(root, ".import-$id")
        if (!staging.mkdirs()) throw IllegalStateException("Could not create the runtime import directory.")
        var installedDirectory: File? = null
        try {
            var totalBytes = 0L
            var entryCount = 0
            val input = context.contentResolver.openInputStream(source)
                ?: throw IllegalArgumentException("The selected archive could not be opened.")
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entryCount += 1
                    if (entryCount > MAX_ENTRIES) throw IllegalArgumentException("The runtime archive contains too many files.")
                    val entryName = entry.name.replace('\\', '/')
                    if (entryName.startsWith('/') || entryName.split('/').any { it == ".." } || entryName.contains(':')) {
                        throw IllegalArgumentException("The runtime archive contains an unsafe file path.")
                    }
                    val target = File(staging, entryName).canonicalFile
                    val stagingPath = staging.canonicalPath + File.separator
                    if (!target.path.startsWith(stagingPath)) throw IllegalArgumentException("The runtime archive contains an unsafe file path.")
                    if (entry.isDirectory) {
                        if (!target.mkdirs() && !target.isDirectory) throw IllegalStateException("Could not create a runtime directory.")
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count <= 0) break
                                totalBytes += count
                                if (totalBytes > MAX_UNPACKED_BYTES) throw IllegalArgumentException("The unpacked runtime is larger than 1.5 GB.")
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            val javaExecutable = findJavaExecutable(staging)
                ?: throw IllegalArgumentException("No bin/java executable was found. Import a Java runtime archive, not a JDK source archive.")
            if (!javaExecutable.setExecutable(true, false) && !javaExecutable.canExecute()) {
                throw IllegalStateException("The Java executable could not be marked as executable.")
            }
            val version = runVersionCheck(javaExecutable)
            val finalDirectory = File(root, id)
            if (!staging.renameTo(finalDirectory)) throw IllegalStateException("Could not finalize the runtime installation.")
            installedDirectory = finalDirectory
            val finalExecutable = findJavaExecutable(finalDirectory)
                ?: throw IllegalStateException("The runtime executable was lost during installation.")
            markNativeToolsExecutable(finalExecutable, finalDirectory)
            val major = parseMajorVersion(version)
            val displayName = "Java $major · ${Build.SUPPORTED_ABIS.firstOrNull() ?: "Android"}"
            val metadata = Properties().apply {
                setProperty("name", displayName)
                setProperty("version", version.ifBlank { "Java runtime" })
                setProperty("major", major.toString())
            }
            File(finalDirectory, "runtime.properties").outputStream().use { metadata.store(it, null) }
            return JavaRuntime(
                id = id,
                name = displayName,
                homePath = finalExecutable.parentFile?.parentFile?.absolutePath ?: finalDirectory.absolutePath,
                javaPath = finalExecutable.absolutePath,
                versionText = version.ifBlank { "Java runtime" },
                majorVersion = major
            )
        } catch (error: Throwable) {
            staging.deleteRecursively()
            installedDirectory?.deleteRecursively()
            throw error
        }
    }

    private fun markNativeToolsExecutable(javaExecutable: File, runtimeRoot: File) {
        javaExecutable.setExecutable(true, false)
        javaExecutable.parentFile?.listFiles()?.filter { it.isFile }?.forEach { it.setExecutable(true, false) }
        runtimeRoot.walkTopDown().maxDepth(4).filter { it.isFile && it.name == "jspawnhelper" }.forEach { it.setExecutable(true, false) }
    }

    fun remove(context: Context, runtimeId: String): Boolean {
        if (runtimeId.isBlank() || runtimeId.contains('/') || runtimeId.contains('\\')) return false
        val target = File(File(context.filesDir, RUNTIME_FOLDER), runtimeId)
        return target.isDirectory && target.deleteRecursively()
    }

    fun detectCompatibleRuntime(context: Context, runtimeId: String?): JavaRuntime? {
        val runtimes = installed(context)
        return runtimes.firstOrNull { it.id == runtimeId } ?: runtimes.firstOrNull()
    }

    private fun findJavaExecutable(root: File): File? {
        val direct = File(root, "bin/java")
        if (direct.isFile) return direct
        return root.walkTopDown().maxDepth(7).firstOrNull { file ->
            file.isFile && file.name == "java" && file.parentFile?.name == "bin"
        }
    }

    fun probe(javaPath: String): Result<String> = runCatching { runVersionCheck(File(javaPath)) }

    private fun runVersionCheck(executable: File): String {
        val process = try {
            ProcessBuilder(executable.absolutePath, "-version")
                .redirectErrorStream(true)
                .start()
        } catch (error: Throwable) {
            throw IllegalArgumentException("This runtime cannot execute on this Android device: ${error.message ?: "process launch failed"}")
        }
        if (!process.waitFor(12, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IllegalArgumentException("The Java runtime version check timed out.")
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        if (process.exitValue() != 0 || output.isBlank()) {
            throw IllegalArgumentException("The runtime failed its Java version check. It may not be Android-compatible. ${output.take(180)}")
        }
        return output.lines().firstOrNull().orEmpty()
    }

    fun parseMajorVersion(versionText: String): Int {
        val match = Regex("(?:version \\\"|openjdk )([0-9]+)(?:\\.|\\\")").find(versionText)
        val raw = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return if (raw == 1) {
            Regex("1\\.([0-9]+)").find(versionText)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        } else raw
    }
}
