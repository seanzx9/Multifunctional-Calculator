package com.example.calculator.domain.common

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Inserts locale grouping separators into integer runs of 4+ digits (skipping fractional digits
 * and scientific-notation exponents) and optionally inserts zero-width spaces (`\u200B`) before
 * binary operators so multi-line expressions wrap between tokens rather than mid-number.
 */
object NumberFormatter {
    private val BINARY_OPERATORS = setOf('+', '-', '\u00D7', '\u00F7', '%', '^')
    private val BREAK_AFTER_CHARS = setOf(
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        ')', '\u03C0', 'k', 'M', 'G', 'T', 'm', '\u00B5', 'n', 'p'
    )

    class FormattedMapping(
        val text: String,
        val rawToTransformed: IntArray,
        val transformedToRaw: IntArray
    )

    fun formatExpression(raw: String, locale: Locale = Locale.US): String =
        formatExpressionWithMapping(raw, locale, insertOperatorBreaks = false).text

    fun formatExpressionWithMapping(
        raw: String,
        locale: Locale = Locale.US,
        insertOperatorBreaks: Boolean = false
    ): FormattedMapping {
        if (raw.isEmpty()) {
            return FormattedMapping(
                text = "",
                rawToTransformed = intArrayOf(0),
                transformedToRaw = intArrayOf(0)
            )
        }

        val groupSep = DecimalFormatSymbols.getInstance(locale).groupingSeparator
        val sb = StringBuilder(raw.length + raw.length / 3 + 4)
        val rawToTransformed = IntArray(raw.length + 1)
        val transformedToRaw = ArrayList<Int>(raw.length + raw.length / 3 + 5)

        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch in '0'..'9') {
                val start = i
                var end = i
                while (end < raw.length && raw[end] in '0'..'9') {
                    end++
                }
                val shouldGroup = (end - start >= 4) && !isFractionalOrExponent(raw, start)
                for (j in start until end) {
                    rawToTransformed[j] = sb.length
                    sb.append(raw[j])
                    transformedToRaw.add(j)
                    if (shouldGroup) {
                        val remaining = end - 1 - j
                        if (remaining > 0 && remaining % 3 == 0) {
                            sb.append(groupSep)
                            transformedToRaw.add(j + 1)
                        }
                    }
                }
                i = end
            } else {
                if (insertOperatorBreaks && shouldInsertBreakBefore(raw, i)) {
                    sb.append('\u200B')
                    transformedToRaw.add(i)
                }
                rawToTransformed[i] = sb.length
                sb.append(ch)
                transformedToRaw.add(i)
                i++
            }
        }

        rawToTransformed[raw.length] = sb.length
        transformedToRaw.add(raw.length)

        return FormattedMapping(
            text = sb.toString(),
            rawToTransformed = rawToTransformed,
            transformedToRaw = transformedToRaw.toIntArray()
        )
    }

    internal fun shouldInsertBreakBefore(raw: String, index: Int): Boolean =
        index > 0 && raw[index] in BINARY_OPERATORS && raw[index - 1] in BREAK_AFTER_CHARS

    internal fun isFractionalOrExponent(raw: String, digitRunStart: Int): Boolean {
        if (digitRunStart == 0) return false
        if (raw[digitRunStart - 1] == '.') return true
        var back = digitRunStart - 1
        if (back >= 0 && (raw[back] == '+' || raw[back] == '-')) {
            back--
        }
        return back >= 0 && (raw[back] == 'E' || raw[back] == 'e')
    }
}
