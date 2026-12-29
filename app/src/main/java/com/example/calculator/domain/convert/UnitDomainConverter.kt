package com.example.calculator.domain.convert

import java.io.BufferedReader
import java.io.Reader
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Currency
import java.util.Locale

/**
 * Pure `BigDecimal` (`HALF_EVEN`, `DECIMAL128`) unit and currency converter across 9 categories.
 * Linear categories store conversion factors to their SI/base unit (kg, m, m², L, m/s, s).
 * Currency conversions pivot through EUR using ECB rates and return
 * [ConversionResult.RatesUnavailable] when rates are missing or non-positive.
 */
object UnitDomainConverter {
    private val ROUNDING_MODE = RoundingMode.HALF_EVEN
    private val RANGE = MathContext.DECIMAL128
    private val SCIENTIFIC_UPPER = BigDecimal("999999")
    private val SCIENTIFIC_LOWER = BigDecimal("0.001")
    private val PI = BigDecimal("3.1415926535897932384626433832795029")
    private val ONE_EIGHTY = BigDecimal("180")
    private val FIVE = BigDecimal("5")
    private val NINE = BigDecimal("9")
    private val THIRTY_TWO = BigDecimal("32")
    private val KELVIN_OFFSET = BigDecimal("273.15")

    enum class Category(
        val defaultInput: String,
        val defaultFromIndex: Int,
        val defaultToIndex: Int
    ) {
        TEMPERATURE("70", 0, 1),
        ANGLE("1", 0, 1),
        MASS("1", 1, 6),
        LENGTH("1", 1, 8),
        AREA("1", 1, 3),
        VOLUME("1", 0, 6),
        SPEED("60", 0, 2),
        TIME("60", 3, 4),
        CURRENCY("1", 0, 1)
    }

    data class UnitSpec(
        val id: String,
        val displayName: String,
        val factorToBase: BigDecimal? = null,
        val currencyCode: String? = null
    )

    sealed interface ConversionResult {
        data object Empty : ConversionResult
        data class Success(val formatted: String) : ConversionResult
        data object RatesUnavailable : ConversionResult
        data object InvalidInput : ConversionResult
    }

    val unitsByCategory: Map<Category, List<UnitSpec>> = mapOf(
        Category.TEMPERATURE to listOf(
            UnitSpec("F", "Fahrenheit"),
            UnitSpec("C", "Celsius"),
            UnitSpec("K", "Kelvin")
        ),
        Category.ANGLE to listOf(
            UnitSpec("rad", "Radians"),
            UnitSpec("deg", "Degrees")
        ),
        Category.MASS to listOf(
            UnitSpec("mt", "Metric ton", BigDecimal("1000")),
            UnitSpec("kg", "Kilogram", BigDecimal.ONE),
            UnitSpec("g", "Gram", BigDecimal("0.001")),
            UnitSpec("mg", "Milligram", BigDecimal("0.000001")),
            UnitSpec("ug", "Microgram", BigDecimal("0.000000001")),
            UnitSpec("ust", "US ton", BigDecimal("907.18474")),
            UnitSpec("lb", "Pound", BigDecimal("0.45359237")),
            UnitSpec("oz", "Ounce", BigDecimal("0.028349523125"))
        ),
        Category.LENGTH to listOf(
            UnitSpec("km", "Kilometer", BigDecimal("1000")),
            UnitSpec("m", "Meter", BigDecimal.ONE),
            UnitSpec("cm", "Centimeter", BigDecimal("0.01")),
            UnitSpec("mm", "Millimeter", BigDecimal("0.001")),
            UnitSpec("um", "Micrometer", BigDecimal("0.000001")),
            UnitSpec("nm", "Nanometer", BigDecimal("0.000000001")),
            UnitSpec("mi", "Mile", BigDecimal("1609.344")),
            UnitSpec("yd", "Yard", BigDecimal("0.9144")),
            UnitSpec("ft", "Foot", BigDecimal("0.3048")),
            UnitSpec("in", "Inch", BigDecimal("0.0254")),
            UnitSpec("mil", "Mil", BigDecimal("0.0000254"))
        ),
        Category.AREA to listOf(
            UnitSpec("km2", "Square kilometer", BigDecimal("1000000")),
            UnitSpec("m2", "Square meter", BigDecimal.ONE),
            UnitSpec("mi2", "Square mile", BigDecimal("2589988.110336")),
            UnitSpec("yd2", "Square yard", BigDecimal("0.83612736")),
            UnitSpec("ft2", "Square foot", BigDecimal("0.09290304")),
            UnitSpec("in2", "Square inch", BigDecimal("0.00064516")),
            UnitSpec("ha", "Hectare", BigDecimal("10000")),
            UnitSpec("ac", "Acre", BigDecimal("4046.8564224"))
        ),
        Category.VOLUME to listOf(
            UnitSpec("L", "Liter", BigDecimal.ONE),
            UnitSpec("mL", "Milliliter", BigDecimal("0.001")),
            UnitSpec("m3", "Cubic meter", BigDecimal("1000")),
            UnitSpec("gal", "Gallon", BigDecimal("3.785411784")),
            UnitSpec("qt", "Quart", BigDecimal("0.946352946")),
            UnitSpec("pt", "Pint", BigDecimal("0.473176473")),
            UnitSpec("cup", "Cup", BigDecimal("0.2365882365")),
            UnitSpec("floz", "Fluid ounce", BigDecimal("0.0295735295625")),
            UnitSpec("tbsp", "Tablespoon", BigDecimal("0.01478676478125")),
            UnitSpec("tsp", "Teaspoon", BigDecimal("0.00492892159375")),
            UnitSpec("yd3", "Cubic yard", BigDecimal("764.554857984")),
            UnitSpec("ft3", "Cubic foot", BigDecimal("28.316846592")),
            UnitSpec("in3", "Cubic inch", BigDecimal("0.016387064"))
        ),
        Category.SPEED to listOf(
            UnitSpec("mph", "Miles per hour", BigDecimal("0.44704")),
            UnitSpec("fps", "Foot per second", BigDecimal("0.3048")),
            UnitSpec("kmh", "Kilometer per hour", BigDecimal.ONE.divide(BigDecimal("3.6"), RANGE)),
            UnitSpec("mps", "Meter per second", BigDecimal.ONE),
            UnitSpec("kt", "Knot", BigDecimal("1.852").divide(BigDecimal("3.6"), RANGE))
        ),
        Category.TIME to listOf(
            UnitSpec("ns", "Nanosecond", BigDecimal("0.000000001")),
            UnitSpec("us", "Microsecond", BigDecimal("0.000001")),
            UnitSpec("ms", "Millisecond", BigDecimal("0.001")),
            UnitSpec("s", "Second", BigDecimal.ONE),
            UnitSpec("min", "Minute", BigDecimal("60")),
            UnitSpec("h", "Hour", BigDecimal("3600")),
            UnitSpec("d", "Day", BigDecimal("86400")),
            UnitSpec("wk", "Week", BigDecimal("604800")),
            UnitSpec("mo", "Month", BigDecimal("2592000")),
            UnitSpec("yr", "Year", BigDecimal("31536000")),
            UnitSpec("dec", "Decade", BigDecimal("315360000")),
            UnitSpec("cen", "Century", BigDecimal("3153600000"))
        ),
        Category.CURRENCY to listOf(
            UnitSpec("AUD", "Australian dollar (AUD)", currencyCode = "AUD"),
            UnitSpec("GBP", "British pound (GBP)", currencyCode = "GBP"),
            UnitSpec("CAD", "Canadian dollar (CAD)", currencyCode = "CAD"),
            UnitSpec("CNY", "Chinese yuan (CNY)", currencyCode = "CNY"),
            UnitSpec("EUR", "Euro (EUR)", currencyCode = "EUR"),
            UnitSpec("HKD", "Hong Kong dollar (HKD)", currencyCode = "HKD"),
            UnitSpec("INR", "Indian rupee (INR)", currencyCode = "INR"),
            UnitSpec("JPY", "Japanese yen (JPY)", currencyCode = "JPY"),
            UnitSpec("KRW", "Korean won (KRW)", currencyCode = "KRW"),
            UnitSpec("MXN", "Mexican peso (MXN)", currencyCode = "MXN"),
            UnitSpec("NZD", "New Zealand dollar (NZD)", currencyCode = "NZD"),
            UnitSpec("RUB", "Russian ruble (RUB)", currencyCode = "RUB"),
            UnitSpec("SGD", "Singapore dollar (SGD)", currencyCode = "SGD"),
            UnitSpec("ZAR", "South African rand (ZAR)", currencyCode = "ZAR"),
            UnitSpec("CHF", "Swiss franc (CHF)", currencyCode = "CHF"),
            UnitSpec("USD", "US dollar (USD)", currencyCode = "USD")
        )
    )

    fun unitsFor(category: Category): List<UnitSpec> = unitsByCategory.getValue(category)

    /**
     * Picks the device locale's currency paired with USD, falling back to USD -> EUR for USD or
     * unsupported locales.
     */
    fun defaultCurrencyPair(locale: Locale = Locale.getDefault()): Pair<UnitSpec, UnitSpec> {
        val currencies = unitsFor(Category.CURRENCY)
        val usd = currencies.first { it.currencyCode == "USD" }
        val eur = currencies.first { it.currencyCode == "EUR" }
        val localCode = try {
            Currency.getInstance(locale)?.currencyCode
        } catch (_: Exception) {
            null
        }
        val localUnit = localCode?.let { code ->
            currencies.firstOrNull { it.currencyCode == code }
        }
        return when {
            localUnit == null || localUnit.currencyCode == "USD" -> usd to eur
            else -> localUnit to usd
        }
    }

    fun convert(
        category: Category,
        rawValue: String,
        fromUnit: UnitSpec,
        toUnit: UnitSpec,
        currencyRates: Map<String, BigDecimal> = emptyMap()
    ): ConversionResult {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty() || trimmed == "-" || trimmed == "." || trimmed == "-.") {
            return ConversionResult.Empty
        }

        val input = try {
            BigDecimal(trimmed)
        } catch (_: NumberFormatException) {
            return ConversionResult.InvalidInput
        }

        return when (category) {
            Category.TEMPERATURE -> ConversionResult.Success(convertTemperature(input, fromUnit, toUnit))
            Category.ANGLE -> ConversionResult.Success(convertAngle(input, fromUnit, toUnit))
            Category.TIME -> ConversionResult.Success(convertLinear(input, fromUnit, toUnit, isTime = true))
            Category.CURRENCY -> convertCurrency(input, fromUnit, toUnit, currencyRates)
            else -> ConversionResult.Success(convertLinear(input, fromUnit, toUnit, isTime = false))
        }
    }

    private fun convertTemperature(orig: BigDecimal, from: UnitSpec, to: UnitSpec): String {
        val celsius = when (from.id) {
            "F" -> orig.subtract(THIRTY_TWO, RANGE).multiply(FIVE, RANGE).divide(NINE, RANGE)
            "C" -> orig
            "K" -> orig.subtract(KELVIN_OFFSET, RANGE)
            else -> throw IllegalArgumentException("Unknown temperature unit: ${from.id}")
        }
        val target = when (to.id) {
            "F" -> celsius.multiply(NINE, RANGE).divide(FIVE, RANGE).add(THIRTY_TWO, RANGE)
            "C" -> celsius
            "K" -> celsius.add(KELVIN_OFFSET, RANGE)
            else -> throw IllegalArgumentException("Unknown temperature unit: ${to.id}")
        }
        val ans = target.setScale(2, ROUNDING_MODE)
        return if (ans.compareTo(BigDecimal.ZERO) == 0) "0" else ans.stripTrailingZeros().toPlainString()
    }

    private fun convertAngle(orig: BigDecimal, from: UnitSpec, to: UnitSpec): String {
        val symbols = DecimalFormatSymbols.getInstance(Locale.ROOT)
        val result: BigDecimal
        val pattern: String
        when {
            from.id == to.id -> {
                result = orig
                pattern = "0.########"
            }
            from.id == "rad" && to.id == "deg" -> {
                result = orig.multiply(ONE_EIGHTY, RANGE).divide(PI, RANGE)
                pattern = "0.#####"
            }
            from.id == "deg" && to.id == "rad" -> {
                result = orig.multiply(PI, RANGE).divide(ONE_EIGHTY, RANGE)
                pattern = "0.########"
            }
            else -> throw IllegalArgumentException("Unknown angle conversion: ${from.id} -> ${to.id}")
        }
        val df = DecimalFormat(pattern, symbols).apply {
            roundingMode = ROUNDING_MODE
        }
        val formatted = df.format(result)
        return if (formatted == "-0") "0" else formatted
    }

    private fun convertLinear(
        orig: BigDecimal,
        from: UnitSpec,
        to: UnitSpec,
        isTime: Boolean
    ): String {
        val fromFactor = requireNotNull(from.factorToBase) { "Missing factor for ${from.id}" }
        val toFactor = requireNotNull(to.factorToBase) { "Missing factor for ${to.id}" }
        val con = if (from.id == to.id) {
            orig
        } else {
            orig.multiply(fromFactor, RANGE).divide(toFactor, RANGE)
        }

        val absCon = con.abs()
        // Time keeps extra fractional precision for sub-second values (e.g. ns/µs -> s).
        val scale = if (isTime) {
            when {
                absCon > BigDecimal.valueOf(100) -> 1
                absCon > BigDecimal.ONE -> 2
                else -> 15
            }
        } else {
            when {
                absCon > BigDecimal.valueOf(100) -> 2
                absCon > BigDecimal.ONE -> 4
                else -> 10
            }
        }
        return formatWithScientificThreshold(con.setScale(scale, ROUNDING_MODE))
    }

    private fun convertCurrency(
        orig: BigDecimal,
        from: UnitSpec,
        to: UnitSpec,
        rates: Map<String, BigDecimal>
    ): ConversionResult {
        val fromCode = from.currencyCode ?: return ConversionResult.InvalidInput
        val toCode = to.currencyCode ?: return ConversionResult.InvalidInput

        if (fromCode == toCode) {
            return ConversionResult.Success(orig.setScale(2, ROUNDING_MODE).toPlainString())
        }

        val eurAmount = if (fromCode == "EUR") {
            orig
        } else {
            val fromRate = rates[fromCode] ?: return ConversionResult.RatesUnavailable
            if (fromRate.compareTo(BigDecimal.ZERO) <= 0) return ConversionResult.RatesUnavailable
            orig.divide(fromRate, RANGE)
        }

        val converted = if (toCode == "EUR") {
            eurAmount
        } else {
            val toRate = rates[toCode] ?: return ConversionResult.RatesUnavailable
            if (toRate.compareTo(BigDecimal.ZERO) <= 0) return ConversionResult.RatesUnavailable
            eurAmount.multiply(toRate, RANGE)
        }

        return ConversionResult.Success(converted.setScale(2, ROUNDING_MODE).toPlainString())
    }

    private fun formatWithScientificThreshold(ans: BigDecimal): String {
        if (ans.compareTo(BigDecimal.ZERO) == 0) return "0"
        val stripped = ans.stripTrailingZeros()
        val absAns = stripped.abs()
        return if (absAns > SCIENTIFIC_UPPER || absAns < SCIENTIFIC_LOWER) {
            stripped.toString().lowercase(Locale.ROOT)
        } else {
            stripped.toPlainString()
        }
    }

    private const val MAX_RATES_LINES = 500
    private const val MAX_RATES_LINE_LENGTH = 256

    /**
     * Parses cached rates.txt lines in "USD:1.085" format, skipping malformed/blank lines safely.
     */
    fun parseRates(reader: Reader): Map<String, BigDecimal> {
        val rates = LinkedHashMap<String, BigDecimal>()
        BufferedReader(reader).useLines { lines ->
            lines.take(MAX_RATES_LINES).forEach { line ->
                if (line.length > MAX_RATES_LINE_LENGTH) return@forEach
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    val parts = trimmed.split(":")
                    if (parts.size == 2) {
                        val code = parts[0].trim()
                        val rate = parts[1].trim().toBigDecimalOrNull()
                        if (code.isNotEmpty() && rate != null && rate.signum() > 0) {
                            rates[code] = rate
                        }
                    }
                }
            }
        }
        return rates
    }

    fun serializeRates(rates: Map<String, BigDecimal>): String =
        rates.entries.joinToString(separator = "\n", postfix = "\n") { (code, rate) ->
            "$code:${rate.toPlainString()}"
        }
}
