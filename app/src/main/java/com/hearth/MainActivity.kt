package com.hearth

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import com.hearth.core.common.nowMillis
import com.hearth.data.sync.FirestoreSyncManager
import com.hearth.core.design.theme.HearthTheme
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.SettingsRepository
import com.hearth.domain.repository.ThemeMode
import com.hearth.navigation.HearthNavHost
import com.hearth.worker.ReminderWorker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val inviteCode = MutableStateFlow<String?>(null)

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var householdRepository: HouseholdRepository

    @Inject
    lateinit var syncManager: FirestoreSyncManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleChoreDoneIntent()
        handleInviteIntent(intent)
        reconcileReminderWork()
        syncManager.start()
        enableEdgeToEdge()
        setContent {
            val themeMode by settingsRepository.observeThemeMode()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val dynamicColor by settingsRepository.observeDynamicColor()
                .collectAsStateWithLifecycle(initialValue = false)
            val onboardingCompleted by settingsRepository.observeOnboardingCompleted()
                .collectAsStateWithLifecycle(initialValue = null)
            val households by householdRepository.observeHouseholds()
                .collectAsStateWithLifecycle(initialValue = null)
            val inviteCodeValue by inviteCode.collectAsStateWithLifecycle(initialValue = null)

            HearthTheme(themeMode = themeMode, useDynamicColor = dynamicColor) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    HearthNavHost(
                        onboardingCompleted = onboardingCompleted,
                        hasHousehold = households?.isNotEmpty(),
                        inviteCode = inviteCodeValue,
                        onInviteConsumed = { inviteCode.value = null },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::syncManager.isInitialized) syncManager.syncNow()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleChoreDoneIntent()
        handleInviteIntent(intent)
    }

    private fun handleInviteIntent(intent: Intent) {
        val code = intent.data?.getQueryParameter("code")?.takeIf { it.isNotBlank() } ?: return
        inviteCode.value = code
    }

    private fun handleChoreDoneIntent() {
        val choreId = intent.getStringExtra(EXTRA_CHORE_ID) ?: return
        if (intent.action != ACTION_CHORE_DONE) return
        // Remove the action so rotation/configuration cannot complete it twice.
        intent.removeExtra(EXTRA_CHORE_ID)
        lifecycleScope.launch {
            val chore = householdRepository.choreSnapshot(choreId) ?: return@launch
            val now = nowMillis()
            val due = chore.nextDueAt
            // Ignore a stale notification after Done or Skip has advanced the turn.
            if (due == null || due > now) return@launch
            householdRepository.markChoreDone(
                choreId = chore.id,
                performedByMemberId = chore.assignedMemberId,
                atEpochMillis = now,
            )
        }
    }

    private fun reconcileReminderWork() {
        lifecycleScope.launch {
            val enabled = settingsRepository.observeRemindersEnabled().first()
            val permissionGranted = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (enabled && permissionGranted) {
                ReminderWorker.schedule(this@MainActivity)
            } else {
                // Also removes work enqueued by the pre-Phase-5 auto-scheduler.
                ReminderWorker.cancel(this@MainActivity)
            }
        }
    }

    companion object {
        const val ACTION_CHORE_DONE = "com.hearth.action.CHORE_DONE"
        const val EXTRA_CHORE_ID = "com.hearth.extra.CHORE_ID"
    }
}
