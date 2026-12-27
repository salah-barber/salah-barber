package com.barber.salon.data.remote

import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class FirestoreService {
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val appointmentsCollection by lazy { db.collection("appointments") }
    private val publicSlotsCollection by lazy { db.collection("public_slots") }

    fun listenToAppointments(
        onUpdate: (List<Appointment>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        return appointmentsCollection.addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        val id = doc.id
                        val clientName = doc.getString("clientName") ?: ""
                        val clientPhone = doc.getString("clientPhone") ?: ""
                        val date = doc.getString("date") ?: ""
                        val timeSlot = doc.getString("timeSlot") ?: ""
                        val statusStr = doc.getString("status") ?: "PENDING"
                        val status = try {
                            AppointmentStatus.valueOf(statusStr)
                        } catch (e: Exception) {
                            AppointmentStatus.PENDING
                        }
                        val notes = doc.getString("notes")
                        val createdAt = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()

                        Appointment(
                            id = id,
                            clientName = clientName,
                            clientPhone = clientPhone,
                            date = date,
                            timeSlot = timeSlot,
                            status = status,
                            notes = notes,
                            createdAt = createdAt
                        )
                    } catch (e: Exception) {
                        null
                    }
                }
                onUpdate(list)
            }
        }
    }

    suspend fun updateAppointmentStatus(
        appointmentId: String,
        status: AppointmentStatus,
        date: String,
        timeSlot: String
    ): Boolean {
        return try {
            // 1. تحديث حالة الموعد في سجل الحجوزات
            appointmentsCollection.document(appointmentId)
                .update("status", status.name)
                .await()

            val slotKey = "${date}_${timeSlot.replace(':', '-')}"
            val slotRef = publicSlotsCollection.document(slotKey)

            // 2. تحديث جدول المواعيد العامة للموقع
            when (status) {
                AppointmentStatus.REJECTED, AppointmentStatus.CANCELLED -> {
                    // تحرير الوقت فوراً ليصبح متاحاً للزبائن في الموقع مجدداً
                    slotRef.set(
                        mapOf(
                            "date" to date,
                            "timeSlot" to timeSlot,
                            "isBooked" to false
                        ),
                        SetOptions.merge()
                    ).await()
                }
                AppointmentStatus.CONFIRMED, AppointmentStatus.BLOCKED -> {
                    // حجز الوقت ومنع الزبائن في الموقع من اختياره
                    slotRef.set(
                        mapOf(
                            "date" to date,
                            "timeSlot" to timeSlot,
                            "isBooked" to true
                        ),
                        SetOptions.merge()
                    ).await()
                }
                AppointmentStatus.PENDING -> {
                    // يبقى محجوزاً ريثما يبت به الحلاق
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun blockSlot(date: String, timeSlot: String): Boolean {
        return try {
            val slotKey = "${date}_${timeSlot.replace(':', '-')}"

            // 1. حجز الوقت في جدول الأوقات العامة للموقع
            publicSlotsCollection.document(slotKey).set(
                mapOf(
                    "date" to date,
                    "timeSlot" to timeSlot,
                    "isBooked" to true
                ),
                SetOptions.merge()
            ).await()

            // 2. تسجيل موعد محظور في سجل الحجوزات
            val newDoc = appointmentsCollection.document()
            newDoc.set(
                mapOf(
                    "clientName" to "محظور من قبل الصالون",
                    "clientPhone" to "-",
                    "date" to date,
                    "timeSlot" to timeSlot,
                    "status" to AppointmentStatus.BLOCKED.name,
                    "notes" to "وقت معطل يدوياً من الحلاق"
                )
            ).await()

            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun unblockSlot(date: String, timeSlot: String): Boolean {
        return try {
            val slotKey = "${date}_${timeSlot.replace(':', '-')}"

            // 1. تحرير الوقت في جدول الأوقات العامة فوراً
            publicSlotsCollection.document(slotKey).set(
                mapOf(
                    "date" to date,
                    "timeSlot" to timeSlot,
                    "isBooked" to false
                ),
                SetOptions.merge()
            ).await()

            // 2. تحويل أي موعد BLOCKED لهذا الوقت إلى CANCELLED
            val blockedQuery = appointmentsCollection
                .whereEqualTo("date", date)
                .whereEqualTo("timeSlot", timeSlot)
                .whereEqualTo("status", AppointmentStatus.BLOCKED.name)
                .get()
                .await()

            for (doc in blockedQuery.documents) {
                doc.reference.update("status", AppointmentStatus.CANCELLED.name).await()
            }

            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun closeEntireDay(
        date: String,
        allSlots: List<String>,
        existingAppointments: List<Appointment>
    ): Boolean {
        return try {
            val bookedOrPending = existingAppointments
                .filter { it.date == date && (it.status == AppointmentStatus.CONFIRMED || it.status == AppointmentStatus.PENDING) }
                .map { it.timeSlot }
                .toSet()

            for (slot in allSlots) {
                if (slot !in bookedOrPending) {
                    val slotKey = "${date}_${slot.replace(':', '-')}"
                    publicSlotsCollection.document(slotKey).set(
                        mapOf(
                            "date" to date,
                            "timeSlot" to slot,
                            "isBooked" to true
                        ),
                        SetOptions.merge()
                    ).await()

                    val newDoc = appointmentsCollection.document()
                    newDoc.set(
                        mapOf(
                            "clientName" to "إغلاق كامل لليوم (عطلة)",
                            "clientPhone" to "-",
                            "date" to date,
                            "timeSlot" to slot,
                            "status" to AppointmentStatus.BLOCKED.name,
                            "notes" to "إغلاق يوم كامل من الإعدادات"
                        )
                    ).await()
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun reopenEntireDay(
        date: String,
        allSlots: List<String>
    ): Boolean {
        return try {
            // 1. إلغاء جميع الحظورات السابقة لهذا اليوم
            val blockedDocs = appointmentsCollection
                .whereEqualTo("date", date)
                .whereEqualTo("status", AppointmentStatus.BLOCKED.name)
                .get()
                .await()

            for (doc in blockedDocs.documents) {
                val slot = doc.getString("timeSlot")
                doc.reference.update("status", AppointmentStatus.CANCELLED.name).await()

                if (!slot.isNullOrBlank()) {
                    val slotKey = "${date}_${slot.replace(':', '-')}"
                    publicSlotsCollection.document(slotKey).set(
                        mapOf(
                            "date" to date,
                            "timeSlot" to slot,
                            "isBooked" to false
                        ),
                        SetOptions.merge()
                    ).await()
                }
            }

            // 2. تحرير أي أوقات متبقية في جدول الأوقات العامة لم يحجزها زبائن
            for (slot in allSlots) {
                val slotKey = "${date}_${slot.replace(':', '-')}"
                val isRealClient = appointmentsCollection
                    .whereEqualTo("date", date)
                    .whereEqualTo("timeSlot", slot)
                    .whereIn("status", listOf(AppointmentStatus.CONFIRMED.name, AppointmentStatus.PENDING.name))
                    .get()
                    .await()

                if (isRealClient.isEmpty) {
                    publicSlotsCollection.document(slotKey).set(
                        mapOf(
                            "date" to date,
                            "timeSlot" to slot,
                            "isBooked" to false
                        ),
                        SetOptions.merge()
                    ).await()
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
