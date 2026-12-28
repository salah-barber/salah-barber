package com.barber.salon.presentation.agenda

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import com.barber.salon.presentation.booking.BookingUiState
import java.text.SimpleDateFormat
import java.util.*

private val ALL_TIME_SLOTS = listOf(
    "10:00", "10:30", "11:00", "11:30",
    "12:00", "12:30", "13:00", "13:30",
    "14:00", "14:30", "15:00", "15:30",
    "16:00", "16:30", "17:00", "17:30",
    "18:00", "18:30", "19:00", "19:30",
    "20:00", "20:30", "21:00", "21:30"
)

private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayAgendaScreen(
    state: BookingUiState,
    onDateSelected: (String) -> Unit,
    onAppointmentClick: (String) -> Unit,
    onBlockSlot: (String, String) -> Unit,
    onUnblockSlot: (String, String) -> Unit,
    onCancelAppointment: (Appointment) -> Unit
) {
    val context = LocalContext.current
    val currentDate = state.selectedDate

    val isDayClosed = state.closedDays.contains(currentDate)

    // تقويم لاختيار التاريخ يدوياً
    val calendar = Calendar.getInstance()
    try {
        val parsed = DATE_FORMAT.parse(currentDate)
        if (parsed != null) calendar.time = parsed
    } catch (e: Exception) {
        // تجاهل
    }

    val datePickerDialog = remember(currentDate) {
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selectedCal = Calendar.getInstance()
                selectedCal.set(year, month, dayOfMonth)
                onDateSelected(DATE_FORMAT.format(selectedCal.time))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    // تنسيق التاريخ بالعربية للعرض
    val formattedArabicDate = remember(currentDate) {
        try {
            val parsed = DATE_FORMAT.parse(currentDate)
            if (parsed != null) {
                val arabicFormat = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar"))
                arabicFormat.format(parsed)
            } else {
                currentDate
            }
        } catch (e: Exception) {
            currentDate
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "أجندة المواعيد",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = {
                        val today = DATE_FORMAT.format(Date())
                        onDateSelected(today)
                    }) {
                        Icon(
                            imageVector = Icons.Default.Today,
                            contentDescription = "اليوم الحالي"
                        )
                    }
                    IconButton(onClick = { datePickerDialog.show() }) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "اختيار التاريخ"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // شريط التنقل بين الأيام
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        val newDate = shiftDate(currentDate, -1)
                        onDateSelected(newDate)
                    }) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "اليوم السابق"
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formattedArabicDate,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = currentDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = {
                        val newDate = shiftDate(currentDate, 1)
                        onDateSelected(newDate)
                    }) {
                        Icon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = "اليوم التالي"
                        )
                    }
                }
            }

            // تنبيه في حال كان الصالون مغلقاً في هذا اليوم
            if (isDayClosed) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "الصالون مغلق اليوم أمام الحجوزات العامة",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // قائمة الفترات الـ 24 لليوم
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ALL_TIME_SLOTS, key = { it }) { slot ->
                    val slotId = "${currentDate}_$slot"
                    val isBlocked = state.blockedSlots.contains(slotId)

                    val appointment = state.appointmentsForSelectedDate.find {
                        it.timeSlot == slot &&
                                (it.status == AppointmentStatus.CONFIRMED || it.status == AppointmentStatus.PENDING)
                    }

                    when {
                        appointment != null -> {
                            // موعد محجوز (مؤكد أو معلق)
                            val isConfirmed = appointment.status == AppointmentStatus.CONFIRMED
                            ElevatedCard(
                                onClick = { onAppointmentClick(appointment.id) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = if (isConfirmed) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = slot,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                color = if (isConfirmed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                shape = MaterialTheme.shapes.extraSmall
                                            ) {
                                                Text(
                                                    text = if (isConfirmed) "مؤكد" else "معلق",
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = appointment.clientName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = appointment.clientPhone,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { onCancelAppointment(appointment) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        )
                                    ) {
                                        Text("إلغاء", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        isBlocked -> {
                            // فترة محظورة يدوياً من قِبل الحلاق
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = slot,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "محظور / استراحة",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }

                                    Button(
                                        onClick = { onUnblockSlot(currentDate, slot) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary
                                        )
                                    ) {
                                        Text("إتاحة الموعد", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        else -> {
                            // موعد شاغر
                            OutlinedCard(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = slot,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "شاغر",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { onBlockSlot(currentDate, slot) }
                                    ) {
                                        Text("حظر الموعد", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun shiftDate(dateStr: String, days: Int): String {
    return try {
        val cal = Calendar.getInstance()
        val parsed = DATE_FORMAT.parse(dateStr) ?: Date()
        cal.time = parsed
        cal.add(Calendar.DAY_OF_YEAR, days)
        DATE_FORMAT.format(cal.time)
    } catch (e: Exception) {
        DATE_FORMAT.format(Date())
    }
}
