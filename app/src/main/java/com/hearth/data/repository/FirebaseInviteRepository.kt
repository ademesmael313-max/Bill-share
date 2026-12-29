package com.hearth.data.repository

import com.hearth.core.common.Result
import com.hearth.data.firebase.FirebaseServices
import com.hearth.data.firebase.await
import com.hearth.domain.model.Invite
import com.hearth.domain.model.InviteRedemptionResult
import com.hearth.domain.repository.HouseholdRepository
import com.hearth.domain.repository.InviteRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseInviteRepository @Inject constructor(
    private val services: FirebaseServices,
    private val householdRepository: HouseholdRepository,
) : InviteRepository {

    override suspend fun createInvite(householdId: String): Result<Invite> = runCatching {
        val functions = services.functions ?: error("Firebase is not configured")
        val result = functions.httpsCallable("createInvite")
            .call(mapOf("householdId" to householdId)).await()
        val data = result.data as? Map<*, *> ?: error("Invalid invite response")
        Invite(
            householdId = data["householdId"] as? String ?: householdId,
            code = data["code"] as? String ?: error("Invite code is missing"),
            link = data["link"] as? String ?: error("Invite link is missing"),
            expiresAt = (data["expiresAt"] as? Number)?.toLong()
                ?: error("Invite expiry is missing"),
        )
    }

    override suspend fun redeemInvite(code: String): Result<InviteRedemptionResult> = runCatching {
        val functions = services.functions ?: error("Firebase is not configured")
        val result = functions.httpsCallable("redeemInvite")
            .call(mapOf("code" to code.trim().uppercase())).await()
        val data = result.data as? Map<*, *> ?: error("Invalid invite response")
        val redemption = InviteRedemptionResult(
            householdId = data["householdId"] as? String ?: error("Household is missing"),
            memberId = data["memberId"] as? String ?: error("Member is missing"),
            householdName = data["householdName"] as? String,
        )
        val uid = services.auth?.currentUser?.uid
        if (uid != null) {
            // The Function has already claimed the remote placeholder. This also
            // updates an already-downloaded local copy immediately.
            householdRepository.linkMemberToAccount(redemption.memberId, uid)
        }
        redemption
    }

    private suspend fun <T> runCatching(block: suspend () -> T): Result<T> = try {
        Result.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.Failure(error.message ?: "Invite request failed", error)
    }
}
