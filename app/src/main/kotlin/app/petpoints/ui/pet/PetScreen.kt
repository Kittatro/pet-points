package app.petpoints.ui.pet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.petpoints.domain.model.PointTransaction
import app.petpoints.domain.port.inbound.PointsUseCase
import app.petpoints.domain.port.inbound.Session
import app.petpoints.ui.common.ActionViewModel
import app.petpoints.ui.common.Formatting
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class PetViewModel @Inject constructor(points: PointsUseCase) : ActionViewModel() {
    val history: StateFlow<List<PointTransaction>> = points.observeHistory(limit = 30).asState(emptyList())
}

@Composable
fun PetScreen(session: Session.Paired, viewModel: PetViewModel = hiltViewModel()) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val me = session.me
    val balance = session.couple.balanceOf(me.id)
    val received = history.filter { it.petId == me.id }.take(5)

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("You have", style = MaterialTheme.typography.titleMedium)
        Text("$balance", style = MaterialTheme.typography.displayLarge)
        Text(me.species.pointsName, style = MaterialTheme.typography.titleMedium)

        Text("Latest", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        if (received.isEmpty()) Text("Nothing yet.")
        received.forEach { tx ->
            ListItem(
                headlineContent = { Text(tx.reason) },
                supportingContent = { Text(Formatting.dateTime(tx.createdAt)) },
                trailingContent = { Text(Formatting.signed(tx.amount)) },
            )
        }
    }
}
