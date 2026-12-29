package com.hearth.data.repository

import com.google.firebase.auth.GoogleAuthProvider
import com.hearth.core.common.Result
import com.hearth.data.firebase.FirebaseServices
import com.hearth.data.firebase.await
import com.hearth.domain.model.AuthUser
import com.hearth.domain.repository.AuthRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAuthRepository @Inject constructor(
    private val services: FirebaseServices,
) : AuthRepository {

    override fun observeAuth(): Flow<AuthUser?> = callbackFlow {
        val auth = services.auth
        if (auth == null) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toAuthUser())
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser?.toAuthUser())
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> =
        runCatchingResult {
            val auth = services.auth ?: error("Firebase is not configured. Add google-services.json and rebuild.")
            auth.signInWithEmailAndPassword(email.trim(), password).await().user?.toAuthUser()
                ?: error("Sign-in did not return a user")
        }

    override suspend fun createWithEmail(email: String, password: String): Result<AuthUser> =
        runCatchingResult {
            val auth = services.auth ?: error("Firebase is not configured. Add google-services.json and rebuild.")
            require(email.isNotBlank()) { "Email is required" }
            require(password.length >= 6) { "Password must be at least 6 characters" }
            auth.createUserWithEmailAndPassword(email.trim(), password).await().user?.toAuthUser()
                ?: error("Account creation did not return a user")
        }

    override suspend fun signInWithGoogle(idToken: String?): Result<AuthUser> = runCatchingResult {
        if (idToken.isNullOrBlank()) error("Google sign-in is not configured")
        val auth = services.auth ?: error("Firebase is not configured. Add google-services.json and rebuild.")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential).await().user?.toAuthUser()
            ?: error("Google sign-in did not return a user")
    }

    override suspend fun signOut() {
        services.auth?.signOut()
    }

    private fun com.google.firebase.auth.FirebaseUser.toAuthUser() = AuthUser(
        uid = uid,
        email = email,
        displayName = displayName,
    )

    private suspend fun <T> runCatchingResult(block: suspend () -> T): Result<T> = try {
        Result.Success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        Result.Failure(error.message ?: "Authentication failed", error)
    }
}

private typealias CancellationException = kotlinx.coroutines.CancellationException
