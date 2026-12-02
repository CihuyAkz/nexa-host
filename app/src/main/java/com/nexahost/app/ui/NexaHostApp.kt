package com.nexahost.app.ui

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import com.nexahost.app.data.ResourceProfile
import com.nexahost.app.data.ServerConfig
import com.nexahost.app.data.ServerRepository
import com.nexahost.app.data.minecraftVersions
import com.nexahost.app.data.resourceProfiles
import com.nexahost.app.data.serverLoaders
import com.nexahost.app.storage.WorkspaceManager
import com.nexahost.app.runtime.JavaRuntime
import com.nexahost.app.runtime.JavaRuntimeManager
import com.nexahost.app.runtime.ServerProcessEngine
import com.nexahost.app.runtime.ServerProcessSnapshot
import com.nexahost.app.runtime.ArtifactDownloadProgress
import com.nexahost.app.runtime.ServerArtifactManager
import com.nexahost.app.service.ServerHostService
import com.nexahost.app.data.HostTarget
import com.nexahost.app.data.HostTargetRepository
import com.nexahost.app.runtime.RemoteServerEngine
import com.nexahost.app.runtime.CompatibilityChecker
import android.os.Handler
import android.os.Looper
import java.util.UUID
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val NexaBackground = Color(0xFF05070D)
private val NexaSurface = Color(0xFF0B1220)
private val NexaSurfaceRaised = Color(0xFF101F34)
private val NexaBlue = Color(0xFF4BA3FF)
private val NexaBlueLight = Color(0xFF71D5FF)
private val NexaGreen = Color(0xFF35C98F)
private val NexaRed = Color(0xFFFF5B6E)
private val NexaMuted = Color(0xFF9AACBF)
private val NexaBorder = Color(0xFF20364F)
private val NexaPageGradient = Brush.linearGradient(listOf(Color(0xFF05070D), Color(0xFF08172B), Color(0xFF092B54)))
private val NexaCardGradient = Brush.linearGradient(listOf(Color(0xFF101D30), Color(0xFF0A1423), Color(0xFF0C2341)))

private enum class NexaButtonTone { PRIMARY, SECONDARY, SUCCESS, DANGER, GHOST }

private data class LiquidGlassNavigationPalette(
    val fill: List<Color>,
    val glow: Color,
    val rim: Color,
    val accent: Color,
    val shadow: Color
)

private fun navigationGlassPalette(tone: NexaButtonTone): LiquidGlassNavigationPalette = when (tone) {
    NexaButtonTone.PRIMARY -> LiquidGlassNavigationPalette(
        listOf(Color(0xB51D70CF), Color(0xA80B2C56), Color(0x8845BDEB)),
        Color(0x9957C8FF), Color(0xC4DDF7FF), Color(0xFF77DFFF), Color(0x663C9BFF)
    )
    NexaButtonTone.SECONDARY -> LiquidGlassNavigationPalette(
        listOf(Color(0x40F4FAFF), Color(0x321B4974), Color(0x38102B48)),
        Color(0x5576C8FF), Color(0x88DCEEFF), Color(0xFF8DDCFF), Color(0x443B8DCA)
    )
    NexaButtonTone.SUCCESS -> LiquidGlassNavigationPalette(
        listOf(Color(0xA51A8668), Color(0x88205C55), Color(0x6648BDA8)),
        Color(0x776DFFD8), Color(0xB8D9FFF0), Color(0xFF8CF5D4), Color(0x5541D3A8)
    )
    NexaButtonTone.DANGER -> LiquidGlassNavigationPalette(
        listOf(Color(0xB8B82E4A), Color(0x994F2037), Color(0x884C273B)),
        Color(0x77FF7890), Color(0xB8FFE5EA), Color(0xFFFFA0B0), Color(0x66D83C5D)
    )
    NexaButtonTone.GHOST -> LiquidGlassNavigationPalette(
        listOf(Color(0x2CFFFFFF), Color(0x201A446C), Color(0x2810253F)),
        Color(0x4478CFFF), Color(0x66E7F5FF), Color(0xFF7DDCFF), Color(0x333B8DCA)
    )
}

private fun Modifier.liquidGlassNavigationSurface(
    shape: Shape,
    tone: NexaButtonTone = NexaButtonTone.SECONDARY,
    cornerRadius: androidx.compose.ui.unit.Dp = 18.dp,
    elevation: androidx.compose.ui.unit.Dp = 16.dp
): Modifier {
    val palette = navigationGlassPalette(tone)
    return this
        .shadow(elevation, shape, clip = false, ambientColor = palette.shadow, spotColor = palette.shadow)
        .clip(shape)
        .drawBehind {
            val radius = cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
            val corner = CornerRadius(radius, radius)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = palette.fill,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(palette.glow.copy(alpha = 0.46f), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.02f),
                    radius = size.maxDimension * 0.95f
                ),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accent.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.94f, size.height * 1.08f),
                    radius = size.maxDimension * 0.75f
                ),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.17f), Color.Transparent, palette.accent.copy(alpha = 0.16f)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                style = Stroke(width = 1.25.dp.toPx()),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.rim.copy(alpha = 0.62f),
                        palette.accent.copy(alpha = 0.42f),
                        Color.Transparent,
                        palette.glow.copy(alpha = 0.72f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.5f)
                ),
                style = Stroke(width = 0.8.dp.toPx()),
                topLeft = Offset(0.8.dp.toPx(), 0.8.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(
                    (size.width - 1.6.dp.toPx()).coerceAtLeast(0f),
                    (size.height - 1.6.dp.toPx()).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius((radius - 0.8.dp.toPx()).coerceAtLeast(0f))
            )
            val topRim = Path().apply {
                moveTo(radius * 0.72f, 1.3.dp.toPx())
                cubicTo(size.width * 0.25f, -1.2.dp.toPx(), size.width * 0.66f, -1.2.dp.toPx(), size.width - radius * 0.72f, 1.3.dp.toPx())
            }
            drawPath(
                path = topRim,
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, palette.rim.copy(alpha = 0.72f), Color.White.copy(alpha = 0.78f), palette.accent.copy(alpha = 0.55f), Color.Transparent)
                ),
                style = Stroke(width = 1.15.dp.toPx())
            )
            val lowerCaustic = Path().apply {
                moveTo(radius, size.height - 1.8.dp.toPx())
                cubicTo(size.width * 0.36f, size.height + 1.dp.toPx(), size.width * 0.72f, size.height + 1.dp.toPx(), size.width - radius, size.height - 1.8.dp.toPx())
            }
            drawPath(
                path = lowerCaustic,
                brush = Brush.horizontalGradient(listOf(Color.Transparent, palette.accent.copy(alpha = 0.42f), Color.Transparent)),
                style = Stroke(width = 1.1.dp.toPx())
            )
            val reflectedSweep = Path().apply {
                moveTo(radius * 0.75f, size.height * 0.23f)
                cubicTo(size.width * 0.34f, size.height * 0.04f, size.width * 0.62f, size.height * 0.06f, size.width - radius * 0.7f, size.height * 0.23f)
            }
            drawPath(
                path = reflectedSweep,
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.12f), palette.accent.copy(alpha = 0.10f), Color.Transparent)),
                style = Stroke(width = 5.dp.toPx())
            )
        }
}

@Composable
private fun NexaButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: NexaButtonTone = NexaButtonTone.PRIMARY,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val foreground = when (tone) {
        NexaButtonTone.SUCCESS -> Color(0xFFE7FFF7)
        NexaButtonTone.DANGER -> Color(0xFFFFF0F3)
        else -> Color(0xFFF1F8FF)
    }
    val container = when (tone) {
        NexaButtonTone.PRIMARY -> NexaBlue
        NexaButtonTone.SUCCESS -> Color(0xFF167B55)
        NexaButtonTone.DANGER -> Color(0xFFB42332)
        else -> Color.Transparent
    }
    val buttonModifier = modifier.heightIn(min = if (compact) 36.dp else 44.dp)
    val rowContent: @Composable RowScope.() -> Unit = {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
    when (tone) {
        NexaButtonTone.GHOST -> TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = buttonModifier,
            contentPadding = PaddingValues(0.dp),
            content = rowContent
        )
        NexaButtonTone.SECONDARY -> OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = buttonModifier,
            border = BorderStroke(1.dp, NexaBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEAF3FF)),
            contentPadding = PaddingValues(0.dp),
            content = rowContent
        )
        else -> Button(
            onClick = onClick,
            enabled = enabled,
            modifier = buttonModifier,
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = foreground),
            contentPadding = PaddingValues(0.dp),
            content = rowContent
        )
    }
}

@Composable
private fun NexaTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: NexaButtonTone = NexaButtonTone.GHOST,
    content: @Composable RowScope.() -> Unit
) {
    val foreground = when (tone) {
        NexaButtonTone.DANGER -> NexaRed
        NexaButtonTone.SUCCESS -> NexaGreen
        else -> NexaBlueLight
    }
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = foreground),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, content = content)
    }
}

@Composable
private fun Card(
    colors: CardColors,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(NexaSurface.copy(alpha = 0.96f))
            .border(1.dp, NexaBorder, shape),
        content = content
    )
}

private enum class Page {
    HOME,
    DASHBOARD,
    ABOUT,
    RESOURCES,
    SETTINGS,
    CREATE,
    RUNTIME,
    HOSTS
}

private enum class Tab(val title: String) {
    HOME("Home"),
    DASHBOARD("Dashboard"),
    ABOUT("About")
}

@Composable
fun NexaHostApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("nexahost_setup", Context.MODE_PRIVATE) }
    val runtimePreferences = remember { context.getSharedPreferences("nexahost_runtime", Context.MODE_PRIVATE) }
    var setupComplete by remember { mutableStateOf(preferences.getBoolean("setup_complete", false)) }
    var workspaceUriText by remember { mutableStateOf(preferences.getString("workspace_uri", null)) }
    val workspaceUri = workspaceUriText?.let { Uri.parse(it) }
    val servers = remember { mutableStateListOf<ServerConfig>().apply { addAll(ServerRepository.load(context)) } }
    val hostTargets = remember { mutableStateListOf<HostTarget>().apply { addAll(HostTargetRepository.load(context)) } }
    val runtimes = remember { mutableStateListOf<JavaRuntime>().apply { addAll(JavaRuntimeManager.installed(context)) } }
    var selectedRuntimeId by remember { mutableStateOf(runtimePreferences.getString("selected_runtime", null)) }
    var page by remember { mutableStateOf(Page.HOME) }
    var activeTab by remember { mutableStateOf(Tab.HOME) }
    var warningTarget by remember { mutableStateOf<ServerConfig?>(null) }
    var showRuntimeInfo by remember { mutableStateOf(false) }
    var compatibilityText by remember { mutableStateOf<String?>(null) }
    var showChildProcessHelp by remember { mutableStateOf(false) }
    var selectedServer by remember { mutableStateOf<ServerConfig?>(null) }
    var fileManagerServer by remember { mutableStateOf<ServerConfig?>(null) }
    var consoleServer by remember { mutableStateOf<ServerConfig?>(null) }
    var pendingServerId by remember { mutableStateOf<String?>(null) }
    val processStates by ServerProcessEngine.states.collectAsState()
    val appScope = rememberCoroutineScope()
    var artifactInstallServerId by remember { mutableStateOf<String?>(null) }
    var artifactInstallProgress by remember { mutableStateOf<ArtifactDownloadProgress?>(null) }
    val runningIds = processStates.values.filter { it.status == "RUNNING" || it.status == "STARTING" || it.status == "STOPPING" }.map { it.serverId }
    val localActiveIds = processStates.values.filter { !it.remote && (it.status == "RUNNING" || it.status == "STARTING" || it.status == "STOPPING") }.map { it.serverId }
    val runtimePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Thread({
                val result = runCatching { JavaRuntimeManager.importZip(context, uri) }
                Handler(Looper.getMainLooper()).post {
                    result.onSuccess { runtime ->
                        runtimes.removeAll { it.id == runtime.id }
                        runtimes.add(runtime)
                        selectedRuntimeId = runtime.id
                        runtimePreferences.edit().putString("selected_runtime", runtime.id).apply()
                        Toast.makeText(context, "${runtime.name} installed and validated", Toast.LENGTH_LONG).show()
                    }.onFailure { error ->
                        Toast.makeText(context, error.message ?: "Runtime import failed", Toast.LENGTH_LONG).show()
                    }
                }
            }, "NexaHost-runtime-import").apply { isDaemon = true }.start()
        }
    }
    val serverJarPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = selectedServer
        if (uri != null && target != null) {
            appScope.launch {
                val path = withContext(Dispatchers.IO) { WorkspaceManager.importServerJar(context, uri, target.id) }
                if (path == null) {
                    Toast.makeText(context, "Choose a valid .jar file.", Toast.LENGTH_LONG).show()
                } else {
                    val latest = servers.firstOrNull { it.id == target.id } ?: target
                    val updated = latest.copy(
                        serverJarPath = path,
                        serverArtifactSource = "Manual import",
                        serverArtifactVersion = File(path).name,
                        loaderVersion = File(path).name,
                        requiredJavaMajor = null,
                        serverArtifactSha1 = null,
                        serverArtifactSha256 = null
                    )
                    val index = servers.indexOfFirst { it.id == target.id }
                    if (index >= 0) servers[index] = updated
                    ServerRepository.save(context, servers)
                    selectedServer = updated
                    Toast.makeText(context, "Server JAR imported", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val workspacePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val initialized = WorkspaceManager.initialize(context, uri)
            if (initialized) {
                workspaceUriText = uri.toString()
                preferences.edit().putString("workspace_uri", uri.toString()).apply()
                Toast.makeText(context, "NexaHost workspace is ready", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Could not initialize this folder. Choose another folder.", Toast.LENGTH_LONG).show()
            }
        }
    }
    val openNotificationSettings = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(processStates) {
        val pending = pendingServerId
        if (pending != null && processStates.containsKey(pending)) pendingServerId = null
    }

    fun launchServer(server: ServerConfig, allowMultiple: Boolean) {
        if (!server.eulaAccepted) {
            Toast.makeText(context, "Accept the Minecraft EULA in this server profile before starting it.", Toast.LENGTH_LONG).show()
            selectedServer = server
            return
        }
        if (server.serverJarPath.isNullOrBlank()) {
            Toast.makeText(context, "Open server Details and download or import its server software first.", Toast.LENGTH_LONG).show()
            selectedServer = server
            return
        }
        val runtime = JavaRuntimeManager.detectCompatibleRuntime(context, selectedRuntimeId)
        if (runtime != null && server.requiredJavaMajor != null && runtime.majorVersion < server.requiredJavaMajor) {
            Toast.makeText(context, "This server requires Java ${server.requiredJavaMajor} or newer. Select another runtime.", Toast.LENGTH_LONG).show()
            page = Page.RUNTIME
            return
        }
        if (runtime == null) {
            Toast.makeText(context, "Import and select an Android-compatible Java Runtime first.", Toast.LENGTH_LONG).show()
            page = Page.RUNTIME
            return
        }
        pendingServerId = server.id
        runCatching { ServerHostService.start(context, server, runtime, allowMultiple) }
            .onFailure {
                pendingServerId = null
                Toast.makeText(context, it.message ?: "Could not start the server process.", Toast.LENGTH_LONG).show()
            }
    }

    fun openBatterySettings() {
        val request = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:${context.packageName}"))
        val fallback = Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val opened = runCatching { context.startActivity(request) }
        if (opened.isFailure) {
            runCatching { context.startActivity(fallback) }
                .onFailure { Toast.makeText(context, "Battery settings could not be opened on this device.", Toast.LENGTH_LONG).show() }
        }
    }

    fun stopAny(serverId: String) {
        if (RemoteServerEngine.manages(serverId)) RemoteServerEngine.stop(serverId) else ServerHostService.stop(context, serverId)
    }

    fun launchRemoteServer(server: ServerConfig) {
        val target = hostTargets.firstOrNull { it.id == server.hostTargetId }
        if (target == null) {
            Toast.makeText(context, "The host device for this server was removed. Choose another host device in Details.", Toast.LENGTH_LONG).show()
            selectedServer = server
            return
        }
        if (!server.eulaAccepted) {
            Toast.makeText(context, "Accept the Minecraft EULA in this server profile before starting it.", Toast.LENGTH_LONG).show()
            selectedServer = server
            return
        }
        if (server.serverJarPath.isNullOrBlank()) {
            Toast.makeText(context, "Open server Details and download or import its server software first.", Toast.LENGTH_LONG).show()
            selectedServer = server
            return
        }
        if (target.hostKeyFingerprint == null) {
            Toast.makeText(context, "Trust ${target.name}'s host key in Host Devices before starting a server on it.", Toast.LENGTH_LONG).show()
            page = Page.HOSTS
            return
        }
        RemoteServerEngine.start(context, server, target)
    }

    fun requestServerStart(server: ServerConfig) {
        if (runningIds.contains(server.id) || pendingServerId == server.id || RemoteServerEngine.manages(server.id)) {
            Toast.makeText(context, "This server is already running or starting.", Toast.LENGTH_SHORT).show()
            return
        }
        if (server.hostTargetId != HostTarget.LOCAL_ID) {
            launchRemoteServer(server)
            return
        }
        val currentlyActive = localActiveIds.isNotEmpty() || pendingServerId != null
        if (currentlyActive) warningTarget = server else launchServer(server, false)
    }

    fun startArtifactInstall(server: ServerConfig) {
        if (artifactInstallServerId != null) return
        if (ServerProcessEngine.isRunning(server.id)) {
            Toast.makeText(context, "Stop this server before replacing its software.", Toast.LENGTH_LONG).show()
            return
        }
        if (!ServerArtifactManager.supportsAutomaticInstall(server.loader)) {
            Toast.makeText(context, ServerArtifactManager.installHelp(server.loader), Toast.LENGTH_LONG).show()
            return
        }
        artifactInstallServerId = server.id
        artifactInstallProgress = ArtifactDownloadProgress("Resolving ${server.loader} server artifact")
        appScope.launch {
            try {
                val result = ServerArtifactManager.install(context, server) { progress ->
                    Handler(Looper.getMainLooper()).post { artifactInstallProgress = progress }
                }
                val latest = servers.firstOrNull { it.id == server.id } ?: server
                val updated = latest.copy(
                    serverJarPath = result.filePath,
                    serverArtifactSource = result.source,
                    serverArtifactVersion = result.versionLabel,
                    loaderVersion = result.resolvedLoaderVersion,
                    requiredJavaMajor = result.requiredJavaMajor,
                    serverArtifactSha1 = result.sha1,
                    serverArtifactSha256 = result.sha256
                )
                val index = servers.indexOfFirst { it.id == server.id }
                if (index >= 0) servers[index] = updated
                ServerRepository.save(context, servers)
                if (selectedServer?.id == server.id) selectedServer = updated
                Toast.makeText(context, "${server.loader} server software installed", Toast.LENGTH_LONG).show()
            } catch (error: Throwable) {
                Toast.makeText(context, error.message ?: "Server download failed", Toast.LENGTH_LONG).show()
            } finally {
                artifactInstallServerId = null
                artifactInstallProgress = null
            }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = NexaBlue,
            secondary = NexaBlueLight,
            background = NexaBackground,
            surface = NexaSurface,
            error = NexaRed,
            onPrimary = Color(0xFF06111E),
            onBackground = Color(0xFFEAF3FF),
            onSurface = Color(0xFFEAF3FF)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize().background(NexaPageGradient)) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x302F95FF), Color(0x0C297BD4), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.12f),
                        radius = size.maxDimension * 0.78f
                    ),
                    radius = size.maxDimension * 0.78f,
                    center = Offset(size.width * 0.92f, size.height * 0.12f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x1F2E79D1), Color.Transparent),
                        center = Offset(size.width * 0.05f, size.height * 0.9f),
                        radius = size.maxDimension * 0.7f
                    ),
                    radius = size.maxDimension * 0.7f,
                    center = Offset(size.width * 0.05f, size.height * 0.9f)
                )
            }
            Box(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            if (!setupComplete) {
                SetupScreen(
                    workspaceSelected = workspaceUri != null,
                    workspaceLabel = if (workspaceUri != null) ".NexaHost workspace selected" else "No workspace selected",
                    runtimeInstalled = runtimes.isNotEmpty(),
                    runtimeLabel = runtimes.firstOrNull()?.versionText ?: "No Java runtime installed",
                    onChooseWorkspace = { workspacePicker.launch(null) },
                    onImportRuntime = { runtimePicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")) },
                    onNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= 33) openNotificationSettings.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    onContinue = {
                        preferences.edit().putBoolean("setup_complete", true).apply()
                        setupComplete = true
                        page = Page.HOME
                        activeTab = Tab.HOME
                    }
                )
            } else if (page == Page.CREATE) {
                CreateServerScreen(
                    workspaceUri = workspaceUri,
                    onBack = { page = Page.DASHBOARD; activeTab = Tab.DASHBOARD },
                    hostTargets = hostTargets,
                    onCreate = { server ->
                        val directoryReady = WorkspaceManager.createServerDirectory(context, workspaceUri, server.id)
                        WorkspaceManager.copyServerIconToWorkspace(context, server.iconPath, workspaceUri, server.id)
                        servers.add(server)
                        ServerRepository.save(context, servers)
                        page = Page.DASHBOARD
                        activeTab = Tab.DASHBOARD
                        if (!directoryReady) {
                            Toast.makeText(context, "Server profile saved. Workspace folder could not be created.", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Server profile created. Open Details to download or import server software.", Toast.LENGTH_LONG).show()
                        }
                    }
                )
            } else if (page == Page.RUNTIME) {
                RuntimeManagerScreen(
                    runtimes = runtimes,
                    selectedRuntimeId = selectedRuntimeId,
                    onBack = { page = Page.DASHBOARD; activeTab = Tab.DASHBOARD },
                    onImport = { runtimePicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")) },
                    onSelect = { runtime ->
                        selectedRuntimeId = runtime.id
                        runtimePreferences.edit().putString("selected_runtime", runtime.id).apply()
                    },
                    onRemove = { runtime ->
                        if (selectedRuntimeId == runtime.id) selectedRuntimeId = null
                        runtimePreferences.edit().putString("selected_runtime", selectedRuntimeId).apply()
                        JavaRuntimeManager.remove(context, runtime.id)
                        runtimes.remove(runtime)
                    }
                )
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .navigationBarsPadding()
                                .liquidGlassNavigationSurface(RoundedCornerShape(28.dp), NexaButtonTone.SECONDARY, 28.dp, 20.dp)
                                .padding(7.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Tab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                val itemShape = RoundedCornerShape(20.dp)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(itemShape)
                                        .then(
                                            if (selected) Modifier.liquidGlassNavigationSurface(
                                                itemShape,
                                                NexaButtonTone.PRIMARY,
                                                20.dp,
                                                8.dp
                                            ) else Modifier
                                        )
                                        .clickable {
                                            activeTab = tab
                                            page = when (tab) {
                                                Tab.HOME -> Page.HOME
                                                Tab.DASHBOARD -> Page.DASHBOARD
                                                Tab.ABOUT -> Page.ABOUT
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    val icon = when (tab) {
                                        Tab.HOME -> Icons.Default.Home
                                        Tab.DASHBOARD -> Icons.Default.Dashboard
                                        Tab.ABOUT -> Icons.Default.Info
                                    }
                                    androidx.compose.material3.Icon(
                                        icon,
                                        contentDescription = tab.title,
                                        tint = if (selected) Color(0xFFEAF8FF) else NexaMuted,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        tab.title,
                                        color = if (selected) Color.White else NexaMuted,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding).fillMaxSize()) {
                        when (page) {
                            Page.HOME -> HomeScreen(
                                servers = servers,
                                processStates = processStates,
                                pendingServerId = pendingServerId,
                                onOpenServer = { selectedServer = it }
                            )
                            Page.DASHBOARD -> DashboardScreen(
                                servers = servers,
                                processStates = processStates,
                                pendingServerId = pendingServerId,
                                onCreate = { page = Page.CREATE },
                                onStart = { requestServerStart(it) },
                                onStop = { stopAny(it) },
                                onOpenServer = { selectedServer = it },
                                onPinToggle = { server ->
                                    val updated = server.copy(isPinned = !server.isPinned)
                                    val index = servers.indexOfFirst { it.id == server.id }
                                    if (index >= 0) servers[index] = updated
                                    ServerRepository.save(context, servers)
                                    Toast.makeText(context, if (updated.isPinned) "Pinned to Home" else "Removed from Home", Toast.LENGTH_SHORT).show()
                                },
                                onResources = { page = Page.RESOURCES },
                                onSettings = { page = Page.SETTINGS }
                            )
                            Page.ABOUT -> AboutScreen()
                            Page.RESOURCES -> ResourcesScreen(onBack = { page = Page.DASHBOARD })
                            Page.SETTINGS -> SettingsScreen(
                                workspaceSelected = workspaceUri != null,
                                onBack = { page = Page.DASHBOARD },
                                onChooseWorkspace = { workspacePicker.launch(null) },
                                onRuntimeManager = { page = Page.RUNTIME },
                                onRuntimeInfo = { showRuntimeInfo = true },
                                onHostDevices = { page = Page.HOSTS },
                                onCompatibility = {
                                    appScope.launch {
                                        val runtime = JavaRuntimeManager.detectCompatibleRuntime(context, selectedRuntimeId)
                                        compatibilityText = withContext(Dispatchers.IO) { CompatibilityChecker.summary(context, runtime) }
                                    }
                                },
                                onBatterySettings = { openBatterySettings() },
                                onChildProcessHelp = { showChildProcessHelp = true }
                            )
                            Page.HOSTS -> HostDevicesScreen(
                                targets = hostTargets,
                                serverCountFor = { id -> servers.count { it.hostTargetId == id } },
                                onBack = { page = Page.SETTINGS }
                            )
                            Page.CREATE, Page.RUNTIME -> Unit
                        }
                    }
                }
            }
            }

            if (warningTarget != null) {
                val target = warningTarget!!
                AlertDialog(
                    onDismissRequest = { warningTarget = null },
                    containerColor = NexaSurfaceRaised,
                    icon = { androidx.compose.material3.Icon(Icons.Default.WarningAmber, null, tint = NexaRed, modifier = Modifier.size(34.dp)) },
                    title = { Text("Run another server?", fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${target.name} is about to start while another server is already running.")
                            Text("Both servers will share your device's available RAM, CPU time, cooling capacity and battery. The extra workload may increase device temperature and battery use, reduce performance, trigger thermal throttling, or cause Android to stop a process when resources become scarce.")
                            Text("Continue only if you understand the additional load. NexaHost will still monitor the processes, but it cannot guarantee that the device will remain cool or responsive.", color = NexaMuted)
                        }
                    },
                    confirmButton = {
                        NexaButton(
                            onClick = {
                                val confirmed = target
                                warningTarget = null
                                launchServer(confirmed, true)
                            },
                            tone = NexaButtonTone.DANGER
                        ) { Text("Yes, run multiple servers") }
                    },
                    dismissButton = {
                        NexaButton(
                            onClick = { warningTarget = null },
                            tone = NexaButtonTone.SUCCESS
                        ) { Text("Cancel") }
                    }
                )
            }

            compatibilityText?.let { text ->
                AlertDialog(
                    onDismissRequest = { compatibilityText = null },
                    containerColor = NexaSurfaceRaised,
                    title = { Text("Compatibility check") },
                    text = { Text(text, fontSize = 12.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
                    confirmButton = { NexaTextButton(onClick = { compatibilityText = null }) { Text("Close") } }
                )
            }

            if (showChildProcessHelp) {
                AlertDialog(
                    onDismissRequest = { showChildProcessHelp = false },
                    containerColor = NexaSurfaceRaised,
                    title = { Text("Keep the server alive on Android 12 and newer") },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("The server runs as a child process of NexaHost. Android 12 and newer can kill such processes in the background, which looks like the server stopping by itself with no error.", fontSize = 12.sp)
                            Text("Android 14 and newer: open Developer options and turn on Disable child process restrictions (the name can differ by manufacturer).", fontSize = 12.sp)
                            Text("Android 12 and 13: connect the device to a computer with USB debugging and run: adb shell settings put global settings_enable_monitor_phantom_procs false", fontSize = 12.sp)
                            Text("Also allow NexaHost to ignore battery optimization and, on Xiaomi, Oppo, Vivo, Huawei, Samsung and similar devices, set battery usage to unrestricted and allow auto-start. These steps depend on the device and cannot be verified from inside the app.", color = NexaMuted, fontSize = 11.sp)
                        }
                    },
                    confirmButton = { NexaTextButton(onClick = { showChildProcessHelp = false }) { Text("Got it") } }
                )
            }

            if (showRuntimeInfo) {
                AlertDialog(
                    onDismissRequest = { showRuntimeInfo = false },
                    containerColor = NexaSurfaceRaised,
                    title = { Text("Java Runtime compatibility") },
                    text = { Text("NexaHost imports a Java runtime archive into private app storage and tests it by running java -version. The runtime must be built for Android's native environment and this device's CPU architecture. A standard desktop Linux JDK archive is usually not suitable for Android.") },
                    confirmButton = { NexaTextButton(onClick = { showRuntimeInfo = false }) { Text("Got it") } }
                )
            }

            if (selectedServer != null && fileManagerServer == null && consoleServer == null) {
                val selected = selectedServer!!
                ServerDetailsDialog(
                    server = selected,
                    processState = processStates[selected.id],
                    isRunning = runningIds.contains(selected.id),
                    onDismiss = { selectedServer = null },
                    onStop = { stopAny(selected.id) },
                    onImportJar = { serverJarPicker.launch(arrayOf("application/java-archive", "application/x-java-archive", "application/octet-stream", "*/*")) },
                    onDownloadArtifact = { startArtifactInstall(it) },
                    isDownloadingArtifact = artifactInstallServerId == selected.id,
                    downloadProgress = if (artifactInstallServerId == selected.id) artifactInstallProgress else null,
                    hostTargets = hostTargets,
                    onHostChanged = { hostId ->
                        val updated = selected.copy(hostTargetId = hostId)
                        val index = servers.indexOfFirst { it.id == selected.id }
                        if (index >= 0) servers[index] = updated
                        ServerRepository.save(context, servers)
                        selectedServer = updated
                    },
                    onOpenFileManager = { fileManagerServer = selected },
                    onOpenConsole = { consoleServer = selected },
                    onEulaChanged = { accepted ->
                        val updated = selected.copy(eulaAccepted = accepted)
                        val index = servers.indexOfFirst { it.id == selected.id }
                        if (index >= 0) servers[index] = updated
                        ServerRepository.save(context, servers)
                        selectedServer = updated
                    },
                    onPinChanged = { pinned ->
                        val updated = selected.copy(isPinned = pinned)
                        val index = servers.indexOfFirst { it.id == selected.id }
                        if (index >= 0) servers[index] = updated
                        ServerRepository.save(context, servers)
                        selectedServer = updated
                        Toast.makeText(context, if (pinned) "Pinned to Home" else "Removed from Home", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            fileManagerServer?.let { target ->
                ServerFileManagerDialog(
                    serverName = target.name,
                    rootDirectory = File(context.filesDir, "server-data/${target.id}"),
                    isServerRunning = runningIds.contains(target.id),
                    onDismiss = { fileManagerServer = null }
                )
            }
            consoleServer?.let { target ->
                val snapshot = processStates[target.id]
                ServerConsoleDialog(
                    serverName = target.name,
                    serverId = target.id,
                    status = snapshot?.status ?: "STOPPED",
                    logs = snapshot?.logs.orEmpty(),
                    totalLines = snapshot?.totalLines ?: 0L,
                    error = snapshot?.error,
                    isRunning = runningIds.contains(target.id),
                    onSendCommand = { command ->
                        (if (RemoteServerEngine.manages(target.id)) RemoteServerEngine.sendCommand(target.id, command) else ServerProcessEngine.sendCommand(context, target.id, command))
                            .onFailure { Toast.makeText(context, it.message ?: "Could not send command", Toast.LENGTH_LONG).show() }
                    },
                    onStop = { stopAny(target.id) },
                    onClearDisplay = { ServerProcessEngine.clearLogs(target.id) },
                    onDismiss = { consoleServer = null }
                )
            }
        }
    }
}

@Composable
private fun SetupScreen(
    workspaceSelected: Boolean,
    workspaceLabel: String,
    runtimeInstalled: Boolean,
    runtimeLabel: String,
    onChooseWorkspace: () -> Unit,
    onImportRuntime: () -> Unit,
    onNotificationPermission: () -> Unit,
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
    val totalRamGb = memoryInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown"
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(17.dp)).background(NexaSurfaceRaised),
                    contentAlignment = Alignment.Center
                ) {
                    Text("N", color = NexaBlue, fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
                Column {
                    Text("NexaHost", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("MOBILE SERVER MANAGER", fontSize = 10.sp, color = NexaMuted, letterSpacing = 1.5.sp)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Let's prepare your device.", fontSize = 27.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                Text("Complete the initial setup to create your NexaHost workspace and configure your server manager.", color = NexaMuted, fontSize = 14.sp)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DEVICE COMPATIBILITY", color = NexaBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SetupMetric("Android", Build.VERSION.RELEASE ?: "Unknown")
                        SetupMetric("Architecture", abi)
                        SetupMetric("Total RAM", String.format("%.1f GB", totalRamGb))
                    }
                    SetupRequirement("Device compatibility check", "Detected Android version, CPU architecture and memory", true, "AUTO")
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("REQUIRED WORKSPACE", color = NexaBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    SetupRequirement("Storage folder access", workspaceLabel, workspaceSelected, if (workspaceSelected) "READY" else "REQUIRED")
                    NexaButton(
                        onClick = onChooseWorkspace,
                        modifier = Modifier.fillMaxWidth(),
                        tone = NexaButtonTone.SECONDARY
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Folder, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (workspaceSelected) "Change workspace folder" else "Choose workspace folder")
                    }
                    SetupRequirement("Create .NexaHost directories", "core, servers, runtime, libraries, downloads and settings", workspaceSelected, if (workspaceSelected) "READY" else "WAITING")
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ANDROID INTEGRATION", color = NexaBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    SetupRequirement("Notification permission", "Recommended for future background server status", false, "OPTIONAL")
                    NexaButton(tone = NexaButtonTone.SECONDARY, onClick = onNotificationPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Request notification permission")
                    }
                    SetupRequirement("Java runtime", runtimeLabel, runtimeInstalled, if (runtimeInstalled) "READY" else "REQUIRED")
                    NexaButton(onClick = onImportRuntime, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.PRIMARY) {
                        androidx.compose.material3.Icon(Icons.Default.CloudUpload, null)
                        Spacer(Modifier.width(7.dp))
                        Text(if (runtimeInstalled) "Import another runtime" else "Import Java Runtime ZIP")
                    }
                    SetupRequirement("Network access permission", "Internet and network permissions are declared; live connectivity is checked when needed", true, "DECLARED")
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF172B3E)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Hosting setup", color = NexaBlue, fontWeight = FontWeight.Bold)
                    Text("Choose a workspace now. Add an Android-compatible Java runtime before starting your first server.", color = Color(0xFFD0DEEC), fontSize = 12.sp)
                }
            }
        }
        item {
            NexaButton(
                onClick = onContinue,
                enabled = workspaceSelected && runtimeInstalled,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                tone = NexaButtonTone.PRIMARY
            ) {
                Text("Continue to NexaHost", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                androidx.compose.material3.Icon(Icons.Default.ChevronRight, null)
            }
        }
    }
}

@Composable
private fun SetupMetric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = NexaMuted, fontSize = 10.sp)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SetupRequirement(title: String, description: String, ready: Boolean, status: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.material3.Icon(
            if (ready) Icons.Default.CheckCircle else Icons.Default.MoreHoriz,
            null,
            tint = if (ready) NexaGreen else NexaMuted,
            modifier = Modifier.size(22.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = NexaMuted, fontSize = 11.sp)
        }
        Text(status, color = if (ready) NexaGreen else NexaMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HomeScreen(
    servers: List<ServerConfig>,
    processStates: Map<String, ServerProcessSnapshot>,
    pendingServerId: String?,
    onOpenServer: (ServerConfig) -> Unit
) {
    val pinnedServers = servers.filter { it.isPinned }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            "Nexa : Local Hosting",
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFF1F7FF)
        )
        if (pinnedServers.isEmpty()) {
            Text(
                "No pinned servers yet.",
                color = NexaMuted,
                fontSize = 13.sp
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pinnedServers, key = { it.id }) { server ->
                    val status = processStates[server.id]?.status
                        ?: if (pendingServerId == server.id) "STARTING" else "STOPPED"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = NexaSurface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onOpenServer(server) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ServerIcon(server.iconPath, Modifier.size(46.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(server.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Minecraft ${server.minecraftVersion} · ${server.loader}", color = NexaMuted, fontSize = 11.sp)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(status, color = when (status) {
                                    "RUNNING" -> NexaGreen
                                    "FAILED" -> NexaRed
                                    else -> NexaMuted
                                }, fontWeight = FontWeight.SemiBold, fontSize = 9.sp)
                                Text("${server.port}", color = NexaMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewMetric(label: String, value: String, footer: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = NexaMuted, fontSize = 10.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Text(footer, color = NexaMuted, fontSize = 9.sp)
    }
}

@Composable
private fun DashboardScreen(
    servers: List<ServerConfig>,
    processStates: Map<String, ServerProcessSnapshot>,
    pendingServerId: String?,
    onCreate: () -> Unit,
    onStart: (ServerConfig) -> Unit,
    onStop: (String) -> Unit,
    onOpenServer: (ServerConfig) -> Unit,
    onPinToggle: (ServerConfig) -> Unit,
    onResources: () -> Unit,
    onSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Dashboard", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Create and manage your local servers", color = NexaMuted, fontSize = 12.sp)
            }
        }
        item {
            Button(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NexaBlue, contentColor = Color.White)
            ) {
                androidx.compose.material3.Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(7.dp))
                Text("Create Server", fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onResources, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, NexaBorder)) {
                    androidx.compose.material3.Icon(Icons.Default.Tune, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Resources", fontSize = 11.sp)
                }
                OutlinedButton(onClick = onSettings, modifier = Modifier.weight(1f), border = BorderStroke(1.dp, NexaBorder)) {
                    androidx.compose.material3.Icon(Icons.Default.Settings, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Environment", fontSize = 11.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Your Servers", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("${servers.size} saved", color = NexaMuted, fontSize = 11.sp)
            }
        }
        if (servers.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(16.dp)) {
                    Column(
                        Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Storage, null, tint = NexaMuted, modifier = Modifier.size(34.dp))
                        Text("No server profiles", fontWeight = FontWeight.SemiBold)
                        Text("Create your first server profile to get started.", color = NexaMuted, fontSize = 12.sp)
                    }
                }
            }
        }
        items(servers, key = { it.id }) { server ->
            val status = processStates[server.id]?.status
                ?: if (pendingServerId == server.id) "STARTING" else "STOPPED"
            ServerCard(
                server = server,
                status = status,
                onStart = { onStart(server) },
                onStop = { onStop(server.id) },
                onOpen = { onOpenServer(server) },
                onPinToggle = { onPinToggle(server) }
            )
        }
    }
}

@Composable
private fun ServerCard(
    server: ServerConfig,
    status: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpen: () -> Unit,
    onPinToggle: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ServerIcon(server.iconPath, Modifier.size(54.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(server.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Minecraft ${server.minecraftVersion} · ${server.loader}", color = NexaMuted, fontSize = 11.sp)
                    Text("${server.resourceProfile} · ${server.maxRamMb} MB RAM · ${server.cpuCores} CPU hint", color = NexaMuted, fontSize = 10.sp)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(status, color = if (status == "RUNNING") NexaGreen else if (status == "FAILED") NexaRed else NexaMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    Text("PORT ${server.port}", color = NexaMuted, fontSize = 9.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = if (status == "RUNNING" || status == "STOPPING") onStop else onStart,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (status == "RUNNING" || status == "STOPPING") NexaRed else NexaBlue
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    androidx.compose.material3.Icon(if (status == "RUNNING" || status == "STOPPING") Icons.Default.Stop else Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(5.dp))
                    Text(if (status == "RUNNING" || status == "STOPPING") "Stop" else "Start")
                }
                OutlinedButton(onClick = onOpen, border = BorderStroke(1.dp, NexaBorder), contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)) {
                    Text("Details")
                }
                TextButton(onClick = onPinToggle, contentPadding = PaddingValues(horizontal = 7.dp, vertical = 8.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.PushPin, null, tint = if (server.isPinned) NexaBlueLight else NexaMuted, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(if (server.isPinned) "Pinned" else "Pin", fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun ServerIcon(path: String?, modifier: Modifier = Modifier) {
    val bitmap = remember(path) {
        path?.let { runCatching { BitmapFactory.decodeFile(it)?.asImageBitmap() }.getOrNull() }
    }
    if (bitmap != null) {
        Image(bitmap, contentDescription = "Server icon", modifier = modifier.clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
    } else {
        Box(
            modifier = modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF203B53)),
            contentAlignment = Alignment.Center
        ) {
            Text("NX", color = NexaBlue, fontWeight = FontWeight.Black, fontSize = 18.sp)
        }
    }
}

@Composable
private fun CreateServerScreen(
    workspaceUri: Uri?,
    hostTargets: List<HostTarget>,
    onBack: () -> Unit,
    onCreate: (ServerConfig) -> Unit
) {
    val context = LocalContext.current
    val draftId = remember { UUID.randomUUID().toString() }
    var serverName by remember { mutableStateOf("") }
    var version by remember { mutableStateOf(minecraftVersions.first()) }
    var loader by remember { mutableStateOf("Paper") }
    val loaderVersion = "Auto"
    var availableVersions by remember { mutableStateOf(minecraftVersions) }
    var versionCatalogLoading by remember { mutableStateOf(false) }
    var profileName by remember { mutableStateOf("Balanced") }
    var portText by remember { mutableStateOf("25565") }
    var maxPlayersText by remember { mutableStateOf("20") }
    var customRam by remember { mutableStateOf(2048f) }
    var customCores by remember { mutableStateOf(2f) }
    var showAdvanced by remember { mutableStateOf(false) }
    var iconPath by remember { mutableStateOf<String?>(null) }
    var serverJarPath by remember { mutableStateOf<String?>(null) }
    var eulaAccepted by remember { mutableStateOf(false) }
    var hostTargetId by remember { mutableStateOf(HostTarget.LOCAL_ID) }
    var validationMessage by remember { mutableStateOf<String?>(null) }
    val jarPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            serverJarPath = WorkspaceManager.importServerJar(context, uri, draftId)
            if (serverJarPath == null) validationMessage = "The selected file could not be imported as a server JAR."
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            iconPath = WorkspaceManager.importServerIcon(context, uri, draftId)
            if (iconPath == null) validationMessage = "The selected image could not be imported."
        }
    }
    LaunchedEffect(loader) {
        versionCatalogLoading = true
        val catalog = runCatching { ServerArtifactManager.availableMinecraftVersions(loader) }.getOrDefault(emptyList())
        if (catalog.isNotEmpty()) {
            availableVersions = catalog
            if (version !in catalog) version = catalog.first()
        } else {
            availableVersions = minecraftVersions
        }
        versionCatalogLoading = false
    }
    val selectedProfile = resourceProfiles.first { it.name == profileName }
    val maxCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1).coerceAtMost(8)
    val minRam = if (profileName == "Custom") 512 else selectedProfile.minRamMb
    val maxRam = if (profileName == "Custom") customRam.roundToInt() else selectedProfile.maxRamMb
    val cpuCores = if (profileName == "Custom") customCores.roundToInt().coerceIn(1, maxCores) else selectedProfile.cpuCores.coerceAtMost(maxCores)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                NexaButton(tone = NexaButtonTone.SECONDARY, onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowBack, null)
                }
                Column {
                    Text("Create Server", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Minecraft Java configuration", color = NexaMuted, fontSize = 11.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("SERVER IDENTITY", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    OutlinedTextField(
                        value = serverName,
                        onValueChange = { serverName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Server name") },
                        placeholder = { Text("My Minecraft Server") },
                        singleLine = true
                    )
                    Text("Server Icon", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ServerIcon(iconPath, Modifier.size(64.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Choose a server image", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Saved as a 64 × 64 PNG server-icon.png", color = NexaMuted, fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                NexaButton(tone = NexaButtonTone.SECONDARY, 
                                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), compact = true
                                ) {
                                    androidx.compose.material3.Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Choose image", fontSize = 11.sp)
                                }
                                if (iconPath != null) {
                                    NexaTextButton(onClick = { iconPath = null }, tone = NexaButtonTone.DANGER) { Text("Remove", fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("HOST DEVICE", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    DropdownField(
                        "Run this server on",
                        hostTargets.firstOrNull { it.id == hostTargetId }?.name ?: HostTarget.LOCAL_NAME,
                        listOf(HostTarget.LOCAL_NAME) + hostTargets.map { it.name }
                    ) { chosen -> hostTargetId = hostTargets.firstOrNull { it.name == chosen }?.id ?: HostTarget.LOCAL_ID }
                    Text("Manage remote host devices in Dashboard › Settings › Host Devices.", color = NexaMuted, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("MINECRAFT CONFIGURATION", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    DropdownField("Minecraft version", version, availableVersions) { version = it }
                    Text(
                        if (versionCatalogLoading) "Refreshing official version catalog…" else "Version catalog is loaded from the selected loader's public metadata service when available.",
                        color = NexaMuted,
                        fontSize = 10.sp
                    )
                    DropdownField("Server loader", loader, serverLoaders) { loader = it }
                    Text(
                        if (ServerArtifactManager.supportsAutomaticInstall(loader)) {
                            if (loader == "Fabric") "Fabric Loader: latest stable version compatible with the selected Minecraft version." else "Server build: latest stable build for the selected Minecraft version."
                        } else {
                            "This loader currently uses a manually prepared server JAR. Its build label will come from the imported file."
                        },
                        color = NexaMuted,
                        fontSize = 10.sp
                    )
                    Text(
                        if (ServerArtifactManager.supportsAutomaticInstall(loader)) "Automatic server download is available for this loader. Create the profile, then open Details to install the server software." else ServerArtifactManager.installHelp(loader),
                        color = NexaMuted,
                        fontSize = 10.sp
                    )
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SERVER FILE", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text("Optional manual server JAR", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("You can import an already prepared server JAR here, or create the profile first and use Download Server Software from its Details screen for supported loaders.", color = NexaMuted, fontSize = 10.sp)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.Icon(Icons.Default.CloudUpload, null, tint = NexaBlue, modifier = Modifier.size(23.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(serverJarPath?.substringAfterLast('/') ?: "No server JAR selected", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (serverJarPath == null) "Optional · automatic install can be used later" else "Copied to NexaHost private server storage", color = NexaMuted, fontSize = 9.sp)
                        }
                        NexaButton(tone = NexaButtonTone.SECONDARY, onClick = { jarPicker.launch(arrayOf("application/java-archive", "application/x-java-archive", "application/octet-stream", "*/*")) }) {
                            Text("Choose .jar", fontSize = 10.sp)
                        }
                    }
                    if (serverJarPath != null) {
                        NexaTextButton(onClick = { serverJarPath = null }, tone = NexaButtonTone.DANGER) { Text("Remove selected JAR") }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MINECRAFT EULA", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = eulaAccepted, onCheckedChange = { eulaAccepted = it })
                        Text("I have read and agree to the Minecraft EULA.", fontSize = 11.sp)
                    }
                    Text("NexaHost will not accept the EULA automatically. You must make this choice yourself before launching a Minecraft server.", color = NexaMuted, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("RESOURCE PROFILE", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    DropdownField("Profile", profileName, resourceProfiles.map { it.name }) { profileName = it }
                    Text(selectedProfile.description, color = NexaMuted, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("RAM allocation", color = NexaMuted, fontSize = 11.sp)
                        Text("${maxRam} MB", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (profileName == "Custom") {
                        Slider(value = customRam, onValueChange = { customRam = it }, valueRange = 512f..8192f, steps = 14)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CPU core hint", color = NexaMuted, fontSize = 11.sp)
                            Text("${cpuCores} cores", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (maxCores > 1) {
                            Slider(value = customCores.coerceIn(1f, maxCores.toFloat()), onValueChange = { customCores = it }, valueRange = 1f..maxCores.toFloat(), steps = (maxCores - 2).coerceAtLeast(0))
                        } else {
                            Text("This device reports one available processor.", color = NexaMuted, fontSize = 10.sp)
                        }
                    } else {
                        Text("Initial heap: ${minRam} MB  ·  Maximum heap: ${maxRam} MB", color = NexaMuted, fontSize = 10.sp)
                        Text("CPU hint: $cpuCores core(s). This is a JVM processor-count hint, not a guaranteed physical CPU cap.", color = NexaMuted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("ADVANCED SETTINGS", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text("Port and player limit", color = NexaMuted, fontSize = 10.sp)
                        }
                        NexaTextButton(onClick = { showAdvanced = !showAdvanced }) { Text(if (showAdvanced) "Hide" else "Configure") }
                    }
                    if (showAdvanced) {
                        OutlinedTextField(value = portText, onValueChange = { portText = it.filter(Char::isDigit).take(5) }, modifier = Modifier.fillMaxWidth(), label = { Text("Server port") }, singleLine = true)
                        OutlinedTextField(value = maxPlayersText, onValueChange = { maxPlayersText = it.filter(Char::isDigit).take(3) }, modifier = Modifier.fillMaxWidth(), label = { Text("Maximum players") }, singleLine = true)
                    } else {
                        Text("Default port: 25565  ·  Maximum players: 20", color = NexaMuted, fontSize = 11.sp)
                    }
                }
            }
        }
        if (validationMessage != null) {
            item { Text(validationMessage!!, color = NexaRed, fontSize = 12.sp) }
        }
        item {
            NexaButton(
                onClick = {
                    val port = portText.toIntOrNull()
                    val maxPlayers = maxPlayersText.toIntOrNull()
                    when {
                        serverName.isBlank() -> validationMessage = "Enter a server name."
                        !eulaAccepted -> validationMessage = "Confirm that you have read and accepted the Minecraft EULA."
                        port == null || port !in 1..65535 -> validationMessage = "Enter a valid port between 1 and 65535."
                        maxPlayers == null || maxPlayers !in 1..999 -> validationMessage = "Enter a valid player limit."
                        else -> {
                            validationMessage = null
                            onCreate(
                                ServerConfig(
                                    id = draftId,
                                    name = serverName.trim(),
                                    minecraftVersion = version,
                                    loader = loader,
                                    loaderVersion = if (ServerArtifactManager.supportsAutomaticInstall(loader)) loaderVersion else "Manual import",
                                    resourceProfile = profileName,
                                    minRamMb = minRam,
                                    maxRamMb = maxRam,
                                    cpuCores = cpuCores,
                                    port = port,
                                    maxPlayers = maxPlayers,
                                    iconPath = iconPath,
                                    serverJarPath = serverJarPath,
                                    eulaAccepted = eulaAccepted,
                                    serverArtifactSource = if (serverJarPath != null) "Manual import" else null,
                                    serverArtifactVersion = serverJarPath?.substringAfterLast('/'),
                                    requiredJavaMajor = null,
                                    hostTargetId = hostTargetId
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                tone = NexaButtonTone.PRIMARY
            ) {
                Text("Create Server Profile", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                androidx.compose.material3.Icon(Icons.Default.ChevronRight, null)
            }
            Text("The profile is saved locally. Install compatible server software and select a tested Android-compatible Java runtime before starting it.", color = NexaMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun DropdownField(label: String, selected: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontSize = 12.sp, color = NexaMuted)
        Box {
            NexaButton(tone = NexaButtonTone.SECONDARY, onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(selected, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                androidx.compose.material3.Icon(Icons.Default.ChevronRight, null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutScreen() {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("About", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("The people and purpose behind Nexa.", color = NexaMuted, fontSize = 12.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("MADE BY", color = NexaBlueLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("@CihuyAkzYT", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Creator of NexaHost", color = NexaMuted, fontSize = 12.sp)
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com/@cihuyakzyt?si=QSb58O9ZliFwGas9"))
                            runCatching { context.startActivity(intent) }
                        },
                        border = BorderStroke(1.dp, NexaBorder)
                    ) {
                        Text("Visit YouTube Channel")
                        Spacer(Modifier.width(7.dp))
                        androidx.compose.material3.Icon(Icons.Default.ChevronRight, null)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ABOUT THE APP", color = NexaBlueLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Text("Nexa : Local Hosting", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "NexaHost is an Android-focused local server manager designed to help you create, configure, and manage Java server profiles directly on your own device.",
                        color = NexaMuted,
                        fontSize = 12.sp
                    )
                    Text(
                        "The project includes a workspace manager, server profiles, resource presets, Java runtime management, and process controls. Actual hosting depends on a compatible Android Java runtime and a runnable server JAR.",
                        color = NexaMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
        item {
            Text("NexaHost · Version 0.1.0", color = NexaMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ResourcesScreen(onBack: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹  Dashboard") }
            Text("Resource Profiles", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Starting configurations for each server", color = NexaMuted, fontSize = 12.sp)
        }
        items(resourceProfiles) { profile -> ResourceProfileCard(profile) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Resource note", fontWeight = FontWeight.Bold)
                    Text("RAM values describe Java heap targets. The JVM and Android process need additional memory. CPU core values are hints for the JVM and do not enforce a hard device CPU quota.", color = NexaMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ResourceProfileCard(profile: ResourceProfile) {
    Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(17.dp)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(profile.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (profile.name == "Balanced") Text("DEFAULT", color = NexaGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Text(profile.description, color = NexaMuted, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                Text("Xms ${profile.minRamMb} MB", color = NexaBlue, fontSize = 11.sp)
                Text("Xmx ${profile.maxRamMb} MB", color = NexaBlue, fontSize = 11.sp)
                Text("${profile.cpuCores} core hint", color = NexaBlue, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun RuntimeManagerScreen(
    runtimes: List<JavaRuntime>,
    selectedRuntimeId: String?,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onSelect: (JavaRuntime) -> Unit,
    onRemove: (JavaRuntime) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NexaButton(tone = NexaButtonTone.SECONDARY, onClick = onBack, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    androidx.compose.material3.Icon(Icons.Default.ArrowBack, null)
                }
                Column {
                    Text("Java Runtime Manager", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Import and validate an Android-compatible runtime", color = NexaMuted, fontSize = 10.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("RUNTIME REQUIREMENTS", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text("Import a ZIP containing an Android-compatible Java runtime with a bin/java executable. NexaHost extracts it privately and runs java -version to test it.", color = NexaMuted, fontSize = 11.sp)
                    Text("A regular desktop Linux JDK is normally not compatible with Android. The runtime must match the device CPU ABI and Android's native environment.", color = NexaMuted, fontSize = 11.sp)
                    NexaButton(onClick = onImport, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.PRIMARY) {
                        androidx.compose.material3.Icon(Icons.Default.CloudUpload, null)
                        Spacer(Modifier.width(7.dp))
                        Text("Import Runtime ZIP")
                    }
                }
            }
        }
        if (runtimes.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.Icon(Icons.Default.Memory, null, tint = NexaBlueLight, modifier = Modifier.size(36.dp))
                        Text("No Java runtime installed", fontWeight = FontWeight.Bold)
                        Text("Import a runtime archive to enable server startup.", color = NexaMuted, fontSize = 11.sp)
                    }
                }
            }
        } else {
            item { Text("INSTALLED RUNTIMES", color = NexaBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
            items(runtimes, key = { it.id }) { runtime ->
                Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(NexaCardGradient), contentAlignment = Alignment.Center) {
                                Text("J", color = NexaBlueLight, fontWeight = FontWeight.Black, fontSize = 21.sp)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(runtime.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(runtime.versionText, color = NexaMuted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (selectedRuntimeId == runtime.id) androidx.compose.material3.Icon(Icons.Default.CheckCircle, null, tint = NexaGreen)
                        }
                        Text("${runtime.javaPath}", color = NexaMuted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NexaButton(onClick = { onSelect(runtime) }, modifier = Modifier.weight(1f), tone = if (selectedRuntimeId == runtime.id) NexaButtonTone.SUCCESS else NexaButtonTone.PRIMARY) {
                                Text(if (selectedRuntimeId == runtime.id) "Selected" else "Use this runtime", fontSize = 10.sp)
                            }
                            NexaButton(tone = NexaButtonTone.DANGER, onClick = { onRemove(runtime) }) { Text("Remove", fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
        item {
            Text("Runtime validation confirms that java -version can execute. It cannot guarantee that every server loader or Minecraft version is compatible.", color = NexaMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SettingsScreen(
    workspaceSelected: Boolean,
    onBack: () -> Unit,
    onChooseWorkspace: () -> Unit,
    onRuntimeManager: () -> Unit,
    onRuntimeInfo: () -> Unit,
    onHostDevices: () -> Unit,
    onCompatibility: () -> Unit,
    onBatterySettings: () -> Unit,
    onChildProcessHelp: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TextButton(onClick = onBack) { Text("‹  Dashboard") }
            Text("Environment", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Workspace and Java runtime settings", color = NexaMuted, fontSize = 12.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Workspace", fontWeight = FontWeight.Bold)
                    Text(if (workspaceSelected) "A workspace folder is connected." else "No workspace folder is connected.", color = NexaMuted, fontSize = 11.sp)
                    NexaButton(tone = NexaButtonTone.SECONDARY, onClick = onChooseWorkspace, modifier = Modifier.fillMaxWidth()) { Text("Change workspace folder") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Java Runtime", fontWeight = FontWeight.Bold)
                    Text("Import a runtime package built for Android and validate it before hosting.", color = NexaMuted, fontSize = 11.sp)
                    NexaButton(onClick = onRuntimeManager, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.PRIMARY) { Text("Open Runtime Manager") }
                    NexaButton(tone = NexaButtonTone.SECONDARY, onClick = onRuntimeInfo, modifier = Modifier.fillMaxWidth()) { Text("Runtime compatibility info") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Host Devices", fontWeight = FontWeight.Bold)
                    Text("Run servers on this device or on another device you connect over SSH.", color = NexaMuted, fontSize = 11.sp)
                    NexaButton(onClick = onHostDevices, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.PRIMARY) { Text("Manage host devices") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Android compatibility", fontWeight = FontWeight.Bold)
                    Text("Checks this device's Android version, whether the Java runtime can run here, and battery and background limits.", color = NexaMuted, fontSize = 11.sp)
                    NexaButton(onClick = onCompatibility, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.PRIMARY) { Text("Run compatibility check") }
                    NexaButton(onClick = onBatterySettings, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.SECONDARY) { Text("Battery optimization settings") }
                    NexaButton(onClick = onChildProcessHelp, modifier = Modifier.fillMaxWidth(), tone = NexaButtonTone.SECONDARY) { Text("Compatibility info (Android 12+)") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Appearance", fontWeight = FontWeight.Bold)
                    Text("Midnight black · electric blue · liquid glass navigation", color = NexaMuted, fontSize = 11.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = NexaSurface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("NexaHost", fontWeight = FontWeight.Bold)
                    Text("Version 0.1.0 · Liquid glass navigation", color = NexaMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ServerDetailsDialog(
    server: ServerConfig,
    processState: ServerProcessSnapshot?,
    isRunning: Boolean,
    onDismiss: () -> Unit,
    onStop: () -> Unit,
    onImportJar: () -> Unit,
    onDownloadArtifact: (ServerConfig) -> Unit,
    isDownloadingArtifact: Boolean,
    downloadProgress: ArtifactDownloadProgress?,
    hostTargets: List<HostTarget>,
    onHostChanged: (String) -> Unit,
    onOpenFileManager: () -> Unit,
    onOpenConsole: () -> Unit,
    onEulaChanged: (Boolean) -> Unit,
    onPinChanged: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexaSurfaceRaised,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ServerIcon(server.iconPath, Modifier.size(45.dp))
                Column {
                    Text(server.name, fontWeight = FontWeight.Bold)
                    Text(processState?.status ?: "STOPPED", color = if (isRunning) NexaGreen else if (processState?.status == "FAILED") NexaRed else NexaMuted, fontSize = 10.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                DetailLine("Minecraft", server.minecraftVersion)
                DetailLine("Loader", "${server.loader} ${server.loaderVersion}")
                DetailLine("Resource profile", server.resourceProfile)
                DetailLine("Java heap", "${server.minRamMb} MB – ${server.maxRamMb} MB")
                DetailLine("CPU hint", "${server.cpuCores} cores")
                DetailLine("Port", server.port.toString())
                DetailLine("Max players", server.maxPlayers.toString())
                val hostName = hostTargets.firstOrNull { it.id == server.hostTargetId }?.name
                    ?: if (server.hostTargetId == HostTarget.LOCAL_ID) HostTarget.LOCAL_NAME else "Removed host device"
                if (isRunning) {
                    DetailLine("Host device", hostName)
                } else {
                    DropdownField("Host device", hostName, listOf(HostTarget.LOCAL_NAME) + hostTargets.map { it.name }) { chosen ->
                        onHostChanged(hostTargets.firstOrNull { it.name == chosen }?.id ?: HostTarget.LOCAL_ID)
                    }
                    if (server.hostTargetId != HostTarget.LOCAL_ID) {
                        Text("World, plugin and config files live on the host device. File Manager shows only this device's local copy.", color = NexaMuted, fontSize = 10.sp)
                    }
                }
                OutlinedButton(
                    onClick = { onPinChanged(!server.isPinned) },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, NexaBorder)
                ) {
                    androidx.compose.material3.Icon(Icons.Default.PushPin, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (server.isPinned) "Remove from Home" else "Pin to Home")
                }
                DetailLine("Server JAR", if (server.serverJarPath != null) "Installed" else "Not installed")
                server.serverArtifactVersion?.let { DetailLine("Installed build", it) }
                server.serverArtifactSource?.let { DetailLine("Download source", it) }
                server.requiredJavaMajor?.let { DetailLine("Required Java", "Java $it+") }
                if (ServerArtifactManager.supportsAutomaticInstall(server.loader)) {
                    OutlinedButton(
                        onClick = { onDownloadArtifact(server) },
                        enabled = !isDownloadingArtifact && !isRunning,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, NexaBorder)
                    ) {
                        Text(if (server.serverJarPath == null) "Download Server Software" else "Update / Reinstall Server Software")
                    }
                } else {
                    Text(ServerArtifactManager.installHelp(server.loader), color = NexaMuted, fontSize = 10.sp)
                }
                if (isDownloadingArtifact) {
                    Text(downloadProgress?.stage ?: "Preparing server download…", color = NexaBlueLight, fontSize = 10.sp)
                    val fraction = downloadProgress?.fraction
                    if (fraction == null) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedButton(
                    onClick = onImportJar,
                    enabled = !isRunning && !isDownloadingArtifact,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, NexaBorder)
                ) { Text("Import server JAR manually") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = server.eulaAccepted, onCheckedChange = onEulaChanged)
                    Text("I have read and accepted the Minecraft EULA", fontSize = 10.sp)
                }
                Text("Server tools", color = NexaBlueLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = onOpenFileManager,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, NexaBorder)
                ) {
                    androidx.compose.material3.Icon(Icons.Default.Folder, null)
                    Spacer(Modifier.width(7.dp))
                    Text("Open File Manager")
                }
                OutlinedButton(
                    onClick = onOpenConsole,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, NexaBorder)
                ) {
                    androidx.compose.material3.Icon(Icons.Default.Terminal, null)
                    Spacer(Modifier.width(7.dp))
                    Text("Open Full Console")
                }
                Text(
                    "File Manager supports upload, text-file reading and editing, export, create, rename, and delete. Console provides live output, server commands, log copy/export, and stop controls.",
                    color = NexaMuted,
                    fontSize = 10.sp
                )
            }
        },
        confirmButton = { NexaTextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = {
            if (isRunning) NexaTextButton(onClick = onStop, tone = NexaButtonTone.DANGER) { Text("Stop server") }
        }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = NexaMuted, fontSize = 11.sp)
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
