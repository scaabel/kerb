package com.arievscalia.kerb

import com.arievscalia.kerb.service.ConnectionFilter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConnectionFilterTest {
    @Test
    fun duplicatesDoNotExtendGraceOrRepeatAlerts() = runTest {
        val events = mutableListOf<Pair<Boolean, Long>>()
        val filter = ConnectionFilter(this) { active, at -> events.add(active to at) }
        filter.update(true, 1)
        filter.update(true, 2)
        filter.update(false, 3)
        advanceTimeBy(1_500)
        filter.update(false, 4)
        assertEquals(listOf(true to 1L), events)
        advanceUntilIdle()
        assertEquals(2_000L, testScheduler.currentTime)
        assertEquals(listOf(true to 1L, false to 3L), events)
    }

    @Test
    fun quickReconnectNeverClosesTheTrip() = runTest {
        val events = mutableListOf<Boolean>()
        val filter = ConnectionFilter(this) { active, _ -> events.add(active) }
        filter.update(true, 1)
        filter.update(false, 2)
        advanceTimeBy(1_500)
        filter.update(true, 3)
        advanceUntilIdle()
        // A repeated connect is idempotent in Room.
        assertEquals(listOf(true, true), events)
    }

    @Test
    fun firstDisconnectedReadingReconcilesInterruptedSession() = runTest {
        val events = mutableListOf<Boolean>()
        val filter = ConnectionFilter(this) { active, _ -> events.add(active) }
        filter.update(false, 10)
        advanceUntilIdle()
        assertEquals(listOf(false), events)
    }
}
