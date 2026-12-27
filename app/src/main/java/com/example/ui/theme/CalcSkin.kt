package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.data.local.CalcSkinMode

@Immutable
data class CalcSkinPalette(
    val mode: CalcSkinMode,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val displaySurface: Color,
    val keyNumber: Color,
    val keyFunction: Color,
    val keySci: Color,
    val keyOperator: Color,
    val keyOperatorText: Color,
    val keyEquals: Color,
    val keyEqualsText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val danger: Color,
    val border: Color,
    val backgroundTop: Color = background,
    val backgroundBottom: Color = background,
    val displaySurfaceTop: Color = displaySurface,
    val displaySurfaceBottom: Color = displaySurface,
    val displayRim: Color = border,
    val keyEqualsEnd: Color = keyEquals,
    val keyHighlight: Color = Color.White.copy(alpha = 0.08f)
)

val ObsidianSlateSkin = CalcSkinPalette(
    mode = CalcSkinMode.OBSIDIAN_SLATE,
    isDark = true,
    background = Color(0xFF0C1016),
    surface = Color(0xFF151C25),
    displaySurface = Color(0xFF141B24),
    keyNumber = Color(0xFF1D2531),
    keyFunction = Color(0xFF283241),
    keySci = Color(0xFF18202B),
    keyOperator = Color(0xFF153445),
    keyOperatorText = Color(0xFF67D7F7),
    keyEquals = Color(0xFF12B8A6),
    keyEqualsText = Color(0xFF041C1B),
    textPrimary = Color(0xFFF5F7FB),
    textSecondary = Color(0xFF8C9AB0),
    danger = Color(0xFFFF7B89),
    border = Color(0xFF273242),
    backgroundTop = Color(0xFF090C11),
    backgroundBottom = Color(0xFF121822),
    displaySurfaceTop = Color(0xFF131A24),
    displaySurfaceBottom = Color(0xFF19222E),
    displayRim = Color(0xFF2D3A4D),
    keyEqualsEnd = Color(0xFF06B6D4),
    keyHighlight = Color.White.copy(alpha = 0.08f)
)

val PureTitaniumSkin = CalcSkinPalette(
    mode = CalcSkinMode.PURE_TITANIUM,
    isDark = false,
    background = Color(0xFFF1F3F6),
    surface = Color(0xFFFFFFFF),
    displaySurface = Color(0xFFFFFFFF),
    keyNumber = Color(0xFFFFFFFF),
    keyFunction = Color(0xFFE3E7EE),
    keySci = Color(0xFFEBEFF5),
    keyOperator = Color(0xFFFFEFE6),
    keyOperatorText = Color(0xFFC2410C),
    keyEquals = Color(0xFFF97316),
    keyEqualsText = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF14161B),
    textSecondary = Color(0xFF647082),
    danger = Color(0xFFDC2626),
    border = Color(0xFFDDE2EA),
    backgroundTop = Color(0xFFECEFF4),
    backgroundBottom = Color(0xFFF8F9FB),
    displaySurfaceTop = Color(0xFFFFFFFF),
    displaySurfaceBottom = Color(0xFFF7F9FC),
    displayRim = Color(0xFFD4DBE6),
    keyEqualsEnd = Color(0xFFEA580C),
    keyHighlight = Color.Black.copy(alpha = 0.05f)
)

fun calcSkinFor(mode: CalcSkinMode): CalcSkinPalette =
    if (mode == CalcSkinMode.PURE_TITANIUM) PureTitaniumSkin else ObsidianSlateSkin
