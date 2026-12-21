package com.example.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

// ==========================================================
// SMOOTH 60 FPS LIQUID GLASS MOTION & SPRING PHYSICS
// Seluruh animasi posisi/skala/rotasi/alpha berjalan di graphicsLayer.
// ==========================================================

/** Spring taktil untuk feedback sentuh, tombol kirim, dan toggle. */
val TactileSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)

/** Spring fluida standar Liquid Glass (sesuai spec damping 0.72 / stiffness 380). */
val LiquidSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 380f)

/** Spring magnetik untuk snap kapsul Liquid Glass di Bottom Dock. */
val DockSnapSpring = spring<Float>(dampingRatio = 0.65f, stiffness = 420f)

/** Spring fluida untuk transisi tata letak, seleksi pil, dan expand/collapse. */
val FluidSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 320f)

/** Alias kompatibilitas. */
val LayoutSpring = FluidSpring

/** Durasi transisi tab ringan (fade + scale di graphicsLayer). */
const val TabTransitionDurationMs = 200

/** Durasi fade-in cold start atmosfer Slate Studio. */
const val EntryFadeDurationMs = 450

/** Spring ukuran konten (accordion / Proses Berpikir). */
val ContentSizeSpring = spring<androidx.compose.ui.unit.IntSize>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = 340f
)

/**
 * Mengecek apakah user mengaktifkan Kurangi Animasi di app atau Settings sistem Android.
 */
@Composable
fun rememberReduceMotion(): Boolean {
    val themeReduce = LocalAndraTheme.current.reduceMotion
    val context = LocalContext.current
    val systemScale = remember(context) { readSystemAnimatorScale(context) }
    return themeReduce || systemScale == 0f
}

private fun readSystemAnimatorScale(context: Context): Float = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
} catch (_: Exception) {
    1f
}

/**
 * Skala feedback sentuh via spring taktil (baca di lambda graphicsLayer).
 */
@Composable
fun rememberPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): State<Float> {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduceMotion = rememberReduceMotion()
    return animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) pressedScale else 1f,
        animationSpec = TactileSpring,
        label = "press_scale"
    )
}

/**
 * Overload langsung untuk menerima Float scale teranimasi (0ms layout pass).
 */
fun Modifier.pressScale(scale: Float): Modifier = graphicsLayer {
    scaleX = scale
    scaleY = scale
}

/**
 * Modifier draw-phase press scale berbasis InteractionSource.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val scaleState = rememberPressScale(interactionSource, pressedScale)
    graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}
