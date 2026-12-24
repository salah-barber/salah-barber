package com.barber.salon.presentation.booking

import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class BookingUiState(
    val appointments: List<Appointment> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val selectedDate: String = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
    val closedDays: List<String> = emptyList()
) {
    val pendingRequests: List<Appointment>
        get() = appointments.filter { it.status == AppointmentStatus.PENDING }

    val appointmentsForSelectedDate: List<Appointment>
        get() = appointments.filter { it.date == selectedDate }

    val errorMessage: String? get() = error
    val userMessage: String? get() = message
}
