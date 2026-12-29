package com.arievscalia.kerb.service

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.arievscalia.kerb.data.datastore.KerbPreferences
import com.arievscalia.kerb.data.datastore.KerbPreferences.Event
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Monitoring @Inject constructor(
    @ApplicationContext private val context: Context,
    val preferences: KerbPreferences
) {
    enum class Status { OFF, STARTING, RUNNING, BLOCKED, FAILED }

    private val state = MutableStateFlow(Status.OFF)
    val status = state.asStateFlow()
    private val service get() = Intent(context, CarConnectionService::class.java)

    fun missingPermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        // Android 14 enforces a runtime prerequisite for connectedDevice services.
        if (Build.VERSION.SDK_INT >= 34) add(Manifest.permission.BLUETOOTH_CONNECT)
    }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }

    fun allowed(): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return missingPermissions().isEmpty() && manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(NotificationHelper.CHANNEL_DISCONNECT)?.importance !=
            NotificationManager.IMPORTANCE_NONE
    }

    fun resumeIfEnabled() {
        if (!preferences.enabled.value) return
        if (!allowed()) {
            state.value = Status.BLOCKED
            context.stopService(service)
            return
        }
        if (status.value == Status.RUNNING || status.value == Status.STARTING) return
        state.value = Status.STARTING
        preferences.record(Event.START_REQUESTED)
        try {
            ContextCompat.startForegroundService(context, service)
        } catch (_: IllegalStateException) {
            failed()
        } catch (_: SecurityException) {
            failed()
        }
    }

    fun started() {
        state.value = Status.RUNNING
        preferences.record(Event.MONITORING)
    }

    fun failed() {
        state.value = if (allowed()) Status.FAILED else Status.BLOCKED
        preferences.record(Event.START_FAILED)
    }

    fun stopped() {
        if (state.value == Status.RUNNING || !preferences.enabled.value) state.value = Status.OFF
        preferences.record(Event.STOPPED)
    }

    fun disable() {
        preferences.enable(false)
        context.stopService(service)
        state.value = Status.OFF
    }
}
