package com.tasri.calculator.engine

import com.tasri.calculator.AngleMode
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

enum class UnitCategory(val label: String) {
    LENGTH("Length"),
    WEIGHT("Weight"),
    TEMPERATURE("Temperature"),
    AREA("Area"),
    VOLUME("Volume"),
    SPEED("Speed"),
    DATA("Data"),
    TIME("Time")
}

/**
 * One unit. Instances only come from [UnitConverter] (they are shared constants), so they can be compared with `==`
 * and used as list items / keys. [id] is unique across all categories (`length.ft`) and safe to persist.
 */
class UnitDef internal constructor(
    val category: UnitCategory,
    val id: String,
    /** Short symbol for the UI, e.g. `ft`, `km/h`, `°F`, `m²`. */
    val symbol: String,
    /** Full name, e.g. `Foot`. */
    val name: String,
    private val toBase: (BigDecimal) -> BigDecimal,
    private val fromBase: (BigDecimal) -> BigDecimal
) {
    internal fun toBaseValue(value: BigDecimal): BigDecimal = toBase(value)
    internal fun fromBaseValue(base: BigDecimal): BigDecimal = fromBase(base)
    override fun toString(): String = "$symbol ($id)"
}

data class UnitConversionRow(val unit: UnitDef, val value: BigDecimal, val text: String)

sealed interface ConversionResult {
    data class Success(val value: BigDecimal, val text: String) : ConversionResult
    data class Failure(val message: String) : ConversionResult
}

sealed interface ConversionListResult {
    /** [input] is the evaluated value in the source unit; [rows] has one row per unit of the category, in order. */
    data class Success(val input: BigDecimal, val rows: List<UnitConversionRow>) : ConversionListResult
    data class Failure(val message: String) : ConversionListResult
}

/** [feet] and [inches] are both non-negative; [isNegative] carries the sign of the whole length. */
data class FeetInches(val feet: BigDecimal, val inches: BigDecimal, val isNegative: Boolean = false)

/**
 * Offline unit converter. Everything is `BigDecimal` with `MathContext(32)`; no `Double` anywhere.
 *
 * Exactness: every factor is an exact decimal or an exact fraction (km/h = 5/18 m/s, knot = 463/900 m/s), and
 * multiplications happen before divisions, so conversions whose true result is a terminating decimal are exact
 * (`36 km/h -> 10 m/s`, `1 acre -> 43560 sq ft`, `100 °C -> 212 °F`). Temperature is a real affine conversion
 * through °C. Other results are rounded to 32 significant digits (the UI shows 15 via `CalculatorEngine.format`).
 *
 * Definitions worth knowing
 *  - Volume is **US customary** (gallon = 3.785411784 L; cup, tbsp, tsp, fl oz derived from it).
 *  - Weight `oz` / `lb` are avoirdupois. **Tola / vori** = 11.6638038 g (180 grains; jewellers often round to
 *    11.664 g, a 0.002% difference).
 *  - Area **shotok / decimal** = 1/100 acre = 435.6 sq ft. **Katha** = 720 sq ft and **bigha** = 20 katha =
 *    14,400 sq ft (the Bangladesh standard; the old units differ between regions and countries).
 *  - Data: `KB/MB/GB/TB` are decimal (1000), `KiB/MiB/GiB/TiB` are binary (1024).
 *  - **Year** = 365.25 days (Julian year, 31,557,600 s).
 */
object UnitConverter {

    val MC: MathContext = MathContext(32, RoundingMode.HALF_EVEN)

    private val ONE = BigDecimal.ONE
    private val TWELVE = BigDecimal.valueOf(12)
    private val INCH_IN_CM = BigDecimal("2.54")

    // ------------------------------------------------------------------------------------------
    // Unit tables
    // ------------------------------------------------------------------------------------------

    private fun divide(a: BigDecimal, b: BigDecimal): BigDecimal = a.divide(b, MC)

    /** base = value x factor / divisor. */
    private fun linear(
        category: UnitCategory, key: String, symbol: String, name: String, factor: String, divisor: String = "1"
    ): UnitDef {
        val num = BigDecimal(factor)
        val den = BigDecimal(divisor)
        return UnitDef(
            category, "${category.name.lowercase()}.$key", symbol, name,
            toBase = { v -> divide(v.multiply(num), den) },
            fromBase = { b -> divide(b.multiply(den), num) }
        )
    }

    private val LENGTH = listOf(
        linear(UnitCategory.LENGTH, "mm", "mm", "Millimeter", "0.001"),
        linear(UnitCategory.LENGTH, "cm", "cm", "Centimeter", "0.01"),
        linear(UnitCategory.LENGTH, "m", "m", "Meter", "1"),
        linear(UnitCategory.LENGTH, "km", "km", "Kilometer", "1000"),
        linear(UnitCategory.LENGTH, "in", "in", "Inch", "0.0254"),
        linear(UnitCategory.LENGTH, "ft", "ft", "Foot", "0.3048"),
        linear(UnitCategory.LENGTH, "yd", "yd", "Yard", "0.9144"),
        linear(UnitCategory.LENGTH, "mi", "mi", "Mile", "1609.344")
    )

    private val WEIGHT = listOf(
        linear(UnitCategory.WEIGHT, "mg", "mg", "Milligram", "0.001"),
        linear(UnitCategory.WEIGHT, "g", "g", "Gram", "1"),
        linear(UnitCategory.WEIGHT, "kg", "kg", "Kilogram", "1000"),
        linear(UnitCategory.WEIGHT, "t", "t", "Metric ton", "1000000"),
        linear(UnitCategory.WEIGHT, "oz", "oz", "Ounce", "28.349523125"),
        linear(UnitCategory.WEIGHT, "lb", "lb", "Pound", "453.59237"),
        linear(UnitCategory.WEIGHT, "tola", "tola", "Tola / Vori", "11.6638038")
    )

    private val TEMPERATURE = listOf(
        UnitDef(UnitCategory.TEMPERATURE, "temperature.c", "\u00B0C", "Celsius",
            toBase = { v -> v.round(MC) },
            fromBase = { b -> b.round(MC) }),
        UnitDef(UnitCategory.TEMPERATURE, "temperature.f", "\u00B0F", "Fahrenheit",
            toBase = { v -> divide(v.subtract(BigDecimal(32)).multiply(BigDecimal(5)), BigDecimal(9)) },
            fromBase = { b -> divide(b.multiply(BigDecimal(9)), BigDecimal(5)).add(BigDecimal(32)) }),
        UnitDef(UnitCategory.TEMPERATURE, "temperature.k", "K", "Kelvin",
            toBase = { v -> v.subtract(BigDecimal("273.15")) },
            fromBase = { b -> b.add(BigDecimal("273.15")) })
    )

    private val AREA = listOf(
        linear(UnitCategory.AREA, "sqmm", "mm\u00B2", "Square millimeter", "0.000001"),
        linear(UnitCategory.AREA, "sqcm", "cm\u00B2", "Square centimeter", "0.0001"),
        linear(UnitCategory.AREA, "sqm", "m\u00B2", "Square meter", "1"),
        linear(UnitCategory.AREA, "sqkm", "km\u00B2", "Square kilometer", "1000000"),
        linear(UnitCategory.AREA, "sqft", "ft\u00B2", "Square foot", "0.09290304"),
        linear(UnitCategory.AREA, "acre", "acre", "Acre", "4046.8564224"),
        linear(UnitCategory.AREA, "hectare", "ha", "Hectare", "10000"),
        linear(UnitCategory.AREA, "shotok", "shotok", "Shotok / Decimal", "40.468564224"),
        linear(UnitCategory.AREA, "katha", "katha", "Katha", "66.8901888"),
        linear(UnitCategory.AREA, "bigha", "bigha", "Bigha", "1337.803776")
    )

    private val VOLUME = listOf(
        linear(UnitCategory.VOLUME, "ml", "mL", "Milliliter", "1"),
        linear(UnitCategory.VOLUME, "l", "L", "Liter", "1000"),
        linear(UnitCategory.VOLUME, "tsp", "tsp", "Teaspoon (US)", "4.92892159375"),
        linear(UnitCategory.VOLUME, "tbsp", "tbsp", "Tablespoon (US)", "14.78676478125"),
        linear(UnitCategory.VOLUME, "cup", "cup", "Cup (US)", "236.5882365"),
        linear(UnitCategory.VOLUME, "floz", "fl oz", "Fluid ounce (US)", "29.5735295625"),
        linear(UnitCategory.VOLUME, "gal", "gal", "Gallon (US)", "3785.411784")
    )

    private val SPEED = listOf(
        linear(UnitCategory.SPEED, "kmh", "km/h", "Kilometers per hour", "5", "18"),
        linear(UnitCategory.SPEED, "mph", "mph", "Miles per hour", "0.44704"),
        linear(UnitCategory.SPEED, "ms", "m/s", "Meters per second", "1"),
        linear(UnitCategory.SPEED, "kn", "kn", "Knots", "463", "900")
    )

    private val DATA = listOf(
        linear(UnitCategory.DATA, "bit", "bit", "Bit", "0.125"),
        linear(UnitCategory.DATA, "byte", "B", "Byte", "1"),
        linear(UnitCategory.DATA, "kb", "KB", "Kilobyte", "1000"),
        linear(UnitCategory.DATA, "kib", "KiB", "Kibibyte", "1024"),
        linear(UnitCategory.DATA, "mb", "MB", "Megabyte", "1000000"),
        linear(UnitCategory.DATA, "mib", "MiB", "Mebibyte", "1048576"),
        linear(UnitCategory.DATA, "gb", "GB", "Gigabyte", "1000000000"),
        linear(UnitCategory.DATA, "gib", "GiB", "Gibibyte", "1073741824"),
        linear(UnitCategory.DATA, "tb", "TB", "Terabyte", "1000000000000"),
        linear(UnitCategory.DATA, "tib", "TiB", "Tebibyte", "1099511627776")
    )

    private val TIME = listOf(
        linear(UnitCategory.TIME, "ms", "ms", "Millisecond", "0.001"),
        linear(UnitCategory.TIME, "s", "s", "Second", "1"),
        linear(UnitCategory.TIME, "min", "min", "Minute", "60"),
        linear(UnitCategory.TIME, "hr", "hr", "Hour", "3600"),
        linear(UnitCategory.TIME, "day", "day", "Day", "86400"),
        linear(UnitCategory.TIME, "week", "week", "Week", "604800"),
        linear(UnitCategory.TIME, "year", "year", "Year (365.25 days)", "31557600")
    )

    private val BY_CATEGORY: Map<UnitCategory, List<UnitDef>> = mapOf(
        UnitCategory.LENGTH to LENGTH, UnitCategory.WEIGHT to WEIGHT, UnitCategory.TEMPERATURE to TEMPERATURE,
        UnitCategory.AREA to AREA, UnitCategory.VOLUME to VOLUME, UnitCategory.SPEED to SPEED,
        UnitCategory.DATA to DATA, UnitCategory.TIME to TIME
    )

    private val BY_ID: Map<String, UnitDef> = BY_CATEGORY.values.flatten().associateBy { it.id }

    private val DEFAULT_PAIRS: Map<UnitCategory, Pair<String, String>> = mapOf(
        UnitCategory.LENGTH to ("length.m" to "length.ft"),
        UnitCategory.WEIGHT to ("weight.kg" to "weight.lb"),
        UnitCategory.TEMPERATURE to ("temperature.c" to "temperature.f"),
        UnitCategory.AREA to ("area.sqm" to "area.sqft"),
        UnitCategory.VOLUME to ("volume.l" to "volume.gal"),
        UnitCategory.SPEED to ("speed.kmh" to "speed.mph"),
        UnitCategory.DATA to ("data.gb" to "data.mb"),
        UnitCategory.TIME to ("time.hr" to "time.min")
    )

    private val defaultEngine = CalculatorEngine()

    // ------------------------------------------------------------------------------------------
    // Lookup
    // ------------------------------------------------------------------------------------------

    val categories: List<UnitCategory> get() = UnitCategory.entries

    /** The units of [category] in display order. */
    fun units(category: UnitCategory): List<UnitDef> = BY_CATEGORY.getValue(category)

    /** The unit with this [UnitDef.id] (as stored by the UI), or null. */
    fun find(id: String): UnitDef? = BY_ID[id]

    /** A sensible (from, to) pair to show when a category is opened. */
    fun defaults(category: UnitCategory): Pair<UnitDef, UnitDef> {
        val (from, to) = DEFAULT_PAIRS.getValue(category)
        return BY_ID.getValue(from) to BY_ID.getValue(to)
    }

    // ------------------------------------------------------------------------------------------
    // Conversion
    // ------------------------------------------------------------------------------------------

    /**
     * [value] in [from] expressed in [to]. Throws [IllegalArgumentException] if the categories differ (use
     * [convertExpression] for a non-throwing, text-in / text-out variant).
     */
    fun convert(from: UnitDef, to: UnitDef, value: BigDecimal): BigDecimal {
        require(from.category == to.category) { "Cannot convert ${from.category} to ${to.category}" }
        if (from === to) return value.round(MC).stripTrailingZeros()
        return to.fromBaseValue(from.toBaseValue(value)).round(MC).stripTrailingZeros()
    }

    /** [value] in [from] expressed in every unit of its category (the source unit included, with the same value). */
    fun convertToAll(from: UnitDef, value: BigDecimal, engine: CalculatorEngine = defaultEngine): List<UnitConversionRow> =
        units(from.category).map { unit ->
            val converted = convert(from, unit, value)
            UnitConversionRow(unit, converted, engine.format(converted))
        }

    /**
     * Evaluates [expression] with the calculator engine (`3×450`, `(2+3)×1.5`, `12.5`, ...) and converts the result.
     * Never throws: a bad expression or incompatible units come back as [ConversionResult.Failure].
     */
    fun convertExpression(
        expression: String, from: UnitDef, to: UnitDef, engine: CalculatorEngine = defaultEngine
    ): ConversionResult {
        if (from.category != to.category) return ConversionResult.Failure("Units are not compatible")
        return when (val evaluated = engine.evaluate(expression, AngleMode.DEG)) {
            is EvalResult.Failure -> ConversionResult.Failure(evaluated.message)
            is EvalResult.Success -> try {
                val converted = convert(from, to, evaluated.value)
                ConversionResult.Success(converted, engine.format(converted))
            } catch (e: ArithmeticException) {
                ConversionResult.Failure(ErrorKind.OVERFLOW.message)
            }
        }
    }

    /** Like [convertExpression], but to every unit of the category at once. */
    fun convertExpressionToAll(
        expression: String, from: UnitDef, engine: CalculatorEngine = defaultEngine
    ): ConversionListResult =
        when (val evaluated = engine.evaluate(expression, AngleMode.DEG)) {
            is EvalResult.Failure -> ConversionListResult.Failure(evaluated.message)
            is EvalResult.Success -> try {
                ConversionListResult.Success(evaluated.value, convertToAll(from, evaluated.value, engine))
            } catch (e: ArithmeticException) {
                ConversionListResult.Failure(ErrorKind.OVERFLOW.message)
            }
        }

    // ------------------------------------------------------------------------------------------
    // Feet and inches
    // ------------------------------------------------------------------------------------------

    /** `5 ft 7 in` -> centimeters. Either part may be fractional or negative. */
    fun feetInchesToCm(feet: BigDecimal, inches: BigDecimal): BigDecimal =
        feet.multiply(TWELVE).add(inches).multiply(INCH_IN_CM).round(MC).stripTrailingZeros()

    /**
     * Centimeters -> whole feet + inches (`170.18` -> 5 ft 7 in). With [inchDecimals] >= 0 the inches are rounded
     * (half up) to that many decimals and a result of 12 in carries into the feet (`5 ft 11.96 in` -> `6 ft 0 in`
     * at 1 decimal). The default keeps full precision.
     */
    fun cmToFeetInches(cm: BigDecimal, inchDecimals: Int = -1): FeetInches {
        val negative = cm.signum() < 0
        val totalInches = divide(cm.abs(), INCH_IN_CM)
        var feet = totalInches.divide(TWELVE, 0, RoundingMode.DOWN)
        var inches = totalInches.subtract(feet.multiply(TWELVE))
        if (inchDecimals >= 0) {
            inches = inches.setScale(inchDecimals, RoundingMode.HALF_UP)
            if (inches.compareTo(TWELVE) >= 0) {
                feet = feet.add(ONE)
                inches = inches.subtract(TWELVE)
            }
        }
        val cleanInches = if (inches.signum() == 0) BigDecimal.ZERO else inches.stripTrailingZeros()
        val cleanFeet = feet                                   // whole number, scale 0
        return FeetInches(cleanFeet, cleanInches, isNegative = negative && (cleanFeet.signum() != 0 || cleanInches.signum() != 0))
    }
}
