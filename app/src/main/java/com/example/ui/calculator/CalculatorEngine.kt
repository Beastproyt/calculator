package com.example.ui.calculator

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale

object CalculatorEngine {

    private val FUNCTIONS = setOf("sin", "cos", "tan", "asin", "acos", "atan", "log", "ln", "sqrt", "cbrt")
    private val BINARY_OPS = setOf("+", "-", "*", "/", "^")

    fun evaluate(expression: String, isDegrees: Boolean = true): String {
        val normalized = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("√(", "sqrt(")
            .replace("√", "sqrt")
            .replace("sin⁻¹(", "asin(")
            .replace("cos⁻¹(", "acos(")
            .replace("tan⁻¹(", "atan(")
            .replace("π", "pi")
            .trim()
        if (normalized.isEmpty()) return "0"
        return try {
            val rawTokens = tokenize(normalized)
            if (rawTokens.isEmpty()) return "0"
            val tokens = insertImplicitMultiplication(rawTokens)
            val result = Parser(tokens, isDegrees).parseExpression()
            if (result.isNaN() || result.isInfinite()) "Error"
            else formatDouble(result)
        } catch (_: ArithmeticException) {
            "Error"
        } catch (_: Exception) {
            "Error"
        }
    }

    fun isPureDigits(expression: String): Boolean {
        val trimmed = expression.trim()
        return trimmed.isNotEmpty() && trimmed.all { it.isDigit() }
    }

    fun toggleLastOperandSign(expr: String): String {
        if (expr.isEmpty() || expr == "Error") return expr
        val operators = charArrayOf('+', '−', '×', '÷', '^')
        val lastOpIdx = expr.indexOfLast { it in operators }
        if (lastOpIdx == -1) {
            return if (expr.startsWith("-")) expr.drop(1) else "-$expr"
        }
        val prefix = expr.substring(0, lastOpIdx + 1)
        val suffix = expr.substring(lastOpIdx + 1)
        if (suffix.isEmpty()) return expr
        // Handle already-wrapped (-x)
        if (suffix.startsWith("(-") && suffix.endsWith(")")) {
            return prefix + suffix.removePrefix("(-").removeSuffix(")")
        }
        if (suffix.startsWith("(-")) {
            return prefix + suffix.removePrefix("(-")
        }
        return "$prefix(-$suffix)"
    }

    fun formatDouble(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val cleaned = if (abs(value) < 1e-12) 0.0 else value
        val absVal = abs(cleaned)
        return if (absVal >= 1e12 || (absVal > 0.0 && absVal < 1e-7)) {
            String.format(Locale.US, "%.8G", cleaned)
        } else {
            val bd = BigDecimal.valueOf(cleaned)
                .round(MathContext(12, RoundingMode.HALF_UP))
                .stripTrailingZeros()
            val plain = bd.toPlainString()
            if (plain == "-0") "0" else plain
        }
    }

    private fun tokenize(expr: String): List<String> {
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val sb = StringBuilder()
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) {
                        sb.append(expr[i])
                        i++
                    }
                    tokens.add(sb.toString())
                }
                c.isLetter() -> {
                    val sb = StringBuilder()
                    while (i < expr.length && expr[i].isLetter()) {
                        sb.append(expr[i])
                        i++
                    }
                    val word = sb.toString().lowercase(Locale.US)
                    tokens.add(word)
                }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '%' || c == '!' || c == '(' || c == ')' -> {
                    tokens.add(c.toString())
                    i++
                }
                else -> i++
            }
        }
        return tokens
    }

    private fun insertImplicitMultiplication(tokens: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (idx in tokens.indices) {
            val tok = tokens[idx]
            if (idx > 0) {
                val prev = tokens[idx - 1]
                val prevIsValue = isNumber(prev) || prev == "pi" || prev == "e" || prev == ")" || prev == "%" || prev == "!"
                val tokStartsValue = isNumber(tok) || tok == "pi" || tok == "e" || tok == "(" || tok in FUNCTIONS
                if (prevIsValue && tokStartsValue) {
                    out.add("*")
                }
            }
            out.add(tok)
        }
        return out
    }

    private fun isNumber(s: String): Boolean = s.toDoubleOrNull() != null

    private fun factorial(n: Double): Double {
        if (n < 0 || n != Math.floor(n) || n > 170) throw ArithmeticException("Invalid factorial")
        var acc = 1.0
        for (k in 2..n.toInt()) {
            acc *= k
        }
        return acc
    }

    private class Parser(private val tokens: List<String>, private val isDegrees: Boolean) {
        private var pos = 0

        private fun peek(): String? = tokens.getOrNull(pos)
        private fun consume(): String = tokens[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (peek() == "+" || peek() == "-") {
                val op = consume()
                val right = parseTerm()
                left = if (op == "+") left + right else left - right
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (peek() == "*" || peek() == "/") {
                val op = consume()
                val right = parsePower()
                left = if (op == "*") {
                    left * right
                } else {
                    if (abs(right) == 0.0) throw ArithmeticException("Division by zero")
                    left / right
                }
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (peek() == "^") {
                consume()
                val exp = parsePower()
                val res = base.pow(exp)
                if (res.isNaN() || res.isInfinite()) throw ArithmeticException("Power domain error")
                res
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            return when (peek()) {
                "-" -> { consume(); -parseUnary() }
                "+" -> { consume(); parseUnary() }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (peek() == "%" || peek() == "!") {
                when (consume()) {
                    "%" -> value /= 100.0
                    "!" -> value = factorial(value)
                }
            }
            return value
        }

        private fun parsePrimary(): Double {
            val tok = peek() ?: return 0.0
            return when {
                tok == "(" -> {
                    consume()
                    val inner = parseExpression()
                    if (peek() == ")") consume()
                    inner
                }
                tok == "pi" -> { consume(); PI }
                tok == "e" -> { consume(); Math.E }
                tok in FUNCTIONS -> {
                    val fn = consume()
                    val arg = if (peek() == "(") {
                        consume()
                        val v = parseExpression()
                        if (peek() == ")") consume()
                        v
                    } else {
                        parseUnary()
                    }
                    applyFunction(fn, arg)
                }
                else -> {
                    consume().toDoubleOrNull() ?: throw IllegalArgumentException("Bad token: $tok")
                }
            }
        }

        private fun applyFunction(fn: String, arg: Double): Double {
            val rad = if (isDegrees) arg * PI / 180.0 else arg
            return when (fn) {
                "sin" -> sin(rad)
                "cos" -> cos(rad)
                "tan" -> {
                    val c = cos(rad)
                    if (abs(c) < 1e-12) throw ArithmeticException("Undefined tangent")
                    tan(rad)
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Domain error")
                    val r = asin(arg)
                    if (isDegrees) r * 180.0 / PI else r
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("Domain error")
                    val r = acos(arg)
                    if (isDegrees) r * 180.0 / PI else r
                }
                "atan" -> {
                    val r = atan(arg)
                    if (isDegrees) r * 180.0 / PI else r
                }
                "log" -> {
                    if (arg <= 0.0) throw ArithmeticException("Domain error")
                    log10(arg)
                }
                "ln" -> {
                    if (arg <= 0.0) throw ArithmeticException("Domain error")
                    ln(arg)
                }
                "sqrt" -> {
                    if (arg < 0.0) throw ArithmeticException("Domain error")
                    sqrt(arg)
                }
                "cbrt" -> cbrt(arg)
                else -> arg
            }
        }
    }
}
