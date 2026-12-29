package com.arievscalia.kerb

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import com.arievscalia.kerb.data.datastore.KerbPreferences
import com.arievscalia.kerb.service.Monitoring
import com.arievscalia.kerb.service.NotificationHelper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MonitoringTest {
    @Test
    fun offByDefaultAndBlockedOnMissingPermissions() {
        val app = RuntimeEnvironment.getApplication()
        val prefs = KerbPreferences(app)
        val monitor = Monitoring(app, prefs)
        monitor.resumeIfEnabled()
        assertEquals(Monitoring.Status.OFF, monitor.status.value)
        shadowOf(app).denyPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        prefs.enable(true)
        monitor.resumeIfEnabled()
        assertEquals(Monitoring.Status.BLOCKED, monitor.status.value)
        assertTrue(KerbPreferences(app).enabled.value)
        monitor.disable()
        assertFalse(KerbPreferences(app).enabled.value)
    }

    @Test
    fun logsRequireOptInAndAreBoundedAndClearable() {
        val prefs = KerbPreferences(RuntimeEnvironment.getApplication())
        prefs.record(KerbPreferences.Event.CONNECTED)
        assertEquals("", prefs.events())
        prefs.diagnostics = true
        repeat(55) { prefs.record(KerbPreferences.Event.CONNECTED) }
        assertEquals(50, prefs.events().lines().size)
        prefs.diagnostics = false
        assertEquals("", prefs.events())
    }

    @Test
    fun departureTargetsSpecificTripAndDismissDoesNotOpenActivity() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationHelper.createChannels(app)
        val manager = app.getSystemService(NotificationManager::class.java)
        val prefs = KerbPreferences(app)
        NotificationHelper.show(app, "first", false, prefs)
        NotificationHelper.show(app, "second", false, prefs)
        assertEquals(2, manager.activeNotifications.size)
        val first = manager.activeNotifications.first { it.tag == "first" }.notification
        val intent = shadowOf(first.contentIntent).savedIntent
        assertEquals(NotificationHelper.ACTION_VIEW_LIST, intent.action)
        assertEquals("first", intent.data?.lastPathSegment)
        assertTrue(first.actions[1].actionIntent.isBroadcast)
    }
}
