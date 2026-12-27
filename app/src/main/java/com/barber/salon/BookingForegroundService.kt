package com.barber.salon

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.barber.salon.domain.model.AppointmentStatus
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.salonalabdullah.barber.R

class BookingForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "new_booking_channel"
        const val FOREGROUND_ID = 1001
    }

    private var listener: ListenerRegistration? = null
    private var previousPendingCount = -1

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val foregroundNotification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("محل صلاح العبدالله للحلاقة")
            .setContentText("التطبيق متصل ويستمع لطلبات الحجز الجديدة...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(FOREGROUND_ID, foregroundNotification)
        startListening()
        return START_STICKY
    }

    private fun startListening() {
        if (listener != null) return
        listener = FirebaseFirestore.getInstance()
            .collection("appointments")
            .whereEqualTo("status", AppointmentStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val count = snapshot.size()
                if (previousPendingCount >= 0 && count > previousPendingCount) {
                    val newest = snapshot.documents.maxByOrNull {
                        it.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    }
                    val name = newest?.getString("clientName") ?: "زبون جديد"
                    val time = newest?.getString("timeSlot") ?: ""
                    val date = newest?.getString("date") ?: ""
                    showNewBookingNotification(name, date, time)
                    playSoundAndVibrate()
                }
                previousPendingCount = count
            }
    }

    private fun showNewBookingNotification(clientName: String, date: String, timeSlot: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("🔔 طلب حجز جديد!")
            .setContentText("الزبون $clientName يطلب موعد يوم $date الساعة $timeSlot")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setSound(soundUri)
            .setVibrate(longArrayOf(0, 600, 300, 600))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify((System.currentTimeMillis() % 100000).toInt(), notification)
    }

    private fun playSoundAndVibrate() {
        try {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(this, soundUri)?.play()

            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600), -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(longArrayOf(0, 600, 300, 600), -1)
            }
        } catch (e: Exception) {
            // تجاهل الاستثناء في حال قيود النظام
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تنبيهات الحجوزات الجديدة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيه صوتي واهتزاز عند وصول طلب حجز جديد لمحل صلاح العبدالله"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 300, 600)
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), null)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.remove()
        listener = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
