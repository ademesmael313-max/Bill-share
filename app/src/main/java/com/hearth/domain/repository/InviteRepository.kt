package com.hearth.domain.repository

import com.hearth.core.common.Result
import com.hearth.domain.model.Invite
import com.hearth.domain.model.InviteRedemptionResult

interface InviteRepository {
    suspend fun createInvite(householdId: String): Result<Invite>
    suspend fun redeemInvite(code: String): Result<InviteRedemptionResult>
}
