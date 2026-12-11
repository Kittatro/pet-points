package app.petpoints.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.petpoints.domain.port.inbound.Session
import app.petpoints.ui.history.HistoryScreen
import app.petpoints.ui.owner.OwnerScreen
import app.petpoints.ui.pet.PetScreen
import app.petpoints.ui.rewards.RewardsScreen

/** The four tabs of v0.1. Replaced by the five-page pager in commit 29. */
private enum class Tab(val label: String, val icon: ImageVector) {
    ME("Me", Icons.Filled.Face),
    PARTNER("Partner", Icons.Filled.Favorite),
    REWARDS("Rewards", Icons.Filled.ShoppingCart),
    HISTORY("History", Icons.AutoMirrored.Filled.List),
}

@Composable
fun MainTabs(session: Session.Paired) {
    var selected by rememberSaveable { mutableStateOf(Tab.ME) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selected,
                        onClick = { selected = tab },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(if (tab == Tab.PARTNER) session.partner.displayName else tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (selected) {
                Tab.ME -> PetScreen(session)
                Tab.PARTNER -> OwnerScreen(session)
                Tab.REWARDS -> RewardsScreen(session)
                Tab.HISTORY -> HistoryScreen(session)
            }
        }
    }
}

@Composable
private fun Placeholder(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(text) }
}
