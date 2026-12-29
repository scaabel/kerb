package com.arievscalia.kerb.data.repository

import com.arievscalia.kerb.data.db.ReminderEntity
import com.arievscalia.kerb.data.db.ReminderTrigger
import com.arievscalia.kerb.data.db.TripEntity
import kotlinx.coroutines.flow.Flow

interface TripRepository {
    /** Returns the new trip, or null if an existing session was resumed. */
    suspend fun startIfIdle(at: Long): TripEntity?
    /** Only the caller that actually closes the given trip receives its checklist. */
    suspend fun finishIfActive(tripId: String, at: Long): List<ReminderEntity>?
    fun observeActiveTrip(): Flow<TripEntity?>
    suspend fun recoverActiveTrip(): TripEntity?
    suspend fun getActiveTrip(): TripEntity?
    fun getCompletedTripReminders(): Flow<List<ReminderEntity>>
    fun getAllTrips(): Flow<List<TripEntity>>

    suspend fun addReminder(tripId: String, text: String, trigger: ReminderTrigger): ReminderEntity?
    fun getRemindersForTrip(tripId: String): Flow<List<ReminderEntity>>
    suspend fun getRemindersForTripOnce(tripId: String): List<ReminderEntity>
    suspend fun setReminderComplete(reminderId: String, isComplete: Boolean)
    suspend fun deleteReminder(reminderId: String)
}
