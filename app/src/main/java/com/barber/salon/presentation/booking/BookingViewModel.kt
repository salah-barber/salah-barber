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

class BookingViewModel(
    private val firestoreService: FirestoreService
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookingUiState())
    val uiState: StateFlow<BookingUiState> = _uiState.asStateFlow()

    init {
        observeAppointments()
    }

    private fun observeAppointments() {
        viewModelScope.launch {
            firestoreService.observeAppointments().collect { appointments ->
                val sorted = appointments.sortedWith(
                    compareBy<Appointment> { it.date }.thenBy { it.timeSlot }
                )
                _uiState.update { current ->
                    val selected = current.selectedDate
                    current.copy(
                        appointments = sorted,
                        pendingRequests = sorted.filter {
                            it.status == AppointmentStatus.PENDING
                        },
                        appointmentsForSelectedDate = sorted
                            .filter {
                                it.date == selected &&
                                    it.status != AppointmentStatus.REJECTED &&
                                    it.status != AppointmentStatus.CANCELLED
                            }
                            .sortedBy { it.timeSlot },
                        isLoading = false
                    )
                }
            }
        }
    }

    fun selectDate(date: String) {
        _uiState.update { current ->
            current.copy(
                selectedDate = date,
                appointmentsForSelectedDate = current.appointments
                    .filter {
                        it.date == date &&
                            it.status != AppointmentStatus.REJECTED &&
                            it.status != AppointmentStatus.CANCELLED
                    }
                    .sortedBy { it.timeSlot }
            )
        }
    }

    fun confirmAppointment(appointment: Appointment) {
        updateStatus(appointment, AppointmentStatus.CONFIRMED, "تم تأكيد موعد ${appointment.clientName}")
    }

    fun rejectAppointment(appointment: Appointment) {
        updateStatus(appointment, AppointmentStatus.REJECTED, "تم رفض طلب ${appointment.clientName} وتم تحرير الوقت")
    }

    fun cancelAppointment(appointment: Appointment) {
        updateStatus(appointment, AppointmentStatus.CANCELLED, "تم إلغاء موعد ${appointment.clientName} وتم تحرير الوقت")
    }

    private fun updateStatus(
        appointment: Appointment,
        status: AppointmentStatus,
        successMessage: String
    ) {
        viewModelScope.launch {
            val result = firestoreService.updateAppointmentStatus(appointment.id, status)
            _uiState.update {
                it.copy(
                    message = if (result.isSuccess) {
                        successMessage
                    } else {
                        "حدث خطأ: ${result.exceptionOrNull()?.message ?: "غير معروف"}"
                    }
                )
            }
        }
    }

    fun toggleDayClosure(date: String) {
        _uiState.update { current ->
            val wasClosed = date in current.closedDays
            val newSet = if (wasClosed) current.closedDays - date else current.closedDays + date
            current.copy(
                closedDays = newSet,
                message = if (wasClosed) "تم فتح يوم $date" else "تم إغلاق يوم $date"
            )
        }
    }

    fun toggleBlockSlot(date: String, timeSlot: String) {
        val alreadyBlocked = _uiState.value.appointments.any {
            it.date == date && it.timeSlot == timeSlot && it.status == AppointmentStatus.BLOCKED
        }
        if (alreadyBlocked) {
            _uiState.update { it.copy(message = "هذا الوقت محجوب مسبقاً") }
            return
        }
        viewModelScope.launch {
            val result = firestoreService.blockSlot(date, timeSlot)
            _uiState.update {
                it.copy(
                    message = if (result.isSuccess) {
                        "تم حجب الوقت $timeSlot في $date"
                    } else {
                        "حدث خطأ في الحجب: ${result.exceptionOrNull()?.message ?: "غير معروف"}"
                    }
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(message = null) }
    }
}
