package com.arievscalia.kerb.ui.feature.reminder

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arievscalia.kerb.data.repository.TripRepository
import kotlinx.coroutines.launch

@Composable
fun NotificationSheet(trips: TripRepository, id: String, add: Boolean, dismiss: () -> Unit) {
    key(id, add) {
        if (add) {
            AddReminderSheet(tripId = id, onDismiss = dismiss)
        } else {
            val scope = rememberCoroutineScope()
            val reminders by remember(id) { trips.getRemindersForTrip(id) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            AlertDialog(
                onDismissRequest = dismiss,
                title = { Text("Trip checklist") },
                text = {
                    LazyColumn {
                        if (reminders.isEmpty()) item { Text("No reminders for this trip.") }
                        items(reminders, key = { it.id }) { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(item.isComplete, onCheckedChange = { checked ->
                                    scope.launch { trips.setReminderComplete(item.id, checked) }
                                })
                                Text(item.text)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = dismiss) { Text("Done") } }
            )
        }
    }
}
