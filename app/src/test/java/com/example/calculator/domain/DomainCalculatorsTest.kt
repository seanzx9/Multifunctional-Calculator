package com.example.calculator.domain

import com.example.calculator.domain.bitwise.BitwiseDomainCalculator
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.EvalResult
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.NumberBase
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.Operation
import com.example.calculator.domain.common.CurrencyInputParser
import com.example.calculator.domain.common.NumberFormatter
import com.example.calculator.domain.convert.UnitDomainConverter
import com.example.calculator.domain.convert.UnitDomainConverter.Category
import com.example.calculator.domain.convert.UnitDomainConverter.ConversionResult
import com.example.calculator.domain.stocks.StockDomainCalculator
import com.example.calculator.domain.tips.TipDomainCalculator
import com.example.calculator.domain.tips.TipDomainCalculator.ChargeValueType
import com.example.calculator.domain.tips.TipDomainCalculator.ExtraChargeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringReader
import java.math.BigDecimal
import java.util.Locale

class DomainCalculatorsTest {

    // --- CurrencyInputParser & TipDomainCalculator ---

    @Test
    fun currencyInputParser_handlesAtmCentShiftingAndNonUsdOrEmptyInput() {
        assertEquals(10_000L, CurrencyInputParser.parseCents("10000"))
        assertEquals("$100.00", CurrencyInputParser.formatCents(10_000L, Locale.US))
        assertEquals(0L, CurrencyInputParser.parseCents(""))
        assertEquals(0L, CurrencyInputParser.parseCents("€ , ."))
        assertEquals(5000L, CurrencyInputParser.parseCents("€50.00"))
        // Oversized pasted input does not throw NumberFormatException
        assertTrue(CurrencyInputParser.parseCents("99999999999999999999") in 0L..9_999_999L)
    }

    @Test
    fun tipDomainCalculator_neverProducesZeroSplitAndCalculatesAccurately() {
        // Previously "100" -> 100 % 100 = 0 -> crash!
        assertEquals(1, TipDomainCalculator.sanitizeSplitCount("100"))
        assertEquals(1, TipDomainCalculator.sanitizeSplitCount("0"))
        assertEquals(1, TipDomainCalculator.sanitizeSplitCount(""))
        assertEquals(4, TipDomainCalculator.sanitizeSplitCount("4"))

        val res = TipDomainCalculator.calculate(
            bill = CurrencyInputParser.centsToBigDecimal(10_000L),
            tipPercent = BigDecimal("15"),
            splitCount = 1
        )
        assertEquals("$115.00", res.formatTotal(Locale.US))
        assertEquals("$15.00", res.formatTip(Locale.US))
    }

    // --- StockDomainCalculator ---

    @Test
    fun stockDomainCalculator_calculatesGainLossAndDirection() {
        val gain = StockDomainCalculator.calculate(
            quantity = BigDecimal("1"),
            originalPrice = BigDecimal("50.00"),
            newPrice = BigDecimal("75.00")
        )
        assertEquals(StockDomainCalculator.Direction.GAIN, gain.direction)
        assertEquals("$25.00", gain.formatAbsChange(Locale.US))
        assertEquals("50%", gain.formatAbsPercent(Locale.US))

        val loss = StockDomainCalculator.calculate(
            quantity = BigDecimal("10"),
            originalPrice = BigDecimal("100.00"),
            newPrice = BigDecimal("75.00")
        )
        assertEquals(StockDomainCalculator.Direction.LOSS, loss.direction)
        assertEquals("$250.00", loss.formatAbsChange(Locale.US))
        assertEquals("25%", loss.formatAbsPercent(Locale.US))

        assertEquals(0L, StockDomainCalculator.sanitizeQuantity(""))
        assertEquals(123L, StockDomainCalculator.sanitizeQuantity("123"))
    }

    // --- BitwiseDomainCalculator ---

    @Test
    fun bitwiseDomainCalculator_fixesHexTwosComplementAndPreservesConversions() {
        // Fixed bug: 0x05 in two's complement is positive +5, NOT -3!
        val hexPos = BitwiseDomainCalculator.convert("05", NumberBase.HEX, twosComplement = true, Locale.US)
        assertTrue(hexPos is EvalResult.Success)
        assertEquals("5", (hexPos as EvalResult.Success).decimal)

        val hexPosShort = BitwiseDomainCalculator.convert("1AF", NumberBase.HEX, twosComplement = true, Locale.US)
        assertEquals("431", (hexPosShort as EvalResult.Success).decimal)

        // 0xFF (8-bit, MSB = 1) -> -1
        val hexNeg = BitwiseDomainCalculator.convert("FF", NumberBase.HEX, twosComplement = true, Locale.US)
        assertEquals("-1", (hexNeg as EvalResult.Success).decimal)

        // 42 decimal -> 0010 1010 / 2A
        val dec42 = BitwiseDomainCalculator.convert("42", NumberBase.DEC, twosComplement = false, Locale.US)
        assertEquals("42", (dec42 as EvalResult.Success).decimal)
        assertEquals("0010 1010", dec42.groupedBinary)
        assertEquals("2A", dec42.groupedHex)

        // Arithmetic & shift
        val xor = BitwiseDomainCalculator.calculate("C", NumberBase.HEX, "10", NumberBase.DEC, Operation.XOR, false, Locale.US)
        assertEquals("6", (xor as EvalResult.Success).decimal)

        // Division by zero returns Error, does not throw
        val divZero = BitwiseDomainCalculator.calculate("10", NumberBase.DEC, "0", NumberBase.DEC, Operation.DIV, false, Locale.US)
        assertTrue(divZero is EvalResult.Error)

        // Shift amounts outside 0..63 return Error instead of silently wrapping mod 64
        val shiftTooBig = BitwiseDomainCalculator.calculate("1", NumberBase.DEC, "64", NumberBase.DEC, Operation.LEFT_SHIFT, false, Locale.US)
        assertTrue(shiftTooBig is EvalResult.Error)
        assertEquals("Shift amount must be between 0 and 63", (shiftTooBig as EvalResult.Error).message)

        val shiftNeg = BitwiseDomainCalculator.calculate("8", NumberBase.DEC, "-1", NumberBase.DEC, Operation.RIGHT_SHIFT, true, Locale.US)
        assertTrue(shiftNeg is EvalResult.Error)

        // Negative decimal operand requires two's complement in two-operand ops too
        val negUnsigned = BitwiseDomainCalculator.calculate("-5", NumberBase.DEC, "3", NumberBase.DEC, Operation.ADD, false, Locale.US)
        assertTrue(negUnsigned is EvalResult.Error)
        assertEquals("Negative value requires Two's Complement", (negUnsigned as EvalResult.Error).message)
    }

    // --- UnitDomainConverter ---

    @Test
    fun unitDomainConverter_preservesConversionsAndReturnsTypedOfflineState() {
        val tempUnits = UnitDomainConverter.unitsFor(Category.TEMPERATURE)
        val fToC = UnitDomainConverter.convert(Category.TEMPERATURE, "70", tempUnits[0], tempUnits[1])
        assertEquals(ConversionResult.Success("21.11"), fToC)

        // Transient '-' does not error or blank input
        assertEquals(ConversionResult.Empty, UnitDomainConverter.convert(Category.TEMPERATURE, "-", tempUnits[0], tempUnits[1]))
        assertEquals(ConversionResult.Success("-40"), UnitDomainConverter.convert(Category.TEMPERATURE, "-40", tempUnits[0], tempUnits[1]))

        // Angle uses BigDecimal precision
        val angleUnits = UnitDomainConverter.unitsFor(Category.ANGLE)
        assertEquals(
            ConversionResult.Success("3.14159265"),
            UnitDomainConverter.convert(Category.ANGLE, "180", angleUnits[1], angleUnits[0])
        )

        // Currency missing rates returns RatesUnavailable instead of -1.00
        val currencyUnits = UnitDomainConverter.unitsFor(Category.CURRENCY)
        val usd = currencyUnits.first { it.id == "USD" }
        val eur = currencyUnits.first { it.id == "EUR" }
        assertEquals(
            ConversionResult.RatesUnavailable,
            UnitDomainConverter.convert(Category.CURRENCY, "100", usd, eur, emptyMap())
        )

        val rates = UnitDomainConverter.parseRates(StringReader("USD:1.08\nMALFORMED\nGBP:0.85\n"))
        assertEquals(
            ConversionResult.Success("92.59"),
            UnitDomainConverter.convert(Category.CURRENCY, "100", usd, eur, rates)
        )
    }

    @Test
    fun unitDomainConverter_timeDefaultAndLocaleCurrencyPairs() {
        assertEquals("60", Category.TIME.defaultInput)
        val timeUnits = UnitDomainConverter.unitsFor(Category.TIME)
        assertEquals(
            ConversionResult.Success("1"),
            UnitDomainConverter.convert(
                Category.TIME,
                Category.TIME.defaultInput,
                timeUnits[Category.TIME.defaultFromIndex],
                timeUnits[Category.TIME.defaultToIndex]
            )
        )

        val usPair = UnitDomainConverter.defaultCurrencyPair(Locale.US)
        assertEquals("USD", usPair.first.currencyCode)
        assertEquals("EUR", usPair.second.currencyCode)

        val ukPair = UnitDomainConverter.defaultCurrencyPair(Locale.UK)
        assertEquals("GBP", ukPair.first.currencyCode)
        assertEquals("USD", ukPair.second.currencyCode)

        val dePair = UnitDomainConverter.defaultCurrencyPair(Locale.GERMANY)
        assertEquals("EUR", dePair.first.currencyCode)
        assertEquals("USD", dePair.second.currencyCode)

        val jpPair = UnitDomainConverter.defaultCurrencyPair(Locale.JAPAN)
        assertEquals("JPY", jpPair.first.currencyCode)
        assertEquals("USD", jpPair.second.currencyCode)

        // Unsupported/root locale falls back safely to USD -> EUR
        val rootPair = UnitDomainConverter.defaultCurrencyPair(Locale.ROOT)
        assertEquals("USD", rootPair.first.currencyCode)
        assertEquals("EUR", rootPair.second.currencyCode)
    }

    @Test
    fun numberFormatter_formatsCommasSkipsDecimalsExponentsAndProducesValidOffsetMap() {
        assertEquals("1,000", NumberFormatter.formatExpression("1000", Locale.US))
        assertEquals("1,234,567.89012", NumberFormatter.formatExpression("1234567.89012", Locale.US))
        assertEquals("1,000+20,000×3.14159", NumberFormatter.formatExpression("1000+20000×3.14159", Locale.US))
        // Scientific notation exponents must never get grouping separators
        assertEquals("1.5E1000", NumberFormatter.formatExpression("1.5E1000", Locale.US))
        assertEquals("1.5E-1000", NumberFormatter.formatExpression("1.5E-1000", Locale.US))
        assertEquals("1,234E+5678", NumberFormatter.formatExpression("1234E+5678", Locale.US))

        // Zero-width breaks inserted only before binary operators, never after '(', 'E', or operators
        val samples = listOf(
            "",
            "1000",
            "1000+2000×(-3000)",
            "1234567.89012÷10000",
            "sin(10000)+cos(20000)",
            "5×-3+1.5E-1000",
            "1000000^2"
        )
        for (sample in samples) {
            val mapped = NumberFormatter.formatExpressionWithMapping(
                raw = sample,
                locale = Locale.US,
                insertOperatorBreaks = true
            )
            assertEquals(sample.length + 1, mapped.rawToTransformed.size)
            assertEquals(mapped.text.length + 1, mapped.transformedToRaw.size)
            for (i in mapped.rawToTransformed.indices) {
                val t = mapped.rawToTransformed[i]
                assertTrue("rawToTransformed[$i]=$t out of bounds for '$sample'", t in 0..mapped.text.length)
                if (i > 0) {
                    assertTrue(
                        "rawToTransformed not monotonic at $i for '$sample'",
                        t >= mapped.rawToTransformed[i - 1]
                    )
                }
            }
            for (i in mapped.transformedToRaw.indices) {
                val r = mapped.transformedToRaw[i]
                assertTrue("transformedToRaw[$i]=$r out of bounds for '$sample'", r in 0..sample.length)
                if (i > 0) {
                    assertTrue(
                        "transformedToRaw not monotonic at $i for '$sample'",
                        r >= mapped.transformedToRaw[i - 1]
                    )
                }
            }
        }

        val unaryCheck = NumberFormatter.formatExpressionWithMapping("(-5+1000×-2", Locale.US, insertOperatorBreaks = true)
        assertTrue(unaryCheck.text.contains("(-5\u200B+1,000\u200B×-2"))
    }

    @Test
    fun tipDomainCalculator_advancedModeHandlesPreTaxPostTaxAndMixedCharges() {
        val charges = listOf(
            ExtraChargeInput(ChargeValueType.PERCENT, percent = BigDecimal("10")), // $10.00
            ExtraChargeInput(ChargeValueType.AMOUNT, amount = BigDecimal("5.00"))  // $5.00
        )
        val preTax = TipDomainCalculator.calculateAdvanced(
            subtotal = BigDecimal("100.00"),
            charges = charges,
            tipPercent = BigDecimal("20"),
            splitCount = 2,
            includeChargesInTip = false
        )
        // Charges = $15, Tip = 20% of $100 = $20, Grand = $135, Per person = $67.50 / $10.00
        assertEquals("$15.00", preTax.formatChargesTotal(Locale.US))
        assertEquals("$10.00", preTax.formatTipPerPerson(Locale.US))
        assertEquals("$135.00", preTax.formatGrandTotal(Locale.US))
        assertEquals("$67.50", preTax.formatTotalPerPerson(Locale.US))

        val postTax = TipDomainCalculator.calculateAdvanced(
            subtotal = BigDecimal("100.00"),
            charges = charges,
            tipPercent = BigDecimal("20"),
            splitCount = 2,
            includeChargesInTip = true
        )
        // Tip = 20% of $115 = $23, Grand = $138, Per person = $69.00 / $11.50
        assertEquals("$15.00", postTax.formatChargesTotal(Locale.US))
        assertEquals("$11.50", postTax.formatTipPerPerson(Locale.US))
        assertEquals("$138.00", postTax.formatGrandTotal(Locale.US))
        assertEquals("$69.00", postTax.formatTotalPerPerson(Locale.US))

        assertEquals("8.87", TipDomainCalculator.sanitizeChargePercent("8.875"))
        assertEquals("0.5", TipDomainCalculator.sanitizeChargePercent(".5"))
        assertEquals("100.25", TipDomainCalculator.sanitizeChargePercent("1000.25"))
    }

    @Test
    fun stockDomainCalculator_formatsLargePercentWithCommas() {
        val hugeGain = StockDomainCalculator.calculate(
            quantity = BigDecimal("1"),
            originalPrice = BigDecimal("1.00"),
            newPrice = BigDecimal("25.00")
        )
        assertEquals("2,400%", hugeGain.formatAbsPercent(Locale.US))
        assertEquals("$24.00", hugeGain.formatAbsPerShareChange(Locale.US))
    }

    @Test
    fun stockDomainCalculator_calculatesPerShareChangeAndZeroQuantity() {
        val result = StockDomainCalculator.calculate(
            quantity = BigDecimal("16"),
            originalPrice = BigDecimal("58.25"),
            newPrice = BigDecimal("64.12")
        )
        assertEquals(StockDomainCalculator.Direction.GAIN, result.direction)
        assertEquals("$93.92", result.formatAbsChange(Locale.US))
        assertEquals("$5.87", result.formatAbsPerShareChange(Locale.US))
        assertEquals("10.08%", result.formatAbsPercent(Locale.US))

        val zeroQty = StockDomainCalculator.calculate(
            quantity = BigDecimal.ZERO,
            originalPrice = BigDecimal("58.25"),
            newPrice = BigDecimal("64.12")
        )
        assertEquals(StockDomainCalculator.Direction.NEUTRAL, zeroQty.direction)
        assertEquals("$0.00", zeroQty.formatAbsChange(Locale.US))
        assertEquals("$0.00", zeroQty.formatAbsPerShareChange(Locale.US))
    }

    @Test
    fun unitDomainConverter_currenciesAreSortedAlphabetically() {
        val currencies = UnitDomainConverter.unitsFor(Category.CURRENCY)
        val displayNames = currencies.map { it.displayName }
        val sortedNames = displayNames.sortedWith(String.CASE_INSENSITIVE_ORDER)
        assertEquals(sortedNames, displayNames)
        assertTrue(currencies.any { it.currencyCode == "USD" })
        assertTrue(currencies.any { it.currencyCode == "EUR" })
        assertEquals("Australian dollar (AUD)", currencies.first().displayName)
        assertEquals("US dollar (USD)", currencies.last().displayName)
    }
}
