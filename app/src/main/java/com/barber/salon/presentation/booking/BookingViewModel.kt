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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BookingViewModel(
    private val firestoreService: FirestoreService = FirestoreService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BookingUiState(
            selectedDate = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date())
        )
    )
    val uiState: StateFlow<BookingUiState> = _uiState.asStateFlow()

    init {
        listenToAppointments()
        listenToClosedDays()
        listenToBlockedSlots()
    }

    private fun listenToAppointments() {
        firestoreService.listenToAppointments { appointments ->
            _uiState.update { it.copy(appointments = appointments, isLoading = false) }
        }
    }

    private fun listenToClosedDays() {
        firestoreService.listenToClosedDays { closedDays ->
            _uiState.update { it.copy(closedDays = closedDays) }
        }
    }

    private fun listenToBlockedSlots() {
        firestoreService.listenToBlockedSlots { blockedSlots ->
            _uiState.update { it.copy(blockedSlots = blockedSlots) }
        }
    }

    fun selectDate(date: String) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun setSelectedDate(date: String) {
        selectDate(date)
    }

    fun setSalonMapsUrl(url: String) {
        _uiState.update { it.copy(salonMapsUrl = url) }
    }

    fun acceptAppointment(appointment: Appointment) {
        viewModelScope.launch {
            firestoreService.updateAppointmentStatus(
                appointmentId = appointment.id,
                status = AppointmentStatus.CONFIRMED,
                date = appointment.date,
                timeSlot = appointment.timeSlot
            )
        }
    }

    fun acceptAppointment(appointmentId: String) {
        val appointment = _uiState.value.appointments.find { it.id == appointmentId }
        if (appointment != null) {
            acceptAppointment(appointment)
        } else {
            viewModelScope.launch {
                firestoreService.updateAppointmentStatus(appointmentId, AppointmentStatus.CONFIRMED)
            }
        }
    }

    fun confirmAppointment(appointment: Appointment) {
        acceptAppointment(appointment)
    }

    fun confirmAppointment(appointmentId: String) {
        acceptAppointment(appointmentId)
    }

    fun rejectAppointment(appointment: Appointment) {
        viewModelScope.launch {
            firestoreService.updateAppointmentStatus(
                appointmentId = appointment.id,
                status = AppointmentStatus.REJECTED,
                date = appointment.date,
                timeSlot = appointment.timeSlot
            )
            firestoreService.freePublicSlot(appointment.date, appointment.timeSlot)
        }
    }

    fun rejectAppointment(appointmentId: String) {
        val appointment = _uiState.value.appointments.find { it.id == appointmentId }
        if (appointment != null) {
            rejectAppointment(appointment)
        } else {
            viewModelScope.launch {
                firestoreService.updateAppointmentStatus(appointmentId, AppointmentStatus.REJECTED)
            }
        }
    }

    fun cancelAppointment(appointment: Appointment) {
        viewModelScope.launch {
            firestoreService.updateAppointmentStatus(
                appointmentId = appointment.id,
                status = AppointmentStatus.CANCELLED,
                date = appointment.date,
                timeSlot = appointment.timeSlot
            )
            firestoreService.freePublicSlot(appointment.date, appointment.timeSlot)
        }
    }

    fun cancelAppointment(appointmentId: String) {
        val appointment = _uiState.value.appointments.find { it.id == appointmentId }
        if (appointment != null) {
            cancelAppointment(appointment)
        } else {
            viewModelScope.launch {
                firestoreService.updateAppointmentStatus(appointmentId, AppointmentStatus.CANCELLED)
            }
        }
    }

    fun blockSlot(date: String, timeSlot: String) {
        viewModelScope.launch {
            firestoreService.blockSlot(date, timeSlot)
        }
    }

    fun unblockSlot(date: String, timeSlot: String) {
        viewModelScope.launch {
            firestoreService.unblockSlot(date, timeSlot)
        }
    }

    fun toggleDayClosure(date: String) {
        val isCurrentlyClosed = _uiState.value.closedDays.contains(date)
        toggleDayClosure(date, !isCurrentlyClosed)
    }

    fun toggleDayClosure(date: String, isClosed: Boolean) {
        viewModelScope.launch {
            if (isClosed) {
                firestoreService.closeDay(date)
            } else {
                firestoreService.openDay(date)
            }
        }
    }
}
