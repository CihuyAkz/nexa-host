package com.nexahost.app.runtime

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import com.nexahost.app.data.ServerConfig
import com.nexahost.app.service.ServerHostService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

data class ServerProcessSnapshot(
    val serverId: String,
    val serverName: String,
    val status: String,
    val pid: Int?,
    val startedAt: Long?,
    val exitCode: Int?,
    val logs: List<String>,
    val error: String? = null,
    val totalLines: Long = 0L,
    val remote: Boolean = false
)

object ServerProcessEngine {
    private const val MAX_LOG_LINES = 350
    private const val MAX_LOG_FILE_BYTES = 5L * 1024L * 1024L
    private const val LOG_FILE_NAME = "nexahost-console.log"
    private val lock = Any()
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val processes = mutableMapOf<String, Process>()
    private val logWriters = mutableMapOf<String, PrintWriter>()
    private val stopRequests = mutableSetOf<String>()
    private val mutableStates = MutableStateFlow<Map<String, ServerProcessSnapshot>>(emptyMap())
    val states: StateFlow<Map<String, ServerProcessSnapshot>> = mutableStates

    fun start(
        context: Context,
        server: ServerConfig,
        runtime: JavaRuntime,
        allowMultiple: Boolean
    ): Result<Unit> = runCatching {
        val jar = server.serverJarPath?.let(::File)
            ?: throw IllegalStateException("Import a runnable server .jar before starting this server.")
        if (!jar.isFile) throw IllegalStateException("The selected server .jar could not be found. Import it again.")
        val java = File(runtime.javaPath)
        if (!java.isFile || !java.canExecute()) throw IllegalStateException("The selected Java runtime is missing or is not executable.")
        val requiredJava = server.requiredJavaMajor
        if (requiredJava != null && runtime.majorVersion > 0 && runtime.majorVersion < requiredJava) {
            throw IllegalStateException("This server requires Java $requiredJava or newer, but the selected runtime is Java ${runtime.majorVersion}.")
        }
        if (requiredJava != null && runtime.majorVersion <= 0) {
            throw IllegalStateException("NexaHost could not detect the selected runtime version. Import and validate a runtime with a readable Java version before starting this server.")
        }
        require(server.id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "Invalid server identifier." }
        require(server.eulaAccepted) { "Accept the Minecraft EULA in this server profile before starting the server." }
        require(server.port in 1..65535) { "The server port must be between 1 and 65535." }
        require(server.maxPlayers in 1..999) { "The maximum player count is invalid." }
        require(server.minRamMb >= 256 && server.maxRamMb >= server.minRamMb) { "The Java heap configuration is invalid." }
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val availableMemoryMb = memoryInfo.availMem / (1024L * 1024L)
        val totalMemoryMb = memoryInfo.totalMem / (1024L * 1024L)
        val reserveMb = maxOf(512L, totalMemoryMb / 5L)
        if (server.maxRamMb.toLong() + reserveMb > availableMemoryMb) {
            throw IllegalStateException("Not enough currently available RAM for this heap setting. NexaHost reserves memory for Android and native JVM components. Lower Xmx or close other apps, then try again.")
        }
        val workingDirectory = File(context.filesDir, "server-data/${server.id}").apply {
            if (!exists() && !mkdirs()) throw IllegalStateException("Could not create the server working directory.")
        }
        val logDirectory = File(workingDirectory, "logs").apply {
            if (!exists() && !mkdirs()) throw IllegalStateException("Could not create the server log directory.")
        }
        val tempDirectory = File(workingDirectory, "tmp").apply {
            if (!exists() && !mkdirs()) throw IllegalStateException("Could not create the server temporary directory.")
        }
        File(workingDirectory, "eula.txt").writeText("eula=true\n")
        ServerPropertiesWriter.apply(workingDirectory, server)
        server.iconPath?.let { iconPath ->
            val icon = File(iconPath)
            if (icon.isFile) runCatching { icon.copyTo(File(workingDirectory, "server-icon.png"), overwrite = true) }
        }
        runCatching {
            ServerSocket().use { socket ->
                socket.reuseAddress = false
                socket.bind(InetSocketAddress(server.port))
            }
        }.onFailure { throw IllegalStateException("Port ${server.port} is already in use or cannot be bound on this device.", it) }
        val logFile = File(logDirectory, LOG_FILE_NAME)
        rotateLogIfNeeded(logFile)
        var sessionWriter: PrintWriter? = null
        val process = synchronized(lock) {
            val existing = processes[server.id]
            if (existing != null && existing.isAlive) throw IllegalStateException("This server is already running.")
            processes.remove(server.id)
            val activeCount = processes.values.count { it.isAlive }
            if (activeCount > 0 && !allowMultiple) throw IllegalStateException("Another server is already running. Confirm the multi-server warning first.")
            val command = mutableListOf(
                java.absolutePath,
                "-Xms${server.minRamMb}M",
                "-Xmx${server.maxRamMb}M",
                "-Djava.io.tmpdir=${tempDirectory.absolutePath}"
            )
            if (runtime.majorVersion >= 10 && server.cpuCores > 0) {
                command.add("-XX:ActiveProcessorCount=${server.cpuCores}")
            }
            command.addAll(listOf("-jar", jar.absolutePath, "nogui"))
            val builder = ProcessBuilder(command)
                .directory(workingDirectory)
                .redirectErrorStream(true)
            val environment = builder.environment()
            environment["JAVA_HOME"] = runtime.homePath
            environment["TMPDIR"] = tempDirectory.absolutePath
            environment["TMP"] = tempDirectory.absolutePath
            environment["TEMP"] = tempDirectory.absolutePath
            val runtimeLibraries = listOf(File(runtime.homePath, "lib"), File(runtime.homePath, "lib/server"))
                .filter { it.isDirectory }
                .joinToString(File.pathSeparator) { it.absolutePath }
            val existingLibraryPath = environment["LD_LIBRARY_PATH"].orEmpty()
            if (runtimeLibraries.isNotBlank()) {
                environment["LD_LIBRARY_PATH"] = listOf(runtimeLibraries, existingLibraryPath).filter { it.isNotBlank() }.joinToString(File.pathSeparator)
            }
            val started = builder.start()
            processes[server.id] = started
            stopRequests.remove(server.id)
            val writer = runCatching { PrintWriter(FileWriter(logFile, true)) }.getOrNull()
            sessionWriter = writer
            if (writer != null) logWriters[server.id] = writer
            val previous = mutableStates.value[server.id]
            val openingLines = listOf(
                "[NexaHost] Launch command accepted.",
                "[NexaHost] Working directory: ${workingDirectory.absolutePath}"
            )
            updateSnapshot(
                ServerProcessSnapshot(
                    serverId = server.id,
                    serverName = server.name,
                    status = "RUNNING",
                    pid = readPid(started),
                    startedAt = System.currentTimeMillis(),
                    exitCode = null,
                    logs = openingLines,
                    totalLines = (previous?.totalLines ?: 0L) + openingLines.size
                )
            )
            started
        }
        val writerForThread = sessionWriter
        Thread({
            try {
                process.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> appendLog(server.id, server.name, process, writerForThread, line) }
                }
            } catch (error: Throwable) {
                appendLog(server.id, server.name, process, writerForThread, "[NexaHost] Console reader: ${error.message ?: "unknown error"}")
            }
            val exitCode = runCatching { process.waitFor() }.getOrDefault(-1)
            synchronized(lock) {
                val isCurrent = processes[server.id] === process
                if (isCurrent) {
                    val requestedStop = stopRequests.remove(server.id)
                    processes.remove(server.id)
                    logWriters.remove(server.id)
                    val old = mutableStates.value[server.id]
                    val exitLine = "[NexaHost] Process exited with code $exitCode."
                    updateSnapshot(
                        ServerProcessSnapshot(
                            serverId = server.id,
                            serverName = server.name,
                            status = if (requestedStop || exitCode == 0) "STOPPED" else "FAILED",
                            pid = null,
                            startedAt = old?.startedAt,
                            exitCode = exitCode,
                            logs = (old?.logs.orEmpty() + exitLine).takeLast(MAX_LOG_LINES),
                            error = if (!requestedStop && exitCode != 0) "The Java process exited unexpectedly." else null,
                            totalLines = (old?.totalLines ?: 0L) + 1L
                        )
                    )
                }
                runCatching { writerForThread?.let { it.println("[${now()}] [NexaHost] Process exited with code $exitCode."); it.flush(); it.close() } }
                if (processes.values.none { it.isAlive }) {
                    context.stopService(Intent(context, ServerHostService::class.java))
                }
            }
        }, "NexaHost-${server.id.take(8)}-console").apply { isDaemon = true }.start()
    }

    fun stop(context: Context, serverId: String): Boolean {
        val process = synchronized(lock) {
            val active = processes[serverId] ?: return false
            if (!active.isAlive) {
                processes.remove(serverId)
                return false
            }
            stopRequests.add(serverId)
            val current = mutableStates.value[serverId]
            if (current != null) updateSnapshot(current.copy(status = "STOPPING"))
            active
        }
        Thread({
            runCatching {
                process.outputStream.bufferedWriter().apply {
                    write("stop")
                    newLine()
                    flush()
                }
            }
            if (!process.waitFor(18, TimeUnit.SECONDS)) process.destroy()
            if (!process.waitFor(5, TimeUnit.SECONDS)) process.destroyForcibly()
            if (synchronized(lock) { processes.values.none { it.isAlive } }) {
                context.stopService(Intent(context, ServerHostService::class.java))
            }
        }, "NexaHost-stop-${serverId.take(8)}").apply { isDaemon = true }.start()
        return true
    }

    fun sendCommand(context: Context, serverId: String, command: String): Result<Unit> = runCatching {
        val safeCommand = command.trim()
        require(safeCommand.isNotEmpty()) { "Enter a server command." }
        require(!safeCommand.contains('\n') && !safeCommand.contains('\r')) { "Send one command at a time." }
        val process = synchronized(lock) {
            processes[serverId]?.takeIf { it.isAlive }
                ?: throw IllegalStateException("This server is not running.")
        }
        process.outputStream.bufferedWriter().apply {
            write(safeCommand)
            newLine()
            flush()
        }
        synchronized(lock) {
            val commandLine = "[${now()}] > $safeCommand"
            logWriters[serverId]?.let {
                it.println(commandLine)
                it.flush()
            }
            val current = mutableStates.value[serverId]
            if (current != null) {
                updateSnapshot(
                    current.copy(
                        logs = (current.logs + commandLine).takeLast(MAX_LOG_LINES),
                        totalLines = current.totalLines + 1L
                    )
                )
            }
        }
    }

    fun clearLogs(serverId: String) {
        synchronized(lock) {
            val current = mutableStates.value[serverId] ?: return
            updateSnapshot(current.copy(logs = emptyList(), totalLines = current.totalLines + 1L))
        }
    }

    fun updateExternal(serverId: String, serverName: String, block: (ServerProcessSnapshot) -> ServerProcessSnapshot) {
        synchronized(lock) {
            val current = mutableStates.value[serverId] ?: ServerProcessSnapshot(
                serverId = serverId,
                serverName = serverName,
                status = "STOPPED",
                pid = null,
                startedAt = null,
                exitCode = null,
                logs = emptyList(),
                remote = true
            )
            updateSnapshot(block(current))
        }
    }

    fun withLine(snapshot: ServerProcessSnapshot, line: String): ServerProcessSnapshot = snapshot.copy(
        logs = (snapshot.logs + line).takeLast(MAX_LOG_LINES),
        totalLines = snapshot.totalLines + 1L
    )

    fun activeCount(): Int = synchronized(lock) { processes.values.count { it.isAlive } }

    fun isRunning(serverId: String): Boolean = synchronized(lock) { processes[serverId]?.isAlive == true }

    fun publishFailure(server: ServerConfig, message: String) {
        synchronized(lock) {
            if (processes[server.id]?.isAlive == true) return
            val previous = mutableStates.value[server.id]
            updateSnapshot(
                ServerProcessSnapshot(
                    serverId = server.id,
                    serverName = server.name,
                    status = "FAILED",
                    pid = null,
                    startedAt = previous?.startedAt,
                    exitCode = null,
                    logs = (previous?.logs.orEmpty() + "[NexaHost] $message").takeLast(MAX_LOG_LINES),
                    error = message,
                    totalLines = (previous?.totalLines ?: 0L) + 1L
                )
            )
        }
    }

    private fun readPid(process: Process): Int? {
        return runCatching {
            val pidMethod = Process::class.java.getMethod("pid")
            (pidMethod.invoke(process) as? Number)?.toInt()
        }.getOrNull()
    }

    private fun now(): String = LocalTime.now().format(timeFormatter)

    private fun rotateLogIfNeeded(logFile: File) {
        if (!logFile.isFile || logFile.length() <= MAX_LOG_FILE_BYTES) return
        val archived = File(logFile.parentFile, "$LOG_FILE_NAME.1")
        archived.delete()
        if (!logFile.renameTo(archived)) logFile.delete()
    }

    private fun appendLog(serverId: String, serverName: String, process: Process, writer: PrintWriter?, line: String) {
        synchronized(lock) {
            val timestampedLine = "[${now()}] $line"
            if (writer != null) {
                runCatching {
                    writer.println(timestampedLine)
                    writer.flush()
                }
            }
            if (processes[serverId] !== process) return
            val current = mutableStates.value[serverId] ?: ServerProcessSnapshot(
                serverId = serverId,
                serverName = serverName,
                status = "RUNNING",
                pid = null,
                startedAt = System.currentTimeMillis(),
                exitCode = null,
                logs = emptyList()
            )
            updateSnapshot(
                current.copy(
                    logs = (current.logs + timestampedLine).takeLast(MAX_LOG_LINES),
                    totalLines = current.totalLines + 1L
                )
            )
        }
    }

    private fun updateSnapshot(snapshot: ServerProcessSnapshot) {
        mutableStates.value = mutableStates.value.toMutableMap().apply { put(snapshot.serverId, snapshot) }
    }
}
