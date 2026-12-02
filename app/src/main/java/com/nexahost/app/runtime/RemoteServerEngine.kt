package com.nexahost.app.runtime

import android.content.Context
import com.nexahost.app.data.HostTarget
import com.nexahost.app.data.HostTargetRepository
import com.nexahost.app.data.ServerConfig
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.security.MessageDigest
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

data class HostTestReport(
    val system: String,
    val javaVersion: String
)

object RemoteServerEngine {
    private const val LOG_FILE_NAME = "nexahost-console.log"
    private const val MAX_LOG_FILE_BYTES = 5L * 1024L * 1024L
    private const val POLL_INTERVAL_MS = 3_000L
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val directoryPattern = Regex("[A-Za-z0-9._/-]{1,120}")
    private val javaPattern = Regex("[A-Za-z0-9._/+-]{1,200}")

    private class RemoteSession(
        val server: ServerConfig,
        val client: SshClient,
        val directory: String,
        val writer: PrintWriter?
    ) {
        @Volatile
        var stopRequested = false

        @Volatile
        var finished = false
    }

    private val sessions = ConcurrentHashMap<String, RemoteSession>()
    private val starting: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun manages(serverId: String): Boolean = sessions.containsKey(serverId) || starting.contains(serverId)

    fun isValidDirectory(value: String): Boolean = directoryPattern.matches(value) && !value.split('/').any { it == ".." }

    fun isValidJavaCommand(value: String): Boolean = javaPattern.matches(value) && !value.split('/').any { it == ".." }

    fun probeHostKey(target: HostTarget): Result<String> = runCatching {
        SshClient(target, HostTargetRepository.emptySecrets(), true).use { it.probeHostKey() }
    }

    fun testConnection(context: Context, target: HostTarget): Result<HostTestReport> = runCatching {
        require(target.hostKeyFingerprint != null) { "Trust the host key first." }
        val secrets = HostTargetRepository.secrets(context.applicationContext, target.id)
        SshClient(target, secrets, false).use { client ->
            client.connect()
            val system = client.exec("uname -sm 2>&1").output.ifBlank { "Unknown system" }
            val java = client.exec("${target.javaCommand} -version 2>&1 | head -n 1").output.ifBlank { "Java not found" }
            HostTestReport(system, java)
        }
    }

    fun start(context: Context, server: ServerConfig, target: HostTarget) {
        if (!starting.add(server.id)) return
        if (sessions.containsKey(server.id)) {
            starting.remove(server.id)
            return
        }
        ServerProcessEngine.updateExternal(server.id, server.name) {
            ServerProcessEngine.withLine(
                it.copy(status = "STARTING", pid = null, exitCode = null, error = null, remote = true, startedAt = System.currentTimeMillis()),
                "[NexaHost] Connecting to ${target.name} (${target.username}@${target.host}:${target.port})…"
            )
        }
        val appContext = context.applicationContext
        Thread({
            try {
                runSession(appContext, server, target)
            } finally {
                starting.remove(server.id)
            }
        }, "NexaHost-remote-${server.id.take(8)}").apply { isDaemon = true }.start()
    }

    fun stop(serverId: String): Boolean {
        val session = sessions[serverId] ?: return false
        if (session.stopRequested) return true
        session.stopRequested = true
        ServerProcessEngine.updateExternal(serverId, session.server.name) { it.copy(status = "STOPPING") }
        Thread({
            runCatching { session.client.exec(commandLine(session.directory, "stop"), 8_000L) }
            val softDeadline = System.currentTimeMillis() + 25_000L
            while (!session.finished && System.currentTimeMillis() < softDeadline) Thread.sleep(500)
            if (!session.finished) {
                runCatching { session.client.exec(killCommand(session.directory, "-TERM"), 8_000L) }
                val hardDeadline = System.currentTimeMillis() + 6_000L
                while (!session.finished && System.currentTimeMillis() < hardDeadline) Thread.sleep(500)
            }
            if (!session.finished) {
                runCatching { session.client.exec(killCommand(session.directory, "-KILL"), 8_000L) }
            }
        }, "NexaHost-remote-stop-${serverId.take(8)}").apply { isDaemon = true }.start()
        return true
    }

    fun sendCommand(serverId: String, command: String): Result<Unit> = runCatching {
        val safeCommand = command.trim()
        require(safeCommand.isNotEmpty()) { "Enter a server command." }
        require(!safeCommand.contains('\n') && !safeCommand.contains('\r')) { "Send one command at a time." }
        val session = sessions[serverId]?.takeIf { !it.finished }
            ?: throw IllegalStateException("This server is not connected.")
        Thread({
            val result = runCatching { session.client.exec(commandLine(session.directory, safeCommand), 8_000L) }
            val line = if (result.isSuccess) "[${now()}] > $safeCommand" else "[${now()}] [NexaHost] Command was not delivered: ${result.exceptionOrNull()?.message ?: "unknown error"}"
            record(session, line)
        }, "NexaHost-remote-command-${serverId.take(8)}").apply { isDaemon = true }.start()
    }

    private fun runSession(context: Context, server: ServerConfig, target: HostTarget) {
        var client: SshClient? = null
        var session: RemoteSession? = null
        var writer: PrintWriter? = null
        try {
            validate(server, target)
            val secrets = HostTargetRepository.secrets(context, target.id)
            val connected = SshClient(target, secrets, false)
            client = connected
            connected.connect()
            val directory = "${target.remoteDirectory.trimEnd('/')}/${server.id}"
            val javaLine = connected.exec("${target.javaCommand} -version 2>&1 | head -n 1").output
            val javaMajor = JavaRuntimeManager.parseMajorVersion(javaLine)
            if (javaMajor <= 0) throw IllegalStateException("Java was not found on ${target.name}. Install Java there or set the Java command in Host Devices. (${javaLine.take(120)})")
            val requiredJava = server.requiredJavaMajor
            if (requiredJava != null && javaMajor < requiredJava) {
                throw IllegalStateException("This server requires Java $requiredJava or newer, but ${target.name} has Java $javaMajor.")
            }
            connected.exec("mkdir -p ${shellQuote(directory)} && touch ${shellQuote("$directory/console.log")}")
            val localDirectory = File(context.filesDir, "server-data/${server.id}").apply { mkdirs() }
            val logDirectory = File(localDirectory, "logs").apply { mkdirs() }
            val logFile = File(logDirectory, LOG_FILE_NAME)
            if (logFile.isFile && logFile.length() > MAX_LOG_FILE_BYTES) {
                val archived = File(logDirectory, "$LOG_FILE_NAME.1")
                archived.delete()
                if (!logFile.renameTo(archived)) logFile.delete()
            }
            writer = runCatching { PrintWriter(FileWriter(logFile, true)) }.getOrNull()
            val created = RemoteSession(server, connected, directory, writer)
            session = created
            val alreadyRunning = isAlive(connected, directory)
            if (alreadyRunning) {
                record(created, "[${now()}] [NexaHost] Reconnected to the process that is already running on ${target.name}.")
            } else {
                prepareRemoteFiles(connected, server, localDirectory, directory, target, created)
                record(created, "[${now()}] [NexaHost] Starting Java $javaMajor on ${target.name}.")
                connected.exec("sh ${shellQuote("$directory/nexahost-start.sh")}", 30_000L)
                Thread.sleep(2_500L)
                if (!isAlive(connected, directory)) {
                    val tail = runCatching { connected.exec("tail -n 25 ${shellQuote("$directory/console.log")}").output }.getOrDefault("")
                    tail.lines().filter { it.isNotBlank() }.forEach { record(created, "[${now()}] $it") }
                    throw IllegalStateException("The remote Java process exited right after starting. See the console output above.")
                }
            }
            sessions[server.id] = created
            ServerProcessEngine.updateExternal(server.id, server.name) {
                it.copy(status = "RUNNING", error = null, remote = true, startedAt = it.startedAt ?: System.currentTimeMillis())
            }
            monitor(created, target)
        } catch (error: Throwable) {
            val message = error.message ?: "Could not start the server on the remote device."
            ServerProcessEngine.updateExternal(server.id, server.name) {
                ServerProcessEngine.withLine(it.copy(status = "FAILED", error = message, pid = null, remote = true), "[${now()}] [NexaHost] $message")
            }
            writer?.let { runCatching { it.println("[${now()}] [NexaHost] $message"); it.flush() } }
        } finally {
            session?.finished = true
            sessions.remove(server.id)
            runCatching { writer?.close() }
            runCatching { client?.close() }
        }
    }

    private fun monitor(session: RemoteSession, target: HostTarget) {
        val client = session.client
        var stream: SshStream? = null
        var lostConnection = false
        try {
            val opened = client.openStream("tail -n 40 -f ${shellQuote("${session.directory}/console.log")}")
            stream = opened
            Thread({
                runCatching {
                    while (true) {
                        val line = opened.reader.readLine() ?: break
                        record(session, "[${now()}] $line")
                    }
                }
            }, "NexaHost-remote-tail-${session.server.id.take(8)}").apply { isDaemon = true }.start()
            while (true) {
                Thread.sleep(POLL_INTERVAL_MS)
                if (!client.isConnected || opened.channel.isClosed) {
                    lostConnection = true
                    break
                }
                val check = runCatching { client.exec(aliveCommand(session.directory), 15_000L) }
                if (check.isFailure) {
                    lostConnection = true
                    break
                }
                if (check.getOrNull()?.output?.trim() != "alive") break
            }
        } finally {
            runCatching { stream?.close() }
        }
        if (lostConnection) {
            ServerProcessEngine.updateExternal(session.server.id, session.server.name) {
                ServerProcessEngine.withLine(
                    it.copy(status = "DISCONNECTED", remote = true, error = null),
                    "[${now()}] [NexaHost] The SSH connection to ${target.name} was lost. The server may still be running there. Press Start to reconnect."
                )
            }
        } else {
            val requested = session.stopRequested
            ServerProcessEngine.updateExternal(session.server.id, session.server.name) {
                ServerProcessEngine.withLine(
                    it.copy(status = "STOPPED", pid = null, remote = true, error = null),
                    "[${now()}] [NexaHost] The remote Java process ended${if (requested) " after a stop request" else ""}. The exit code is not available over SSH."
                )
            }
        }
    }

    private fun validate(server: ServerConfig, target: HostTarget) {
        require(server.id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "Invalid server identifier." }
        require(server.eulaAccepted) { "Accept the Minecraft EULA in this server profile before starting the server." }
        require(server.port in 1..65535) { "The server port must be between 1 and 65535." }
        require(server.maxPlayers in 1..999) { "The maximum player count is invalid." }
        require(server.minRamMb >= 256 && server.maxRamMb >= server.minRamMb) { "The Java heap configuration is invalid." }
        require(target.hostKeyFingerprint != null) { "Trust this host device's key in Host Devices before starting a server on it." }
        require(isValidDirectory(target.remoteDirectory)) { "The remote folder setting is invalid." }
        require(isValidJavaCommand(target.javaCommand)) { "The Java command setting is invalid." }
        val jar = server.serverJarPath?.let(::File)
        require(jar != null && jar.isFile) { "Download or import the server software on this device first. It is uploaded to the host device when the server starts." }
    }

    private fun prepareRemoteFiles(
        client: SshClient,
        server: ServerConfig,
        localDirectory: File,
        directory: String,
        target: HostTarget,
        session: RemoteSession
    ) {
        val jar = File(server.serverJarPath.orEmpty())
        val remoteJar = "$directory/server.jar"
        val localHash = sha256(jar)
        val remoteHash = client.exec("sha256sum ${shellQuote(remoteJar)} 2>/dev/null | cut -d' ' -f1").output.trim()
        if (!remoteHash.equals(localHash, ignoreCase = true)) {
            record(session, "[${now()}] [NexaHost] Uploading server software (${jar.length() / 1024L} KB)…")
            var lastReport = 0L
            client.upload(jar, remoteJar) { done, total ->
                val currentMillis = System.currentTimeMillis()
                if (currentMillis - lastReport > 2_000L) {
                    lastReport = currentMillis
                    record(session, "[${now()}] [NexaHost] Upload ${if (total > 0) done * 100L / total else 0L}%")
                }
            }
        }
        File(localDirectory, "eula.txt").writeText("eula=true\n")
        client.upload(File(localDirectory, "eula.txt"), "$directory/eula.txt")
        val propertiesFile = File(localDirectory, "server.properties")
        client.downloadIfExists("$directory/server.properties", propertiesFile)
        ServerPropertiesWriter.apply(localDirectory, server)
        client.upload(propertiesFile, "$directory/server.properties")
        server.iconPath?.let { iconPath ->
            val icon = File(iconPath)
            if (icon.isFile) {
                val staged = File(localDirectory, "server-icon.png")
                runCatching { icon.copyTo(staged, overwrite = true) }
                if (staged.isFile) client.upload(staged, "$directory/server-icon.png")
            }
        }
        val script = File(localDirectory, ".nexahost-start.sh")
        script.writeText(launcherScript(server, target), Charsets.UTF_8)
        client.upload(script, "$directory/nexahost-start.sh")
        script.delete()
        client.exec("chmod 700 ${shellQuote("$directory/nexahost-start.sh")}")
    }

    private fun launcherScript(server: ServerConfig, target: HostTarget): String = listOf(
        "#!/bin/sh",
        "cd \"\$(dirname \"\$0\")\" || exit 1",
        "if [ -f console.log ] && [ \"\$(wc -c < console.log)\" -gt 5242880 ]; then mv -f console.log console.log.1; fi",
        "rm -f in.fifo",
        "mkfifo in.fifo || exit 1",
        "exec 3<>in.fifo",
        "nohup ${shellQuote(target.javaCommand)} -Xms${server.minRamMb}M -Xmx${server.maxRamMb}M -jar server.jar nogui <&3 >>console.log 2>&1 &",
        "echo \$! > server.pid"
    ).joinToString("\n") + "\n"

    private fun aliveCommand(directory: String): String =
        "cd ${shellQuote(directory)} 2>/dev/null && [ -f server.pid ] && kill -0 \"\$(cat server.pid)\" 2>/dev/null && echo alive || echo dead"

    private fun isAlive(client: SshClient, directory: String): Boolean =
        client.exec(aliveCommand(directory), 15_000L).output.trim() == "alive"

    private fun commandLine(directory: String, command: String): String =
        "printf '%s\\n' ${shellQuote(command)} > ${shellQuote("$directory/in.fifo")}"

    private fun killCommand(directory: String, signal: String): String =
        "cd ${shellQuote(directory)} && [ -f server.pid ] && kill $signal \"\$(cat server.pid)\""

    private fun record(session: RemoteSession, line: String) {
        session.writer?.let {
            runCatching {
                it.println(line)
                it.flush()
            }
        }
        ServerProcessEngine.updateExternal(session.server.id, session.server.name) { ServerProcessEngine.withLine(it, line) }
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

    private fun now(): String = LocalTime.now().format(timeFormatter)
}
