package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ==========================================================
// SLATE STUDIO FROSTED LIQUID GLASS COLOR TOKENS
// Seluruh warna terpusat di ui/theme/ — nol Color(0xFF...) tersebar di screen.
// ==========================================================

// --- Atmosfer latar Slate Studio default (#192731 -> #354C5C) ---
val SlateBgTop = Color(0xFF192731)
val SlateBgMid = Color(0xFF223340)
val SlateBgBottom = Color(0xFF354C5C)
val SlateAccentWhite = Color(0xFFF4F7FA)
val SlateOnAccentDark = Color(0xFF101820)

val DepthObsidian = SlateBgTop
val CanvasMistTop = SlateBgTop
val CanvasMistMid = SlateBgMid
val CanvasMistBottom = SlateBgBottom
val AmbientOrbSecondary = Color(0xFF8FB4CE)
val AmbientOrbBottom = Color(0xFF4F6C82)

// --- Permukaan kaca asap bertingkat (solid fallback untuk Dialog / M3 & Surface) ---
val JarvisBackground = Color(0xFF18252E)
val JarvisSurface = Color(0xFF22323D)
val JarvisSurfaceVariant = Color(0xFF2A3C49)
val JarvisSurfaceHighlight = Color(0xFF344857)
val JarvisSurfaceElevated = Color(0xFF2E4250)

// --- Translucent Smoked-Glass Tints (Tier-1 Floating Chrome & Tier-2 Frosted Cards) ---
val GlassSurfaceTint = Color(0x14FFFFFF)       // ~8% frosted smoked glass
val GlassElevatedTint = Color(0x1FFFFFFF)      // ~12% elevated pill / control
val GlassChromeTint = Color(0xB81E2E3A)        // Dock & floating composer frosted base
val GlassChromeBottomTint = Color(0xCC16232D)  // Lower edge refraction tint
val GlassUserBubbleTint = Color(0x26FFFFFF)    // Right user bubble frosted highlight
val GlassShadowSoft = Color(0x3D070C12)        // Subtle smoked shadow

// --- Lensa Liquid Glass aktif (kapsul geser di dock bawah & segmented control) ---
val GlassLensTop = Color(0x30FFFFFF)
val GlassLensMid = Color(0x18FFFFFF)
val GlassLensBottom = Color(0x12FFFFFF)
val GlassLensBorder = Color(0x40FFFFFF)

// --- Token Hero Saturnus & Progress Track ---
val DialHaloFill = Color(0x14FFFFFF)
val DialInnerRecess = Color(0x1F101820)
val DialTickDot = Color(0x4DFFFFFF)
val DialTrackBg = Color(0x22FFFFFF)
val SliderTrackBg = Color(0x1AFFFFFF)
val SliderFillStart = Color(0x44FFFFFF)
val SliderFillEnd = Color(0x88FFFFFF)
val IconBadgeSoftBlue = Color(0x1AFFFFFF)

// --- Warna Planet Saturnus (multi-layer procedural studio render) ---
val SaturnBodyLight = Color(0xFFE6EDF2)
val SaturnBodyMid = Color(0xFF9EB0BD)
val SaturnBodyBand = Color(0xFF7B8E9C)
val SaturnBodyShadow = Color(0xFF2D3E4A)
val SaturnRingOuter = Color(0x88D7E2EA)
val SaturnRingInner = Color(0x669FB2BF)
val SaturnRingGap = Color(0x22192731)
val SaturnMistGlow = Color(0x2E8EB1C9)

// --- Kanvas kode & terminal gelap pekat agar sintaks monospace tajam ---
val GlassCodeCanvas = Color(0xCC0D141A)
val GlassCodeHeader = Color(0xFF16212A)
val GlassCodeText = Color(0xFFE8EFF6)
val GlassCodeAccentBlue = Color(0xFF7DD3FC)
val GlassCodeAccentGreen = Color(0xFF34D399)
val GlassInlineCodeBg = Color(0x22FFFFFF)

// --- Hairline borders & specular rim highlights ---
val JarvisBorder = Color(0x24FFFFFF)           // ~14% white hairline
val JarvisBorderStrong = Color(0x3DFFFFFF)     // ~24% strong hairline
val GlassDivider = Color(0x1AFFFFFF)
val GlassRimBright = Color(0x38FFFFFF)         // ~22% top highlight
val GlassRimActive = Color(0x52FFFFFF)
val GlassRimMid = Color(0x1FFFFFFF)
val GlassRimCatch = Color(0x26FFFFFF)
val GlassSheenTop = Color(0x16FFFFFF)

// --- Aksen primer bersih monokrom (tanpa neon biru/ungu) ---
val JarvisCyan = Color(0xFFF4F7FA)
val JarvisCyanDark = Color(0xFFD5DFE8)
val JarvisOnPrimary = Color(0xFF101820)
val JarvisTeal = Color(0xFFB5C5D2)
val AuroraViolet = Color(0xFFD9E3EC)
val AuroraIndigo = Color(0xFF9BB0C0)
val AuroraDeep = Color(0xFF1D2C36)

// --- Warna semantik status (diatur hemat: titik kecil, pill ringkas, border tipis) ---
val JarvisEmerald = Color(0xFF10B981)
val JarvisIceBlue = Color(0xFF60A5FA)
val JarvisAmber = Color(0xFFF59E0B)
val JarvisRed = Color(0xFFE11D48)

// --- Tipografi kontras tinggi di atas kaca asap gelap ---
val JarvisTextPrimary = Color(0xFFF4F7FA)
val JarvisTextSecondary = Color(0xFFB4C2CE)
val JarvisTextTertiary = Color(0xFF7E92A2)

// --- Token Material 3 ColorScheme internal (Dark Slate Studio) ---
val PrimaryContainerDark = Color(0xFF334A59)
val OnPrimaryContainerDark = Color(0xFFF4F7FA)
val SecondaryOnDark = Color(0xFF101820)
val SecondaryContainerOnDark = Color(0xFFF4F7FA)
val TertiaryOnDark = Color(0xFF062519)
val TertiaryContainerDark = Color(0xFF123B2D)
val OnTertiaryContainerDark = Color(0xFFA7F3D0)
val SurfaceContainerLowestDark = Color(0xFF131E26)
val SurfaceContainerLowDark = Color(0xFF1B2933)
val ErrorOnDark = Color(0xFFFFFFFF)
val ErrorContainerDark = Color(0xFF4C1121)
val OnErrorContainerDark = Color(0xFFFECDD3)

// --- Switch monokrom lembut ---
val SwitchTrackOff = Color(0x28FFFFFF)
val SwitchThumbOff = Color(0xFFD0DAE2)
