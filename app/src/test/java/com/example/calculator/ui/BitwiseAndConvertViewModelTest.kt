package com.example.calculator.ui

import androidx.lifecycle.SavedStateHandle
import com.example.calculator.MainDispatcherRule
import com.example.calculator.data.CurrencyRatesRepository
import com.example.calculator.data.CurrencyRatesState
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.NumberBase
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.Operation
import com.example.calculator.domain.convert.UnitDomainConverter.Category
import com.example.calculator.ui.bitwise.BitwiseViewModel
import com.example.calculator.ui.convert.ConvertViewModel
import com.example.calculator.ui.convert.CurrencyStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class BitwiseAndConvertViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun bitwiseViewModel_convertsComputesAndHandlesErrors() {
        val vm = BitwiseViewModel(SavedStateHandle()) { Locale.US }
        assertFalse(vm.uiState.value.isSecondInputEnabled)

        vm.onInput1Changed("42")
        assertEquals("42", vm.uiState.value.decimalResult)
        assertEquals("0010 1010", vm.uiState.value.binaryResult)
        assertEquals("2A", vm.uiState.value.hexResult)

        vm.onOperationChanged(Operation.ADD)
        assertTrue(vm.uiState.value.isSecondInputEnabled)
        vm.onInput2Changed("8")
        assertEquals("50", vm.uiState.value.decimalResult)

        vm.onOperationChanged(Operation.CONVERT)
        vm.onBase1Changed(NumberBase.HEX)
        vm.onInput1Changed("05")
        vm.onTwosComplementChanged(true)
        assertEquals(NumberBase.HEX, vm.uiState.value.base1)
        assertEquals("5", vm.uiState.value.decimalResult)
    }

    @Test
    fun bitwiseViewModel_safelyRestoresInvalidSavedEnumsAndSurfacesErrorMessage() {
        val handle = SavedStateHandle(
            mapOf(
                "bitwise_base1" to "OCTAL_REMOVED",
                "bitwise_base2" to "INVALID",
                "bitwise_op" to "UNKNOWN_OP"
            )
        )
        val vm = BitwiseViewModel(handle) { Locale.US }
        assertEquals(NumberBase.DEC, vm.uiState.value.base1)
        assertEquals(NumberBase.DEC, vm.uiState.value.base2)
        assertEquals(Operation.CONVERT, vm.uiState.value.operation)

        vm.onOperationChanged(Operation.DIV)
        vm.onInput1Changed("10")
        vm.onInput2Changed("0")
        assertTrue(vm.uiState.value.isError)
        assertEquals("Division by zero", vm.uiState.value.errorMessage)

        vm.onInput2Changed("2")
        assertFalse(vm.uiState.value.isError)
        assertEquals(null, vm.uiState.value.errorMessage)
        assertEquals("5", vm.uiState.value.decimalResult)
    }

    @Test
    fun convertViewModel_defaultTemperatureTransientMinusAndReactiveCurrencyRates() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeRepo = FakeCurrencyRatesRepository()
            val vm = ConvertViewModel(fakeRepo, SavedStateHandle())
            advanceUntilIdle()

            assertEquals(Category.TEMPERATURE, vm.uiState.value.category)
            assertEquals("70", vm.uiState.value.input1)
            assertEquals("21.11", vm.uiState.value.input2)

            vm.onInput1Changed("-")
            assertEquals("-", vm.uiState.value.input1)
            assertEquals("", vm.uiState.value.input2)

            vm.onInput1Changed("-40")
            assertEquals("-40", vm.uiState.value.input2)

            vm.onCategorySelected(Category.CURRENCY)
            assertEquals(CurrencyStatus.LOADING, vm.uiState.value.currencyStatus)
            assertEquals("", vm.uiState.value.input2)

            fakeRepo.emitRates(mapOf("USD" to BigDecimal("1.08")))
            advanceUntilIdle()

            assertEquals(CurrencyStatus.LIVE, vm.uiState.value.currencyStatus)
            assertEquals("0.93", vm.uiState.value.input2)
        }

    @Test
    fun convertViewModel_usesLocaleCurrencyDefaultAndWholeNumberTimeDefault() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeRepo = FakeCurrencyRatesRepository()
            val vm = ConvertViewModel(fakeRepo, SavedStateHandle()) { Locale.UK }
            advanceUntilIdle()

            vm.onCategorySelected(Category.TIME)
            assertEquals("60", vm.uiState.value.input1)
            assertEquals("1", vm.uiState.value.input2)

            vm.onCategorySelected(Category.CURRENCY)
            assertEquals("GBP", vm.uiState.value.fromUnit.currencyCode)
            assertEquals("USD", vm.uiState.value.toUnit.currencyCode)
        }

    @Test
    fun convertViewModel_partialCurrencySavedStateFallsBackToLocalePair() =
        runTest(mainDispatcherRule.dispatcher) {
            val handle = SavedStateHandle(
                mapOf(
                    "convert_category" to Category.CURRENCY.name,
                    "convert_from_unit" to "INVALID"
                )
            )
            val vm = ConvertViewModel(FakeCurrencyRatesRepository(), handle) { Locale.US }
            advanceUntilIdle()

            assertEquals(Category.CURRENCY, vm.uiState.value.category)
            assertEquals("USD", vm.uiState.value.fromUnit.currencyCode)
            assertEquals("EUR", vm.uiState.value.toUnit.currencyCode)
        }

    @Test
    fun convertViewModel_mapsCachedReadyToLoadingAndErrorStatesAndCapsInput() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeRepo = FakeCurrencyRatesRepository()
            val vm = ConvertViewModel(fakeRepo, SavedStateHandle()) { Locale.US }
            advanceUntilIdle()

            vm.onCategorySelected(Category.CURRENCY)
            fakeRepo.emitState(
                CurrencyRatesState.Ready(
                    rates = mapOf("USD" to BigDecimal("1.08")),
                    isFromCache = true
                )
            )
            advanceUntilIdle()
            assertEquals(CurrencyStatus.LOADING, vm.uiState.value.currencyStatus)

            fakeRepo.emitState(
                CurrencyRatesState.Error(
                    message = "No network",
                    cachedRates = mapOf("USD" to BigDecimal("1.08"))
                )
            )
            advanceUntilIdle()
            assertEquals(CurrencyStatus.CACHED_OFFLINE, vm.uiState.value.currencyStatus)

            fakeRepo.emitState(
                CurrencyRatesState.Error(
                    message = "No network",
                    cachedRates = emptyMap()
                )
            )
            advanceUntilIdle()
            assertEquals(CurrencyStatus.UNAVAILABLE, vm.uiState.value.currencyStatus)

            vm.onInput1Changed("1".repeat(60))
            assertEquals(32, vm.uiState.value.input1.length)
        }

    @Test
    fun bitwiseViewModel_capsOperandInputLength() {
        val vm = BitwiseViewModel(SavedStateHandle()) { Locale.US }
        vm.onInput1Changed("1".repeat(200))
        vm.onInput2Changed("0".repeat(200))
        assertEquals(128, vm.uiState.value.input1.length)
        assertEquals(128, vm.uiState.value.input2.length)
    }

    private class FakeCurrencyRatesRepository : CurrencyRatesRepository {
        private val _state = MutableStateFlow<CurrencyRatesState>(CurrencyRatesState.Loading)
        override val state: StateFlow<CurrencyRatesState> = _state
        override suspend fun loadCachedAndRefresh() = Unit
        override suspend fun refresh() = Unit
        fun emitRates(rates: Map<String, BigDecimal>) {
            _state.value = CurrencyRatesState.Ready(rates, isFromCache = false)
        }
        fun emitState(next: CurrencyRatesState) {
            _state.value = next
        }
    }
}
