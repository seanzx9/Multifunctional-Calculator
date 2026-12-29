package com.example.calculator.domain.tips

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Pure `BigDecimal` tip and bill-split calculator supporting simple mode and advanced mode
 * with up to [MAX_EXTRA_CHARGES] dollar or percentage charges.
 * Tip percentages are bounded to `[MIN_TIP_PERCENT, MAX_TIP_PERCENT]` and split counts to
 * `[MIN_SPLIT, MAX_SPLIT]`.
 */
object TipDomainCalculator {
    const val MIN_TIP_PERCENT = 0
    const val MAX_TIP_PERCENT = 99
    const val MIN_SPLIT = 1
    const val MAX_SPLIT = 99
    const val MAX_EXTRA_CHARGES = 10

    private val ONE_HUNDRED = BigDecimal.valueOf(100)
    private const val CALC_SCALE = 10

    enum class ChargeValueType {
        AMOUNT,
        PERCENT
    }

    data class ExtraChargeInput(
        val valueType: ChargeValueType,
        val amount: BigDecimal = BigDecimal.ZERO,
        val percent: BigDecimal = BigDecimal.ZERO
    )

    data class Result(
        val totalPerPerson: BigDecimal,
        val tipPerPerson: BigDecimal
    ) {
        fun formatTotal(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(totalPerPerson)

        fun formatTip(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(tipPerPerson)
    }

    data class AdvancedResult(
        val totalPerPerson: BigDecimal,
        val tipPerPerson: BigDecimal,
        val chargesTotal: BigDecimal,
        val grandTotal: BigDecimal
    ) {
        fun formatTotalPerPerson(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(totalPerPerson)

        fun formatTipPerPerson(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(tipPerPerson)

        fun formatChargesTotal(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(chargesTotal)

        fun formatGrandTotal(locale: Locale = Locale.US): String =
            NumberFormat.getCurrencyInstance(locale).format(grandTotal)
    }

    fun calculate(bill: BigDecimal, tipPercent: BigDecimal, splitCount: Int): Result {
        require(splitCount >= MIN_SPLIT) { "Split count must be at least $MIN_SPLIT" }
        val people = BigDecimal.valueOf(splitCount.toLong())
        val totalTip = bill.multiply(tipPercent)
            .divide(ONE_HUNDRED, CALC_SCALE, RoundingMode.HALF_UP)
        val totalPrice = bill.add(totalTip)

        val totalPerPerson = totalPrice.divide(people, 2, RoundingMode.HALF_UP)
        val tipPerPerson = totalTip.divide(people, 2, RoundingMode.HALF_UP)
        return Result(totalPerPerson = totalPerPerson, tipPerPerson = tipPerPerson)
    }

    fun calculateAdvanced(
        subtotal: BigDecimal,
        charges: List<ExtraChargeInput>,
        tipPercent: BigDecimal,
        splitCount: Int,
        includeChargesInTip: Boolean
    ): AdvancedResult {
        require(splitCount >= MIN_SPLIT) { "Split count must be at least $MIN_SPLIT" }
        val people = BigDecimal.valueOf(splitCount.toLong())
        var chargesTotal = BigDecimal.ZERO
        for (charge in charges) {
            val chargeAmount = when (charge.valueType) {
                ChargeValueType.AMOUNT -> charge.amount
                ChargeValueType.PERCENT -> subtotal.multiply(charge.percent)
                    .divide(ONE_HUNDRED, CALC_SCALE, RoundingMode.HALF_UP)
            }
            chargesTotal = chargesTotal.add(chargeAmount)
        }
        val tipBase = if (includeChargesInTip) subtotal.add(chargesTotal) else subtotal
        val totalTip = tipBase.multiply(tipPercent)
            .divide(ONE_HUNDRED, CALC_SCALE, RoundingMode.HALF_UP)
        val grandTotal = subtotal.add(chargesTotal).add(totalTip)

        return AdvancedResult(
            totalPerPerson = grandTotal.divide(people, 2, RoundingMode.HALF_UP),
            tipPerPerson = totalTip.divide(people, 2, RoundingMode.HALF_UP),
            chargesTotal = chargesTotal.setScale(2, RoundingMode.HALF_UP),
            grandTotal = grandTotal.setScale(2, RoundingMode.HALF_UP)
        )
    }

    /**
     * Keeps digits and at most one decimal point, capping input to 3 integer digits and
     * 2 fractional digits (up to `999.99`).
     */
    fun sanitizeChargePercent(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var hasDot = false
        var intDigits = 0
        var fracDigits = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (!hasDot && intDigits < 3) {
                        sb.append(ch)
                        intDigits++
                    } else if (hasDot && fracDigits < 2) {
                        sb.append(ch)
                        fracDigits++
                    }
                }
                ch == '.' && !hasDot -> {
                    hasDot = true
                    if (intDigits == 0) {
                        sb.append('0')
                        intDigits = 1
                    }
                    sb.append('.')
                }
            }
        }
        return sb.toString()
    }

    fun parseChargePercent(sanitized: String): BigDecimal {
        if (sanitized.isBlank() || sanitized == ".") return BigDecimal.ZERO
        return sanitized.toBigDecimalOrNull() ?: BigDecimal.ZERO
    }

    fun sanitizeTipPercent(raw: String): Int {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return 0
        val safeDigits = if (digits.length > 6) digits.takeLast(6) else digits
        return (safeDigits.toIntOrNull() ?: 0) % 100
    }

    fun sanitizeSplitCount(raw: String): Int {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return MIN_SPLIT
        val safeDigits = if (digits.length > 6) digits.takeLast(6) else digits
        val wrapped = (safeDigits.toIntOrNull() ?: MIN_SPLIT) % 100
        return wrapped.coerceAtLeast(MIN_SPLIT)
    }
}
