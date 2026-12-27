package com.barber.salon

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.barber.salon.domain.model.Appointment
import com.barber.salon.presentation.booking.BookingViewModel
import com.barber.salon.presentation.owner.pending.PendingRequestsScreen
import com.barber.salon.presentation.owner.settings.SettingsScreen
import com.barber.salon.presentation.owner.today.TodayScheduleScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. طلب إذن الإشعارات في أندرويد 13 وأحدث
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }

        // 2. تشغيل الخدمة الأمامية لتلقي تنبيهات الحجوزات حتى لو كان التطبيق مغلقاً
        val serviceIntent = Intent(this, BookingForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0F172A)
            ) {
                SalonMainApp()
            }
        }
    }
}

@Composable
fun SalonMainApp(viewModel: BookingViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val navController = rememberNavController()
    val context = LocalContext.current

    // 3. إصلاح منطق التنبيه: يعمل الآن على أول طلب جديد arrive حتى لو لم تكن هناك طلبات سابقة
    var previousPendingCount by remember { mutableIntStateOf(-1) }
    val currentPendingCount = uiState.pendingRequests.size

    LaunchedEffect(currentPendingCount) {
        if (previousPendingCount >= 0 && currentPendingCount > previousPendingCount) {
            playAlertSoundAndVibrate(context)
        }
        previousPendingCount = currentPendingCount
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "pending"

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF1E293B)) {
                NavigationBarItem(
                    selected = currentRoute == "pending",
                    onClick = { navController.navigate("pending") },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.pendingRequests.isNotEmpty()) {
                                    Badge(
                                        containerColor = Color(0xFFF59E0B),
                                        contentColor = Color(0xFF0F172A)
                                    ) {
                                        Text(
                                            text = "${uiState.pendingRequests.size}",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "الطلبات")
                        }
                    },
                    label = { Text("الطلبات") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFF59E0B),
                        selectedTextColor = Color(0xFFF59E0B),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF334155)
                    )
                )

                NavigationBarItem(
                    selected = currentRoute == "schedule",
                    onClick = { navController.navigate("schedule") },
                    icon = { Icon(Icons.Default.CalendarToday, contentDescription = "جدول اليوم") },
                    label = { Text("جدول اليوم") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFF59E0B),
                        selectedTextColor = Color(0xFFF59E0B),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF334155)
                    )
                )

                NavigationBarItem(
                    selected = currentRoute == "settings",
                    onClick = { navController.navigate("settings") },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "الإعدادات") },
                    label = { Text("الإعدادات") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color(0xFFF59E0B),
                        selectedTextColor = Color(0xFFF59E0B),
                        unselectedIconColor = Color(0xFF94A3B8),
                        unselectedTextColor = Color(0xFF94A3B8),
                        indicatorColor = Color(0xFF334155)
                    )
                )
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = "pending",
            modifier = Modifier.padding(paddingValues)
        ) {
            composable("pending") {
                PendingRequestsScreen(
                    state = uiState,
                    onAppointmentClick = { },
                    onConfirmAppointment = { appointment ->
                        viewModel.acceptAppointment(appointment)
                        sendWhatsAppConfirmation(context, appointment)
                    },
                    onRejectAppointment = { appointment ->
                        viewModel.rejectAppointment(appointment)
                    },
                    onSendLocation = { appointment ->
                        sendSalonLocation(context, appointment)
                    },
                    onClearMessages = { viewModel.clearMessages() }
                )
            }

            composable("schedule") {
                TodayScheduleScreen(
                    state = uiState,
                    onDateSelected = { date -> viewModel.setSelectedDate(date) },
                    onCancelAppointment = { appointment -> viewModel.cancelAppointment(appointment) }
                )
            }

            composable("settings") {
                SettingsScreen(
                    state = uiState,
                    onSelectDate = { date -> viewModel.setSelectedDate(date) },
                    onToggleDayClosure = { date -> viewModel.toggleDayClosure(date) },
                    onBlockSlot = { date, slot -> viewModel.blockSlot(date, slot) },
                    onUnblockSlot = { date, slot -> viewModel.unblockSlot(date, slot) },
                    onClearMessages = { viewModel.clearMessages() }
                )
            }
        }
    }
}

private fun playAlertSoundAndVibrate(context: Context) {
    try {
        val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        RingtoneManager.getRingtone(context, notificationUri)?.play()

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600), -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 600, 300, 600), -1)
        }
    } catch (e: Exception) {
        // تجاهل أي استثناء
    }
}

private fun openWhatsApp(context: Context, phone: String, message: String) {
    val cleanPhone = phone.replace("+", "").replace(" ", "").replace("-", "").trim()
    val encodedMsg = Uri.encode(message)
    val url = if (cleanPhone.isNotEmpty()) {
        "https://wa.me/$cleanPhone?text=$encodedMsg"
    } else {
        "https://wa.me/?text=$encodedMsg"
    }

    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(shareIntent, "إرسال عبر"))
    }
}

private fun sendWhatsAppConfirmation(context: Context, appointment: Appointment) {
    val message = "مرحباً بك أخي ${appointment.clientName}، تم تأكيد موعدك في محل صلاح Abdالله للحلاقة يوم ${appointment.date} الساعة ${appointment.timeSlot}. أهلاً وسهلاً بك!"
    openWhatsApp(context, appointment.clientPhone, message)
}

private fun sendSalonLocation(context: Context, appointment: Appointment) {
    val query = Uri.encode("محل صلاح Abdالله للحلاقة")
    val mapsUrl = "https://www.google.com/maps/search/?api=1&query=$query"
    val message = "أخي ${appointment.clientName}، هذا موقع محل صلاح Abdالله للحلاقة على الخريطة:\n$mapsUrl"
    openWhatsApp(context, appointment.clientPhone, message)
}
