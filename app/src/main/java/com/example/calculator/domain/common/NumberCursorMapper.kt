package com.example.calculator.domain.common

/**
 * Pure cursor-mapping helpers for formatted numeric inputs (currency, percentages, grouped ints).
 * Preserves user cursor position across reformatting by counting digits after the caret.
 */
object NumberCursorMapper {

    fun digitsAfterCursor(text: String, cursorOffset: Int): Int {
        val start = cursorOffset.coerceIn(0, text.length)
        var count = 0
        for (i in start until text.length) {
            if (text[i].isDigit()) count++
        }
        return count
    }

    fun firstEditableIndex(formattedText: String): Int {
        for (i in formattedText.indices) {
            if (formattedText[i].isDigit()) return i
        }
        return 0
    }

    fun lastEditableIndex(formattedText: String): Int {
        for (i in formattedText.length - 1 downTo 0) {
            if (formattedText[i].isDigit()) return i + 1
        }
        return formattedText.length
    }

    fun cursorForDigitsAfter(
        formattedText: String,
        digitsAfter: Int,
        preferBeforeDecimal: Boolean = false
    ): Int {
        val minIdx = firstEditableIndex(formattedText)
        val maxIdx = lastEditableIndex(formattedText)
        if (digitsAfter <= 0) return maxIdx

        var remaining = digitsAfter
        var landing = minIdx
        for (i in maxIdx - 1 downTo 0) {
            if (formattedText[i].isDigit()) {
                remaining--
                if (remaining == 0) {
                    landing = i
                    break
                }
            }
        }
        if (preferBeforeDecimal && landing > 0 && formattedText[landing - 1] == '.') {
            landing--
        }
        return landing.coerceIn(minIdx, maxIdx)
    }
}
