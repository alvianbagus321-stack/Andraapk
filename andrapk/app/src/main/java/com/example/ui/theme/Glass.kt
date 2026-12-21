package com.example.ui.theme

import android.graphics.Rect
import android.os.Build
import android.view.ViewTreeObserver
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ==========================================================
// SLATE STUDIO FROSTED SMOKED-GLASS TOOLKIT (60 FPS BUDGET)
// - Tier 1 (floatingGlassChrome): Chrome melayang utama (Bottom Dock, Floating Composer).
// - Tier 2 (specularGlass / liquidGlassSurface): Kartu kaca asap statis via drawWithCache
//   (0ms blur cost, aman di LazyColumn 122+ items pada Mali-G52).
// - Ambient Backdrop: Gradasi Slate Studio + sorot cahaya volumetrik diagonal kanan-atas.
// ==========================================================

object GlassRadius {
    val Small: Dp = 12.dp
    val Control: Dp = 15.dp
    val Button: Dp = 15.dp
    val Card: Dp = 22.dp
    val CardLarge: Dp = 24.dp
    val Pill: Dp = 999.dp
    val Input: Dp = 16.dp
    val Sheet: Dp = 26.dp
}

object GlassSpacing {
    val ScreenHorizontal: Dp = 16.dp
    val CardPadding: Dp = 16.dp
    val SectionGap: Dp = 12.dp
    val FloatingNavClearance: Dp = 112.dp
}

@Immutable
data class ReliableImeState(
    val isVisible: Boolean,
    val bottomInsetPx: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberReliableImeState(): ReliableImeState {
    val view = LocalView.current
    val density = LocalDensity.current

    val composeImeBottomPx = WindowInsets.ime.getBottom(density)
    val composeImeVisible = WindowInsets.isImeVisible

    var legacyVisible by remember { mutableStateOf(false) }
    var legacyOverlapPx by remember { mutableIntStateOf(0) }
    var viewAlreadyResized by remember { mutableStateOf(false) }

    DisposableEffect(view) {
        val visibleRect = Rect()
        val viewLocation = IntArray(2)
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val rootView = view.rootView ?: return@OnGlobalLayoutListener
            rootView.getWindowVisibleDisplayFrame(visibleRect)
            val rootHeight = rootView.height
            if (rootHeight <= 0) return@OnGlobalLayoutListener

            val screenDiff = (rootHeight - visibleRect.bottom).coerceAtLeast(0)
            val imeOpen = screenDiff > (rootHeight * 0.15f).toInt()
            legacyVisible = imeOpen

            if (imeOpen) {
                view.getLocationInWindow(viewLocation)
                val viewBottom = viewLocation[1] + view.height
                val overlap = (viewBottom - visibleRect.bottom).coerceAtLeast(0)
                legacyOverlapPx = overlap
                viewAlreadyResized = overlap < (rootHeight * 0.05f).toInt()
            } else {
                legacyOverlapPx = 0
                viewAlreadyResized = false
            }
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        onDispose {
            view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
        }
    }

    val isVisible = composeImeVisible || composeImeBottomPx > 0 || legacyVisible
    val bottomInsetPx = when {
        viewAlreadyResized && legacyVisible -> 0
        composeImeBottomPx > 0 -> composeImeBottomPx
        legacyVisible -> legacyOverlapPx
        else -> 0
    }
    return ReliableImeState(isVisible = isVisible, bottomInsetPx = bottomInsetPx)
}

/**
 * Helper blur hardware untuk Android 12+ (API 31+) dengan fallback mulus
 * (tanpa blur) pada perangkat lama atau level cahaya Rendah.
 */
fun Modifier.optionalFrostBlur(radiusDp: Float): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radiusDp > 0.5f) {
        this.blur(radiusDp.dp)
    } else {
        this
    }

/**
 * Kanvas atmosfer Slate Studio dinamis:
 * - Gradasi linear halus bgTop -> bgBottom (default #192731 -> #354C5C)
 * - Sorot cahaya volumetrik diagonal lembut dari pojok kanan atas
 * - Kabut halus di area bawah hero Saturnus
 * - Meredup tipis saat Offline dan menguat halus saat Online.
 */
fun Modifier.ambientDepth(isOnline: Boolean = true): Modifier = composed {
    val theme = LocalAndraTheme.current
    val beamFactor by animateFloatAsState(
        targetValue = (if (isOnline) 1.0f else 0.58f) * theme.lightLevel.beamMultiplier,
        animationSpec = tween(durationMillis = if (theme.reduceMotion) 0 else EntryFadeDurationMs),
        label = "studio_beam_factor"
    )
    drawWithCache {
        val w = size.width
        val h = size.height
        val baseGradient = Brush.linearGradient(
            colors = listOf(
                theme.bgTop,
                Color(
                    red = (theme.bgTop.red * 0.62f + theme.bgBottom.red * 0.38f),
                    green = (theme.bgTop.green * 0.62f + theme.bgBottom.green * 0.38f),
                    blue = (theme.bgTop.blue * 0.62f + theme.bgBottom.blue * 0.38f),
                    alpha = 1f
                ),
                theme.bgBottom
            ),
            start = Offset(0f, 0f),
            end = Offset(w * 0.9f, h.coerceAtLeast(1f))
        )

        // Sorot cahaya utama pojok kanan atas
        val topRightGlow = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = (0.13f * beamFactor).coerceIn(0f, 0.22f)),
                AmbientOrbSecondary.copy(alpha = (0.06f * beamFactor).coerceIn(0f, 0.14f)),
                Color.Transparent
            ),
            center = Offset(w * 0.98f, h * 0.02f),
            radius = (w * 0.95f).coerceAtLeast(1f)
        )

        // Tiga berkas sinar volumetrik diagonal halus dari kanan atas
        val rayBrush1 = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (0.095f * beamFactor).coerceIn(0f, 0.16f)),
                Color.White.copy(alpha = (0.03f * beamFactor).coerceIn(0f, 0.08f)),
                Color.Transparent
            ),
            start = Offset(w * 1.02f, -h * 0.04f),
            end = Offset(w * 0.18f, h * 0.44f)
        )
        val rayPath1 = Path().apply {
            moveTo(w * 0.88f, -h * 0.04f)
            lineTo(w * 1.05f, -h * 0.02f)
            lineTo(w * 0.32f, h * 0.46f)
            lineTo(w * 0.12f, h * 0.38f)
            close()
        }
        val rayPath2 = Path().apply {
            moveTo(w * 0.98f, h * 0.04f)
            lineTo(w * 1.06f, h * 0.12f)
            lineTo(w * 0.46f, h * 0.56f)
            lineTo(w * 0.34f, h * 0.48f)
            close()
        }
        val rayBrush2 = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (0.065f * beamFactor).coerceIn(0f, 0.12f)),
                Color.Transparent
            ),
            start = Offset(w * 1.04f, h * 0.06f),
            end = Offset(w * 0.40f, h * 0.52f)
        )

        // Kabut lembut di tengah-bawah (di balik hero Saturnus)
        val lowerMist = Brush.radialGradient(
            colors = listOf(
                AmbientOrbSecondary.copy(alpha = (0.11f * beamFactor).coerceIn(0f, 0.18f)),
                Color.Transparent
            ),
            center = Offset(w * 0.50f, h * 0.46f),
            radius = (w * 0.82f).coerceAtLeast(1f)
        )

        // Vignette sangat tipis di sisi bawah untuk kedalaman sinematik
        val bottomDepth = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f)),
            startY = h * 0.65f,
            endY = h.coerceAtLeast(1f)
        )

        onDrawBehind {
            drawRect(baseGradient)
            drawRect(lowerMist)
            drawRect(topRightGlow)
            drawPath(path = rayPath1, brush = rayBrush1)
            drawPath(path = rayPath2, brush = rayBrush2)
            drawRect(bottomDepth)
        }
    }
}

/**
 * Tier-1 Frosted Smoked-Glass Floating Chrome (Bottom Navigation Dock & Floating Composer).
 */
fun Modifier.floatingGlassChrome(
    cornerRadius: Dp = GlassRadius.Card,
    tintColor: Color? = null
): Modifier = composed {
    val theme = LocalAndraTheme.current
    val resolvedTint = tintColor ?: Color(
        red = theme.bgTop.red * 0.55f + 0.07f,
        green = theme.bgTop.green * 0.55f + 0.09f,
        blue = theme.bgTop.blue * 0.55f + 0.11f,
        alpha = 0.72f
    )
    drawWithCache {
        val radiusPx = if (cornerRadius >= 900.dp) size.height / 2f else cornerRadius.toPx()
        val cr = CornerRadius(radiusPx, radiusPx)
        val strokeWidth = 1.dp.toPx()
        val glassFill = Brush.verticalGradient(
            colors = listOf(
                resolvedTint.copy(alpha = (resolvedTint.alpha + 0.05f).coerceAtMost(0.92f)),
                Color.White.copy(alpha = (theme.glassOpacity * 0.9f).coerceIn(0.04f, 0.18f)),
                resolvedTint.copy(alpha = (resolvedTint.alpha + 0.08f).coerceAtMost(0.94f))
            ),
            startY = 0f,
            endY = size.height.coerceAtLeast(1f)
        )
        val topGlowHeight = 16.dp.toPx().coerceAtMost(size.height)
        val topSheen = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
            startY = 0f,
            endY = topGlowHeight.coerceAtLeast(1f)
        )
        val rim = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.11f),
                Color.White.copy(alpha = 0.16f)
            ),
            startY = 0f,
            endY = size.height.coerceAtLeast(1f)
        )
        val rimTopLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val rimSize = Size(
            (size.width - strokeWidth).coerceAtLeast(1f),
            (size.height - strokeWidth).coerceAtLeast(1f)
        )
        onDrawWithContent {
            drawRoundRect(brush = glassFill, cornerRadius = cr)
            drawRoundRect(brush = topSheen, cornerRadius = cr, size = Size(size.width, topGlowHeight))
            drawContent()
            drawRoundRect(
                brush = rim,
                cornerRadius = cr,
                style = Stroke(width = strokeWidth),
                topLeft = rimTopLeft,
                size = rimSize
            )
        }
    }
}

/**
 * Tier-2 Permukaan Kaca Asap (0ms biaya blur — stabil 60fps di LazyColumn 122+ items):
 * - Fill transparan halus mengikuti slider `glassOpacity` pengguna (default ~7.5%)
 * - Top highlight tipis (alpha 0.22)
 * - Hairline border 1.dp (alpha 0.14) atau aksen saat aktif.
 */
fun Modifier.specularGlass(
    cornerRadius: Dp = GlassRadius.Card,
    fillAlpha: Float = -1f,
    active: Boolean = false,
    rimBrush: Brush? = null,
    fillColor: Color? = null,
    borderColor: Color? = null
): Modifier = composed {
    val theme = LocalAndraTheme.current
    val baseOpacity = if (fillAlpha > 0f) fillAlpha else theme.glassOpacity
    drawWithCache {
        val radiusPx = if (cornerRadius >= 900.dp) size.height / 2f else cornerRadius.toPx()
        val cr = CornerRadius(radiusPx, radiusPx)
        val strokeWidth = 1.dp.toPx()
        val resolvedFill = when {
            fillColor != null -> fillColor
            else -> Color.White.copy(
                alpha = (if (active) baseOpacity + 0.035f else baseOpacity).coerceIn(0.03f, 0.28f)
            )
        }
        val rim = rimBrush ?: Brush.verticalGradient(
            colors = listOf(
                borderColor?.copy(alpha = 0.85f)
                    ?: if (active) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.22f),
                borderColor ?: if (active) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f),
                borderColor?.copy(alpha = 0.65f) ?: Color.White.copy(alpha = 0.14f)
            ),
            startY = 0f,
            endY = size.height.coerceAtLeast(1f)
        )
        val sheenHeight = 14.dp.toPx().coerceAtMost(size.height)
        val sheen = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = if (active) 0.10f else 0.06f), Color.Transparent),
            startY = 0f,
            endY = sheenHeight.coerceAtLeast(1f)
        )
        val rimTopLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val rimSize = Size(
            (size.width - strokeWidth).coerceAtLeast(1f),
            (size.height - strokeWidth).coerceAtLeast(1f)
        )
        onDrawWithContent {
            drawRoundRect(color = resolvedFill, cornerRadius = cr)
            drawRoundRect(brush = sheen, cornerRadius = cr, size = Size(size.width, sheenHeight))
            drawContent()
            drawRoundRect(
                brush = rim,
                cornerRadius = cr,
                style = Stroke(width = strokeWidth),
                topLeft = rimTopLeft,
                size = rimSize
            )
        }
    }
}

/**
 * Alias semantik untuk permukaan Tier-2 Liquid Glass.
 */
fun Modifier.liquidGlassSurface(
    cornerRadius: Dp = GlassRadius.Card,
    fillAlpha: Float = -1f,
    active: Boolean = false,
    rimBrush: Brush? = null,
    fillColor: Color? = null,
    borderColor: Color? = null
): Modifier = specularGlass(
    cornerRadius = cornerRadius,
    fillAlpha = fillAlpha,
    active = active,
    rimBrush = rimBrush,
    fillColor = fillColor,
    borderColor = borderColor
)
