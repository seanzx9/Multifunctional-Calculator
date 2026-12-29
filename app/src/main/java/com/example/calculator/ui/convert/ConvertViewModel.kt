package com.example.calculator.ui.convert

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calculator.data.CurrencyRatesRepository
import com.example.calculator.data.CurrencyRatesState
import com.example.calculator.domain.convert.UnitDomainConverter
import com.example.calculator.domain.convert.UnitDomainConverter.Category
import com.example.calculator.domain.convert.UnitDomainConverter.ConversionResult
import com.example.calculator.domain.convert.UnitDomainConverter.UnitSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Locale

enum class ActiveInput {
    FIRST,
    SECOND
}

enum class CurrencyStatus {
    NONE,
    LOADING,
    LIVE,
    CACHED_OFFLINE,
    UNAVAILABLE
}

@Immutable
data class ConvertUiState(
    val category: Category = Category.TEMPERATURE,
    val units: List<UnitSpec> = UnitDomainConverter.unitsFor(Category.TEMPERATURE),
    val fromUnit: UnitSpec = UnitDomainConverter.unitsFor(Category.TEMPERATURE)[0],
    val toUnit: UnitSpec = UnitDomainConverter.unitsFor(Category.TEMPERATURE)[1],
    val input1: String = Category.TEMPERATURE.defaultInput,
    val input2: String = "",
    val activeInput: ActiveInput = ActiveInput.FIRST,
    val currencyStatus: CurrencyStatus = CurrencyStatus.NONE
)

/**
 * State holder for bidirectional unit and currency conversion. [activeInput] determines which
 * field drives the other. Persists category, units, active side, and input in [SavedStateHandle],
 * and retries failed ECB rate fetches when switching to [Category.CURRENCY].
 */
class ConvertViewModel(
    private val currencyRatesRepository: CurrencyRatesRepository,
    private val savedStateHandle: SavedStateHandle,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private var latestRatesState: CurrencyRatesState = currencyRatesRepository.state.value

    private val _uiState = MutableStateFlow(initialState())
    val uiState: StateFlow<ConvertUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            currencyRatesRepository.state.collect { ratesState ->
                latestRatesState = ratesState
                if (_uiState.value.category == Category.CURRENCY) {
                    recomputeFromCurrent()
                }
            }
        }
    }

    fun onCategorySelected(category: Category) {
        val units = UnitDomainConverter.unitsFor(category)
        val (fromUnit, toUnit) = if (category == Category.CURRENCY) {
            UnitDomainConverter.defaultCurrencyPair(localeProvider())
        } else {
            units[category.defaultFromIndex] to units[category.defaultToIndex]
        }
        val defaultInput = category.defaultInput

        persist(category, fromUnit.id, toUnit.id, defaultInput, ActiveInput.FIRST)
        _uiState.value = buildComputedState(
            category = category,
            units = units,
            fromUnit = fromUnit,
            toUnit = toUnit,
            input1 = defaultInput,
            input2 = "",
            activeInput = ActiveInput.FIRST
        )

        if (category == Category.CURRENCY && latestRatesState is CurrencyRatesState.Error) {
            onRetryCurrencyRates()
        }
    }

    fun onFromUnitSelected(unit: UnitSpec) {
        val cur = _uiState.value
        persist(cur.category, unit.id, cur.toUnit.id, cur.input1, ActiveInput.FIRST)
        _uiState.value = buildComputedState(
            category = cur.category,
            units = cur.units,
            fromUnit = unit,
            toUnit = cur.toUnit,
            input1 = cur.input1,
            input2 = cur.input2,
            activeInput = ActiveInput.FIRST
        )
    }

    fun onToUnitSelected(unit: UnitSpec) {
        val cur = _uiState.value
        persist(cur.category, cur.fromUnit.id, unit.id, cur.input1, ActiveInput.FIRST)
        _uiState.value = buildComputedState(
            category = cur.category,
            units = cur.units,
            fromUnit = cur.fromUnit,
            toUnit = unit,
            input1 = cur.input1,
            input2 = cur.input2,
            activeInput = ActiveInput.FIRST
        )
    }

    fun onInput1Changed(raw: String) {
        val sanitized = sanitizeNumericInput(raw)
        val cur = _uiState.value
        persist(cur.category, cur.fromUnit.id, cur.toUnit.id, sanitized, ActiveInput.FIRST)
        _uiState.value = buildComputedState(
            category = cur.category,
            units = cur.units,
            fromUnit = cur.fromUnit,
            toUnit = cur.toUnit,
            input1 = sanitized,
            input2 = cur.input2,
            activeInput = ActiveInput.FIRST
        )
    }

    fun onInput2Changed(raw: String) {
        val sanitized = sanitizeNumericInput(raw)
        val cur = _uiState.value
        persist(cur.category, cur.fromUnit.id, cur.toUnit.id, sanitized, ActiveInput.SECOND)
        _uiState.value = buildComputedState(
            category = cur.category,
            units = cur.units,
            fromUnit = cur.fromUnit,
            toUnit = cur.toUnit,
            input1 = cur.input1,
            input2 = sanitized,
            activeInput = ActiveInput.SECOND
        )
    }

    fun onRetryCurrencyRates() {
        viewModelScope.launch {
            currencyRatesRepository.refresh()
        }
    }

    private fun recomputeFromCurrent() {
        _uiState.update { cur ->
            buildComputedState(
                category = cur.category,
                units = cur.units,
                fromUnit = cur.fromUnit,
                toUnit = cur.toUnit,
                input1 = cur.input1,
                input2 = cur.input2,
                activeInput = cur.activeInput
            )
        }
    }

    private fun initialState(): ConvertUiState {
        val categoryName = savedStateHandle.get<String>(KEY_CATEGORY)
        val category = Category.entries.firstOrNull { it.name == categoryName }
            ?: Category.TEMPERATURE
        val units = UnitDomainConverter.unitsFor(category)
        val fromId = savedStateHandle.get<String>(KEY_FROM_UNIT)
        val toId = savedStateHandle.get<String>(KEY_TO_UNIT)
        val (defaultFrom, defaultTo) = if (category == Category.CURRENCY) {
            UnitDomainConverter.defaultCurrencyPair(localeProvider())
        } else {
            units[category.defaultFromIndex] to units[category.defaultToIndex]
        }
        val fromUnit = units.firstOrNull { it.id == fromId } ?: defaultFrom
        val toUnit = units.firstOrNull { it.id == toId } ?: defaultTo
        val savedValue = savedStateHandle.get<String>(KEY_ACTIVE_VALUE) ?: category.defaultInput
        val activeName = savedStateHandle.get<String>(KEY_ACTIVE_INPUT)
        val active = ActiveInput.entries.firstOrNull { it.name == activeName }
            ?: ActiveInput.FIRST

        return buildComputedState(
            category = category,
            units = units,
            fromUnit = fromUnit,
            toUnit = toUnit,
            input1 = if (active == ActiveInput.FIRST) savedValue else "",
            input2 = if (active == ActiveInput.SECOND) savedValue else "",
            activeInput = active
        )
    }

    private fun buildComputedState(
        category: Category,
        units: List<UnitSpec>,
        fromUnit: UnitSpec,
        toUnit: UnitSpec,
        input1: String,
        input2: String,
        activeInput: ActiveInput
    ): ConvertUiState {
        val rates: Map<String, BigDecimal> = latestRatesState.availableRates
        val sourceValue = if (activeInput == ActiveInput.FIRST) input1 else input2
        val sourceUnit = if (activeInput == ActiveInput.FIRST) fromUnit else toUnit
        val targetUnit = if (activeInput == ActiveInput.FIRST) toUnit else fromUnit

        val result = UnitDomainConverter.convert(
            category = category,
            rawValue = sourceValue,
            fromUnit = sourceUnit,
            toUnit = targetUnit,
            currencyRates = rates
        )

        val computedTarget = when (result) {
            is ConversionResult.Success -> result.formatted
            ConversionResult.Empty,
            ConversionResult.InvalidInput,
            ConversionResult.RatesUnavailable -> ""
        }

        val currencyStatus = if (category != Category.CURRENCY) {
            CurrencyStatus.NONE
        } else {
            when (val rs = latestRatesState) {
                CurrencyRatesState.Loading -> CurrencyStatus.LOADING
                is CurrencyRatesState.Ready ->
                    if (rs.isFromCache) CurrencyStatus.LOADING else CurrencyStatus.LIVE
                is CurrencyRatesState.Error ->
                    if (rs.cachedRates.isNotEmpty()) CurrencyStatus.CACHED_OFFLINE else CurrencyStatus.UNAVAILABLE
            }
        }

        return ConvertUiState(
            category = category,
            units = units,
            fromUnit = fromUnit,
            toUnit = toUnit,
            input1 = if (activeInput == ActiveInput.FIRST) input1 else computedTarget,
            input2 = if (activeInput == ActiveInput.SECOND) input2 else computedTarget,
            activeInput = activeInput,
            currencyStatus = currencyStatus
        )
    }

    private fun sanitizeNumericInput(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length.coerceAtMost(MAX_INPUT_LENGTH))
        var hasDot = false
        for (i in trimmed.indices) {
            if (sb.length >= MAX_INPUT_LENGTH) break
            val ch = trimmed[i]
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '-' && i == 0 -> sb.append(ch)
                ch == '.' && !hasDot -> {
                    hasDot = true
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }

    private fun persist(
        category: Category,
        fromUnitId: String,
        toUnitId: String,
        activeValue: String,
        activeInput: ActiveInput
    ) {
        savedStateHandle[KEY_CATEGORY] = category.name
        savedStateHandle[KEY_FROM_UNIT] = fromUnitId
        savedStateHandle[KEY_TO_UNIT] = toUnitId
        savedStateHandle[KEY_ACTIVE_VALUE] = activeValue
        savedStateHandle[KEY_ACTIVE_INPUT] = activeInput.name
    }

    private companion object {
        const val KEY_CATEGORY = "convert_category"
        const val KEY_FROM_UNIT = "convert_from_unit"
        const val KEY_TO_UNIT = "convert_to_unit"
        const val KEY_ACTIVE_VALUE = "convert_active_value"
        const val KEY_ACTIVE_INPUT = "convert_active_input"
        const val MAX_INPUT_LENGTH = 32
    }
}
