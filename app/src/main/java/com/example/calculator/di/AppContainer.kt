package com.example.calculator.di

import android.content.Context
import android.util.Log
import com.example.calculator.data.CurrencyRatesRepository
import com.example.calculator.data.EcbCurrencyRatesRepository
import com.example.calculator.data.FileHistoryRepository
import com.example.calculator.data.HistoryRepository
import com.example.calculator.data.OkHttpEcbRatesFetcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Manual DI container holding application-scoped repositories and startup warm-up tasks.
 */
class AppContainer(appContext: Context) {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val historyRepository: HistoryRepository = FileHistoryRepository(
        historyFile = File(appContext.filesDir, "history.txt"),
        onIoError = { msg, e -> Log.w(TAG, msg, e) }
    )

    val currencyRatesRepository: CurrencyRatesRepository = EcbCurrencyRatesRepository(
        cacheFile = File(appContext.filesDir, "rates.txt"),
        fetcher = OkHttpEcbRatesFetcher(),
        onCacheError = { msg, e -> Log.w(TAG, msg, e) },
        onFetchError = { msg, e -> Log.w(TAG, msg, e) }
    )

    fun warmUp() {
        applicationScope.launch {
            historyRepository.load()
        }
        applicationScope.launch {
            currencyRatesRepository.loadCachedAndRefresh()
        }
    }

    private companion object {
        const val TAG = "AppContainer"
    }
}
