package com.hearth.domain.repository

import com.hearth.core.common.Result
import com.hearth.domain.model.AuthUser
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    fun observeAuth(): Flow<AuthUser?>
    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser>
    suspend fun createWithEmail(email: String, password: String): Result<AuthUser>
    suspend fun signInWithGoogle(idToken: String?): Result<AuthUser>
    suspend fun signOut()
}
