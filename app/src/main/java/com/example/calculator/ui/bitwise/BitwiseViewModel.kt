package com.example.calculator.ui.bitwise

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.EvalResult
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.NumberBase
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.Operation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

@Immutable
data class BitwiseUiState(
    val input1: String = "",
    val base1: NumberBase = NumberBase.DEC,
    val input2: String = "",
    val base2: NumberBase = NumberBase.DEC,
    val operation: Operation = Operation.CONVERT,
    val twosComplement: Boolean = false,
    val decimalResult: String = "",
    val binaryResult: String = "",
    val hexResult: String = "",
    val isError: Boolean = false,
    val errorMessage: String? = null
) {
    val isSecondInputEnabled: Boolean
        get() = operation.requiresSecondOperand
}

/**
 * State holder for the base converter and bitwise calculator. Persists operands, bases,
 * operation, and two's complement mode in [SavedStateHandle].
 */
class BitwiseViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        buildState(
            input1 = savedStateHandle.get<String>(KEY_INPUT1).orEmpty(),
            base1 = NumberBase.entries.firstOrNull {
                it.name == savedStateHandle.get<String>(KEY_BASE1)
            } ?: NumberBase.DEC,
            input2 = savedStateHandle.get<String>(KEY_INPUT2).orEmpty(),
            base2 = NumberBase.entries.firstOrNull {
                it.name == savedStateHandle.get<String>(KEY_BASE2)
            } ?: NumberBase.DEC,
            operation = Operation.entries.firstOrNull {
                it.name == savedStateHandle.get<String>(KEY_OP)
            } ?: Operation.CONVERT,
            twosComplement = savedStateHandle.get<Boolean>(KEY_TWOS_COMP) ?: false
        )
    )
    val uiState: StateFlow<BitwiseUiState> = _uiState.asStateFlow()

    fun onInput1Changed(value: String) = update(input1 = value.take(MAX_INPUT_LENGTH))

    fun onBase1Changed(base: NumberBase) = update(base1 = base)

    fun onInput2Changed(value: String) = update(input2 = value.take(MAX_INPUT_LENGTH))

    fun onBase2Changed(base: NumberBase) = update(base2 = base)

    fun onOperationChanged(operation: Operation) = update(operation = operation)

    fun onTwosComplementChanged(enabled: Boolean) = update(twosComplement = enabled)

    private fun update(
        input1: String = _uiState.value.input1,
        base1: NumberBase = _uiState.value.base1,
        input2: String = _uiState.value.input2,
        base2: NumberBase = _uiState.value.base2,
        operation: Operation = _uiState.value.operation,
        twosComplement: Boolean = _uiState.value.twosComplement
    ) {
        savedStateHandle[KEY_INPUT1] = input1
        savedStateHandle[KEY_BASE1] = base1.name
        savedStateHandle[KEY_INPUT2] = input2
        savedStateHandle[KEY_BASE2] = base2.name
        savedStateHandle[KEY_OP] = operation.name
        savedStateHandle[KEY_TWOS_COMP] = twosComplement
        _uiState.value = buildState(input1, base1, input2, base2, operation, twosComplement)
    }

    private fun buildState(
        input1: String,
        base1: NumberBase,
        input2: String,
        base2: NumberBase,
        operation: Operation,
        twosComplement: Boolean
    ): BitwiseUiState {
        val eval = BitwiseDomainCalculator.calculate(
            rawInput1 = input1,
            base1 = base1,
            rawInput2 = input2,
            base2 = base2,
            operation = operation,
            twosComplement = twosComplement,
            locale = localeProvider()
        )
        return when (eval) {
            EvalResult.Empty -> BitwiseUiState(
                input1 = input1,
                base1 = base1,
                input2 = input2,
                base2 = base2,
                operation = operation,
                twosComplement = twosComplement
            )
            is EvalResult.Success -> BitwiseUiState(
                input1 = input1,
                base1 = base1,
                input2 = input2,
                base2 = base2,
                operation = operation,
                twosComplement = twosComplement,
                decimalResult = eval.decimal,
                binaryResult = eval.groupedBinary,
                hexResult = eval.groupedHex,
                isError = false
            )
            is EvalResult.Error -> BitwiseUiState(
                input1 = input1,
                base1 = base1,
                input2 = input2,
                base2 = base2,
                operation = operation,
                twosComplement = twosComplement,
                isError = true,
                errorMessage = eval.message
            )
        }
    }

    private companion object {
        const val KEY_INPUT1 = "bitwise_input1"
        const val KEY_BASE1 = "bitwise_base1"
        const val KEY_INPUT2 = "bitwise_input2"
        const val KEY_BASE2 = "bitwise_base2"
        const val KEY_OP = "bitwise_op"
        const val KEY_TWOS_COMP = "bitwise_twos_comp"
        const val MAX_INPUT_LENGTH = 128
    }
}
