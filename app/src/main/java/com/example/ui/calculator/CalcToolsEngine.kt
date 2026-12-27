package com.example.ui.calculator

import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

enum class UnitCategory(val label: String) {
    LENGTH("Length"),
    WEIGHT("Weight"),
    TEMPERATURE("Temp"),
    AREA("Area"),
    VOLUME("Volume"),
    SPEED("Speed"),
    TIME("Time"),
    DATA("Data")
}

data class UnitDef(val code: String, val label: String, val toBase: Double)

object UnitConverterEngine {

    val unitsByCategory: Map<UnitCategory, List<UnitDef>> = mapOf(
        UnitCategory.LENGTH to listOf(
            UnitDef("m", "Meter (m)", 1.0),
            UnitDef("km", "Kilometer (km)", 1000.0),
            UnitDef("cm", "Centimeter (cm)", 0.01),
            UnitDef("mm", "Millimeter (mm)", 0.001),
            UnitDef("mi", "Mile (mi)", 1609.344),
            UnitDef("ft", "Foot (ft)", 0.3048),
            UnitDef("in", "Inch (in)", 0.0254),
            UnitDef("yd", "Yard (yd)", 0.9144)
        ),
        UnitCategory.WEIGHT to listOf(
            UnitDef("kg", "Kilogram (kg)", 1.0),
            UnitDef("g", "Gram (g)", 0.001),
            UnitDef("mg", "Milligram (mg)", 1e-6),
            UnitDef("lb", "Pound (lb)", 0.45359237),
            UnitDef("oz", "Ounce (oz)", 0.028349523),
            UnitDef("t", "Metric Ton (t)", 1000.0)
        ),
        UnitCategory.TEMPERATURE to listOf(
            UnitDef("C", "Celsius (°C)", 1.0),
            UnitDef("F", "Fahrenheit (°F)", 1.0),
            UnitDef("K", "Kelvin (K)", 1.0)
        ),
        UnitCategory.AREA to listOf(
            UnitDef("sqm", "Sq Meter (m²)", 1.0),
            UnitDef("sqkm", "Sq Km (km²)", 1_000_000.0),
            UnitDef("sqft", "Sq Foot (ft²)", 0.09290304),
            UnitDef("acre", "Acre", 4046.8564224),
            UnitDef("ha", "Hectare (ha)", 10_000.0)
        ),
        UnitCategory.VOLUME to listOf(
            UnitDef("L", "Liter (L)", 1.0),
            UnitDef("mL", "Milliliter (mL)", 0.001),
            UnitDef("gal", "US Gallon (gal)", 3.785411784),
            UnitDef("cup", "Cup (US)", 0.2365882365),
            UnitDef("m3", "Cubic Meter (m³)", 1000.0)
        ),
        UnitCategory.SPEED to listOf(
            UnitDef("kmh", "km/h", 1.0),
            UnitDef("ms", "m/s", 3.6),
            UnitDef("mph", "mph", 1.609344),
            UnitDef("kn", "Knot (kn)", 1.852)
        ),
        UnitCategory.TIME to listOf(
            UnitDef("s", "Second (s)", 1.0),
            UnitDef("min", "Minute (min)", 60.0),
            UnitDef("hr", "Hour (h)", 3600.0),
            UnitDef("day", "Day (d)", 86_400.0),
            UnitDef("wk", "Week (wk)", 604_800.0)
        ),
        UnitCategory.DATA to listOf(
            UnitDef("B", "Byte (B)", 1.0),
            UnitDef("KB", "Kilobyte (KB)", 1024.0),
            UnitDef("MB", "Megabyte (MB)", 1024.0 * 1024.0),
            UnitDef("GB", "Gigabyte (GB)", 1024.0.pow(3)),
            UnitDef("TB", "Terabyte (TB)", 1024.0.pow(4))
        )
    )

    fun convert(category: UnitCategory, value: Double, from: UnitDef, to: UnitDef): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        val converted = if (category == UnitCategory.TEMPERATURE) {
            val celsius = when (from.code) {
                "F" -> (value - 32.0) * 5.0 / 9.0
                "K" -> value - 273.15
                else -> value
            }
            when (to.code) {
                "F" -> celsius * 9.0 / 5.0 + 32.0
                "K" -> celsius + 273.15
                else -> celsius
            }
        } else {
            val baseVal = value * from.toBase
            baseVal / to.toBase
        }
        return CalculatorEngine.formatDouble(converted)
    }
}

object FinanceEngine {
    data class EmiResult(val monthlyEmi: Double, val totalInterest: Double, val totalPayable: Double)
    data class GstResult(val baseAmount: Double, val gstAmount: Double, val totalAmount: Double)
    data class DiscountResult(val finalPrice: Double, val savedAmount: Double)
    data class TipResult(val tipAmount: Double, val totalBill: Double, val perPerson: Double)

    fun calculateEmi(principal: Double, annualRatePct: Double, tenureMonths: Int): EmiResult {
        if (principal <= 0 || tenureMonths <= 0) return EmiResult(0.0, 0.0, 0.0)
        val r = (annualRatePct / 12.0) / 100.0
        val emi = if (r == 0.0) {
            principal / tenureMonths
        } else {
            val factor = (1.0 + r).pow(tenureMonths)
            principal * r * factor / (factor - 1.0)
        }
        val total = emi * tenureMonths
        return EmiResult(emi, (total - principal).coerceAtLeast(0.0), total)
    }

    fun calculateGst(amount: Double, ratePct: Double, isInclusive: Boolean): GstResult {
        if (amount <= 0) return GstResult(0.0, 0.0, 0.0)
        return if (isInclusive) {
            val base = amount * 100.0 / (100.0 + ratePct)
            val gst = amount - base
            GstResult(base, gst, amount)
        } else {
            val gst = amount * ratePct / 100.0
            GstResult(amount, gst, amount + gst)
        }
    }

    fun calculateDiscount(originalPrice: Double, discountPct: Double): DiscountResult {
        val safePrice = originalPrice.coerceAtLeast(0.0)
        val safePct = discountPct.coerceIn(0.0, 100.0)
        val saved = safePrice * safePct / 100.0
        return DiscountResult(safePrice - saved, saved)
    }

    fun calculateTip(bill: Double, tipPct: Double, people: Int): TipResult {
        val safeBill = bill.coerceAtLeast(0.0)
        val safePeople = people.coerceAtLeast(1)
        val tip = safeBill * tipPct.coerceAtLeast(0.0) / 100.0
        val total = safeBill + tip
        return TipResult(tip, total, total / safePeople)
    }

    fun formatMoney(value: Double): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return nf.format(if (value.isNaN() || value.isInfinite()) 0.0 else value)
    }
}

object HealthAndDateEngine {
    data class BmiResult(val bmi: Double, val category: String, val fraction: Float)
    data class AgeResult(val years: Int, val months: Int, val days: Int, val nextBirthdayDays: Long)
    data class DateDiffResult(val totalDays: Long, val weeks: Long, val approxMonths: Long, val approxYears: Double)

    fun calculateBmi(weightKg: Double, heightCm: Double): BmiResult {
        if (weightKg <= 0 || heightCm <= 0) return BmiResult(0.0, "Enter values", 0f)
        val hM = heightCm / 100.0
        val bmi = weightKg / (hM * hM)
        val cat = when {
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Healthy"
            bmi < 30.0 -> "Overweight"
            else -> "Obese"
        }
        val fraction = ((bmi - 12.0) / (40.0 - 12.0)).toFloat().coerceIn(0f, 1f)
        return BmiResult(bmi, cat, fraction)
    }

    fun calculateAge(birthYear: Int, birthMonth: Int, birthDay: Int): AgeResult? {
        return try {
            val birth = Calendar.getInstance().apply {
                isLenient = false
                set(birthYear, birthMonth - 1, birthDay, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val now = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (birth.after(now)) return null

            var years = now.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
            var months = now.get(Calendar.MONTH) - birth.get(Calendar.MONTH)
            var days = now.get(Calendar.DAY_OF_MONTH) - birth.get(Calendar.DAY_OF_MONTH)

            if (days < 0) {
                months--
                val prevMonth = (now.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            }
            if (months < 0) {
                years--
                months += 12
            }

            val nextBday = Calendar.getInstance().apply {
                set(now.get(Calendar.YEAR), birthMonth - 1, birthDay.coerceAtMost(28), 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
                if (before(now) || this == now) add(Calendar.YEAR, 1)
            }
            val diffDays = ((nextBday.timeInMillis - now.timeInMillis) / 86_400_000.0).roundToLong()
            AgeResult(years, months, days, diffDays)
        } catch (_: Exception) {
            null
        }
    }

    fun calculateDateDiff(
        y1: Int, m1: Int, d1: Int,
        y2: Int, m2: Int, d2: Int
    ): DateDiffResult? {
        return try {
            val c1 = Calendar.getInstance().apply {
                isLenient = false
                set(y1, m1 - 1, d1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val c2 = Calendar.getInstance().apply {
                isLenient = false
                set(y2, m2 - 1, d2, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val days = abs((c2.timeInMillis - c1.timeInMillis) / 86_400_000L)
            DateDiffResult(days, days / 7, days / 30, days / 365.25)
        } catch (_: Exception) {
            null
        }
    }
}
