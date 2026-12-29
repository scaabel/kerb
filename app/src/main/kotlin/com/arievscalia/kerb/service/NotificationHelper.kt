package com.arievscalia.kerb.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.arievscalia.kerb.MainActivity
import com.arievscalia.kerb.data.datastore.KerbPreferences
import com.arievscalia.kerb.data.datastore.KerbPreferences.Event

object NotificationHelper {

    const val CHANNEL_SERVICE = "kerb_service"
    const val CHANNEL_CONNECT = "kerb_connect"
    const val CHANNEL_DISCONNECT = "kerb_disconnect"

    const val NOTIF_ID_SERVICE = 1
    const val NOTIF_ID_CONNECT = 2
    const val NOTIF_ID_DISCONNECT = 3

    const val ACTION_ADD_REMINDER = "com.arievscalia.kerb.ACTION_ADD_REMINDER"
    const val ACTION_VIEW_LIST = "com.arievscalia.kerb.ACTION_VIEW_LIST"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SERVICE, "Kerb background service", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Required while Kerb monitors car connection"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_CONNECT, "Car connected", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Shown when you connect to Android Auto"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DISCONNECT, "Car disconnected", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shown when you leave the car"
            }
        )
    }

    fun buildServiceNotification(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setContentTitle("Kerb is running")
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .build()

    fun clearEntry(context: Context, tripId: String) {
        context.getSystemService(NotificationManager::class.java).cancel(tripId, NOTIF_ID_CONNECT)
    }

    fun show(context: Context, tripId: String, entering: Boolean, preferences: KerbPreferences) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = if (entering) CHANNEL_CONNECT else CHANNEL_DISCONNECT
        val id = if (entering) NOTIF_ID_CONNECT else NOTIF_ID_DISCONNECT
        if ((Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED) || !manager.areNotificationsEnabled() ||
            manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE
        ) {
            preferences.record(Event.ALERT_BLOCKED)
            return
        }

        // Include the trip in PendingIntent identity even when multiple exits are pending.
        val uri = Uri.parse("kerb://trip/$tripId")
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(context, id,
            Intent(context, MainActivity::class.java).apply {
                action = if (entering) ACTION_ADD_REMINDER else ACTION_VIEW_LIST
                data = uri
                this.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }, flags)
        val dismiss = PendingIntent.getBroadcast(context, id,
            Intent(context, DismissReceiver::class.java).apply {
                data = uri
                putExtra("notification", id)
            }, flags)
        val notification = NotificationCompat.Builder(context, channel)
            .setContentTitle(if (entering) "Trip started" else "Check your reminders")
            .setContentText(if (entering) "Need to set a reminder?" else "You have unfinished items from this trip.")
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, if (entering) "Add reminder" else "View list", open)
            .addAction(0, if (entering) "Not now" else "Dismiss", dismiss)
            .build()
        try {
            manager.notify(tripId, id, notification)
            preferences.record(Event.ALERT_POSTED)
        } catch (_: SecurityException) {
            preferences.record(Event.ALERT_BLOCKED)
        }
    }
}

class DismissReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tag = intent.data?.lastPathSegment ?: return
        val id = intent.getIntExtra("notification", -1)
        context.getSystemService(NotificationManager::class.java).cancel(tag, id)
    }
}
