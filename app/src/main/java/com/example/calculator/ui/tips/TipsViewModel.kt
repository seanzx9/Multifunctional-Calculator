package com.example.calculator.ui.tips

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.calculator.domain.common.CurrencyInputParser
import com.example.calculator.domain.tips.TipDomainCalculator
import com.example.calculator.domain.tips.TipDomainCalculator.ChargeValueType
import com.example.calculator.domain.tips.TipDomainCalculator.ExtraChargeInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal
import java.util.Locale

enum class TipMode {
    SIMPLE,
    ADVANCED
}

@Immutable
data class ExtraChargeUi(
    val id: Long,
    val label: String,
    val valueType: ChargeValueType,
    val amountCents: Long = 0L,
    val amountText: String = "$0.00",
    val percentText: String = ""
)

@Immutable
data class TipsUiState(
    val mode: TipMode = TipMode.SIMPLE,
    val billCents: Long = 0L,
    val billText: String = "$0.00",
    val tipPercent: Int = DEFAULT_TIP_PERCENT,
    val tipPercentText: String = "$DEFAULT_TIP_PERCENT%",
    val splitCount: Int = DEFAULT_SPLIT,
    val splitText: String = DEFAULT_SPLIT.toString(),
    val charges: List<ExtraChargeUi> = emptyList(),
    val includeChargesInTip: Boolean = false,
    val totalPerPersonText: String = "$0.00",
    val tipPerPersonText: String = "$0.00",
    val chargesTotalText: String = "$0.00",
    val grandTotalText: String = "$0.00",
    val canAddCharge: Boolean = true
) {
    companion object {
        const val DEFAULT_TIP_PERCENT = 15
        const val DEFAULT_SPLIT = 1
    }
}

/**
 * State holder for Simple and Advanced tip calculation. Persists state in [SavedStateHandle],
 * encoding extra charges with [FIELD_SEP] (`\u001F`) so labels are stripped of that separator
 * and capped at [MAX_LABEL_LENGTH] characters.
 */
class TipsViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) : ViewModel() {

    private var nextChargeId: Long = savedStateHandle.get<Long>(KEY_NEXT_CHARGE_ID) ?: 2L

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<TipsUiState> = _uiState.asStateFlow()

    fun onModeChanged(mode: TipMode) {
        if (_uiState.value.mode == mode) return
        update(mode = mode)
    }

    fun onBillChanged(rawInput: String) {
        val cents = CurrencyInputParser.parseCents(rawInput)
        update(billCents = cents)
    }

    fun onTipPercentChanged(rawInput: String) {
        val sanitized = TipDomainCalculator.sanitizeTipPercent(rawInput)
        update(tipPercent = sanitized)
    }

    fun onIncrementTip() {
        val next = (_uiState.value.tipPercent + 1).coerceAtMost(TipDomainCalculator.MAX_TIP_PERCENT)
        update(tipPercent = next)
    }

    fun onDecrementTip() {
        val next = (_uiState.value.tipPercent - 1).coerceAtLeast(TipDomainCalculator.MIN_TIP_PERCENT)
        update(tipPercent = next)
    }

    fun onSplitChanged(rawInput: String) {
        val sanitized = TipDomainCalculator.sanitizeSplitCount(rawInput)
        update(splitCount = sanitized)
    }

    fun onIncrementSplit() {
        val next = (_uiState.value.splitCount + 1).coerceAtMost(TipDomainCalculator.MAX_SPLIT)
        update(splitCount = next)
    }

    fun onDecrementSplit() {
        val next = (_uiState.value.splitCount - 1).coerceAtLeast(TipDomainCalculator.MIN_SPLIT)
        update(splitCount = next)
    }

    fun onAddCharge(defaultLabel: String = DEFAULT_NEW_CHARGE_LABEL) {
        val currentCharges = _uiState.value.charges
        if (currentCharges.size >= TipDomainCalculator.MAX_EXTRA_CHARGES) return
        val newCharge = ExtraChargeUi(
            id = nextChargeId++,
            label = defaultLabel,
            valueType = ChargeValueType.AMOUNT,
            amountCents = 0L,
            amountText = CurrencyInputParser.formatCents(0L, localeProvider()),
            percentText = ""
        )
        savedStateHandle[KEY_NEXT_CHARGE_ID] = nextChargeId
        update(charges = currentCharges + newCharge)
    }

    fun onRemoveCharge(id: Long) {
        val updated = _uiState.value.charges.filterNot { it.id == id }
        update(charges = updated)
    }

    fun onChargeLabelChanged(id: Long, label: String) {
        val cleaned = label.replace(FIELD_SEP, " ").take(MAX_LABEL_LENGTH)
        val updated = _uiState.value.charges.map { charge ->
            if (charge.id == id) charge.copy(label = cleaned) else charge
        }
        update(charges = updated)
    }

    fun onChargeTypeChanged(id: Long, valueType: ChargeValueType) {
        val updated = _uiState.value.charges.map { charge ->
            if (charge.id == id) charge.copy(valueType = valueType) else charge
        }
        update(charges = updated)
    }

    fun onChargeValueChanged(id: Long, rawInput: String) {
        val updated = _uiState.value.charges.map { charge ->
            if (charge.id != id) {
                charge
            } else {
                when (charge.valueType) {
                    ChargeValueType.AMOUNT -> {
                        val cents = CurrencyInputParser.parseCents(rawInput)
                        charge.copy(amountCents = cents)
                    }
                    ChargeValueType.PERCENT -> {
                        val sanitized = TipDomainCalculator.sanitizeChargePercent(rawInput)
                        charge.copy(percentText = sanitized)
                    }
                }
            }
        }
        update(charges = updated)
    }

    fun onIncludeChargesInTipChanged(include: Boolean) {
        update(includeChargesInTip = include)
    }

    fun onReset(defaultTaxLabel: String = DEFAULT_TAX_LABEL) {
        nextChargeId = 2L
        savedStateHandle[KEY_NEXT_CHARGE_ID] = nextChargeId
        val defaultCharges = listOf(defaultTaxCharge(defaultTaxLabel))
        update(
            billCents = 0L,
            tipPercent = TipsUiState.DEFAULT_TIP_PERCENT,
            splitCount = TipsUiState.DEFAULT_SPLIT,
            charges = defaultCharges,
            includeChargesInTip = false
        )
    }

    private fun loadInitialState(): TipsUiState {
        val modeName = savedStateHandle.get<String>(KEY_MODE)
        val mode = TipMode.entries.firstOrNull { it.name == modeName } ?: TipMode.SIMPLE
        val billCents = savedStateHandle.get<Long>(KEY_BILL_CENTS) ?: 0L
        val tipPercent = savedStateHandle.get<Int>(KEY_TIP_PERCENT) ?: TipsUiState.DEFAULT_TIP_PERCENT
        val splitCount = savedStateHandle.get<Int>(KEY_SPLIT_COUNT) ?: TipsUiState.DEFAULT_SPLIT
        val includeCharges = savedStateHandle.get<Boolean>(KEY_INCLUDE_CHARGES) ?: false
        val encodedCharges = savedStateHandle.get<ArrayList<String>>(KEY_CHARGES)
        val charges = if (encodedCharges == null) {
            listOf(defaultTaxCharge(DEFAULT_TAX_LABEL))
        } else {
            decodeCharges(encodedCharges)
        }
        return buildState(mode, billCents, tipPercent, splitCount, charges, includeCharges)
    }

    private fun update(
        mode: TipMode = _uiState.value.mode,
        billCents: Long = _uiState.value.billCents,
        tipPercent: Int = _uiState.value.tipPercent,
        splitCount: Int = _uiState.value.splitCount,
        charges: List<ExtraChargeUi> = _uiState.value.charges,
        includeChargesInTip: Boolean = _uiState.value.includeChargesInTip
    ) {
        savedStateHandle[KEY_MODE] = mode.name
        savedStateHandle[KEY_BILL_CENTS] = billCents
        savedStateHandle[KEY_TIP_PERCENT] = tipPercent
        savedStateHandle[KEY_SPLIT_COUNT] = splitCount
        savedStateHandle[KEY_INCLUDE_CHARGES] = includeChargesInTip
        savedStateHandle[KEY_CHARGES] = encodeCharges(charges)
        _uiState.value = buildState(
            mode = mode,
            billCents = billCents,
            tipPercent = tipPercent,
            splitCount = splitCount,
            charges = charges,
            includeChargesInTip = includeChargesInTip
        )
    }

    private fun buildState(
        mode: TipMode,
        billCents: Long,
        tipPercent: Int,
        splitCount: Int,
        charges: List<ExtraChargeUi>,
        includeChargesInTip: Boolean
    ): TipsUiState {
        val locale = localeProvider()
        val safeSplit = splitCount.coerceIn(TipDomainCalculator.MIN_SPLIT, TipDomainCalculator.MAX_SPLIT)
        val safeTip = tipPercent.coerceIn(TipDomainCalculator.MIN_TIP_PERCENT, TipDomainCalculator.MAX_TIP_PERCENT)
        val billAmount = CurrencyInputParser.centsToBigDecimal(billCents)
        val formattedCharges = charges.map { charge ->
            charge.copy(amountText = CurrencyInputParser.formatCents(charge.amountCents, locale))
        }

        val totalPerPersonText: String
        val tipPerPersonText: String
        val chargesTotalText: String
        val grandTotalText: String

        if (mode == TipMode.ADVANCED) {
            val inputs = formattedCharges.map { charge ->
                ExtraChargeInput(
                    valueType = charge.valueType,
                    amount = CurrencyInputParser.centsToBigDecimal(charge.amountCents),
                    percent = TipDomainCalculator.parseChargePercent(charge.percentText)
                )
            }
            val result = TipDomainCalculator.calculateAdvanced(
                subtotal = billAmount,
                charges = inputs,
                tipPercent = BigDecimal.valueOf(safeTip.toLong()),
                splitCount = safeSplit,
                includeChargesInTip = includeChargesInTip
            )
            totalPerPersonText = result.formatTotalPerPerson(locale)
            tipPerPersonText = result.formatTipPerPerson(locale)
            chargesTotalText = result.formatChargesTotal(locale)
            grandTotalText = result.formatGrandTotal(locale)
        } else {
            val result = TipDomainCalculator.calculate(
                bill = billAmount,
                tipPercent = BigDecimal.valueOf(safeTip.toLong()),
                splitCount = safeSplit
            )
            totalPerPersonText = result.formatTotal(locale)
            tipPerPersonText = result.formatTip(locale)
            chargesTotalText = CurrencyInputParser.formatCents(0L, locale)
            grandTotalText = totalPerPersonText
        }

        return TipsUiState(
            mode = mode,
            billCents = billCents,
            billText = CurrencyInputParser.formatCents(billCents, locale),
            tipPercent = safeTip,
            tipPercentText = "$safeTip%",
            splitCount = safeSplit,
            splitText = safeSplit.toString(),
            charges = formattedCharges,
            includeChargesInTip = includeChargesInTip,
            totalPerPersonText = totalPerPersonText,
            tipPerPersonText = tipPerPersonText,
            chargesTotalText = chargesTotalText,
            grandTotalText = grandTotalText,
            canAddCharge = formattedCharges.size < TipDomainCalculator.MAX_EXTRA_CHARGES
        )
    }

    private fun defaultTaxCharge(label: String): ExtraChargeUi = ExtraChargeUi(
        id = 1L,
        label = label,
        valueType = ChargeValueType.AMOUNT,
        amountCents = 0L,
        amountText = CurrencyInputParser.formatCents(0L, localeProvider()),
        percentText = ""
    )

    private fun encodeCharges(charges: List<ExtraChargeUi>): ArrayList<String> {
        val list = ArrayList<String>(charges.size)
        for (charge in charges) {
            list.add(
                listOf(
                    charge.id.toString(),
                    charge.valueType.name,
                    charge.amountCents.toString(),
                    charge.percentText,
                    charge.label
                ).joinToString(FIELD_SEP)
            )
        }
        return list
    }

    private fun decodeCharges(encoded: List<String>): List<ExtraChargeUi> {
        return encoded.mapNotNull { raw ->
            val parts = raw.split(FIELD_SEP, limit = 5)
            if (parts.size < 5) return@mapNotNull null
            val id = parts[0].toLongOrNull() ?: return@mapNotNull null
            val valueType = ChargeValueType.entries.firstOrNull { it.name == parts[1] }
                ?: ChargeValueType.AMOUNT
            val cents = parts[2].toLongOrNull() ?: 0L
            ExtraChargeUi(
                id = id,
                label = parts[4],
                valueType = valueType,
                amountCents = cents,
                percentText = parts[3]
            )
        }
    }

    private companion object {
        const val KEY_MODE = "tips_mode"
        const val KEY_BILL_CENTS = "tips_bill_cents"
        const val KEY_TIP_PERCENT = "tips_percent"
        const val KEY_SPLIT_COUNT = "tips_split"
        const val KEY_INCLUDE_CHARGES = "tips_include_charges"
        const val KEY_CHARGES = "tips_charges"
        const val KEY_NEXT_CHARGE_ID = "tips_next_charge_id"
        // Separator used to serialize charge rows into a SavedStateHandle String list.
        const val FIELD_SEP = "\u001F"
        const val MAX_LABEL_LENGTH = 32
        const val DEFAULT_TAX_LABEL = "Tax"
        const val DEFAULT_NEW_CHARGE_LABEL = "Fee"
    }
}
