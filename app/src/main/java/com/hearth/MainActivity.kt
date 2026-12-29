package com.hearth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import com.hearth.domain.repository.ThemeMode
import com.hearth.navigation.HearthNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var householdRepository: HouseholdRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by settingsRepository.observeThemeMode()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val onboardingCompleted by settingsRepository.observeOnboardingCompleted()
                .collectAsStateWithLifecycle(initialValue = null)
            val households by householdRepository.observeHouseholds()
                .collectAsStateWithLifecycle(initialValue = null)

            HearthTheme(themeMode = themeMode) {
                HearthNavHost(
                    onboardingCompleted = onboardingCompleted,
                    hasHousehold = households?.isNotEmpty(),
                )
            }
        }
    }
}
