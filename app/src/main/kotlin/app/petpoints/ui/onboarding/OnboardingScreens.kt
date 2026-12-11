package app.petpoints.ui.onboarding

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.petpoints.domain.model.PetSpecies
import app.petpoints.domain.model.UserProfile
import app.petpoints.domain.port.inbound.PairingUseCase
import app.petpoints.domain.port.inbound.ProfileUseCase
import app.petpoints.ui.common.ActionViewModel
import app.petpoints.ui.common.rememberMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * The three screens before a couple exists
 *
 * Each action only writes and nobody navigates by hand
 *
 * The session flow sees the new profile or couple and PetPointsRoot moves on
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profiles: ProfileUseCase,
    private val pairing: PairingUseCase,
) : ActionViewModel() {
    fun createProfile(name: String, species: PetSpecies) = launchAction { profiles.createProfile(name, species) }
    fun createCouple() = launchAction { pairing.createCouple() }
    fun joinCouple(code: String) = launchAction { pairing.joinCouple(code) }
}

@Composable
fun CreateProfileScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    var name by rememberSaveable { mutableStateOf("") }
    var species by rememberSaveable { mutableStateOf(PetSpecies.PUPPY) }
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    OnboardingPage(viewModel) {
        Text("Welcome to Pet Points", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Your animal", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PetSpecies.entries.forEach { option ->
                FilterChip(
                    selected = option == species,
                    onClick = { species = option },
                    label = { Text(option.displayName) },
                )
            }
        }
        Button(
            onClick = { viewModel.createProfile(name, species) },
            enabled = name.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Continue") }
    }
}

@Composable
fun PairingScreen(profile: UserProfile, viewModel: OnboardingViewModel = hiltViewModel()) {
    var code by rememberSaveable { mutableStateOf("") }
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    OnboardingPage(viewModel) {
        Text("Hi ${profile.displayName}!", style = MaterialTheme.typography.headlineMedium)
        Text("Start a couple and send the code to your partner, or type the code they sent you.")
        Button(
            onClick = { viewModel.createCouple() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Create our couple") }
        HorizontalDivider()
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.uppercase() },
            label = { Text("Invite code") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = { viewModel.joinCouple(code) },
            enabled = code.isNotBlank() && !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Join with a code") }
    }
}

@Composable
fun WaitingForPartnerScreen(inviteCode: String, viewModel: OnboardingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    OnboardingPage(viewModel) {
        Text("Waiting for your partner", style = MaterialTheme.typography.headlineMedium)
        Text("Send them this code:")
        Text(inviteCode, style = MaterialTheme.typography.displayMedium)
        Button(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Join me on Pet Points with the code $inviteCode")
                }
                context.startActivity(Intent.createChooser(send, "Share the code"))
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Share the code") }
        Text("This screen changes by itself as soon as they join.", style = MaterialTheme.typography.bodySmall)
    }
}

/** Same layout for the three pages */
@Composable
private fun OnboardingPage(viewModel: OnboardingViewModel, content: @Composable () -> Unit) {
    val messages = rememberMessages(viewModel)
    Scaffold(snackbarHost = { SnackbarHost(messages) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}
