package com.example.ui.calculator

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.ContentCopy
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import kotlinx.coroutines.delay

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
            .background(
                Brush.verticalGradient(listOf(skin.backgroundTop, skin.backgroundBottom))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            // Flagship Minimal Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(skin.keyEquals)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Calculator",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = skin.textPrimary,
                        fontFamily = SpaceGroteskFamily
                    )
                }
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
                            Box {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = "Calculation history",
                                    tint = skin.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (state.history.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(skin.keyEquals)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mode Switcher Strip (with 48dp accessible touch targets)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(CalcMode.entries, key = { it.name }) { mode ->
                    val active = mode == state.activeMode
                    val pillColor by animateColorAsState(
                        targetValue = if (active) skin.keyEquals else skin.keySci,
                        label = "mode_pill_bg"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (active) skin.keyEqualsText else skin.textSecondary,
                        label = "mode_pill_fg"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillColor)
                            .border(
                                width = 1.dp,
                                color = if (active) skin.keyEqualsEnd else skin.border,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable {
                                tap()
                                viewModel.setMode(mode)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("calc_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Active Calculator Mode Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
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
                                shape = RoundedCornerShape(16.dp),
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
                                    Text(
                                        text = entry.expression,
                                        color = skin.textSecondary,
                                        fontSize = 14.sp,
                                        style = TextStyle(
                                            fontFamily = SpaceGroteskFamily,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                    Text(
                                        text = "= ${entry.result}",
                                        color = skin.textPrimary,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        style = TextStyle(
                                            fontFamily = SpaceGroteskFamily,
                                            fontFeatureSettings = "tnum"
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dual Hardware Skin Picker Sheet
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BasicOrScientificContent(
    state: CalculatorUiState,
    skin: CalcSkinPalette,
    scientific: Boolean,
    viewModel: CalculatorViewModel,
    onTap: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            delay(1400L)
            copiedNotice = false
        }
    }

    // Container-driven proportional layout ensures crisp fit across every screen size (compact, tall, foldable, tablet)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val totalH = maxHeight
        val isCompactH = totalH < 580.dp

        val gap: Dp = if (scientific) {
            if (isCompactH) 5.dp else 7.dp
        } else {
            if (isCompactH) 8.dp else 10.dp
        }
        val sciGap: Dp = if (isCompactH) 5.dp else 6.dp
        val sciKeyHeight: Dp = if (isCompactH) 40.dp else 46.dp
        val minDisplayH: Dp = if (scientific) {
            if (isCompactH) 104.dp else 128.dp
        } else {
            if (isCompactH) 140.dp else 176.dp
        }

        val sciBlockH = if (scientific) (sciKeyHeight * 4 + sciGap * 3 + 10.dp) else 0.dp
        val maxKeypadTotal = (totalH - minDisplayH - sciBlockH - 12.dp).coerceAtLeast(240.dp)
        val rawKeyHeight = (maxKeypadTotal - gap * 4) / 5f
        val keyHeight: Dp = if (scientific) {
            rawKeyHeight.coerceIn(48.dp, 60.dp)
        } else {
            rawKeyHeight.coerceIn(50.dp, 78.dp)
        }
        val keyCorner: Dp = if (scientific) 16.dp else 22.dp
        val keyFontSize: TextUnit = when {
            scientific && isCompactH -> 19.sp
            scientific -> 21.sp
            isCompactH -> 22.sp
            else -> 25.sp
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Smoked Glass / Studio Ceramic Readout Panel
            val shownText = state.expression.ifEmpty { "0" }
            val displayShape = RoundedCornerShape(26.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = if (isCompactH) 8.dp else 12.dp)
                    .clip(displayShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(skin.displaySurfaceTop, skin.displaySurfaceBottom)
                        )
                    )
                    .border(1.dp, skin.displayRim, displayShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = {
                            if (shownText != "Error") {
                                clipboard.setText(AnnotatedString(shownText))
                                onTap()
                                copiedNotice = true
                            }
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = 20.dp,
                            vertical = if (isCompactH) 12.dp else 16.dp
                        ),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (scientific) {
                                Surface(
                                    color = skin.keyOperator,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, skin.border),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onTap()
                                            viewModel.onToggleDegrees()
                                        }
                                ) {
                                    Text(
                                        text = if (state.isDegrees) "DEG" else "RAD",
                                        color = skin.keyOperatorText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (state.hasMemory) {
                                Surface(
                                    color = skin.keyFunction,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, skin.border)
                                ) {
                                    Text(
                                        text = "M",
                                        color = skin.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = copiedNotice,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                color = skin.keyEquals.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, skin.keyEquals.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = skin.keyEquals,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Copied",
                                        color = skin.keyEquals,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (state.lastExpression.isNotEmpty() && state.hasEvaluated) {
                        Text(
                            text = state.lastExpression,
                            color = skin.textSecondary,
                            fontSize = if (isCompactH) 14.sp else 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                fontFamily = SpaceGroteskFamily,
                                fontFeatureSettings = "tnum"
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }

                    val baseMax = if (scientific) {
                        if (isCompactH) 38.sp else 44.sp
                    } else {
                        if (isCompactH) 46.sp else 56.sp
                    }
                    val dynamicSize = when {
                        shownText.length <= 8 -> baseMax
                        shownText.length <= 13 -> if (scientific) 32.sp else 38.sp
                        shownText.length <= 19 -> 26.sp
                        else -> 21.sp
                    }

                    Text(
                        text = shownText,
                        color = if (shownText == "Error") skin.danger else skin.textPrimary,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = dynamicSize,
                            lineHeight = dynamicSize * 1.08f,
                            letterSpacing = (-0.8).sp,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calc_display_text")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val previewShown = if (state.previewResult.isNotEmpty()) "= ${state.previewResult}" else " "
                    Text(
                        text = previewShown,
                        color = if (state.previewResult.isNotEmpty()) skin.keyOperatorText else Color.Transparent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = if (isCompactH) 17.sp else 20.sp,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }

            // Scientific Drawer Rows
            if (scientific) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(sciGap)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sciGap)) {
                        SciKey(if (state.isDegrees) "DEG" else "RAD", skin, sciKeyHeight, Modifier.weight(1f), active = true) {
                            onTap(); viewModel.onToggleDegrees()
                        }
                        SciKey("INV", skin, sciKeyHeight, Modifier.weight(1f), active = state.isInverseTrig) {
                            onTap(); viewModel.onToggleInverseTrig()
                        }
                        SciKey("MC", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onMemoryClear() }
                        SciKey("MR", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onMemoryRecall() }
                        SciKey("M+", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onMemoryAdd(false) }
                        SciKey("M−", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onMemoryAdd(true) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sciGap)) {
                        val sinLabel = if (state.isInverseTrig) "sin⁻¹" else "sin"
                        val cosLabel = if (state.isInverseTrig) "cos⁻¹" else "cos"
                        val tanLabel = if (state.isInverseTrig) "tan⁻¹" else "tan"
                        SciKey(sinLabel, skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("$sinLabel(") }
                        SciKey(cosLabel, skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("$cosLabel(") }
                        SciKey(tanLabel, skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("$tanLabel(") }
                        SciKey("ln", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("ln(") }
                        SciKey("log", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("log(") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sciGap)) {
                        SciKey("√", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("√(") }
                        SciKey("x²", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("^2") }
                        SciKey("xʸ", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("^") }
                        SciKey("π", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("π") }
                        SciKey("e", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("e") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sciGap)) {
                        SciKey("(", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("(") }
                        SciKey(")", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken(")") }
                        SciKey("n!", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("!") }
                        SciKey("1/x", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onReciprocal() }
                        SciKey("x³", skin, sciKeyHeight, Modifier.weight(1f)) { onTap(); viewModel.onToken("^3") }
                    }
                }
            }

            // Sculpted 5x4 Tactile Keypad Grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CalcKey("AC", skin.keyFunction, skin.danger, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_ac"), fontSize = keyFontSize * 0.84f) {
                        onTap(); viewModel.onClear()
                    }
                    CalcKey("%", skin.keyFunction, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_percent"), fontSize = keyFontSize * 0.92f) {
                        onTap(); viewModel.onPercent()
                    }
                    CalcIconKey(
                        Icons.AutoMirrored.Rounded.Backspace, "Backspace",
                        skin.keyFunction, skin.textPrimary, skin, keyHeight, keyCorner,
                        Modifier.weight(1f).testTag("calc_key_backspace")
                    ) {
                        onTap(); viewModel.onBackspace()
                    }
                    CalcKey("÷", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_div"), fontSize = keyFontSize * 1.08f) {
                        onTap(); viewModel.onOperator("÷")
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CalcKey("7", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_7"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("7")
                    }
                    CalcKey("8", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_8"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("8")
                    }
                    CalcKey("9", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_9"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("9")
                    }
                    CalcKey("×", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_mul"), fontSize = keyFontSize * 1.05f) {
                        onTap(); viewModel.onOperator("×")
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CalcKey("4", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_4"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("4")
                    }
                    CalcKey("5", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_5"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("5")
                    }
                    CalcKey("6", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_6"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("6")
                    }
                    CalcKey("−", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_sub"), fontSize = keyFontSize * 1.08f) {
                        onTap(); viewModel.onOperator("−")
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CalcKey("1", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_1"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("1")
                    }
                    CalcKey("2", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_2"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("2")
                    }
                    CalcKey("3", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_3"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("3")
                    }
                    CalcKey("+", skin.keyOperator, skin.keyOperatorText, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_add"), fontSize = keyFontSize * 1.08f) {
                        onTap(); viewModel.onOperator("+")
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CalcKey("+/−", skin.keyFunction, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_sign"), fontSize = keyFontSize * 0.76f) {
                        onTap(); viewModel.onToggleSign()
                    }
                    CalcKey("0", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_0"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDigit("0")
                    }
                    CalcKey(".", skin.keyNumber, skin.textPrimary, skin, keyHeight, keyCorner, Modifier.weight(1f).testTag("calc_key_dot"), fontSize = keyFontSize) {
                        onTap(); viewModel.onDecimal()
                    }
                    CalcKey(
                        label = "=",
                        background = skin.keyEquals,
                        contentColor = skin.keyEqualsText,
                        skin = skin,
                        height = keyHeight,
                        corner = keyCorner,
                        modifier = Modifier.weight(1f).testTag("calc_key_equals"),
                        fontSize = keyFontSize * 1.15f,
                        isEquals = true
                    ) {
                        onTap(); viewModel.onEquals()
                    }
                }
            }
        }
    }
}

@Composable
private fun SciKey(
    label: String,
    skin: CalcSkinPalette,
    height: Dp,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.65f),
        label = "sci_key_scale"
    )
    val shape = RoundedCornerShape(13.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (active) skin.keyOperator else skin.keySci)
            .border(
                width = 1.dp,
                color = if (active) skin.keyOperatorText.copy(alpha = 0.45f) else skin.border,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    ) {
        Text(
            text = label,
            color = if (active) skin.keyOperatorText else skin.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = SpaceGroteskFamily,
            maxLines = 1
        )
    }
}

@Composable
private fun CalcKey(
    label: String,
    background: Color,
    contentColor: Color,
    skin: CalcSkinPalette,
    height: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 25.sp,
    isEquals: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.65f),
        label = "calc_key_scale"
    )
    val shape = RoundedCornerShape(corner)
    val keyBrush = if (isEquals) {
        Brush.linearGradient(listOf(skin.keyEquals, skin.keyEqualsEnd))
    } else {
        Brush.verticalGradient(
            listOf(
                background,
                if (skin.isDark) background.copy(alpha = 0.90f) else background
            )
        )
    }
    val rimColor = when {
        isEquals -> skin.keyEqualsEnd.copy(alpha = 0.85f)
        skin.isDark -> Color.White.copy(alpha = if (pressed) 0.16f else 0.06f)
        else -> skin.border
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (!skin.isDark || isEquals) {
                    Modifier.shadow(
                        elevation = if (isEquals) 6.dp else 2.dp,
                        shape = shape,
                        ambientColor = if (isEquals) skin.keyEquals else Color.Black.copy(alpha = 0.08f),
                        spotColor = if (isEquals) skin.keyEquals else Color.Black.copy(alpha = 0.08f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(keyBrush)
            .border(1.dp, rimColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    ) {
        Text(
            text = label,
            color = contentColor,
            maxLines = 1,
            style = TextStyle(
                fontFamily = SpaceGroteskFamily,
                fontWeight = if (isEquals) FontWeight.Bold else FontWeight.Medium,
                fontSize = fontSize,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun CalcIconKey(
    icon: ImageVector,
    contentDescription: String,
    background: Color,
    tint: Color,
    skin: CalcSkinPalette,
    height: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh, dampingRatio = 0.65f),
        label = "calc_icon_key_scale"
    )
    val shape = RoundedCornerShape(corner)
    val rimColor = if (skin.isDark) {
        Color.White.copy(alpha = if (pressed) 0.16f else 0.06f)
    } else {
        skin.border
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .border(1.dp, rimColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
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
                Box(
                    Modifier
                        .weight(1f)
                        .height(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(listOf(palette.keyEquals, palette.keyEqualsEnd)))
                )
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
