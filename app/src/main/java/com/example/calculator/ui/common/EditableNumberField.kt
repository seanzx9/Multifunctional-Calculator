package com.example.calculator.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.calculator.domain.common.NumberCursorMapper

/**
 * Tracks cursor/selection across formatted numeric text updates without snapping to the end.
 * Set `lockCursorToEnd = true` on zero-value ATM cent-shifting fields so typed digits append
 * from the right edge (`$0.00|`).
 */
@Stable
class FormattedNumberFieldState internal constructor(initialText: String) {
    private var selection: TextRange = TextRange(NumberCursorMapper.lastEditableIndex(initialText))
    private var lastText: String = initialText
    private var pendingDigitsAfter: Int? = null
    private var pendingPreferBeforeDecimal: Boolean = false
    private var selectionTick by mutableIntStateOf(0)

    fun valueFor(
        text: String,
        lockCursorToEnd: Boolean = false,
        decimalSeparator: Char = '.'
    ): TextFieldValue {
        val digitsAfter = pendingDigitsAfter
        val endIndex = NumberCursorMapper.lastEditableIndex(text)
        val resolvedSelection = when {
            lockCursorToEnd -> {
                pendingDigitsAfter = null
                pendingPreferBeforeDecimal = false
                val textChanged = text != lastText
                lastText = text
                if (textChanged || selection.collapsed) {
                    TextRange(endIndex).also { selection = it }
                } else {
                    selection
                }
            }
            text != lastText && digitsAfter != null -> {
                val cursor = NumberCursorMapper.cursorForDigitsAfter(
                    formattedText = text,
                    digitsAfter = digitsAfter,
                    preferBeforeDecimal = pendingPreferBeforeDecimal,
                    decimalSeparator = decimalSeparator
                )
                pendingDigitsAfter = null
                pendingPreferBeforeDecimal = false
                lastText = text
                TextRange(cursor).also { selection = it }
            }
            text != lastText -> {
                lastText = text
                TextRange(endIndex).also { selection = it }
            }
            digitsAfter != null -> {
                val cursor = NumberCursorMapper.cursorForDigitsAfter(
                    formattedText = text,
                    digitsAfter = digitsAfter,
                    preferBeforeDecimal = pendingPreferBeforeDecimal,
                    decimalSeparator = decimalSeparator
                )
                pendingDigitsAfter = null
                pendingPreferBeforeDecimal = false
                TextRange(cursor).also { selection = it }
            }
            else -> selection
        }
        val safeStart = resolvedSelection.start.coerceIn(0, text.length)
        val safeEnd = resolvedSelection.end.coerceIn(0, text.length)
        // Read selectionTick so Compose invalidates when only selection changes.
        selectionTick
        return TextFieldValue(text = text, selection = TextRange(safeStart, safeEnd))
    }

    /**
     * Handles a [TextFieldValue] change. Returns the new raw text when text changed,
     * or `null` when only cursor/selection changed.
     */
    fun onValueChange(
        currentText: String,
        updated: TextFieldValue,
        lockCursorToEnd: Boolean = false,
        decimalSeparator: Char = '.'
    ): String? {
        if (updated.text == currentText) {
            val nextSelection = if (updated.selection.collapsed) {
                val target = if (lockCursorToEnd) {
                    NumberCursorMapper.lastEditableIndex(currentText)
                } else {
                    val minIdx = NumberCursorMapper.firstEditableIndex(currentText)
                    val maxIdx = NumberCursorMapper.lastEditableIndex(currentText)
                    updated.selection.start.coerceIn(minIdx, maxIdx)
                }
                TextRange(target)
            } else {
                TextRange(
                    updated.selection.start.coerceIn(0, currentText.length),
                    updated.selection.end.coerceIn(0, currentText.length)
                )
            }
            if (nextSelection != selection || updated.selection != nextSelection) {
                selection = nextSelection
                selectionTick++
            }
            return null
        }
        if (lockCursorToEnd) {
            pendingDigitsAfter = 0
            pendingPreferBeforeDecimal = false
        } else {
            val cursorEnd = updated.selection.end.coerceIn(0, updated.text.length)
            pendingDigitsAfter = NumberCursorMapper.digitsAfterCursor(updated.text, cursorEnd)
            pendingPreferBeforeDecimal =
                cursorEnd < updated.text.length && updated.text[cursorEnd] == decimalSeparator
        }
        selection = updated.selection
        selectionTick++
        return updated.text
    }
}

@Composable
fun rememberFormattedNumberFieldState(text: String): FormattedNumberFieldState {
    return remember { FormattedNumberFieldState(text) }
}

@Composable
fun SubtleClearIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
    }
}
