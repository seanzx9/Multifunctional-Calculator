package com.example.calculator.ui.tips

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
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
import com.example.calculator.domain.tips.TipDomainCalculator.ChargeValueType
import com.example.calculator.ui.common.PlatformFeedback
import com.example.calculator.ui.common.SectionTransitions
import com.example.calculator.ui.common.SubtleClearIconButton
import com.example.calculator.ui.common.rememberFormattedNumberFieldState
import com.example.calculator.ui.theme.CalculatorTheme
import java.util.Locale

@Composable
fun TipsRoute(
    viewModel: TipsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val defaultTaxLabel = stringResource(R.string.charge_tax)
    val defaultSurchargeLabel = stringResource(R.string.charge_surcharge)
    val defaultFeeLabel = stringResource(R.string.charge_fee)

    TipsScreen(
        state = state,
        onModeChanged = { mode ->
            PlatformFeedback.tap(context)
            viewModel.onModeChanged(mode)
        },
        onBillChanged = viewModel::onBillChanged,
        onTipPercentChanged = viewModel::onTipPercentChanged,
        onIncrementTip = {
            PlatformFeedback.tap(context)
            viewModel.onIncrementTip()
        },
        onDecrementTip = {
            PlatformFeedback.tap(context)
            viewModel.onDecrementTip()
        },
        onSplitChanged = viewModel::onSplitChanged,
        onIncrementSplit = {
            PlatformFeedback.tap(context)
            viewModel.onIncrementSplit()
        },
        onDecrementSplit = {
            PlatformFeedback.tap(context)
            viewModel.onDecrementSplit()
        },
        onAddCharge = {
            PlatformFeedback.tap(context)
            val label = when (state.charges.size) {
                0 -> defaultTaxLabel
                1 -> defaultSurchargeLabel
                else -> defaultFeeLabel
            }
            viewModel.onAddCharge(label)
        },
        onRemoveCharge = { id ->
            PlatformFeedback.tap(context)
            viewModel.onRemoveCharge(id)
        },
        onChargeLabelChanged = viewModel::onChargeLabelChanged,
        onChargeTypeChanged = { id, type ->
            PlatformFeedback.tap(context)
            viewModel.onChargeTypeChanged(id, type)
        },
        onChargeValueChanged = viewModel::onChargeValueChanged,
        onIncludeChargesInTipChanged = { include ->
            PlatformFeedback.tap(context)
            viewModel.onIncludeChargesInTipChanged(include)
        },
        onReset = {
            viewModel.onReset(defaultTaxLabel)
        },
        onCopyValue = { label, value ->
            PlatformFeedback.copyToClipboard(context, label, value)
        },
        modifier = modifier
    )
}

@Composable
fun TipsScreen(
    state: TipsUiState,
    onModeChanged: (TipMode) -> Unit,
    onBillChanged: (String) -> Unit,
    onTipPercentChanged: (String) -> Unit,
    onIncrementTip: () -> Unit,
    onDecrementTip: () -> Unit,
    onSplitChanged: (String) -> Unit,
    onIncrementSplit: () -> Unit,
    onDecrementSplit: () -> Unit,
    onAddCharge: () -> Unit,
    onRemoveCharge: (Long) -> Unit,
    onChargeLabelChanged: (Long, String) -> Unit,
    onChargeTypeChanged: (Long, ChargeValueType) -> Unit,
    onChargeValueChanged: (Long, String) -> Unit,
    onIncludeChargesInTipChanged: (Boolean) -> Unit,
    onReset: () -> Unit,
    onCopyValue: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] ?: Locale.getDefault() }
    val decimalSeparator = remember(locale) { CurrencyInputParser.decimalSeparator(locale) }
    val currencySymbol = remember(locale) { CurrencyInputParser.currencySymbol(locale) }
    val resetDownGuard = remember { object { var fired = false } }
    val totalLabel = stringResource(
        if (state.splitCount > 1) R.string.total_per_person else R.string.total
    )
    val tipLabel = stringResource(
        if (state.splitCount > 1) R.string.tip_per_person else R.string.tip
    )
    val chargesTotalLabel = stringResource(R.string.charges_total)
    val chargesShortLabel = stringResource(R.string.charges_short)
    val grandTotalLabel = stringResource(R.string.grand_total)
    val copyLabel = stringResource(R.string.a11y_copy_value)
    val clearValueLabel = stringResource(R.string.a11y_clear_value)
    val modes = listOf(
        TipMode.SIMPLE to stringResource(R.string.tip_mode_simple),
        TipMode.ADVANCED to stringResource(R.string.tip_mode_advanced)
    )

    val billFieldState = rememberFormattedNumberFieldState(state.billText)
    val tipPercentFieldState = rememberFormattedNumberFieldState(state.tipPercentText)
    val splitFieldState = rememberFormattedNumberFieldState(state.splitText)
    val isAdvanced = state.mode == TipMode.ADVANCED

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            modes.forEachIndexed { index, pair ->
                val mode = pair.first
                val label = pair.second
                SegmentedButton(
                    selected = state.mode == mode,
                    onClick = { onModeChanged(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                ) {
                    Text(label)
                }
            }
        }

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
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ResultMetricRow(
                    label = totalLabel,
                    value = state.totalPerPersonText,
                    highlight = true,
                    copyActionLabel = copyLabel,
                    onCopy = { onCopyValue(totalLabel, state.totalPerPersonText) }
                )
                HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)
                Column(modifier = Modifier.fillMaxWidth()) {
                    ResultMetricRow(
                        label = tipLabel,
                        value = state.tipPerPersonText,
                        highlight = false,
                        copyActionLabel = copyLabel,
                        onCopy = { onCopyValue(tipLabel, state.tipPerPersonText) }
                    )
                    AnimatedVisibility(
                        visible = isAdvanced,
                        enter = SectionTransitions.enter,
                        exit = SectionTransitions.exit
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)
                            Spacer(modifier = Modifier.height(10.dp))
                            SecondaryMetricRow(
                                label = chargesShortLabel,
                                value = state.chargesTotalText,
                                copyActionLabel = copyLabel,
                                onCopy = { onCopyValue(chargesTotalLabel, state.chargesTotalText) }
                            )
                            AnimatedVisibility(
                                visible = state.splitCount > 1,
                                enter = SectionTransitions.enter,
                                exit = SectionTransitions.exit
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SecondaryMetricRow(
                                        label = grandTotalLabel,
                                        value = state.grandTotalText,
                                        copyActionLabel = copyLabel,
                                        onCopy = { onCopyValue(grandTotalLabel, state.grandTotalText) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val billFieldLabel = if (isAdvanced) {
                stringResource(R.string.subtotal)
            } else {
                stringResource(R.string.bill)
            }
            val lockBillCursor = state.billCents == 0L
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = billFieldState.valueFor(
                        text = state.billText,
                        lockCursorToEnd = lockBillCursor,
                        decimalSeparator = decimalSeparator
                    ),
                    onValueChange = { updated ->
                        billFieldState.onValueChange(
                            currentText = state.billText,
                            updated = updated,
                            lockCursorToEnd = lockBillCursor,
                            decimalSeparator = decimalSeparator
                        )?.let(onBillChanged)
                    },
                    label = { Text(billFieldLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        textAlign = TextAlign.End,
                        fontWeight = FontWeight.SemiBold
                    ),
                    trailingIcon = if (state.billCents != 0L) {
                        {
                            SubtleClearIconButton(
                                onClick = {
                                    PlatformFeedback.tap(context)
                                    onBillChanged("")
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

                AnimatedVisibility(
                    visible = isAdvanced,
                    enter = SectionTransitions.enter,
                    exit = SectionTransitions.exit
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        TaxAndChargesCard(
                            charges = state.charges,
                            canAddCharge = state.canAddCharge,
                            includeChargesInTip = state.includeChargesInTip,
                            clearValueLabel = clearValueLabel,
                            currencySymbol = currencySymbol,
                            decimalSeparator = decimalSeparator,
                            onAddCharge = onAddCharge,
                            onRemoveCharge = onRemoveCharge,
                            onChargeLabelChanged = onChargeLabelChanged,
                            onChargeTypeChanged = onChargeTypeChanged,
                            onChargeValueChanged = onChargeValueChanged,
                            onIncludeChargesInTipChanged = onIncludeChargesInTipChanged,
                            onClearTap = { PlatformFeedback.tap(context) },
                            onDone = { focusManager.clearFocus() }
                        )
                    }
                }
            }

            val lockTipCursor = state.tipPercent == 0
            StepperFieldRow(
                label = stringResource(R.string.tip_percent),
                value = tipPercentFieldState.valueFor(
                    text = state.tipPercentText,
                    lockCursorToEnd = lockTipCursor
                ),
                onValueChange = { updated ->
                    tipPercentFieldState.onValueChange(
                        currentText = state.tipPercentText,
                        updated = updated,
                        lockCursorToEnd = lockTipCursor
                    )?.let(onTipPercentChanged)
                },
                onDecrement = onDecrementTip,
                onIncrement = onIncrementTip,
                decrementDescription = stringResource(R.string.decrease_tip),
                incrementDescription = stringResource(R.string.increase_tip),
                onDone = { focusManager.clearFocus() }
            )

            StepperFieldRow(
                label = stringResource(R.string.split),
                value = splitFieldState.valueFor(state.splitText),
                onValueChange = { updated ->
                    splitFieldState.onValueChange(state.splitText, updated)?.let(onSplitChanged)
                },
                onDecrement = onDecrementSplit,
                onIncrement = onIncrementSplit,
                decrementDescription = stringResource(R.string.decrease_split),
                incrementDescription = stringResource(R.string.increase_split),
                onDone = { focusManager.clearFocus() }
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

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

// Retains removed charge rows until their exit animation becomes idle; activeById gates
// callbacks so exiting rows cannot mutate ViewModel state.
private data class AnimatedChargeEntry(
    val charge: ExtraChargeUi,
    val visibility: MutableTransitionState<Boolean>
)

@Composable
private fun TaxAndChargesCard(
    charges: List<ExtraChargeUi>,
    canAddCharge: Boolean,
    includeChargesInTip: Boolean,
    clearValueLabel: String,
    currencySymbol: String,
    decimalSeparator: Char,
    onAddCharge: () -> Unit,
    onRemoveCharge: (Long) -> Unit,
    onChargeLabelChanged: (Long, String) -> Unit,
    onChargeTypeChanged: (Long, ChargeValueType) -> Unit,
    onChargeValueChanged: (Long, String) -> Unit,
    onIncludeChargesInTipChanged: (Boolean) -> Unit,
    onClearTap: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entries = remember {
        mutableStateListOf<AnimatedChargeEntry>().apply {
            charges.forEach { add(AnimatedChargeEntry(it, MutableTransitionState(true))) }
        }
    }
    val activeById = remember(charges) { charges.associateBy { it.id } }

    LaunchedEffect(charges) {
        for (i in entries.indices) {
            val entry = entries[i]
            val active = activeById[entry.charge.id]
            if (active != null) {
                entries[i] = entry.copy(charge = active)
                entry.visibility.targetState = true
            } else {
                entry.visibility.targetState = false
            }
        }
        val existingIds = entries.map { it.charge.id }.toSet()
        for (charge in charges) {
            if (charge.id !in existingIds) {
                entries.add(
                    AnimatedChargeEntry(
                        charge = charge,
                        visibility = MutableTransitionState(false).apply { targetState = true }
                    )
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow {
            entries
                .filter { !it.visibility.targetState && it.visibility.isIdle }
                .map { it.charge.id }
        }.collect { finishedIds ->
            if (finishedIds.isNotEmpty()) {
                val idSet = finishedIds.toSet()
                entries.removeAll {
                    it.charge.id in idSet && !it.visibility.targetState && it.visibility.isIdle
                }
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.tax_and_charges),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedVisibility(
                    visible = canAddCharge,
                    enter = fadeIn(SectionTransitions.alphaSpec),
                    exit = fadeOut(SectionTransitions.alphaSpec)
                ) {
                    TextButton(onClick = onAddCharge) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.add_charge_short))
                    }
                }
            }

            HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)

            AnimatedVisibility(
                visible = charges.isEmpty(),
                enter = SectionTransitions.enter,
                exit = SectionTransitions.exit
            ) {
                Text(
                    text = stringResource(R.string.no_extra_charges),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            entries.forEachIndexed { index, entry ->
                key(entry.charge.id) {
                    val liveCharge = activeById[entry.charge.id] ?: entry.charge
                    val isActive = entry.charge.id in activeById
                    AnimatedVisibility(
                        visibleState = entry.visibility,
                        enter = SectionTransitions.enter,
                        exit = SectionTransitions.exit
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = CalculatorTheme.colors.subtleDivider
                                )
                            }
                            ExtraChargeRow(
                                charge = liveCharge,
                                clearValueLabel = clearValueLabel,
                                currencySymbol = currencySymbol,
                                decimalSeparator = decimalSeparator,
                                onLabelChanged = {
                                    if (isActive) onChargeLabelChanged(liveCharge.id, it)
                                },
                                onTypeChanged = {
                                    if (isActive) onChargeTypeChanged(liveCharge.id, it)
                                },
                                onValueChanged = {
                                    if (isActive) onChargeValueChanged(liveCharge.id, it)
                                },
                                onClearValue = {
                                    if (isActive) {
                                        onClearTap()
                                        onChargeValueChanged(liveCharge.id, "")
                                    }
                                },
                                onRemove = {
                                    if (isActive) onRemoveCharge(liveCharge.id)
                                },
                                onDone = onDone
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = CalculatorTheme.colors.subtleDivider)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = includeChargesInTip,
                        role = Role.Switch,
                        onValueChange = onIncludeChargesInTipChanged
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.include_charges_in_tip),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                Switch(
                    checked = includeChargesInTip,
                    onCheckedChange = null
                )
            }
        }
    }
}

@Composable
private fun ExtraChargeRow(
    charge: ExtraChargeUi,
    clearValueLabel: String,
    currencySymbol: String,
    decimalSeparator: Char,
    onLabelChanged: (String) -> Unit,
    onTypeChanged: (ChargeValueType) -> Unit,
    onValueChanged: (String) -> Unit,
    onClearValue: () -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val removeLabel = stringResource(R.string.a11y_remove_charge)
    val chargeLabelDesc = stringResource(R.string.charge_label)
    val chargeValueDesc = stringResource(R.string.a11y_charge_value, charge.label)
    val amountDesc = stringResource(R.string.a11y_charge_type_amount)
    val percentDesc = stringResource(R.string.a11y_charge_type_percent)
    val isAmount = charge.valueType == ChargeValueType.AMOUNT
    val currentTypeLabel = if (isAmount) amountDesc else percentDesc
    val toggleDesc = stringResource(R.string.a11y_toggle_charge_type, currentTypeLabel)
    val amountFieldState = rememberFormattedNumberFieldState(charge.amountText)
    val showClear = if (isAmount) charge.amountCents != 0L else charge.percentText.isNotEmpty()
    val textColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val labelState = rememberTextFieldState(charge.label)
        val currentLabel by rememberUpdatedState(charge.label)
        val currentOnLabelChanged by rememberUpdatedState(onLabelChanged)
        var labelEditTick by remember { mutableIntStateOf(0) }
        val labelInputTransformation = remember {
            InputTransformation {
                val raw = asCharSequence().toString()
                val cleaned = raw.replace("\u001F", " ").take(32)
                if (cleaned != raw) {
                    replace(0, length, cleaned)
                }
            }
        }
        LaunchedEffect(charge.label, labelEditTick) {
            if (labelState.text.toString() != charge.label) {
                labelState.setTextAndPlaceCursorAtEnd(charge.label)
            }
        }
        LaunchedEffect(labelState) {
            snapshotFlow { labelState.text.toString() }.collect { next ->
                if (next != currentLabel) {
                    currentOnLabelChanged(next)
                    labelEditTick++
                }
            }
        }
        BasicTextField(
            state = labelState,
            inputTransformation = labelInputTransformation,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = textColor,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            decorator = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (labelState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.charge_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = mutedColor
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = chargeLabelDesc }
        )

        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 52.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    onTypeChanged(
                        if (isAmount) ChargeValueType.PERCENT else ChargeValueType.AMOUNT
                    )
                }
                .semantics {
                    role = Role.Button
                    contentDescription = toggleDesc
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currencySymbol,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isAmount) FontWeight.Bold else FontWeight.Normal,
                        color = if (isAmount) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            mutedColor
                        }
                    )
                    Text(
                        text = "%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (!isAmount) FontWeight.Bold else FontWeight.Normal,
                        color = if (!isAmount) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            mutedColor
                        }
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .weight(1.15f)
                .heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = if (showClear) 2.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAmount) {
                    val lockAmountCursor = charge.amountCents == 0L
                    val amountState = rememberTextFieldState(charge.amountText)
                    val currentAmountText by rememberUpdatedState(charge.amountText)
                    val currentOnValueChanged by rememberUpdatedState(onValueChanged)
                    val currentLockAmount by rememberUpdatedState(lockAmountCursor)
                    val currentDecimalSep by rememberUpdatedState(decimalSeparator)
                    var amountEditTick by remember { mutableIntStateOf(0) }
                    LaunchedEffect(charge.amountText, lockAmountCursor, decimalSeparator, amountEditTick) {
                        val target = amountFieldState.valueFor(
                            text = charge.amountText,
                            lockCursorToEnd = lockAmountCursor,
                            decimalSeparator = decimalSeparator
                        )
                        if (amountState.text.toString() != target.text ||
                            amountState.selection != target.selection
                        ) {
                            amountState.edit {
                                if (asCharSequence().toString() != target.text) {
                                    replace(0, length, target.text)
                                }
                                selection = target.selection
                            }
                        }
                    }
                    LaunchedEffect(amountState) {
                        snapshotFlow {
                            amountState.text.toString() to amountState.selection
                        }.collect { (t, sel) ->
                            val newText = amountFieldState.onValueChange(
                                currentText = currentAmountText,
                                updated = TextFieldValue(text = t, selection = sel),
                                lockCursorToEnd = currentLockAmount,
                                decimalSeparator = currentDecimalSep
                            )
                            if (newText != null) {
                                currentOnValueChanged(newText)
                                amountEditTick++
                            } else {
                                val clamped = amountFieldState.valueFor(
                                    text = currentAmountText,
                                    lockCursorToEnd = currentLockAmount,
                                    decimalSeparator = currentDecimalSep
                                ).selection
                                if (amountState.selection != clamped) {
                                    amountState.edit { selection = clamped }
                                }
                            }
                        }
                    }
                    BasicTextField(
                        state = amountState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = textColor,
                            textAlign = TextAlign.End,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        onKeyboardAction = { onDone() },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = chargeValueDesc }
                    )
                } else {
                    val percentState = rememberTextFieldState(charge.percentText)
                    val currentPercentText by rememberUpdatedState(charge.percentText)
                    val currentOnValueChanged by rememberUpdatedState(onValueChanged)
                    var percentEditTick by remember { mutableIntStateOf(0) }
                    LaunchedEffect(charge.percentText, percentEditTick) {
                        if (percentState.text.toString() != charge.percentText) {
                            percentState.setTextAndPlaceCursorAtEnd(charge.percentText)
                        }
                    }
                    LaunchedEffect(percentState) {
                        snapshotFlow { percentState.text.toString() }.collect { next ->
                            if (next != currentPercentText) {
                                currentOnValueChanged(next)
                                percentEditTick++
                            }
                        }
                    }
                    BasicTextField(
                        state = percentState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = textColor,
                            textAlign = TextAlign.End,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        onKeyboardAction = { onDone() },
                        decorator = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                if (percentState.text.isEmpty()) {
                                    Text(
                                        text = "0",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = mutedColor
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = chargeValueDesc }
                    )
                    Text(
                        text = "%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                }
                if (showClear) {
                    SubtleClearIconButton(
                        onClick = onClearValue,
                        contentDescription = clearValueLabel,
                        modifier = Modifier.size(width = 36.dp, height = 48.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = removeLabel,
                tint = mutedColor.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ResultMetricRow(
    label: String,
    value: String,
    highlight: Boolean,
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
                liveRegion = LiveRegionMode.Polite
            }
            .padding(vertical = 2.dp),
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
            style = if (highlight) {
                MaterialTheme.typography.headlineLarge
            } else {
                MaterialTheme.typography.headlineMedium
            },
            fontWeight = FontWeight.Bold,
            color = if (highlight) {
                CalculatorTheme.colors.gainGreen
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun SecondaryMetricRow(
    label: String,
    value: String,
    copyActionLabel: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                onClick = onCopy,
                onClickLabel = copyActionLabel,
                onLongClick = onCopy,
                onLongClickLabel = copyActionLabel
            )
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StepperFieldRow(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    decrementDescription: String,
    incrementDescription: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalIconButton(
                onClick = onDecrement,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = decrementDescription
                )
            }
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = label }
            )
            FilledTonalIconButton(
                onClick = onIncrement,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = incrementDescription
                )
            }
        }
    }
}

@Preview(name = "Tip Calculator Light")
@Composable
private fun TipsScreenLightPreview() {
    CalculatorTheme(darkTheme = false) {
        TipsScreen(
            state = TipsUiState(
                mode = TipMode.ADVANCED,
                billCents = 10_000L,
                billText = "$100.00",
                tipPercent = 15,
                tipPercentText = "15%",
                splitCount = 2,
                splitText = "2",
                charges = listOf(
                    ExtraChargeUi(
                        id = 1L,
                        label = "Tax",
                        valueType = ChargeValueType.PERCENT,
                        percentText = "8.5"
                    ),
                    ExtraChargeUi(
                        id = 2L,
                        label = "Surcharge",
                        valueType = ChargeValueType.AMOUNT,
                        amountCents = 300L,
                        amountText = "$3.00"
                    )
                ),
                chargesTotalText = "$11.50",
                grandTotalText = "$126.50",
                totalPerPersonText = "$63.25",
                tipPerPersonText = "$7.50"
            ),
            onModeChanged = {},
            onBillChanged = {},
            onTipPercentChanged = {},
            onIncrementTip = {},
            onDecrementTip = {},
            onSplitChanged = {},
            onIncrementSplit = {},
            onDecrementSplit = {},
            onAddCharge = {},
            onRemoveCharge = {},
            onChargeLabelChanged = { _, _ -> },
            onChargeTypeChanged = { _, _ -> },
            onChargeValueChanged = { _, _ -> },
            onIncludeChargesInTipChanged = {},
            onReset = {},
            onCopyValue = { _, _ -> }
        )
    }
}
