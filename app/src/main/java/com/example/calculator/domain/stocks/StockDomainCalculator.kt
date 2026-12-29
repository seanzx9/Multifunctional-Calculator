package com.example.calculator.domain.stocks

import com.example.calculator.domain.common.CurrencyInputParser
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Pure `BigDecimal` price and percentage change calculator.
 * Returns zeroed results when quantity is 0, and reports `0%` when original price is 0.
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
        val absPercentChange: BigDecimal,
        val signedPerShareChange: BigDecimal
    ) {
        val absChange: BigDecimal
            get() = signedChange.abs()

        val absPerShareChange: BigDecimal
            get() = signedPerShareChange.abs()

        val direction: Direction
            get() = when {
                signedChange.signum() > 0 -> Direction.GAIN
                signedChange.signum() < 0 -> Direction.LOSS
                else -> Direction.NEUTRAL
            }

        fun formatAbsChange(locale: Locale = Locale.US): String =
            CurrencyInputParser.formatAmount(absChange, locale)

        fun formatAbsPerShareChange(locale: Locale = Locale.US): String =
            CurrencyInputParser.formatAmount(absPerShareChange, locale)

        fun formatAbsPercent(locale: Locale = Locale.US): String {
            val df = DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(locale))
            return "${df.format(absPercentChange)}%"
        }
    }

    fun calculate(quantity: BigDecimal, originalPrice: BigDecimal, newPrice: BigDecimal): Result {
        if (quantity.compareTo(BigDecimal.ZERO) == 0) {
            val zeroMoney = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
            return Result(
                signedChange = zeroMoney,
                absPercentChange = BigDecimal.ZERO,
                signedPerShareChange = zeroMoney
            )
        }

        val diff = newPrice.subtract(originalPrice)
        val signedChange = quantity.multiply(diff).setScale(2, RoundingMode.HALF_UP)
        val signedPerShareChange = diff.setScale(2, RoundingMode.HALF_UP)
        val absPercentChange = if (originalPrice.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO
        } else {
            diff.abs()
                .multiply(ONE_HUNDRED)
                .divide(originalPrice.abs(), 2, RoundingMode.HALF_UP)
        }
        return Result(
            signedChange = signedChange,
            absPercentChange = absPercentChange,
            signedPerShareChange = signedPerShareChange
        )
    }

    /**
     * Strips non-digits, keeps the trailing 10 digits to avoid `Long` overflow, and wraps within
     * `0..MAX_QUANTITY` (99,999,999).
     */
    fun sanitizeQuantity(raw: String): Long {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return 0L
        val safeDigits = if (digits.length > 10) digits.takeLast(10) else digits
        return (safeDigits.toLongOrNull() ?: 0L) % (MAX_QUANTITY + 1L)
    }
}
