package app.petpoints.ui.common

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/**
 * Shows the one-off messages of an [ActionViewModel] in a snackbar
 *
 * Pass the result to `Scaffold(snackbarHost = { SnackbarHost(it) })`
 */
@Composable
fun rememberMessages(viewModel: ActionViewModel): SnackbarHostState {
    val host = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { host.showSnackbar(it) }
    }
    return host
}
