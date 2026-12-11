package app.petpoints.infrastructure

import android.util.Log
import app.petpoints.domain.model.UserId
import app.petpoints.domain.port.outbound.AuthPort
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupabaseAuthAdapter @Inject constructor(
    private val supabase: SupabaseClient,
) : AuthPort {

    private val auth get() = supabase.auth

    /** Ensures two callers at the same time don't create two anonymous accounts */
    private val mutex = Mutex()

    override suspend fun ensureSignedIn(): UserId = mutex.withLock {
        auth.awaitInitialization() // the saved session is loaded asynchronously at start
        auth.currentUserOrNull()?.let { return@withLock UserId(it.id) }
        auth.signInAnonymously()
        UserId(checkNotNull(auth.currentUserOrNull()) { "Anonymous sign-in returned no user" }.id)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun currentUser(): Flow<UserInfo> = auth.sessionStatus.transformLatest { status ->
        when (status) {
            is SessionStatus.Authenticated -> {
                val user = status.session.user ?: runCatching { auth.retrieveUserForCurrentSession() }.getOrNull()
                if (user != null) emit(user)
            }
            is SessionStatus.NotAuthenticated ->
                // sessionStatus then moves to Authenticated with the new anonymous user
                runCatching { ensureSignedIn() }.onFailure { Log.w(TAG, "Anonymous sign-in failed", it) }
            else -> Unit // Initializing, RefreshFailure: wait for the next status
        }
    }

    override fun observeUserId(): Flow<UserId> =
        currentUser().map { UserId(it.id) }.distinctUntilChanged()

    private companion object {
        const val TAG = "PetPointsAuth"
    }
}