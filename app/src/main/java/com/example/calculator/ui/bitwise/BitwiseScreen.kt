package com.example.calculator.ui.bitwise

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.calculator.R
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.NumberBase
import com.example.calculator.domain.bitwise.BitwiseDomainCalculator.Operation
import com.example.calculator.ui.common.PlatformFeedback
import com.example.calculator.ui.common.SectionTransitions
import com.example.calculator.ui.common.SubtleClearIconButton
import com.example.calculator.ui.theme.CalculatorTheme

@Composable
fun BitwiseRoute(
    viewModel: BitwiseViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BitwiseScreen(
        state = state,
        onInput1Changed = viewModel::onInput1Changed,
        onBase1Changed = {
            PlatformFeedback.tap(context)
            viewModel.onBase1Changed(it)
        },
        onInput2Changed = viewModel::onInput2Changed,
        onBase2Changed = {
            PlatformFeedback.tap(context)
            viewModel.onBase2Changed(it)
        },
        onOperationChanged = {
            PlatformFeedback.tap(context)
            viewModel.onOperationChanged(it)
        },
        onTwosComplementChanged = {
            PlatformFeedback.tap(context)
            viewModel.onTwosComplementChanged(it)
        },
        onCopyValue = { label, value ->
            PlatformFeedback.copyToClipboard(context, label, value)
        },
        modifier = modifier
    )
}

private data class OperationChipSpec(
    val operation: Operation,
    val label: String,
    val spokenLabel: String
)

@Composable
fun BitwiseScreen(
    state: BitwiseUiState,
    onInput1Changed: (String) -> Unit,
    onBase1Changed: (NumberBase) -> Unit,
    onInput2Changed: (String) -> Unit,
    onBase2Changed: (NumberBase) -> Unit,
    onOperationChanged: (Operation) -> Unit,
    onTwosComplementChanged: (Boolean) -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val errorText = stringResource(R.string.error)
    val emptySpoken = stringResource(R.string.a11y_empty_result)
    val copyLabel = stringResource(R.string.a11y_copy_value)
    val decResultLabel = stringResource(R.string.dec_result)
    val binResultLabel = stringResource(R.string.bin_result)
    val hexResultLabel = stringResource(R.string.hex_result)
    val isShiftOp = state.operation == Operation.LEFT_SHIFT || state.operation == Operation.RIGHT_SHIFT
    val input1Title = stringResource(if (state.isSecondInputEnabled) R.string.val1 else R.string.val_single)
    val input2Title = stringResource(if (isShiftOp) R.string.val_shift_amount else R.string.val2)
    val input1Placeholder = stringResource(examplePlaceholderRes(state.base1, isShiftAmount = false))
    val input2Placeholder = stringResource(examplePlaceholderRes(state.base2, isShiftAmount = isShiftOp))

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BitwiseResultItem(
                    label = decResultLabel,
                    value = if (state.isError) errorText else state.decimalResult,
                    emptySpoken = emptySpoken,
                    copyActionLabel = copyLabel,
                    isError = state.isError,
                    onCopy = {
                        // Copy raw ungrouped digits so pasted values stay parseable in code/tools.
                        if (!state.isError && state.decimalResult.isNotEmpty()) {
                            val rawDecimal = state.decimalResult.filter { it.isDigit() || it == '-' }
                            onCopyValue(decResultLabel, rawDecimal)
                        }
                    }
                )
                HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)
                BitwiseResultItem(
                    label = binResultLabel,
                    value = if (state.isError) errorText else state.binaryResult,
                    emptySpoken = emptySpoken,
                    copyActionLabel = copyLabel,
                    isError = state.isError,
                    onCopy = {
                        if (!state.isError && state.binaryResult.isNotEmpty()) {
                            onCopyValue(binResultLabel, state.binaryResult.replace(" ", ""))
                        }
                    }
                )
                HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)
                BitwiseResultItem(
                    label = hexResultLabel,
                    value = if (state.isError) errorText else state.hexResult,
                    emptySpoken = emptySpoken,
                    copyActionLabel = copyLabel,
                    isError = state.isError,
                    onCopy = {
                        if (!state.isError && state.hexResult.isNotEmpty()) {
                            onCopyValue(hexResultLabel, state.hexResult.replace(" ", ""))
                        }
                    }
                )
                AnimatedVisibility(
                    visible = state.isError && !state.errorMessage.isNullOrBlank(),
                    enter = SectionTransitions.enter,
                    exit = SectionTransitions.exit
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = CalculatorTheme.colors.lossRed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        ) {
            OperandInputSection(
                title = input1Title,
                placeholder = input1Placeholder,
                value = state.input1,
                base = state.base1,
                onValueChange = onInput1Changed,
                onBaseChange = onBase1Changed,
                onDone = { focusManager.clearFocus() }
            )

            AnimatedVisibility(
                visible = state.isSecondInputEnabled,
                enter = SectionTransitions.enter,
                exit = SectionTransitions.exit
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    OperandInputSection(
                        title = input2Title,
                        placeholder = input2Placeholder,
                        value = state.input2,
                        base = state.base2,
                        onValueChange = onInput2Changed,
                        onBaseChange = onBase2Changed,
                        onDone = { focusManager.clearFocus() }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .clip(RoundedCornerShape(16.dp))
                .toggleable(
                    value = state.twosComplement,
                    role = Role.Switch,
                    onValueChange = onTwosComplementChanged
                ),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.com),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = state.twosComplement,
                    onCheckedChange = null
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val row1 = listOf(
                OperationChipSpec(
                    Operation.CONVERT,
                    stringResource(R.string.con),
                    stringResource(R.string.a11y_op_convert)
                ),
                OperationChipSpec(
                    Operation.ADD,
                    stringResource(R.string.add_symbol),
                    stringResource(R.string.a11y_op_add)
                ),
                OperationChipSpec(
                    Operation.SUB,
                    stringResource(R.string.sub_symbol),
                    stringResource(R.string.a11y_op_sub)
                ),
                OperationChipSpec(
                    Operation.MUL,
                    stringResource(R.string.mul_symbol),
                    stringResource(R.string.a11y_op_mul)
                ),
                OperationChipSpec(
                    Operation.DIV,
                    stringResource(R.string.div_symbol),
                    stringResource(R.string.a11y_op_div)
                )
            )
            val row2 = listOf(
                OperationChipSpec(
                    Operation.AND,
                    stringResource(R.string.and),
                    stringResource(R.string.a11y_op_and)
                ),
                OperationChipSpec(
                    Operation.OR,
                    stringResource(R.string.or),
                    stringResource(R.string.a11y_op_or)
                ),
                OperationChipSpec(
                    Operation.XOR,
                    stringResource(R.string.xor),
                    stringResource(R.string.a11y_op_xor)
                ),
                OperationChipSpec(
                    Operation.LEFT_SHIFT,
                    stringResource(R.string.left_shift),
                    stringResource(R.string.a11y_op_lshift)
                ),
                OperationChipSpec(
                    Operation.RIGHT_SHIFT,
                    stringResource(R.string.right_shift),
                    stringResource(R.string.a11y_op_rshift)
                )
            )
            val handleOperationSelected: (Operation) -> Unit = { op ->
                if (!op.requiresSecondOperand) {
                    focusManager.clearFocus()
                }
                onOperationChanged(op)
            }
            OperationRow(row1, state.operation, handleOperationSelected)
            OperationRow(row2, state.operation, handleOperationSelected)
        }
    }
}

@Composable
private fun BitwiseResultItem(
    label: String,
    value: String,
    emptySpoken: String,
    copyActionLabel: String,
    isError: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canCopy = value.isNotEmpty() && !isError
    val spokenValue = value.ifEmpty { emptySpoken }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (canCopy) {
                    Modifier.combinedClickable(
                        onClick = onCopy,
                        onClickLabel = copyActionLabel,
                        onLongClick = onCopy,
                        onLongClickLabel = copyActionLabel
                    )
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, $spokenValue"
                liveRegion = LiveRegionMode.Polite
            }
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifEmpty { "\u2014" },
            style = if (value.length > 20) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.titleLarge
            },
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = when {
                isError -> CalculatorTheme.colors.lossRed
                value.isEmpty() -> MaterialTheme.colorScheme.outline
                else -> MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@StringRes
private fun examplePlaceholderRes(base: NumberBase, isShiftAmount: Boolean): Int = when {
    isShiftAmount && base == NumberBase.DEC -> R.string.bitwise_example_shift
    base == NumberBase.DEC -> R.string.bitwise_example_dec
    base == NumberBase.BIN -> R.string.bitwise_example_bin
    else -> R.string.bitwise_example_hex
}

@Composable
private fun OperandInputSection(
    title: String,
    placeholder: String,
    value: String,
    base: NumberBase,
    onValueChange: (String) -> Unit,
    onBaseChange: (NumberBase) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clearValueLabel = stringResource(R.string.a11y_clear_value)
    val keyboardType = when (base) {
        NumberBase.HEX -> KeyboardType.Ascii
        NumberBase.DEC, NumberBase.BIN -> KeyboardType.Number
    }
    val bases = listOf(
        NumberBase.DEC to stringResource(R.string.dec_type),
        NumberBase.BIN to stringResource(R.string.bin_type),
        NumberBase.HEX to stringResource(R.string.hex_type)
    )

    Column(
        modifier = modifier
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(title) },
            placeholder = { Text(placeholder) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontFamily = FontFamily.Monospace
            ),
            trailingIcon = if (value.isNotEmpty()) {
                {
                    SubtleClearIconButton(
                        onClick = {
                            PlatformFeedback.tap(context)
                            onValueChange("")
                        },
                        contentDescription = clearValueLabel
                    )
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth()
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            bases.forEachIndexed { index, pair ->
                val itemBase = pair.first
                val label = pair.second
                SegmentedButton(
                    selected = base == itemBase,
                    onClick = { onBaseChange(itemBase) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = bases.size)
                ) {
                    Text(label)
                }
            }
        }
    }
}

@Composable
private fun OperationRow(
    items: List<OperationChipSpec>,
    selected: Operation,
    onSelected: (Operation) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { spec ->
            val isSelected = selected == spec.operation
            val shape = RoundedCornerShape(14.dp)
            Surface(
                shape = shape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                border = if (isSelected) {
                    null
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = { onSelected(spec.operation) }
                    )
                    .semantics {
                        contentDescription = spec.spokenLabel
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Preview(name = "Bitwise Calculator Light")
@Composable
private fun BitwiseScreenPreview() {
    CalculatorTheme(darkTheme = false) {
        BitwiseScreen(
            state = BitwiseUiState(
                input1 = "42",
                decimalResult = "42",
                binaryResult = "0010 1010",
                hexResult = "2A"
            ),
            onInput1Changed = {},
            onBase1Changed = {},
            onInput2Changed = {},
            onBase2Changed = {},
            onOperationChanged = {},
            onTwosComplementChanged = {},
            onCopyValue = { _, _ -> }
        )
    }
}
