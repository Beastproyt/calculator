package com.example.ui.calculator.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.calculator.FinanceEngine
import com.example.ui.calculator.UnitCategory
import com.example.ui.calculator.UnitConverterEngine
import com.example.ui.calculator.UnitDef
import com.example.ui.theme.CalcSkinPalette
import com.example.ui.theme.SpaceGroteskFamily

@Composable
fun UnitConverterPanel(skin: CalcSkinPalette) {
    var category by remember { mutableStateOf(UnitCategory.LENGTH) }
    val units = remember(category) { UnitConverterEngine.unitsByCategory[category].orEmpty() }
    var fromIndex by remember(category) { mutableIntStateOf(0) }
    var toIndex by remember(category) { mutableIntStateOf(if (units.size > 1) 1 else 0) }
    var inputText by remember(category) { mutableStateOf("1") }

    val fromUnit = units.getOrElse(fromIndex) { units.first() }
    val toUnit = units.getOrElse(toIndex) { units.first() }
    val inputVal = inputText.toDoubleOrNull() ?: 0.0
    val outputText = remember(category, inputVal, fromUnit, toUnit) {
        UnitConverterEngine.convert(category, inputVal, fromUnit, toUnit)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(UnitCategory.entries) { cat ->
                val selected = cat == category
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) skin.keyEquals else skin.keySci,
                    border = BorderStroke(1.dp, if (selected) skin.keyEqualsEnd else skin.border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { category = cat }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (selected) skin.keyEqualsText else skin.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // From Card
        Surface(
            color = skin.displaySurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, skin.border)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                UnitPickerButton("From", fromUnit, units, skin) { idx -> fromIndex = idx }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        if (raw.length <= 16) inputText = raw.filter { it.isDigit() || it == '.' || it == '-' }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = SpaceGroteskFamily,
                        color = skin.textPrimary
                    ),
                    colors = calcFieldColors(skin),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Swap button
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = skin.keyOperator,
                border = BorderStroke(1.dp, skin.border)
            ) {
                IconButton(
                    onClick = {
                        val tmp = fromIndex
                        fromIndex = toIndex
                        toIndex = tmp
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = "Swap units",
                        tint = skin.keyOperatorText
                    )
                }
            }
        }

        // To Card
        Surface(
            color = skin.displaySurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, skin.border)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                UnitPickerButton("To", toUnit, units, skin) { idx -> toIndex = idx }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = outputText,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = SpaceGroteskFamily,
                    color = skin.keyEquals,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UnitPickerButton(
    prefix: String,
    selected: UnitDef,
    options: List<UnitDef>,
    skin: CalcSkinPalette,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(skin.keyFunction)
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("$prefix: ", color = skin.textSecondary, fontSize = 13.sp)
            Text(
                text = selected.label,
                color = skin.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = skin.surface
        ) {
            options.forEachIndexed { idx, unit ->
                DropdownMenuItem(
                    text = { Text(unit.label, color = skin.textPrimary) },
                    onClick = {
                        onSelect(idx)
                        expanded = false
                    }
                )
            }
        }
    }
}

private enum class FinanceTab(val label: String) {
    EMI("EMI"),
    GST("GST"),
    DISCOUNT("Discount"),
    TIP("Tip Split")
}

@Composable
fun FinancePanel(skin: CalcSkinPalette) {
    var tab by remember { mutableStateOf(FinanceTab.EMI) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FinanceTab.entries.forEach { t ->
                val selected = t == tab
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) skin.keyEquals else skin.keySci,
                    border = BorderStroke(1.dp, if (selected) skin.keyEqualsEnd else skin.border),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { tab = t }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)) {
                        Text(
                            text = t.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) skin.keyEqualsText else skin.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        when (tab) {
            FinanceTab.EMI -> EmiTool(skin)
            FinanceTab.GST -> GstTool(skin)
            FinanceTab.DISCOUNT -> DiscountTool(skin)
            FinanceTab.TIP -> TipTool(skin)
        }
    }
}

@Composable
private fun EmiTool(skin: CalcSkinPalette) {
    var principal by remember { mutableStateOf("500000") }
    var rate by remember { mutableStateOf("8.5") }
    var months by remember { mutableStateOf("60") }

    val res = remember(principal, rate, months) {
        FinanceEngine.calculateEmi(
            principal.toDoubleOrNull() ?: 0.0,
            rate.toDoubleOrNull() ?: 0.0,
            months.toIntOrNull() ?: 0
        )
    }

    CalcToolCard(skin) {
        ToolNumberInput("Loan Amount", principal, skin) { principal = it }
        ToolNumberInput("Annual Interest (%)", rate, skin) { rate = it }
        ToolNumberInput("Tenure (Months)", months, skin, isInt = true) { months = it }
    }

    ResultSummaryCard(skin) {
        ResultRow("Monthly EMI", FinanceEngine.formatMoney(res.monthlyEmi), skin, highlight = true)
        ResultRow("Total Interest", FinanceEngine.formatMoney(res.totalInterest), skin)
        ResultRow("Total Payable", FinanceEngine.formatMoney(res.totalPayable), skin)
    }
}

@Composable
private fun GstTool(skin: CalcSkinPalette) {
    var amount by remember { mutableStateOf("1000") }
    var ratePct by remember { mutableStateOf(18.0) }
    var isInclusive by remember { mutableStateOf(false) }

    val res = remember(amount, ratePct, isInclusive) {
        FinanceEngine.calculateGst(amount.toDoubleOrNull() ?: 0.0, ratePct, isInclusive)
    }

    CalcToolCard(skin) {
        ToolNumberInput("Amount", amount, skin) { amount = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5.0, 12.0, 18.0, 28.0).forEach { slab ->
                val active = ratePct == slab
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) skin.keyOperator else skin.keyFunction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { ratePct = slab }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            "${slab.toInt()}%",
                            color = if (active) skin.keyOperatorText else skin.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Add GST", true to "Remove GST").forEach { (inc, label) ->
                val active = isInclusive == inc
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) skin.keyEquals else skin.keyFunction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { isInclusive = inc }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            color = if (active) skin.keyEqualsText else skin.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    ResultSummaryCard(skin) {
        ResultRow("Base Amount", FinanceEngine.formatMoney(res.baseAmount), skin)
        ResultRow("GST (${ratePct.toInt()}%)", FinanceEngine.formatMoney(res.gstAmount), skin)
        ResultRow("Total Amount", FinanceEngine.formatMoney(res.totalAmount), skin, highlight = true)
    }
}

@Composable
private fun DiscountTool(skin: CalcSkinPalette) {
    var price by remember { mutableStateOf("2499") }
    var discount by remember { mutableStateOf("25") }

    val res = remember(price, discount) {
        FinanceEngine.calculateDiscount(
            price.toDoubleOrNull() ?: 0.0,
            discount.toDoubleOrNull() ?: 0.0
        )
    }

    CalcToolCard(skin) {
        ToolNumberInput("Original Price", price, skin) { price = it }
        ToolNumberInput("Discount (%)", discount, skin) { discount = it }
    }

    ResultSummaryCard(skin) {
        ResultRow("Final Price", FinanceEngine.formatMoney(res.finalPrice), skin, highlight = true)
        ResultRow("You Save", FinanceEngine.formatMoney(res.savedAmount), skin)
    }
}

@Composable
private fun TipTool(skin: CalcSkinPalette) {
    var bill by remember { mutableStateOf("1200") }
    var tipPct by remember { mutableStateOf("10") }
    var people by remember { mutableStateOf("2") }

    val res = remember(bill, tipPct, people) {
        FinanceEngine.calculateTip(
            bill.toDoubleOrNull() ?: 0.0,
            tipPct.toDoubleOrNull() ?: 0.0,
            people.toIntOrNull() ?: 1
        )
    }

    CalcToolCard(skin) {
        ToolNumberInput("Bill Amount", bill, skin) { bill = it }
        ToolNumberInput("Tip (%)", tipPct, skin) { tipPct = it }
        ToolNumberInput("Split Between (People)", people, skin, isInt = true) { people = it }
    }

    ResultSummaryCard(skin) {
        ResultRow("Tip Amount", FinanceEngine.formatMoney(res.tipAmount), skin)
        ResultRow("Total Bill", FinanceEngine.formatMoney(res.totalBill), skin)
        ResultRow("Per Person", FinanceEngine.formatMoney(res.perPerson), skin, highlight = true)
    }
}

@Composable
internal fun CalcToolCard(skin: CalcSkinPalette, content: @Composable () -> Unit) {
    Surface(
        color = skin.displaySurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, skin.displayRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun ResultSummaryCard(skin: CalcSkinPalette, content: @Composable () -> Unit) {
    Surface(
        color = skin.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, skin.displayRim)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun ResultRow(label: String, value: String, skin: CalcSkinPalette, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = skin.textSecondary,
            fontSize = if (highlight) 15.sp else 14.sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = if (highlight) skin.keyEquals else skin.textPrimary,
            fontSize = if (highlight) 22.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = SpaceGroteskFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ToolNumberInput(
    label: String,
    value: String,
    skin: CalcSkinPalette,
    isInt: Boolean = false,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = if (isInt) raw.filter { it.isDigit() }
            else raw.filter { it.isDigit() || it == '.' }
            onChange(filtered.take(12))
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isInt) KeyboardType.Number else KeyboardType.Decimal
        ),
        colors = calcFieldColors(skin),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun calcFieldColors(skin: CalcSkinPalette) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = skin.keyEquals,
    unfocusedBorderColor = skin.border,
    focusedTextColor = skin.textPrimary,
    unfocusedTextColor = skin.textPrimary,
    focusedLabelColor = skin.keyEquals,
    unfocusedLabelColor = skin.textSecondary,
    cursorColor = skin.keyEquals,
    focusedContainerColor = skin.keySci,
    unfocusedContainerColor = skin.keySci
)
