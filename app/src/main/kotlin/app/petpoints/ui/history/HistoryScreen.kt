package app.petpoints.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
class HistoryViewModel @Inject constructor(points: PointsUseCase) : ActionViewModel() {
    val history: StateFlow<List<PointTransaction>> = points.observeHistory(limit = 100).asState(emptyList())
}

/** Whose balance an entry changed */
private enum class HistoryFilter(val label: String) { ALL("All"), MINE("Mine"), PARTNER("Partner's") }

/** Every transaction, newest first */
@Composable
fun HistoryScreen(session: Session.Paired, viewModel: HistoryViewModel = hiltViewModel()) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }

    val shown = when (filter) {
        HistoryFilter.ALL -> history
        HistoryFilter.MINE -> history.filter { it.petId == session.me.id }
        HistoryFilter.PARTNER -> history.filter { it.petId == session.partner.id }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistoryFilter.entries.forEach { option ->
                FilterChip(
                    selected = option == filter,
                    onClick = { filter = option },
                    label = { Text(if (option == HistoryFilter.PARTNER) "${session.partner.displayName}'s" else option.label) },
                )
            }
        }
        if (shown.isEmpty()) {
            Text("Nothing here yet.", modifier = Modifier.padding(top = 24.dp))
        }
        LazyColumn {
            items(shown, key = { it.id }) { tx ->
                ListItem(
                    headlineContent = { Text(Formatting.describe(tx, session.couple)) },
                    supportingContent = { Text(Formatting.dateTime(tx.createdAt)) },
                    trailingContent = {
                        Text(Formatting.signed(tx.amount), style = MaterialTheme.typography.titleMedium)
                    },
                )
                HorizontalDivider()
            }
        }
    }
}
