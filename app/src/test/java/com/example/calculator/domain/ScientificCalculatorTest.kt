package com.example.calculator.domain

import com.example.calculator.domain.basic.ExpressionEditor
import com.example.calculator.domain.basic.ScientificCalculator
import com.example.calculator.domain.basic.ScientificCalculator.EvalResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScientificCalculatorTest {

    @Test
    fun evaluate_basicArithmeticPrecedenceAndModulo() {
        assertSuccess("56", "7×8")
        assertSuccess("14", "2+3×4")
        assertSuccess("20", "(2+3)×4")
        assertSuccess("21", "((1+2)×(3+4))")
        assertSuccess("2.5", "5÷2")
        assertSuccess("-6", "-2×3")
        assertSuccess("5", "+5")
        assertSuccess("1", "10%3")
        // Fixed precedence: modulo binds tighter than addition (1 + (10 % 3) = 2)
        assertSuccess("2", "1+10%3")
    }

    @Test
    fun evaluate_powersRootsAndEdgeCasesFixed() {
        assertSuccess("8", "2^3")
        assertSuccess("2", "4^0.5")
        assertSuccess("0.25", "2^-2")
        // Previously crashed in legacy pow():
        assertSuccess("0", "0^2")
        assertSuccess("1", "0^0")
        assertSuccess("-8", "(-2)^3")
        assertSuccess("4", "(-2)^2")

        assertSuccess("3", "√(9)")
        assertSuccess("0", "√(0)")
        assertSuccess("1E+200", "√(1E400)")
        assertSuccess("3", "³√(27)")
        assertSuccess("-3", "³√(-27)")
        assertSuccess("0", "³√(0)")
        assertSuccess("1E+120", "³√(1E360)")
    }

    @Test
    fun evaluate_trigRangeReductionAndLogs() {
        assertSuccessApprox(0.0, "sin(0)", 1e-12)
        assertSuccessApprox(1.0, "sin(π÷2)", 1e-12)
        assertSuccessApprox(1.0, "cos(0)", 1e-12)
        assertSuccessApprox(-1.0, "cos(π)", 1e-12)
        assertSuccessApprox(1.0, "tan(π÷4)", 1e-12)
        // Large angle range reduction: must complete instantaneously and accurately
        assertSuccessApprox(kotlin.math.sin(100_000.0), "sin(100000)", 1e-10)
        assertSuccessApprox(kotlin.math.cos(100_000.0), "cos(100000)", 1e-10)

        assertSuccess("0", "log(1)")
        assertSuccess("2", "log(100)")
        assertSuccess("-2", "log(0.01)")
        assertSuccess("0", "ln(1)")
        assertSuccessApprox(kotlin.math.ln(1000.0), "ln(1000)", 1e-12)
        assertSuccessApprox(Math.E, "e^(1)", 1e-12)
    }

    @Test
    fun evaluate_scientificNotationSiPrefixesAndLargeNegativeNumbers() {
        assertSuccess("1500", "1.5E3")
        assertSuccess("0.05", "5E-2")
        assertSuccess("5000", "5k")
        assertSuccess("2000000", "2M")
        assertSuccess("3E+9", "3G")
        assertSuccess("0.005", "5m")
        assertSuccess("0.000005", "5µ")
        assertSuccess("5E-9", "5n")
        assertSuccess("5E-12", "5p")
        // Previously threw "Negative Overflow" for < Integer.MIN_VALUE:
        assertSuccess("-5E+9", "-5000000000")
    }

    @Test
    fun evaluate_errorsAndEmptyInput() {
        assertEquals(EvalResult.Empty, ScientificCalculator.evaluate("   "))
        assertTrue(ScientificCalculator.evaluate("1÷0") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("√(-1)") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("ln(0)") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("log(-10)") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("asin(2)") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("1+2)") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("0^-2") is EvalResult.Error)
        assertTrue(ScientificCalculator.evaluate("e^(5000)") is EvalResult.Error)
    }

    @Test
    fun evaluate_boundsDepthLengthAndReturnsPlainLanguageErrors() {
        val deepParens = "(".repeat(300) + "1" + ")".repeat(300)
        val deepParensResult = ScientificCalculator.evaluate(deepParens)
        assertTrue(deepParensResult is EvalResult.Error)
        assertEquals("Expression too complex", (deepParensResult as EvalResult.Error).reason)

        val deepUnary = "-".repeat(300) + "1"
        val deepUnaryResult = ScientificCalculator.evaluate(deepUnary)
        assertTrue(deepUnaryResult is EvalResult.Error)
        assertEquals("Expression too complex", (deepUnaryResult as EvalResult.Error).reason)

        val tooLong = "1+".repeat(ScientificCalculator.MAX_EXPRESSION_LENGTH) + "1"
        val tooLongResult = ScientificCalculator.evaluate(tooLong)
        assertTrue(tooLongResult is EvalResult.Error)
        assertEquals("Expression too long", (tooLongResult as EvalResult.Error).reason)

        val badSyntax = ScientificCalculator.evaluate("1+2)")
        assertTrue(badSyntax is EvalResult.Error)
        assertEquals("Invalid expression", (badSyntax as EvalResult.Error).reason)
    }

    @Test
    fun expressionEditor_handlesEmptyHistoryOperatorAndSmartParens() {
        // Previously crashed with IndexOutOfBoundsException when history was empty!
        val opOnEmptyNoHistory = ExpressionEditor.insertToken(
            currentText = "",
            cursorPosition = 0,
            token = "+",
            type = ExpressionEditor.TokenType.OPERATOR,
            wasSolved = false,
            wasError = false,
            lastAnswer = null
        )
        assertEquals("+", opOnEmptyNoHistory.text)

        val opOnEmptyWithHistory = ExpressionEditor.insertToken(
            currentText = "",
            cursorPosition = 0,
            token = "+",
            type = ExpressionEditor.TokenType.OPERATOR,
            wasSolved = false,
            wasError = false,
            lastAnswer = "42"
        )
        assertEquals("42+", opOnEmptyWithHistory.text)

        // Smart closing paren when open paren exists after digit
        val closeParen = ExpressionEditor.insertToken(
            currentText = "(2+3",
            cursorPosition = 4,
            token = "(",
            type = ExpressionEditor.TokenType.FUNCTION_OR_CONST,
            wasSolved = false,
            wasError = false,
            lastAnswer = null
        )
        assertEquals("(2+3)", closeParen.text)

        // Leading zero for decimal
        val dot = ExpressionEditor.insertToken(
            currentText = "",
            cursorPosition = 0,
            token = ".",
            type = ExpressionEditor.TokenType.DIGIT,
            wasSolved = false,
            wasError = false,
            lastAnswer = null
        )
        assertEquals("0.", dot.text)

        // Selection range replacement
        val replaced = ExpressionEditor.insertToken(
            currentText = "123+456",
            selectionStart = 0,
            selectionEnd = 3,
            token = "99",
            type = ExpressionEditor.TokenType.DIGIT,
            wasSolved = false,
            wasError = false,
            lastAnswer = null
        )
        assertEquals("99+456", replaced.text)
        assertEquals(2, replaced.cursor)

        // Selection range deletion (including reversed selection order)
        val deleted = ExpressionEditor.deleteAtSelection(
            currentText = "123+456",
            selectionStart = 4,
            selectionEnd = 1,
            wasError = false
        )
        assertEquals("1456", deleted.text)
        assertEquals(1, deleted.cursor)

        // Grouping commas ignored defensively by ScientificCalculator
        assertSuccess("2000", "1,000+1,000")
    }

    private fun assertSuccess(expected: String, expression: String) {
        val result = ScientificCalculator.evaluate(expression)
        assertTrue("Expected Success for '$expression' but got $result", result is EvalResult.Success)
        assertEquals(expected, (result as EvalResult.Success).formatted)
    }

    private fun assertSuccessApprox(expected: Double, expression: String, delta: Double) {
        val result = ScientificCalculator.evaluate(expression)
        assertTrue("Expected Success for '$expression' but got $result", result is EvalResult.Success)
        val actual = (result as EvalResult.Success).value.toDouble()
        assertEquals(expected, actual, delta)
    }
}
