package com.example.calculator.ui

import androidx.lifecycle.SavedStateHandle
import com.example.calculator.MainDispatcherRule
import com.example.calculator.data.HistoryEntry
import com.example.calculator.data.HistoryRepository
import com.example.calculator.domain.basic.ExpressionEditor.TokenType
import com.example.calculator.ui.basic.BasicViewModel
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

@OptIn(ExperimentalCoroutinesApi::class)
class BasicViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun basicViewModel_evaluatesPendingFinalPersistsHistoryAndHandlesEmptyHistoryOperator() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeHistory = FakeHistoryRepository()
            val vm = BasicViewModel(
                historyRepository = fakeHistory,
                savedStateHandle = SavedStateHandle(),
                computationDispatcher = mainDispatcherRule.dispatcher
            )

            // Regression: operator on empty display with empty history must not crash
            vm.onTokenPressed("+", TokenType.OPERATOR)
            assertEquals("+", vm.uiState.value.expression)
            vm.onClearPressed()
            assertEquals("", vm.uiState.value.expression)

            vm.onTokenPressed("7", TokenType.DIGIT)
            vm.onTokenPressed("×", TokenType.OPERATOR)
            vm.onTokenPressed("8", TokenType.DIGIT)
            advanceUntilIdle()
            assertEquals("56", vm.uiState.value.pendingResult)

            vm.onEqualsPressed()
            advanceUntilIdle()
            assertEquals("56", vm.uiState.value.expression)
            assertTrue(vm.uiState.value.isSolved)
            assertEquals("", vm.uiState.value.pendingResult)
            assertEquals(1, vm.uiState.value.history.size)
            assertEquals("7×8", vm.uiState.value.history.first().expression)
            assertEquals("56", vm.uiState.value.history.first().answer)

            assertTrue(vm.onOpenHistory())
            assertTrue(vm.uiState.value.isHistorySheetVisible)
            vm.onClearHistory()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.history.isEmpty())
            assertFalse(vm.onOpenHistory())

            vm.onClearPressed()
            vm.onTokenPressed("1", TokenType.DIGIT)
            vm.onTokenPressed("÷", TokenType.OPERATOR)
            vm.onTokenPressed("0", TokenType.DIGIT)
            vm.onEqualsPressed()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.isError)
            assertEquals("Division by zero", vm.uiState.value.errorReason)
            vm.onDisplayTapped()
            assertFalse(vm.uiState.value.isError)
            assertEquals(null, vm.uiState.value.errorReason)
            assertEquals("", vm.uiState.value.expression)
        }

    @Test
    fun basicViewModel_capsExpressionLength() = runTest(mainDispatcherRule.dispatcher) {
        val handle = SavedStateHandle()
        val vm = BasicViewModel(
            historyRepository = FakeHistoryRepository(),
            savedStateHandle = handle,
            computationDispatcher = mainDispatcherRule.dispatcher
        )

        val maxLen = com.example.calculator.domain.basic.ScientificCalculator.MAX_EXPRESSION_LENGTH
        repeat(maxLen + 20) {
            vm.onTokenPressed("1", TokenType.DIGIT)
        }
        assertEquals(maxLen, vm.uiState.value.expression.length)
    }

    @Test
    fun basicViewModel_supportsTapSelectionMidExpressionEditsAndUnSolve() =
        runTest(mainDispatcherRule.dispatcher) {
            val vm = BasicViewModel(
                historyRepository = FakeHistoryRepository(),
                savedStateHandle = SavedStateHandle(),
                computationDispatcher = mainDispatcherRule.dispatcher
            )

            "12+34".forEach { ch ->
                val type = if (ch.isDigit()) TokenType.DIGIT else TokenType.OPERATOR
                vm.onTokenPressed(ch.toString(), type)
            }
            vm.onSelectionChanged(start = 2, end = 2)
            vm.onTokenPressed("9", TokenType.DIGIT)
            assertEquals("129+34", vm.uiState.value.expression)
            assertEquals(3, vm.uiState.value.selectionStart)
            advanceUntilIdle()
            assertEquals("163", vm.uiState.value.pendingResult)

            // Replace selected range "129" with "7"
            vm.onSelectionChanged(start = 0, end = 3)
            vm.onTokenPressed("7", TokenType.DIGIT)
            assertEquals("7+34", vm.uiState.value.expression)

            // After solving, moving selection clears isSolved so user can edit result directly
            vm.onEqualsPressed()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.isSolved)
            assertEquals("41", vm.uiState.value.expression)
            vm.onSelectionChanged(start = 1, end = 1)
            assertFalse(vm.uiState.value.isSolved)
            vm.onTokenPressed("0", TokenType.DIGIT)
            assertEquals("401", vm.uiState.value.expression)
        }

    @Test
    fun basicViewModel_cancelsPendingEqualsOnClearOrEdit() =
        runTest(mainDispatcherRule.dispatcher) {
            val fakeHistory = FakeHistoryRepository()
            val vm = BasicViewModel(
                historyRepository = fakeHistory,
                savedStateHandle = SavedStateHandle(),
                computationDispatcher = mainDispatcherRule.dispatcher
            )

            vm.onTokenPressed("6", TokenType.DIGIT)
            vm.onTokenPressed("×", TokenType.OPERATOR)
            vm.onTokenPressed("7", TokenType.DIGIT)
            vm.onEqualsPressed()
            vm.onClearPressed()
            advanceUntilIdle()

            assertEquals("", vm.uiState.value.expression)
            assertFalse(vm.uiState.value.isSolved)
            assertTrue(vm.uiState.value.history.isEmpty())
        }

    private class FakeHistoryRepository : HistoryRepository {
        private var nextId = 1L
        private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
        override val history: StateFlow<List<HistoryEntry>> = _history
        override suspend fun load() = Unit
        override suspend fun add(expression: String, answer: String) {
            _history.value = listOf(HistoryEntry(nextId++, expression, answer)) + _history.value
        }
        override suspend fun clear() {
            _history.value = emptyList()
        }
    }
}
