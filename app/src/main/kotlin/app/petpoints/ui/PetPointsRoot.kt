package app.petpoints.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.petpoints.domain.port.inbound.Session
import app.petpoints.domain.port.inbound.SessionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Exposes the session as a StateFlow the UI can read at any time
 *
 * `WhileSubscribed(5_000)` keeps listening 5 s after the screen goes away, so a rotation doesn't restart everything
 */
@HiltViewModel
class RootViewModel @Inject constructor(
    sessions: SessionUseCase,
) : ViewModel() {
    val session: StateFlow<Session> = sessions.observeSession()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Session.Loading)
}

/**
 * State-driven navigation, the screen shown is a function of the [Session]
 *
 * When the partner joins, the backend pushes the change and the app moves on by itself
 */
@Composable
fun PetPointsRoot(viewModel: RootViewModel = androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(
    checkNotNull<androidx.lifecycle.ViewModelStoreOwner>(LocalViewModelStoreOwner.current) {
            "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
        },
    null
)
) {
    val session by viewModel.session.collectAsStateWithLifecycle()

    when (val s = session) {
        Session.Loading -> Centered { CircularProgressIndicator() }
        is Session.NeedsProfile -> Centered { Text("Create your profile (commit 14)") }
        is Session.NeedsCouple -> Centered { Text("Hi ${s.profile.displayName}! Pair up (commit 14)") }
        is Session.WaitingForPartner -> Centered { Text("Waiting for your partner. Code: ${s.couple.inviteCode}") }
        is Session.Paired -> Centered { Text("Paired with ${s.partner.displayName} (tabs in commit 15)") }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}