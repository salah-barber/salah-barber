package com.barber.salon

import android.Manifest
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
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.barber.salon.domain.model.Appointment
import com.barber.salon.presentation.booking.BookingViewModel
import com.barber.salon.presentation.owner.DayAgendaScreen
import com.barber.salon.presentation.owner.PendingRequestsScreen
import com.barber.salon.presentation.owner.detail.AppointmentDetailScreen
import com.barber.salon.presentation.owner.settings.SettingsScreen
import com.barber.salon.ui.theme.BarberSalonTheme
import com.google.firebase.auth.FirebaseAuth

private const val BOOKING_WEBSITE_URL = "https://salah-barber.github.io/salah-barber/"

private object NavRoutes {
    const val PENDING_REQUESTS = "pending_requests"
    const val DAY_AGENDA = "day_agenda"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{appointmentId}"
}

class MainActivity : ComponentActivity() {

    private val viewModel: BookingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // طلب صلاحية الإشعارات على Android 13 وما بعده
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        // تشغيل خدمة التنبيهات الخلفية بأمان
        startBookingService()

        setContent {
            BarberSalonTheme {
                MainContent(
                    viewModel = viewModel,
                    onShareWebsite = { shareBookingWebsite() },
                    onSendWhatsApp = { phone, message -> openWhatsApp(phone, message) },
                    onLogout = { performLogout() }
                )
            }
        }
    }

    private fun startBookingService() {
        try {
            val serviceClass = try {
                Class.forName("com.barber.salon.service.BookingForegroundService")
            } catch (e: Exception) {
                try {
                    Class.forName("com.barber.salon.services.BookingForegroundService")
                } catch (e2: Exception) {
                    Class.forName("com.barber.salon.BookingForegroundService")
                }
            }
            val serviceIntent = Intent(this, serviceClass)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(this, serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun shareBookingWebsite() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_SUBJECT,
                "رابط حجز موعد - محل صلاح العبدالله للحلاقة"
            )
            putExtra(
                Intent.EXTRA_TEXT,
                "مرحباً بك! يمكنك حجز موعدك مباشرة لدى محل صلاح العبدالله للحلاقة عبر الرابط التالي:\n$BOOKING_WEBSITE_URL"
            )
        }
        startActivity(Intent.createChooser(shareIntent, "مشاركة رابط موقع الحجز"))
    }

    private fun openWhatsApp(phone: String, message: String) {
        try {
            val cleanPhone = phone.replace("+", "").replace(" ", "").replace("-", "").trim()
            val encodedMessage = Uri.encode(message)
            val url = "https://wa.me/$cleanPhone?text=$encodedMessage"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (e: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            startActivity(Intent.createChooser(shareIntent, "إرسال رسالة التأكيد"))
        }
    }

    private fun performLogout() {
        FirebaseAuth.getInstance().signOut()
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(launchIntent)
        }
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    viewModel: BookingViewModel,
    onShareWebsite: () -> Unit,
    onSendWhatsApp: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination?.route
    val context = LocalContext.current

    // تشغيل الصوت والاهتزاز الفوري عند وصول طلب حجز جديد
    var previousPendingCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.pendingRequests.size) {
        val currentCount = state.pendingRequests.size
        if (previousPendingCount >= 0 && currentCount > previousPendingCount) {
            try {
                val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, notificationUri)
                ringtone?.play()

                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                    vibratorManager.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(500)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        previousPendingCount = currentCount
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "محل صلاح العبدالله للحلاقة",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(
                        onClick = onShareWebsite
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "مشاركة رابط موقع الحجز",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentDestination == NavRoutes.PENDING_REQUESTS,
                    onClick = {
                        if (currentDestination != NavRoutes.PENDING_REQUESTS) {
                            navController.navigate(NavRoutes.PENDING_REQUESTS) {
                                popUpTo(NavRoutes.PENDING_REQUESTS) { inclusive = true }
                            }
                        }
                    },
                    icon = {
                        val count = state.pendingRequests.size
                        if (count > 0) {
                            BadgedBox(
                                badge = {
                                    Badge {
                                        Text(text = count.toString())
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "الطلبات")
                            }
                        } else {
                            Icon(Icons.Default.Notifications, contentDescription = "الطلبات")
                        }
                    },
                    label = { Text("الطلبات") }
                )

                NavigationBarItem(
                    selected = currentDestination == NavRoutes.DAY_AGENDA,
                    onClick = {
                        if (currentDestination != NavRoutes.DAY_AGENDA) {
                            navController.navigate(NavRoutes.DAY_AGENDA) {
                                popUpTo(NavRoutes.PENDING_REQUESTS)
                            }
                        }
                    },
                    icon = {
                        Icon(Icons.Default.DateRange, contentDescription = "الأجندة")
                    },
                    label = { Text("الأجندة") }
                )

                NavigationBarItem(
                    selected = currentDestination == NavRoutes.SETTINGS,
                    onClick = {
                        if (currentDestination != NavRoutes.SETTINGS) {
                            navController.navigate(NavRoutes.SETTINGS) {
                                popUpTo(NavRoutes.PENDING_REQUESTS)
                            }
                        }
                    },
                    icon = {
                        Icon(Icons.Default.Settings, contentDescription = "الإعدادات")
                    },
                    label = { Text("الإعدادات") }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = NavRoutes.PENDING_REQUESTS,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(NavRoutes.PENDING_REQUESTS) {
                PendingRequestsScreen(
                    state = state,
                    onConfirmAppointment = { appointment: Appointment ->
                        viewModel.confirmAppointment(appointment.id)
                        val confirmMessage = "أهلاً بك أخي ${appointment.clientName}، تم تأكيد حجزك في محل صلاح العبدالله للحلاقة ليوم ${appointment.date} الساعة ${appointment.timeSlot}. بانتظار تشريفك لنا!"
                        onSendWhatsApp(appointment.clientPhone, confirmMessage)
                    },
                    onRejectAppointment = { appointment: Appointment ->
                        viewModel.rejectAppointment(appointment.id)
                        Toast.makeText(context, "تم رفض الطلب وإعادة إتاحة الموعد للزبائن", Toast.LENGTH_SHORT).show()
                    },
                    onAppointmentClick = { appointmentId: String ->
                        navController.navigate("detail/$appointmentId")
                    },
                    onSendWhatsApp = onSendWhatsApp,
                    onShareWebsite = onShareWebsite
                )
            }

            composable(NavRoutes.DAY_AGENDA) {
                DayAgendaScreen(
                    state = state,
                    onDateSelected = { date: String ->
                        viewModel.selectDate(date)
                    },
                    onAppointmentClick = { appointmentId: String ->
                        navController.navigate("detail/$appointmentId")
                    },
                    onBlockSlot = { date: String, timeSlot: String ->
                        viewModel.blockSlot(date, timeSlot)
                    },
                    onUnblockSlot = { date: String, timeSlot: String ->
                        viewModel.unblockSlot(date, timeSlot)
                    },
                    onCancelAppointment = { appointment: Appointment ->
                        viewModel.cancelAppointment(appointment.id)
                    }
                )
            }

            composable(NavRoutes.SETTINGS) {
                SettingsScreen(
                    state = state,
                    onToggleDayClosure = { date: String, _ ->
                        viewModel.toggleDayClosure(date)
                    },
                    onUpdateSalonMapsUrl = { url: String ->
                        viewModel.setSalonMapsUrl(url)
                    },
                    onShareWebsite = onShareWebsite,
                    onLogout = onLogout
                )
            }

            composable(
                route = NavRoutes.DETAIL,
                arguments = listOf(navArgument("appointmentId") { type = NavType.StringType })
            ) { backStackEntry ->
                val appointmentId = backStackEntry.arguments?.getString("appointmentId") ?: ""
                val appointment = state.appointments.find { it.id == appointmentId }

                if (appointment != null) {
                    AppointmentDetailScreen(
                        appointment = appointment,
                        onBackClick = { navController.popBackStack() },
                        onConfirmClick = {
                            viewModel.confirmAppointment(appointment.id)
                            val confirmMessage = "أهلاً بك أخي ${appointment.clientName}، تم تأكيد حجزك في محل صلاح العبدالله للحلاقة ليوم ${appointment.date} الساعة ${appointment.timeSlot}. بانتظار تشريفك لنا!"
                            onSendWhatsApp(appointment.clientPhone, confirmMessage)
                            navController.popBackStack()
                        },
                        onRejectClick = {
                            viewModel.rejectAppointment(appointment.id)
                            navController.popBackStack()
                        },
                        onCancelClick = {
                            viewModel.cancelAppointment(appointment.id)
                            navController.popBackStack()
                        }
                    )
                } else {
                    LaunchedEffect(appointmentId) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}
