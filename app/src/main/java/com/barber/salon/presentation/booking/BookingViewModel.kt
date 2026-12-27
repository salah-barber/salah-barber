package com.barber.salon.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barber.salon.data.remote.FirestoreService
import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BookingUiState(
    val appointments: List<Appointment> = emptyList(),
    val selectedDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()),
    val closedDays: Set<String> = emptySet(),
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

class BookingViewModel(
    private val firestoreService: FirestoreService = FirestoreService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookingUiState())
    val uiState: StateFlow<BookingUiState> = _uiState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    // أوقات عمل محل صلاح العبدالله الرسمية (24 موعد)
    val allSlots = listOf(
        "10:00", "10:30", "11:00", "11:30",
        "12:00", "12:30", "13:00", "13:30",
        "14:00", "14:30", "15:00", "15:30",
        "16:00", "16:30", "17:00", "17:30",
        "18:00", "18:30", "19:00", "19:30",
        "20:00", "20:30", "21:00", "21:30"
    )

    init {
        startListening()
    }

    private fun startListening() {
        _uiState.update { it.copy(isLoading = true) }
        listenerRegistration = firestoreService.listenToAppointments(
            onUpdate = { list ->
                // كشف الأيام المغلقة تلقائياً (اليوم الذي تكون أغلب أوقاته معطلة بـ BLOCKED)
                val closedDaysDetected = list.filter { it.status == AppointmentStatus.BLOCKED }
                    .groupBy { it.date }
                    .filter { it.value.size >= 12 }
                    .keys

                _uiState.update { current ->
                    current.copy(
                        appointments = list,
                        closedDays = closedDaysDetected,
                        isLoading = false
                    )
                }
            },
            onError = { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "خطأ في المزامنة: ${error.localizedMessage}"
                    )
                }
            }
        )
    }

    fun setSelectedDate(date: String) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun acceptAppointment(appointment: Appointment) {
        viewModelScope.launch {
            val success = firestoreService.updateAppointmentStatus(
                appointmentId = appointment.id,
                status = AppointmentStatus.CONFIRMED,
                date = appointment.date,
                timeSlot = appointment.timeSlot
            )
            if (success) {
                _uiState.update { it.copy(userMessage = "تم قبول موعد ${appointment.clientName} بنجاح") }
            } else {
                _uiState.update { it.copy(errorMessage = "تعذر قبول الموعد") }
            }
        }
    }

    fun rejectAppointment(appointment: Appointment) {
        viewModelScope.launch {
            val success = firestoreService.updateAppointmentStatus(
                appointmentId = appointment.id,
                status = AppointmentStatus.REJECTED,
                date = appointment.date,
                timeSlot = appointment.timeSlot
            )
            if (success) {
                _uiState.update { it.copy(userMessage = "تم رفض الموعد وأصبح الوقت متاحاً في الموقع مجدداً") }
            } else {
                _uiState.update { it.copy(errorMessage = "تعذر رفض الموعد") }
            }
        }
    }

    fun cancelAppointment(appointment: Appointment) {
        viewModelScope.launch {
            val success = firestoreService.updateAppointmentStatus(
                appointmentId = appointment.id,
                status = AppointmentStatus.CANCELLED,
                date = appointment.date,
                timeSlot = appointment.timeSlot
            )
            if (success) {
                _uiState.update { it.copy(userMessage = "تم إلغاء الموعد وتحرير الوقت في الموقع") }
            } else {
                _uiState.update { it.copy(errorMessage = "تعذر إلغاء الموعد") }
            }
        }
    }

    fun blockSlot(date: String, timeSlot: String) {
        viewModelScope.launch {
            val success = firestoreService.blockSlot(date, timeSlot)
            if (success) {
                _uiState.update { it.copy(userMessage = "تم تعطيل موعد الساعة $timeSlot في الموقع") }
            } else {
                _uiState.update { it.copy(errorMessage = "تعذر تعطيل الموعد") }
            }
        }
    }

    fun unblockSlot(date: String, timeSlot: String) {
        viewModelScope.launch {
            val success = firestoreService.unblockSlot(date, timeSlot)
            if (success) {
                _uiState.update { it.copy(userMessage = "تم إلغاء الحظر وأصبح موعد $timeSlot متاحاً في الموقع") }
            } else {
                _uiState.update { it.copy(errorMessage = "تعذر إلغاء الحظر") }
            }
        }
    }

    fun toggleDayClosure(date: String) {
        viewModelScope.launch {
            val isCurrentlyClosed = _uiState.value.closedDays.contains(date)
            _uiState.update { it.copy(isLoading = true) }

            if (isCurrentlyClosed) {
                // إعادة فتح اليوم وفك حظر الأوقات
                val success = firestoreService.reopenEntireDay(date, allSlots)
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        closedDays = current.closedDays - date,
                        userMessage = if (success) "تم إعادة فتح يوم $date وفتح جميع الأوقات في الموقع" else null,
                        errorMessage = if (!success) "تعذر إعادة فتح اليوم" else null
                    )
                }
            } else {
                // إغلاق اليوم بالكامل وحظر أوقاته
                val success = firestoreService.closeEntireDay(date, allSlots, _uiState.value.appointments)
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        closedDays = current.closedDays + date,
                        userMessage = if (success) "تم إغلاق يوم $date بالكامل وحظر الحجز فيه" else null,
                        errorMessage = if (!success) "تعذر إغلاق اليوم" else null
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(userMessage = null, errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        listenerRegistration?.remove()
    }
}
