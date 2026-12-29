package com.example.calculator.domain.basic

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt as doubleCbrt

/**
 * Pure `BigDecimal` scientific expression parser and evaluator.
 * Intermediate roots and series use [INTERNAL_MC] (34 digits, `HALF_EVEN`) to curb rounding drift;
 * standard operations use [MATH_CONTEXT] (`DECIMAL64`) and final display values round to
 * [SCALE] (16) with [ROUNDING_MODE] (`HALF_UP`). Trig functions operate in radians.
 */
object ScientificCalculator {
    const val SCALE: Int = 16
    const val MAX_EXPRESSION_LENGTH: Int = 1_000
    val ROUNDING_MODE: RoundingMode = RoundingMode.HALF_UP
    val MATH_CONTEXT: MathContext = MathContext.DECIMAL64

    private val INTERNAL_MC = MathContext(34, RoundingMode.HALF_EVEN)
    private val PI = BigDecimal("3.1415926535897932384626433832795029")
    private val TWO_PI = PI.multiply(BigDecimal.valueOf(2), INTERNAL_MC)
    private val LN_2 = BigDecimal("0.6931471805599453094172321214581766")
    private val LN_10 = BigDecimal("2.3025850929940456840179914546843642")

    private val SCIENTIFIC_UPPER = BigDecimal("1000000000")
    private val SCIENTIFIC_LOWER = BigDecimal("0.000001")
    private val COS_ZERO_EPSILON = BigDecimal("1E-15")
    private const val MAX_EXP_ARGUMENT = 2300.0
    private const val MAX_INT_EXPONENT = 100_000L
    private const val MAX_SERIES_ITERATIONS = 200
    private const val MAX_RECURSION_DEPTH = 128

    sealed interface EvalResult {
        data object Empty : EvalResult
        data class Success(val formatted: String, val value: BigDecimal) : EvalResult
        data class Error(val reason: String) : EvalResult
    }

    /**
     * Converts calculator display symbols into canonical parser tokens.
     */
    private fun formatExpression(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        var i = 0
        while (i < raw.length) {
            when (val ch = raw[i]) {
                ',', '\u00A0', '\u202F' -> Unit
                '\u03C0' -> sb.append(PI.toPlainString())
                'e' -> {
                    if (i + 1 < raw.length && raw[i + 1] == '^') {
                        sb.append("exp")
                        i++
                    } else {
                        sb.append(ch)
                    }
                }
                '\u221A' -> sb.append("sqrt")
                '\u00B3' -> {
                    if (i + 1 < raw.length && raw[i + 1] == '\u221A') {
                        sb.append("cbrt")
                        i++
                    } else {
                        sb.append(ch)
                    }
                }
                else -> sb.append(ch)
            }
            i++
        }
        return sb.toString()
    }

    /**
     * Evaluates a raw display expression and formats the final result.
     */
    fun evaluate(rawExpression: String): EvalResult {
        val trimmed = rawExpression.trim()
        if (trimmed.isEmpty()) return EvalResult.Empty
        if (trimmed.length > MAX_EXPRESSION_LENGTH) {
            return EvalResult.Error("Expression too long")
        }
        return try {
            val canonical = formatExpression(trimmed)
            val value = evaluateCanonical(canonical)
            EvalResult.Success(formatResult(value), value)
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Math error")
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: "Invalid expression")
        }
    }

    /**
     * Evaluates an already-canonicalized expression (e.g. "sqrt(9)+2×3").
     */
    private fun evaluateCanonical(expression: String): BigDecimal {
        val parser = Parser(expression)
        return parser.parse()
    }

    /**
     * Formats a BigDecimal result with SCALE=16 HALF_UP, stripping trailing zeros and switching
     * to scientific notation for very large or very small magnitudes.
     */
    private fun formatResult(value: BigDecimal): String {
        val rounded = value.round(MATH_CONTEXT)
        val scaled = if (rounded.abs() >= SCIENTIFIC_UPPER || (rounded.signum() != 0 && rounded.abs() < SCIENTIFIC_LOWER)) {
            rounded.stripTrailingZeros()
        } else {
            rounded.setScale(SCALE, ROUNDING_MODE).stripTrailingZeros()
        }
        if (scaled.compareTo(BigDecimal.ZERO) == 0) {
            return "0"
        }
        val absVal = scaled.abs()
        return if (absVal >= SCIENTIFIC_UPPER || absVal < SCIENTIFIC_LOWER) {
            scaled.toString()
        } else {
            scaled.toPlainString()
        }
    }

    /**
     * Returns net open parentheses (`(` minus `)`), used by [ExpressionEditor] to decide whether
     * the parenthesis key inserts `(` or `)`.
     */
    fun getParenCount(str: String): Int {
        var count = 0
        for (ch in str) {
            if (ch == '(') count++
            else if (ch == ')') count--
        }
        return count
    }

    private class Parser(private val str: String) {
        private var pos = -1
        private var ch = -1
        private var depth = 0

        private fun enterDepth() {
            depth++
            if (depth > MAX_RECURSION_DEPTH) {
                throw IllegalArgumentException("Expression too complex")
            }
        }

        private fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): BigDecimal {
            nextChar()
            val x = parseExpression()
            while (ch == ' '.code) nextChar()
            if (pos < str.length) {
                throw IllegalArgumentException("Invalid expression")
            }
            return x
        }

        private fun parseExpression(): BigDecimal {
            enterDepth()
            try {
                var x = parseTerm()
                while (true) {
                    when {
                        eat('+'.code) -> x = x.add(parseTerm(), MATH_CONTEXT)
                        eat('-'.code) -> x = x.subtract(parseTerm(), MATH_CONTEXT)
                        else -> return x
                    }
                }
            } finally {
                depth--
            }
        }

        private fun parseTerm(): BigDecimal {
            var x = parseFactor()
            while (true) {
                when {
                    eat('\u00D7'.code) || eat('*'.code) -> x = x.multiply(parseFactor(), MATH_CONTEXT)
                    eat('\u00F7'.code) || eat('/'.code) -> {
                        val divisor = parseFactor()
                        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("Division by zero")
                        }
                        x = x.divide(divisor, MATH_CONTEXT)
                    }
                    eat('%'.code) -> {
                        val divisor = parseFactor()
                        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("Modulo by zero")
                        }
                        x = x.remainder(divisor, MATH_CONTEXT)
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): BigDecimal {
            enterDepth()
            try {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return parseFactor().negate()

                var x: BigDecimal
                val startPos = pos

                if (eat('('.code)) {
                    x = parseExpression()
                    eat(')'.code)
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    val token = str.substring(startPos, pos)
                    x = try {
                        BigDecimal(token)
                    } catch (e: NumberFormatException) {
                        throw IllegalArgumentException("Invalid expression", e)
                    }
                } else if (ch in 'a'.code..'z'.code) {
                    while (ch in 'a'.code..'z'.code) nextChar()
                    val func = str.substring(startPos, pos)
                    val arg = parseFactor()
                    x = when (func) {
                        "sqrt" -> sqrt(arg)
                        "cbrt" -> cbrt(arg)
                        "log" -> log10(arg)
                        "ln" -> ln(arg)
                        "exp" -> exp(arg)
                        "sin" -> sin(arg)
                        "cos" -> cos(arg)
                        "tan" -> tan(arg)
                        "asin" -> inverseTrig(arg, ::asin)
                        "acos" -> inverseTrig(arg, ::acos)
                        "atan" -> BigDecimal.valueOf(atan(arg.toDouble()))
                        else -> throw IllegalArgumentException("Invalid expression")
                    }
                } else {
                    throw IllegalArgumentException("Invalid expression")
                }

                while (true) {
                    x = when {
                        eat('^'.code) -> pow(x, parseFactor())
                        eat('E'.code) -> x.multiply(pow(BigDecimal.TEN, parseFactor()), MATH_CONTEXT)
                        eat('k'.code) -> x.movePointRight(3)
                        eat('M'.code) -> x.movePointRight(6)
                        eat('G'.code) -> x.movePointRight(9)
                        eat('T'.code) -> x.movePointRight(12)
                        eat('m'.code) -> x.movePointLeft(3)
                        eat('\u00B5'.code) -> x.movePointLeft(6)
                        eat('n'.code) -> x.movePointLeft(9)
                        eat('p'.code) -> x.movePointLeft(12)
                        else -> return x
                    }
                }
            } finally {
                depth--
            }
        }
    }

    private fun sqrt(x: BigDecimal): BigDecimal {
        if (x.signum() < 0) throw ArithmeticException("Square root of negative number")
        if (x.signum() == 0) return BigDecimal.ZERO

        val initialDouble = kotlin.math.sqrt(x.toDouble())
        var guess = if (initialDouble.isFinite() && initialDouble > 0.0) {
            BigDecimal.valueOf(initialDouble)
        } else {
            val shift = ((x.precision().toLong() - x.scale().toLong()) / 2L)
                .coerceIn(-1_000_000L, 1_000_000L)
                .toInt()
            BigDecimal.ONE.movePointRight(shift)
        }
        val two = BigDecimal.valueOf(2)
        val tolerance = BigDecimal("1E-30")

        repeat(64) {
            val next = guess.add(x.divide(guess, INTERNAL_MC), INTERNAL_MC)
                .divide(two, INTERNAL_MC)
            if (next.subtract(guess, INTERNAL_MC).abs() <= tolerance) return next
            guess = next
        }
        return guess
    }

    private fun cbrt(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return BigDecimal.ZERO
        if (x.signum() < 0) return cbrt(x.negate()).negate()

        val initialDouble = doubleCbrt(x.toDouble())
        var guess = if (initialDouble.isFinite() && initialDouble > 0.0) {
            BigDecimal.valueOf(initialDouble)
        } else {
            val shift = ((x.precision().toLong() - x.scale().toLong()) / 3L)
                .coerceIn(-1_000_000L, 1_000_000L)
                .toInt()
            BigDecimal.ONE.movePointRight(shift)
        }
        val three = BigDecimal.valueOf(3)
        val tolerance = BigDecimal("1E-30")

        repeat(64) {
            val guessSq = guess.multiply(guess, INTERNAL_MC)
            val guessCube = guessSq.multiply(guess, INTERNAL_MC)
            val denom = three.multiply(guessSq, INTERNAL_MC)
            val delta = guessCube.subtract(x, INTERNAL_MC).divide(denom, INTERNAL_MC)
            guess = guess.subtract(delta, INTERNAL_MC)
            if (delta.abs() <= tolerance) return guess
        }
        return guess
    }

    private fun pow(base: BigDecimal, exponent: BigDecimal): BigDecimal {
        if (exponent.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ONE
        if (base.compareTo(BigDecimal.ZERO) == 0) {
            if (exponent.signum() < 0) throw ArithmeticException("Zero raised to negative power")
            return BigDecimal.ZERO
        }

        val strippedExp = exponent.stripTrailingZeros()
        if (strippedExp.scale() <= 0) {
            val intExp = try {
                strippedExp.longValueExact()
            } catch (_: ArithmeticException) {
                throw ArithmeticException("Exponent overflow")
            }
            if (abs(intExp) > MAX_INT_EXPONENT) {
                throw ArithmeticException("Exponent overflow")
            }
            return intPower(base, intExp)
        }

        if (base.signum() < 0) {
            throw ArithmeticException("Negative base with fractional exponent")
        }
        val product = ln(base).multiply(exponent, INTERNAL_MC)
        return exp(product)
    }

    private fun intPower(base: BigDecimal, exponent: Long): BigDecimal {
        if (exponent < 0) {
            val positive = intPower(base, -exponent)
            return BigDecimal.ONE.divide(positive, INTERNAL_MC)
        }
        var result = BigDecimal.ONE
        var factor = base
        var e = exponent
        while (e > 0) {
            if ((e and 1L) == 1L) {
                result = result.multiply(factor, INTERNAL_MC)
            }
            e = e shr 1
            if (e > 0) {
                factor = factor.multiply(factor, INTERNAL_MC)
            }
        }
        return result
    }

    private fun exp(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return BigDecimal.ONE
        val asDouble = x.toDouble()
        if (!asDouble.isFinite() || abs(asDouble) > MAX_EXP_ARGUMENT) {
            throw ArithmeticException("Exponential overflow")
        }
        // Range reduction: x = k * ln(2) + r where |r| <= ln(2)/2
        val k = x.divide(LN_2, INTERNAL_MC).setScale(0, RoundingMode.HALF_EVEN).longValueExact()
        val r = x.subtract(LN_2.multiply(BigDecimal.valueOf(k), INTERNAL_MC), INTERNAL_MC)

        var sum = BigDecimal.ONE
        var term = BigDecimal.ONE
        val tolerance = BigDecimal("1E-32")
        for (i in 1..MAX_SERIES_ITERATIONS) {
            term = term.multiply(r, INTERNAL_MC).divide(BigDecimal.valueOf(i.toLong()), INTERNAL_MC)
            sum = sum.add(term, INTERNAL_MC)
            if (term.abs() <= tolerance) break
        }
        val scaleFactor = intPower(BigDecimal.valueOf(2), k)
        return sum.multiply(scaleFactor, INTERNAL_MC)
    }

    private fun ln(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) throw IllegalArgumentException("Logarithm of non-positive number")
        if (x.compareTo(BigDecimal.ONE) == 0) return BigDecimal.ZERO

        // Reduce x = m * 10^k with m in [0.5, 5] for rapid atanh series convergence
        val digitsBeforeDecimal = x.precision() - x.scale()
        val powerOfTen = digitsBeforeDecimal - 1
        var m = x.movePointLeft(powerOfTen)
        var k10 = powerOfTen
        if (m > BigDecimal("3.16227766")) {
            m = m.movePointLeft(1)
            k10 += 1
        } else if (m < BigDecimal("0.316227766")) {
            m = m.movePointRight(1)
            k10 -= 1
        }

        // ln(m) = 2 * (y + y^3/3 + y^5/5 + ...), where y = (m - 1) / (m + 1)
        val y = m.subtract(BigDecimal.ONE, INTERNAL_MC)
            .divide(m.add(BigDecimal.ONE, INTERNAL_MC), INTERNAL_MC)
        val ySq = y.multiply(y, INTERNAL_MC)
        var yPower = y
        var sum = y
        val tolerance = BigDecimal("1E-32")

        for (i in 1..MAX_SERIES_ITERATIONS) {
            yPower = yPower.multiply(ySq, INTERNAL_MC)
            val term = yPower.divide(BigDecimal.valueOf(2L * i + 1L), INTERNAL_MC)
            sum = sum.add(term, INTERNAL_MC)
            if (term.abs() <= tolerance) break
        }
        val lnM = sum.multiply(BigDecimal.valueOf(2), INTERNAL_MC)
        return if (k10 == 0) {
            lnM
        } else {
            lnM.add(LN_10.multiply(BigDecimal.valueOf(k10.toLong()), INTERNAL_MC), INTERNAL_MC)
        }
    }

    private fun log10(x: BigDecimal): BigDecimal {
        if (x.signum() <= 0) throw ArithmeticException("Logarithm of non-positive number")
        if (x.compareTo(BigDecimal.ONE) == 0) return BigDecimal.ZERO
        return ln(x).divide(LN_10, INTERNAL_MC)
    }

    private fun sin(x: BigDecimal): BigDecimal {
        val reduced = reduceAngle(x)
        val xSq = reduced.multiply(reduced, INTERNAL_MC)
        var term = reduced
        var sum = reduced
        val tolerance = BigDecimal("1E-30")

        for (i in 1..MAX_SERIES_ITERATIONS) {
            val denom = BigDecimal.valueOf((2L * i) * (2L * i + 1L))
            term = term.multiply(xSq, INTERNAL_MC).divide(denom, INTERNAL_MC).negate()
            sum = sum.add(term, INTERNAL_MC)
            if (term.abs() <= tolerance) break
        }
        return sum
    }

    private fun cos(x: BigDecimal): BigDecimal {
        val reduced = reduceAngle(x)
        val xSq = reduced.multiply(reduced, INTERNAL_MC)
        var term = BigDecimal.ONE
        var sum = BigDecimal.ONE
        val tolerance = BigDecimal("1E-30")

        for (i in 1..MAX_SERIES_ITERATIONS) {
            val denom = BigDecimal.valueOf((2L * i - 1L) * (2L * i))
            term = term.multiply(xSq, INTERNAL_MC).divide(denom, INTERNAL_MC).negate()
            sum = sum.add(term, INTERNAL_MC)
            if (term.abs() <= tolerance) break
        }
        return sum
    }

    // Asymptote tolerance for tan(x) so values near odd multiples of π/2 fail instead of spiking.
    private fun tan(x: BigDecimal): BigDecimal {
        val s = sin(x)
        val c = cos(x)
        if (c.abs() < COS_ZERO_EPSILON) {
            throw ArithmeticException("Tangent undefined")
        }
        return s.divide(c, INTERNAL_MC)
    }

    private fun reduceAngle(x: BigDecimal): BigDecimal {
        var r = x.remainder(TWO_PI, INTERNAL_MC)
        if (r > PI) r = r.subtract(TWO_PI, INTERNAL_MC)
        else if (r < PI.negate()) r = r.add(TWO_PI, INTERNAL_MC)
        return r
    }

    // Delegates inverse trig to IEEE 754 Double; precision is limited to Double (~15–17 digits).
    private fun inverseTrig(x: BigDecimal, fn: (Double) -> Double): BigDecimal {
        val value = x.toDouble()
        if (!value.isFinite() || value < -1.0 || value > 1.0) {
            throw ArithmeticException("Inverse trig domain error")
        }
        val result = fn(value)
        if (!result.isFinite()) throw ArithmeticException("Inverse trig domain error")
        return BigDecimal.valueOf(result)
    }
}
