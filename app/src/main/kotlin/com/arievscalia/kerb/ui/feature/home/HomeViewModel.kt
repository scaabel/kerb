package com.arievscalia.kerb.ui.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arievscalia.kerb.data.db.ReminderEntity
import com.arievscalia.kerb.data.repository.TripRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val tripId: String? = null,
    val connectedAt: Long? = null,
    val reminders: List<ReminderEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val tripRepository: TripRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = tripRepository.observeActiveTrip()
        .flatMapLatest { trip ->
            if (trip == null) flowOf(HomeUiState())
            else tripRepository.getRemindersForTrip(trip.id).map { reminders ->
                HomeUiState(trip.id, trip.connectedAt, reminders)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    fun setReminderComplete(reminderId: String, isComplete: Boolean) {
        viewModelScope.launch {
            tripRepository.setReminderComplete(reminderId, isComplete)
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            tripRepository.deleteReminder(reminderId)
        }
    }
}
