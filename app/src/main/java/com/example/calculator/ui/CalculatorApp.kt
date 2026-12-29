package com.example.calculator.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calculator.R
import com.example.calculator.di.AppContainer
import com.example.calculator.ui.basic.BasicRoute
import com.example.calculator.ui.basic.BasicViewModel
import com.example.calculator.ui.bitwise.BitwiseRoute
import com.example.calculator.ui.bitwise.BitwiseViewModel
import com.example.calculator.ui.convert.ConvertRoute
import com.example.calculator.ui.convert.ConvertViewModel
import com.example.calculator.ui.stocks.StocksRoute
import com.example.calculator.ui.stocks.StocksViewModel
import com.example.calculator.ui.tips.TipsRoute
import com.example.calculator.ui.tips.TipsViewModel

enum class CalculatorTab(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    BASIC(R.string.basic, R.drawable.calculator),
    TIP(R.string.tip, R.drawable.tips),
    STOCKS(R.string.stocks, R.drawable.stocks),
    BITWISE(R.string.bitwise, R.drawable.binary),
    CONVERT(R.string.convert, R.drawable.measurement)
}

/**
 * Top-level app shell with 5 bottom-navigation destinations. Lazy-mounts each tab on first visit
 * and sends system back presses from other tabs back to [CalculatorTab.BASIC] before exiting.
 */
@Composable
fun CalculatorApp(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var selectedTab by rememberSaveable { mutableStateOf(CalculatorTab.BASIC) }
    var visitedTabs by remember { mutableStateOf(setOf(selectedTab)) }
    val activeTabs = visitedTabs + selectedTab

    fun selectTab(tab: CalculatorTab) {
        if (selectedTab != tab) {
            focusManager.clearFocus(force = true)
            selectedTab = tab
            visitedTabs = visitedTabs + tab
        }
    }

    BackHandler(enabled = selectedTab != CalculatorTab.BASIC) {
        selectTab(CalculatorTab.BASIC)
    }

    val basicViewModel: BasicViewModel = viewModel {
        BasicViewModel(
            historyRepository = container.historyRepository,
            savedStateHandle = createSavedStateHandle()
        )
    }
    val tipsViewModel: TipsViewModel = viewModel {
        TipsViewModel(savedStateHandle = createSavedStateHandle())
    }
    val stocksViewModel: StocksViewModel = viewModel {
        StocksViewModel(savedStateHandle = createSavedStateHandle())
    }
    val bitwiseViewModel: BitwiseViewModel = viewModel {
        BitwiseViewModel(savedStateHandle = createSavedStateHandle())
    }
    val convertViewModel: ConvertViewModel = viewModel {
        ConvertViewModel(
            currencyRatesRepository = container.currencyRatesRepository,
            savedStateHandle = createSavedStateHandle()
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                CalculatorTab.entries.forEach { tab ->
                    val label = stringResource(tab.labelRes)
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectTab(tab) },
                        icon = {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = label,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = { Text(text = label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            // Keep visited tabs composed while skipping measure/layout/draw when hidden
            // so repeat tab switches stay near-instant without losing scroll state.
            CalculatorTab.entries.forEach { tab ->
                if (tab in activeTabs) {
                    key(tab) {
                        val isSelected = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .layout { measurable, constraints ->
                                    if (!isSelected) {
                                        layout(0, 0) {}
                                    } else {
                                        val placeable = measurable.measure(constraints)
                                        layout(placeable.width, placeable.height) {
                                            placeable.place(0, 0)
                                        }
                                    }
                                }
                        ) {
                            when (tab) {
                                CalculatorTab.BASIC -> BasicRoute(viewModel = basicViewModel)
                                CalculatorTab.TIP -> TipsRoute(viewModel = tipsViewModel)
                                CalculatorTab.STOCKS -> StocksRoute(viewModel = stocksViewModel)
                                CalculatorTab.BITWISE -> BitwiseRoute(viewModel = bitwiseViewModel)
                                CalculatorTab.CONVERT -> ConvertRoute(viewModel = convertViewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}
