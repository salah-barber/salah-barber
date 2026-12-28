package com.barber.salon.presentation.booking

import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BookingUiState(
    val appointments: List<Appointment> = emptyList(),
    val selectedDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()),
    val closedDays: Set<String> = emptySet(),
    val salonMapsUrl: String = "",
    val isLoading: Boolean = false,
    val userMessage: String? = null,
    val errorMessage: String? = null
) {
    val pendingRequests: List<Appointment>
        get() = appointments.filter { it.status == AppointmentStatus.PENDING }
            .sortedWith(compareBy({ it.date }, { it.timeSlot }))

    val appointmentsForSelectedDate: List<Appointment>
        get() = appointments.filter { it.date == selectedDate }
            .sortedBy { it.timeSlot }
}
