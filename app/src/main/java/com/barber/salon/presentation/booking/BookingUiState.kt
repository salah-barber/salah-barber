package com.barber.salon.presentation.booking

import com.barber.salon.domain.model.Appointment
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class BookingUiState(
    val appointments: List<Appointment> = emptyList(),
    val selectedDate: String = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
    val pendingRequests: List<Appointment> = emptyList(),
    val appointmentsForSelectedDate: List<Appointment> = emptyList(),
    val isLoading: Boolean = true,
    val message: String? = null,
    val closedDays: Set<String> = emptySet()
)
