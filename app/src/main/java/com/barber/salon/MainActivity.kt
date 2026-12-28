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
import com.barber.salon.presentation.auth.LoginActivity
import com.barber.salon.presentation.booking.BookingViewModel
import com.barber.salon.presentation.navigation.Screen
import com.barber.salon.presentation.owner.agenda.DayAgendaScreen
import com.barber.salon.presentation.owner.detail.AppointmentDetailScreen
import com.barber.salon.presentation.owner.requests.PendingRequestsScreen
import com.barber.salon.presentation.owner.settings.SettingsScreen
import com.barber.salon.service.BookingForegroundService
import com.barber.salon.ui.theme.BarberSalonTheme
import com.google.firebase.auth.FirebaseAuth

private const val BOOKING_WEBSITE_URL = "https://salah-barber.github.io/salah-barber/"

class MainActivity : ComponentActivity() {

    private val viewModel: BookingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // التحقق من صلاحية الإشعارات على نظام Android 13 وما بعده
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        // تشغيل خدمة الاستماع للتنبيهات الفورية في الخلفية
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
        val serviceIntent = Intent(this, BookingForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            startService(serviceIntent)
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
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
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

    // تشغيل الصوت والاهتزاز الفوري داخل التطبيق عند وصول حجز معلق جديد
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
                    selected = currentDestination == Screen.PendingRequests.route,
                    onClick = {
                        if (currentDestination != Screen.PendingRequests.route) {
                            navController.navigate(Screen.PendingRequests.route) {
                                popUpTo(Screen.PendingRequests.route) { inclusive = true }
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
                    selected = currentDestination == Screen.DayAgenda.route,
                    onClick = {
                        if (currentDestination != Screen.DayAgenda.route) {
                            navController.navigate(Screen.DayAgenda.route) {
                                popUpTo(Screen.PendingRequests.route)
                            }
                        }
                    },
                    icon = {
                        Icon(Icons.Default.DateRange, contentDescription = "الأجندة")
                    },
                    label = { Text("الأجندة") }
                )

                NavigationBarItem(
                    selected = currentDestination == Screen.Settings.route,
                    onClick = {
                        if (currentDestination != Screen.Settings.route) {
                            navController.navigate(Screen.Settings.route) {
                                popUpTo(Screen.PendingRequests.route)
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
            startDestination = Screen.PendingRequests.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.PendingRequests.route) {
                PendingRequestsScreen(
                    state = state,
                    onConfirmAppointment = { appointment ->
                        viewModel.confirmAppointment(appointment.id)
                        val confirmMessage = "أهلاً بك أخي ${appointment.clientName}، تم تأكيد حجزك في محل صلاح العبدالله للحلاقة ليوم ${appointment.date} الساعة ${appointment.timeSlot}. بانتظار تشريفك لنا!"
                        onSendWhatsApp(appointment.clientPhone, confirmMessage)
                    },
                    onRejectAppointment = { appointment ->
                        viewModel.rejectAppointment(appointment.id)
                        Toast.makeText(context, "تم رفض الطلب وإعادة إتاحة الموعد للزبائن", Toast.LENGTH_SHORT).show()
                    },
                    onAppointmentClick = { appointmentId ->
                        navController.navigate("detail/$appointmentId")
                    },
                    onSendWhatsApp = onSendWhatsApp,
                    onShareWebsite = onShareWebsite
                )
            }

            composable(Screen.DayAgenda.route) {
                DayAgendaScreen(
                    state = state,
                    onDateSelected = { date ->
                        viewModel.selectDate(date)
                    },
                    onAppointmentClick = { appointmentId ->
                        navController.navigate("detail/$appointmentId")
                    },
                    onBlockSlot = { date, timeSlot ->
                        viewModel.blockSlot(date, timeSlot)
                    },
                    onUnblockSlot = { date, timeSlot ->
                        viewModel.unblockSlot(date, timeSlot)
                    },
                    onCancelAppointment = { appointment ->
                        viewModel.cancelAppointment(appointment.id)
                    }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    state = state,
                    onToggleDayClosure = { date, isClosed ->
                        viewModel.toggleDayClosure(date, isClosed)
                    },
                    onUpdateSalonMapsUrl = { url ->
                        viewModel.setSalonMapsUrl(url)
                    },
                    onShareWebsite = onShareWebsite,
                    onLogout = onLogout
                )
            }

            composable(
                route = "detail/{appointmentId}",
                arguments = listOf(navArgument("appointmentId") { type = NavType.StringType })
            ) { backStackEntry ->
                val appointmentId = backStackEntry.arguments?.getString("appointmentId") ?: ""
                AppointmentDetailScreen(
                    appointmentId = appointmentId,
                    viewModel = viewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onSendWhatsApp = onSendWhatsApp
                )
            }
        }
    }
}
