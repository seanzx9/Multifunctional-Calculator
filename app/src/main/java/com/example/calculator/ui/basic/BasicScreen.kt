package com.example.calculator.ui.basic

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calculator.R
import com.example.calculator.data.HistoryEntry
import com.example.calculator.domain.basic.ExpressionEditor.TokenType
import com.example.calculator.domain.common.NumberFormatter
import com.example.calculator.ui.common.GroupingOutputTransformation
import com.example.calculator.ui.common.PlatformFeedback
import com.example.calculator.ui.theme.CalculatorTheme
import kotlinx.coroutines.awaitCancellation
import java.util.Locale

@Composable
fun BasicRoute(
    viewModel: BasicViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resultLabel = stringResource(R.string.result_label)

    BasicScreen(
        state = state,
        onTokenPressed = viewModel::onTokenPressed,
        onDeletePressed = viewModel::onDeletePressed,
        onClearPressed = viewModel::onClearPressed,
        onToggleSecondMode = viewModel::onToggleSecondMode,
        onEqualsPressed = viewModel::onEqualsPressed,
        onSelectionChanged = viewModel::onSelectionChanged,
        onDisplayTapped = viewModel::onDisplayTapped,
        onCopyDisplay = { text ->
            if (text.isNotEmpty()) {
                PlatformFeedback.copyToClipboard(context, resultLabel, text)
            }
        },
        onOpenHistory = {
            if (!viewModel.onOpenHistory()) {
                Toast.makeText(context, R.string.no_history, Toast.LENGTH_SHORT).show()
            }
        },
        onClearHistory = {
            PlatformFeedback.action(context)
            viewModel.onClearHistory()
            Toast.makeText(context, R.string.history_cleared, Toast.LENGTH_SHORT).show()
        },
        onDismissHistory = viewModel::onDismissHistory,
        onSelectHistoryAnswer = { answer ->
            PlatformFeedback.tap(context)
            viewModel.onSelectHistoryAnswer(answer)
        },
        modifier = modifier
    )
}

private enum class KeyStyle {
    STANDARD,
    ACCENT,
    CLEAR,
    EQUALS
}

private enum class KeyHaptic {
    TAP,
    CONFIRM
}

private data class CalcKey(
    val label: String,
    val contentDescription: String,
    val style: KeyStyle = KeyStyle.STANDARD,
    val haptic: KeyHaptic = KeyHaptic.TAP,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    val onLongClickLabel: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicScreen(
    state: BasicUiState,
    onTokenPressed: (token: String, type: TokenType, exitSecondMode: Boolean) -> Unit,
    onDeletePressed: () -> Unit,
    onClearPressed: () -> Unit,
    onToggleSecondMode: () -> Unit,
    onEqualsPressed: () -> Unit,
    onSelectionChanged: (start: Int, end: Int) -> Unit,
    onDisplayTapped: () -> Unit,
    onCopyDisplay: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onClearHistory: () -> Unit,
    onDismissHistory: () -> Unit,
    onSelectHistoryAnswer: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    val requestClearHistory: () -> Unit = {
        if (state.history.isNotEmpty()) {
            showClearHistoryDialog = true
        } else {
            onOpenHistory()
        }
    }

    val keypadRows = rememberKeypadRows(
        isSecondMode = state.isSecondMode,
        onTokenPressed = onTokenPressed,
        onDeletePressed = onDeletePressed,
        onClearPressed = onClearPressed,
        onToggleSecondMode = onToggleSecondMode,
        onEqualsPressed = onEqualsPressed,
        onOpenHistory = onOpenHistory,
        onClearHistory = requestClearHistory
    )

    val density = LocalDensity.current
    val containerSize = LocalWindowInfo.current.containerSize
    // Switch to side-by-side display + keypad on short landscape screens (e.g. phones).
    val isCompactLandscape = with(density) {
        val widthDp = containerSize.width.toDp()
        val heightDp = containerSize.height.toDp()
        (widthDp > heightDp) && (heightDp < 520.dp)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (isCompactLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CalculatorDisplayPanel(
                    expression = state.expression,
                    selectionStart = state.selectionStart,
                    selectionEnd = state.selectionEnd,
                    pendingResult = state.pendingResult,
                    isSolved = state.isSolved,
                    isError = state.isError,
                    errorReason = state.errorReason,
                    compact = true,
                    onSelectionChanged = onSelectionChanged,
                    onClearError = onDisplayTapped,
                    onCopyDisplay = { onCopyDisplay(state.expression) },
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                )
                KeypadGrid(
                    rows = keypadRows,
                    compact = true,
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CalculatorDisplayPanel(
                    expression = state.expression,
                    selectionStart = state.selectionStart,
                    selectionEnd = state.selectionEnd,
                    pendingResult = state.pendingResult,
                    isSolved = state.isSolved,
                    isError = state.isError,
                    errorReason = state.errorReason,
                    compact = false,
                    onSelectionChanged = onSelectionChanged,
                    onClearError = onDisplayTapped,
                    onCopyDisplay = { onCopyDisplay(state.expression) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.30f)
                )
                KeypadGrid(
                    rows = keypadRows,
                    compact = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.70f)
                )
            }
        }
    }

    if (state.isHistorySheetVisible) {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
        ModalBottomSheet(
            onDismissRequest = onDismissHistory,
            sheetState = sheetState
        ) {
            HistorySheetContent(
                history = state.history,
                onSelectAnswer = onSelectHistoryAnswer,
                onClearHistory = requestClearHistory
            )
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(stringResource(R.string.clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.clear_history_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearHistory()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.clear_history),
                        color = CalculatorTheme.colors.clearText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun rememberKeypadRows(
    isSecondMode: Boolean,
    onTokenPressed: (token: String, type: TokenType, exitSecondMode: Boolean) -> Unit,
    onDeletePressed: () -> Unit,
    onClearPressed: () -> Unit,
    onToggleSecondMode: () -> Unit,
    onEqualsPressed: () -> Unit,
    onOpenHistory: () -> Unit,
    onClearHistory: () -> Unit
): List<List<CalcKey>> {
    val resources = LocalResources.current
    val currentOnTokenPressed by rememberUpdatedState(onTokenPressed)
    val currentOnDeletePressed by rememberUpdatedState(onDeletePressed)
    val currentOnClearPressed by rememberUpdatedState(onClearPressed)
    val currentOnToggleSecondMode by rememberUpdatedState(onToggleSecondMode)
    val currentOnEqualsPressed by rememberUpdatedState(onEqualsPressed)
    val currentOnOpenHistory by rememberUpdatedState(onOpenHistory)
    val currentOnClearHistory by rememberUpdatedState(onClearHistory)

    return remember(isSecondMode, resources) {
        val res = resources
        fun key(
            labelRes: Int,
            a11yRes: Int,
            token: String,
            type: TokenType,
            style: KeyStyle = KeyStyle.STANDARD,
            exitSecond: Boolean = false
        ): CalcKey = CalcKey(
            label = res.getString(labelRes),
            contentDescription = res.getString(a11yRes),
            style = style,
            onClick = { currentOnTokenPressed(token, type, exitSecond) }
        )

        if (!isSecondMode) {
            listOf(
                listOf(
                    CalcKey(
                        label = res.getString(R.string.clear),
                        contentDescription = res.getString(R.string.a11y_clear),
                        style = KeyStyle.CLEAR,
                        haptic = KeyHaptic.CONFIRM,
                        onClick = { currentOnClearPressed() }
                    ),
                    CalcKey(
                        label = res.getString(R.string.second),
                        contentDescription = res.getString(R.string.a11y_second_mode),
                        style = KeyStyle.ACCENT,
                        onClick = { currentOnToggleSecondMode() }
                    ),
                    CalcKey(
                        label = res.getString(R.string.answer),
                        contentDescription = res.getString(R.string.a11y_answer_history),
                        style = KeyStyle.ACCENT,
                        onClick = { currentOnOpenHistory() },
                        onLongClick = { currentOnClearHistory() },
                        onLongClickLabel = res.getString(R.string.a11y_clear_history)
                    ),
                    CalcKey(
                        label = res.getString(R.string.delete),
                        contentDescription = res.getString(R.string.a11y_delete),
                        style = KeyStyle.ACCENT,
                        onClick = { currentOnDeletePressed() }
                    )
                ),
                listOf(
                    key(R.string.exponent, R.string.a11y_power, "^(", TokenType.OPERATOR),
                    key(R.string.ee, R.string.a11y_scientific_notation, "E", TokenType.OPERATOR),
                    key(R.string.parentheses, R.string.a11y_parentheses, "(", TokenType.FUNCTION_OR_CONST),
                    key(R.string.div_symbol, R.string.a11y_divide, "\u00F7", TokenType.OPERATOR, KeyStyle.ACCENT)
                ),
                listOf(
                    key(R.string.seven, R.string.seven, "7", TokenType.DIGIT),
                    key(R.string.eight, R.string.eight, "8", TokenType.DIGIT),
                    key(R.string.nine, R.string.nine, "9", TokenType.DIGIT),
                    key(R.string.mul_symbol, R.string.a11y_multiply, "\u00D7", TokenType.OPERATOR, KeyStyle.ACCENT)
                ),
                listOf(
                    key(R.string.four, R.string.four, "4", TokenType.DIGIT),
                    key(R.string.five, R.string.five, "5", TokenType.DIGIT),
                    key(R.string.six, R.string.six, "6", TokenType.DIGIT),
                    key(R.string.sub_symbol, R.string.a11y_subtract, "-", TokenType.OPERATOR, KeyStyle.ACCENT)
                ),
                listOf(
                    key(R.string.one, R.string.one, "1", TokenType.DIGIT),
                    key(R.string.two, R.string.two, "2", TokenType.DIGIT),
                    key(R.string.three, R.string.three, "3", TokenType.DIGIT),
                    key(R.string.add_symbol, R.string.a11y_add, "+", TokenType.OPERATOR, KeyStyle.ACCENT)
                ),
                listOf(
                    key(R.string.pos_neg, R.string.a11y_negate, "(-", TokenType.FUNCTION_OR_CONST),
                    key(R.string.zero, R.string.zero, "0", TokenType.DIGIT),
                    key(R.string.decimal, R.string.a11y_decimal, ".", TokenType.DIGIT),
                    CalcKey(
                        label = res.getString(R.string.equal_symbol),
                        contentDescription = res.getString(R.string.a11y_equals),
                        style = KeyStyle.EQUALS,
                        haptic = KeyHaptic.CONFIRM,
                        onClick = { currentOnEqualsPressed() }
                    )
                )
            )
        } else {
            listOf(
                listOf(
                    key(R.string.sqrt, R.string.a11y_sqrt, "\u221A(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.cbrt, R.string.a11y_cbrt, "\u00B3\u221A(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.pow_two, R.string.a11y_pow_two, "2^(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    CalcKey(
                        label = res.getString(R.string.first),
                        contentDescription = res.getString(R.string.a11y_first_mode),
                        style = KeyStyle.ACCENT,
                        onClick = { currentOnToggleSecondMode() }
                    )
                ),
                listOf(
                    key(R.string.sin, R.string.a11y_sin, "sin(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.cos, R.string.a11y_cos, "cos(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.tan, R.string.a11y_tan, "tan(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.pi, R.string.a11y_pi, "\u03C0", TokenType.FUNCTION_OR_CONST, exitSecond = true)
                ),
                listOf(
                    key(R.string.asin, R.string.a11y_asin, "asin(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.acos, R.string.a11y_acos, "acos(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.atan, R.string.a11y_atan, "atan(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.mod, R.string.a11y_mod, "%", TokenType.OPERATOR, exitSecond = true)
                ),
                listOf(
                    key(R.string.log, R.string.a11y_log, "log(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.pow_ten, R.string.a11y_pow_ten, "10^(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.ln, R.string.a11y_ln, "ln(", TokenType.FUNCTION_OR_CONST, exitSecond = true),
                    key(R.string.e, R.string.a11y_exp, "e^(", TokenType.FUNCTION_OR_CONST, exitSecond = true)
                ),
                listOf(
                    key(R.string.kilo, R.string.a11y_kilo, "k", TokenType.OPERATOR, exitSecond = true),
                    key(R.string.mega, R.string.a11y_mega, "M", TokenType.OPERATOR, exitSecond = true),
                    key(R.string.giga, R.string.a11y_giga, "G", TokenType.OPERATOR, exitSecond = true),
                    key(R.string.terra, R.string.a11y_tera, "T", TokenType.OPERATOR, exitSecond = true)
                ),
                listOf(
                    key(R.string.milli, R.string.a11y_milli, "m", TokenType.OPERATOR, exitSecond = true),
                    key(R.string.micro, R.string.a11y_micro, "\u00B5", TokenType.OPERATOR, exitSecond = true),
                    key(R.string.nano, R.string.a11y_nano, "n", TokenType.OPERATOR, exitSecond = true),
                    key(R.string.pico, R.string.a11y_pico, "p", TokenType.OPERATOR, exitSecond = true)
                )
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CalculatorDisplayPanel(
    expression: String,
    selectionStart: Int,
    selectionEnd: Int,
    pendingResult: String,
    isSolved: Boolean,
    isError: Boolean,
    errorReason: String?,
    compact: Boolean,
    onSelectionChanged: (start: Int, end: Int) -> Unit,
    onClearError: () -> Unit,
    onCopyDisplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] ?: Locale.getDefault() }
    val outputTransformation = remember(locale) {
        GroupingOutputTransformation(locale = locale, insertOperatorBreaks = true)
    }
    val formattedLength = remember(expression, locale) {
        NumberFormatter.formatExpression(expression, locale).length
    }
    val formattedPreview = remember(pendingResult, locale) {
        if (pendingResult.isEmpty()) "" else NumberFormatter.formatExpression(pendingResult, locale)
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(expression.length, selectionEnd) {
        if (selectionEnd >= expression.length) {
            scrollState.scrollTo(scrollState.maxValue)
        }
    }

    val errorText = stringResource(R.string.error)
    val errorHintText = if (!errorReason.isNullOrBlank()) {
        stringResource(R.string.error_tap_to_clear, errorReason)
    } else {
        stringResource(R.string.error_tap_to_clear_generic)
    }
    val spokenDisplay = when {
        isError -> listOf(stringResource(R.string.a11y_display_error), errorHintText)
            .joinToString(", ")
        expression.isEmpty() -> stringResource(R.string.a11y_display_empty)
        isSolved -> stringResource(R.string.a11y_display_result, expression)
        else -> stringResource(R.string.a11y_display_expression, expression)
    }
    val spokenPreview = if (formattedPreview.isNotEmpty()) {
        stringResource(R.string.a11y_pending_result, formattedPreview)
    } else {
        null
    }
    val secondaryText = if (isError) errorHintText else formattedPreview

    val fontSize = if (compact) {
        when {
            formattedLength <= 10 -> 32.sp
            formattedLength <= 16 -> 26.sp
            else -> 22.sp
        }
    } else {
        when {
            formattedLength <= 10 -> 44.sp
            formattedLength <= 14 -> 36.sp
            formattedLength <= 20 -> 30.sp
            else -> 24.sp
        }
    }
    // Explicit line height prevents vertical glyph clipping when overriding Material 3 typography.
    val lineHeight = (fontSize.value * 1.2f).sp
    val displayColor = when {
        isError -> CalculatorTheme.colors.lossRed
        isSolved -> CalculatorTheme.colors.gainGreen
        else -> MaterialTheme.colorScheme.onSurface
    }
    val safeStart = selectionStart.coerceIn(0, expression.length)
    val safeEnd = selectionEnd.coerceIn(0, expression.length)
    val clearErrorLabel = stringResource(R.string.a11y_clear_error)

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .then(
                if (isError) {
                    Modifier.clickable(
                        onClick = onClearError,
                        onClickLabel = clearErrorLabel
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(
                            top = if (expression.isNotEmpty() && !isError) 24.dp else 0.dp,
                            start = 4.dp,
                            end = 4.dp
                        ),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    if (isError) {
                        Text(
                            text = errorText,
                            style = TextStyle(
                                fontSize = if (compact) 32.sp else 44.sp,
                                lineHeight = if (compact) 38.sp else 53.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.End,
                                color = displayColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = spokenDisplay
                                    liveRegion = LiveRegionMode.Polite
                                }
                        )
                    } else {
                        // Suppress the soft keyboard so input comes only from the calculator keypad
                        // while preserving native cursor placement, selection, and copy handles.
                        InterceptPlatformTextInput(
                            interceptor = { _, _ -> awaitCancellation() }
                        ) {
                            val textFieldState = remember {
                                TextFieldState(
                                    initialText = expression,
                                    initialSelection = TextRange(safeStart, safeEnd)
                                )
                            }
                            val currentExpression by rememberUpdatedState(expression)
                            val currentOnSelectionChanged by rememberUpdatedState(onSelectionChanged)
                            LaunchedEffect(expression, safeStart, safeEnd) {
                                val desiredSelection = TextRange(safeStart, safeEnd)
                                if (textFieldState.text.toString() != expression ||
                                    textFieldState.selection != desiredSelection
                                ) {
                                    textFieldState.edit {
                                        if (asCharSequence().toString() != expression) {
                                            replace(0, length, expression)
                                        }
                                        selection = desiredSelection
                                    }
                                }
                            }
                            LaunchedEffect(textFieldState) {
                                snapshotFlow { textFieldState.selection }.collect { sel ->
                                    if (textFieldState.text.toString() == currentExpression) {
                                        currentOnSelectionChanged(sel.start, sel.end)
                                    }
                                }
                            }
                            BasicTextField(
                                state = textFieldState,
                                inputTransformation = InputTransformation { revertAllChanges() },
                                textStyle = TextStyle(
                                    fontSize = fontSize,
                                    lineHeight = lineHeight,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End,
                                    lineBreak = LineBreak.Simple,
                                    color = displayColor
                                ),
                                outputTransformation = outputTransformation,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                lineLimits = TextFieldLineLimits.MultiLine(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics {
                                        contentDescription = listOfNotNull(
                                            spokenDisplay,
                                            spokenPreview
                                        ).joinToString(", ")
                                        liveRegion = LiveRegionMode.Polite
                                    }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = secondaryText,
                    style = if (isError) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (isError) 2 else 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (expression.isNotEmpty() && !isError) {
                IconButton(
                    onClick = onCopyDisplay,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = stringResource(R.string.a11y_copy_display),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadGrid(
    rows: List<List<CalcKey>>,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val spacing = if (compact) 6.dp else 10.dp
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        rows.forEach { rowKeys ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                rowKeys.forEach { key ->
                    KeypadButton(
                        key = key,
                        compact = compact,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    key: CalcKey,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor: Color = when (key.style) {
        KeyStyle.EQUALS -> CalculatorTheme.colors.equalsContainer
        else -> CalculatorTheme.colors.keyContainer
    }
    val contentColor: Color = when (key.style) {
        KeyStyle.CLEAR -> CalculatorTheme.colors.clearText
        KeyStyle.ACCENT -> CalculatorTheme.colors.keyAccentText
        KeyStyle.EQUALS -> CalculatorTheme.colors.equalsContent
        KeyStyle.STANDARD -> MaterialTheme.colorScheme.onSurface
    }
    val shape = RoundedCornerShape(if (compact) 12.dp else 18.dp)
    val fontSize = when {
        compact && key.label.length == 1 -> 20.sp
        compact -> 15.sp
        key.label.length == 1 -> 28.sp
        key.label.length <= 3 -> 19.sp
        else -> 16.sp
    }

    val context = LocalContext.current
    // Fire haptics on touch-down for lower perceived latency; guard against double-firing in
    // onClick while still vibrating for accessibility-triggered clicks.
    val downGuard = remember { object { var fired = false } }
    val triggerHaptic = {
        when (key.haptic) {
            KeyHaptic.TAP -> PlatformFeedback.tap(context)
            KeyHaptic.CONFIRM -> PlatformFeedback.confirm(context)
        }
    }

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .pointerInput(key.haptic, context) {
                awaitEachGesture {
                    awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    downGuard.fired = true
                    triggerHaptic()
                    val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    val releasedInside = up != null &&
                        up.position.x in 0f..size.width.toFloat() &&
                        up.position.y in 0f..size.height.toFloat()
                    if (!releasedInside) {
                        downGuard.fired = false
                    }
                }
            }
            .combinedClickable(
                role = Role.Button,
                onClick = {
                    if (!downGuard.fired) {
                        triggerHaptic()
                    }
                    downGuard.fired = false
                    key.onClick()
                },
                onLongClick = key.onLongClick?.let { longClick ->
                    {
                        downGuard.fired = false
                        longClick()
                    }
                },
                onLongClickLabel = key.onLongClickLabel
            )
            .semantics {
                contentDescription = key.contentDescription
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = key.label,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HistorySheetContent(
    history: List<HistoryEntry>,
    onSelectAnswer: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] ?: Locale.getDefault() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(onClick = onClearHistory) {
                Text(
                    text = stringResource(R.string.clear_history),
                    color = CalculatorTheme.colors.clearText,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items = history, key = { it.id }) { entry ->
                val formattedExpr = NumberFormatter.formatExpression(entry.expression, locale)
                val formattedAnswer = NumberFormatter.formatExpression(entry.answer, locale)
                Surface(
                    onClick = { onSelectAnswer(entry.answer) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "$formattedExpr =",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formattedAnswer,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = CalculatorTheme.colors.gainGreen
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Basic Calculator Light")
@Composable
private fun BasicScreenPreview() {
    CalculatorTheme(darkTheme = false) {
        BasicScreen(
            state = BasicUiState(
                expression = "1000×8",
                selectionStart = 6,
                selectionEnd = 6,
                pendingResult = "8000"
            ),
            onTokenPressed = { _, _, _ -> },
            onDeletePressed = {},
            onClearPressed = {},
            onToggleSecondMode = {},
            onEqualsPressed = {},
            onSelectionChanged = { _, _ -> },
            onDisplayTapped = {},
            onCopyDisplay = {},
            onOpenHistory = {},
            onClearHistory = {},
            onDismissHistory = {},
            onSelectHistoryAnswer = {}
        )
    }
}
