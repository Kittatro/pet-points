package app.petpoints.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.petpoints.domain.port.inbound.PointsUseCase
import app.petpoints.domain.port.inbound.Session
import app.petpoints.ui.common.ActionViewModel
import app.petpoints.ui.common.rememberMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class OwnerViewModel @Inject constructor(private val points: PointsUseCase) : ActionViewModel() {
    /** A negative amount removes points */
    fun give(amount: Int, reason: String, onDone: () -> Unit) =
        launchAction(successMessage = "Sent!", onSuccess = onDone) { points.givePointsToPartner(amount, reason) }
}

@Composable
fun OwnerScreen(session: Session.Paired, viewModel: OwnerViewModel = hiltViewModel()) {
    val partner = session.partner
    val balance = session.couple.balanceOf(partner.id)
    var amountText by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val messages = rememberMessages(viewModel)

    val amount = amountText.toIntOrNull()
    val canSend = amount != null && amount > 0 && reason.isNotBlank() && !busy
    val clear = { amountText = ""; reason = "" }

    Scaffold(snackbarHost = { SnackbarHost(messages) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("${partner.displayName} has", style = MaterialTheme.typography.titleMedium)
            Text("$balance", style = MaterialTheme.typography.displayLarge)
            Text(partner.species.pointsName, style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = amountText,
                onValueChange = { text -> amountText = text.filter(Char::isDigit).take(4) },
                label = { Text("Points") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Why?") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { viewModel.give(amount!!, reason, clear) }, enabled = canSend) { Text("Give") }
                OutlinedButton(onClick = { viewModel.give(-amount!!, reason, clear) }, enabled = canSend) { Text("Remove") }
            }
        }
    }
}
