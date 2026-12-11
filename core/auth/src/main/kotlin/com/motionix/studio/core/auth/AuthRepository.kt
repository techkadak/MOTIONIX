package com.motionix.studio.core.auth

import com.motionix.studio.core.common.AppError
import com.motionix.studio.core.common.AppResult
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class MotionixUser(
    val uid: String,
    val displayName: String,
    val email: String?,
    val isEmailVerified: Boolean,
    val isGuest: Boolean
)

sealed interface AuthUiState {
    data class Guest(val localId: String = "local-creator") : AuthUiState
    data class Authenticated(val user: MotionixUser) : AuthUiState
}

data class AuthConfigStatus(
    val firebaseConfigured: Boolean,
    val googleSignInConfigured: Boolean,
    val statusDetail: String
)

interface AuthRepository {
    val authState: StateFlow<AuthUiState>
    fun getConfigStatus(): AuthConfigStatus
    suspend fun signInWithEmail(email: String, password: String): AppResult<MotionixUser>
    suspend fun registerWithEmail(displayName: String, email: String, password: String): AppResult<MotionixUser>
    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<MotionixUser>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun sendEmailVerification(): AppResult<Unit>
    suspend fun signOut()
    suspend fun deleteAccount(): AppResult<Unit>
}

/**
 * Default offline-first Guest Mode AuthRepository active until Firebase google-services.json
 * is supplied at Phase 11 integration milestone. Never simulates fake cloud success.
 */
@Singleton
class LocalGuestAuthRepository @Inject constructor() : AuthRepository {
    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Guest())
    override val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    override fun getConfigStatus(): AuthConfigStatus {
        val firebaseAvailable = runCatching {
            Class.forName("com.google.firebase.auth.FirebaseAuth")
            true
        }.getOrDefault(false)
        return AuthConfigStatus(
            firebaseConfigured = firebaseAvailable,
            googleSignInConfigured = false,
            statusDetail = if (firebaseAvailable) {
                "Firebase SDK detected"
            } else {
                "Local Guest Mode active (Firebase config deferred to Phase 11 milestone)"
            }
        )
    }

    override suspend fun signInWithEmail(email: String, password: String): AppResult<MotionixUser> {
        if (!email.contains("@") || password.length < 6) {
            return AppResult.Error(AppError.Validation("Enter a valid email and 6+ character password"))
        }
        return AppResult.Error(
            AppError.Validation("Cloud sign-in is offline until Firebase google-services.json is configured in Phase 11. Local editing remains 100% available.")
        )
    }

    override suspend fun registerWithEmail(displayName: String, email: String, password: String): AppResult<MotionixUser> {
        if (displayName.isBlank() || !email.contains("@") || password.length < 6) {
            return AppResult.Error(AppError.Validation("Provide display name, valid email, and 6+ character password"))
        }
        return AppResult.Error(
            AppError.Validation("Cloud account registration awaits Firebase configuration in Phase 11. Continue editing offline in Guest Mode.")
        )
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<MotionixUser> {
        return AppResult.Error(AppError.Validation("Google Sign-In awaits Firebase OAuth client configuration."))
    }

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> {
        if (!email.contains("@")) return AppResult.Error(AppError.Validation("Enter a valid email address"))
        return AppResult.Error(AppError.Validation("Firebase password reset is not configured in this local build."))
    }

    override suspend fun sendEmailVerification(): AppResult<Unit> {
        return AppResult.Error(AppError.Validation("No signed-in cloud account active."))
    }

    override suspend fun signOut() {
        _authState.value = AuthUiState.Guest()
    }

    override suspend fun deleteAccount(): AppResult<Unit> {
        _authState.value = AuthUiState.Guest()
        return AppResult.Success(Unit)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: LocalGuestAuthRepository): AuthRepository
}
