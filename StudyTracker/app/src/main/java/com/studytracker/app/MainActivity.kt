package com.studytracker.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.studytracker.app.domain.model.UserPreferences
import com.studytracker.app.ui.navigation.StudyTrackerNavRoot
import com.studytracker.app.ui.theme.AmoledBackground
import com.studytracker.app.ui.theme.StudyTrackerTheme

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as StudyTrackerApp

        setContent {
            val prefsState by app.container.preferences.preferencesFlow.collectAsState(initial = null)
            val prefs = prefsState

            if (prefs == null) {
                // Brief dark AMOLED placeholder prevents white flash while DataStore loads (~10ms)
                Box(modifier = Modifier.fillMaxSize().background(AmoledBackground))
            } else {
                StudyTrackerTheme(themeMode = prefs.themeMode) {
                    StudyTrackerNavRoot(
                        container = app.container,
                        showOnboarding = !prefs.onboardingCompleted
                    )
                }
            }
        }
    }
}
