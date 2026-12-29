package com.arievscalia.kerb.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.Observer
import com.arievscalia.kerb.data.datastore.KerbPreferences.Event
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import javax.inject.Inject

@AndroidEntryPoint
class CarConnectionService : Service() {
    @Inject lateinit var monitoring: Monitoring
    @Inject lateinit var trips: TripCoordinator

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var car: CarConnection? = null
    private val observer = Observer<Int> { type ->
        val connected = type == CarConnection.CONNECTION_TYPE_PROJECTION
        monitoring.preferences.record(if (connected) Event.CONNECTED else Event.DISCONNECTED)
        connection.update(connected, System.currentTimeMillis())
    }
    private val connection = ConnectionFilter(scope) { connected, at ->
        if (monitoring.preferences.enabled.value) {
            if (connected) trips.connected(at) else trips.disconnected(at)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!monitoring.preferences.enabled.value || !monitoring.allowed()) {
            if (monitoring.preferences.enabled.value) monitoring.failed()
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (car != null) return START_STICKY
        try {
            val notification = NotificationHelper.buildServiceNotification(this)
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NotificationHelper.NOTIF_ID_SERVICE, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(NotificationHelper.NOTIF_ID_SERVICE, notification)
            }
            car = CarConnection(this)
            car?.type?.observeForever(observer)
            monitoring.started()
            return START_STICKY
        } catch (_: SecurityException) {
            monitoring.failed()
        } catch (_: IllegalStateException) {
            monitoring.failed()
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        car?.type?.removeObserver(observer)
        scope.cancel()
        monitoring.stopped()
        super.onDestroy()
    }
}
