package com.arievscalia.kerb.data.datastore

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Small, synchronous settings also read by the boot receiver. Room alone owns trip state. */
@Singleton
class KerbPreferences @Inject constructor(@ApplicationContext context: Context) {
    private val settings = context.getSharedPreferences("monitoring", Context.MODE_PRIVATE)
    private val requested = MutableStateFlow(settings.getBoolean("enabled", false))
    val enabled = requested.asStateFlow()

    fun enable(value: Boolean) {
        settings.edit().putBoolean("enabled", value).apply()
        requested.value = value
    }

    var diagnostics: Boolean
        get() = settings.getBoolean("diagnostics", false)
        set(value) {
            settings.edit().apply {
                putBoolean("diagnostics", value)
                if (!value) remove("events")
            }.apply()
        }

    fun events(): String = settings.getString("events", "").orEmpty()

    // Only fixed event labels. Never record reminder content, device IDs or locations.
    fun record(event: Event) {
        if (!diagnostics) return
        val line = "${java.time.Instant.now()}  ${event.name}"
        val lines = (listOf(line) + events().lines()).take(50)
        settings.edit().putString("events", lines.joinToString("\n")).apply()
    }

    enum class Event {
        START_REQUESTED, START_FAILED, MONITORING, STOPPED, CONNECTED, DISCONNECTED,
        RESUMED, TRIP_STARTED, TRIP_ENDED, ALERT_POSTED, ALERT_BLOCKED, STORAGE_ERROR
    }
}
