package com.nexahost.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import android.os.Build
import android.os.IBinder
import com.nexahost.app.MainActivity
import com.nexahost.app.data.ServerConfig
import com.nexahost.app.runtime.JavaRuntime
import com.nexahost.app.runtime.ServerProcessEngine

class ServerHostService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startServerFromIntent(intent)
            ACTION_STOP -> {
                val serverId = intent.getStringExtra(EXTRA_SERVER_ID).orEmpty()
                ServerProcessEngine.stop(applicationContext, serverId)
            }
        }
        return START_NOT_STICKY
    }

    private fun startServerFromIntent(intent: Intent) {
        val server = ServerConfig(
            id = intent.getStringExtra(EXTRA_SERVER_ID).orEmpty(),
            name = intent.getStringExtra(EXTRA_SERVER_NAME).orEmpty(),
            minecraftVersion = intent.getStringExtra(EXTRA_VERSION).orEmpty(),
            loader = intent.getStringExtra(EXTRA_LOADER).orEmpty(),
            loaderVersion = intent.getStringExtra(EXTRA_LOADER_VERSION).orEmpty(),
            resourceProfile = intent.getStringExtra(EXTRA_PROFILE).orEmpty(),
            minRamMb = intent.getIntExtra(EXTRA_MIN_RAM, 512),
            maxRamMb = intent.getIntExtra(EXTRA_MAX_RAM, 2048),
            cpuCores = intent.getIntExtra(EXTRA_CPU_CORES, 2),
            port = intent.getIntExtra(EXTRA_PORT, 25565),
            maxPlayers = intent.getIntExtra(EXTRA_MAX_PLAYERS, 20),
            iconPath = intent.getStringExtra(EXTRA_ICON_PATH),
            serverJarPath = intent.getStringExtra(EXTRA_JAR_PATH),
            eulaAccepted = intent.getBooleanExtra(EXTRA_EULA, false),
            requiredJavaMajor = intent.getIntExtra(EXTRA_REQUIRED_JAVA, 0).takeIf { it > 0 },
            serverArtifactSha1 = intent.getStringExtra(EXTRA_ARTIFACT_SHA1),
            serverArtifactSha256 = intent.getStringExtra(EXTRA_ARTIFACT_SHA256)
        )
        val runtime = JavaRuntime(
            id = intent.getStringExtra(EXTRA_RUNTIME_ID).orEmpty(),
            name = intent.getStringExtra(EXTRA_RUNTIME_NAME).orEmpty(),
            homePath = intent.getStringExtra(EXTRA_RUNTIME_HOME).orEmpty(),
            javaPath = intent.getStringExtra(EXTRA_JAVA_PATH).orEmpty(),
            versionText = intent.getStringExtra(EXTRA_RUNTIME_VERSION).orEmpty(),
            majorVersion = intent.getIntExtra(EXTRA_RUNTIME_MAJOR, 0)
        )
        val allowMultiple = intent.getBooleanExtra(EXTRA_ALLOW_MULTIPLE, false)
        val startingNotification = buildNotification("Starting ${server.name}")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, startingNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, startingNotification)
        }
        acquireWakeLock()
        Thread({
            val result = ServerProcessEngine.start(applicationContext, server, runtime, allowMultiple)
            val manager = getSystemService(NotificationManager::class.java)
            if (result.isFailure) {
                ServerProcessEngine.publishFailure(server, result.exceptionOrNull()?.message ?: "Could not start the server.")
                val count = ServerProcessEngine.activeCount()
                if (count > 0) {
                    manager.notify(NOTIFICATION_ID, buildNotification("$count server process${if (count == 1) "" else "es"} active"))
                } else {
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            } else {
                val count = ServerProcessEngine.activeCount()
                manager.notify(NOTIFICATION_ID, buildNotification("$count server process${if (count == 1) "" else "es"} active"))
            }
        }, "NexaHost-start-${server.id.take(8)}").apply { isDaemon = true }.start()
    }

    private fun buildNotification(message: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("NexaHost is hosting")
                .setContentText(message)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("NexaHost is hosting")
                .setContentText(message)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "NexaHost server hosting", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        val held = wakeLock
        if (held != null && held.isHeld) return
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NexaHost:hosting").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
        wakeLock = null
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "nexahost_hosting"
        private const val NOTIFICATION_ID = 7401
        private const val ACTION_START = "com.nexahost.app.action.START_SERVER"
        private const val ACTION_STOP = "com.nexahost.app.action.STOP_SERVER"
        private const val EXTRA_SERVER_ID = "server_id"
        private const val EXTRA_SERVER_NAME = "server_name"
        private const val EXTRA_VERSION = "minecraft_version"
        private const val EXTRA_LOADER = "loader"
        private const val EXTRA_LOADER_VERSION = "loader_version"
        private const val EXTRA_PROFILE = "resource_profile"
        private const val EXTRA_MIN_RAM = "min_ram_mb"
        private const val EXTRA_MAX_RAM = "max_ram_mb"
        private const val EXTRA_CPU_CORES = "cpu_cores"
        private const val EXTRA_PORT = "port"
        private const val EXTRA_MAX_PLAYERS = "max_players"
        private const val EXTRA_JAR_PATH = "server_jar_path"
        private const val EXTRA_ICON_PATH = "server_icon_path"
        private const val EXTRA_REQUIRED_JAVA = "required_java_major"
        private const val EXTRA_ARTIFACT_SHA1 = "artifact_sha1"
        private const val EXTRA_ARTIFACT_SHA256 = "artifact_sha256"
        private const val EXTRA_EULA = "eula_accepted"
        private const val EXTRA_RUNTIME_ID = "runtime_id"
        private const val EXTRA_RUNTIME_NAME = "runtime_name"
        private const val EXTRA_RUNTIME_HOME = "runtime_home"
        private const val EXTRA_JAVA_PATH = "java_path"
        private const val EXTRA_RUNTIME_VERSION = "runtime_version"
        private const val EXTRA_RUNTIME_MAJOR = "runtime_major"
        private const val EXTRA_ALLOW_MULTIPLE = "allow_multiple"

        fun start(context: Context, server: ServerConfig, runtime: JavaRuntime, allowMultiple: Boolean) {
            val intent = Intent(context, ServerHostService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SERVER_ID, server.id)
                putExtra(EXTRA_SERVER_NAME, server.name)
                putExtra(EXTRA_VERSION, server.minecraftVersion)
                putExtra(EXTRA_LOADER, server.loader)
                putExtra(EXTRA_LOADER_VERSION, server.loaderVersion)
                putExtra(EXTRA_PROFILE, server.resourceProfile)
                putExtra(EXTRA_MIN_RAM, server.minRamMb)
                putExtra(EXTRA_MAX_RAM, server.maxRamMb)
                putExtra(EXTRA_CPU_CORES, server.cpuCores)
                putExtra(EXTRA_PORT, server.port)
                putExtra(EXTRA_MAX_PLAYERS, server.maxPlayers)
                putExtra(EXTRA_JAR_PATH, server.serverJarPath)
                putExtra(EXTRA_ICON_PATH, server.iconPath)
                putExtra(EXTRA_REQUIRED_JAVA, server.requiredJavaMajor ?: 0)
                putExtra(EXTRA_ARTIFACT_SHA1, server.serverArtifactSha1)
                putExtra(EXTRA_ARTIFACT_SHA256, server.serverArtifactSha256)
                putExtra(EXTRA_EULA, server.eulaAccepted)
                putExtra(EXTRA_RUNTIME_ID, runtime.id)
                putExtra(EXTRA_RUNTIME_NAME, runtime.name)
                putExtra(EXTRA_RUNTIME_HOME, runtime.homePath)
                putExtra(EXTRA_JAVA_PATH, runtime.javaPath)
                putExtra(EXTRA_RUNTIME_VERSION, runtime.versionText)
                putExtra(EXTRA_RUNTIME_MAJOR, runtime.majorVersion)
                putExtra(EXTRA_ALLOW_MULTIPLE, allowMultiple)
            }
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun stop(context: Context, serverId: String) {
            val intent = Intent(context, ServerHostService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_SERVER_ID, serverId)
            }
            context.startService(intent)
        }
    }
}
