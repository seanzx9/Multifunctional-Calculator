package com.example.calculator.domain.basic

/**
 * Cursor-aware expression editing rules for the scientific calculator keypad.
 * Handles solved/error reset behavior, smart parenthesis closing, implicit multiplication,
 * leading-decimal normalization, and operator chaining off [lastAnswer].
 */
object ExpressionEditor {
    enum class TokenType {
        DIGIT,
        OPERATOR,
        FUNCTION_OR_CONST
    }

    data class EditResult(
        val text: String,
        val cursor: Int
    )

    private val CLOSABLE_PREV_CHARS = setOf(
        ')', '\u03C0', 'k', 'M', 'G', 'T', 'm', '\u00B5', 'n', 'p'
    )
    private val OPERATOR_PREV_CHARS = setOf('+', '-', '%', '\u00D7', '\u00F7', 'E')

    fun insertToken(
        currentText: String,
        cursorPosition: Int,
        token: String,
        type: TokenType,
        wasSolved: Boolean,
        wasError: Boolean,
        lastAnswer: String?
    ): EditResult = insertToken(
        currentText = currentText,
        selectionStart = cursorPosition,
        selectionEnd = cursorPosition,
        token = token,
        type = type,
        wasSolved = wasSolved,
        wasError = wasError,
        lastAnswer = lastAnswer
    )

    /**
     * Inserts [token] into [currentText] at [selectionStart]..[selectionEnd].
     * Replaces error text outright; after a solved result, operators continue the result while
     * digits, functions, and constants start a new expression.
     */
    fun insertToken(
        currentText: String,
        selectionStart: Int,
        selectionEnd: Int,
        token: String,
        type: TokenType,
        wasSolved: Boolean,
        wasError: Boolean,
        lastAnswer: String?
    ): EditResult {
        val baseText: String
        val baseCursor: Int
        if (wasError) {
            baseText = ""
            baseCursor = 0
        } else if (wasSolved) {
            if (type == TokenType.OPERATOR && currentText.isNotEmpty()) {
                baseText = currentText
                baseCursor = currentText.length
            } else {
                baseText = ""
                baseCursor = 0
            }
        } else {
            val start = minOf(selectionStart, selectionEnd).coerceIn(0, currentText.length)
            val end = maxOf(selectionStart, selectionEnd).coerceIn(0, currentText.length)
            baseText = if (start < end) {
                currentText.substring(0, start) + currentText.substring(end)
            } else {
                currentText
            }
            baseCursor = start
        }

        val resolvedToken = resolveToken(
            baseText = baseText,
            index = baseCursor,
            rawToken = token,
            type = type,
            lastAnswer = lastAnswer
        )

        val updated = buildString(baseText.length + resolvedToken.length) {
            append(baseText, 0, baseCursor)
            append(resolvedToken)
            append(baseText, baseCursor, baseText.length)
        }
        return EditResult(
            text = updated,
            cursor = baseCursor + resolvedToken.length
        )
    }

    /**
     * Deletes the active selection or the character before the cursor. Clears all text on error.
     */
    fun deleteAtSelection(
        currentText: String,
        selectionStart: Int,
        selectionEnd: Int,
        wasError: Boolean
    ): EditResult {
        if (wasError) {
            return EditResult(text = "", cursor = 0)
        }
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, currentText.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, currentText.length)
        if (start < end) {
            val updated = currentText.substring(0, start) + currentText.substring(end)
            return EditResult(text = updated, cursor = start)
        }
        return deleteAtCursor(currentText, start, wasError = false)
    }

    fun deleteAtCursor(currentText: String, cursorPosition: Int, wasError: Boolean): EditResult {
        if (wasError) {
            return EditResult(text = "", cursor = 0)
        }
        val index = cursorPosition.coerceIn(0, currentText.length)
        if (index <= 0) {
            return EditResult(text = currentText, cursor = 0)
        }
        val updated = currentText.substring(0, index - 1) + currentText.substring(index)
        return EditResult(text = updated, cursor = index - 1)
    }

    private fun resolveToken(
        baseText: String,
        index: Int,
        rawToken: String,
        type: TokenType,
        lastAnswer: String?
    ): String {
        if (index > 0) {
            val prevChar = baseText[index - 1]
            val prevIsDigit = prevChar in '0'..'9'
            val openParens = ScientificCalculator.getParenCount(baseText)

            // Toggle `(` to `)` when unclosed parentheses exist after a closable operand.
            if (rawToken == "(" && openParens > 0 && (prevIsDigit || prevChar in CLOSABLE_PREV_CHARS)) {
                return ")"
            }

            // Insert implicit multiplication between adjacent operands/functions (e.g. 2(, 2sin(, π2).
            val needsImplicitMultiply =
                (prevChar !in OPERATOR_PREV_CHARS && prevChar != '(' && rawToken == "(" && openParens == 0) ||
                    (type == TokenType.FUNCTION_OR_CONST && prevIsDigit) ||
                    (type == TokenType.DIGIT && prevChar == '\u03C0')
            if (needsImplicitMultiply) {
                return "\u00D7$rawToken"
            }

            if (rawToken == "." && !prevIsDigit) {
                return "0."
            }
            return rawToken
        }

        if (rawToken == ".") {
            return "0."
        }
        if (type == TokenType.OPERATOR && !lastAnswer.isNullOrBlank()) {
            return "$lastAnswer$rawToken"
        }
        return rawToken
    }
}
