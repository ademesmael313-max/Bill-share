package com.hearth.data.repository

import com.hearth.core.common.Result
import com.hearth.data.firebase.FirebaseServices
import com.hearth.data.firebase.await
import com.hearth.data.sync.FirestoreSyncManager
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
    private val syncManager: FirestoreSyncManager,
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
        val wasPaused = syncManager.pauseForAccountOperation()
        try {
            functions.getHttpsCallable("leaveHousehold")
                .call(mapOf("householdId" to householdId)).await()
        } catch (error: Throwable) {
            if (!wasPaused) syncManager.resumeAfterAccountOperation()
            throw error
        }
        var purgeSucceeded = false
        try {
            outbox.purgeHousehold(householdId)
            purgeSucceeded = true
            if (settingsRepository.observeActiveHouseholdId().first() == householdId) {
                settingsRepository.setActiveHouseholdId(null)
            }
        } finally {
            // A Room transaction rolls back on failure. Do not resume transport
            // unless the purged tombstones actually exist; otherwise a late
            // upload/apply could restore the departed household's local data.
            if (purgeSucceeded) syncManager.resumeAfterAccountOperation()
        }
    }

    override suspend fun deleteAccount(): Result<Unit> = runCatching {
        val functions = services.functions ?: error("Firebase is not configured")
        val auth = services.auth ?: error("Sign in required")
        val uid = auth.currentUser?.uid ?: error("Sign in required")
        val wasPaused = syncManager.pauseForAccountOperation()
        try {
            functions.getHttpsCallable("deleteAccount").call(emptyMap<String, Any>()).await()
        } catch (error: Throwable) {
            // A failed remote request must not destroy the local retry queue.
            // Do not reopen a session paused by an earlier cleanup failure.
            if (!wasPaused) syncManager.resumeAfterAccountOperation()
            throw error
        }
        // Only after remote confirmation do we discard queued writes. Keep the
        // transport paused through sign-out so an old in-flight session cannot
        // upload or apply another snapshot during cleanup.
        var discardSucceeded = false
        var signOutSucceeded = false
        var localCleanupSucceeded = false
        try {
            outbox.discardAccountPending(uid)
            discardSucceeded = true
        } finally {
            try {
                auth.signOut()
                signOutSucceeded = true
            } finally {
                try {
                    outbox.deleteAccountLocalData(uid)
                    localCleanupSucceeded = true
                } finally {
                    // If any cleanup step fails, leave transport paused. A later
                    // sign-in must not resume a partially cleaned account queue.
                    if (discardSucceeded && signOutSucceeded && localCleanupSucceeded) {
                        syncManager.finishAccountOperation()
                    }
                    settingsRepository.setActiveHouseholdId(null)
                }
            }
        }
    }

    private suspend fun <T> runCatching(block: suspend () -> T): Result<T> = try {
        Result.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.Failure(error.message ?: "Account request failed", error)
    }
}
