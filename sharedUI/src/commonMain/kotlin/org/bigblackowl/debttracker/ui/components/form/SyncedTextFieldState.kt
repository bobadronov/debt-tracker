package org.bigblackowl.debttracker.ui.components.form

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * A `TextFieldState` kept in step with a String held by a ViewModel (MVI state), so the
 * `TextFieldState`-based Material3 fields can be used without moving text state into every VM.
 *
 * - user edits → [onValueChange];
 * - a [value] the field itself produced is an *echo* and is ignored — including stale ones that
 *   arrive while the user keeps typing (applying those would drop the newer keystrokes);
 * - any other [value] (cleared by the VM, pasted from the hint, sanitized, loaded) replaces the text.
 */
@Composable
internal fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    // Values sent to the VM whose echo hasn't come back yet, oldest first.
    val pendingEchoes = remember { ArrayDeque<String>() }
    // Last text both sides agree on — the collector only reports changes away from it.
    val synced = remember { arrayOf(value) }

    LaunchedEffect(value) {
        val echoAt = pendingEchoes.indexOf(value)
        if (echoAt >= 0) {
            repeat(echoAt + 1) { pendingEchoes.removeFirst() }
            return@LaunchedEffect
        }
        pendingEchoes.clear()
        synced[0] = value
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text == synced[0]) return@collect
            synced[0] = text
            pendingEchoes.addLast(text)
            currentOnValueChange(text)
        }
    }
    return state
}
