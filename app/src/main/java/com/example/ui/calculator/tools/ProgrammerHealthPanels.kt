package com.example.ui.calculator.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.calculator.HealthAndDateEngine
import com.example.ui.theme.CalcSkinPalette
import com.example.ui.theme.SpaceGroteskFamily
import java.util.Calendar
import java.util.Locale

private enum class ProgBase(val label: String, val radix: Int) {
    HEX("HEX", 16),
    DEC("DEC", 10),
    OCT("OCT", 8),
    BIN("BIN", 2)
}

@Composable
fun ProgrammerPanel(skin: CalcSkinPalette) {
    var activeBase by remember { mutableStateOf(ProgBase.DEC) }
    var rawText by remember { mutableStateOf("42") }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var storedVal by remember { mutableStateOf<Long?>(null) }

    val currentVal = remember(rawText, activeBase) {
        rawText.toLongOrNull(activeBase.radix) ?: 0L
    }

    fun setFromLong(v: Long) {
        rawText = java.lang.Long.toString(v, activeBase.radix).uppercase(Locale.US)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live synced base readout
        Surface(
            color = skin.displaySurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, skin.border)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProgBase.entries.forEach { base ->
                    val selected = base == activeBase
                    val formatted = java.lang.Long.toString(currentVal, base.radix).uppercase(Locale.US)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) skin.keyOperator else Color.Transparent)
                            .clickable {
                                activeBase = base
                                rawText = formatted
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = base.label,
                            color = if (selected) skin.keyOperatorText else skin.textSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = formatted,
                            color = skin.textPrimary,
                            fontFamily = SpaceGroteskFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (selected) 20.sp else 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis
                        )
                    }
                }
            }
        }

        // Bitwise operators
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("AND", "OR", "XOR", "NOT", "<<", ">>").forEach { op ->
                Surface(
                    color = if (pendingOp == op) skin.keyEquals else skin.keyOperator,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            when (op) {
                                "NOT" -> setFromLong(currentVal.inv())
                                "<<" -> setFromLong(currentVal shl 1)
                                ">>" -> setFromLong(currentVal shr 1)
                                else -> {
                                    storedVal = currentVal
                                    pendingOp = op
                                    rawText = "0"
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = op,
                            color = if (pendingOp == op) skin.keyEqualsText else skin.keyOperatorText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Hex/Dec/Bin keypad
        val allowedChars = when (activeBase) {
            ProgBase.BIN -> setOf("0", "1")
            ProgBase.OCT -> setOf("0", "1", "2", "3", "4", "5", "6", "7")
            ProgBase.DEC -> setOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")
            ProgBase.HEX -> setOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "A", "B", "C", "D", "E", "F")
        }

        val rows = listOf(
            listOf("A", "B", "C", "D"),
            listOf("E", "F", "AC", "⌫"),
            listOf("7", "8", "9", "+"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "×"),
            listOf("0", "00", "CLR OP", "=")
        )

        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    val enabled = when (key) {
                        "AC", "⌫", "+", "−", "×", "=", "CLR OP" -> true
                        "00" -> "0" in allowedChars
                        else -> key in allowedChars
                    }
                    val bg = when (key) {
                        "=" -> skin.keyEquals
                        "AC", "⌫", "CLR OP" -> skin.keyFunction
                        "+", "−", "×" -> skin.keyOperator
                        else -> skin.keyNumber
                    }
                    val fg = when (key) {
                        "=" -> skin.keyEqualsText
                        "AC" -> skin.danger
                        "+", "−", "×" -> skin.keyOperatorText
                        else -> if (enabled) skin.textPrimary else skin.textSecondary.copy(alpha = 0.25f)
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(14.dp),
                        border = if (!skin.isDark && key !in setOf("=", "+", "−", "×")) BorderStroke(1.dp, skin.border) else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = enabled) {
                                when (key) {
                                    "AC" -> { rawText = "0"; pendingOp = null; storedVal = null }
                                    "CLR OP" -> { pendingOp = null; storedVal = null }
                                    "⌫" -> rawText = if (rawText.length <= 1) "0" else rawText.dropLast(1)
                                    "+", "−", "×" -> {
                                        storedVal = currentVal
                                        pendingOp = key
                                        rawText = "0"
                                    }
                                    "=" -> {
                                        val a = storedVal
                                        val op = pendingOp
                                        if (a != null && op != null) {
                                            val result = when (op) {
                                                "AND" -> a and currentVal
                                                "OR" -> a or currentVal
                                                "XOR" -> a xor currentVal
                                                "+" -> a + currentVal
                                                "−" -> a - currentVal
                                                "×" -> a * currentVal
                                                else -> currentVal
                                            }
                                            setFromLong(result)
                                            pendingOp = null
                                            storedVal = null
                                        }
                                    }
                                    else -> {
                                        val next = if (rawText == "0") key else rawText + key
                                        if (next.length <= 16) rawText = next
                                    }
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                color = fg,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (key == "CLR OP") 11.sp else 17.sp,
                                fontFamily = SpaceGroteskFamily
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class HealthTab(val label: String) {
    BMI("BMI"),
    AGE("Age"),
    DATES("Date Diff")
}

@Composable
fun HealthAndDatePanel(skin: CalcSkinPalette) {
    var tab by remember { mutableStateOf(HealthTab.BMI) }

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
            HealthTab.entries.forEach { t ->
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
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            t.label,
                            color = if (selected) skin.keyEqualsText else skin.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (tab) {
            HealthTab.BMI -> BmiTool(skin)
            HealthTab.AGE -> AgeTool(skin)
            HealthTab.DATES -> DateDiffTool(skin)
        }
    }
}

@Composable
private fun BmiTool(skin: CalcSkinPalette) {
    var weight by remember { mutableStateOf("65") }
    var height by remember { mutableStateOf("170") }

    val res = remember(weight, height) {
        HealthAndDateEngine.calculateBmi(
            weight.toDoubleOrNull() ?: 0.0,
            height.toDoubleOrNull() ?: 0.0
        )
    }

    val catColor = when (res.category) {
        "Healthy" -> Color(0xFF10B981)
        "Underweight" -> Color(0xFF38BDF8)
        "Overweight" -> Color(0xFFF59E0B)
        "Obese" -> Color(0xFFEF4444)
        else -> skin.textSecondary
    }

    CalcToolCard(skin) {
        ToolNumberInput("Weight (kg)", weight, skin) { weight = it }
        ToolNumberInput("Height (cm)", height, skin) { height = it }
    }

    ResultSummaryCard(skin) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Your BMI", color = skin.textSecondary, fontSize = 13.sp)
                Text(
                    text = String.format(Locale.US, "%.1f", res.bmi),
                    color = skin.textPrimary,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = SpaceGroteskFamily
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = catColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = res.category,
                    color = catColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(skin.keyFunction)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(res.fraction)
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(catColor)
            )
        }
    }
}

@Composable
private fun AgeTool(skin: CalcSkinPalette) {
    var year by remember { mutableStateOf("2000") }
    var month by remember { mutableStateOf("5") }
    var day by remember { mutableStateOf("15") }

    val res = remember(year, month, day) {
        val y = year.toIntOrNull()
        val m = month.toIntOrNull()
        val d = day.toIntOrNull()
        if (y != null && m != null && d != null && y in 1900..2100 && m in 1..12 && d in 1..31) {
            HealthAndDateEngine.calculateAge(y, m, d)
        } else null
    }

    CalcToolCard(skin) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { ToolNumberInput("Day", day, skin, isInt = true) { day = it.take(2) } }
            Box(Modifier.weight(1f)) { ToolNumberInput("Month", month, skin, isInt = true) { month = it.take(2) } }
            Box(Modifier.weight(1.3f)) { ToolNumberInput("Year", year, skin, isInt = true) { year = it.take(4) } }
        }
    }

    ResultSummaryCard(skin) {
        if (res == null) {
            Text("Enter a valid past birth date.", color = skin.textSecondary, fontSize = 14.sp)
        } else {
            ResultRow("Exact Age", "${res.years}y ${res.months}m ${res.days}d", skin, highlight = true)
            ResultRow("Next Birthday In", "${res.nextBirthdayDays} days", skin)
        }
    }
}

@Composable
private fun DateDiffTool(skin: CalcSkinPalette) {
    val cal = remember { Calendar.getInstance() }
    var d1 by remember { mutableStateOf("1") }
    var m1 by remember { mutableStateOf("1") }
    var y1 by remember { mutableStateOf(cal.get(Calendar.YEAR).toString()) }

    var d2 by remember { mutableStateOf(cal.get(Calendar.DAY_OF_MONTH).toString()) }
    var m2 by remember { mutableStateOf((cal.get(Calendar.MONTH) + 1).toString()) }
    var y2 by remember { mutableStateOf(cal.get(Calendar.YEAR).toString()) }

    val res = remember(d1, m1, y1, d2, m2, y2) {
        val a = Triple(y1.toIntOrNull(), m1.toIntOrNull(), d1.toIntOrNull())
        val b = Triple(y2.toIntOrNull(), m2.toIntOrNull(), d2.toIntOrNull())
        if (a.first != null && a.second != null && a.third != null &&
            b.first != null && b.second != null && b.third != null
        ) {
            HealthAndDateEngine.calculateDateDiff(
                a.first!!, a.second!!, a.third!!,
                b.first!!, b.second!!, b.third!!
            )
        } else null
    }

    CalcToolCard(skin) {
        Text("Start Date", color = skin.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { ToolNumberInput("DD", d1, skin, isInt = true) { d1 = it.take(2) } }
            Box(Modifier.weight(1f)) { ToolNumberInput("MM", m1, skin, isInt = true) { m1 = it.take(2) } }
            Box(Modifier.weight(1.3f)) { ToolNumberInput("YYYY", y1, skin, isInt = true) { y1 = it.take(4) } }
        }
        Text("End Date", color = skin.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { ToolNumberInput("DD", d2, skin, isInt = true) { d2 = it.take(2) } }
            Box(Modifier.weight(1f)) { ToolNumberInput("MM", m2, skin, isInt = true) { m2 = it.take(2) } }
            Box(Modifier.weight(1.3f)) { ToolNumberInput("YYYY", y2, skin, isInt = true) { y2 = it.take(4) } }
        }
    }

    ResultSummaryCard(skin) {
        if (res == null) {
            Text("Enter valid dates to compare.", color = skin.textSecondary, fontSize = 14.sp)
        } else {
            ResultRow("Total Days", "${res.totalDays} days", skin, highlight = true)
            ResultRow("Weeks", "${res.weeks} weeks", skin)
            ResultRow("Approx. Months", "${res.approxMonths} months", skin)
            ResultRow("Approx. Years", String.format(Locale.US, "%.2f yrs", res.approxYears), skin)
        }
    }
}
