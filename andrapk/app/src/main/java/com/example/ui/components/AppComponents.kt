package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GlassRadius
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisRed
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisTextTertiary
import com.example.ui.theme.LocalAndraTheme
import com.example.ui.theme.SwitchThumbOff
import com.example.ui.theme.SwitchTrackOff
import com.example.ui.theme.TactileSpring
import com.example.ui.theme.ambientDepth
import com.example.ui.theme.pressScale
import com.example.ui.theme.rememberPressScale
import com.example.ui.theme.rememberReduceMotion
import com.example.ui.theme.specularGlass

/**
 * Komponen bersama Slate Studio Frosted Smoked-Glass — 60fps.
 */

@Composable
fun AuroraBackdrop(
    isOnline: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .ambientDepth(isOnline = isOnline)
    ) {
        content()
    }
}

/**
 * Kartu kaca asap Tier-2 (0ms biaya blur, hairline border 1.dp, highlight atas tipis).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    cornerRadius: Dp = GlassRadius.Card,
    accentBrush: Brush? = null,
    borderColor: Color? = null,
    active: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .specularGlass(
                cornerRadius = cornerRadius,
                active = active,
                rimBrush = accentBrush,
                fillColor = containerColor,
                borderColor = borderColor
            )
    ) {
        content()
    }
}

/**
 * Tombol ikon kaca asap bundar/squircle untuk header & aksi cepat.
 */
@Composable
fun CeramicCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 18.dp,
    cornerRadius: Dp = 12.dp,
    active: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interactionSource, pressedScale = 0.93f)

    Box(
        modifier = modifier
            .size(size)
            .pressScale(scale)
            .clip(RoundedCornerShape(cornerRadius))
            .specularGlass(
                cornerRadius = cornerRadius,
                active = active
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Toggle switch monokrom ramping ala Slate Studio (putih saat ON, slate transparan saat OFF).
 */
@Composable
fun SlateSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val theme = LocalAndraTheme.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val trackWidth = 44.dp
    val trackHeight = 26.dp
    val thumbSize = 20.dp
    val pad = 3.dp

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - pad else pad,
        animationSpec = if (reduceMotion) tween(0) else androidx.compose.animation.core.spring(
            dampingRatio = 0.72f,
            stiffness = 440f
        ),
        label = "slate_switch_thumb"
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) theme.accent.copy(alpha = 0.34f) else SwitchTrackOff,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "slate_switch_track"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) theme.accent else SwitchThumbOff,
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "slate_switch_knob"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) theme.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "slate_switch_border"
    )

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .clip(CircleShape)
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.5f))
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (enabled) thumbColor else thumbColor.copy(alpha = 0.5f))
        )
    }
}

/**
 * Tombol aksi utama solid putih (#F4F7FA / warna aksen) dengan teks gelap (#101820).
 */
@Composable
fun SlatePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 44.dp
) {
    val theme = LocalAndraTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interactionSource, pressedScale = 0.96f)

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = height)
            .pressScale(scale),
        shape = RoundedCornerShape(GlassRadius.Button),
        colors = ButtonDefaults.buttonColors(
            containerColor = theme.accent,
            contentColor = theme.accentContent,
            disabledContainerColor = theme.accent.copy(alpha = 0.25f),
            disabledContentColor = JarvisTextTertiary
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tombol sekunder outlined frosted glass.
 */
@Composable
fun SlateSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = JarvisTextPrimary,
    borderColor: Color = Color.White.copy(alpha = 0.16f),
    enabled: Boolean = true,
    height: Dp = 44.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale by rememberPressScale(interactionSource, pressedScale = 0.96f)

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = height)
            .pressScale(scale),
        shape = RoundedCornerShape(GlassRadius.Button),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White.copy(alpha = 0.06f),
            contentColor = tint
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Segmented control kaca dengan sliding glass pill indicator (spring physics).
 * Mendukung aksen border rose tipis (mis. saat `Full Access` aktif).
 */
@Composable
fun LiquidSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dangerIndex: Int = -1,
    height: Dp = 38.dp
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    val count = options.size.coerceAtLeast(1)
    val safeIndex = selectedIndex.coerceIn(0, count - 1)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(GlassRadius.Control))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(GlassRadius.Control))
            .padding(3.dp)
    ) {
        val slotWidth = maxWidth / count
        val indicatorOffset by animateDpAsState(
            targetValue = slotWidth * safeIndex,
            animationSpec = if (reduceMotion) tween(0) else androidx.compose.animation.core.spring(
                dampingRatio = 0.72f,
                stiffness = 380f
            ),
            label = "seg_indicator_x"
        )
        val isDangerSelected = safeIndex == dangerIndex
        val indicatorBorder by animateColorAsState(
            targetValue = if (isDangerSelected) JarvisRed.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.28f),
            animationSpec = tween(if (reduceMotion) 0 else 180),
            label = "seg_indicator_border"
        )
        val indicatorFill by animateColorAsState(
            targetValue = if (isDangerSelected) JarvisRed.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.16f),
            animationSpec = tween(if (reduceMotion) 0 else 180),
            label = "seg_indicator_fill"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(slotWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(GlassRadius.Control - 3.dp))
                .background(indicatorFill)
                .border(1.dp, indicatorBorder, RoundedCornerShape(GlassRadius.Control - 3.dp))
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val isSelected = index == safeIndex
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) JarvisTextPrimary else JarvisTextSecondary,
                    animationSpec = tween(if (reduceMotion) 0 else 150),
                    label = "seg_text_color"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(GlassRadius.Control - 3.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (index != safeIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(index)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Pill status Online/Offline dengan expanding radar pulse ring saat aktif.
 */
@Composable
fun PulsingOnlinePill(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    onlineText: String = "Online",
    offlineText: String = "Offline",
    onClick: (() -> Unit)? = null
) {
    val theme = LocalAndraTheme.current
    val reduceMotion = rememberReduceMotion()
    val dotColor by animateColorAsState(
        targetValue = if (isOnline) theme.onlineColor else JarvisTextSecondary.copy(alpha = 0.65f),
        animationSpec = tween(if (reduceMotion) 0 else 280),
        label = "online_dot_color"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isOnline) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.06f),
        animationSpec = tween(if (reduceMotion) 0 else 280),
        label = "online_bg_color"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isOnline) theme.onlineColor.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.14f),
        animationSpec = tween(if (reduceMotion) 0 else 280),
        label = "online_border_color"
    )

    val pulseProgress = if (isOnline && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "online_radar_pulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_ring"
        ).value
    } else 0f

    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ) else Modifier
        ),
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .drawBehind {
                        if (isOnline && !reduceMotion) {
                            val r = (size.minDimension * 0.25f) + (size.minDimension * 0.52f) * pulseProgress
                            drawCircle(
                                color = dotColor.copy(alpha = (1f - pulseProgress) * 0.55f),
                                radius = r
                            )
                        }
                        drawCircle(
                            color = dotColor,
                            radius = 3.5.dp.toPx()
                        )
                    }
            )
            Text(
                text = if (isOnline) onlineText else offlineText,
                color = if (isOnline) JarvisTextPrimary else JarvisTextSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accent: Color = JarvisCyan,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = JarvisTextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = JarvisTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = JarvisEmerald
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (active) activeColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            1.dp,
            if (active) activeColor.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.14f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (active) activeColor else JarvisTextSecondary.copy(alpha = 0.55f))
            )
            Text(
                text = text,
                color = if (active) JarvisTextPrimary else JarvisTextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.1.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusDot(
    active: Boolean,
    modifier: Modifier = Modifier,
    activeColor: Color = JarvisEmerald,
    inactiveColor: Color = JarvisAmber,
    size: Dp = 7.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) activeColor else inactiveColor)
    )
}

@Composable
fun AppLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        SaturnEmblem(size = size, spinning = false)
    }
}

@Composable
fun MetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
    accent: Color = JarvisCyan
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = GlassRadius.Card
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    color = JarvisTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                color = JarvisTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = detail,
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
