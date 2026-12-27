package com.barber.salon

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class SalonApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // تهيئة Firebase بالقيم الرسمية الحقيقية لتطبيق الأندرويد
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setProjectId("barber-salon-6785d")
                    .setApplicationId("1:459031604004:android:e5e25eddbd37effcb121b1")
                    .setApiKey("AIzaSyDL1tQMitk1TPVhCt8L1WWJHgMAoNMX448")
                    .setStorageBucket("barber-salon-6785d.firebasestorage.app")
                    .setGcmSenderId("459031604004")
                    .build()

                FirebaseApp.initializeApp(this, options)
            }
        } catch (e: Exception) {
            // تجنب تعطيل التطبيق في حال التهيئة المسبقة
        }
    }
}
