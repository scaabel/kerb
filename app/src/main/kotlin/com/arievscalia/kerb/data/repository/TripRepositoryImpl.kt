package com.arievscalia.kerb.data.repository

import androidx.room.withTransaction
import com.arievscalia.kerb.data.db.KerbDatabase
import com.arievscalia.kerb.data.db.ReminderEntity
import com.arievscalia.kerb.data.db.ReminderTrigger
import com.arievscalia.kerb.data.db.TripEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject

class TripRepositoryImpl @Inject constructor(
    private val db: KerbDatabase
) : TripRepository {
    private val tripDao = db.tripDao()
    private val reminderDao = db.reminderDao()

    private suspend fun repair(): TripEntity? {
        val active = tripDao.getActive() ?: return null
        tripDao.closeOlder(active.id, active.connectedAt)
        return active
    }

    override suspend fun recoverActiveTrip(): TripEntity? = db.withTransaction { repair() }

    override fun observeActiveTrip(): Flow<TripEntity?> = tripDao.observeActive()

    override suspend fun startIfIdle(at: Long): TripEntity? = db.withTransaction {
        if (repair() != null) return@withTransaction null
        val trip = TripEntity(id = UUID.randomUUID().toString(), connectedAt = at)
        tripDao.insert(trip)
        trip
    }

    override suspend fun finishIfActive(tripId: String, at: Long): List<ReminderEntity>? =
        db.withTransaction {
            if (repair()?.id != tripId || tripDao.close(tripId, at) != 1) {
                return@withTransaction null
            }
            reminderDao.getByTripIdOnce(tripId)
        }

    override suspend fun getActiveTrip(): TripEntity? = tripDao.getActive()

    override fun getCompletedTripReminders() = reminderDao.getCompletedTripReminders()

    override fun getAllTrips(): Flow<List<TripEntity>> = tripDao.getAll()

    override suspend fun addReminder(
        tripId: String,
        text: String,
        trigger: ReminderTrigger
    ): ReminderEntity? = db.withTransaction {
        if (tripDao.getActive()?.id != tripId || text.isBlank()) return@withTransaction null
        val reminder = ReminderEntity(
            id = UUID.randomUUID().toString(),
            tripId = tripId,
            text = text.take(200),
            trigger = trigger,
            createdAt = System.currentTimeMillis()
        )
        reminderDao.insert(reminder)
        reminder
    }

    override fun getRemindersForTrip(tripId: String): Flow<List<ReminderEntity>> =
        reminderDao.getByTripId(tripId)

    override suspend fun getRemindersForTripOnce(tripId: String): List<ReminderEntity> =
        reminderDao.getByTripIdOnce(tripId)

    override suspend fun setReminderComplete(reminderId: String, isComplete: Boolean) =
        reminderDao.setComplete(reminderId, isComplete)

    override suspend fun deleteReminder(reminderId: String) =
        reminderDao.delete(reminderId)
}
