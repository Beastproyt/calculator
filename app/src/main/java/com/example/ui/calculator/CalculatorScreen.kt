package com.example.ui.calculator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CalcSkinMode
import com.example.ui.calculator.tools.FinancePanel
import com.example.ui.calculator.tools.HealthAndDatePanel
import com.example.ui.calculator.tools.ProgrammerPanel
import com.example.ui.calculator.tools.UnitConverterPanel
import com.example.ui.theme.CalcSkinPalette
import com.example.ui.theme.ObsidianSlateSkin
import com.example.ui.theme.PureTitaniumSkin
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.calcSkinFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    viewModel: CalculatorViewModel,
    skinMode: CalcSkinMode,
    hapticsEnabled: Boolean,
    onSelectSkin: (CalcSkinMode) -> Unit,
    onUnlockVault: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val skin = calcSkinFor(skinMode)
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        viewModel.unlockEvents.collect {
            onUnlockVault()
        }
    }

    fun tap() {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(skin.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            // Innocent Top Header: title + skin picker + history tape
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Calculator",
                    style = MaterialTheme.typography.titleMedium,
                    color = skin.textSecondary,
                    fontFamily = SpaceGroteskFamily,
                    modifier = Modifier.padding(start = 4.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.onToggleSkinSheet(true) },
                        modifier = Modifier.testTag("calc_skin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Calculator theme",
                            tint = skin.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    if (state.activeMode == CalcMode.BASIC || state.activeMode == CalcMode.SCIENTIFIC) {
                        IconButton(
                            onClick = { viewModel.onToggleHistorySheet(true) },
                            modifier = Modifier.testTag("calc_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Calculation history",
                                tint = skin.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Mode switcher pill strip (Basic, Scientific, Convert, Finance, Coder, Health)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(CalcMode.entries, key = { it.name }) { mode ->
                    val active = mode == state.activeMode
                    Surface(
                        color = if (active) skin.keyEquals else skin.keyFunction,
                        shape = RoundedCornerShape(50),
                        border = if (!skin.isDark && !active) BorderStroke(1.dp, skin.border) else null,
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                tap()
                                viewModel.setMode(mode)
                            }
                            .testTag("calc_mode_${mode.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) skin.keyEqualsText else skin.textPrimary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Main active mode surface
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.activeMode) {
                    CalcMode.BASIC -> BasicOrScientificContent(
                        state = state,
                        skin = skin,
                        scientific = false,
                        viewModel = viewModel,
                        onTap = ::tap
                    )
                    CalcMode.SCIENTIFIC -> BasicOrScientificContent(
                        state = state,
                        skin = skin,
                        scientific = true,
                        viewModel = viewModel,
                        onTap = ::tap
                    )
                    CalcMode.CONVERTER -> UnitConverterPanel(skin)
                    CalcMode.FINANCE -> FinancePanel(skin)
                    CalcMode.PROGRAMMER -> ProgrammerPanel(skin)
                    CalcMode.HEALTH -> HealthAndDatePanel(skin)
                }
            }
        }
    }

    // History Tape Modal Sheet
    if (state.showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.onToggleHistorySheet(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = skin.surface,
            contentColor = skin.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("History", style = MaterialTheme.typography.titleLarge, color = skin.textPrimary)
                    if (state.history.isNotEmpty()) {
                        TextButton(onClick = { viewModel.onClearHistory() }) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = skin.danger, modifier = Modifier.size(18.dp))
                            Text(" Clear", color = skin.danger)
                        }
                    }
                }
                HorizontalDivider(color = skin.border, modifier = Modifier.padding(vertical = 8.dp))
                if (state.history.isEmpty()) {
                    Text(
                        text = "No calculations yet.",
                        color = skin.textSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.history) { entry ->
                            Surface(
                                color = skin.keyNumber,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, skin.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.onPickHistoryEntry(entry) }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(entry.expression, color = skin.textSecondary, fontSize = 14.sp, fontFamily = SpaceGroteskFamily)
                                    Text(
                                        "= ${entry.result}",
                                        color = skin.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = SpaceGroteskFamily
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 2-Skin Calculator Theme Picker Sheet
    if (state.showSkinSheet) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.onToggleSkinSheet(false) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = skin.surface,
            contentColor = skin.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Calculator Style", style = MaterialTheme.typography.titleLarge, color = skin.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CalcSkinPreviewCard(
                        palette = ObsidianSlateSkin,
                        selected = skinMode == CalcSkinMode.OBSIDIAN_SLATE,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_skin_obsidian")
                    ) {
                        onSelectSkin(CalcSkinMode.OBSIDIAN_SLATE)
                        viewModel.onToggleSkinSheet(false)
                    }
                    CalcSkinPreviewCard(
                        palette = PureTitaniumSkin,
                        selected = skinMode == CalcSkinMode.PURE_TITANIUM,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("calc_skin_titanium")
                    ) {
                        onSelectSkin(CalcSkinMode.PURE_TITANIUM)
                        viewModel.onToggleSkinSheet(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun BasicOrScientificContent(
    state: CalculatorUiState,
    skin: CalcSkinPalette,
    scientific: Boolean,
    viewModel: CalculatorViewModel,
    onTap: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Zero-lag display panel (no crossfade delay on rapid digit taps)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (scientific) 0.72f else 1f)
                .padding(bottom = 10.dp),
            shape = RoundedCornerShape(26.dp),
            color = skin.displaySurface,
            border = BorderStroke(1.dp, skin.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Bottom
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (scientific) {
                        Surface(
                            color = skin.keyFunction,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (state.isDegrees) "DEG" else "RAD",
                                color = skin.keyOperatorText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    if (state.hasMemory) {
                        Surface(
                            color = skin.keyOperator,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "M",
                                color = skin.keyOperatorText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (state.lastExpression.isNotEmpty() && state.hasEvaluated) {
                    Text(
                        text = state.lastExpression,
                        color = skin.textSecondary,
                        fontSize = 16.sp,
                        fontFamily = SpaceGroteskFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                val shownText = state.expression.ifEmpty { "0" }
                val dynamicSize = when {
                    shownText.length <= 8 -> if (scientific) 44.sp else 54.sp
                    shownText.length <= 13 -> if (scientific) 34.sp else 40.sp
                    shownText.length <= 19 -> 26.sp
                    else -> 21.sp
                }

                Text(
                    text = shownText,
                    color = if (shownText == "Error") skin.danger else skin.textPrimary,
                    fontSize = dynamicSize,
                    lineHeight = dynamicSize * 1.1f,
                    fontWeight = FontWeight.Medium,
                    fontFamily = SpaceGroteskFamily,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calc_display_text")
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = state.previewResult.ifEmpty { " " },
                    color = skin.textSecondary,
                    fontSize = 20.sp,
                    fontFamily = SpaceGroteskFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Scientific Drawer Rows
        if (scientific) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    SciKey(if (state.isDegrees) "DEG" else "RAD", skin, Modifier.weight(1f), active = true) {
                        onTap(); viewModel.onToggleDegrees()
                    }
                    SciKey("INV", skin, Modifier.weight(1f), active = state.isInverseTrig) {
                        onTap(); viewModel.onToggleInverseTrig()
                    }
                    SciKey("MC", skin, Modifier.weight(1f)) { onTap(); viewModel.onMemoryClear() }
                    SciKey("MR", skin, Modifier.weight(1f)) { onTap(); viewModel.onMemoryRecall() }
                    SciKey("M+", skin, Modifier.weight(1f)) { onTap(); viewModel.onMemoryAdd(false) }
                    SciKey("M−", skin, Modifier.weight(1f)) { onTap(); viewModel.onMemoryAdd(true) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    val sinLabel = if (state.isInverseTrig) "sin⁻¹" else "sin"
                    val cosLabel = if (state.isInverseTrig) "cos⁻¹" else "cos"
                    val tanLabel = if (state.isInverseTrig) "tan⁻¹" else "tan"
                    SciKey(sinLabel, skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("$sinLabel(") }
                    SciKey(cosLabel, skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("$cosLabel(") }
                    SciKey(tanLabel, skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("$tanLabel(") }
                    SciKey("ln", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("ln(") }
                    SciKey("log", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("log(") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    SciKey("√", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("√(") }
                    SciKey("x²", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("^2") }
                    SciKey("xʸ", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("^") }
                    SciKey("π", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("π") }
                    SciKey("e", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("e") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    SciKey("(", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("(") }
                    SciKey(")", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken(")") }
                    SciKey("n!", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("!") }
                    SciKey("1/x", skin, Modifier.weight(1f)) { onTap(); viewModel.onReciprocal() }
                    SciKey("x³", skin, Modifier.weight(1f)) { onTap(); viewModel.onToken("^3") }
                }
            }
        }

        // Core 5x4 Keypad Grid
        val keyHeight = if (scientific) 56.dp else 72.dp
        val gap = if (scientific) 7.dp else 10.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("AC", skin.keyFunction, skin.danger, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_ac")) {
                    onTap(); viewModel.onClear()
                }
                CalcKey("%", skin.keyFunction, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_percent")) {
                    onTap(); viewModel.onPercent()
                }
                CalcIconKey(
                    Icons.AutoMirrored.Rounded.Backspace, "Backspace",
                    skin.keyFunction, skin.textPrimary, skin, keyHeight,
                    Modifier.weight(1f).testTag("calc_key_backspace")
                ) {
                    onTap(); viewModel.onBackspace()
                }
                CalcKey("÷", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_div")) {
                    onTap(); viewModel.onOperator("÷")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("7", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_7")) {
                    onTap(); viewModel.onDigit("7")
                }
                CalcKey("8", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_8")) {
                    onTap(); viewModel.onDigit("8")
                }
                CalcKey("9", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_9")) {
                    onTap(); viewModel.onDigit("9")
                }
                CalcKey("×", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_mul")) {
                    onTap(); viewModel.onOperator("×")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("4", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_4")) {
                    onTap(); viewModel.onDigit("4")
                }
                CalcKey("5", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_5")) {
                    onTap(); viewModel.onDigit("5")
                }
                CalcKey("6", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_6")) {
                    onTap(); viewModel.onDigit("6")
                }
                CalcKey("−", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_sub")) {
                    onTap(); viewModel.onOperator("−")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("1", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_1")) {
                    onTap(); viewModel.onDigit("1")
                }
                CalcKey("2", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_2")) {
                    onTap(); viewModel.onDigit("2")
                }
                CalcKey("3", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_3")) {
                    onTap(); viewModel.onDigit("3")
                }
                CalcKey("+", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_add")) {
                    onTap(); viewModel.onOperator("+")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CalcKey("+/−", skin.keyFunction, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_sign"), fontSize = 19.sp) {
                    onTap(); viewModel.onToggleSign()
                }
                CalcKey("0", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_0")) {
                    onTap(); viewModel.onDigit("0")
                }
                CalcKey(".", skin.keyNumber, skin.textPrimary, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_dot")) {
                    onTap(); viewModel.onDecimal()
                }
                CalcKey("=", skin.keyEquals, skin.keyEqualsText, skin, keyHeight, Modifier.weight(1f).testTag("calc_key_equals"), fontSize = 28.sp) {
                    onTap(); viewModel.onEquals()
                }
            }
        }
    }
}

@Composable
private fun SciKey(
    label: String,
    skin: CalcSkinPalette,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (active) skin.keyOperator else skin.keySci,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, skin.border)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (active) skin.keyOperatorText else skin.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = SpaceGroteskFamily
            )
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    background: Color,
    contentColor: Color,
    skin: CalcSkinPalette,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 25.sp,
    onClick: () -> Unit
) {
    val showBorder = !skin.isDark && background == skin.keyNumber
    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = background,
        shape = RoundedCornerShape(20.dp),
        border = if (showBorder) BorderStroke(1.dp, skin.border) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = contentColor,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                fontFamily = SpaceGroteskFamily
            )
        }
    }
}

@Composable
private fun CalcIconKey(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    skin: CalcSkinPalette,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = background,
        shape = RoundedCornerShape(20.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
private fun CalcSkinPreviewCard(
    palette: CalcSkinPalette,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = palette.background,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) palette.keyEquals else palette.border)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(8.dp)).background(palette.keyNumber))
                Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(8.dp)).background(palette.keyOperator))
                Box(Modifier.weight(1f).height(24.dp).clip(RoundedCornerShape(8.dp)).background(palette.keyEquals))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(palette.mode.displayName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(palette.mode.subtitle, color = palette.textSecondary, fontSize = 11.sp)
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(palette.keyEquals),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Check, "Selected", tint = palette.keyEqualsText, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}
