package com.arievscalia.kerb.ui.feature.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arievscalia.kerb.service.Monitoring
import com.arievscalia.kerb.service.TripCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class MonitoringViewModel @Inject constructor(
    val monitor: Monitoring,
    private val trips: TripCoordinator
) : ViewModel() {
    fun disable() {
        monitor.disable()
        trips.disconnected(System.currentTimeMillis(), userStopped = true)
    }
}

@Composable
fun MonitoringPanel(hasActiveTrip: Boolean, model: MonitoringViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val monitor = model.monitor
    val prefs = monitor.preferences
    val enabled by prefs.enabled.collectAsStateWithLifecycle()
    val status by monitor.status.collectAsStateWithLifecycle()
    var showLog by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { monitor.resumeIfEnabled() }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Android Auto monitoring", style = MaterialTheme.typography.titleSmall)
            Text(when (status) {
                Monitoring.Status.OFF -> "Off · Enable to detect trips and get reminders"
                Monitoring.Status.STARTING -> "Starting…"
                Monitoring.Status.RUNNING -> "Monitoring in the background"
                Monitoring.Status.BLOCKED -> "Paused · Check notifications and nearby device access"
                Monitoring.Status.FAILED -> "Monitoring could not start"
            }, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = enabled, onCheckedChange = { value ->
            if (!value) model.disable()
            else {
                prefs.enable(true)
                val missing = monitor.missingPermissions()
                if (missing.isEmpty()) monitor.resumeIfEnabled()
                else permissions.launch(missing.toTypedArray())
            }
        })
    }
    Row {
        if (!enabled && hasActiveTrip) {
            TextButton(onClick = model::disable) { Text("Close previous trip") }
        }
        if (status == Monitoring.Status.BLOCKED) {
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")))
            }) { Text("App settings") }
        }
        if (enabled && (status == Monitoring.Status.FAILED || status == Monitoring.Status.OFF)) {
            TextButton(onClick = monitor::resumeIfEnabled) { Text("Retry") }
        }
        TextButton(onClick = { showLog = true }) { Text("Diagnostics") }
    }

    if (showLog) {
        var logging by remember { mutableStateOf(prefs.diagnostics) }
        AlertDialog(
            onDismissRequest = { showLog = false },
            title = { Text("Local diagnostics") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Keep up to 50 timestamps and event names on this phone. Turning this off clears them.")
                    Switch(checked = logging, onCheckedChange = {
                        prefs.diagnostics = it
                        logging = it
                    })
                    if (logging) Text(prefs.events().ifBlank { "No events yet" },
                        style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showLog = false }) { Text("Done") } }
        )
    }
}
