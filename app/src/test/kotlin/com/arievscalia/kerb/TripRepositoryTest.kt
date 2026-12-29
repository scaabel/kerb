package com.arievscalia.kerb

import android.app.Application
import androidx.room.Room
import com.arievscalia.kerb.data.db.KerbDatabase
import com.arievscalia.kerb.data.db.ReminderTrigger
import com.arievscalia.kerb.data.db.TripEntity
import com.arievscalia.kerb.data.repository.TripRepositoryImpl
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TripRepositoryTest {
    private lateinit var db: KerbDatabase
    private lateinit var trips: TripRepositoryImpl

    @Before
    fun open() {
        db = Room.databaseBuilder(RuntimeEnvironment.getApplication(), KerbDatabase::class.java,
            "test.db").build()
        trips = TripRepositoryImpl(db)
    }

    @After
    fun cleanup() {
        db.close()
        RuntimeEnvironment.getApplication().deleteDatabase("test.db")
    }

    @Test
    fun concurrentStartsAndEndsOnlyWinOnce() = runBlocking {
        val created = List(8) { async { trips.startIfIdle(10) } }.awaitAll().filterNotNull()
        assertEquals(1, created.size)
        val id = created.single().id
        val closed = List(8) { async { trips.finishIfActive(id, 20) } }.awaitAll()
        assertEquals(1, closed.count { it != null })
        assertNull(trips.getActiveTrip())
        assertEquals(10L, trips.getAllTrips().first().single().durationMs!!)
    }

    @Test
    fun restartResumesWithoutDeletingReminders() = runBlocking {
        val id = requireNotNull(trips.startIfIdle(20)).id
        val item = trips.addReminder(id, "Bag", ReminderTrigger.LEAVING)
        db.close()
        open()
        assertNull(trips.startIfIdle(40))
        assertEquals(id, trips.recoverActiveTrip()?.id)
        assertEquals(item, trips.finishIfActive(id, 50)?.single())
        assertEquals(item, trips.getRemindersForTripOnce(id).single())
    }

    @Test
    fun legacyDuplicatesPreserveHistoryAndRejectStaleActions() = runBlocking {
        val old = requireNotNull(trips.startIfIdle(20)).id
        trips.addReminder(old, "Bag", ReminderTrigger.LEAVING)
        db.tripDao().insert(TripEntity("latest", 50))
        assertEquals("latest", trips.recoverActiveTrip()?.id)
        assertEquals(30L, trips.getAllTrips().first().last().durationMs!!)
        assertNull(trips.finishIfActive(old, 80))
        assertNull(trips.addReminder(old, "Late", ReminderTrigger.LEAVING))
        assertEquals("Bag", trips.getRemindersForTripOnce(old).single().text)
        assertEquals("latest", trips.getActiveTrip()?.id)
    }

    @Test
    fun clockRollbackNeverProducesNegativeDuration() = runBlocking {
        val id = requireNotNull(trips.startIfIdle(150)).id
        trips.finishIfActive(id, 100)
        val trip = trips.getAllTrips().first().single()
        assertEquals(0L, trip.durationMs!!)
        assertEquals(150L, trip.disconnectedAt!!)
    }

    @Test
    fun postTripChecksUpdateHistoryWithoutTouchingNextTrip() = runBlocking {
        val trip = requireNotNull(trips.startIfIdle(0))
        val item = requireNotNull(trips.addReminder(trip.id, "Bag", ReminderTrigger.BOTH))
        assertTrue(trips.getCompletedTripReminders().first().isEmpty())
        trips.finishIfActive(trip.id, 10)
        val next = requireNotNull(trips.startIfIdle(20))
        trips.setReminderComplete(item.id, true)
        assertTrue(trips.getCompletedTripReminders().first().single().isComplete)
        assertTrue(trips.getRemindersForTripOnce(next.id).isEmpty())
        assertEquals(next.id, trips.getActiveTrip()?.id)
    }
}
