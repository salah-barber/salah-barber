package com.barber.salon.presentation.owner.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barber.salon.domain.model.AppointmentStatus
import com.barber.salon.presentation.booking.BookingUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    state: BookingUiState,
    onSelectDate: (String) -> Unit,
    onToggleDayClosure: (String) -> Unit,
    onBlockSlot: (String, String) -> Unit,
    onUnblockSlot: (String, String) -> Unit,
    onClearMessages: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val isDayClosed = state.closedDays.contains(state.selectedDate)
    val appointmentsMap = state.appointmentsForSelectedDate.associateBy { it.timeSlot }

    val bookingUrl = "https://salah-barber.github.io/salah-barber/"

    val allSlots = listOf(
        "10:00", "10:30", "11:00", "11:30",
        "12:00", "12:30", "13:00", "13:30",
        "14:00", "14:30", "15:00", "15:30",
        "16:00", "16:30", "17:00", "17:30",
        "18:00", "18:30", "19:00", "19:30",
        "20:00", "20:30", "21:00", "21:30"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "إعدادات الصالون وموقع الحجز",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // بطاقة رابط موقع الحجز الخاص بالزبائن
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "🌐 رابط حجز المواعيد للزبائن",
                    color = Color(0xFFF59E0B),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = bookingUrl,
                    color = Color(0xFF38BDF8),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val shareText = "احجز موعدك الآن في محل صلاح العبدالله للحلاقة بكل سهولة وبدون انتظار عبر الرابط التالي:\n$bookingUrl"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة رابط الحجز عبر"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(18.dp))
                        Text(
                            text = " مشاركة الرابط",
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(bookingUrl))
                            Toast.makeText(context, "تم نسخ رابط الموقع بنجاح!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text(
                            text = " نسخ الرابط",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // رسائل التنبيهات
        if (state.userMessage != null || state.errorMessage != null) {
            val isError = state.errorMessage != null
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isError) Color(0x33EF4444) else Color(0x3310B981)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.errorMessage ?: state.userMessage ?: "",
                        color = if (isError) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onClearMessages,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("تم", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }

        // اختيار التاريخ
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
                    val cal = Calendar.getInstance().apply {
                        time = sdf.parse(state.selectedDate) ?: Date()
                        add(Calendar.DAY_OF_YEAR, -1)
                    }
                    onSelectDate(sdf.format(cal.time))
                }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "اليوم السابق", tint = Color.White)
                }

                Text(
                    text = state.selectedDate,
                    color = Color(0xFFF59E0B),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                IconButton(onClick = {
                    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
                    val cal = Calendar.getInstance().apply {
                        time = sdf.parse(state.selectedDate) ?: Date()
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                    onSelectDate(sdf.format(cal.time))
                }) {
                    Icon(Icons.Default.ArrowForward, contentDescription = "اليوم التالي", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // بطاقة إغلاق/فتح اليوم الكامل
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isDayClosed) Color(0xFF450A0A) else Color(0xFF064E3B)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isDayClosed) "⚠️ هذا اليوم مغلق بالكامل (عطلة)" else "✅ هذا اليوم متاح لاستقبال الحجوزات",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isDayClosed)
                        "تم حظر جميع أوقات هذا اليوم في الموقع الإلكتروني."
                    else
                        "يمكن للزبائن حجز أي وقت متاح خلال هذا اليوم من الموقع.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { onToggleDayClosure(state.selectedDate) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDayClosed) Color(0xFF10B981) else Color(0xFFEF4444)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = if (isDayClosed) "إعادة فتح اليوم واستقبال الحجوزات" else "إغلاق هذا اليوم بالكامل (عطلة)",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // التحكم بالمواعيد الفردية
        Text(
            text = "التحكم بالمواعيد الفردية ليوم ${state.selectedDate}",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.height(420.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(allSlots) { slot ->
                val appt = appointmentsMap[slot]
                val isBookedByClient = appt != null && (appt.status == AppointmentStatus.CONFIRMED || appt.status == AppointmentStatus.PENDING)
                val isBlocked = appt != null && appt.status == AppointmentStatus.BLOCKED

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when {
                            isBookedByClient -> Color(0xFF1E3A8A)
                            isBlocked -> Color(0xFF334155)
                            else -> Color(0xFF1E293B)
                        }
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = slot,
                            color = Color(0xFFF59E0B),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = when {
                                isBookedByClient -> "محجوز (${appt?.clientName ?: ""})"
                                isBlocked -> "معطّل يدوياً"
                                else -> "متاح للحجز"
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        if (!isBookedByClient) {
                            Button(
                                onClick = {
                                    if (isBlocked) {
                                        onUnblockSlot(state.selectedDate, slot)
                                    } else {
                                        onBlockSlot(state.selectedDate, slot)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isBlocked) Color(0xFF10B981) else Color(0xFFDC2626)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().height(32.dp)
                            ) {
                                Text(
                                    text = if (isBlocked) "تفعيل الوقت" else "تعطيل الوقت",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
