package com.barber.salon.presentation.booking

import com.barber.salon.domain.model.Appointment
import java.time.LocalDate

data class BookingUiState(
    val appointments: List<Appointment> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val selectedDate: LocalDate = LocalDate.now(),
    val blockedSlots: List<String> = emptyList(),
    val closedDays: List<String> = emptyList()
) {
    val errorMessage: String? get() = error
    val userMessage: String? get() = message
}
