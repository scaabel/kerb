package com.arievscalia.kerb.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Called on main. The first reading also reconciles an interrupted session after restart. */
internal class ConnectionFilter(
    private val scope: CoroutineScope,
    private val emit: (Boolean, Long) -> Unit
) {
    private var previous: Boolean? = null
    private var pending: Job? = null

    fun update(connected: Boolean, at: Long) {
        if (connected == previous) return
        previous = connected
        pending?.cancel()
        if (connected) {
            emit(true, at)
        } else {
            pending = scope.launch {
                // Absorb short projection interruptions. Keep the original event time.
                delay(2_000)
                emit(false, at)
            }
        }
    }
}
