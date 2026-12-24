package com.barber.salon

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.barber.salon.domain.model.AppointmentStatus
import com.barber.salon.presentation.BookingViewModel
import com.barber.salon.presentation.navigation.Screen
import com.barber.salon.presentation.owner.dashboard.DashboardScreen
import com.barber.salon.presentation.owner.detail.AppointmentDetailScreen
import com.barber.salon.presentation.owner.pending.PendingRequestsScreen
import com.barber.salon.presentation.owner.settings.ScheduleSettingsScreen
import com.barber.salon.presentation.owner.share.ShareLinkScreen
import com.barber.salon.presentation.theme.BarberTheme
import com.barber.salon.presentation.util.NotificationHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class MainActivity : ComponentActivity() {

    private val bookingViewModel: BookingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // ربط التطبيق بقاعدة بيانات Firebase السحابية برمجياً
        initFirebase()

        // إنشاء قناة الإشعارات
        NotificationHelper.createNotificationChannel(this)

        setContent {
            BarberTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BarberApp(viewModel = bookingViewModel)
                }
            }
        }
    }

    private fun initFirebase() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:459031604004:android:barber")
                    .setApiKey("AIzaSyBfB9l7OvDVNb4b8BUwRWCJh6ILs4yLJBw")
                    .setProjectId("barber-salon-6785d")
                    .build()
                FirebaseApp.initializeApp(this, options)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

@Composable
fun BarberApp(viewModel: BookingViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()

    // طلب إذن الإشعارات لأندرويد 13 فما فوق
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
            onResult = { }
        )
        LaunchedEffect(Unit) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // مراقبة الحجوزات القادمة من السحابة وإطلاق إشعار فوري عند وصول أي حجز جديد
    val pendingAppointments by viewModel.pendingAppointments.collectAsState()
    var knownIds by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(pendingAppointments) {
        if (knownIds.isNotEmpty()) {
            val newBookings = pendingAppointments.filter { it.id !in knownIds }
            newBookings.forEach { appt ->
                NotificationHelper.showNewBookingNotification(
                    context = context,
                    notificationId = appt.id.hashCode(),
                    clientName = appt.clientName,
                    date = appt.date,
                    timeSlot = appt.timeSlot
                )
            }
        }
        knownIds = pendingAppointments.map { it.id }.toSet()
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route
    ) {
        composable(route = Screen.Dashboard.route) {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToPending = {
                    navController.navigate(Screen.PendingRequests.route)
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.ScheduleSettings.route)
                },
                onNavigateToShare = {
                    navController.navigate(Screen.ShareLink.route)
                },
                onNavigateToDetail = { appointmentId ->
                    navController.navigate(Screen.AppointmentDetail.createRoute(appointmentId))
                }
            )
        }

        composable(route = Screen.PendingRequests.route) {
            PendingRequestsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToDetail = { appointmentId ->
                    navController.navigate(Screen.AppointmentDetail.createRoute(appointmentId))
                }
            )
        }

        composable(
            route = Screen.AppointmentDetail.route,
            arguments = listOf(
                navArgument("appointmentId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val appointmentId = backStackEntry.arguments?.getString("appointmentId") ?: ""
            val appointments by viewModel.appointments.collectAsState()
            val appointment = appointments.find { it.id == appointmentId }

            AppointmentDetailScreen(
                appointment = appointment,
                onBackClick = {
                    navController.popBackStack()
                },
                onConfirmClick = {
                    viewModel.updateAppointmentStatus(appointmentId, AppointmentStatus.CONFIRMED)
                },
                onRejectClick = {
                    viewModel.updateAppointmentStatus(appointmentId, AppointmentStatus.REJECTED)
                },
                onCancelClick = {
                    viewModel.updateAppointmentStatus(appointmentId, AppointmentStatus.CANCELLED)
                }
            )
        }

        composable(route = Screen.ScheduleSettings.route) {
            ScheduleSettingsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(route = Screen.ShareLink.route) {
            ShareLinkScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
