package com.example.calculator.ui

import androidx.lifecycle.SavedStateHandle
import com.example.calculator.domain.stocks.StockDomainCalculator.Direction
import com.example.calculator.domain.tips.TipDomainCalculator.ChargeValueType
import com.example.calculator.ui.stocks.StocksViewModel
import com.example.calculator.ui.tips.TipMode
import com.example.calculator.ui.tips.TipsViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class TipsAndStocksViewModelTest {

    @Test
    fun tipsViewModel_calculatesSteppersSplitGuardAndRestoresState() {
        val handle = SavedStateHandle()
        val vm = TipsViewModel(handle) { Locale.US }

        vm.onBillChanged("10000")
        assertEquals("$100.00", vm.uiState.value.billText)
        assertEquals("$115.00", vm.uiState.value.totalPerPersonText)
        assertEquals("$15.00", vm.uiState.value.tipPerPersonText)

        // Regression test: entering "100" for split must never crash or yield 0
        vm.onSplitChanged("100")
        assertEquals(1, vm.uiState.value.splitCount)

        vm.onIncrementSplit()
        assertEquals(2, vm.uiState.value.splitCount)
        assertEquals("$57.50", vm.uiState.value.totalPerPersonText)

        // State restoration via SavedStateHandle
        val restored = TipsViewModel(handle) { Locale.US }
        assertEquals("$57.50", restored.uiState.value.totalPerPersonText)

        vm.onReset()
        assertEquals("$0.00", vm.uiState.value.totalPerPersonText)
        assertEquals("$0.00", vm.uiState.value.tipPerPersonText)
    }

    @Test
    fun tipsViewModel_advancedModeDynamicChargesToggleAndStateRestoration() {
        val handle = SavedStateHandle()
        val vm = TipsViewModel(handle) { Locale.US }

        vm.onModeChanged(TipMode.ADVANCED)
        vm.onBillChanged("10000") // $100.00 subtotal
        assertEquals(1, vm.uiState.value.charges.size)
        val taxId = vm.uiState.value.charges.first().id

        // Change default Tax to 10%
        vm.onChargeTypeChanged(taxId, ChargeValueType.PERCENT)
        vm.onChargeValueChanged(taxId, "10")
        // Add $5.00 surcharge
        vm.onAddCharge("Surcharge")
        val surchargeId = vm.uiState.value.charges.last().id
        vm.onChargeValueChanged(surchargeId, "500")

        // Pre-tax tip (default): 15% of $100 = $15, charges = $15, grand total = $130
        assertEquals("$15.00", vm.uiState.value.chargesTotalText)
        assertEquals("$15.00", vm.uiState.value.tipPerPersonText)
        assertEquals("$130.00", vm.uiState.value.totalPerPersonText)

        // Include charges in tip: 15% of $115 = $17.25, grand total = $132.25
        vm.onIncludeChargesInTipChanged(true)
        assertEquals("$17.25", vm.uiState.value.tipPerPersonText)
        assertEquals("$132.25", vm.uiState.value.totalPerPersonText)

        // SavedStateHandle restores advanced mode state
        val restored = TipsViewModel(handle) { Locale.US }
        assertEquals(TipMode.ADVANCED, restored.uiState.value.mode)
        assertEquals(2, restored.uiState.value.charges.size)
        assertEquals("$132.25", restored.uiState.value.totalPerPersonText)

        // Remove surcharge and verify recalculation
        vm.onRemoveCharge(surchargeId)
        assertEquals(1, vm.uiState.value.charges.size)
        assertEquals("$10.00", vm.uiState.value.chargesTotalText)

        vm.onReset()
        assertEquals("$0.00", vm.uiState.value.totalPerPersonText)
        assertEquals(1, vm.uiState.value.charges.size)
    }

    @Test
    fun stocksViewModel_calculatesGainLossAndResets() {
        val handle = SavedStateHandle()
        val vm = StocksViewModel(handle) { Locale.US }

        vm.onOriginalPriceChanged("5000")
        vm.onNewPriceChanged("7500")
        assertEquals("$25.00", vm.uiState.value.changeText)
        assertEquals("50%", vm.uiState.value.percentChangeText)
        assertEquals(Direction.GAIN, vm.uiState.value.direction)

        vm.onNewPriceChanged("2500")
        assertEquals("$25.00", vm.uiState.value.changeText)
        assertEquals("50%", vm.uiState.value.percentChangeText)
        assertEquals(Direction.LOSS, vm.uiState.value.direction)

        vm.onReset()
        assertEquals("$0.00", vm.uiState.value.changeText)
        assertEquals("$0.00", vm.uiState.value.perShareChangeText)
        assertEquals("0%", vm.uiState.value.percentChangeText)
        assertEquals(Direction.NEUTRAL, vm.uiState.value.direction)

        vm.onQuantityChanged("16")
        vm.onOriginalPriceChanged("5825")
        vm.onNewPriceChanged("6412")
        assertEquals("$93.92", vm.uiState.value.changeText)
        assertEquals("$5.87", vm.uiState.value.perShareChangeText)
        assertEquals("10.08%", vm.uiState.value.percentChangeText)
        assertEquals(Direction.GAIN, vm.uiState.value.direction)
    }
}
