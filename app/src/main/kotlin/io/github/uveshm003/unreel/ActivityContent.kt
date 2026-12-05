package io.github.uveshm003.unreel

import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.uveshm003.unreel.core.designsystem.theme.UnreelTheme
import io.github.uveshm003.unreel.feature.settings.SettingsUiState
import io.github.uveshm003.unreel.feature.settings.SettingsViewModel

internal fun AppCompatActivity.setUnreelContent(
    settings: SettingsViewModel,
    content: @Composable (SettingsUiState) -> Unit,
) {
    enableEdgeToEdge()
    setContent {
        val state by settings.uiState.collectAsStateWithLifecycle()
        val dark = state.appearance.theme.isDark(isSystemInDarkTheme())
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        UnreelTheme(darkTheme = dark, dynamicColor = state.appearance.dynamicColor) { content(state) }
    }
}
