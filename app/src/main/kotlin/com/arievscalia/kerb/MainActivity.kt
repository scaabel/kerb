package com.arievscalia.kerb

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.arievscalia.kerb.data.repository.TripRepository
import com.arievscalia.kerb.service.Monitoring
import com.arievscalia.kerb.service.NotificationHelper
import com.arievscalia.kerb.ui.feature.reminder.NotificationSheet
import com.arievscalia.kerb.ui.navigation.KerbNavGraph
import com.arievscalia.kerb.ui.theme.KerbTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var monitoring: Monitoring
    @Inject lateinit var trips: TripRepository
    private var target by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(if (savedInstanceState == null) intent else
            androidx.core.os.BundleCompat.getParcelable(savedInstanceState, "target", Intent::class.java))
        lifecycleScope.launch { trips.recoverActiveTrip() }
        setContent {
            KerbTheme {
                KerbNavGraph(rememberNavController())
                target?.let { request ->
                    NotificationSheet(
                        trips, requireNotNull(request.data?.lastPathSegment),
                        request.action == NotificationHelper.ACTION_ADD_REMINDER
                    ) { target = null }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        monitoring.resumeIfEnabled()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        target?.let { outState.putParcelable("target", it) }
        super.onSaveInstanceState(outState)
    }

    private fun handle(request: Intent?) {
        val uri = request?.data ?: return
        if (uri.scheme != "kerb" || uri.host != "trip") return
        val id = uri.lastPathSegment ?: return
        if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id) return
        when (request.action) {
            NotificationHelper.ACTION_VIEW_LIST, NotificationHelper.ACTION_ADD_REMINDER -> {
                val entering = request.action == NotificationHelper.ACTION_ADD_REMINDER
                val notificationId = if (entering) NotificationHelper.NOTIF_ID_CONNECT
                    else NotificationHelper.NOTIF_ID_DISCONNECT
                getSystemService(android.app.NotificationManager::class.java).cancel(id, notificationId)
                target = Intent(request.action, uri)
            }
        }
    }
}
