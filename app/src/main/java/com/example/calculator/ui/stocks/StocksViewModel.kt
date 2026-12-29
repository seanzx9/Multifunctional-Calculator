package com.example.calculator.ui.stocks

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.calculator.domain.common.CurrencyInputParser
import com.example.calculator.domain.stocks.StockDomainCalculator
import com.example.calculator.domain.stocks.StockDomainCalculator.Direction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal
import java.util.Locale

@Immutable
data class StocksUiState(
    val quantity: Long = DEFAULT_QUANTITY,
    val quantityText: String = DEFAULT_QUANTITY.toString(),
    val originalCents: Long = 0L,
    val originalText: String = "$0.00",
    val newCents: Long = 0L,
    val newText: String = "$0.00",
    val changeText: String = "$0.00",
    val perShareChangeText: String = "$0.00",
    val percentChangeText: String = "0%",
    val direction: Direction = Direction.NEUTRAL
) {
    companion object {
        const val DEFAULT_QUANTITY = 1L
    }
}

/**
 * State holder for the price and percentage change calculator using cent-shifting currency
 * inputs and [SavedStateHandle] persistence.
 */
class StocksViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        buildState(
            quantity = savedStateHandle.get<Long>(KEY_QUANTITY) ?: StocksUiState.DEFAULT_QUANTITY,
            originalCents = savedStateHandle.get<Long>(KEY_ORIGINAL_CENTS) ?: 0L,
            newCents = savedStateHandle.get<Long>(KEY_NEW_CENTS) ?: 0L
        )
    )
    val uiState: StateFlow<StocksUiState> = _uiState.asStateFlow()

    fun onQuantityChanged(rawInput: String) {
        val sanitized = StockDomainCalculator.sanitizeQuantity(rawInput)
        update(quantity = sanitized)
    }

    fun onOriginalPriceChanged(rawInput: String) {
        val cents = CurrencyInputParser.parseCents(rawInput)
        update(originalCents = cents)
    }

    fun onNewPriceChanged(rawInput: String) {
        val cents = CurrencyInputParser.parseCents(rawInput)
        update(newCents = cents)
    }

    fun onReset() {
        update(
            quantity = StocksUiState.DEFAULT_QUANTITY,
            originalCents = 0L,
            newCents = 0L
        )
    }

    private fun update(
        quantity: Long = _uiState.value.quantity,
        originalCents: Long = _uiState.value.originalCents,
        newCents: Long = _uiState.value.newCents
    ) {
        savedStateHandle[KEY_QUANTITY] = quantity
        savedStateHandle[KEY_ORIGINAL_CENTS] = originalCents
        savedStateHandle[KEY_NEW_CENTS] = newCents
        _uiState.value = buildState(quantity, originalCents, newCents)
    }

    private fun buildState(quantity: Long, originalCents: Long, newCents: Long): StocksUiState {
        val locale = localeProvider()
        val result = StockDomainCalculator.calculate(
            quantity = BigDecimal.valueOf(quantity),
            originalPrice = CurrencyInputParser.centsToBigDecimal(originalCents),
            newPrice = CurrencyInputParser.centsToBigDecimal(newCents)
        )
        return StocksUiState(
            quantity = quantity,
            quantityText = quantity.toString(),
            originalCents = originalCents,
            originalText = CurrencyInputParser.formatCents(originalCents, locale),
            newCents = newCents,
            newText = CurrencyInputParser.formatCents(newCents, locale),
            changeText = result.formatAbsChange(locale),
            perShareChangeText = result.formatAbsPerShareChange(locale),
            percentChangeText = result.formatAbsPercent(locale),
            direction = result.direction
        )
    }

    private companion object {
        const val KEY_QUANTITY = "stocks_quantity"
        const val KEY_ORIGINAL_CENTS = "stocks_original_cents"
        const val KEY_NEW_CENTS = "stocks_new_cents"
    }
}
