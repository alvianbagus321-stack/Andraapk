package com.example.ui.theme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tingkat intensitas cahaya volumetrik studio & kedalaman kaca.
 */
enum class StudioLightLevel(val label: String, val beamMultiplier: Float, val blurRadiusDp: Float) {
    LOW("Rendah", 0.55f, 0f),
    MEDIUM("Sedang", 1.0f, 10f),
    HIGH("Tinggi", 1.38f, 18f)
}

/**
 * Opsi warna indikator status Online.
 */
enum class OnlineAccentOption(val label: String) {
    EMERALD("Emerald"),
    ICE_BLUE("Ice Blue"),
    WHITE("Monokrom"),
    FOLLOW_ACCENT("Ikuti Aksen")
}

/**
 * Preset atmosfer Slate Studio Liquid Glass yang siap dipilih secara live.
 */
@Immutable
data class AndraThemePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val accentHex: Long,
    val glassOpacity: Float = 0.075f,
    val onlineOption: OnlineAccentOption = OnlineAccentOption.EMERALD
)

object AndraThemePresets {
    val SlateStudio = AndraThemePreset(
        id = "slate_studio",
        name = "Slate Studio",
        subtitle = "Default · Biru sabak sejuk",
        bgTopHex = 0xFF192731,
        bgBottomHex = 0xFF354C5C,
        accentHex = 0xFFF4F7FA,
        glassOpacity = 0.075f,
        onlineOption = OnlineAccentOption.EMERALD
    )

    val ObsidianMono = AndraThemePreset(
        id = "obsidian_mono",
        name = "Obsidian Mono",
        subtitle = "Hitam studio monokrom",
        bgTopHex = 0xFF0A0B0E,
        bgBottomHex = 0xFF181B22,
        accentHex = 0xFFE5E7EB,
        glassOpacity = 0.07f,
        onlineOption = OnlineAccentOption.EMERALD
    )

    val DeepEmerald = AndraThemePreset(
        id = "deep_emerald",
        name = "Deep Emerald",
        subtitle = "Zamrud gelap tenang",
        bgTopHex = 0xFF0F1F1D,
        bgBottomHex = 0xFF1E3E39,
        accentHex = 0xFFD1FAE5,
        glassOpacity = 0.075f,
        onlineOption = OnlineAccentOption.EMERALD
    )

    val MidnightIndigo = AndraThemePreset(
        id = "midnight_indigo",
        name = "Midnight Indigo",
        subtitle = "Nila malam halus",
        bgTopHex = 0xFF11162B,
        bgBottomHex = 0xFF242F59,
        accentHex = 0xFFE0E7FF,
        glassOpacity = 0.08f,
        onlineOption = OnlineAccentOption.ICE_BLUE
    )

    val WarmTitanium = AndraThemePreset(
        id = "warm_titanium",
        name = "Warm Titanium",
        subtitle = "Titanium hangat lembut",
        bgTopHex = 0xFF1E1B18,
        bgBottomHex = 0xFF3D3630,
        accentHex = 0xFFF5E6D3,
        glassOpacity = 0.075f,
        onlineOption = OnlineAccentOption.EMERALD
    )

    val all: List<AndraThemePreset> = listOf(
        SlateStudio,
        ObsidianMono,
        DeepEmerald,
        MidnightIndigo,
        WarmTitanium
    )

    fun byId(id: String): AndraThemePreset = all.firstOrNull { it.id == id } ?: SlateStudio
}

/**
 * Konfigurasi tema persisten milik pengguna.
 */
@Immutable
data class AndraThemeConfig(
    val presetId: String = AndraThemePresets.SlateStudio.id,
    val bgTopColor: Long = AndraThemePresets.SlateStudio.bgTopHex,
    val bgBottomColor: Long = AndraThemePresets.SlateStudio.bgBottomHex,
    val accentColor: Long = AndraThemePresets.SlateStudio.accentHex,
    val glassOpacity: Float = AndraThemePresets.SlateStudio.glassOpacity,
    val lightLevel: StudioLightLevel = StudioLightLevel.MEDIUM,
    val onlineOption: OnlineAccentOption = OnlineAccentOption.EMERALD,
    val reduceMotion: Boolean = false
)

/**
 * Token warna aktif setelah melewati `animateColorAsState` di `MyApplicationTheme`.
 */
@Immutable
data class ResolvedAndraTheme(
    val config: AndraThemeConfig = AndraThemeConfig(),
    val bgTop: Color = SlateBgTop,
    val bgBottom: Color = SlateBgBottom,
    val accent: Color = SlateAccentWhite,
    val accentContent: Color = SlateOnAccentDark,
    val onlineColor: Color = JarvisEmerald,
    val textPrimary: Color = JarvisTextPrimary,
    val textSecondary: Color = JarvisTextSecondary,
    val textTertiary: Color = JarvisTextTertiary,
    val glassFill: Color = Color.White.copy(alpha = 0.075f),
    val glassFillElevated: Color = Color.White.copy(alpha = 0.11f),
    val glassBorder: Color = Color.White.copy(alpha = 0.14f),
    val glassBorderTop: Color = Color.White.copy(alpha = 0.24f),
    val glassOpacity: Float = 0.075f,
    val lightLevel: StudioLightLevel = StudioLightLevel.MEDIUM,
    val reduceMotion: Boolean = false
)

val LocalAndraTheme = compositionLocalOf { ResolvedAndraTheme() }

/**
 * Penyimpanan persisten `SharedPreferences` + `StateFlow` untuk pengaturan Tema & Tampilan.
 */
object ThemeSettingsStore {
    private const val PREFS_NAME = "andra_theme_settings"
    private const val KEY_PRESET_ID = "preset_id"
    private const val KEY_BG_TOP = "bg_top"
    private const val KEY_BG_BOTTOM = "bg_bottom"
    private const val KEY_ACCENT = "accent"
    private const val KEY_GLASS_OPACITY = "glass_opacity"
    private const val KEY_LIGHT_LEVEL = "light_level"
    private const val KEY_ONLINE_OPTION = "online_option"
    private const val KEY_REDUCE_MOTION = "reduce_motion"

    private val _config = MutableStateFlow(AndraThemeConfig())
    val config: StateFlow<AndraThemeConfig> = _config.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val default = AndraThemePresets.SlateStudio
        val lightName = prefs.getString(KEY_LIGHT_LEVEL, StudioLightLevel.MEDIUM.name)
        val onlineName = prefs.getString(KEY_ONLINE_OPTION, OnlineAccentOption.EMERALD.name)
        _config.value = AndraThemeConfig(
            presetId = prefs.getString(KEY_PRESET_ID, default.id) ?: default.id,
            bgTopColor = prefs.getLong(KEY_BG_TOP, default.bgTopHex),
            bgBottomColor = prefs.getLong(KEY_BG_BOTTOM, default.bgBottomHex),
            accentColor = prefs.getLong(KEY_ACCENT, default.accentHex),
            glassOpacity = prefs.getFloat(KEY_GLASS_OPACITY, default.glassOpacity).coerceIn(0.04f, 0.18f),
            lightLevel = StudioLightLevel.entries.firstOrNull { it.name == lightName } ?: StudioLightLevel.MEDIUM,
            onlineOption = OnlineAccentOption.entries.firstOrNull { it.name == onlineName } ?: OnlineAccentOption.EMERALD,
            reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false)
        )
    }

    fun applyPreset(preset: AndraThemePreset) {
        update {
            copy(
                presetId = preset.id,
                bgTopColor = preset.bgTopHex,
                bgBottomColor = preset.bgBottomHex,
                accentColor = preset.accentHex,
                glassOpacity = preset.glassOpacity,
                onlineOption = preset.onlineOption
            )
        }
    }

    fun setAccentColor(color: Color) = update {
        copy(presetId = "custom", accentColor = color.toArgb().toLong() and 0xFFFFFFFFL)
    }

    fun setBgTopColor(color: Color) = update {
        copy(presetId = "custom", bgTopColor = color.toArgb().toLong() and 0xFFFFFFFFL)
    }

    fun setBgBottomColor(color: Color) = update {
        copy(presetId = "custom", bgBottomColor = color.toArgb().toLong() and 0xFFFFFFFFL)
    }

    fun setGlassOpacity(opacity: Float) = update {
        copy(glassOpacity = opacity.coerceIn(0.04f, 0.18f))
    }

    fun setLightLevel(level: StudioLightLevel) = update {
        copy(lightLevel = level)
    }

    fun setOnlineOption(option: OnlineAccentOption) = update {
        copy(onlineOption = option)
    }

    fun setReduceMotion(reduce: Boolean) = update {
        copy(reduceMotion = reduce)
    }

    fun resetToDefault() {
        applyPreset(AndraThemePresets.SlateStudio)
        update {
            copy(
                lightLevel = StudioLightLevel.MEDIUM,
                reduceMotion = false
            )
        }
    }

    private fun update(transform: AndraThemeConfig.() -> AndraThemeConfig) {
        val next = _config.value.transform()
        _config.value = next
        persist(next)
    }

    private fun persist(cfg: AndraThemeConfig) {
        val ctx = appContext ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PRESET_ID, cfg.presetId)
            .putLong(KEY_BG_TOP, cfg.bgTopColor)
            .putLong(KEY_BG_BOTTOM, cfg.bgBottomColor)
            .putLong(KEY_ACCENT, cfg.accentColor)
            .putFloat(KEY_GLASS_OPACITY, cfg.glassOpacity)
            .putString(KEY_LIGHT_LEVEL, cfg.lightLevel.name)
            .putString(KEY_ONLINE_OPTION, cfg.onlineOption.name)
            .putBoolean(KEY_REDUCE_MOTION, cfg.reduceMotion)
            .apply()
    }
}

/** Hitung warna teks kontras tinggi (gelap/terang) di atas warna aksen/tombol. */
fun contrastContentColor(bg: Color): Color {
    val luminance = 0.2126f * bg.red + 0.7152f * bg.green + 0.0722f * bg.blue
    return if (luminance > 0.52f) SlateOnAccentDark else SlateAccentWhite
}

/** Parse hex "#RRGGBB" atau "RRGGBB" menjadi Color. */
fun parseHexColor(raw: String): Color? {
    val clean = raw.trim().removePrefix("#")
    if (clean.length != 6 && clean.length != 8) return null
    val parsed = clean.toLongOrNull(16) ?: return null
    val argb = if (clean.length == 6) 0xFF000000L or parsed else parsed
    return Color(argb)
}

fun Color.toHexString(): String {
    val rgb = this.toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

/** Palet swatch siap pilih di layar Tema & Tampilan. */
val ThemeAccentSwatches: List<Color> = listOf(
    Color(0xFFF4F7FA), // Slate White (Default)
    Color(0xFFE5E7EB), // Obsidian Silver
    Color(0xFFD1FAE5), // Mint Mist
    Color(0xFFE0E7FF), // Ice Indigo
    Color(0xFFF5E6D3), // Warm Titanium
    Color(0xFFBAE6FD), // Sky Frost
    Color(0xFFFDE68A), // Soft Champagne
    Color(0xFFFECDD3)  // Soft Rose
)

val ThemeBackgroundSwatches: List<Color> = listOf(
    Color(0xFF192731), // Slate Top
    Color(0xFF354C5C), // Slate Bottom
    Color(0xFF0A0B0E), // Obsidian Top
    Color(0xFF181B22), // Obsidian Bottom
    Color(0xFF0F1F1D), // Emerald Top
    Color(0xFF1E3E39), // Emerald Bottom
    Color(0xFF11162B), // Indigo Top
    Color(0xFF242F59), // Indigo Bottom
    Color(0xFF1E1B18), // Titanium Top
    Color(0xFF3D3630)  // Titanium Bottom
)
