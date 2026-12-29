package com.arievscalia.kerb.ui.feature.reminder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arievscalia.kerb.data.db.ReminderTrigger
import com.arievscalia.kerb.data.repository.TripRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddReminderViewModel @Inject constructor(
    private val tripRepository: TripRepository,
) : ViewModel() {

    fun saveReminder(
        tripId: String,
        text: String,
        trigger: ReminderTrigger,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            onResult(tripRepository.addReminder(tripId, text.trim(), trigger) != null)
        }
    }
}
