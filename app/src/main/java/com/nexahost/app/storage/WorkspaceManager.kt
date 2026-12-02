package com.nexahost.app.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

object WorkspaceManager {
    private val rootFolders = listOf("servers", "downloads", "cache", "profiles", "backups", "settings")
    private val coreFolders = listOf("runtime", "libraries", "tools")
    private val serverFolders = listOf("config", "plugins", "mods", "logs", "backups", "world")

    fun initialize(context: Context, treeUri: Uri): Boolean {
        return runCatching {
            val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return false
            val root = workspaceRoot(tree) ?: return false
            val core = findOrCreateDirectory(root, "core") ?: return false
            coreFolders.forEach { findOrCreateDirectory(core, it) ?: return false }
            rootFolders.forEach { findOrCreateDirectory(root, it) ?: return false }
            true
        }.getOrDefault(false)
    }

    fun createServerDirectory(context: Context, treeUri: Uri?, serverId: String): Boolean {
        if (treeUri == null || !serverId.matches(Regex("[A-Za-z0-9_-]{1,80}"))) return false
        return runCatching {
            val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return false
            val root = workspaceRoot(tree) ?: return false
            val servers = root.findFile("servers") ?: findOrCreateDirectory(root, "servers") ?: return false
            val server = findOrCreateDirectory(servers, serverId) ?: return false
            serverFolders.forEach { findOrCreateDirectory(server, it) ?: return false }
            true
        }.getOrDefault(false)
    }

    fun importServerIcon(context: Context, sourceUri: Uri, draftId: String): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val largestSide = maxOf(bounds.outWidth, bounds.outHeight)
            val sampleSize = (largestSide / 512).coerceAtLeast(1)
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val source = context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
            val side = minOf(source.width, source.height)
            val left = (source.width - side) / 2
            val top = (source.height - side) / 2
            val square = Bitmap.createBitmap(source, left, top, side, side)
            val icon = Bitmap.createScaledBitmap(square, 64, 64, true)
            val directory = File(context.filesDir, "server-icons").apply { mkdirs() }
            val file = File(directory, "$draftId.png")
            FileOutputStream(file).use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }
            if (icon !== square && icon !== source) icon.recycle()
            if (square !== source) square.recycle()
            source.recycle()
            file.absolutePath
        }.getOrNull()
    }


    fun importServerJar(context: Context, sourceUri: Uri, serverId: String): String? {
        if (!serverId.matches(Regex("[A-Za-z0-9_-]{1,80}"))) return null
        return runCatching {
            val displayName = context.contentResolver.query(sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (displayName?.endsWith(".jar", ignoreCase = true) != true) return null
            val directory = File(context.filesDir, "server-data/$serverId").apply { mkdirs() }
            val staging = File(directory, ".server.jar.importing")
            val target = File(directory, "server.jar")
            val backup = File(directory, ".server.jar.previous")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(staging).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 1_500L * 1024L * 1024L) throw IllegalArgumentException("The JAR exceeds the 1.5 GB import limit.")
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            } ?: return null
            if (!staging.isFile || staging.length() < 1024L) {
                staging.delete()
                return null
            }
            val hasEntries = ZipFile(staging).use { archive -> archive.entries().hasMoreElements() }
            if (!hasEntries) {
                staging.delete()
                return null
            }
            backup.delete()
            var previousMoved = false
            if (target.exists()) {
                if (!target.renameTo(backup)) {
                    target.copyTo(backup, overwrite = true)
                    if (!target.delete()) throw IllegalStateException("Could not replace the previous server JAR safely.")
                }
                previousMoved = true
            }
            try {
                if (!staging.renameTo(target)) {
                    staging.copyTo(target, overwrite = true)
                    staging.delete()
                }
            } catch (error: Throwable) {
                if (previousMoved && backup.isFile) backup.renameTo(target)
                throw error
            }
            backup.delete()
            target.absolutePath
        }.getOrNull()
    }

    fun copyServerIconToWorkspace(context: Context, iconPath: String?, treeUri: Uri?, serverId: String) {
        if (iconPath == null || treeUri == null) return
        runCatching {
            val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return
            val root = workspaceRoot(tree) ?: return
            val servers = root.findFile("servers") ?: return
            val server = servers.findFile(serverId) ?: return
            server.findFile("server-icon.png")?.delete()
            val target = server.createFile("image/png", "server-icon.png") ?: return
            context.contentResolver.openOutputStream(target.uri)?.use { output ->
                File(iconPath).inputStream().use { input -> input.copyTo(output) }
            }
        }
    }

    private fun workspaceRoot(tree: DocumentFile): DocumentFile? {
        if (tree.name == ".NexaHost") return tree
        return findOrCreateDirectory(tree, ".NexaHost")
    }

    private fun findOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile? {
        val existing = parent.findFile(name)
        if (existing != null) return existing.takeIf { it.isDirectory }
        return parent.createDirectory(name)
    }
}
