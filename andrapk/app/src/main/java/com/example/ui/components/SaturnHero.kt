package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisTextTertiary
import com.example.ui.theme.LocalAndraTheme
import com.example.ui.theme.SaturnBodyBand
import com.example.ui.theme.SaturnBodyLight
import com.example.ui.theme.SaturnBodyMid
import com.example.ui.theme.SaturnBodyShadow
import com.example.ui.theme.SaturnMistGlow
import com.example.ui.theme.SaturnRingGap
import com.example.ui.theme.SaturnRingInner
import com.example.ui.theme.SaturnRingOuter
import com.example.ui.theme.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Hero Planet Saturnus interaktif dengan cincin dotted tick-mark `< 360° >`.
 * - Multi-layer procedural render: back ring -> atmospheric sphere -> front ring -> mist glow.
 * - Mendukung drag horizontal halus untuk memutar sudut planet & cincin tick-mark.
 * - Berjalan mulus di GPU via graphicsLayer (60 FPS).
 */
@Composable
fun SaturnHero(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp
) {
    val theme = LocalAndraTheme.current
    val reduceMotion = rememberReduceMotion()

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val entryScale by animateFloatAsState(
        targetValue = if (entered || reduceMotion) 1f else 0.86f,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "saturn_entry_scale"
    )
    val entryAlpha by animateFloatAsState(
        targetValue = if (entered || reduceMotion) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 480),
        label = "saturn_entry_alpha"
    )

    var dragAngleDeg by remember { mutableFloatStateOf(0f) }
    val smoothDragAngle by animateFloatAsState(
        targetValue = dragAngleDeg,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.76f, stiffness = 240f),
        label = "saturn_drag_angle"
    )

    val floatOffsetY: Float
    val slowSpinDeg: Float
    if (!reduceMotion) {
        val transition = rememberInfiniteTransition(label = "saturn_ambient")
        val bob by transition.animateFloat(
            initialValue = -6f,
            targetValue = 6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isOnline) 3800 else 5600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "saturn_float_y"
        )
        val spin by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isOnline) 28000 else 48000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "saturn_ring_spin"
        )
        floatOffsetY = bob
        slowSpinDeg = spin
    } else {
        floatOffsetY = 0f
        slowSpinDeg = 0f
    }

    val normalizedDisplayDeg = ((smoothDragAngle % 360f) + 360f) % 360f
    val displayDegInt = if (normalizedDisplayDeg < 1f || normalizedDisplayDeg > 359f) 360 else normalizedDisplayDeg.roundToInt()
    val tiltAngleDeg = -18f + (sin(smoothDragAngle * PI / 180.0).toFloat() * 10f)
    val accentGlow = theme.accent

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = entryScale
                    scaleY = entryScale
                    alpha = entryAlpha
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        dragAngleDeg += dragAmount * 0.65f
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // 1) Dotted tick-mark ring (berputar halus mengikuti drag + drift ambient)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val ringRadius = this.size.minDimension * 0.455f
                val totalTicks = 48
                val baseAngle = slowSpinDeg * 0.25f + smoothDragAngle

                // Lingkaran lintasan super tipis
                drawCircle(
                    color = Color.White.copy(alpha = if (isOnline) 0.10f else 0.06f),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                for (i in 0 until totalTicks) {
                    val angleRad = (baseAngle + i * (360f / totalTicks)) * PI / 180.0
                    val isMajor = i % 4 == 0
                    val dist = ringRadius
                    val x = center.x + (cos(angleRad) * dist).toFloat()
                    val y = center.y + (sin(angleRad) * dist).toFloat()
                    val alpha = if (isMajor) {
                        if (isOnline) 0.56f else 0.30f
                    } else {
                        if (isOnline) 0.22f else 0.12f
                    }
                    drawCircle(
                        color = accentGlow.copy(alpha = alpha),
                        radius = if (isMajor) 1.9.dp.toPx() else 1.15.dp.toPx(),
                        center = Offset(x, y)
                    )
                }

                // Busur highlight kecil di posisi sudut drag aktif
                drawArc(
                    color = accentGlow.copy(alpha = if (isOnline) 0.35f else 0.16f),
                    startAngle = baseAngle - 22f,
                    sweepAngle = 44f,
                    useCenter = false,
                    topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 2) Planet Saturnus melayang lembut di tengah
            Canvas(
                modifier = Modifier
                    .size(size * 0.78f)
                    .graphicsLayer {
                        translationY = floatOffsetY.dp.toPx()
                    }
            ) {
                drawSaturnPlanet(
                    tiltAngleDeg = tiltAngleDeg,
                    isOnline = isOnline,
                    accentTint = accentGlow
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Indikator `< 360° >` di bawah cincin
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint = JarvisTextTertiary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "${displayDegInt}°",
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = JarvisTextTertiary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Emblem Saturnus kecil untuk greeting Chat, avatar AI, dan indikator "sedang berpikir".
 */
@Composable
fun SaturnEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    spinning: Boolean = false
) {
    val reduceMotion = rememberReduceMotion()
    val theme = LocalAndraTheme.current
    val spinDeg = if (spinning && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "saturn_emblem_spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "emblem_deg"
        ).value
    } else 0f

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                rotationZ = spinDeg * 0.25f
            }
    ) {
        drawSaturnPlanet(
            tiltAngleDeg = -20f,
            isOnline = true,
            accentTint = theme.accent,
            compact = true
        )
    }
}

private fun DrawScope.drawSaturnPlanet(
    tiltAngleDeg: Float,
    isOnline: Boolean,
    accentTint: Color,
    compact: Boolean = false
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val center = Offset(cx, cy)
    val planetRadius = size.minDimension * if (compact) 0.27f else 0.26f
    val ringOuterRx = planetRadius * 2.18f
    val ringOuterRy = planetRadius * 0.54f
    val ringInnerRx = planetRadius * 1.44f
    val ringInnerRy = planetRadius * 0.36f
    val glowAlpha = if (isOnline) 1f else 0.62f

    // 0) Kabut halus di belakang/bawah planet
    if (!compact) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SaturnMistGlow.copy(alpha = 0.36f * glowAlpha),
                    accentTint.copy(alpha = 0.06f * glowAlpha),
                    Color.Transparent
                ),
                center = Offset(cx + planetRadius * 0.1f, cy + planetRadius * 0.15f),
                radius = planetRadius * 2.35f
            ),
            radius = planetRadius * 2.35f,
            center = Offset(cx + planetRadius * 0.1f, cy + planetRadius * 0.15f)
        )
    }

    // 1) Setengah BELAKANG cincin Saturnus (sweep 180°..360°)
    rotate(degrees = tiltAngleDeg, pivot = center) {
        drawArc(
            color = SaturnRingOuter.copy(alpha = 0.42f * glowAlpha),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - ringOuterRx * 0.92f, cy - ringOuterRy * 0.92f),
            size = Size(ringOuterRx * 1.84f, ringOuterRy * 1.84f),
            style = Stroke(width = planetRadius * 0.26f)
        )
        drawArc(
            color = SaturnRingGap.copy(alpha = 0.55f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - ringOuterRx * 0.80f, cy - ringOuterRy * 0.80f),
            size = Size(ringOuterRx * 1.60f, ringOuterRy * 1.60f),
            style = Stroke(width = planetRadius * 0.065f)
        )
        drawArc(
            color = SaturnRingInner.copy(alpha = 0.36f * glowAlpha),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - ringInnerRx, cy - ringInnerRy),
            size = Size(ringInnerRx * 2f, ringInnerRy * 2f),
            style = Stroke(width = planetRadius * 0.18f)
        )
    }

    // 2) Bola planet Saturnus dengan atmosfer bergaris & key-light kanan-atas
    val spherePath = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                center = center,
                radius = planetRadius
            )
        )
    }
    clipPath(spherePath) {
        // Dasar bola 3D radial
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SaturnBodyLight.copy(alpha = 0.98f * glowAlpha + 0.02f),
                    SaturnBodyMid.copy(alpha = 0.94f),
                    SaturnBodyBand.copy(alpha = 0.96f),
                    SaturnBodyShadow
                ),
                center = Offset(cx + planetRadius * 0.34f, cy - planetRadius * 0.36f),
                radius = planetRadius * 1.65f
            ),
            radius = planetRadius,
            center = center
        )

        // Pita atmosfer halus sejajar kemiringan cincin
        rotate(degrees = tiltAngleDeg, pivot = center) {
            val bands = listOf(-0.55f to 0.14f, -0.18f to 0.22f, 0.24f to 0.18f, 0.58f to 0.14f)
            bands.forEachIndexed { idx, (yFrac, hFrac) ->
                drawRect(
                    color = if (idx % 2 == 0) Color.White.copy(alpha = 0.12f) else SaturnBodyShadow.copy(alpha = 0.18f),
                    topLeft = Offset(cx - planetRadius * 1.2f, cy + planetRadius * yFrac),
                    size = Size(planetRadius * 2.4f, planetRadius * hFrac)
                )
            }
        }

        // Terminator bayangan halus kiri-bawah
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    SaturnBodyShadow.copy(alpha = 0.52f)
                ),
                start = Offset(cx + planetRadius * 0.2f, cy - planetRadius * 0.3f),
                end = Offset(cx - planetRadius * 0.95f, cy + planetRadius * 0.95f)
            ),
            radius = planetRadius,
            center = center
        )

        // Rim highlight tipis di sisi cahaya studio
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f * glowAlpha),
                    Color.Transparent
                ),
                center = Offset(cx + planetRadius * 0.65f, cy - planetRadius * 0.65f),
                radius = planetRadius * 0.85f
            ),
            radius = planetRadius,
            center = center
        )
    }

    // 3) Setengah DEPAN cincin Saturnus (sweep 0°..180°)
    rotate(degrees = tiltAngleDeg, pivot = center) {
        drawArc(
            color = SaturnRingOuter.copy(alpha = 0.68f * glowAlpha),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - ringOuterRx * 0.92f, cy - ringOuterRy * 0.92f),
            size = Size(ringOuterRx * 1.84f, ringOuterRy * 1.84f),
            style = Stroke(width = planetRadius * 0.25f)
        )
        drawArc(
            color = Color.White.copy(alpha = 0.42f * glowAlpha),
            startAngle = 12f,
            sweepAngle = 156f,
            useCenter = false,
            topLeft = Offset(cx - ringOuterRx * 0.96f, cy - ringOuterRy * 0.96f),
            size = Size(ringOuterRx * 1.92f, ringOuterRy * 1.92f),
            style = Stroke(width = planetRadius * 0.045f, cap = StrokeCap.Round)
        )
        drawArc(
            color = SaturnRingGap.copy(alpha = 0.58f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - ringOuterRx * 0.80f, cy - ringOuterRy * 0.80f),
            size = Size(ringOuterRx * 1.60f, ringOuterRy * 1.60f),
            style = Stroke(width = planetRadius * 0.06f)
        )
        drawArc(
            color = SaturnRingInner.copy(alpha = 0.52f * glowAlpha),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - ringInnerRx, cy - ringInnerRy),
            size = Size(ringInnerRx * 2f, ringInnerRy * 2f),
            style = Stroke(width = planetRadius * 0.16f)
        )
    }
}
