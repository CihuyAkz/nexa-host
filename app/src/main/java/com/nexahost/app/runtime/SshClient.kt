package com.nexahost.app.runtime

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpException
import com.jcraft.jsch.SftpProgressMonitor
import com.jcraft.jsch.UserInfo
import com.nexahost.app.data.HostAuth
import com.nexahost.app.data.HostSecrets
import com.nexahost.app.data.HostTarget
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.InputStreamReader
import java.security.MessageDigest
import java.util.Base64

data class SshExecResult(val exitCode: Int, val output: String)

class SshStream(val channel: ChannelExec, val reader: BufferedReader) : Closeable {
    override fun close() {
        runCatching { reader.close() }
        runCatching { channel.disconnect() }
    }
}

fun shellQuote(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"

class SshClient(
    private val target: HostTarget,
    private val secrets: HostSecrets,
    private val acceptNewHostKey: Boolean
) : Closeable {
    private var session: Session? = null

    @Volatile
    var observedFingerprint: String? = null
        private set

    private val hostKeys = object : HostKeyRepository {
        override fun check(host: String?, key: ByteArray?): Int {
            val bytes = key ?: return HostKeyRepository.NOT_INCLUDED
            val fingerprint = fingerprintOf(bytes)
            observedFingerprint = fingerprint
            val stored = target.hostKeyFingerprint
            return when {
                stored == null -> if (acceptNewHostKey) HostKeyRepository.OK else HostKeyRepository.NOT_INCLUDED
                stored == fingerprint -> HostKeyRepository.OK
                else -> HostKeyRepository.CHANGED
            }
        }

        override fun add(hostkey: HostKey?, ui: UserInfo?) {}

        override fun remove(host: String?, type: String?) {}

        override fun remove(host: String?, type: String?, key: ByteArray?) {}

        override fun getKnownHostsRepositoryID(): String = "nexahost"

        override fun getHostKey(): Array<HostKey> = emptyArray()

        override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
    }

    val isConnected: Boolean
        get() = session?.isConnected == true

    fun connect() {
        val created = buildSession(useCredentials = true)
        try {
            created.connect(CONNECT_TIMEOUT_MS)
        } catch (error: JSchException) {
            runCatching { created.disconnect() }
            throw IllegalStateException(describe(error), error)
        }
        session = created
    }

    fun probeHostKey(): String {
        val created = buildSession(useCredentials = false)
        try {
            created.connect(CONNECT_TIMEOUT_MS)
        } catch (error: JSchException) {
            if (observedFingerprint == null) {
                runCatching { created.disconnect() }
                throw IllegalStateException(describe(error), error)
            }
        }
        runCatching { created.disconnect() }
        return observedFingerprint ?: throw IllegalStateException("The host did not present a host key.")
    }

    private fun buildSession(useCredentials: Boolean): Session {
        val jsch = JSch()
        if (useCredentials && target.auth == HostAuth.KEY) {
            val key = secrets.privateKey?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("No private key is saved for this host device.")
            jsch.addIdentity(
                "nexahost-key",
                key.toByteArray(Charsets.UTF_8),
                null,
                secrets.passphrase?.takeIf { it.isNotEmpty() }?.toByteArray(Charsets.UTF_8)
            )
        }
        val created = jsch.getSession(target.username, target.host, target.port)
        when {
            !useCredentials -> created.setConfig("PreferredAuthentications", "none")
            target.auth == HostAuth.PASSWORD -> {
                val password = secrets.password?.takeIf { it.isNotEmpty() }
                    ?: throw IllegalStateException("No password is saved for this host device.")
                created.setPassword(password)
                created.setConfig("PreferredAuthentications", "password,keyboard-interactive")
            }
            else -> created.setConfig("PreferredAuthentications", "publickey")
        }
        created.setConfig("StrictHostKeyChecking", "yes")
        created.setHostKeyRepository(hostKeys)
        created.setServerAliveInterval(15_000)
        created.setServerAliveCountMax(3)
        return created
    }

    fun exec(command: String, timeoutMs: Long = 30_000L): SshExecResult {
        val active = session?.takeIf { it.isConnected } ?: throw IllegalStateException("The SSH connection is not open.")
        val channel = active.openChannel("exec") as ChannelExec
        val output = ByteArrayOutputStream()
        channel.setCommand(command)
        channel.setInputStream(null)
        channel.setOutputStream(output)
        channel.setErrStream(output)
        try {
            channel.connect(10_000)
            val deadline = System.currentTimeMillis() + timeoutMs
            while (!channel.isClosed) {
                if (System.currentTimeMillis() > deadline) throw IllegalStateException("The remote command timed out.")
                Thread.sleep(40)
            }
            return SshExecResult(channel.exitStatus, output.toString("UTF-8").trim())
        } finally {
            channel.disconnect()
        }
    }

    fun openStream(command: String): SshStream {
        val active = session?.takeIf { it.isConnected } ?: throw IllegalStateException("The SSH connection is not open.")
        val channel = active.openChannel("exec") as ChannelExec
        channel.setCommand(command)
        channel.setInputStream(null)
        channel.setErrStream(null)
        val reader = BufferedReader(InputStreamReader(channel.inputStream, Charsets.UTF_8))
        channel.connect(10_000)
        return SshStream(channel, reader)
    }

    fun upload(local: File, remotePath: String, onProgress: (Long, Long) -> Unit = { _, _ -> }) {
        val sftp = openSftp()
        try {
            val partial = "$remotePath.part"
            local.inputStream().buffered().use { input ->
                sftp.put(input, partial, object : SftpProgressMonitor {
                    private var total = 0L
                    private var done = 0L

                    override fun init(op: Int, src: String?, dest: String?, max: Long) {
                        total = max
                    }

                    override fun count(count: Long): Boolean {
                        done += count
                        onProgress(done, if (total > 0L) total else local.length())
                        return true
                    }

                    override fun end() {}
                }, ChannelSftp.OVERWRITE)
            }
            runCatching { sftp.rm(remotePath) }
            sftp.rename(partial, remotePath)
        } finally {
            sftp.disconnect()
        }
    }

    fun downloadIfExists(remotePath: String, local: File): Boolean {
        val sftp = openSftp()
        try {
            sftp.get(remotePath, local.absolutePath)
            return true
        } catch (error: SftpException) {
            if (error.id == ChannelSftp.SSH_FX_NO_SUCH_FILE) return false
            throw error
        } finally {
            sftp.disconnect()
        }
    }

    private fun openSftp(): ChannelSftp {
        val active = session?.takeIf { it.isConnected } ?: throw IllegalStateException("The SSH connection is not open.")
        val channel = active.openChannel("sftp") as ChannelSftp
        channel.connect(10_000)
        return channel
    }

    override fun close() {
        runCatching { session?.disconnect() }
        session = null
    }

    private fun describe(error: JSchException): String {
        val message = error.message.orEmpty()
        val fingerprint = observedFingerprint
        return when {
            message.contains("Auth fail", ignoreCase = true) || message.contains("Auth cancel", ignoreCase = true) ->
                "Authentication failed. Check the username and the saved password or private key."
            message.contains("HostKey", ignoreCase = true) && target.hostKeyFingerprint != null ->
                "The host key does not match the trusted key${if (fingerprint != null) " (received $fingerprint)" else ""}. The device may have changed or the connection may be intercepted. Reset trust in Host Devices only if you changed the device on purpose."
            message.contains("HostKey", ignoreCase = true) ->
                "This host key is not trusted yet. Use Trust host key in Host Devices first."
            message.contains("timeout", ignoreCase = true) || message.contains("UnknownHost", ignoreCase = true) ||
                message.contains("refused", ignoreCase = true) ->
                "Could not reach ${target.host}:${target.port}. Check the address, the port and that the device is on a reachable network. ($message)"
            else -> message.ifBlank { "SSH connection failed." }
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000

        fun fingerprintOf(key: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(key)
            return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest)
        }
    }
}
