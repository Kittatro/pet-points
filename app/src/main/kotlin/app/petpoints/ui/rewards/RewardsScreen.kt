package app.petpoints.ui.rewards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import app.petpoints.domain.model.Coupon
import app.petpoints.domain.model.CouponStatus
import app.petpoints.domain.model.Reward
import app.petpoints.domain.model.RewardProposal
import app.petpoints.domain.port.inbound.CouponUseCase
import app.petpoints.domain.port.inbound.RewardUseCase
import app.petpoints.domain.port.inbound.Session
import app.petpoints.ui.common.ActionViewModel
import app.petpoints.ui.common.Formatting
import app.petpoints.ui.common.rememberMessages
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class RewardsViewModel @Inject constructor(
    private val rewards: RewardUseCase,
    private val coupons: CouponUseCase,
) : ActionViewModel() {
    val rewardList: StateFlow<List<Reward>> = rewards.observeRewards().asState(emptyList())
    val couponList: StateFlow<List<Coupon>> = coupons.observeCoupons().asState(emptyList())

    fun propose(title: String, description: String, cost: Int) =
        launchAction("Sent to your partner for approval") { rewards.proposeNewReward(title, description, cost) }
    fun proposeEdit(id: String, title: String, description: String, cost: Int) =
        launchAction("Sent to your partner for approval") { rewards.proposeEdit(id, title, description, cost) }
    fun proposeDeletion(id: String) = launchAction("Sent to your partner for approval") { rewards.proposeDeletion(id) }
    fun approve(id: String) = launchAction { rewards.approve(id) }
    fun reject(id: String) = launchAction { rewards.reject(id) }
    fun redeem(id: String) = launchAction("Coupon added!") { rewards.redeem(id) }
    fun fulfill(id: String) = launchAction { coupons.fulfill(id) }
}

@Composable
fun RewardsScreen(session: Session.Paired, viewModel: RewardsViewModel = hiltViewModel()) {
    val rewards by viewModel.rewardList.collectAsStateWithLifecycle()
    val coupons by viewModel.couponList.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val messages = rememberMessages(viewModel)
    val me = session.me.id
    val partnerName = session.partner.displayName

    // Which dialog is open
    // null = none, NEW_REWARD = creating one, a reward id = editing it
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    // pending is a property from another module, so Kotlin can't smart-cast it
    // read it once into a local value instead
    val waitingForMe = rewards.filter { r -> r.pending.let { it != null && it.proposedBy != me } }
    val waitingForPartner = rewards.filter { r -> r.pending.let { it != null && it.proposedBy == me } }
    val shop = rewards.filter { it.approved }
    val myCoupons = coupons.filter { it.petId == me }
    val owedByMe = coupons.filter { it.ownerId == me }

    Scaffold(
        snackbarHost = { SnackbarHost(messages) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = NEW_REWARD }) { Icon(Icons.Filled.Add, "New reward") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (waitingForMe.isNotEmpty()) {
                item { Section("Waiting for you") }
                items(waitingForMe, key = { "me-" + it.id }) { reward ->
                    RewardCard(reward, proposalText(reward, partnerName)) {
                        Button(onClick = { viewModel.approve(reward.id) }, enabled = !busy) { Text("Approve") }
                        TextButton(onClick = { viewModel.reject(reward.id) }, enabled = !busy) { Text("Reject") }
                    }
                }
            }
            if (waitingForPartner.isNotEmpty()) {
                item { Section("Waiting for $partnerName") }
                items(waitingForPartner, key = { "partner-" + it.id }) { reward ->
                    RewardCard(reward, proposalText(reward, "You")) {}
                }
            }

            item { Section("Shop") }
            if (shop.isEmpty()) item { Text("No rewards yet.") }
            items(shop, key = { "shop-" + it.id }) { reward ->
                RewardCard(reward, subtitle = reward.description.ifBlank { null }) {
                    Button(onClick = { viewModel.redeem(reward.id) }, enabled = !busy) { Text("Redeem") }
                    if (reward.pending == null) {
                        TextButton(onClick = { editing = reward.id }) { Text("Edit") }
                        TextButton(onClick = { viewModel.proposeDeletion(reward.id) }, enabled = !busy) { Text("Delete") }
                    }
                }
            }

            item { Section("My coupons") }
            if (myCoupons.isEmpty()) item { Text("Redeem a reward to get a coupon.") }
            items(myCoupons, key = { "mine-" + it.id }) { coupon -> CouponCard(coupon, "$partnerName owes you this") {} }

            item { Section("To give $partnerName") }
            if (owedByMe.isEmpty()) item { Text("Nothing owed.") }
            items(owedByMe, key = { "owed-" + it.id }) { coupon ->
                CouponCard(coupon, "You owe this") {
                    if (coupon.status == CouponStatus.OPEN) {
                        Button(onClick = { viewModel.fulfill(coupon.id) }, enabled = !busy) { Text("Done") }
                    }
                }
            }
        }
    }

    editing?.let { id ->
        val existing = rewards.firstOrNull { it.id == id }
        RewardDialog(
            initial = existing,
            onDismiss = { editing = null },
            onConfirm = { title, description, cost ->
                if (existing == null) viewModel.propose(title, description, cost)
                else viewModel.proposeEdit(existing.id, title, description, cost)
                editing = null
            },
        )
    }
}

private const val NEW_REWARD = "new"

/** What the pending proposal on a reward asks */
private fun proposalText(reward: Reward, who: String): String = when (val p = reward.pending) {
    is RewardProposal.Create -> "$who proposed this reward"
    is RewardProposal.Edit -> "$who wants to change it to: ${p.newTitle} (${p.newCost})"
    is RewardProposal.Delete -> "$who wants to delete it"
    null -> ""
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun RewardCard(reward: Reward, subtitle: String?, actions: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${reward.title} · ${reward.cost}", style = MaterialTheme.typography.titleMedium)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        }
    }
}

@Composable
private fun CouponCard(coupon: Coupon, subtitle: String, actions: @Composable () -> Unit) {
    val status = if (coupon.status == CouponStatus.FULFILLED) "used" else "to use"
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(coupon.title, style = MaterialTheme.typography.titleMedium)
            Text("$subtitle · $status · ${Formatting.dateTime(coupon.redeemedAt)}", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        }
    }
}

/** Create or edit a reward */
@Composable
private fun RewardDialog(initial: Reward?, onDismiss: () -> Unit, onConfirm: (String, String, Int) -> Unit) {
    var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(initial?.description.orEmpty()) }
    var costText by rememberSaveable { mutableStateOf(initial?.cost?.toString().orEmpty()) }
    val cost = costText.toIntOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New reward" else "Change reward") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") })
                OutlinedTextField(
                    costText,
                    { text -> costText = text.filter(Char::isDigit).take(5) },
                    label = { Text("Cost in points") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                Text("Your partner has to approve it.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, description, cost!!) },
                enabled = title.isNotBlank() && cost != null && cost > 0,
            ) { Text("Propose") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
