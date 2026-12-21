package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.service.JarvisCompanionService
import com.example.ui.CodePreviewPayload
import com.example.ui.HtmlPreviewOverlay
import com.example.ui.JarvisChatScreen
import com.example.ui.JarvisDashboardScreen
import com.example.ui.JarvisSandboxScreen
import com.example.ui.JarvisTermuxScreen
import com.example.ui.JarvisToolsScreen
import com.example.ui.JarvisViewModel
import com.example.ui.components.AuroraBackdrop
import com.example.ui.components.CeramicCircleButton
import com.example.ui.components.PulsingOnlinePill
import com.example.ui.components.SlateSwitch
import com.example.ui.components.ThemeSettingsDialog
import com.example.ui.theme.DockSnapSpring
import com.example.ui.theme.EntryFadeDurationMs
import com.example.ui.theme.GlassRadius
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.LocalAndraTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TabTransitionDurationMs
import com.example.ui.theme.floatingGlassChrome
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPressScale
import com.example.ui.theme.rememberReduceMotion
import com.example.ui.theme.rememberReliableImeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val viewModel: JarvisViewModel by viewModels()

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                JarvisCompanionService.startMediaProjection(this, result.resultCode, result.data!!)
                Toast.makeText(this, "Tangkap layar aktif", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                android.util.Log.e("MainActivity", "Error starting media projection service", e)
                Toast.makeText(this, "Gagal mengaktifkan tangkap layar: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Izin tangkap layar dibatalkan", Toast.LENGTH_SHORT).show()
        }
    }

    private val multiPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val grantedCount = results.values.count { it }
        if (grantedCount > 0) {
            Toast.makeText(this, "$grantedCount izin diperbarui", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch(Dispatchers.IO) {
            com.example.quiz.QuizAnalyzer.loadPersisted()
        }
        // Edge-to-edge dark bars agar ikon status & navigasi putih tajam di atas latar Slate Studio
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        if (intent?.getBooleanExtra("auto_request_projection", false) == true) {
            requestMediaProjection()
        }

        val permissionsToRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            multiPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        }

        setContent {
            MyApplicationTheme {
                JarvisMainApp(
                    viewModel = viewModel,
                    onRequestMediaProjection = { requestMediaProjection() }
                )
            }
        }
    }

    private fun requestMediaProjection() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                multiPermissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            }
        }
        try {
            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionLauncher.launch(projectionManager.createScreenCaptureIntent())
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Error launching screen capture intent", e)
            Toast.makeText(this, "Gagal membuka dialog izin: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun JarvisMainApp(
    viewModel: JarvisViewModel,
    onRequestMediaProjection: () -> Unit
) {
    val isServerRunning by viewModel.isServerRunning.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    val visitedTabs = remember { mutableStateListOf(0) }
    val focusManager = LocalFocusManager.current
    val imeState = rememberReliableImeState()
    var activeCodePreview by remember { mutableStateOf<CodePreviewPayload?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }

    val reduceMotion = rememberReduceMotion()
    var coldStartEntered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { coldStartEntered = true }
    val entryAlpha by animateFloatAsState(
        targetValue = if (coldStartEntered || reduceMotion) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else EntryFadeDurationMs),
        label = "app_cold_start_fade"
    )

    val navigateToTab = remember(focusManager) {
        { index: Int ->
            if (selectedTab != index) {
                focusManager.clearFocus()
                if (index !in visitedTabs) {
                    visitedTabs.add(index)
                }
                selectedTab = index
            }
        }
    }

    val navItems = remember {
        listOf(
            Triple("nav_dashboard", Icons.Default.GridView to "Dashboard", 0),
            Triple("nav_sandbox", Icons.Default.ViewInAr to "Sandbox", 1),
            Triple("nav_termux", Icons.Default.Terminal to "Termux", 2),
            Triple("nav_chat", Icons.Default.ShowChart to "Asisten", 3),
            Triple("nav_tools", Icons.Outlined.Build to "Tools", 4)
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        AuroraBackdrop(isOnline = isServerRunning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = entryAlpha }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    AndraTopBar(
                        isServerRunning = isServerRunning,
                        onToggleServer = { viewModel.toggleServer() },
                        onOpenTheme = { showThemeDialog = true }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        ActiveTabHost(
                            visitedTabs = visitedTabs,
                            selectedTab = selectedTab
                        ) { tabIndex ->
                            when (tabIndex) {
                                0 -> JarvisDashboardScreen(
                                    viewModel = viewModel,
                                    onRequestMediaProjection = onRequestMediaProjection,
                                    onNavigateToTab = navigateToTab,
                                    onOpenThemeSettings = { showThemeDialog = true }
                                )
                                1 -> JarvisSandboxScreen(viewModel = viewModel)
                                2 -> JarvisTermuxScreen(viewModel = viewModel)
                                3 -> JarvisChatScreen(
                                    viewModel = viewModel,
                                    imeState = imeState,
                                    onOpenExternalPreview = { payload ->
                                        focusManager.clearFocus()
                                        activeCodePreview = payload
                                    }
                                )
                                4 -> JarvisToolsScreen()
                            }
                        }
                    }
                }

                // Floating Frosted Smoked-Glass Bottom Navigation Dock (tap + elastic horizontal drag)
                AnimatedVisibility(
                    visible = !imeState.isVisible && activeCodePreview == null,
                    enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 2 },
                    exit = fadeOut(tween(110)) + slideOutVertically(tween(150)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    LiquidGlassBottomNavBar(
                        navItems = navItems,
                        selectedTab = selectedTab,
                        onSelectTab = navigateToTab
                    )
                }

                // Mode Preview HTML/SVG layar penuh di dalam Activity Window
                activeCodePreview?.let { payload ->
                    HtmlPreviewOverlay(
                        htmlCode = payload.code,
                        fileName = payload.fileName,
                        language = payload.language,
                        onFileNameChange = payload.onFileNameChange,
                        onDismiss = { activeCodePreview = null }
                    )
                }

                // Dialog kustomisasi Tema & Tampilan
                if (showThemeDialog) {
                    ThemeSettingsDialog(onDismiss = { showThemeDialog = false })
                }
            }
        }
    }
}

/**
 * Top Bar minimalis persis mockup:
 * Kiri: Judul "Andra Control".
 * Kanan: Pill status `● Online` (radar pulse), tombol tema halus, dan switch utama.
 */
@Composable
private fun AndraTopBar(
    isServerRunning: Boolean,
    onToggleServer: () -> Unit,
    onOpenTheme: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Andra Control",
                color = JarvisTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PulsingOnlinePill(
                    isOnline = isServerRunning,
                    onClick = onToggleServer,
                    modifier = Modifier.testTag("hero_bridge_status_pill")
                )

                SlateSwitch(
                    checked = isServerRunning,
                    onCheckedChange = { onToggleServer() },
                    modifier = Modifier.testTag("server_toggle_switch")
                )

                CeramicCircleButton(
                    icon = Icons.Default.Palette,
                    contentDescription = "Tema dan Tampilan",
                    tint = JarvisTextSecondary,
                    onClick = onOpenTheme,
                    size = 32.dp,
                    iconSize = 16.dp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.testTag("top_theme_button")
                )
            }
        }

        HorizontalDivider(
            color = Color.White.copy(alpha = 0.08f),
            thickness = 1.dp
        )
    }
}

/**
 * Floating Bottom Navigation Dock dengan interaksi Liquid Glass sesungguhnya:
 * - Mendukung TAP maupun HORIZONTAL DRAG di atas dock.
 * - Kapsul kaca aktif meregang lentur (rubber-band stretch) mengikuti kecepatan/jarak drag.
 * - Specular highlight shimmer bergerak mengikuti `dragOffsetX`.
 * - Magnetic snap ke tab terdekat saat jari dilepas dengan DockSnapSpring + haptic tick.
 */
@Composable
private fun LiquidGlassBottomNavBar(
    navItems: List<Triple<String, Pair<ImageVector, String>, Int>>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val theme = LocalAndraTheme.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val itemCount = navItems.size.coerceAtLeast(1)

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(selectedTab.toFloat()) }
    var lastHapticSlot by remember { mutableIntStateOf(selectedTab) }
    var dragVelocityStretch by remember { mutableFloatStateOf(0f) }

    val targetIndex = if (isDragging) dragIndexFloat else selectedTab.toFloat()
    val animatedIndex by animateFloatAsState(
        targetValue = targetIndex,
        animationSpec = if (isDragging || reduceMotion) tween(0) else DockSnapSpring,
        label = "liquid_glass_dock_index"
    )
    val stretchFactor by animateFloatAsState(
        targetValue = if (isDragging && !reduceMotion) (1f + dragVelocityStretch.coerceIn(0f, 0.16f)) else 1f,
        animationSpec = if (reduceMotion) tween(0) else DockSnapSpring,
        label = "liquid_glass_dock_stretch"
    )
    val dragShimmerAlpha by animateFloatAsState(
        targetValue = if (isDragging && !reduceMotion) 0.28f else 0.0f,
        animationSpec = tween(160),
        label = "liquid_glass_dock_shimmer"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(22.dp))
            .floatingGlassChrome(cornerRadius = 22.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { barWidthPx = it.width.toFloat() }
                .pointerInput(itemCount, barWidthPx) {
                    if (barWidthPx <= 1f) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            isDragging = true
                            val slotW = barWidthPx / itemCount
                            dragIndexFloat = ((startOffset.x / slotW) - 0.5f).coerceIn(0f, (itemCount - 1).toFloat())
                            lastHapticSlot = dragIndexFloat.roundToInt().coerceIn(0, itemCount - 1)
                            dragVelocityStretch = 0.08f
                        },
                        onDragEnd = {
                            val snapped = dragIndexFloat.roundToInt().coerceIn(0, itemCount - 1)
                            isDragging = false
                            dragVelocityStretch = 0f
                            if (snapped != selectedTab) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(snapped)
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocityStretch = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val slotW = (barWidthPx / itemCount).coerceAtLeast(1f)
                            val next = (dragIndexFloat + dragAmount / slotW).coerceIn(0f, (itemCount - 1).toFloat())
                            dragIndexFloat = next
                            dragVelocityStretch = (abs(dragAmount) / 28f).coerceIn(0.04f, 0.16f)
                            val hoveredSlot = next.roundToInt().coerceIn(0, itemCount - 1)
                            if (hoveredSlot != lastHapticSlot) {
                                lastHapticSlot = hoveredSlot
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    )
                }
                .drawBehind {
                    val slotWidth = size.width / itemCount
                    val baseLensWidth = (slotWidth - 4.dp.toPx()).coerceAtLeast(1f)
                    val stretchedWidth = (baseLensWidth * stretchFactor).coerceAtMost(slotWidth * 1.18f)
                    val extraW = stretchedWidth - baseLensWidth
                    val lensHeight = size.height
                    val left = (animatedIndex * slotWidth + 2.dp.toPx() - extraW / 2f)
                        .coerceIn(0f, (size.width - stretchedWidth).coerceAtLeast(0f))
                    val cr = CornerRadius(17.dp.toPx(), 17.dp.toPx())

                    // 1) Kapsul kaca aktif (frosted light-slate refraction)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.20f),
                                Color.White.copy(alpha = 0.11f),
                                Color.White.copy(alpha = 0.08f)
                            ),
                            startY = 0f,
                            endY = lensHeight
                        ),
                        topLeft = Offset(left, 0f),
                        size = Size(stretchedWidth, lensHeight),
                        cornerRadius = cr
                    )

                    // 2) Specular shimmer yang mengikuti posisi jari saat drag
                    if (dragShimmerAlpha > 0.01f) {
                        val shimmerCenterX = left + stretchedWidth * 0.5f
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    theme.accent.copy(alpha = dragShimmerAlpha),
                                    Color.Transparent
                                ),
                                center = Offset(shimmerCenterX, lensHeight * 0.25f),
                                radius = stretchedWidth * 0.72f
                            ),
                            topLeft = Offset(left, 0f),
                            size = Size(stretchedWidth, lensHeight),
                            cornerRadius = cr
                        )
                    }

                    // 3) Hairline specular rim
                    val strokePx = 1.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.22f)
                            ),
                            startY = 0f,
                            endY = lensHeight
                        ),
                        topLeft = Offset(left + strokePx / 2f, strokePx / 2f),
                        size = Size(
                            (stretchedWidth - strokePx).coerceAtLeast(1f),
                            (lensHeight - strokePx).coerceAtLeast(1f)
                        ),
                        cornerRadius = cr,
                        style = Stroke(width = strokePx)
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { (tag, iconAndLabel, index) ->
                val (icon, label) = iconAndLabel
                val isHighlighted = if (isDragging) {
                    dragIndexFloat.roundToInt().coerceIn(0, itemCount - 1) == index
                } else {
                    selectedTab == index
                }
                GlassNavItem(
                    icon = icon,
                    label = label,
                    selected = isHighlighted,
                    onClick = { onSelectTab(index) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag(tag)
                )
            }
        }
    }
}

@Composable
private fun GlassNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalAndraTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interactionSource, pressedScale = 0.93f)
    val contentColor by animateColorAsState(
        targetValue = if (selected) theme.accent else JarvisTextSecondary.copy(alpha = 0.72f),
        animationSpec = tween(durationMillis = 150),
        label = "nav_tint"
    )

    Column(
        modifier = modifier
            .pressScale(scale)
            .clip(RoundedCornerShape(17.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = 0.1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ActiveTabHost(
    visitedTabs: List<Int>,
    selectedTab: Int,
    content: @Composable (Int) -> Unit
) {
    val activeSlotIndex = visitedTabs.indexOf(selectedTab).coerceAtLeast(0)
    Layout(
        content = {
            visitedTabs.forEach { tab ->
                key(tab) {
                    val isActive = tab == selectedTab
                    val fade = animateFloatAsState(
                        targetValue = if (isActive) 1f else 0f,
                        animationSpec = tween(durationMillis = TabTransitionDurationMs),
                        label = "tab_fade"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = fade.value
                                val scale = 0.985f + 0.015f * fade.value
                                scaleX = scale
                                scaleY = scale
                            }
                    ) {
                        content(tab)
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { measurables, constraints ->
        val activePlaceable = measurables.getOrNull(activeSlotIndex)?.measure(constraints)
        layout(constraints.maxWidth, constraints.maxHeight) {
            activePlaceable?.place(0, 0)
        }
    }
}
