package app.petpoints.ui.common

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.petpoints.domain.model.DomainException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Base class for ViewModels that run user actions
 *
 * [launchAction] handles the boring parts like busy flag, error catching, user messages so each subclass only writes the interesting call
 */
abstract class ActionViewModel : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    val messages: SharedFlow<String> = _messages

    /** For messages that don't come from an action */
    fun showMessage(text: String) {
        _messages.tryEmit(text)
    }

    private val _busy = MutableStateFlow(false)

    /** True while an action is running, screens disable buttons to avoid double taps */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    protected fun launchAction(successMessage: String? = null, onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
                successMessage?.let { _messages.emit(it) }
                onSuccess()
            } catch (e: CancellationException) {
                throw e // never swallow coroutine cancellation
            } catch (e: DomainException) {
                _messages.emit(e.message ?: "That's not possible.")
            } catch (e: Exception) {
                Log.e("PetPoints", "Action failed", e)
                _messages.emit("Something went wrong. Check your connection and try again.")
            } finally {
                _busy.value = false
            }
        }
    }

    /** Turns a cold domain Flow into a StateFlow the UI can read synchronously */
    protected fun <T> Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}