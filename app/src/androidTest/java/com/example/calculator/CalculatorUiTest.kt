package com.example.calculator

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.calculator.data.CurrencyRatesRepository
import com.example.calculator.data.CurrencyRatesState
import com.example.calculator.data.HistoryEntry
import com.example.calculator.data.HistoryRepository
import com.example.calculator.ui.basic.BasicRoute
import com.example.calculator.ui.basic.BasicViewModel
import com.example.calculator.ui.convert.ConvertRoute
import com.example.calculator.ui.convert.ConvertViewModel
import com.example.calculator.ui.stocks.StocksRoute
import com.example.calculator.ui.stocks.StocksViewModel
import com.example.calculator.ui.theme.CalculatorTheme
import com.example.calculator.ui.tips.TipsRoute
import com.example.calculator.ui.tips.TipsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CalculatorUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun basicScreen_clearHistoryRequiresConfirmationAndDisplaysErrorHint() {
        val fakeHistory = FakeHistoryRepository(
            initialEntries = listOf(HistoryEntry(id = 1L, expression = "7×8", answer = "56"))
        )
        val viewModel = BasicViewModel(
            historyRepository = fakeHistory,
            savedStateHandle = SavedStateHandle()
        )

        composeRule.setContent {
            CalculatorTheme {
                BasicRoute(viewModel = viewModel)
            }
        }

        composeRule.onNodeWithContentDescription("Past answers").performClick()
        composeRule.onNodeWithText("56").assertIsDisplayed()

        composeRule.onNodeWithText("Clear").performClick()
        composeRule.onNodeWithText("Clear history?").assertIsDisplayed()
        composeRule.onNodeWithText("This removes all saved calculations.").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Clear history?").assertDoesNotExist()
        assertEquals(1, viewModel.uiState.value.history.size)

        composeRule.onNodeWithText("Clear").performClick()
        composeRule.onNode(
            hasText("Clear") and
                hasAnyAncestor(isDialog() and hasAnyDescendant(hasText("Clear history?")))
        ).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.history.isEmpty()
        }

        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithContentDescription("Divide").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithContentDescription("Equals").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            viewModel.uiState.value.isError
        }
        composeRule.onNodeWithText("Error").assertIsDisplayed()
        composeRule.onNodeWithText("Division by zero — tap to clear").assertIsDisplayed()

        composeRule.onNodeWithText("Error").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Error").assertDoesNotExist()
    }

    @Test
    fun tipsScreen_extraChargeRowResyncsTextFieldsAndFits360dpWidth() {
        val viewModel = TipsViewModel(SavedStateHandle()) { Locale.US }

        composeRule.setContent {
            Box(modifier = Modifier.width(360.dp)) {
                CalculatorTheme {
                    TipsRoute(viewModel = viewModel)
                }
            }
        }

        composeRule.onNodeWithText("Advanced").performClick()
        composeRule.onNodeWithText("Tax").assertIsDisplayed()

        val labelField = composeRule.onNodeWithContentDescription("Label")
        labelField.performTextReplacement("A".repeat(40))
        composeRule.waitForIdle()
        assertEquals(32, viewModel.uiState.value.charges.first().label.length)
        labelField.assert(editableTextEquals("A".repeat(32)))

        labelField.performTextReplacement("Tax")
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Toggle dollar or percent", substring = true)
            .performClick()
        val valueField = composeRule.onNodeWithContentDescription("Tax value")
        valueField.performTextReplacement("8.875")
        composeRule.waitForIdle()
        assertEquals("8.87", viewModel.uiState.value.charges.first().percentText)
        valueField.assert(editableTextEquals("8.87"))

        composeRule.onNodeWithContentDescription("Toggle dollar or percent", substring = true)
            .performClick()
        composeRule.waitForIdle()

        val amountField = composeRule.onNodeWithContentDescription("Tax value")
        amountField.performTextReplacement("$0.0")
        composeRule.waitForIdle()
        amountField.assert(editableTextEquals("$0.00"))

        amountField.performTextReplacement("500")
        composeRule.waitForIdle()
        assertEquals("$5.00", viewModel.uiState.value.charges.first().amountText)
        amountField.assert(editableTextEquals("$5.00"))

        val clearNode = composeRule.onNodeWithContentDescription("Clear value")
        val removeNode = composeRule.onNodeWithContentDescription("Remove charge")
        clearNode.assertIsDisplayed()
        removeNode.assertIsDisplayed()

        val clearBounds = clearNode.getUnclippedBoundsInRoot()
        val removeBounds = removeNode.getUnclippedBoundsInRoot()

        assertTrue(
            "Expected remove button height >= 48.dp, got ${removeBounds.bottom - removeBounds.top}",
            (removeBounds.bottom - removeBounds.top) >= 48.dp
        )
        assertTrue(
            "Expected remove button width >= 48.dp, got ${removeBounds.right - removeBounds.left}",
            (removeBounds.right - removeBounds.left) >= 48.dp
        )
        assertTrue(
            "Expected clear button height >= 48.dp, got ${clearBounds.bottom - clearBounds.top}",
            (clearBounds.bottom - clearBounds.top) >= 48.dp
        )
        assertTrue(
            "Expected clear button (${clearBounds.right}) not to overlap remove button (${removeBounds.left})",
            clearBounds.right <= removeBounds.left
        )
        assertTrue(
            "Expected remove button right (${removeBounds.right}) within 360.dp",
            removeBounds.right <= 360.dp
        )
    }

    @Test
    fun convertScreen_resyncsInvalidNumericInput() {
        val viewModel = ConvertViewModel(
            currencyRatesRepository = FakeCurrencyRatesRepository(),
            savedStateHandle = SavedStateHandle()
        )

        composeRule.setContent {
            CalculatorTheme {
                ConvertRoute(viewModel = viewModel)
            }
        }

        val inputField = composeRule.onNodeWithContentDescription("Value in Fahrenheit")
        inputField.performTextReplacement("70..abc")
        composeRule.waitForIdle()
        assertEquals("70.", viewModel.uiState.value.input1)
        inputField.assert(editableTextEquals("70."))
    }

    @Test
    fun stocksScreen_resyncsZeroQuantityInput() {
        val viewModel = StocksViewModel(SavedStateHandle()) { Locale.US }

        composeRule.setContent {
            CalculatorTheme {
                StocksRoute(viewModel = viewModel)
            }
        }

        val qtyField = composeRule.onNode(hasSetTextAction() and hasText("1"))
        qtyField.performTextReplacement("0")
        composeRule.waitForIdle()
        assertEquals("0", viewModel.uiState.value.quantityText)

        composeRule.onNode(hasSetTextAction() and hasText("0")).performTextReplacement("")
        composeRule.waitForIdle()
        assertEquals("0", viewModel.uiState.value.quantityText)
        composeRule.onNode(hasSetTextAction() and hasText("0")).assertIsDisplayed()
    }

    private fun editableTextEquals(expected: String): SemanticsMatcher =
        SemanticsMatcher("EditableText == '$expected'") { node ->
            val config = node.config
            if (config.contains(SemanticsProperties.EditableText)) {
                config[SemanticsProperties.EditableText].text == expected
            } else {
                false
            }
        }

    private class FakeHistoryRepository(
        initialEntries: List<HistoryEntry> = emptyList()
    ) : HistoryRepository {
        private var nextId = (initialEntries.maxOfOrNull { it.id } ?: 0L) + 1L
        private val _history = MutableStateFlow(initialEntries)
        override val history: StateFlow<List<HistoryEntry>> = _history
        override suspend fun load() = Unit
        override suspend fun add(expression: String, answer: String) {
            _history.value = listOf(HistoryEntry(nextId++, expression, answer)) + _history.value
        }
        override suspend fun clear() {
            _history.value = emptyList()
        }
    }

    private class FakeCurrencyRatesRepository : CurrencyRatesRepository {
        private val _state = MutableStateFlow<CurrencyRatesState>(CurrencyRatesState.Loading)
        override val state: StateFlow<CurrencyRatesState> = _state
        override suspend fun loadCachedAndRefresh() = Unit
        override suspend fun refresh() = Unit
    }
}
