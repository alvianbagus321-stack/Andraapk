package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AiPermissionMode
import com.example.model.ServerLogItem
import com.example.service.McpClientManager
import com.example.service.McpConnectionState
import com.example.service.ToolManager
import com.example.service.TunnelConfigStore
import com.example.service.TunnelManager
import com.example.service.TunnelMode
import com.example.service.VirtualComputerManager
import com.example.service.VmState
import com.example.BuildConfig
import com.example.ui.components.CeramicCircleButton
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidSegmentedControl
import com.example.ui.components.SaturnHero
import com.example.ui.components.SlateSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val CardBorder = BorderStroke(1.dp, JarvisBorder)
private val CardBorderSubtle = BorderStroke(1.dp, JarvisBorder.copy(alpha = 0.6f))
private val CardBorderTelemetry = BorderStroke(1.dp, JarvisBorder.copy(alpha = 0.85f))

private val LogTimeFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
}

@Composable
private fun rememberAppSwitchColors(): SwitchColors {
    val theme = LocalAndraTheme.current
    return SwitchDefaults.colors(
        checkedThumbColor = theme.accent,
        checkedTrackColor = theme.accent.copy(alpha = 0.34f),
        checkedBorderColor = theme.accent.copy(alpha = 0.55f),
        uncheckedThumbColor = SwitchThumbOff,
        uncheckedTrackColor = SwitchTrackOff,
        uncheckedBorderColor = JarvisBorder
    )
}

@Composable
private fun rememberResumeTick(): Int {
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return tick
}

@Composable
fun JarvisDashboardScreen(
    viewModel: JarvisViewModel,
    onRequestMediaProjection: () -> Unit,
    onNavigateToTab: (Int) -> Unit = {},
    onOpenThemeSettings: () -> Unit = {}
) {
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var openAiConfigOnFreeTab by remember { mutableStateOf(false) }
    var openAiConfigPresetId by remember { mutableStateOf<String?>(null) }
    var showMcpHelpDialog by remember { mutableStateOf(false) }
    var selectedLog by remember { mutableStateOf<ServerLogItem?>(null) }
    var selectedSection by remember { mutableIntStateOf(0) }

    val logs by viewModel.serverLogs.collectAsStateWithLifecycle()
    val isServerRunning by viewModel.isServerRunning.collectAsStateWithLifecycle()
    val reduceMotion = rememberReduceMotion()

    val onOpenAiConfig = remember {
        { freeTab: Boolean, presetId: String? ->
            openAiConfigOnFreeTab = freeTab
            openAiConfigPresetId = presetId
            showAiConfigDialog = true
        }
    }
    val onShowMcpHelp = remember { { showMcpHelpDialog = true } }
    val onSelectLog = remember { { item: ServerLogItem -> selectedLog = item } }
    val onClearLogs = remember(viewModel) { { viewModel.clearLogs() } }

    val sideTabs = remember {
        listOf(
            "01" to "Utama",
            "02" to "Suara",
            "03" to "Model",
            "04" to "Sistem"
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = GlassSpacing.FloatingNavClearance)
    ) {
        // Hero Centerpiece: Eyebrow + Andra Core + Left Vertical Side Tabs + Interactive Saturnus `< 360° >`
        item(key = "saturn_hero", contentType = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · BUILD ${BuildConfig.VERSION_CODE}",
                    color = JarvisTextTertiary,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Andra Core",
                    color = JarvisTextPrimary,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Vertical Side Tabs di tepi kiri dengan indikator putih spring-sliding
                    VerticalDashboardSideRail(
                        tabs = sideTabs,
                        selectedIndex = selectedSection,
                        onSelect = { selectedSection = it },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 2.dp)
                    )

                    // Planet Saturnus interaktif melayang di tengah
                    SaturnHero(
                        isOnline = isServerRunning,
                        size = 210.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(start = 34.dp)
                    )
                }
            }
        }

        // Konten Kartu Kaca Bawah yang berubah halus sesuai tab samping aktif
        item(key = "section_content", contentType = "section_cards") {
            AnimatedContent(
                targetState = selectedSection,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 16 }) togetherWith
                            fadeOut(tween(150))
                    }
                },
                label = "dashboard_section_switch"
            ) { section ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (section) {
                        0 -> {
                            DashboardFloatingWindowCard(viewModel = viewModel)
                            DashboardQuizAnalyzerCard(viewModel = viewModel)
                            DashboardVoiceAssistantCard(viewModel = viewModel)
                            DashboardAiEndpointCard(
                                viewModel = viewModel,
                                onOpenConfig = onOpenAiConfig
                            )
                        }
                        1 -> {
                            DashboardVoiceAssistantCard(viewModel = viewModel)
                            DashboardQuizAnalyzerCard(viewModel = viewModel)
                            DashboardFloatingWindowCard(viewModel = viewModel)
                        }
                        2 -> {
                            DashboardAiEndpointCard(
                                viewModel = viewModel,
                                onOpenConfig = onOpenAiConfig
                            )
                            DashboardTokenCard(viewModel = viewModel)
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToTab(3) },
                                cornerRadius = GlassRadius.Card
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Buka Asisten AI",
                                            color = JarvisTextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Mulai percakapan, proses berpikir, dan kontrol perangkat",
                                            color = JarvisTextSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = JarvisTextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        else -> {
                            DashboardThemeQuickCard(onOpenThemeSettings = onOpenThemeSettings)
                            DashboardVersionBanner()
                            DashboardCrashReportCard()
                            DashboardSystemServicesCard(
                                viewModel = viewModel,
                                onRequestMediaProjection = onRequestMediaProjection
                            )
                            DashboardTokenCard(viewModel = viewModel)
                            DashboardMcpCard(
                                viewModel = viewModel,
                                onShowHelp = onShowMcpHelp
                            )
                            DashboardTelemetrySection(viewModel = viewModel)
                            DashboardLogsHeader(
                                logCount = logs.size,
                                onClear = onClearLogs
                            )
                            if (logs.isEmpty()) {
                                DashboardEmptyLogsCard(viewModel = viewModel)
                            }
                        }
                    }
                }
            }
        }

        if (selectedSection == 3 && logs.isNotEmpty()) {
            items(
                items = logs,
                key = { it.id },
                contentType = { "log_row" }
            ) { logItem ->
                LogItemRow(logItem = logItem, onClick = { onSelectLog(logItem) })
            }
        }
    }

    selectedLog?.let { log ->
        DashboardLogDetailDialog(
            log = log,
            onDismiss = { selectedLog = null }
        )
    }

    if (showMcpHelpDialog) {
        DashboardMcpHelpDialog(onDismiss = { showMcpHelpDialog = false })
    }

    if (showAiConfigDialog) {
        DashboardAiConfigDialogHost(
            viewModel = viewModel,
            openOnFreeTab = openAiConfigOnFreeTab,
            presetId = openAiConfigPresetId,
            onDismiss = {
                openAiConfigPresetId = null
                showAiConfigDialog = false
            }
        )
    }
}

@Composable
private fun VerticalDashboardSideRail(
    tabs: List<Pair<String, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAndraTheme.current
    val reduceMotion = rememberReduceMotion()
    val rowHeight = 38.dp
    val indicatorOffset by animateDpAsState(
        targetValue = rowHeight * selectedIndex,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = 0.72f,
            stiffness = 380f
        ),
        label = "side_rail_indicator"
    )

    Box(modifier = modifier) {
        // Garis rel vertikal tipis
        Box(
            modifier = Modifier
                .width(1.5.dp)
                .height(rowHeight * tabs.size)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
        )
        // Indikator putih aktif yang meluncur spring
        Box(
            modifier = Modifier
                .offset(y = indicatorOffset + 6.dp)
                .width(2.5.dp)
                .height(rowHeight - 12.dp)
                .clip(CircleShape)
                .background(theme.accent)
        )
        Column(modifier = Modifier.padding(start = 10.dp)) {
            tabs.forEachIndexed { index, (num, label) ->
                val isSelected = index == selectedIndex
                Row(
                    modifier = Modifier
                        .height(rowHeight)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelect(index) }
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = num,
                        color = if (isSelected) theme.accent else JarvisTextTertiary,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                    Text(
                        text = label,
                        color = if (isSelected) JarvisTextPrimary else JarvisTextSecondary.copy(alpha = 0.65f),
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardThemeQuickCard(onOpenThemeSettings: () -> Unit) {
    val cfg by ThemeSettingsStore.config.collectAsStateWithLifecycle()
    val presetName = remember(cfg.presetId) {
        if (cfg.presetId == "custom") "Kustom" else AndraThemePresets.byId(cfg.presetId).name
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenThemeSettings),
        cornerRadius = GlassRadius.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardIconBox(icon = Icons.Default.Palette)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tema & Tampilan",
                    color = JarvisTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$presetName · Kaca ${(cfg.glassOpacity * 100).toInt()}% · Cahaya ${cfg.lightLevel.label}",
                    color = JarvisTextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SlateSecondaryButton(
                text = "Atur",
                onClick = onOpenThemeSettings,
                height = 34.dp
            )
        }
    }
}

@Composable
private fun DashboardWorkspaceHero(
    viewModel: JarvisViewModel,
    onRequestMediaProjection: () -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onOpenAiConfig: (freeTab: Boolean, presetId: String?) -> Unit
) {
    val context = LocalContext.current
    val isServerRunning by viewModel.isServerRunning.collectAsStateWithLifecycle()
    val port by viewModel.port.collectAsStateWithLifecycle()
    val isAccessConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
    val isMediaProjActive by viewModel.isMediaProjectionActive.collectAsStateWithLifecycle()
    val aiConfig by viewModel.aiConfig.collectAsStateWithLifecycle()
    val currentSession by viewModel.currentSession.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val tools by ToolManager.tools.collectAsStateWithLifecycle()
    val permissionMode by ToolManager.permissionMode.collectAsStateWithLifecycle()
    val mcpServers by McpClientManager.servers.collectAsStateWithLifecycle()
    val vmStatus by VirtualComputerManager.status.collectAsStateWithLifecycle()

    val aiKeyReady = aiConfig.apiKey.isNotBlank()
    val readyCount = (if (isServerRunning) 1 else 0) +
        (if (isAccessConnected) 1 else 0) +
        (if (isMediaProjActive) 1 else 0) +
        (if (aiKeyReady) 1 else 0)

    val enabledToolsCount = remember(tools) { tools.count { it.isEnabled } }
    val totalToolsCount = tools.size.coerceAtLeast(1)
    val toolsFraction = (enabledToolsCount.toFloat() / totalToolsCount.toFloat()).coerceIn(0.18f, 1f)
    val connectedMcpCount = remember(mcpServers) {
        mcpServers.count { it.state == McpConnectionState.CONNECTED }
    }
    val vmRunning = vmStatus.state == VmState.RUNNING

    val primaryAbi = remember {
        Build.SUPPORTED_ABIS.firstOrNull()?.uppercase(Locale.US) ?: "ARM64-V8A"
    }

    val permShortLabel = when (permissionMode) {
        AiPermissionMode.FULL_ACCESS -> "Full Access"
        AiPermissionMode.LOW_RISK -> "Safe Mode"
        AiPermissionMode.SANDBOXED -> "Sandboxed"
        AiPermissionMode.CUSTOM -> "Custom Guard"
    }

    val cyclePermissionMode = remember(context, permissionMode) {
        {
            val next = when (permissionMode) {
                AiPermissionMode.FULL_ACCESS -> AiPermissionMode.LOW_RISK
                AiPermissionMode.LOW_RISK -> AiPermissionMode.SANDBOXED
                AiPermissionMode.SANDBOXED -> AiPermissionMode.FULL_ACCESS
                AiPermissionMode.CUSTOM -> AiPermissionMode.FULL_ACCESS
            }
            ToolManager.setPermissionMode(next)
            val label = when (next) {
                AiPermissionMode.FULL_ACCESS -> "Akses Penuh"
                AiPermissionMode.LOW_RISK -> "Mode Aman (Terbatas)"
                AiPermissionMode.SANDBOXED -> "Mode Sandbox"
                AiPermissionMode.CUSTOM -> "Izin Kustom"
            }
            Toast.makeText(context, "Mode izin AI: $label", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Segmented Readiness Ring + 2 Stacked Floating Ceramic Status Pills
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp)
            ) {
                ReadinessDialRing(
                    readyCount = readyCount,
                    totalCount = 4
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pill 1: Bridge Online / Offline (tap untuk menyalakan / mematikan server)
                val bridgeInteraction = remember { MutableInteractionSource() }
                val bridgeScale by rememberPressScale(bridgeInteraction, pressedScale = 0.95f)
                Row(
                    modifier = Modifier
                        .pressScale(bridgeScale)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(999.dp),
                            ambientColor = GlassShadowSoft,
                            spotColor = GlassShadowSoft
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .specularGlass(
                            cornerRadius = 999.dp,
                            fillColor = JarvisSurfaceElevated,
                            active = isServerRunning
                        )
                        .clickable(
                            interactionSource = bridgeInteraction,
                            indication = null
                        ) { viewModel.toggleServer() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("hero_bridge_status_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isServerRunning) JarvisEmerald else JarvisCyan)
                    )
                    Text(
                        text = if (isServerRunning) "Bridge Online" else "Bridge Offline",
                        color = JarvisTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }

                // Pill 2: Port & CPU ABI
                Row(
                    modifier = Modifier
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(999.dp),
                            ambientColor = GlassShadowSoft,
                            spotColor = GlassShadowSoft
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .specularGlass(
                            cornerRadius = 999.dp,
                            fillColor = JarvisSurfaceElevated
                        )
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Port $port · $primaryAbi",
                        color = JarvisTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        // 2. Interactive Shield Button + Frosted Progress Pill Track
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CeramicCircleButton(
                icon = Icons.Filled.Shield,
                contentDescription = "Ubah mode izin AI",
                tint = JarvisCyan,
                onClick = cyclePermissionMode,
                size = 48.dp,
                iconSize = 20.dp
            )

            val trackInteraction = remember { MutableInteractionSource() }
            val trackScale by rememberPressScale(trackInteraction, pressedScale = 0.98f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .pressScale(trackScale)
                    .clip(CircleShape)
                    .background(SliderTrackBg)
                    .border(1.dp, JarvisBorder, CircleShape)
                    .clickable(
                        interactionSource = trackInteraction,
                        indication = null
                    ) { onNavigateToTab(4) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(toolsFraction)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(SliderFillStart, SliderFillEnd)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${enabledToolsCount}x",
                            color = JarvisTextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Active AI Tools · $permShortLabel",
                            color = JarvisTextPrimary.copy(alpha = 0.80f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Memory,
                        contentDescription = null,
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // 3. Asymmetric 2-Column Ceramic Bento Grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Kiri: Kartu Primary Workspace (tinggi penuh)
            val workspaceInteraction = remember { MutableInteractionSource() }
            val workspaceScale by rememberPressScale(workspaceInteraction, pressedScale = 0.98f)
            GlassCard(
                modifier = Modifier
                    .weight(1.12f)
                    .fillMaxHeight()
                    .pressScale(workspaceScale)
                    .clickable(
                        interactionSource = workspaceInteraction,
                        indication = null
                    ) { onNavigateToTab(3) },
                containerColor = JarvisSurfaceElevated,
                cornerRadius = GlassRadius.Card
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(IconBadgeSoftBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = JarvisCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (aiKeyReady) JarvisEmerald else JarvisTextSecondary)
                            )
                            Text(
                                text = if (aiKeyReady) "Online" else "Local",
                                color = JarvisTextSecondary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "PRIMARY WORKSPACE",
                            color = JarvisTextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.9.sp,
                            maxLines = 1
                        )
                        Text(
                            text = currentSession?.title?.ifBlank { "Andra Session" } ?: "Andra Session",
                            color = JarvisTextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = aiConfig.modelName.ifBlank { aiConfig.providerLabel },
                            color = JarvisTextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Chat & Plan · ${chatMessages.size} msg",
                            color = JarvisCyan,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(JarvisCyan),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Buka AI Chat",
                                tint = JarvisOnPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }

            // Kanan: 2 Kartu Statistik Keramik Bertumpuk
            Column(
                modifier = Modifier
                    .weight(0.88f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoStatCard(
                    icon = Icons.Filled.Build,
                    count = tools.size.toString(),
                    title = "AI Tools",
                    subtitle = "$enabledToolsCount tools ready",
                    onClick = { onNavigateToTab(4) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                BentoStatCard(
                    icon = Icons.Filled.VerifiedUser,
                    count = connectedMcpCount.toString(),
                    title = "MCP & Guards",
                    subtitle = permShortLabel,
                    onClick = { onNavigateToTab(1) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        // 4. Clean Flat Grouped List: System Runtimes (hairline dividers, tanpa kotak berat)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            Text(
                text = "System Runtimes",
                color = JarvisTextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.2).sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Ketuk runtime untuk mengaktifkan atau memeriksa status layanan",
                color = JarvisTextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            RuntimeFlatRow(
                icon = Icons.Filled.Terminal,
                title = "Local HTTP Loopback Bridge",
                subtitle = "HTTP · 127.0.0.1:$port · Ketuk untuk ${if (isServerRunning) "hentikan" else "nyalakan"} bridge.",
                online = isServerRunning,
                onClick = { viewModel.toggleServer() }
            )
            HorizontalDivider(color = GlassDivider, thickness = 0.8.dp)

            RuntimeFlatRow(
                icon = Icons.Filled.TouchApp,
                title = "Accessibility Gesture Engine",
                subtitle = "UI Tree · ${if (isAccessConnected) "Terhubung & siap kendali layar penuh." else "Ketuk untuk aktifkan di Pengaturan Aksesibilitas."}",
                online = isAccessConnected,
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            )
            HorizontalDivider(color = GlassDivider, thickness = 0.8.dp)

            RuntimeFlatRow(
                icon = Icons.Filled.ScreenshotMonitor,
                title = "Screen Capture & Vision",
                subtitle = "Vision · ${if (isMediaProjActive) "MediaProjection aktif untuk analisis layar real-time." else "Ketuk untuk izin tangkapan layar AI."}",
                online = isMediaProjActive,
                onClick = onRequestMediaProjection
            )
            HorizontalDivider(color = GlassDivider, thickness = 0.8.dp)

            RuntimeFlatRow(
                icon = Icons.Filled.Computer,
                title = "Linux VM (${vmStatus.distro.displayName})",
                subtitle = "Sandbox · noVNC :${vmStatus.novncPort} · Ketuk untuk buka ruang Komputer Virtual.",
                online = vmRunning,
                onClick = { onNavigateToTab(1) }
            )
            HorizontalDivider(color = GlassDivider, thickness = 0.8.dp)

            RuntimeFlatRow(
                icon = Icons.Filled.Hub,
                title = "MCP & AI Endpoint (${aiConfig.providerLabel})",
                subtitle = "API · ${aiConfig.modelName.ifBlank { "Belum diatur" }} · $connectedMcpCount/${mcpServers.size} MCP aktif.",
                online = aiKeyReady || connectedMcpCount > 0,
                onClick = { onOpenAiConfig(false, null) }
            )
            HorizontalDivider(color = GlassDivider, thickness = 0.8.dp)

            RuntimeFlatRow(
                icon = Icons.Filled.Code,
                title = "Termux Loopback Shell",
                subtitle = "CLI · Buka panel integrasi Termux & manajemen skrip lokal.",
                online = isServerRunning,
                onClick = { onNavigateToTab(2) }
            )
        }
    }
}

@Composable
private fun ReadinessDialRing(
    readyCount: Int,
    totalCount: Int
) {
    val activeSegments = ((readyCount.toFloat() / totalCount.coerceAtLeast(1).toFloat()) * 8f)
        .toInt()
        .coerceIn(0, 8)

    Box(
        modifier = Modifier
            .size(174.dp)
            .shadow(
                elevation = 10.dp,
                shape = CircleShape,
                ambientColor = GlassShadowSoft,
                spotColor = GlassShadowSoft
            )
            .clip(CircleShape)
            .background(DialHaloFill),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerTickRadius = size.minDimension * 0.435f
            val arcRadius = size.minDimension * 0.365f
            val innerRecessRadius = size.minDimension * 0.275f

            // 1. 24 titik halus di lingkar luar dial
            val tickCount = 24
            val tickDotRadius = 1.6.dp.toPx()
            for (i in 0 until tickCount) {
                val angleRad = (i * (360.0 / tickCount) - 90.0) * PI / 180.0
                val x = center.x + (outerTickRadius * cos(angleRad)).toFloat()
                val y = center.y + (outerTickRadius * sin(angleRad)).toFloat()
                drawCircle(
                    color = DialTickDot,
                    radius = tickDotRadius,
                    center = Offset(x, y)
                )
            }

            // 2. 8 segmen busur kesiapan sistem (hijau zamrud aktif / abu lembut tidak aktif)
            val segmentCount = 8
            val gapDeg = 11f
            val sweepDeg = (360f / segmentCount) - gapDeg
            val strokePx = 3.2.dp.toPx()
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            for (i in 0 until segmentCount) {
                val startAngle = -90f + i * (360f / segmentCount) + gapDeg / 2f
                val isLit = if (readyCount == 0) false else i < activeSegments
                drawArc(
                    color = if (isLit) JarvisEmerald else DialTrackBg,
                    startAngle = startAngle,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // 3. Lingkaran dalam cekung lembut (soft recessed ceramic dial)
            drawCircle(
                color = DialInnerRecess,
                radius = innerRecessRadius,
                center = center
            )

            // 4. 4 titik kompas diagonal di tepi lingkaran dalam
            val compassDotRadius = 2.dp.toPx()
            val compassAngles = floatArrayOf(45f, 135f, 225f, 315f)
            for (deg in compassAngles) {
                val rad = deg * PI / 180.0
                val x = center.x + (innerRecessRadius * cos(rad)).toFloat()
                val y = center.y + (innerRecessRadius * sin(rad)).toFloat()
                drawCircle(
                    color = JarvisTextTertiary,
                    radius = compassDotRadius,
                    center = Offset(x, y)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$readyCount/$totalCount",
                color = JarvisTextPrimary,
                fontSize = 31.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-0.6).sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "SYSTEMS READY",
                color = JarvisTextSecondary,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp
            )
        }
    }
}

@Composable
private fun BentoStatCard(
    icon: ImageVector,
    count: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interaction, pressedScale = 0.96f)
    GlassCard(
        modifier = modifier
            .pressScale(scale)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        containerColor = JarvisSurfaceElevated,
        cornerRadius = GlassRadius.Card
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = JarvisTextPrimary.copy(alpha = 0.82f),
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = count,
                    color = JarvisTextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Column {
                Text(
                    text = title,
                    color = JarvisTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = JarvisTextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RuntimeFlatRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    online: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = JarvisTextPrimary.copy(alpha = 0.78f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = JarvisTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = JarvisTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (online) JarvisEmerald else JarvisTextSecondary.copy(alpha = 0.7f))
            )
            Text(
                text = if (online) "Online" else "Offline",
                color = if (online) JarvisEmerald else JarvisTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DashboardFloatingWindowCard(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val voiceOverlayOn by viewModel.voiceOverlayEnabled.collectAsStateWithLifecycle()
    val taskOverlayOn by viewModel.taskOverlayEnabled.collectAsStateWithLifecycle()
    val appSwitchColors = rememberAppSwitchColors()
    val resumeTick = rememberResumeTick()

    val storageState by produceState(initialValue = false to "/sdcard/JARVIS", resumeTick) {
        value = withContext(Dispatchers.IO) {
            if (resumeTick > 0) com.example.data.PersistentStore.invalidateCache()
            val active = com.example.data.PersistentStore.isExternalActive()
            val path = if (active) com.example.data.PersistentStore.externalPath() else "/sdcard/JARVIS"
            active to path
        }
    }
    val (storageOk, storagePath) = storageState

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("floating_window_card"),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder,
        shape = RoundedCornerShape(GlassRadius.Card)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DashboardIconBox(icon = Icons.Filled.WebAsset)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Jendela Mengambang", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                    Text("Atur visibilitas panel melayang di atas aplikasi lain", style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = JarvisBorder)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Indikator Suara", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = JarvisTextPrimary)
                    Text("Kapsul ringkas dan panel dengar yang dapat digeser", style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = voiceOverlayOn,
                    onCheckedChange = { viewModel.setVoiceOverlayEnabled(it) },
                    colors = appSwitchColors
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Panel Tugas & Balasan", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = JarvisTextPrimary)
                    Text("Menampilkan progres eksekusi dan jawaban AI", style = MaterialTheme.typography.bodySmall, color = JarvisTextSecondary)
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = taskOverlayOn,
                    onCheckedChange = { viewModel.setTaskOverlayEnabled(it) },
                    colors = appSwitchColors
                )
            }
            HorizontalDivider(thickness = 1.dp, color = JarvisBorder)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (storageOk) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (storageOk) JarvisEmerald else JarvisAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (storageOk)
                        "Riwayat dan memori tersimpan permanen di $storagePath"
                    else
                        "Aktifkan akses penyimpanan agar riwayat chat tetap aman saat pembaruan aplikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (!storageOk) {
                    TextButton(onClick = {
                        com.example.service.AdbShizukuManager.requestAllFilesAccess(context)
                    }) { Text("Izinkan", color = JarvisCyan, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun DashboardVersionBanner() {
    val context = LocalContext.current
    val versionInfo by produceState(initialValue = "v…", context) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode
                else @Suppress("DEPRECATION") pi.versionCode.toLong()
                "v${pi.versionName} · build $code"
            }.getOrDefault("versi tidak terbaca")
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = JarvisSurface,
        border = CardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Versi Aplikasi",
                color = JarvisTextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = versionInfo,
                color = JarvisTextPrimary,
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DashboardCrashReportCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var crashSummary by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        crashSummary = withContext(Dispatchers.IO) {
            com.example.data.CrashReporter.lastCrashSummary()
        }
    }

    val summary = crashSummary ?: return
    var copied by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable {
                scope.launch {
                    val full = withContext(Dispatchers.IO) { com.example.data.CrashReporter.fullLog() }
                    copyToClipboard(context, "jarvis_crash", full)
                    copied = true
                }
            },
        colors = CardDefaults.cardColors(containerColor = JarvisRed.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = JarvisRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Ada laporan crash — TAP UNTUK SALIN",
                    style = MaterialTheme.typography.labelLarge,
                    color = JarvisRed,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "×",
                    color = JarvisTextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            scope.launch(Dispatchers.IO) {
                                com.example.data.CrashReporter.clear()
                            }
                            crashSummary = null
                        }
                        .padding(horizontal = 6.dp)
                )
            }
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (copied) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "✓ Log penuh tersalin — paste ke chat developer",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisEmerald
                )
            }
        }
    }
}

@Composable
private fun DashboardQuizAnalyzerCard(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val quizOn by viewModel.quizOverlayEnabled.collectAsState()
    val appSwitchColors = rememberAppSwitchColors()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_analyzer_card"),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DashboardIconBox(icon = Icons.Filled.Bolt)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Quiz Analyzer", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
                Text(
                    "Pindai dan analisis soal di layar dengan tangkapan layar serta OCR",
                    style = MaterialTheme.typography.bodySmall,
                    color = JarvisTextSecondary
                )
            }
            Spacer(Modifier.width(10.dp))
            Switch(
                checked = quizOn,
                colors = appSwitchColors,
                onCheckedChange = {
                    val ok = viewModel.toggleQuizOverlay(context)
                    if (!ok) {
                        Toast.makeText(context, "Izin 'Tampil di atas aplikasi lain' dibutuhkan", Toast.LENGTH_LONG).show()
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    } else {
                        Toast.makeText(
                            context,
                            if (quizOn) "Quiz Analyzer dinonaktifkan" else "Quiz Analyzer aktif",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }
    }
}

@Composable
private fun DashboardVoiceAssistantCard(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val isHotwordEnabled by viewModel.isHotwordEnabled.collectAsState()
    val appSwitchColors = rememberAppSwitchColors()
    val resumeTick = rememberResumeTick()

    val canDrawOverlay by produceState(initialValue = true, context, resumeTick) {
        value = withContext(Dispatchers.IO) {
            JarvisOverlayManager.canDrawOverlay(context)
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setHotwordEnabled(context, true)
            Toast.makeText(context, "Asisten suara aktif di latar belakang!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Izin mikrofon dibutuhkan untuk asisten suara", Toast.LENGTH_LONG).show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("background_voice_assistant_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    DashboardIconBox(
                        icon = Icons.Default.RecordVoiceOver,
                        active = isHotwordEnabled
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Asisten Suara",
                                style = MaterialTheme.typography.titleMedium,
                                color = JarvisTextPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (isHotwordEnabled) "Aktif" else "Mati",
                                active = isHotwordEnabled
                            )
                        }
                        Text(
                            text = "Deteksi kata aktivasi di latar belakang",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = isHotwordEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            val hasAudio = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasAudio) {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                viewModel.setHotwordEnabled(context, true)
                                Toast.makeText(context, "Asisten suara aktif di latar belakang", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            viewModel.setHotwordEnabled(context, false)
                            Toast.makeText(context, "Asisten suara dinonaktifkan", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = appSwitchColors
                )
            }

            HorizontalDivider(color = JarvisBorder)

            Text(
                text = if (isHotwordEnabled)
                    "Asisten mendengarkan kata aktivasi 'Jarvis [perintah]' di latar belakang tanpa perlu membuka aplikasi. Setiap respon dan tool otomatis ditampilkan melalui HUD melayang."
                else
                    "Aktifkan sakelar di atas agar aplikasi mendeteksi kata aktivasi saat berjalan di latar belakang, seperti asisten bawaan perangkat.",
                color = JarvisTextPrimary.copy(alpha = 0.85f),
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )

            if (!canDrawOverlay) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisAmber.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, JarvisAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Izin Tampilkan di Atas Aplikasi Lain",
                                color = JarvisAmber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Diperlukan agar HUD asisten dapat muncul saat Anda membuka aplikasi lain.",
                                color = JarvisTextSecondary,
                                fontSize = 10.sp
                            )
                        }
                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = JarvisAmber, contentColor = Color.Black),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("Beri Izin", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (isHotwordEnabled) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = JarvisEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = JarvisEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "HUD melayang (overlay) siap & aktif di layar",
                            color = JarvisEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!isHotwordEnabled) {
                            viewModel.setHotwordEnabled(context, true)
                        }
                        viewModel.testTriggerHotword()
                        Toast.makeText(context, "Mendengarkan — ucapkan perintah Anda", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .weight(1.15f)
                        .height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisTextPrimary),
                    border = BorderStroke(1.dp, JarvisBorderStrong),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uji Suara", fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }

                OutlinedButton(
                    onClick = {
                        try {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Buka Pengaturan Baterai untuk mengizinkan operasi latar belakang", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisTextSecondary),
                    border = CardBorder,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Optimasi Baterai", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DashboardAiEndpointCard(
    viewModel: JarvisViewModel,
    onOpenConfig: (freeTab: Boolean, presetId: String?) -> Unit
) {
    val context = LocalContext.current
    val aiConfig by viewModel.aiConfig.collectAsState()
    val quotaRevision by com.example.data.FreeQuotaManager.revision.collectAsState()
    val orHighTier by com.example.data.FreeQuotaManager.openRouterHighTier.collectAsState()
    val enforceLimit by com.example.data.FreeQuotaManager.enforceLocalLimit.collectAsState()

    var quotaTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val activeFreeQuota = remember(aiConfig.baseUrl, aiConfig.modelName, quotaRevision, orHighTier, enforceLimit, quotaTickMs) {
        com.example.data.FreeQuotaManager.getStatus(aiConfig.baseUrl, aiConfig.modelName, quotaTickMs)
    }

    // Hanya jalankan ticker 1 detik saat benar-benar dalam masa jeda/cooldown.
    LaunchedEffect(aiConfig.baseUrl, aiConfig.modelName, activeFreeQuota?.isBlocked) {
        if (activeFreeQuota?.isBlocked == true) {
            while (true) {
                kotlinx.coroutines.delay(1_000L)
                quotaTickMs = System.currentTimeMillis()
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_endpoint_config_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    DashboardIconBox(icon = Icons.Default.Tune)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Model & Endpoint",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary
                        )
                        Text(
                            text = aiConfig.providerLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { onOpenConfig(false, null) },
                    modifier = Modifier.height(34.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisTextPrimary),
                    border = BorderStroke(1.dp, JarvisBorderStrong),
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = JarvisTextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Atur API", fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = JarvisSurfaceVariant,
                border = CardBorder,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Model", color = JarvisTextSecondary, fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = aiConfig.modelName,
                            color = JarvisTextPrimary,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Endpoint", color = JarvisTextSecondary, fontSize = 11.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = aiConfig.baseUrl.removePrefix("https://").removePrefix("http://"),
                            color = JarvisTextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    activeFreeQuota?.let { fq ->
                        val qColor = when {
                            fq.isBlocked -> JarvisRed
                            fq.periodRemainingFraction <= 0.2f -> JarvisAmber
                            else -> JarvisEmerald
                        }
                        HorizontalDivider(color = JarvisBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (fq.isBlocked) {
                                    "Jeda kuota · reset ${com.example.data.FreeQuotaManager.formatCountdown(fq.activeWaitMs)}"
                                } else {
                                    "Kuota ${fq.periodRemaining}/${fq.periodLimit} req"
                                },
                                color = qColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (fq.periodResetInMs > 0L) {
                                    "Reset ${com.example.data.FreeQuotaManager.formatCountdown(fq.periodResetInMs)}"
                                } else {
                                    "${fq.minuteRemaining}/${fq.minuteLimit} /mnt"
                                },
                                color = JarvisTextSecondary,
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(JarvisBackground)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fq.periodRemainingFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(qColor)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenConfig(true, null) },
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("dashboard_free_models_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisTextPrimary),
                    border = BorderStroke(1.dp, JarvisBorderStrong),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Text("Model Gratis", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }

                Button(
                    onClick = {
                        onOpenConfig(true, "inception_mercury_3")
                        openFreeApiPortalUrl(context, com.example.data.AiConfigManager.INCEPTION_LABS_LOGIN_URL)
                    },
                    modifier = Modifier
                        .weight(1.15f)
                        .height(36.dp)
                        .testTag("dashboard_inception_token_button"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisCyan,
                        contentColor = JarvisOnPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Klaim Token AI", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DashboardSystemServicesCard(
    viewModel: JarvisViewModel,
    onRequestMediaProjection: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeTick()

    val isAccessConnected by viewModel.isAccessibilityConnected.collectAsState()
    val isMediaProjActive by viewModel.isMediaProjectionActive.collectAsState()
    val isServerRunning by viewModel.isServerRunning.collectAsState()
    val port by viewModel.port.collectAsState()

    var isStorageGranted by remember { mutableStateOf(false) }
    val shizukuSnap by com.example.service.AdbShizukuManager.shizukuState.collectAsStateWithLifecycle()
    var showShizukuDiag by remember { mutableStateOf(false) }
    var shizukuActionHint by remember { mutableStateOf<String?>(null) }

    // Jalankan IPC & pengecekan PackageManager/Shizuku di background thread (Dispatchers.IO)
    LaunchedEffect(resumeTick) {
        isStorageGranted = withContext(Dispatchers.IO) {
            com.example.service.AdbShizukuManager.initShizukuListeners(context)
            com.example.service.AdbShizukuManager.isManageStorageGranted()
        }
    }
    val isShizukuInstalled = shizukuSnap.installed
    val shizukuStatus = shizukuActionHint ?: shizukuSnap.summary

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("status_overview_card"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Layanan Sistem",
                    style = MaterialTheme.typography.titleMedium,
                    color = JarvisTextPrimary
                )
                StatusPill(
                    text = if (isServerRunning) "Berjalan" else "Siaga",
                    active = isServerRunning
                )
            }

            HorizontalDivider(color = JarvisBorder)

            ServiceRow(
                title = "Accessibility Service",
                subtitle = if (isAccessConnected) "Active • Window hierarchy & gesture engine" else "Disconnected • Tap to enable in Settings",
                isActive = isAccessConnected,
                actionLabel = if (isAccessConnected) "Ready" else "Enable",
                onAction = {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    context.startActivity(intent)
                }
            )

            ServiceRow(
                title = "Local HTTP Loopback",
                subtitle = "127.0.0.1:$port (Strictly localhost loopback)",
                isActive = isServerRunning,
                actionLabel = if (isServerRunning) "Stop" else "Start",
                onAction = { viewModel.toggleServer() }
            )

            ServiceRow(
                title = "Screen Share / Capture",
                subtitle = if (isMediaProjActive) "Sesi screen share aktif • Siap untuk visi AI & tangkapan layar"
                else if (isAccessConnected) "Klik Aktifkan (atau otomatis fallback ke Aksesibilitas)"
                else "Izin tangkapan layar untuk inspeksi visual & AI",
                isActive = isMediaProjActive,
                actionLabel = if (isMediaProjActive) "Stop" else "Aktifkan",
                onAction = {
                    if (isMediaProjActive) {
                        com.example.service.JarvisCompanionService.stopMediaProjection(context)
                        Toast.makeText(context, "Screen Share dinonaktifkan", Toast.LENGTH_SHORT).show()
                    } else {
                        onRequestMediaProjection()
                    }
                }
            )

            ServiceRow(
                title = "Storage & File Access",
                subtitle = if (isStorageGranted) "All files access granted" else "Full filesystem access required for Termux & scripts",
                isActive = isStorageGranted,
                actionLabel = if (isStorageGranted) "Granted" else "Grant",
                onAction = {
                    com.example.service.AdbShizukuManager.requestAllFilesAccess(context)
                }
            )

            ServiceRow(
                title = "Shizuku ADB Connector",
                subtitle = if (isShizukuInstalled) shizukuStatus else "Shizuku belum terpasang (tap untuk buka/instal)",
                isActive = shizukuSnap.binderAlive && shizukuSnap.permissionGranted,
                actionLabel = when {
                    !isShizukuInstalled -> "Install"
                    shizukuSnap.binderAlive && shizukuSnap.permissionGranted -> "Cek ulang"
                    else -> "Sambungkan"
                },
                onAction = {
                    if (!isShizukuInstalled) {
                        com.example.service.AdbShizukuManager.openShizukuManager(context)
                    } else {
                        shizukuActionHint = "Menghubungkan ke Shizuku…"
                        scope.launch {
                            val (_, msg) = withContext(Dispatchers.IO) {
                                com.example.service.AdbShizukuManager.requestPermissionWithStatus(context)
                            }
                            shizukuActionHint = msg
                        }
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { showShizukuDiag = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Diagnostik Shizuku", fontSize = 11.sp, color = JarvisCyan, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (showShizukuDiag) {
        val diagText by produceState(initialValue = "Membaca diagnostik Shizuku…", showShizukuDiag) {
            value = withContext(Dispatchers.IO) {
                com.example.service.AdbShizukuManager.getDiagnosticDetails(context)
            }
        }
        AlertDialog(
            onDismissRequest = { showShizukuDiag = false },
            containerColor = JarvisSurface,
            shape = RoundedCornerShape(GlassRadius.Card),
            title = {
                Text("Diagnostik Shizuku", style = MaterialTheme.typography.titleMedium, color = JarvisTextPrimary)
            },
            text = {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = GlassCodeCanvas,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = diagText,
                        color = GlassCodeText,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showShizukuDiag = false }) {
                    Text("Tutup", color = JarvisCyan, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun DashboardTokenCard(viewModel: JarvisViewModel) {
    val context = LocalContext.current
    val token by viewModel.token.collectAsState()
    val port by viewModel.port.collectAsState()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("token_credentials_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "KREDENSIAL LOKAL (X-Local-Token)",
                    color = JarvisTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                IconButton(
                    onClick = {
                        val newToken = viewModel.regenerateToken()
                        Toast.makeText(context, "New token generated: $newToken", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Regenerate Token", tint = JarvisCyan)
                }
            }

            Text(
                text = "Komunikasi Termux ↔ Android diamankan dengan token ini. API key HANYA disimpan di Termux (config.py/env var), tidak pernah di APK.",
                color = JarvisTextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(JarvisSurfaceVariant)
                    .border(1.dp, JarvisBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("ACTIVE TOKEN", color = JarvisTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    Text(token, color = JarvisCyan, fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        copyToClipboard(context, "X-Local-Token", token)
                        Toast.makeText(context, "Token copied!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan.copy(alpha = 0.2f), contentColor = JarvisCyan),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Token", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(JarvisSurfaceVariant)
                    .border(1.dp, JarvisBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("LOCAL ENDPOINT", color = JarvisTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    Text("http://127.0.0.1:$port", color = JarvisTextPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                Button(
                    onClick = {
                        copyToClipboard(context, "Endpoint", "http://127.0.0.1:$port")
                        Toast.makeText(context, "Endpoint copied!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisBorder, contentColor = JarvisTextPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text("Copy", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DashboardMcpCard(
    viewModel: JarvisViewModel,
    onShowHelp: () -> Unit
) {
    val context = LocalContext.current
    val isServerRunning by viewModel.isServerRunning.collectAsState()
    val port by viewModel.port.collectAsState()
    val token by viewModel.token.collectAsState()
    val networkExposed by viewModel.networkExposed.collectAsState()
    val tunnelUrl by TunnelManager.tunnelUrl.collectAsState()
    val tunnelStatus by TunnelManager.tunnelStatus.collectAsState()
    val isTunnelStarting by TunnelManager.isTunnelStarting.collectAsState()
    val tunnelConfig by TunnelConfigStore.config.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        TunnelConfigStore.init(context)
    }

    var permanentUrlInput by remember(tunnelConfig.permanentTunnelUrl) {
        mutableStateOf(tunnelConfig.permanentTunnelUrl)
    }
    var syncSecretInput by remember(tunnelConfig.permanentSyncSecret) {
        mutableStateOf(tunnelConfig.permanentSyncSecret)
    }
    var autoSyncEnabled by remember(tunnelConfig.autoSyncToProxy) {
        mutableStateOf(tunnelConfig.autoSyncToProxy)
    }
    var secretVisible by remember { mutableStateOf(false) }
    var showVercelGuide by remember { mutableStateOf(false) }

    val deviceIp by produceState<String?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            TunnelManager.getDeviceIpAddress()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mcp_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = GlassSurfaceTint),
        border = CardBorder
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    DashboardIconBox(icon = Icons.Default.Extension)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Integrasi MCP Eksternal",
                            style = MaterialTheme.typography.titleMedium,
                            color = JarvisTextPrimary
                        )
                        Text(
                            text = "Hubungkan Claude, ChatGPT, atau Cursor ke perangkat ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(
                    text = if (isServerRunning) "Siap" else "Mati",
                    active = isServerRunning
                )
                IconButton(
                    onClick = onShowHelp,
                    modifier = Modifier.size(30.dp).testTag("mcp_help_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = "Panduan koneksi MCP",
                        tint = JarvisTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = JarvisBorder)

            Text(
                text = "Koneksi Lokal & Jaringan WiFi",
                color = JarvisTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Untuk AI/agent di HP ini atau perangkat lain di WiFi yang sama.",
                color = JarvisTextSecondary,
                fontSize = 10.sp
            )

            EndpointRow(
                label = "Endpoint (HP ini)",
                url = "http://127.0.0.1:$port/mcp",
                onCopy = {
                    copyToClipboard(context, "MCP Endpoint", "http://127.0.0.1:$port/mcp")
                    Toast.makeText(context, "Endpoint MCP dicopy!", Toast.LENGTH_SHORT).show()
                }
            )

            if (deviceIp != null) {
                EndpointRow(
                    label = "Endpoint (LAN / WiFi sama)",
                    url = "http://$deviceIp:$port/mcp",
                    onCopy = {
                        copyToClipboard(context, "MCP Endpoint LAN", "http://$deviceIp:$port/mcp")
                        Toast.makeText(context, "Endpoint LAN dicopy!", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            val mcpConfigJson = remember(port, token) {
                """
                    {
                      "mcpServers": {
                        "andra-control": {
                          "url": "http://127.0.0.1:$port/mcp",
                          "headers": { "X-Local-Token": "$token" }
                        }
                      }
                    }
                """.trimIndent()
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        copyToClipboard(context, "MCP Config", mcpConfigJson)
                        Toast.makeText(context, "Config MCP dicopy — paste ke client AI kamu", Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = AuroraViolet.copy(alpha = 0.18f), contentColor = AuroraViolet),
                    border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Salin Config MCP", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = {
                        copyToClipboard(
                            context,
                            "Panduan MCP",
                            "MODE A (Lokal): URL http://127.0.0.1:$port/mcp + header X-Local-Token: $token\n" +
                                "MODE B (LAN): aktifkan Akses Jaringan, pakai URL http://$deviceIp:$port/mcp\n" +
                                "MODE C (ChatGPT/Claude cloud): jalankan Tunnel (Metode 2) di kartu ini, daftarkan URL tunnel + /mcp sebagai connector di pengaturan AI, lalu tekan IZINKAN di halaman OAuth."
                        )
                        Toast.makeText(context, "Panduan koneksi dicopy!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisTextSecondary),
                    border = CardBorder,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Panduan", fontSize = 11.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Akses dari Jaringan (0.0.0.0)",
                        color = JarvisTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (networkExposed)
                            "Server dapat dijangkau LAN / tunnel — MATIKAN bila tidak dipakai (aman = 127.0.0.1 saja)"
                        else
                            "Aman: hanya aplikasi di HP ini (127.0.0.1) yang bisa mengakses",
                        color = JarvisTextSecondary,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
                Switch(
                    checked = networkExposed,
                    onCheckedChange = { enable ->
                        viewModel.setNetworkExposed(enable)
                        Toast.makeText(
                            context,
                            if (enable) "Server dibuka ke jaringan (restart otomatis)" else "Server kembali lokal-only (aman)",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = JarvisBackground,
                        checkedTrackColor = JarvisAmber,
                        uncheckedThumbColor = JarvisTextSecondary,
                        uncheckedTrackColor = JarvisSurfaceHighlight
                    )
                )
            }

            HorizontalDivider(color = JarvisBorder.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "METODE 2 — TUNNEL HTTPS",
                    color = AuroraViolet,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                val badgeText = when {
                    isTunnelStarting -> "Menjalankan..."
                    tunnelConfig.mode == TunnelMode.PERMANENT_PROXY && tunnelConfig.lastSyncStatus == "syncing" -> "Menyinkronkan..."
                    tunnelConfig.mode == TunnelMode.PERMANENT_PROXY && tunnelConfig.lastSyncStatus == "synced" -> "Aktif (OAuth Ready)"
                    tunnelConfig.mode == TunnelMode.PERMANENT_PROXY && tunnelConfig.lastSyncStatus == "error" -> "Error Sync"
                    tunnelUrl != null -> "Aktif"
                    else -> "Idle"
                }
                val badgeColor = when {
                    tunnelConfig.mode == TunnelMode.PERMANENT_PROXY && tunnelConfig.lastSyncStatus == "error" -> JarvisRed
                    tunnelConfig.lastSyncStatus == "synced" || (tunnelConfig.mode == TunnelMode.CLOUDFLARE_QUICK && tunnelUrl != null) -> JarvisEmerald
                    isTunnelStarting || tunnelConfig.lastSyncStatus == "syncing" -> JarvisAmber
                    else -> JarvisTextSecondary
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badgeText,
                        color = badgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Segmented Control (sliding glass pill): Cloudflare (Quick) vs Permanent URL (OAuth)
            LiquidSegmentedControl(
                options = listOf("Cloudflare (Quick)", "Permanent (OAuth)"),
                selectedIndex = if (tunnelConfig.mode == TunnelMode.CLOUDFLARE_QUICK) 0 else 1,
                onSelect = { idx ->
                    val mode = if (idx == 0) TunnelMode.CLOUDFLARE_QUICK else TunnelMode.PERMANENT_PROXY
                    TunnelConfigStore.setMode(context, mode)
                },
                height = 36.dp
            )

            if (tunnelConfig.mode == TunnelMode.CLOUDFLARE_QUICK) {
                Text(
                    text = "Menjalankan cloudflared di Termux dan menghasilkan URL acak https://*.trycloudflare.com/mcp.",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            } else {
                Text(
                    text = "Satu URL HTTPS permanen (Vercel Proxy + Upstash Redis / Named Tunnel / Tailscale Funnel) dengan OAuth 2.0 passthrough.",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )

                OutlinedTextField(
                    value = permanentUrlInput,
                    onValueChange = { permanentUrlInput = it },
                    label = { Text("Permanent Tunnel URL", fontSize = 11.sp) },
                    placeholder = { Text("https://andra-mcp.vercel.app", fontSize = 11.sp) },
                    supportingText = {
                        Text(
                            "Ubah URL ini kapan saja jika ingin pindah hosting/proxy tunnel.",
                            fontSize = 9.5.sp,
                            color = JarvisTextSecondary
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permanent_tunnel_url_input"),
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                )

                val previewBase = permanentUrlInput.trim().trimEnd('/').removeSuffix("/mcp").trimEnd('/')
                if (previewBase.startsWith("https://", ignoreCase = true) && previewBase.length > 8) {
                    val previewMcp = "$previewBase/mcp"
                    EndpointRow(
                        label = "Endpoint MCP Permanen",
                        url = previewMcp,
                        urlColor = AuroraViolet,
                        onCopy = {
                            copyToClipboard(context, "Permanent MCP URL", previewMcp)
                            Toast.makeText(context, "URL MCP permanen dicopy!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                OutlinedTextField(
                    value = syncSecretInput,
                    onValueChange = { syncSecretInput = it },
                    label = { Text("Sync Secret (X-Sync-Secret)", fontSize = 11.sp) },
                    placeholder = { Text("Sama dengan env SYNC_SECRET di Vercel", fontSize = 11.sp) },
                    singleLine = true,
                    visualTransformation = if (secretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                imageVector = if (secretVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (secretVisible) "Sembunyikan secret" else "Tampilkan secret",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permanent_sync_secret_input"),
                    textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = {
                            val generated = UUID.randomUUID().toString().replace("-", "")
                            syncSecretInput = generated
                            TunnelConfigStore.savePermanentSettings(context, permanentUrlInput, generated, autoSyncEnabled)
                            copyToClipboard(context, "SYNC_SECRET", generated)
                            Toast.makeText(context, "Secret acak dibuat & disalin — tempel ke env SYNC_SECRET di Vercel!", Toast.LENGTH_LONG).show()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = AuroraViolet, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buat Secret Acak", fontSize = 10.5.sp, color = AuroraViolet, fontWeight = FontWeight.Medium)
                    }
                    TextButton(
                        onClick = { showVercelGuide = !showVercelGuide },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = JarvisTextSecondary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (showVercelGuide) "Tutup Panduan Vercel" else "Cara Buat di Vercel",
                            fontSize = 10.5.sp,
                            color = JarvisTextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (showVercelGuide) {
                    val vercelGuideText = """
                        Cara Membuat Tunnel Permanen di Vercel:
                        1. Unduh Andrapk ZIP, lalu ambil folder: andra-mcp-proxy
                        2. Push folder andra-mcp-proxy ke repo GitHub baru (root repo berisi package.json, vercel.json, dan folder api/).
                        3. Buka vercel.com -> Add New Project -> Import repo tadi.
                        4. Setelah project dibuat, buka tab Storage / Marketplace -> tambahkan Upstash Redis (otomatis mengisi KV_REST_API_URL & KV_REST_API_TOKEN).
                        5. Buka Settings -> Environment Variables -> tambah:
                           SYNC_SECRET = <paste secret acak dari tombol "Buat Secret Acak">
                        6. Redeploy project Vercel lalu salin domainnya (contoh: https://andra-mcp.vercel.app).
                        7. Tempel domain itu di kolom "Permanent Tunnel URL" di atas, pastikan Sync Secret sama, lalu tekan "Start Tunnel".
                        8. Cek status: buka <URL-Vercel>/health (harus hasUpstream: true).
                        9. Daftarkan <URL-Vercel>/mcp sekali saja di ChatGPT / Claude / Gemini.
                    """.trimIndent()
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = JarvisSurfaceVariant,
                        border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Panduan Setup Tunnel Vercel",
                                    color = AuroraViolet,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(
                                    onClick = {
                                        copyToClipboard(context, "Panduan Vercel Tunnel", vercelGuideText)
                                        Toast.makeText(context, "Panduan Vercel disalin!", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("Salin Panduan", fontSize = 10.sp, color = AuroraViolet)
                                }
                            }
                            Text(
                                text = vercelGuideText.lines().drop(1).joinToString("\n"),
                                color = JarvisTextSecondary,
                                fontSize = 10.sp,
                                lineHeight = 14.5.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Auto-sync URL Cloudflare ke Proxy",
                            color = JarvisTextPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            if (autoSyncEnabled)
                                "Aktif: kirim POST /api/register otomatis saat cloudflared siap"
                            else
                                "Mati: lewati auto-register (untuk Named Tunnel / Tailscale Funnel)",
                            color = JarvisTextSecondary,
                            fontSize = 9.5.sp,
                            lineHeight = 13.sp
                        )
                    }
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { checked ->
                            autoSyncEnabled = checked
                            TunnelConfigStore.savePermanentSettings(context, permanentUrlInput, syncSecretInput, checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = JarvisBackground,
                            checkedTrackColor = AuroraViolet,
                            uncheckedThumbColor = JarvisTextSecondary,
                            uncheckedTrackColor = JarvisSurfaceHighlight
                        )
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val saved = TunnelManager.savePermanentAndSyncIfActive(
                                context = context,
                                permanentUrl = permanentUrlInput,
                                syncSecret = syncSecretInput,
                                autoSyncToProxy = autoSyncEnabled
                            )
                            val msg = if (saved.isValidPermanentUrl()) {
                                "Konfigurasi disimpan: ${saved.normalizedPermanentBaseUrl()}"
                            } else {
                                "Disimpan (pastikan URL diawali https://)"
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, AuroraViolet.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AuroraViolet),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Simpan & Sinkronkan", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    if (tunnelConfig.lastSyncStatus == "error") {
                        OutlinedButton(
                            onClick = {
                                TunnelConfigStore.savePermanentSettings(context, permanentUrlInput, syncSecretInput, autoSyncEnabled)
                                TunnelManager.retrySync(context)
                            },
                            border = BorderStroke(1.dp, JarvisRed.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisRed),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Coba Sync", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            if (tunnelUrl != null) {
                EndpointRow(
                    label = if (tunnelConfig.mode == TunnelMode.PERMANENT_PROXY)
                        "Upstream Cloudflare Aktif"
                    else
                        "URL Tunnel (ChatGPT/Claude)",
                    url = TunnelManager.buildMcpTunnelUrl(tunnelUrl ?: ""),
                    urlColor = if (tunnelConfig.mode == TunnelMode.PERMANENT_PROXY) JarvisEmerald else AuroraViolet,
                    onCopy = {
                        val copyTarget = TunnelManager.buildMcpTunnelUrl(tunnelUrl ?: "")
                        copyToClipboard(context, "MCP Tunnel URL", copyTarget)
                        Toast.makeText(context, "URL tunnel dicopy!", Toast.LENGTH_LONG).show()
                    }
                )
            }

            val statusDetail = if (tunnelConfig.mode == TunnelMode.PERMANENT_PROXY && tunnelConfig.lastSyncMessage.isNotBlank()) {
                "$tunnelStatus · ${tunnelConfig.lastSyncMessage}"
            } else {
                tunnelStatus
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = JarvisSurfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(0.8.dp, JarvisBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isTunnelStarting || tunnelConfig.lastSyncStatus == "syncing") {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = AuroraViolet
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        statusDetail,
                        color = if (tunnelConfig.lastSyncStatus == "error" && tunnelConfig.mode == TunnelMode.PERMANENT_PROXY) JarvisRed else JarvisTextSecondary,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tunnelUrl == null) {
                    Button(
                        onClick = {
                            if (tunnelConfig.mode == TunnelMode.PERMANENT_PROXY) {
                                TunnelConfigStore.savePermanentSettings(
                                    context,
                                    permanentUrlInput,
                                    syncSecretInput,
                                    autoSyncEnabled
                                )
                            }
                            val res = TunnelManager.startTunnel(context, port)
                            Toast.makeText(
                                context,
                                res.result ?: res.message ?: "Perintah tunnel terkirim",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !isTunnelStarting,
                        colors = ButtonDefaults.buttonColors(containerColor = AuroraViolet, contentColor = JarvisOnPrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isTunnelStarting) "Menjalankan..." else "Start Tunnel",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            val openTarget = if (tunnelConfig.mode == TunnelMode.PERMANENT_PROXY && tunnelConfig.isValidPermanentUrl()) {
                                tunnelConfig.normalizedPermanentBaseUrl()
                            } else {
                                tunnelUrl ?: ""
                            }
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(openTarget))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisEmerald.copy(alpha = 0.2f), contentColor = JarvisEmerald),
                        border = BorderStroke(1.dp, JarvisEmerald.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tunnel Aktif", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = {
                        TunnelManager.stopTunnel(context)
                        Toast.makeText(context, "Tunnel dihentikan", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(0.55f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = JarvisTextSecondary),
                    border = CardBorder,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Stop", fontSize = 11.sp)
                }
            }

            Text(
                text = if (tunnelConfig.mode == TunnelMode.PERMANENT_PROXY)
                    "AI client cukup didaftarkan sekali ke Permanent Tunnel URL + /mcp. Saat URL Cloudflare berganti, app otomatis memperbarui target tanpa login OAuth ulang."
                else
                    "Butuh Termux (install otomatis saat pertama kali) + internet. Setiap start menghasilkan URL baru — pakai mode Permanent URL jika ingin link tetap.",
                color = JarvisTextSecondary.copy(alpha = 0.7f),
                fontSize = 9.5.sp,
                lineHeight = 13.sp
            )

            Text(
                text = "Protokol: MCP Streamable HTTP (JSON-RPC). Autentikasi: OAuth 2.0 / X-Local-Token / Authorization Bearer / ?token=",
                color = JarvisTextSecondary.copy(alpha = 0.75f),
                fontSize = 9.5.sp,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun DashboardTelemetrySection(viewModel: JarvisViewModel) {
    val telemetry by viewModel.telemetry.collectAsState()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TelemetryChip(
            icon = Icons.Default.BatteryChargingFull,
            title = "Battery",
            value = if (telemetry.batteryLevel >= 0) "${telemetry.batteryLevel}%" else "N/A",
            detail = if (telemetry.isCharging) "Charging" else "Discharging",
            modifier = Modifier.weight(1f)
        )
        TelemetryChip(
            icon = Icons.Default.Wifi,
            title = "Network",
            value = if (telemetry.wifiConnected) "WiFi" else "Cellular",
            detail = telemetry.wifiSsid.take(12),
            modifier = Modifier.weight(1f)
        )
        TelemetryChip(
            icon = Icons.Default.Apps,
            title = "Active App",
            value = telemetry.currentAppPackage.substringAfterLast(".").take(10),
            detail = telemetry.currentAppPackage.take(14),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DashboardLogsHeader(
    logCount: Int,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Log Permintaan",
                style = MaterialTheme.typography.titleMedium,
                color = JarvisTextPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = JarvisSurfaceVariant,
                border = CardBorder,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "$logCount",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                )
            }
        }
        if (logCount > 0) {
            TextButton(onClick = onClear) {
                Text("Clear", color = JarvisTextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun DashboardEmptyLogsCard(viewModel: JarvisViewModel) {
    val port by viewModel.port.collectAsState()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Sensors, contentDescription = null, tint = JarvisCyan.copy(alpha = 0.5f), modifier = Modifier.size(36.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text("Menunggu panggilan dari Termux Agent...", color = JarvisTextSecondary, fontSize = 13.sp)
            Text("Requests to http://127.0.0.1:$port will appear here in real time.", color = JarvisTextSecondary.copy(alpha = 0.7f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun DashboardLogDetailDialog(
    log: ServerLogItem,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${log.method} ${log.path}", color = JarvisCyan, fontSize = 15.sp, fontFamily = FontFamily.Monospace) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Status: ${log.statusCode}", color = if (log.isError) JarvisRed else JarvisEmerald, fontWeight = FontWeight.Bold)
                Text("Client: ${log.clientIp}", color = JarvisTextSecondary, fontSize = 12.sp)
                Text("Summary: ${log.summary}", color = JarvisTextPrimary, fontSize = 13.sp)
                if (log.payloadPreview.isNotEmpty()) {
                    Text("Payload / Response:", color = JarvisTeal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Surface(
                        color = JarvisSurfaceVariant,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = log.payloadPreview,
                            color = JarvisTextSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = JarvisCyan)
            }
        },
        containerColor = JarvisSurface,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun DashboardMcpHelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = AuroraViolet, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Panduan Koneksi MCP", color = JarvisTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Hubungkan AI eksternal (ChatGPT, Claude, Cursor, dll) ke tools di HP ini via protokol MCP. Pilih mode sesuai letak AI-nya:",
                    color = JarvisTextPrimary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )

                HelpStep("1", "Nyalakan Server", "Aktifkan sakelar di pojok kanan atas hingga status ONLINE / SIAP.")

                HelpStep("2", "Mode A — AI di HP yang sama", "Pakai endpoint: http://127.0.0.1:8765/mcp dengan header X-Local-Token (tombol 'Salin Config MCP' di kartu ini). Cocok untuk agent Termux atau aplikasi di perangkat yang sama.")

                HelpStep("3", "Mode B — Perangkat lain di WiFi yang sama", "Aktifkan 'Akses dari Jaringan' di kartu ini, lalu daftarkan URL http://<IP-HP>:8765/mcp di AI kamu. Cek IP HP di Pengaturan > Wi-Fi. Catatan: tambahkan http:// URL ini hanya untuk client yang mendukung HTTP lokal (bukan ChatGPT cloud).")

                HelpStep("4", "Mode C — ChatGPT / Claude (CLOUD)", "Karena AI-nya di internet, HP perlu tunnel HTTPS.\n\n• Cloudflare Quick: pilih mode 'Cloudflare (Quick)' lalu tekan 'Start Tunnel' (URL berubah tiap restart).\n• Permanent URL (Vercel + OAuth 2.0): pilih mode 'Permanent URL (OAuth)', deploy folder 'andra-mcp-proxy' ke Vercel + Upstash Redis + env SYNC_SECRET, tekan 'Buat Secret Acak' dan buka 'Cara Buat di Vercel' di kartu Metode 2 untuk langkah lengkapnya.\n\nLalu daftarkan URL + '/mcp' di pengaturan connector AI, dan tekan IZINKAN di halaman OAuth.")

                HelpStep("5", "Keamanan", "Token & OAuth adalah kunci masuk ke HP kamu. Matikan 'Akses dari Jaringan' saat tidak dipakai, dan segera regenerate token jika kecurigaan. Izin OAuth berlaku 24 jam lalu harus disetujui ulang.")

                Text(
                    "Lisensi protokol: MCP Streamable HTTP + OAuth 2.0 (PKCE S256) + Dynamic Client Registration - kompatibel dengan spesifikasi resmi modelcontextprotocol.io",
                    color = JarvisTextSecondary.copy(alpha = 0.7f),
                    fontSize = 9.5.sp,
                    lineHeight = 13.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Mengerti", color = JarvisCyan, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = JarvisSurface,
        shape = RoundedCornerShape(18.dp)
    )
}

@Composable
private fun DashboardAiConfigDialogHost(
    viewModel: JarvisViewModel,
    openOnFreeTab: Boolean,
    presetId: String?,
    onDismiss: () -> Unit
) {
    val aiConfig by viewModel.aiConfig.collectAsState()
    AiConfigDialog(
        currentConfig = aiConfig,
        onSave = { apiKey, baseUrl, modelName, provider ->
            viewModel.updateAiConfig(apiKey, baseUrl, modelName, provider)
            onDismiss()
        },
        onDismiss = onDismiss,
        initialFilterFree = openOnFreeTab,
        initialPresetId = presetId
    )
}

@Composable
private fun DashboardIconBox(
    icon: ImageVector,
    active: Boolean = false
) {
    Surface(
        modifier = Modifier.size(34.dp),
        shape = RoundedCornerShape(9.dp),
        color = if (active) JarvisCyan.copy(alpha = 0.14f) else JarvisSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (active) JarvisCyan.copy(alpha = 0.4f) else JarvisBorder
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) JarvisCyan else JarvisTextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
fun ServiceRow(
    title: String,
    subtitle: String,
    isActive: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isActive) JarvisEmerald else JarvisAmber)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(title, color = JarvisTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                subtitle,
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                lineHeight = 14.5.sp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isActive) JarvisSurfaceVariant else JarvisCyan.copy(alpha = 0.14f),
            border = BorderStroke(
                1.dp,
                if (isActive) JarvisBorderStrong else JarvisCyan.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
        ) {
            Text(
                text = actionLabel,
                color = if (isActive) JarvisTextPrimary else JarvisCyan,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun TelemetryChip(
    icon: ImageVector,
    title: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = CardBorderTelemetry
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(JarvisCyan.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(14.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    title,
                    color = JarvisTextSecondary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                value,
                color = JarvisTextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(detail, color = JarvisTextSecondary, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
fun LogItemRow(logItem: ServerLogItem, onClick: () -> Unit) {
    val timeStr = remember(logItem.timestamp) {
        LogTimeFormatter.get()?.format(Date(logItem.timestamp)) ?: ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = JarvisSurface),
        border = CardBorderSubtle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    color = if (logItem.isError) JarvisRed.copy(alpha = 0.2f) else JarvisCyan.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = logItem.method,
                        color = if (logItem.isError) JarvisRed else JarvisCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(logItem.path, color = JarvisTextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    Text(logItem.summary, color = JarvisTextSecondary, fontSize = 11.sp, maxLines = 1)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = if (logItem.statusCode == 200) JarvisEmerald.copy(alpha = 0.2f) else JarvisAmber.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = "${logItem.statusCode}",
                        color = if (logItem.statusCode == 200) JarvisEmerald else JarvisAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(timeStr, color = JarvisTextSecondary, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun EndpointRow(
    label: String,
    url: String,
    onCopy: () -> Unit,
    urlColor: Color = JarvisCyan
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(JarvisSurfaceVariant)
            .border(1.dp, JarvisBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = JarvisTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            Text(
                url,
                color = urlColor,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Button(
            onClick = onCopy,
            colors = ButtonDefaults.buttonColors(containerColor = urlColor.copy(alpha = 0.2f), contentColor = urlColor),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(6.dp)
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Copy", fontSize = 11.sp)
        }
    }
}

@Composable
private fun HelpStep(number: String, title: String, detail: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = JarvisSurfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(0.8.dp, JarvisBorder.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(10.dp)) {
            Surface(
                shape = CircleShape,
                color = AuroraViolet.copy(alpha = 0.18f),
                modifier = Modifier.size(22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(number, color = AuroraViolet, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, color = JarvisTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    detail,
                    color = JarvisTextSecondary,
                    fontSize = 10.5.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(label, text)
    clipboard.setPrimaryClip(clip)
}
