package com.scorebar.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.scorebar.pro.ui.MainScreen
import com.scorebar.pro.ui.theme.ScoreBarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ScoreBarApplication
        setContent {
            ScoreBarTheme {
                MainScreen(settingsRepository = app.settingsRepository)
            }
        }
    }
}
