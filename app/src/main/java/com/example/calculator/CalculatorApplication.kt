package com.example.calculator

import android.app.Application
import com.example.calculator.di.AppContainer

/**
 * Application entry point that initializes [AppContainer] and starts background data loading.
 */
class CalculatorApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
        container.warmUp()
    }
}
