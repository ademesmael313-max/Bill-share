package com.hearth

import android.app.Application
import com.hearth.core.common.nowMillis
import com.hearth.domain.repository.HouseholdRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

@HiltAndroidApp
class HearthApp : Application() {

    @Inject
    lateinit var householdRepository: HouseholdRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Generation is idempotent. Run for every local household so the
        // active Home/Balances screens receive fresh Room emissions at startup.
        applicationScope.launch {
            householdRepository.observeHouseholds().first().forEach { household ->
                householdRepository.syncRecurringBills(
                    household.id,
                    nowMillis(),
                    ZoneId.systemDefault(),
                )
            }
        }
        // Reminder work is opt-in and is scheduled from Settings only.
    }
}
