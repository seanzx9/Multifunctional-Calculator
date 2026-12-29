package com.example.calculator.domain.stocks

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/**
 * Pure, Context-free price and percentage change calculator using BigDecimal precision.
 */
object StockDomainCalculator {
    private val ONE_HUNDRED = BigDecimal.valueOf(100)
    private const val MAX_QUANTITY = 99_999_999L

    enum class Direction {
        GAIN,
        LOSS,
        NEUTRAL
    }

    data class Result(
        val signedChange: BigDecimal,
        val absPercentChange: BigDecimal
    ) {
        val absChange: BigDecimal
            get() = signedChange.abs()

        val direction: Direction
            get() = when {
                signedChange.signum() > 0 -> Direction.GAIN
                signedChange.signum() < 0 -> Direction.LOSS
                else -> Direction.NEUTRAL
            }

        fun formatAbsChange(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(absChange)

        fun formatAbsPercent(locale: Locale = Locale.US): String {
            val df = DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(locale))
            return "${df.format(absPercentChange)}%"
        }
    }

    fun calculate(quantity: BigDecimal, originalPrice: BigDecimal, newPrice: BigDecimal): Result {
        if (quantity.compareTo(BigDecimal.ZERO) == 0) {
            return Result(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal.ZERO)
        }

        val diff = newPrice.subtract(originalPrice)
        val signedChange = quantity.multiply(diff).setScale(2, RoundingMode.HALF_UP)
        val absPercentChange = if (originalPrice.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO
        } else {
            diff.abs()
                .multiply(ONE_HUNDRED)
                .divide(originalPrice.abs(), 2, RoundingMode.HALF_UP)
        }
        return Result(signedChange = signedChange, absPercentChange = absPercentChange)
    }

    fun sanitizeQuantity(raw: String): Long {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return 0L
        val safeDigits = if (digits.length > 10) digits.takeLast(10) else digits
        return (safeDigits.toLongOrNull() ?: 0L) % (MAX_QUANTITY + 1L)
    }
}
