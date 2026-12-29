package com.example.calculator.domain.common

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Locale

/**
 * ATM-style cent-shifting currency parser and formatter backed by `BigDecimal`.
 * Strips non-digits and wraps values within `0..MAX_CENTS` ($0.00–$99,999.99).
 */
object CurrencyInputParser {
    private const val MAX_CENTS: Long = 9_999_999L // $99,999.99 wrap cap (modulo 10,000,000 cents)
    private val ONE_HUNDRED = BigDecimal.valueOf(100)

    /**
     * Extracts digits from raw text, wraps cleanly within [0, MAX_CENTS], and returns cents.
     */
    fun parseCents(rawInput: String): Long {
        val digitsOnly = rawInput.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return 0L
        // Keep last 12 digits to avoid Long overflow before modulo wrap
        val safeDigits = if (digitsOnly.length > 12) digitsOnly.takeLast(12) else digitsOnly
        val rawCents = safeDigits.toLongOrNull() ?: 0L
        return rawCents % (MAX_CENTS + 1L)
    }

    fun centsToBigDecimal(cents: Long): BigDecimal =
        BigDecimal.valueOf(cents).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP)

    fun formatAmount(amount: BigDecimal, locale: Locale = Locale.US): String {
        val formatter = NumberFormat.getCurrencyInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return formatter.format(amount)
    }

    fun formatCents(cents: Long, locale: Locale = Locale.US): String =
        formatAmount(centsToBigDecimal(cents), locale)

    fun currencySymbol(locale: Locale = Locale.getDefault()): String =
        DecimalFormatSymbols.getInstance(locale).currencySymbol.ifBlank { "$" }

    fun decimalSeparator(locale: Locale = Locale.getDefault()): Char =
        DecimalFormatSymbols.getInstance(locale).monetaryDecimalSeparator
}
