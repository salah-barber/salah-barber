package com.barber.salon

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class SalonApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // تهيئة Firebase يدوياً في أول لحظة من تشغيل التطبيق
        // (لأن ملف google-services.json غير مرفوع داخل المستودع)
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setProjectId("barber-salon-6785d")
                    .setApplicationId("1:459031604004:android:barber")
                    .setApiKey("AIzaSyBfB9l7OvDVNb4b8BUwRWCJh6ILs4yLJBw")
                    .setStorageBucket("barber-salon-6785d.firebasestorage.app")
                    .setGcmSenderId("459031604004")
                    .build()

                FirebaseApp.initializeApp(this, options)
            }
        } catch (e: Exception) {
            // تجنب تعطيل التطبيق في حال كانت التهيئة تمت مسبقاً
        }
    }
}
