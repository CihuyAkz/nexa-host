package com.nexahost.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexahost.app.data.HostAuth
import com.nexahost.app.data.HostSecrets
import com.nexahost.app.data.HostTarget
import com.nexahost.app.data.HostTargetRepository
import com.nexahost.app.runtime.RemoteServerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

private val HostSurface = Color(0xFF0B1220)
private val HostSurfaceRaised = Color(0xFF101F34)
private val HostText = Color(0xFFEAF4FF)
private val HostMuted = Color(0xFF9AACBF)
private val HostBlue = Color(0xFF71D5FF)
private val HostRed = Color(0xFFFF6878)
private val HostGreen = Color(0xFF35C98F)

private data class HostDraft(
    val existing: HostTarget?,
    val name: String,
    val host: String,
    val port: String,
    val username: String,
    val auth: HostAuth,
    val password: String,
    val privateKey: String,
    val passphrase: String,
    val javaCommand: String,
    val remoteDirectory: String
)

private fun draftFor(target: HostTarget?): HostDraft = HostDraft(
    existing = target,
    name = target?.name.orEmpty(),
    host = target?.host.orEmpty(),
    port = (target?.port ?: 22).toString(),
    username = target?.username.orEmpty(),
    auth = target?.auth ?: HostAuth.PASSWORD,
    password = "",
    privateKey = "",
    passphrase = "",
    javaCommand = target?.javaCommand ?: "java",
    remoteDirectory = target?.remoteDirectory ?: "nexahost"
)

@Composable
fun HostDevicesScreen(
    targets: SnapshotStateList<HostTarget>,
    serverCountFor: (String) -> Int,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf<HostDraft?>(null) }
    var draftError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var trustPrompt by remember { mutableStateOf<Pair<HostTarget, String>?>(null) }
    var deleteTarget by remember { mutableStateOf<HostTarget?>(null) }

    val keyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 65_536) throw IllegalArgumentException("The key file is larger than 64 KB.")
                        output.write(buffer, 0, count)
                    }
                    String(output.toByteArray(), Charsets.UTF_8)
                }
            }
            text.onSuccess { content ->
                if (content.isNullOrBlank()) {
                    draftError = "The key file is empty."
                } else {
                    draft = draft?.copy(privateKey = content)
                    draftError = null
                }
            }.onFailure { draftError = it.message ?: "Could not read the key file." }
        }
    }

    fun persist() {
        HostTargetRepository.save(context, targets.toList())
    }

    fun validate(current: HostDraft): Pair<HostTarget?, String?> {
        val name = current.name.trim()
        val host = current.host.trim()
        val username = current.username.trim()
        val port = current.port.toIntOrNull()
        val javaCommand = current.javaCommand.trim().ifBlank { "java" }
        val directory = current.remoteDirectory.trim().trimEnd('/').ifBlank { "nexahost" }
        return when {
            name.isBlank() || name.length > 40 -> null to "Enter a name up to 40 characters."
            name.equals(HostTarget.LOCAL_NAME, ignoreCase = true) -> null to "That name is reserved."
            targets.any { it.id != current.existing?.id && it.name.equals(name, ignoreCase = true) } -> null to "Another host device already uses this name."
            !host.matches(Regex("[A-Za-z0-9.:_-]{1,253}")) -> null to "Enter a valid host name or IP address."
            port == null || port !in 1..65535 -> null to "Enter a valid SSH port."
            !username.matches(Regex("[A-Za-z0-9._-]{1,64}")) -> null to "Enter a valid username."
            !RemoteServerEngine.isValidJavaCommand(javaCommand) -> null to "The Java command may only contain letters, digits and . _ / + - (no spaces)."
            !RemoteServerEngine.isValidDirectory(directory) -> null to "The remote folder may only contain letters, digits and . _ / - (no spaces, no ..)."
            current.existing == null && current.auth == HostAuth.PASSWORD && current.password.isEmpty() -> null to "Enter the SSH password."
            current.existing == null && current.auth == HostAuth.KEY && current.privateKey.isBlank() -> null to "Paste or import a private key."
            else -> {
                val previous = current.existing
                val endpointChanged = previous != null && (previous.host != host || previous.port != port || previous.username != username)
                HostTarget(
                    id = previous?.id ?: UUID.randomUUID().toString(),
                    name = name,
                    host = host,
                    port = port,
                    username = username,
                    auth = current.auth,
                    javaCommand = javaCommand,
                    remoteDirectory = directory,
                    hostKeyFingerprint = if (endpointChanged) null else previous?.hostKeyFingerprint
                ) to null
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹  Settings") }
            Text("Host Devices", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Choose which device runs each server", color = HostMuted, fontSize = 12.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HostSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(HostTarget.LOCAL_NAME, fontWeight = FontWeight.Bold)
                    Text("Runs the server inside NexaHost on the device you are using right now, with the Java runtime imported in Runtime Manager. Always available.", color = HostMuted, fontSize = 11.sp)
                    Text("${serverCountFor(HostTarget.LOCAL_ID)} server(s) assigned", color = HostBlue, fontSize = 10.sp)
                }
            }
        }
        items(targets, key = { it.id }) { target ->
            Card(colors = CardDefaults.cardColors(containerColor = HostSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(target.name, fontWeight = FontWeight.Bold)
                    Text("${target.username}@${target.host}:${target.port} · ${if (target.auth == HostAuth.KEY) "private key" else "password"}", color = HostMuted, fontSize = 11.sp)
                    Text("Java: ${target.javaCommand} · Folder: ${target.remoteDirectory}", color = HostMuted, fontSize = 10.sp)
                    Text(
                        if (target.hostKeyFingerprint != null) "Host key trusted" else "Host key not trusted yet",
                        color = if (target.hostKeyFingerprint != null) HostGreen else HostRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("${serverCountFor(target.id)} server(s) assigned", color = HostBlue, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (target.hostKeyFingerprint == null) {
                            OutlinedButton(
                                enabled = busyId == null,
                                onClick = {
                                    busyId = target.id
                                    message = null
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { RemoteServerEngine.probeHostKey(target) }
                                        busyId = null
                                        result.onSuccess { trustPrompt = target to it }
                                            .onFailure { message = it.message ?: "Could not read the host key." }
                                    }
                                }
                            ) { Text("Trust host key") }
                        } else {
                            OutlinedButton(
                                enabled = busyId == null,
                                onClick = {
                                    busyId = target.id
                                    message = null
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) { RemoteServerEngine.testConnection(context, target) }
                                        busyId = null
                                        message = result.fold(
                                            { "${target.name}: connected. ${it.system}. ${it.javaVersion}" },
                                            { "${target.name}: ${it.message ?: "connection failed"}" }
                                        )
                                    }
                                }
                            ) { Text(if (busyId == target.id) "Testing…" else "Test") }
                        }
                        TextButton(enabled = busyId == null, onClick = { draft = draftFor(target); draftError = null }) { Text("Edit") }
                        TextButton(enabled = busyId == null, onClick = { deleteTarget = target }) { Text("Delete", color = HostRed) }
                    }
                    if (target.hostKeyFingerprint != null) {
                        TextButton(
                            enabled = busyId == null,
                            onClick = {
                                val index = targets.indexOfFirst { it.id == target.id }
                                if (index >= 0) targets[index] = target.copy(hostKeyFingerprint = null)
                                persist()
                                message = "Trust for ${target.name} was reset."
                            }
                        ) { Text("Reset host key trust", color = HostMuted, fontSize = 10.sp) }
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { draft = draftFor(null); draftError = null }, modifier = Modifier.fillMaxWidth()) { Text("Add host device") }
        }
        message?.let { text ->
            item { Text(text, color = HostBlue, fontSize = 11.sp) }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = HostSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("How remote hosting works", fontWeight = FontWeight.Bold)
                    Text("NexaHost connects over SSH to a PC, Linux server, VPS, Raspberry Pi, or another Android device running an SSH server (for example Termux with openssh). The host device needs Java installed. The server software is uploaded from this device and the Java process keeps running on the host if this app closes; press Start again to reconnect.", color = HostMuted, fontSize = 10.sp)
                    Text("Players must be able to reach the host device's server port. Opening that port on the host's firewall or router is up to you. File Manager only shows this device's local copy of the files, not the remote world or plugin folders.", color = HostMuted, fontSize = 10.sp)
                }
            }
        }
    }

    draft?.let { current ->
        AlertDialog(
            onDismissRequest = { draft = null },
            containerColor = HostSurfaceRaised,
            title = { Text(if (current.existing == null) "Add host device" else "Edit host device", color = HostText) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = current.name, onValueChange = { draft = current.copy(name = it.take(40)) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = current.host, onValueChange = { draft = current.copy(host = it.trim().take(253)) }, label = { Text("Host or IP address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = current.port, onValueChange = { draft = current.copy(port = it.filter(Char::isDigit).take(5)) }, label = { Text("SSH port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = current.username, onValueChange = { draft = current.copy(username = it.trim().take(64)) }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = current.auth == HostAuth.PASSWORD, onClick = { draft = current.copy(auth = HostAuth.PASSWORD) })
                        Text("Password", color = HostText, fontSize = 12.sp)
                        RadioButton(selected = current.auth == HostAuth.KEY, onClick = { draft = current.copy(auth = HostAuth.KEY) })
                        Text("Private key", color = HostText, fontSize = 12.sp)
                    }
                    if (current.auth == HostAuth.PASSWORD) {
                        OutlinedTextField(
                            value = current.password,
                            onValueChange = { draft = current.copy(password = it.take(256)) },
                            label = { Text(if (current.existing != null) "New password (leave empty to keep)" else "Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedTextField(
                            value = current.privateKey,
                            onValueChange = { draft = current.copy(privateKey = it.take(65_536)) },
                            label = { Text(if (current.existing != null) "New private key (leave empty to keep)" else "Private key (PEM)") },
                            visualTransformation = PasswordVisualTransformation(),
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(onClick = { keyPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Import key file") }
                        OutlinedTextField(
                            value = current.passphrase,
                            onValueChange = { draft = current.copy(passphrase = it.take(256)) },
                            label = { Text("Key passphrase (optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(value = current.javaCommand, onValueChange = { draft = current.copy(javaCommand = it.trim().take(200)) }, label = { Text("Java command on the host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = current.remoteDirectory, onValueChange = { draft = current.copy(remoteDirectory = it.trim().take(120)) }, label = { Text("Folder on the host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Credentials are stored encrypted with an Android Keystore key on this device. Use RSA or ECDSA keys; other key types may not be supported.", color = HostMuted, fontSize = 10.sp)
                    draftError?.let { Text(it, color = HostRed, fontSize = 11.sp) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val (target, error) = validate(current)
                    if (target == null) {
                        draftError = error
                    } else {
                        val index = targets.indexOfFirst { it.id == target.id }
                        if (index >= 0) targets[index] = target else targets.add(target)
                        persist()
                        HostTargetRepository.saveSecrets(
                            context,
                            target.id,
                            target.auth,
                            HostSecrets(
                                password = current.password.takeIf { it.isNotEmpty() },
                                privateKey = current.privateKey.takeIf { it.isNotBlank() },
                                passphrase = current.passphrase.takeIf { it.isNotEmpty() }
                            )
                        )
                        message = if (target.hostKeyFingerprint == null) "Saved. Next, use Trust host key to verify the device." else "Saved."
                        draft = null
                    }
                }) { Text("Save", color = HostBlue) }
            },
            dismissButton = { TextButton(onClick = { draft = null }) { Text("Cancel", color = HostMuted) } }
        )
    }

    trustPrompt?.let { (target, fingerprint) ->
        AlertDialog(
            onDismissRequest = { trustPrompt = null },
            containerColor = HostSurfaceRaised,
            title = { Text("Trust this host key?", color = HostText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.name} (${target.host}:${target.port}) presented this fingerprint:", color = HostText, fontSize = 12.sp)
                    Text(fingerprint, color = HostBlue, fontSize = 11.sp)
                    Text("Compare it with the fingerprint shown on the host device before accepting, for example with: ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub. NexaHost will refuse to connect if it ever changes.", color = HostMuted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val index = targets.indexOfFirst { it.id == target.id }
                    if (index >= 0) targets[index] = targets[index].copy(hostKeyFingerprint = fingerprint)
                    persist()
                    message = "Host key trusted. You can now test the connection."
                    trustPrompt = null
                }) { Text("Trust", color = HostBlue) }
            },
            dismissButton = { TextButton(onClick = { trustPrompt = null }) { Text("Cancel", color = HostMuted) } }
        )
    }

    deleteTarget?.let { target ->
        val assigned = serverCountFor(target.id)
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = HostSurfaceRaised,
            title = { Text("Delete ${target.name}?", color = HostText) },
            text = {
                Text(
                    if (assigned > 0) "$assigned server(s) still use this host device. Move them to another host device first." else "The saved connection and its encrypted credentials will be removed from this device. Files on the host device are not touched.",
                    color = HostMuted
                )
            },
            confirmButton = {
                TextButton(enabled = assigned == 0, onClick = {
                    targets.removeAll { it.id == target.id }
                    persist()
                    HostTargetRepository.deleteSecrets(context, target.id)
                    deleteTarget = null
                }) { Text("Delete", color = if (assigned == 0) HostRed else HostMuted) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = HostMuted) } }
        )
    }
}
