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
    val border: Color
)

val ObsidianSlateSkin = CalcSkinPalette(
    mode = CalcSkinMode.OBSIDIAN_SLATE,
    isDark = true,
    background = Color(0xFF11151B),
    surface = Color(0xFF181E27),
    displaySurface = Color(0xFF181F29),
    keyNumber = Color(0xFF1F2733),
    keyFunction = Color(0xFF2B3442),
    keySci = Color(0xFF1B232E),
    keyOperator = Color(0xFF1A3A4A),
    keyOperatorText = Color(0xFF56CCF2),
    keyEquals = Color(0xFF0FA3B1),
    keyEqualsText = Color(0xFF05181C),
    textPrimary = Color(0xFFF3F6FA),
    textSecondary = Color(0xFF8C99AB),
    danger = Color(0xFFFF7A7A),
    border = Color(0xFF26303D)
)

val PureTitaniumSkin = CalcSkinPalette(
    mode = CalcSkinMode.PURE_TITANIUM,
    isDark = false,
    background = Color(0xFFF3F4F6),
    surface = Color(0xFFFFFFFF),
    displaySurface = Color(0xFFFFFFFF),
    keyNumber = Color(0xFFFFFFFF),
    keyFunction = Color(0xFFE5E7EB),
    keySci = Color(0xFFECEEF2),
    keyOperator = Color(0xFFFFEDE5),
    keyOperatorText = Color(0xFFC2410C),
    keyEquals = Color(0xFFEA580C),
    keyEqualsText = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF18181B),
    textSecondary = Color(0xFF6B7280),
    danger = Color(0xFFDC2626),
    border = Color(0xFFE5E7EB)
)

fun calcSkinFor(mode: CalcSkinMode): CalcSkinPalette =
    if (mode == CalcSkinMode.PURE_TITANIUM) PureTitaniumSkin else ObsidianSlateSkin
