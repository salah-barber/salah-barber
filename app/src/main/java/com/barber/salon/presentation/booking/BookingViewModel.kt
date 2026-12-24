package com.barber.salon.presentation.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barber.salon.data.remote.FirestoreService
import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BookingViewModel(
    private val firestoreService: FirestoreService = FirestoreService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookingUiState())
    val uiState: StateFlow<BookingUiState> = _uiState.asStateFlow()

    private val allTimeSlots = listOf(
        "10:00", "10:30", "11:00", "11:30",
        "12:00", "12:30", "13:00", "13:30",
        "14:00", "14:30", "15:00", "15:30",
        "16:00", "16:30", "17:00", "17:30",
        "18:00", "18:30", "19:00", "19:30",
        "20:00", "20:30", "21:00", "21:30"
    )

    init {
        loadAppointments()
    }

    fun loadAppointments() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                firestoreService.observeAppointments().collect { appointments ->
                    _uiState.update {
                        it.copy(
                            appointments = appointments,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "فشل في تحميل المواعيد"
                    )
                }
            }
        }
    }

    fun confirmAppointment(appointmentId: String) {
        viewModelScope.launch {
            try {
                firestoreService.updateAppointmentStatus(appointmentId, AppointmentStatus.CONFIRMED)
                _uiState.update { it.copy(userMessage = "تم تأكيد الحجز بنجاح") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun rejectAppointment(appointmentId: String) {
        viewModelScope.launch {
            try {
                firestoreService.updateAppointmentStatus(appointmentId, AppointmentStatus.REJECTED)
                _uiState.update { it.copy(userMessage = "تم رفض الحجز") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            try {
                firestoreService.updateAppointmentStatus(appointmentId, AppointmentStatus.CANCELLED)
                _uiState.update { it.copy(userMessage = "تم إلغاء الحجز") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun blockSlot(date: String, slot: String) {
        viewModelScope.launch {
            try {
                firestoreService.blockSlot(date, slot)
                _uiState.update { it.copy(userMessage = "تم حظر الموعد $slot بنجاح") }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message) }
            }
        }
    }

    fun toggleDayClosure(date: String, isClosed: Boolean) {
        viewModelScope.launch {
            try {
                if (isClosed) {
                    allTimeSlots.forEach { slot ->
                        firestoreService.blockSlot(date, slot)
                    }
                    _uiState.update { it.copy(userMessage = "تم إغلاق يوم $date وحظر كافة المواعيد") }
                } else {
                    _uiState.update { it.copy(userMessage = "تم فتح يوم $date") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "فشل في تحديث إغلاق اليوم") }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(userMessage = null, errorMessage = null) }
    }
}
