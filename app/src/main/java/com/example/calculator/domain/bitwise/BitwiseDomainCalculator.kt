package com.example.calculator.domain.bitwise

import java.text.NumberFormat
import java.util.Locale

/**
 * Pure 64-bit base converter (decimal, binary, hex) and bitwise/integer arithmetic calculator.
 * In two's complement mode, binary inputs sign-extend from their entered length and hex inputs
 * sign-extend from their nibble-aligned width (`length * 4`).
 */
object BitwiseDomainCalculator {
    enum class NumberBase {
        DEC,
        BIN,
        HEX
    }

    enum class Operation(val requiresSecondOperand: Boolean) {
        CONVERT(false),
        ADD(true),
        SUB(true),
        MUL(true),
        DIV(true),
        AND(true),
        OR(true),
        XOR(true),
        LEFT_SHIFT(true),
        RIGHT_SHIFT(true)
    }

    sealed interface EvalResult {
        data object Empty : EvalResult
        data class Success(
            val decimal: String,
            val groupedBinary: String,
            val groupedHex: String
        ) : EvalResult
        data class Error(val message: String) : EvalResult
    }

    fun convert(
        rawInput: String,
        base: NumberBase,
        twosComplement: Boolean,
        locale: Locale = Locale.US
    ): EvalResult {
        val cleaned = rawInput.trim().replace(" ", "")
        if (cleaned.isEmpty() || cleaned == "-") return EvalResult.Empty

        return try {
            val nf = NumberFormat.getInstance(locale)
            val decimal: String
            val binary: String
            val hex: String

            when (base) {
                NumberBase.DEC -> {
                    val value = if (twosComplement) {
                        cleaned.toLong()
                    } else {
                        if (cleaned.startsWith("-")) {
                            return EvalResult.Error("Negative value requires Two's Complement")
                        }
                        java.lang.Long.parseUnsignedLong(cleaned)
                    }
                    decimal = if (twosComplement) {
                        nf.format(value)
                    } else {
                        formatUnsignedDecimal(value, nf)
                    }
                    binary = formatSignedBinary(value, twosComplement)
                    hex = formatSignedHex(value, twosComplement)
                }
                NumberBase.BIN -> {
                    validateBinary(cleaned)
                    val unsignedBits = java.lang.Long.parseUnsignedLong(cleaned, 2)
                    decimal = if (twosComplement && cleaned.first() == '1') {
                        formatSignedBinaryDecimal(cleaned, nf)
                    } else {
                        formatUnsignedDecimal(unsignedBits, nf)
                    }
                    binary = cleaned
                    hex = java.lang.Long.toHexString(unsignedBits).uppercase(Locale.ROOT)
                }
                NumberBase.HEX -> {
                    val normalizedHex = cleaned.uppercase(Locale.ROOT)
                    validateHex(normalizedHex)
                    val unsignedBits = java.lang.Long.parseUnsignedLong(normalizedHex, 16)
                    val bitWidth = (normalizedHex.length * 4).coerceAtMost(64)
                    val paddedBinary = java.lang.Long.toBinaryString(unsignedBits)
                        .padStart(bitWidth, '0')
                    binary = java.lang.Long.toBinaryString(unsignedBits)
                    hex = normalizedHex

                    val isNegative = twosComplement && paddedBinary.first() == '1'
                    decimal = if (isNegative) {
                        formatSignedBinaryDecimal(paddedBinary, nf)
                    } else {
                        formatUnsignedDecimal(unsignedBits, nf)
                    }
                }
            }

            EvalResult.Success(
                decimal = decimal,
                groupedBinary = groupBinary(binary),
                groupedHex = groupHex(hex)
            )
        } catch (_: NumberFormatException) {
            EvalResult.Error(INVALID_64_BIT_MESSAGE)
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: INVALID_64_BIT_MESSAGE)
        }
    }

    fun calculate(
        rawInput1: String,
        base1: NumberBase,
        rawInput2: String,
        base2: NumberBase,
        operation: Operation,
        twosComplement: Boolean,
        locale: Locale = Locale.US
    ): EvalResult {
        if (!operation.requiresSecondOperand) {
            return convert(rawInput1, base1, twosComplement, locale)
        }
        val cleaned1 = rawInput1.trim().replace(" ", "")
        val cleaned2 = rawInput2.trim().replace(" ", "")
        if (cleaned1.isEmpty() || cleaned1 == "-" || cleaned2.isEmpty() || cleaned2 == "-") {
            return EvalResult.Empty
        }

        return try {
            val v0 = parseOperand(cleaned1, base1, twosComplement)
            val v1 = parseOperand(cleaned2, base2, twosComplement)

            val res: Long = when (operation) {
                Operation.CONVERT -> v0
                Operation.ADD -> v0 + v1
                Operation.SUB -> v0 - v1
                Operation.MUL -> v0 * v1
                Operation.DIV -> {
                    if (v1 == 0L) throw ArithmeticException("Division by zero")
                    if (twosComplement) v0 / v1 else java.lang.Long.divideUnsigned(v0, v1)
                }
                Operation.AND -> v0 and v1
                Operation.OR -> v0 or v1
                Operation.XOR -> v0 xor v1
                Operation.LEFT_SHIFT -> {
                    requireShiftAmount(v1)
                    v0 shl v1.toInt()
                }
                Operation.RIGHT_SHIFT -> {
                    requireShiftAmount(v1)
                    // Arithmetic shift preserves sign in two's complement; logical shift zero-fills.
                    if (twosComplement) v0 shr v1.toInt() else v0 ushr v1.toInt()
                }
            }

            val nf = NumberFormat.getInstance(locale)
            val decimal = if (twosComplement || res >= 0) {
                nf.format(res)
            } else {
                formatUnsignedDecimal(res, nf)
            }
            val binary = formatSignedBinary(res, twosComplement)
            val hex = formatSignedHex(res, twosComplement)

            EvalResult.Success(
                decimal = decimal,
                groupedBinary = groupBinary(binary),
                groupedHex = groupHex(hex)
            )
        } catch (e: ArithmeticException) {
            EvalResult.Error(e.message ?: "Math error")
        } catch (_: NumberFormatException) {
            EvalResult.Error(INVALID_64_BIT_MESSAGE)
        } catch (e: IllegalArgumentException) {
            EvalResult.Error(e.message ?: INVALID_64_BIT_MESSAGE)
        }
    }

    // Groups into 4-bit nibbles up to 16 bits, switching to 8-bit bytes for wider values.
    fun groupBinary(binary: String): String {
        val groupSize = if (binary.length > 16) 8 else 4
        val paddedLength = when {
            binary.length <= 4 -> 4
            binary.length <= 8 -> 8
            binary.length <= 12 -> 12
            binary.length <= 16 -> 16
            binary.length <= 24 -> 24
            binary.length <= 32 -> 32
            binary.length <= 40 -> 40
            binary.length <= 48 -> 48
            binary.length <= 56 -> 56
            else -> 64
        }
        val padded = binary.padStart(paddedLength, '0')
        return padded.chunked(groupSize).joinToString(" ")
    }

    fun groupHex(hex: String): String {
        val paddedLength = when {
            hex.length <= 1 -> 1
            hex.length <= 2 -> 2
            hex.length <= 4 -> 4
            hex.length <= 8 -> 8
            hex.length <= 12 -> 12
            else -> 16
        }
        val padded = hex.uppercase(Locale.ROOT).padStart(paddedLength, '0')
        return padded.chunked(4).joinToString(" ")
    }

    private fun parseOperand(cleaned: String, base: NumberBase, twosComplement: Boolean): Long =
        when (base) {
            NumberBase.DEC -> {
                if (twosComplement) {
                    cleaned.toLong()
                } else {
                    require(!cleaned.startsWith("-")) {
                        "Negative value requires Two's Complement"
                    }
                    java.lang.Long.parseUnsignedLong(cleaned)
                }
            }
            NumberBase.BIN -> {
                validateBinary(cleaned)
                val unsignedBits = java.lang.Long.parseUnsignedLong(cleaned, 2)
                if (twosComplement && cleaned.first() == '1') {
                    signExtend(unsignedBits, cleaned.length)
                } else {
                    unsignedBits
                }
            }
            NumberBase.HEX -> {
                val normalized = cleaned.uppercase(Locale.ROOT)
                validateHex(normalized)
                val unsignedBits = java.lang.Long.parseUnsignedLong(normalized, 16)
                val bitWidth = (normalized.length * 4).coerceAtMost(64)
                if (twosComplement) {
                    signExtend(unsignedBits, bitWidth)
                } else {
                    unsignedBits
                }
            }
        }

    private fun signExtend(bits: Long, bitWidth: Int): Long {
        if (bitWidth >= 64) return bits
        val shift = 64 - bitWidth
        return (bits shl shift) shr shift
    }

    // Narrow negative two's complement values to 16-bit or 32-bit display width when they fit.
    private fun formatSignedBinary(value: Long, twosComplement: Boolean): String = when {
        twosComplement && value >= Short.MIN_VALUE && value < 0 ->
            Integer.toBinaryString(0xFFFF and value.toInt())
        twosComplement && value >= Int.MIN_VALUE && value < 0 ->
            Integer.toBinaryString(value.toInt())
        else -> java.lang.Long.toBinaryString(value)
    }

    private fun formatSignedHex(value: Long, twosComplement: Boolean): String = when {
        twosComplement && value >= Short.MIN_VALUE && value < 0 ->
            Integer.toHexString(0xFFFF and value.toInt()).uppercase(Locale.ROOT)
        twosComplement && value >= Int.MIN_VALUE && value < 0 ->
            Integer.toHexString(value.toInt()).uppercase(Locale.ROOT)
        else -> java.lang.Long.toHexString(value).uppercase(Locale.ROOT)
    }

    private fun formatSignedBinaryDecimal(binary: String, nf: NumberFormat): String {
        val bits = java.lang.Long.parseUnsignedLong(binary, 2)
        val signed = signExtend(bits, binary.length.coerceAtMost(64))
        return nf.format(signed)
    }

    private fun formatUnsignedDecimal(unsignedBits: Long, nf: NumberFormat): String {
        return if (unsignedBits >= 0) {
            nf.format(unsignedBits)
        } else {
            val big = java.math.BigInteger(java.lang.Long.toUnsignedString(unsignedBits))
            nf.format(big)
        }
    }

    private const val INVALID_64_BIT_MESSAGE = "Enter a valid 64-bit integer for the selected base"

    private fun requireShiftAmount(shift: Long) {
        require(shift in 0L..63L) {
            "Shift amount must be between 0 and 63"
        }
    }

    private fun validateBinary(cleaned: String) {
        require(cleaned.length <= 64 && cleaned.all { it == '0' || it == '1' }) {
            "Invalid binary input"
        }
    }

    private fun validateHex(cleaned: String) {
        require(cleaned.length <= 16 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
            "Invalid hex input"
        }
    }
}
