package com.barber.salon.presentation.booking

import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus

data class BookingUiState(
    val selectedDate: String = "",
    val appointments: List<Appointment> = emptyList(),
    val closedDays: List<String> = emptyList(),
    val blockedSlots: List<String> = emptyList(),
    val isLoading: Boolean = true,
    val salonMapsUrl: String = "",
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val pendingRequests: List<Appointment>
        get() = appointments.filter { it.status == AppointmentStatus.PENDING }

    val appointmentsForSelectedDate: List<Appointment>
        get() = appointments.filter { it.date == selectedDate }
}
