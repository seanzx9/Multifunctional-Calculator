package com.example.calculator.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.calculator.ui.common.FormattedNumberFieldState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormattedNumberFieldStateTest {

    @Test
    fun zeroAtmField_locksCollapsedCursorToEndAndPreservesSelectAll() {
        val state = FormattedNumberFieldState("$0.00")
        assertEquals(TextRange(5), state.valueFor("$0.00", lockCursorToEnd = true).selection)

        // Tapping empty left area of right-aligned "$0.00" snaps back to end
        val forwarded = state.onValueChange(
            currentText = "$0.00",
            updated = TextFieldValue("$0.00", TextRange(0)),
            lockCursorToEnd = true
        )
        assertNull(forwarded)
        assertEquals(TextRange(5), state.valueFor("$0.00", lockCursorToEnd = true).selection)

        // Select-all range remains selectable even while locked at zero
        state.onValueChange(
            currentText = "$0.00",
            updated = TextFieldValue("$0.00", TextRange(0, 5)),
            lockCursorToEnd = true
        )
        assertEquals(TextRange(0, 5), state.valueFor("$0.00", lockCursorToEnd = true).selection)

        // Entering digits yields end cursor on formatted result
        val typed = state.onValueChange(
            currentText = "$0.00",
            updated = TextFieldValue("10000", TextRange(5)),
            lockCursorToEnd = true
        )
        assertEquals("10000", typed)
        assertEquals(TextRange(7), state.valueFor("$100.00", lockCursorToEnd = false).selection)
    }

    @Test
    fun nonZeroCurrencyField_clampsToEditableBoundsAllowsMidEditAndSelectAll() {
        val state = FormattedNumberFieldState("$100.00")

        // Tapping left of '$' clamps to first digit index (1)
        state.onValueChange(
            currentText = "$100.00",
            updated = TextFieldValue("$100.00", TextRange(0)),
            lockCursorToEnd = false
        )
        assertEquals(TextRange(1), state.valueFor("$100.00", lockCursorToEnd = false).selection)

        // Moving cursor inside "$10|0.00" stays at index 3
        state.onValueChange(
            currentText = "$100.00",
            updated = TextFieldValue("$100.00", TextRange(3)),
            lockCursorToEnd = false
        )
        assertEquals(TextRange(3), state.valueFor("$100.00", lockCursorToEnd = false).selection)

        // Selecting all 0..7 is preserved
        state.onValueChange(
            currentText = "$100.00",
            updated = TextFieldValue("$100.00", TextRange(0, 7)),
            lockCursorToEnd = false
        )
        assertEquals(TextRange(0, 7), state.valueFor("$100.00", lockCursorToEnd = false).selection)

        // Inserting '5' at "$10|0.00" -> "$105|0.00" (3 digits after caret) maps onto "$1,050.00" at index 5
        val edited = state.onValueChange(
            currentText = "$100.00",
            updated = TextFieldValue("$1050.00", TextRange(4)),
            lockCursorToEnd = false
        )
        assertEquals("$1050.00", edited)
        assertEquals(TextRange(5), state.valueFor("$1,050.00", lockCursorToEnd = false).selection)
    }

    @Test
    fun percentField_clampsBeforeSuffixAndAllowsMidEdit() {
        val state = FormattedNumberFieldState("15%")

        // Tapping after '%' clamps to index 2 ("15|%")
        state.onValueChange(
            currentText = "15%",
            updated = TextFieldValue("15%", TextRange(3)),
            lockCursorToEnd = false
        )
        assertEquals(TextRange(2), state.valueFor("15%", lockCursorToEnd = false).selection)

        // Moving cursor to "1|5%" stays at index 1
        state.onValueChange(
            currentText = "15%",
            updated = TextFieldValue("15%", TextRange(1)),
            lockCursorToEnd = false
        )
        assertEquals(TextRange(1), state.valueFor("15%", lockCursorToEnd = false).selection)
    }
}
