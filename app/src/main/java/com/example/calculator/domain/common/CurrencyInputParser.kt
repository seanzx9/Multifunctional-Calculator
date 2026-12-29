package com.example.calculator.domain.common

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Pure, BigDecimal-backed ATM-style cent-shifting currency input parser and formatter.
 * Keeps cent precision exact and never crashes on empty, non-USD, or oversized inputs.
 */
object CurrencyInputParser {
    private const val MAX_CENTS: Long = 9_999_999L // $99,999.99 (matches legacy % 100000 wrap cap)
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

    fun formatCents(cents: Long, locale: Locale = Locale.US): String =
        NumberFormat.getCurrencyInstance(locale).format(centsToBigDecimal(cents))
}
