package com.example.calculator.ui.basic

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calculator.data.HistoryEntry
import com.example.calculator.data.HistoryRepository
import com.example.calculator.domain.basic.ExpressionEditor
import com.example.calculator.domain.basic.ExpressionEditor.TokenType
import com.example.calculator.domain.basic.ScientificCalculator
import com.example.calculator.domain.basic.ScientificCalculator.EvalResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class BasicUiState(
    val expression: String = "",
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val pendingResult: String = "",
    val isSecondMode: Boolean = false,
    val isSolved: Boolean = false,
    val isError: Boolean = false,
    val errorReason: String? = null,
    val history: List<HistoryEntry> = emptyList(),
    val isHistorySheetVisible: Boolean = false
)

/**
 * State holder for the scientific calculator screen. Persists expression, selection, and mode
 * flags in [SavedStateHandle], evaluates live previews and `=` off the main thread on
 * [computationDispatcher], and cancels superseded jobs to avoid stale display updates.
 */
class BasicViewModel(
    private val historyRepository: HistoryRepository,
    private val savedStateHandle: SavedStateHandle,
    private val computationDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private var pendingJob: Job? = null
    private var equalsJob: Job? = null

    private val _uiState = MutableStateFlow(
        initialUiState()
    )
    val uiState: StateFlow<BasicUiState> = _uiState.asStateFlow()

    private fun initialUiState(): BasicUiState {
        val expr = savedStateHandle.get<String>(KEY_EXPRESSION).orEmpty()
        val legacyCursor = savedStateHandle.get<Int>(KEY_CURSOR) ?: expr.length
        val start = (savedStateHandle.get<Int>(KEY_SELECTION_START) ?: legacyCursor)
            .coerceIn(0, expr.length)
        val end = (savedStateHandle.get<Int>(KEY_SELECTION_END) ?: legacyCursor)
            .coerceIn(0, expr.length)
        val isError = savedStateHandle.get<Boolean>(KEY_ERROR) ?: false
        return BasicUiState(
            expression = expr,
            selectionStart = start,
            selectionEnd = end,
            isSecondMode = savedStateHandle.get<Boolean>(KEY_SECOND_MODE) ?: false,
            isSolved = savedStateHandle.get<Boolean>(KEY_SOLVED) ?: false,
            isError = isError,
            errorReason = if (isError) savedStateHandle.get<String>(KEY_ERROR_REASON) else null,
            history = historyRepository.history.value
        )
    }

    init {
        viewModelScope.launch {
            historyRepository.history.collect { entries ->
                _uiState.update { it.copy(history = entries) }
            }
        }
        if (_uiState.value.expression.isNotEmpty() && !_uiState.value.isSolved && !_uiState.value.isError) {
            schedulePendingEvaluation(_uiState.value.expression)
        }
    }

    fun onTokenPressed(token: String, type: TokenType, exitSecondMode: Boolean = false) {
        equalsJob?.cancel()
        val current = _uiState.value
        val edited = ExpressionEditor.insertToken(
            currentText = current.expression,
            selectionStart = current.selectionStart,
            selectionEnd = current.selectionEnd,
            token = token,
            type = type,
            wasSolved = current.isSolved,
            wasError = current.isError,
            lastAnswer = current.history.firstOrNull()?.answer
        )
        if (edited.text.length > ScientificCalculator.MAX_EXPRESSION_LENGTH) return
        val nextSecondMode = !exitSecondMode && current.isSecondMode
        applyEdit(
            expression = edited.text,
            selectionStart = edited.cursor,
            selectionEnd = edited.cursor,
            isSolved = false,
            isError = false,
            errorReason = null,
            isSecondMode = nextSecondMode
        )
        schedulePendingEvaluation(edited.text)
    }

    fun onDeletePressed() {
        equalsJob?.cancel()
        val current = _uiState.value
        val edited = ExpressionEditor.deleteAtSelection(
            currentText = current.expression,
            selectionStart = current.selectionStart,
            selectionEnd = current.selectionEnd,
            wasError = current.isError
        )
        applyEdit(
            expression = edited.text,
            selectionStart = edited.cursor,
            selectionEnd = edited.cursor,
            isSolved = false,
            isError = false,
            errorReason = null,
            isSecondMode = current.isSecondMode
        )
        schedulePendingEvaluation(edited.text)
    }

    fun onClearPressed() {
        pendingJob?.cancel()
        equalsJob?.cancel()
        applyEdit(
            expression = "",
            selectionStart = 0,
            selectionEnd = 0,
            isSolved = false,
            isError = false,
            errorReason = null,
            isSecondMode = _uiState.value.isSecondMode,
            pendingResult = ""
        )
    }

    fun onSelectionChanged(start: Int, end: Int) {
        val current = _uiState.value
        if (current.isError) {
            onClearPressed()
            return
        }
        val safeStart = start.coerceIn(0, current.expression.length)
        val safeEnd = end.coerceIn(0, current.expression.length)
        if (safeStart == current.selectionStart && safeEnd == current.selectionEnd) {
            return
        }
        val nextSolved = if (current.isSolved) false else current.isSolved
        savedStateHandle[KEY_SELECTION_START] = safeStart
        savedStateHandle[KEY_SELECTION_END] = safeEnd
        savedStateHandle[KEY_CURSOR] = safeEnd
        savedStateHandle[KEY_SOLVED] = nextSolved
        _uiState.update {
            it.copy(
                selectionStart = safeStart,
                selectionEnd = safeEnd,
                isSolved = nextSolved
            )
        }
    }

    fun onToggleSecondMode() {
        val next = !_uiState.value.isSecondMode
        savedStateHandle[KEY_SECOND_MODE] = next
        _uiState.update { it.copy(isSecondMode = next) }
    }

    fun onDisplayTapped() {
        val current = _uiState.value
        if (current.isError) {
            onClearPressed()
        } else if (current.isSolved) {
            savedStateHandle[KEY_SOLVED] = false
            _uiState.update { it.copy(isSolved = false) }
        }
    }

    fun onEqualsPressed() {
        val raw = _uiState.value.expression.trim()
        if (raw.isEmpty() || _uiState.value.isError) return

        pendingJob?.cancel()
        equalsJob?.cancel()
        equalsJob = viewModelScope.launch {
            val eval = withContext(computationDispatcher) {
                ScientificCalculator.evaluate(raw)
            }
            if (_uiState.value.expression.trim() != raw) return@launch
            when (eval) {
                EvalResult.Empty -> Unit
                is EvalResult.Success -> {
                    applyEdit(
                        expression = eval.formatted,
                        selectionStart = eval.formatted.length,
                        selectionEnd = eval.formatted.length,
                        isSolved = true,
                        isError = false,
                        errorReason = null,
                        isSecondMode = false,
                        pendingResult = ""
                    )
                    historyRepository.add(expression = raw, answer = eval.formatted)
                }
                is EvalResult.Error -> {
                    applyEdit(
                        expression = "",
                        selectionStart = 0,
                        selectionEnd = 0,
                        isSolved = true,
                        isError = true,
                        errorReason = eval.reason,
                        isSecondMode = false,
                        pendingResult = ""
                    )
                }
            }
        }
    }

    fun onOpenHistory(): Boolean {
        if (_uiState.value.history.isEmpty()) return false
        _uiState.update { it.copy(isHistorySheetVisible = true) }
        return true
    }

    fun onDismissHistory() {
        _uiState.update { it.copy(isHistorySheetVisible = false) }
    }

    fun onSelectHistoryAnswer(answer: String) {
        _uiState.update { it.copy(isHistorySheetVisible = false) }
        onTokenPressed(token = answer, type = TokenType.DIGIT)
    }

    fun onClearHistory() {
        _uiState.update { it.copy(isHistorySheetVisible = false) }
        viewModelScope.launch {
            historyRepository.clear()
        }
    }

    private fun schedulePendingEvaluation(expression: String) {
        pendingJob?.cancel()
        if (expression.isBlank()) {
            _uiState.update { it.copy(pendingResult = "") }
            return
        }
        pendingJob = viewModelScope.launch {
            val result = withContext(computationDispatcher) {
                ScientificCalculator.evaluate(expression)
            }
            val preview = when (result) {
                is EvalResult.Success -> if (result.formatted == expression) "" else result.formatted
                EvalResult.Empty, is EvalResult.Error -> ""
            }
            _uiState.update { state ->
                if (state.expression == expression && !state.isSolved) {
                    state.copy(pendingResult = preview)
                } else {
                    state
                }
            }
        }
    }

    private fun applyEdit(
        expression: String,
        selectionStart: Int,
        selectionEnd: Int,
        isSolved: Boolean,
        isError: Boolean,
        errorReason: String?,
        isSecondMode: Boolean,
        pendingResult: String? = null
    ) {
        val safeStart = selectionStart.coerceIn(0, expression.length)
        val safeEnd = selectionEnd.coerceIn(0, expression.length)
        savedStateHandle[KEY_EXPRESSION] = expression
        savedStateHandle[KEY_SELECTION_START] = safeStart
        savedStateHandle[KEY_SELECTION_END] = safeEnd
        savedStateHandle[KEY_CURSOR] = safeEnd
        savedStateHandle[KEY_SOLVED] = isSolved
        savedStateHandle[KEY_ERROR] = isError
        savedStateHandle[KEY_ERROR_REASON] = errorReason
        savedStateHandle[KEY_SECOND_MODE] = isSecondMode
        _uiState.update { cur ->
            cur.copy(
                expression = expression,
                selectionStart = safeStart,
                selectionEnd = safeEnd,
                isSolved = isSolved,
                isError = isError,
                errorReason = errorReason,
                isSecondMode = isSecondMode,
                pendingResult = pendingResult ?: cur.pendingResult
            )
        }
    }

    private companion object {
        const val KEY_EXPRESSION = "basic_expression"
        const val KEY_CURSOR = "basic_cursor"
        const val KEY_SELECTION_START = "basic_selection_start"
        const val KEY_SELECTION_END = "basic_selection_end"
        const val KEY_SOLVED = "basic_solved"
        const val KEY_ERROR = "basic_error"
        const val KEY_ERROR_REASON = "basic_error_reason"
        const val KEY_SECOND_MODE = "basic_second_mode"
    }
}
