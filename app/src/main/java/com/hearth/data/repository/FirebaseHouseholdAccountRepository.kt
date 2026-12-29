package com.hearth.data.repository

import com.hearth.core.common.Result
import com.hearth.data.firebase.FirebaseServices
import com.hearth.data.firebase.await
import com.hearth.data.sync.SyncOutbox
import com.hearth.domain.model.ActivityEvent
import com.hearth.domain.repository.HouseholdAccountRepository
import com.hearth.domain.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseHouseholdAccountRepository @Inject constructor(
    private val services: FirebaseServices,
    private val database: com.hearth.core.database.HearthDatabase,
    private val outbox: SyncOutbox,
    private val settingsRepository: SettingsRepository,
) : HouseholdAccountRepository {

    override fun observeActivity(householdId: String): Flow<List<ActivityEvent>> =
        database.activityEventDao().observeByHousehold(householdId).map { entities ->
            entities.map { entity ->
                ActivityEvent(
                    id = entity.id,
                    householdId = entity.householdId,
                    actorUid = entity.actorUid,
                    actorMemberId = entity.actorMemberId,
                    action = entity.action,
                    entityType = entity.entityType,
                    entityId = entity.entityId,
                    summary = entity.summary,
                    createdAt = entity.createdAt,
                    serverTimestamp = entity.serverTimestamp,
                )
            }
        }

    override suspend fun leaveHousehold(householdId: String): Result<Unit> = runCatching {
        val functions = services.functions ?: error("Firebase is not configured")
        functions.httpsCallable("leaveHousehold")
            .call(mapOf("householdId" to householdId)).await()
        outbox.purgeHousehold(householdId)
        if (settingsRepository.observeActiveHouseholdId().first() == householdId) {
            settingsRepository.setActiveHouseholdId(null)
        }
    }

    override suspend fun deleteAccount(): Result<Unit> = runCatching {
        val functions = services.functions ?: error("Firebase is not configured")
        val uid = services.auth?.currentUser?.uid ?: error("Sign in required")
        functions.httpsCallable("deleteAccount").call(emptyMap<String, Any>()).await()
        // Stop this session before cleaning its local account-scoped identity.
        // Shared household records and other members' history are not purged.
        services.auth?.signOut()
        outbox.deleteAccountLocalData(uid)
        settingsRepository.setActiveHouseholdId(null)
    }

    private suspend fun <T> runCatching(block: suspend () -> T): Result<T> = try {
        Result.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.Failure(error.message ?: "Account request failed", error)
    }
}
