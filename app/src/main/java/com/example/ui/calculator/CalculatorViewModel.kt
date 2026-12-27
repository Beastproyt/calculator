package com.example.ui.calculator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.model.CalcHistoryEntry
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CalcMode(val label: String) {
    BASIC("Basic"),
    SCIENTIFIC("Scientific"),
    CONVERTER("Convert"),
    FINANCE("Finance"),
    PROGRAMMER("Coder"),
    HEALTH("Health")
}

data class CalculatorUiState(
    val activeMode: CalcMode = CalcMode.BASIC,
    val expression: String = "",
    val previewResult: String = "",
    val lastExpression: String = "",
    val hasEvaluated: Boolean = false,
    val isDegrees: Boolean = true,
    val isInverseTrig: Boolean = false,
    val memoryValue: Double = 0.0,
    val hasMemory: Boolean = false,
    val history: List<CalcHistoryEntry> = emptyList(),
    val showHistorySheet: Boolean = false,
    val showSkinSheet: Boolean = false
)

class CalculatorViewModel(
    private val preferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private val _unlockEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val unlockEvents: SharedFlow<Unit> = _unlockEvents.asSharedFlow()

    @Volatile
    private var cachedPinHash: String? = null

    private val operators = setOf("+", "−", "×", "÷", "^")

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                cachedPinHash = settings.pinHash
            }
        }
    }

    fun updateCachedPinHash(hash: String?) {
        cachedPinHash = hash
    }

    fun setMode(mode: CalcMode) {
        _uiState.update { state ->
            state.copy(
                activeMode = mode,
                previewResult = if (mode == CalcMode.BASIC || mode == CalcMode.SCIENTIFIC) {
                    computePreview(state.expression, state.isDegrees)
                } else ""
            )
        }
    }

    fun resetToStealthBasic() {
        _uiState.update { state ->
            state.copy(
                activeMode = CalcMode.BASIC,
                expression = "",
                previewResult = "",
                lastExpression = "",
                hasEvaluated = false,
                showHistorySheet = false,
                showSkinSheet = false
            )
        }
    }

    fun onDigit(digit: String) {
        _uiState.update { state ->
            val base = if (state.hasEvaluated || state.expression == "Error") "" else state.expression
            val next = if (base == "0" && digit != ".") digit else base + digit
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onToken(token: String) {
        _uiState.update { state ->
            val base = if (state.hasEvaluated || state.expression == "Error") {
                if (token in listOf("^2", "^3", "^", "!")) state.expression.takeIf { it != "Error" }.orEmpty()
                else ""
            } else {
                state.expression
            }
            val next = base + token
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onDecimal() {
        _uiState.update { state ->
            val base = if (state.hasEvaluated || state.expression == "Error") "0" else state.expression
            val lastSegment = base.split("+", "−", "×", "÷", "^", "(").lastOrNull().orEmpty()
            if (lastSegment.contains(".")) return@update state
            val next = when {
                base.isEmpty() || base.last().toString() in operators || base.endsWith("(") -> "${base}0."
                else -> "$base."
            }
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onOperator(op: String) {
        _uiState.update { state ->
            if (state.expression.isEmpty() || state.expression == "Error") return@update state
            val trimmed = state.expression
            val next = if (trimmed.last().toString() in operators) {
                trimmed.dropLast(1) + op
            } else {
                trimmed + op
            }
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onPercent() {
        _uiState.update { state ->
            if (state.expression.isEmpty() || state.expression == "Error") return@update state
            if (state.expression.last().toString() in operators) return@update state
            val next = state.expression + "%"
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onToggleSign() {
        _uiState.update { state ->
            val next = CalculatorEngine.toggleLastOperandSign(state.expression)
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onBackspace() {
        _uiState.update { state ->
            if (state.expression.isEmpty() || state.expression == "Error") {
                return@update state.copy(expression = "", previewResult = "", hasEvaluated = false)
            }
            val removableTokens = listOf("sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "sin(", "cos(", "tan(", "log(", "ln(", "√(")
            val matchedFn = removableTokens.firstOrNull { state.expression.endsWith(it) }
            val next = if (matchedFn != null) {
                state.expression.dropLast(matchedFn.length)
            } else {
                state.expression.dropLast(1)
            }
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onClear() {
        _uiState.update { state ->
            state.copy(
                expression = "",
                previewResult = "",
                lastExpression = "",
                hasEvaluated = false
            )
        }
    }

    fun onToggleDegrees() {
        _uiState.update { state ->
            val nextDeg = !state.isDegrees
            state.copy(
                isDegrees = nextDeg,
                previewResult = computePreview(state.expression, nextDeg)
            )
        }
    }

    fun onToggleInverseTrig() {
        _uiState.update { it.copy(isInverseTrig = !it.isInverseTrig) }
    }

    fun onMemoryClear() {
        _uiState.update { it.copy(memoryValue = 0.0, hasMemory = false) }
    }

    fun onMemoryRecall() {
        _uiState.update { state ->
            if (!state.hasMemory) return@update state
            val memStr = CalculatorEngine.formatDouble(state.memoryValue)
            val base = if (state.hasEvaluated || state.expression == "Error") "" else state.expression
            val next = base + memStr
            state.copy(
                expression = next,
                previewResult = computePreview(next, state.isDegrees),
                hasEvaluated = false
            )
        }
    }

    fun onMemoryAdd(subtract: Boolean) {
        val state = _uiState.value
        val valNum = CalculatorEngine.evaluate(state.expression.ifBlank { "0" }, state.isDegrees).toDoubleOrNull() ?: return
        val delta = if (subtract) -valNum else valNum
        _uiState.update {
            it.copy(memoryValue = it.memoryValue + delta, hasMemory = true)
        }
    }

    fun onReciprocal() {
        _uiState.update { state ->
            if (state.expression.isBlank() || state.expression == "Error") return@update state
            val res = CalculatorEngine.evaluate("1/(${state.expression})", state.isDegrees)
            state.copy(
                lastExpression = "1/(${state.expression})",
                expression = res,
                previewResult = "",
                hasEvaluated = true
            )
        }
    }

    fun onEquals() {
        val state = _uiState.value
        val current = state.expression.trim()
        if (current.isEmpty() || current == "Error") return

        // CRITICAL: Secret unlock code ONLY works from the default BASIC calculator mode!
        if (state.activeMode == CalcMode.BASIC && CalculatorEngine.isPureDigits(current)) {
            if (AppPreferences.verifyPinFast(current, cachedPinHash)) {
                resetToStealthBasic()
                _unlockEvents.tryEmit(Unit)
                return
            }
        }
        performEvaluation(current, state.isDegrees)
    }

    private fun performEvaluation(expr: String, isDegrees: Boolean) {
        var sanitized = expr
        while (sanitized.isNotEmpty() && sanitized.last().toString() in operators) {
            sanitized = sanitized.dropLast(1)
        }
        if (sanitized.isEmpty()) return
        // Auto-close unmatched opening parentheses for convenience
        val openCount = sanitized.count { it == '(' }
        val closeCount = sanitized.count { it == ')' }
        if (openCount > closeCount) {
            sanitized += ")".repeat(openCount - closeCount)
        }
        val result = CalculatorEngine.evaluate(sanitized, isDegrees)
        _uiState.update { state ->
            val updatedHistory = if (result != "Error" && !CalculatorEngine.isPureDigits(sanitized)) {
                (listOf(CalcHistoryEntry(sanitized, result)) + state.history).take(30)
            } else {
                state.history
            }
            state.copy(
                lastExpression = sanitized,
                expression = result,
                previewResult = "",
                hasEvaluated = true,
                history = updatedHistory
            )
        }
    }

    fun onToggleHistorySheet(show: Boolean) {
        _uiState.update { it.copy(showHistorySheet = show) }
    }

    fun onToggleSkinSheet(show: Boolean) {
        _uiState.update { it.copy(showSkinSheet = show) }
    }

    fun onClearHistory() {
        _uiState.update { it.copy(history = emptyList()) }
    }

    fun onPickHistoryEntry(entry: CalcHistoryEntry) {
        _uiState.update {
            it.copy(
                expression = entry.result,
                lastExpression = entry.expression,
                previewResult = "",
                hasEvaluated = true,
                showHistorySheet = false
            )
        }
    }

    private fun computePreview(expr: String, isDegrees: Boolean): String {
        if (expr.isBlank() || CalculatorEngine.isPureDigits(expr)) return ""
        if (expr.lastOrNull()?.toString() in operators || expr.endsWith("(")) return ""
        val eval = CalculatorEngine.evaluate(expr, isDegrees)
        return if (eval == "Error" || eval == expr) "" else eval
    }
}
