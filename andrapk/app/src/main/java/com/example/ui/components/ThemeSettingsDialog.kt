package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AndraThemePresets
import com.example.ui.theme.GlassRadius
import com.example.ui.theme.JarvisBorder
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisTextTertiary
import com.example.ui.theme.LocalAndraTheme
import com.example.ui.theme.OnlineAccentOption
import com.example.ui.theme.StudioLightLevel
import com.example.ui.theme.ThemeAccentSwatches
import com.example.ui.theme.ThemeBackgroundSwatches
import com.example.ui.theme.ThemeSettingsStore
import com.example.ui.theme.parseHexColor
import com.example.ui.theme.toHexString
import kotlin.math.roundToInt

/**
 * Dialog/Panel kustomisasi Tema & Tampilan live dengan 5 preset atmosfer,
 * picker hex/swatch, slider glassOpacity, kekuatan cahaya studio, opsi warna status,
 * toggle Kurangi Animasi, dan Reset ke Default (Slate Studio).
 */
@Composable
fun ThemeSettingsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cfg by ThemeSettingsStore.config.collectAsStateWithLifecycle()
    val theme = LocalAndraTheme.current

    var accentHexInput by remember(cfg.accentColor) { mutableStateOf(Color(cfg.accentColor).toHexString()) }
    var bgTopHexInput by remember(cfg.bgTopColor) { mutableStateOf(Color(cfg.bgTopColor).toHexString()) }
    var bgBottomHexInput by remember(cfg.bgBottomColor) { mutableStateOf(Color(cfg.bgBottomColor).toHexString()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 28.dp),
            shape = RoundedCornerShape(GlassRadius.CardLarge),
            color = JarvisSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tema & Tampilan",
                            color = JarvisTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Perubahan langsung terlihat & tersimpan otomatis",
                            color = JarvisTextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = JarvisTextSecondary
                        )
                    }
                }

                HorizontalDivider(color = JarvisBorder, thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1) 5 Preset Atmosfer
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Preset Atmosfer",
                            color = JarvisTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        AndraThemePresets.all.forEach { preset ->
                            val isSelected = cfg.presetId == preset.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(GlassRadius.Control))
                                    .background(if (isSelected) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.05f))
                                    .border(
                                        1.dp,
                                        if (isSelected) theme.accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.11f),
                                        RoundedCornerShape(GlassRadius.Control)
                                    )
                                    .clickable { ThemeSettingsStore.applyPreset(preset) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(preset.bgTopHex), Color(preset.bgBottomHex))
                                            )
                                        )
                                        .border(1.5.dp, Color(preset.accentHex).copy(alpha = 0.7f), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.name,
                                        color = JarvisTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        color = JarvisTextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Aktif",
                                        tint = theme.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = JarvisBorder, thickness = 1.dp)

                    // 2) Warna Aksen Utama
                    ColorPickerBlock(
                        title = "Warna Aksen Utama",
                        selectedColor = Color(cfg.accentColor),
                        swatches = ThemeAccentSwatches,
                        hexValue = accentHexInput,
                        onHexChange = { raw ->
                            accentHexInput = raw
                            parseHexColor(raw)?.let { ThemeSettingsStore.setAccentColor(it) }
                        },
                        onPickSwatch = { c ->
                            accentHexInput = c.toHexString()
                            ThemeSettingsStore.setAccentColor(c)
                        }
                    )

                    // 3) Warna Latar Atas & Bawah
                    ColorPickerBlock(
                        title = "Latar Atas (Gradient Start)",
                        selectedColor = Color(cfg.bgTopColor),
                        swatches = ThemeBackgroundSwatches,
                        hexValue = bgTopHexInput,
                        onHexChange = { raw ->
                            bgTopHexInput = raw
                            parseHexColor(raw)?.let { ThemeSettingsStore.setBgTopColor(it) }
                        },
                        onPickSwatch = { c ->
                            bgTopHexInput = c.toHexString()
                            ThemeSettingsStore.setBgTopColor(c)
                        }
                    )

                    ColorPickerBlock(
                        title = "Latar Bawah (Gradient End)",
                        selectedColor = Color(cfg.bgBottomColor),
                        swatches = ThemeBackgroundSwatches,
                        hexValue = bgBottomHexInput,
                        onHexChange = { raw ->
                            bgBottomHexInput = raw
                            parseHexColor(raw)?.let { ThemeSettingsStore.setBgBottomColor(it) }
                        },
                        onPickSwatch = { c ->
                            bgBottomHexInput = c.toHexString()
                            ThemeSettingsStore.setBgBottomColor(c)
                        }
                    )

                    HorizontalDivider(color = JarvisBorder, thickness = 1.dp)

                    // 4) Intensitas Kaca (4% - 18%)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Intensitas Kaca",
                                color = JarvisTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${(cfg.glassOpacity * 100f).roundToInt()}%",
                                color = JarvisTextSecondary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Slider(
                            value = cfg.glassOpacity,
                            onValueChange = { ThemeSettingsStore.setGlassOpacity(it) },
                            valueRange = 0.04f..0.18f,
                            colors = SliderDefaults.colors(
                                thumbColor = theme.accent,
                                activeTrackColor = theme.accent.copy(alpha = 0.85f),
                                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                            )
                        )
                    }

                    // 5) Kekuatan Cahaya Studio & Efek Blur
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Cahaya Studio & Efek Blur",
                            color = JarvisTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LiquidSegmentedControl(
                            options = StudioLightLevel.entries.map { it.label },
                            selectedIndex = StudioLightLevel.entries.indexOf(cfg.lightLevel),
                            onSelect = { idx ->
                                ThemeSettingsStore.setLightLevel(StudioLightLevel.entries[idx])
                            }
                        )
                    }

                    // 6) Warna Aksen Status Online
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Warna Status Online",
                            color = JarvisTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LiquidSegmentedControl(
                            options = OnlineAccentOption.entries.map {
                                when (it) {
                                    OnlineAccentOption.EMERALD -> "Emerald"
                                    OnlineAccentOption.ICE_BLUE -> "Ice Blue"
                                    OnlineAccentOption.WHITE -> "Putih"
                                    OnlineAccentOption.FOLLOW_ACCENT -> "Aksen"
                                }
                            },
                            selectedIndex = OnlineAccentOption.entries.indexOf(cfg.onlineOption),
                            onSelect = { idx ->
                                ThemeSettingsStore.setOnlineOption(OnlineAccentOption.entries[idx])
                            }
                        )
                    }

                    // 7) Kurangi Animasi
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(GlassRadius.Control))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(GlassRadius.Control))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kurangi Animasi",
                                color = JarvisTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Matikan gerakan mengambang & shimmer untuk hemat daya",
                                color = JarvisTextTertiary,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        SlateSwitch(
                            checked = cfg.reduceMotion,
                            onCheckedChange = { ThemeSettingsStore.setReduceMotion(it) }
                        )
                    }

                    // 8) Reset & Selesai
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SlateSecondaryButton(
                            text = "Reset Default",
                            icon = Icons.Default.RestartAlt,
                            onClick = {
                                ThemeSettingsStore.resetToDefault()
                                Toast.makeText(context, "Tema dikembalikan ke Slate Studio", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SlatePrimaryButton(
                            text = "Selesai",
                            onClick = onDismiss,
                            modifier = Modifier.weight(0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorPickerBlock(
    title: String,
    selectedColor: Color,
    swatches: List<Color>,
    hexValue: String,
    onHexChange: (String) -> Unit,
    onPickSwatch: (Color) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                color = JarvisTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = selectedColor.toHexString(),
                color = JarvisTextSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.forEach { swatch ->
                val active = swatch.toHexString() == selectedColor.toHexString()
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (active) 2.2.dp else 1.dp,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape
                        )
                        .clickable { onPickSwatch(swatch) }
                )
            }
        }
        OutlinedTextField(
            value = hexValue,
            onValueChange = onHexChange,
            singleLine = true,
            label = { Text("Kode Hex (contoh #192731)", fontSize = 11.sp) },
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                color = JarvisTextPrimary
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(GlassRadius.Small),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.White.copy(alpha = 0.36f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                focusedTextColor = JarvisTextPrimary,
                unfocusedTextColor = JarvisTextPrimary,
                focusedLabelColor = JarvisTextSecondary,
                unfocusedLabelColor = JarvisTextTertiary
            )
        )
    }
}
