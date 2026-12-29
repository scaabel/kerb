package com.arievscalia.kerb.service

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.arievscalia.kerb.data.datastore.KerbPreferences
import com.arievscalia.kerb.data.datastore.KerbPreferences.Event
import com.arievscalia.kerb.data.db.ReminderTrigger
import com.arievscalia.kerb.data.repository.TripRepository
import com.arievscalia.kerb.widget.KerbWidget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** One writer across service instances. Short writes survive service teardown. */
@Singleton
class TripCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trips: TripRepository,
    private val preferences: KerbPreferences
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()

    fun connected(at: Long) = submit {
        if (!preferences.enabled.value) return@submit
        val trip = trips.startIfIdle(at)
        if (trip == null) {
            preferences.record(Event.RESUMED)
        } else {
            preferences.record(Event.TRIP_STARTED)
            NotificationHelper.show(context, trip.id, entering = true, preferences = preferences)
        }
    }

    fun disconnected(at: Long, userStopped: Boolean = false) = submit {
        val trip = trips.recoverActiveTrip() ?: return@submit
        val reminders = trips.finishIfActive(trip.id, at) ?: return@submit
        preferences.record(Event.TRIP_ENDED)
        NotificationHelper.clearEntry(context, trip.id)
        if (!userStopped && preferences.enabled.value && reminders.any {
                !it.isComplete && it.trigger != ReminderTrigger.ENTERING
            }) {
            NotificationHelper.show(context, trip.id, entering = false, preferences = preferences)
        }
    }

    private fun submit(operation: suspend () -> Unit) {
        scope.launch {
            try {
                lock.withLock { operation() }
                KerbWidget().updateAll(context)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                preferences.record(Event.STORAGE_ERROR)
            }
        }
    }
}
