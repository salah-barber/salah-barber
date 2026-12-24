package com.barber.salon

import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.barber.salon.data.remote.FirestoreService
import com.barber.salon.presentation.booking.BookingViewModel
import com.barber.salon.presentation.booking.BookingViewModelFactory
import com.barber.salon.presentation.owner.detail.AppointmentDetailScreen
import com.barber.salon.presentation.owner.pending.PendingRequestsScreen
import com.barber.salon.presentation.owner.settings.SettingsScreen
import com.barber.salon.presentation.owner.today.TodayScheduleScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // تهيئة Firebase ببيانات المشروع برمجياً لتجنب الانهيار لعدم وجود google-services.json
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:459031604004:android:barber")
                    .setApiKey("AIzaSyBfB9l7OvDVNb4b8BUwRWCJh6ILs4yLJBw")
                    .setProjectId("barber-salon-6785d")
                    .setStorageBucket("barber-salon-6785d.firebasestorage.app")
                    .setGcmSenderId("459031604004")
                    .build()
                FirebaseApp.initializeApp(this, options)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val firestoreService = FirestoreService()
        setContent {
            BarberSalonTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val bookingViewModel: BookingViewModel = viewModel(
                        factory = BookingViewModelFactory(firestoreService)
                    )
                    SalonAppNavigation(viewModel = bookingViewModel)
                }
            }
        }
    }
}

@Composable
fun BarberSalonTheme(content: @Composable () -> Unit) {
    val darkColors = darkColorScheme(
        primary = Color(0xFFD4AF37),
        onPrimary = Color(0xFF121212),
        primaryContainer = Color(0xFF2A2415),
        onPrimaryContainer = Color(0xFFFFDF9E),
        secondary = Color(0xFFE0A96D),
        onSecondary = Color(0xFF121212),
        background = Color(0xFF121212),
        onBackground = Color(0xFFEDEDED),
        surface = Color(0xFF1E1E1E),
        onSurface = Color(0xFFEDEDED),
        surfaceVariant = Color(0xFF2C2C2C),
        onSurfaceVariant = Color(0xFFCAC4D0),
        error = Color(0xFFCF6679),
        onError = Color(0xFF121212)
    )
    MaterialTheme(
        colorScheme = darkColors,
        content = content
    )
}

@Composable
fun SalonAppNavigation(viewModel: BookingViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val previousPendingCount = remember { mutableIntStateOf(uiState.pendingRequests.size) }

    LaunchedEffect(uiState.pendingRequests.size) {
        val currentCount = uiState.pendingRequests.size
        if (currentCount > previousPendingCount.intValue) {
            try {
                val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context, notificationUri)
                ringtone?.play()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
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
        previousPendingCount.intValue = currentCount
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            if (currentRoute in listOf("today", "pending", "settings")) {
                NavigationBar {
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Today, contentDescription = "اليوم") },
                        label = { Text("اليوم") },
                        selected = currentRoute == "today",
                        onClick = {
                            if (currentRoute != "today") {
                                navController.navigate("today") {
                                    popUpTo("today") { inclusive = true }
                                }
                            }
                        }
                    )
                    NavigationBarItem(
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (uiState.pendingRequests.isNotEmpty()) {
                                        Badge { Text("${uiState.pendingRequests.size}") }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "الطلبات")
                            }
                        },
                        label = { Text("الطلبات") },
                        selected = currentRoute == "pending",
                        onClick = {
                            if (currentRoute != "pending") {
                                navController.navigate("pending") {
                                    popUpTo("today")
                                }
                            }
                        }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = "الإعدادات") },
                        label = { Text("الإعدادات") },
                        selected = currentRoute == "settings",
                        onClick = {
                            if (currentRoute != "settings") {
                                navController.navigate("settings") {
                                    popUpTo("today")
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("today") {
                TodayScheduleScreen(
                    state = uiState,
                    onDateChange = { date -> viewModel.selectDate(date) },
                    onAppointmentClick = { appointment ->
                        navController.navigate("detail/${appointment.id}")
                    },
                    onConfirmAppointment = { appointment ->
                        viewModel.confirmAppointment(appointment)
                    },
                    onRejectAppointment = { appointment ->
                        viewModel.rejectAppointment(appointment)
                    },
                    onCancelAppointment = { appointment ->
                        viewModel.cancelAppointment(appointment)
                    },
                    onShareLinkClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "احجز موعدك الآن لدى محل صلاح العبدالله للحلاقة عبر الرابط التالي:\nhttps://salah-barber.github.io/salah-barber/"
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة رابط الحجز"))
                    },
                    onClearMessages = { viewModel.clearMessages() }
                )
            }
            composable("pending") {
                PendingRequestsScreen(
                    state = uiState,
                    onAppointmentClick = { appointment ->
                        navController.navigate("detail/${appointment.id}")
                    },
                    onConfirmAppointment = { appointment ->
                        viewModel.confirmAppointment(appointment)
                    },
                    onRejectAppointment = { appointment ->
                        viewModel.rejectAppointment(appointment)
                    },
                    onClearMessages = { viewModel.clearMessages() }
                )
            }
            composable(
                route = "detail/{appointmentId}",
                arguments = listOf(navArgument("appointmentId") { type = NavType.StringType })
            ) { backStackEntry ->
                val appointmentId = backStackEntry.arguments?.getString("appointmentId")
                val appointment = uiState.appointments.find { it.id == appointmentId }
                AppointmentDetailScreen(
                    appointment = appointment,
                    onBackClick = { navController.popBackStack() },
                    onConfirmClick = {
                        val appt = appointment
                        if (appt != null) {
                            viewModel.confirmAppointment(appt)
                            navController.popBackStack()
                        }
                    },
                    onRejectClick = {
                        val appt = appointment
                        if (appt != null) {
                            viewModel.rejectAppointment(appt)
                            navController.popBackStack()
                        }
                    },
                    onCancelClick = {
                        val appt = appointment
                        if (appt != null) {
                            viewModel.cancelAppointment(appt)
                            navController.popBackStack()
                        }
                    }
                )
            }
            composable("settings") {
                SettingsScreen(
                    state = uiState,
                    onToggleDayClosure = { date -> viewModel.toggleDayClosure(date) },
                    onBlockSlot = { date, timeSlot -> viewModel.toggleBlockSlot(date, timeSlot) },
                    onClearMessages = { viewModel.clearMessages() }
                )
            }
        }
    }
}
