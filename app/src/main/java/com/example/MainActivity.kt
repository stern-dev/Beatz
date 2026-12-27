package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.BeatzApp
import com.example.ui.BeatzViewModel
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BeatzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val container = (application as BeatzApplication).container
        setContent {
            val vm: BeatzViewModel = viewModel(factory = BeatzViewModel.factory(container))
            val state by vm.uiState.collectAsStateWithLifecycle()
            val selectedTheme = AppTheme.fromName(state.preferences.appTheme)
            val view = LocalView.current

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !selectedTheme.isDark
                controller.isAppearanceLightNavigationBars = !selectedTheme.isDark
            }

            BeatzTheme(
                appTheme = selectedTheme,
                amoledBlack = state.preferences.amoledBlackEnabled,
                glassmorphism = state.preferences.glassmorphismEnabled
            ) {
                BeatzApp(viewModel = vm)
            }
        }
    }
}
