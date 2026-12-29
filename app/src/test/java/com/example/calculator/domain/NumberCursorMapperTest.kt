package com.example.calculator.domain

import com.example.calculator.domain.common.NumberCursorMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberCursorMapperTest {

    @Test
    fun digitsAfterCursor_countsOnlyDigitsFromCursorToEnd() {
        assertEquals(0, NumberCursorMapper.digitsAfterCursor("$100.00", 7))
        assertEquals(2, NumberCursorMapper.digitsAfterCursor("$100.00", 4))
        assertEquals(2, NumberCursorMapper.digitsAfterCursor("$100.00", 5))
        assertEquals(5, NumberCursorMapper.digitsAfterCursor("$100.00", 1))
        assertEquals(5, NumberCursorMapper.digitsAfterCursor("$100.00", 0))
        assertEquals(0, NumberCursorMapper.digitsAfterCursor("15%", 2))
        assertEquals(0, NumberCursorMapper.digitsAfterCursor("15%", 3))
        assertEquals(1, NumberCursorMapper.digitsAfterCursor("15%", 1))
        assertEquals(0, NumberCursorMapper.digitsAfterCursor("", 0))
        // Clamps out-of-range offsets safely
        assertEquals(0, NumberCursorMapper.digitsAfterCursor("$1.00", 99))
        assertEquals(3, NumberCursorMapper.digitsAfterCursor("$1.00", -5))
    }

    @Test
    fun editableBounds_clampToNumericDigits() {
        assertEquals(1, NumberCursorMapper.firstEditableIndex("$0.00"))
        assertEquals(5, NumberCursorMapper.lastEditableIndex("$0.00"))
        assertEquals(0, NumberCursorMapper.firstEditableIndex("15%"))
        assertEquals(2, NumberCursorMapper.lastEditableIndex("15%"))
        assertEquals(0, NumberCursorMapper.firstEditableIndex("42"))
        assertEquals(2, NumberCursorMapper.lastEditableIndex("42"))
        assertEquals(0, NumberCursorMapper.firstEditableIndex(""))
        assertEquals(0, NumberCursorMapper.lastEditableIndex(""))
    }

    @Test
    fun cursorForDigitsAfter_handlesAtmEndMidDollarDecimalAndPercentSuffix() {
        // ATM sequential entry always keeps cursor at end
        assertEquals(5, NumberCursorMapper.cursorForDigitsAfter("$0.05", 0))
        assertEquals(7, NumberCursorMapper.cursorForDigitsAfter("$100.00", 0))

        // Mid-dollar insert: "$10.00" -> "$15|0.00" (3 digits after caret)
        assertEquals(3, NumberCursorMapper.cursorForDigitsAfter("$150.00", 3))

        // Decimal side preference when editing dollars before '.'
        assertEquals(
            6,
            NumberCursorMapper.cursorForDigitsAfter("$1,005.00", 2, preferBeforeDecimal = true)
        )
        assertEquals(
            7,
            NumberCursorMapper.cursorForDigitsAfter("$1,005.00", 2, preferBeforeDecimal = false)
        )

        // Percent suffix stays after cursor
        assertEquals(2, NumberCursorMapper.cursorForDigitsAfter("15%", 0))
        assertEquals(1, NumberCursorMapper.cursorForDigitsAfter("15%", 1))
        assertEquals(0, NumberCursorMapper.cursorForDigitsAfter("15%", 2))

        // Oversized digitsAfter clamps to first editable digit
        assertEquals(1, NumberCursorMapper.cursorForDigitsAfter("$10.00", 99))
        assertEquals(0, NumberCursorMapper.cursorForDigitsAfter("15%", 99))

        // Select-all replacement yields digitsAfter=0 -> end of numeric run
        assertEquals(5, NumberCursorMapper.cursorForDigitsAfter("$0.05", 0))

        // Custom decimal separator (comma) in European currency format
        assertEquals(
            3,
            NumberCursorMapper.cursorForDigitsAfter(
                formattedText = "100,00 €",
                digitsAfter = 2,
                preferBeforeDecimal = true,
                decimalSeparator = ','
            )
        )
    }
}
