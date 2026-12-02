package com.nexahost.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import com.nexahost.app.storage.SafeFiles
import android.widget.Toast
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ToolsSurface = Color(0xFF101F34)
private val ToolsSurfaceDeep = Color(0xFF081321)
private val ToolsText = Color(0xFFEAF4FF)
private val ToolsMuted = Color(0xFF9AACBF)
private val ToolsBlue = Color(0xFF71D5FF)
private val ToolsRed = Color(0xFFFF6878)
private val ToolsOrange = Color(0xFFFFC16B)
private val editableExtensions = setOf("txt", "properties", "yml", "yaml", "json", "conf", "cfg", "log", "md", "toml", "xml", "sh", "list", "csv")

@Composable
fun ServerFileManagerDialog(
    serverName: String,
    rootDirectory: File,
    isServerRunning: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val root = remember(rootDirectory) {
        require(rootDirectory.name.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val serverDataRoot = File(context.filesDir, "server-data").apply { mkdirs() }.canonicalFile
        val canonicalTarget = rootDirectory.canonicalFile
        require(canonicalTarget.parentFile == serverDataRoot)
        canonicalTarget.mkdirs()
        canonicalTarget
    }
    var currentDirectory by remember(root) { mutableStateOf(root) }
    var refreshKey by remember { mutableStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var editorFile by remember { mutableStateOf<File?>(null) }
    var editorText by remember { mutableStateOf("") }
    var createKind by remember { mutableStateOf<String?>(null) }
    var createName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameName by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var exportTarget by remember { mutableStateOf<File?>(null) }

    fun isInsideRoot(file: File): Boolean {
        val path = runCatching { file.canonicalPath }.getOrNull() ?: return false
        return path == root.path || path.startsWith(root.path + File.separator)
    }

    fun safeName(value: String): String? {
        val name = value.trim()
        if (name.isBlank() || name == "." || name == "..") return null
        if (name.any { it == '/' || it == '\\' || it.code < 32 }) return null
        return name.takeIf { it.length <= 120 }
    }

    fun uniqueDestination(directory: File, requestedName: String): File {
        val base = File(directory, requestedName)
        if (!base.exists()) return base
        val extension = base.extension.takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()
        val stem = if (extension.isBlank()) base.name else base.name.removeSuffix(extension)
        var index = 1
        while (true) {
            val candidate = File(directory, "$stem ($index)$extension")
            if (!candidate.exists()) return candidate
            index++
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull().orEmpty().ifBlank { "uploaded-file" }
            val sanitized = safeName(displayName)
            val destination = sanitized?.let { uniqueDestination(currentDirectory, it) }
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        require(!isServerRunning) { "Stop the server before uploading or changing files." }
                        val target = destination ?: throw IllegalArgumentException("Invalid destination file name.")
                        require(isInsideRoot(target)) { "Invalid destination file name." }
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().buffered().use { output ->
                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                var total = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    require(total <= 1_610_612_736L) { "The selected file is larger than the 1.5 GB upload limit." }
                                    output.write(buffer, 0, count)
                                }
                            }
                        } ?: throw IllegalStateException("Could not read the selected file.")
                    }
                }
                if (result.isSuccess) {
                    refreshKey++
                    notice = "Uploaded ${destination?.name}."
                } else {
                    withContext(Dispatchers.IO) { destination?.delete() }
                    notice = result.exceptionOrNull()?.message ?: "Upload failed."
                }
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val source = exportTarget
        if (uri != null && source != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { output -> source.inputStream().buffered().use { input -> input.copyTo(output) } }
                            ?: throw IllegalStateException("Could not write to the selected destination.")
                    }
                }
                notice = result.fold({ "Exported ${source.name}." }, { it.message ?: "Export failed." })
            }
        }
        exportTarget = null
    }

    val entries = remember(currentDirectory, refreshKey) {
        currentDirectory.listFiles().orEmpty()
            .filter { isInsideRoot(it) }
            .sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolsSurface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("File Manager", color = ToolsText, fontWeight = FontWeight.Bold)
                Text(serverName, color = ToolsBlue, fontSize = 11.sp)
                Text(currentDirectory.absolutePath.removePrefix(root.parentFile?.absolutePath.orEmpty()), color = ToolsMuted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { currentDirectory = root; notice = null }, enabled = currentDirectory != root) { Text("Root") }
                    OutlinedButton(onClick = { currentDirectory.parentFile?.takeIf { isInsideRoot(it) }?.let { currentDirectory = it } }, enabled = currentDirectory != root) { Text("Up") }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { uploadLauncher.launch(arrayOf("*/*")) }, enabled = !isServerRunning) { Text("Upload") }
                }
                if (isServerRunning) {
                    Text("File changes are locked while this server is running. Stop it before uploading, creating, editing, renaming, or deleting files.", color = ToolsOrange, fontSize = 10.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { createKind = "folder"; createName = "" }, enabled = !isServerRunning, modifier = Modifier.weight(1f)) { Text("New folder") }
                    OutlinedButton(onClick = { createKind = "file"; createName = "" }, enabled = !isServerRunning, modifier = Modifier.weight(1f)) { Text("New file") }
                }
                HorizontalDivider(color = Color(0xFF29425F))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp, max = 330.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (entries.isEmpty()) {
                        item { Text("This folder is empty.", color = ToolsMuted, modifier = Modifier.padding(vertical = 12.dp)) }
                    }
                    items(entries, key = { it.absolutePath }) { file ->
                        MaterialCard(colors = CardDefaults.cardColors(containerColor = ToolsSurfaceDeep), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text((if (file.isDirectory) "▰  " else "▤  ") + file.name, color = ToolsText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (file.isDirectory) "Folder" else "${file.length()} bytes · ${file.extension.ifBlank { "file" }}", color = ToolsMuted, fontSize = 9.sp)
                                    }
                                    if (file.isDirectory) {
                                        TextButton(onClick = { if (isInsideRoot(file)) currentDirectory = file }) { Text("Open") }
                                    } else if (file.extension.lowercase(Locale.ROOT) in editableExtensions && file.length() <= 1_048_576L) {
                                        TextButton(onClick = {
                                            val loaded = runCatching { file.readText() }
                                            loaded.onSuccess { editorText = it; editorFile = file }.onFailure { notice = it.message ?: "Could not read file." }
                                        }) { Text("Read") }
                                    }
                                    if (file.isFile) TextButton(onClick = { exportTarget = file; exportLauncher.launch(file.name) }) { Text("Export") }
                                }
                                if (!isServerRunning) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        TextButton(onClick = { renameTarget = file; renameName = file.name }) { Text("Rename") }
                                        TextButton(onClick = { deleteTarget = file }) { Text("Delete", color = ToolsRed) }
                                    }
                                }
                            }
                        }
                    }
                }
                notice?.let { Text(it, color = ToolsBlue, fontSize = 10.sp) }
                Text("Files are managed in NexaHost's private server directory. Upload copies a file into the current folder; Export copies it to a folder or location you choose.", color = ToolsMuted, fontSize = 9.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = ToolsBlue) } }
    )

    if (createKind != null) {
        AlertDialog(
            onDismissRequest = { createKind = null },
            containerColor = ToolsSurface,
            title = { Text(if (createKind == "folder") "Create folder" else "Create file", color = ToolsText) },
            text = {
                OutlinedTextField(value = createName, onValueChange = { createName = it.take(120) }, label = { Text("Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val result = runCatching {
                        require(!isServerRunning) { "Stop the server before changing files." }
                        val name = safeName(createName) ?: throw IllegalArgumentException("Choose a valid name.")
                        val target = File(currentDirectory, name)
                        require(isInsideRoot(target) && !target.exists()) { "Choose a valid unused name." }
                        val created = if (createKind == "folder") target.mkdir() else target.createNewFile()
                        require(created) { "Could not create the requested item." }
                    }
                    val createdName = safeName(createName)
                    notice = result.fold({ "Created ${createdName ?: "item"}." }, { it.message ?: "Create failed." })
                    if (result.isSuccess) refreshKey++
                    createKind = null
                }) { Text("Create", color = ToolsBlue) }
            },
            dismissButton = { TextButton(onClick = { createKind = null }) { Text("Cancel", color = ToolsMuted) } }
        )
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ToolsSurface,
            title = { Text("Rename item", color = ToolsText) },
            text = { OutlinedTextField(value = renameName, onValueChange = { renameName = it.take(120) }, label = { Text("New name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val result = runCatching {
                        require(!isServerRunning) { "Stop the server before changing files." }
                        val source = renameTarget ?: throw IllegalArgumentException("No item selected.")
                        val name = safeName(renameName) ?: throw IllegalArgumentException("Choose a valid name.")
                        val target = File(source.parentFile ?: root, name)
                        require(source != root && isInsideRoot(source))
                        require(isInsideRoot(target) && !target.exists()) { "Choose a valid unused name." }
                        require(source.renameTo(target)) { "Rename failed." }
                    }
                    notice = result.fold({ "Renamed successfully." }, { it.message ?: "Rename failed." })
                    if (result.isSuccess) refreshKey++
                    renameTarget = null
                }) { Text("Rename", color = ToolsBlue) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = ToolsMuted) } }
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = ToolsSurface,
            title = { Text("Delete ${deleteTarget?.name}?", color = ToolsText) },
            text = { Text("This permanently removes the selected file or folder and its contents from this server directory.", color = ToolsMuted) },
            confirmButton = {
                TextButton(onClick = {
                    val result = runCatching {
                        require(!isServerRunning) { "Stop the server before deleting files." }
                        val target = deleteTarget ?: throw IllegalArgumentException("No item selected.")
                        require(target != root && isInsideRoot(target))
                        require(SafeFiles.deleteRecursivelyNoFollow(target)) { "Delete failed." }
                    }
                    notice = result.fold({ "Deleted successfully." }, { it.message ?: "Delete failed." })
                    if (result.isSuccess) refreshKey++
                    deleteTarget = null
                }) { Text("Delete", color = ToolsRed) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = ToolsMuted) } }
        )
    }

    if (editorFile != null) {
        AlertDialog(
            onDismissRequest = { editorFile = null },
            containerColor = ToolsSurface,
            title = { Text(editorFile?.name.orEmpty(), color = ToolsText, fontSize = 14.sp) },
            text = {
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it.take(1_048_576) },
                    modifier = Modifier.fillMaxWidth().height(390.dp),
                    label = { Text("Text file") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val result = runCatching {
                        require(!isServerRunning) { "Stop the server before editing files." }
                        val target = editorFile ?: throw IllegalArgumentException("No file selected.")
                        require(target != root && isInsideRoot(target) && target.isFile)
                        require(editorText.toByteArray(Charsets.UTF_8).size <= 1_048_576) { "Text files are limited to 1 MB." }
                        SafeFiles.writeTextAtomically(target, editorText)
                    }
                    notice = result.fold({ "Saved successfully." }, { it.message ?: "Could not save file." })
                    if (result.isSuccess) refreshKey++
                    editorFile = null
                }, enabled = !isServerRunning) { Text("Save", color = ToolsBlue) }
            },
            dismissButton = { TextButton(onClick = { editorFile = null }) { Text("Close", color = ToolsMuted) } }
        )
    }
}

@Composable
fun ServerConsoleDialog(
    serverName: String,
    serverId: String,
    status: String,
    logs: List<String>,
    totalLines: Long,
    error: String?,
    isRunning: Boolean,
    onSendCommand: (String) -> Unit,
    onStop: () -> Unit,
    onClearDisplay: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var command by remember(serverId) { mutableStateOf("") }
    val listState = rememberLazyListState()
    val logFile = remember(serverId) { File(context.filesDir, "server-data/$serverId/logs/nexahost-console.log") }
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            val source = logFile.takeIf { it.isFile }
                            if (source != null) source.inputStream().use { input -> input.copyTo(output) }
                            else output.write(logs.joinToString("\n").toByteArray())
                        } ?: throw IllegalStateException("Could not write the console log.")
                    }
                }
                Toast.makeText(context, result.fold({ "Console log exported." }, { it.message ?: "Export failed." }), Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(totalLines) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ToolsSurface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Server Console", color = ToolsText, fontWeight = FontWeight.Bold)
                Text("$serverName · $status", color = ToolsBlue, fontSize = 10.sp)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onClearDisplay) { Text("Clear", color = ToolsMuted) }
                    TextButton(onClick = { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("NexaHost console", logs.joinToString("\n"))) }, enabled = logs.isNotEmpty()) { Text("Copy", color = ToolsBlue) }
                    TextButton(onClick = { saveLauncher.launch("${serverId}-console.log") }) { Text("Save log", color = ToolsBlue) }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (logs.isEmpty()) item { Text("No console output yet.", color = ToolsMuted, fontSize = 10.sp) }
                    items(logs.indices.toList(), key = { it }) { index ->
                        val line = logs[index]
                        val color = when {
                            listOf("error", "exception", "failed", "fatal").any { line.contains(it, true) } -> ToolsRed
                            listOf("warn", "warning").any { line.contains(it, true) } -> ToolsOrange
                            else -> Color(0xFFD0DFEF)
                        }
                        Text(line, color = color, fontSize = 9.sp, lineHeight = 12.sp)
                    }
                }
                error?.let { Text(it, color = ToolsRed, fontSize = 10.sp) }
                if (isRunning) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = command,
                            onValueChange = { command = it.take(240).filter { char -> char != '\n' && char != '\r' } },
                            modifier = Modifier.weight(1f),
                            label = { Text("Server command") },
                            singleLine = true
                        )
                        OutlinedButton(onClick = {
                            onSendCommand(command.trim())
                            command = ""
                        }, enabled = command.isNotBlank()) { Text("Send") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = ToolsBlue) } },
        dismissButton = {
            if (isRunning) TextButton(onClick = onStop) { Text("Stop server", color = ToolsRed) }
        }
    )
}
