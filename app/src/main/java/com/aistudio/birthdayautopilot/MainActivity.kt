package com.aistudio.birthdayautopilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.birthdayautopilot.data.PreferencesStore
import com.aistudio.birthdayautopilot.data.configureAppCheck
import com.aistudio.birthdayautopilot.ui.navigation.BirthdayAutopilotApp
import com.aistudio.birthdayautopilot.ui.theme.BirthdayAutopilotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent BEFORE setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val prefs = remember { PreferencesStore(applicationContext) }
            val followSystem by prefs.followSystemTheme.collectAsStateWithLifecycle(initialValue = true)
            val useDark by prefs.useDarkTheme.collectAsStateWithLifecycle(initialValue = false)
            val darkTheme = if (followSystem) isSystemInDarkTheme() else useDark

            BirthdayAutopilotTheme(darkTheme = darkTheme) {
                BirthdayAutopilotApp(preferencesStore = prefs)
            }
        }
    }
}
