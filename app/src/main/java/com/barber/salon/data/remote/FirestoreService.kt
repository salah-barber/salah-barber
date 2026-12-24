package com.barber.salon.data.remote

import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreService {

    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val appointmentsCollection by lazy { firestore.collection("appointments") }
    private val publicSlotsCollection by lazy { firestore.collection("public_slots") }

    /**
     * الاستماع الحي والمباشر لقاعدة بيانات Firebase
     * فور إرسال الزبون للحجز من الموقع، يصل الحجز لهاتفك فوراً
     */
    fun observeAppointments(): Flow<List<Appointment>> = callbackFlow {
        val listenerRegistration = appointmentsCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    val name = doc.getString("clientName") ?: return@mapNotNull null
                    val phone = doc.getString("clientPhone") ?: return@mapNotNull null
                    val date = doc.getString("date") ?: return@mapNotNull null
                    val slot = doc.getString("timeSlot") ?: return@mapNotNull null
                    val statusStr = doc.getString("status") ?: AppointmentStatus.PENDING.name
                    val status = try {
                        AppointmentStatus.valueOf(statusStr)
                    } catch (e: Exception) {
                        AppointmentStatus.PENDING
                    }
                    val notes = doc.getString("notes") ?: ""

                    Appointment(
                        id = doc.id,
                        clientName = name,
                        clientPhone = phone,
                        date = date,
                        timeSlot = slot,
                        status = status,
                        notes = notes
                    )
                }
                trySend(list)
            }
        }

        awaitClose {
            listenerRegistration.remove()
        }
    }

    /**
     * تحديث حالة الموعد وتحرير الوقت في الموقع إذا رُفض أو أُلغي
     */
    suspend fun updateAppointmentStatus(
        appointmentId: String,
        status: AppointmentStatus
    ): Result<Unit> = runCatching {
        val docRef = appointmentsCollection.document(appointmentId)
        val snap = docRef.get().await()
        val date = snap.getString("date") ?: ""
        val slot = snap.getString("timeSlot") ?: ""

        // تحديث حالة الطلب
        docRef.update("status", status.name).await()

        // تحرير أو قفل الموعد في صفحة الحجز
        if (date.isNotBlank() && slot.isNotBlank()) {
            val slotKey = "${date}_${slot.replace(':', '-')}"
            val slotRef = publicSlotsCollection.document(slotKey)

            val isBooked = (status == AppointmentStatus.CONFIRMED || status == AppointmentStatus.PENDING || status == AppointmentStatus.BLOCKED)
            slotRef.set(
                mapOf(
                    "date" to date,
                    "timeSlot" to slot,
                    "isBooked" to isBooked
                ),
                SetOptions.merge()
            ).await()
        }
    }

    /**
     * حجب وقت محدد يدوياً من قِبل الحلاق
     */
    suspend fun blockSlot(date: String, timeSlot: String): Result<Unit> = runCatching {
        val slotKey = "${date}_${timeSlot.replace(':', '-')}"
        publicSlotsCollection.document(slotKey).set(
            mapOf("date" to date, "timeSlot" to timeSlot, "isBooked" to true),
            SetOptions.merge()
        ).await()

        appointmentsCollection.add(
            mapOf(
                "clientName" to "وقت محجوب",
                "clientPhone" to "-",
                "date" to date,
                "timeSlot" to timeSlot,
                "status" to AppointmentStatus.BLOCKED.name,
                "notes" to "تم الإغلاق يدوياً"
            )
        ).await()
    }
}
