package com.example.calculator.ui.stocks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calculator.R
import com.example.calculator.domain.common.CurrencyInputParser
import com.example.calculator.domain.stocks.StockDomainCalculator.Direction
import com.example.calculator.ui.common.GroupingOutputTransformation
import com.example.calculator.ui.common.PlatformFeedback
import com.example.calculator.ui.common.SectionTransitions
import com.example.calculator.ui.common.SubtleClearIconButton
import com.example.calculator.ui.common.rememberFormattedNumberFieldState
import com.example.calculator.ui.theme.CalculatorTheme
import java.util.Locale

@Composable
fun StocksRoute(
    viewModel: StocksViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    StocksScreen(
        state = state,
        onQuantityChanged = viewModel::onQuantityChanged,
        onOriginalPriceChanged = viewModel::onOriginalPriceChanged,
        onNewPriceChanged = viewModel::onNewPriceChanged,
        onReset = viewModel::onReset,
        onCopyValue = { label, value ->
            PlatformFeedback.copyToClipboard(context, label, value)
        },
        modifier = modifier
    )
}

@Composable
fun StocksScreen(
    state: StocksUiState,
    onQuantityChanged: (String) -> Unit,
    onOriginalPriceChanged: (String) -> Unit,
    onNewPriceChanged: (String) -> Unit,
    onReset: () -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val resetDownGuard = remember { object { var fired = false } }
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] ?: Locale.getDefault() }
    val decimalSeparator = remember(locale) { CurrencyInputParser.decimalSeparator(locale) }
    val quantityTransformation = remember(locale) { GroupingOutputTransformation(locale) }
    val quantityFieldState = rememberFormattedNumberFieldState(state.quantityText)
    val originalFieldState = rememberFormattedNumberFieldState(state.originalText)
    val newFieldState = rememberFormattedNumberFieldState(state.newText)
    val clearValueLabel = stringResource(R.string.a11y_clear_value)
    val changeLabel = when (state.direction) {
        Direction.GAIN -> stringResource(R.string.total_gain)
        Direction.LOSS -> stringResource(R.string.total_loss)
        Direction.NEUTRAL -> stringResource(R.string.total_change)
    }
    val perShareLabel = stringResource(R.string.per_share)
    val percentLabel = stringResource(R.string.percent_change)
    val copyLabel = stringResource(R.string.a11y_copy_value)
    val directionWord = when (state.direction) {
        Direction.GAIN -> stringResource(R.string.stock_gain)
        Direction.LOSS -> stringResource(R.string.stock_loss)
        Direction.NEUTRAL -> stringResource(R.string.stock_unchanged)
    }

    val resultColor: Color = when (state.direction) {
        Direction.GAIN -> CalculatorTheme.colors.gainGreen
        Direction.LOSS -> CalculatorTheme.colors.lossRed
        Direction.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Always rendered so inputs below never jump when direction changes.
                DirectionBadge(direction = state.direction)

                Column(modifier = Modifier.fillMaxWidth()) {
                    StockMetricRow(
                        label = changeLabel,
                        value = state.changeText,
                        spokenSummary = "$changeLabel, ${state.changeText}",
                        valueColor = resultColor,
                        isPrimary = true,
                        copyActionLabel = copyLabel,
                        onCopy = { onCopyValue(changeLabel, state.changeText) }
                    )
                    AnimatedVisibility(
                        visible = state.quantity > 1L,
                        enter = SectionTransitions.enter,
                        exit = SectionTransitions.exit
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = { onCopyValue(perShareLabel, state.perShareChangeText) },
                                        onClickLabel = copyLabel,
                                        onLongClick = { onCopyValue(perShareLabel, state.perShareChangeText) },
                                        onLongClickLabel = copyLabel
                                    )
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "$directionWord, $perShareLabel, ${state.perShareChangeText}"
                                        liveRegion = LiveRegionMode.Polite
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = perShareLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = state.perShareChangeText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = resultColor
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)
                StockMetricRow(
                    label = percentLabel,
                    value = state.percentChangeText,
                    spokenSummary = "$directionWord, $percentLabel, ${state.percentChangeText}",
                    valueColor = resultColor,
                    isPrimary = false,
                    copyActionLabel = copyLabel,
                    onCopy = { onCopyValue(percentLabel, state.percentChangeText) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val lockQtyCursor = state.quantity == 0L
            val quantityState = rememberTextFieldState(state.quantityText)
            val currentQuantityText by rememberUpdatedState(state.quantityText)
            val currentOnQuantityChanged by rememberUpdatedState(onQuantityChanged)
            val currentLockQty by rememberUpdatedState(lockQtyCursor)
            var quantityEditTick by remember { mutableIntStateOf(0) }
            LaunchedEffect(state.quantityText, lockQtyCursor, quantityEditTick) {
                val target = quantityFieldState.valueFor(
                    text = state.quantityText,
                    lockCursorToEnd = lockQtyCursor
                )
                if (quantityState.text.toString() != target.text ||
                    quantityState.selection != target.selection
                ) {
                    quantityState.edit {
                        if (asCharSequence().toString() != target.text) {
                            replace(0, length, target.text)
                        }
                        selection = target.selection
                    }
                }
            }
            LaunchedEffect(quantityState) {
                snapshotFlow {
                    quantityState.text.toString() to quantityState.selection
                }.collect { (t, sel) ->
                    val newText = quantityFieldState.onValueChange(
                        currentText = currentQuantityText,
                        updated = TextFieldValue(text = t, selection = sel),
                        lockCursorToEnd = currentLockQty
                    )
                    if (newText != null) {
                        currentOnQuantityChanged(newText)
                        quantityEditTick++
                    } else {
                        val clamped = quantityFieldState.valueFor(
                            text = currentQuantityText,
                            lockCursorToEnd = currentLockQty
                        ).selection
                        if (quantityState.selection != clamped) {
                            quantityState.edit { selection = clamped }
                        }
                    }
                }
            }
            OutlinedTextField(
                state = quantityState,
                label = { Text(stringResource(R.string.quantity)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    textAlign = TextAlign.End,
                    fontWeight = FontWeight.SemiBold
                ),
                outputTransformation = quantityTransformation,
                trailingIcon = if (state.quantity != 0L) {
                    {
                        SubtleClearIconButton(
                            onClick = {
                                PlatformFeedback.tap(context)
                                onQuantityChanged("")
                            },
                            contentDescription = clearValueLabel
                        )
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            val lockOrigCursor = state.originalCents == 0L
            OutlinedTextField(
                value = originalFieldState.valueFor(
                    text = state.originalText,
                    lockCursorToEnd = lockOrigCursor,
                    decimalSeparator = decimalSeparator
                ),
                onValueChange = { updated ->
                    originalFieldState.onValueChange(
                        currentText = state.originalText,
                        updated = updated,
                        lockCursorToEnd = lockOrigCursor,
                        decimalSeparator = decimalSeparator
                    )?.let(onOriginalPriceChanged)
                },
                label = { Text(stringResource(R.string.original_value)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    textAlign = TextAlign.End,
                    fontWeight = FontWeight.SemiBold
                ),
                trailingIcon = if (state.originalCents != 0L) {
                    {
                        SubtleClearIconButton(
                            onClick = {
                                PlatformFeedback.tap(context)
                                onOriginalPriceChanged("")
                            },
                            contentDescription = clearValueLabel
                        )
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            val lockNewCursor = state.newCents == 0L
            OutlinedTextField(
                value = newFieldState.valueFor(
                    text = state.newText,
                    lockCursorToEnd = lockNewCursor,
                    decimalSeparator = decimalSeparator
                ),
                onValueChange = { updated ->
                    newFieldState.onValueChange(
                        currentText = state.newText,
                        updated = updated,
                        lockCursorToEnd = lockNewCursor,
                        decimalSeparator = decimalSeparator
                    )?.let(onNewPriceChanged)
                },
                label = { Text(stringResource(R.string.new_value)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    textAlign = TextAlign.End,
                    fontWeight = FontWeight.SemiBold
                ),
                trailingIcon = if (state.newCents != 0L) {
                    {
                        SubtleClearIconButton(
                            onClick = {
                                PlatformFeedback.tap(context)
                                onNewPriceChanged("")
                            },
                            contentDescription = clearValueLabel
                        )
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = {
                if (!resetDownGuard.fired) {
                    PlatformFeedback.action(context)
                }
                resetDownGuard.fired = false
                focusManager.clearFocus()
                onReset()
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = CalculatorTheme.colors.clearText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .heightIn(min = 52.dp)
                .pointerInput(context) {
                    awaitEachGesture {
                        awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        resetDownGuard.fired = true
                        PlatformFeedback.action(context)
                        val up = waitForUpOrCancellation(pass = PointerEventPass.Initial)
                        val releasedInside = up != null &&
                            up.position.x in 0f..size.width.toFloat() &&
                            up.position.y in 0f..size.height.toFloat()
                        if (!releasedInside) {
                            resetDownGuard.fired = false
                        }
                    }
                }
        ) {
            Text(
                text = stringResource(R.string.reset),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DirectionBadge(
    direction: Direction,
    modifier: Modifier = Modifier
) {
    val bgColor = when (direction) {
        Direction.GAIN -> CalculatorTheme.colors.gainContainer
        Direction.LOSS -> CalculatorTheme.colors.lossContainer
        Direction.NEUTRAL -> MaterialTheme.colorScheme.secondaryContainer
    }
    val fgColor = when (direction) {
        Direction.GAIN -> CalculatorTheme.colors.gainGreen
        Direction.LOSS -> CalculatorTheme.colors.lossRed
        Direction.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val text = when (direction) {
        Direction.GAIN -> "\u25B2 ${stringResource(R.string.stock_gain)}"
        Direction.LOSS -> "\u25BC ${stringResource(R.string.stock_loss)}"
        Direction.NEUTRAL -> stringResource(R.string.stock_unchanged)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        contentColor = fgColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun StockMetricRow(
    label: String,
    value: String,
    spokenSummary: String,
    valueColor: Color,
    isPrimary: Boolean,
    copyActionLabel: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onCopy,
                onClickLabel = copyActionLabel,
                onLongClick = onCopy,
                onLongClickLabel = copyActionLabel
            )
            .semantics(mergeDescendants = true) {
                contentDescription = spokenSummary
                liveRegion = LiveRegionMode.Polite
            }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (isPrimary) {
                MaterialTheme.typography.headlineLarge
            } else {
                MaterialTheme.typography.headlineMedium
            },
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Preview(name = "Stocks Calculator Light")
@Composable
private fun StocksScreenLightPreview() {
    CalculatorTheme(darkTheme = false) {
        StocksScreen(
            state = StocksUiState(
                quantity = 10,
                quantityText = "10",
                originalCents = 5_000L,
                originalText = "$50.00",
                newCents = 7_500L,
                newText = "$75.00",
                changeText = "$250.00",
                perShareChangeText = "$25.00",
                percentChangeText = "50%",
                direction = Direction.GAIN
            ),
            onQuantityChanged = {},
            onOriginalPriceChanged = {},
            onNewPriceChanged = {},
            onReset = {},
            onCopyValue = { _, _ -> }
        )
    }
}
