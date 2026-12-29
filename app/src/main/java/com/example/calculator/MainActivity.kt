package com.example.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.calculator.ui.CalculatorApp
import com.example.calculator.ui.theme.CalculatorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        // Disable the system scrim so the bottom navigation bar stays transparent edge-to-edge.
        window.isNavigationBarContrastEnforced = false

        val container = (application as CalculatorApplication).container
        setContent {
            CalculatorTheme {
                CalculatorApp(container = container)
            }
        }
    }
}
