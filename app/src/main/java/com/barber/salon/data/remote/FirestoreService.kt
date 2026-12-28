package com.barber.salon.data.remote

import com.barber.salon.domain.model.Appointment
import com.barber.salon.domain.model.AppointmentStatus
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class FirestoreService(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    fun listenToAppointments(
        onUpdate: (List<Appointment>) -> Unit
    ): ListenerRegistration {
        return db.collection("appointments")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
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
                            val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()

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

    fun listenToClosedDays(
        onUpdate: (List<String>) -> Unit
    ): ListenerRegistration {
        return db.collection("salon").document("closed_days")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    val dates = snapshot.get("dates") as? List<String> ?: emptyList()
                    onUpdate(dates)
                } else {
                    onUpdate(emptyList())
                }
            }
    }

    fun listenToBlockedSlots(
        onUpdate: (List<String>) -> Unit
    ): ListenerRegistration {
        return db.collection("public_slots")
            .whereEqualTo("status", "BLOCKED")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val blockedList = snapshot.documents.map { it.id }
                    onUpdate(blockedList)
                }
            }
    }

    suspend fun updateAppointmentStatus(
        appointmentId: String,
        status: AppointmentStatus,
        date: String? = null,
        timeSlot: String? = null
    ) {
        val updates = mutableMapOf<String, Any>("status" to status.name)
        db.collection("appointments").document(appointmentId).update(updates).await()

        if (date != null && timeSlot != null) {
            when (status) {
                AppointmentStatus.CONFIRMED -> {
                    val slotId = "${date}_${timeSlot}"
                    val slotData = mapOf(
                        "date" to date,
                        "timeSlot" to timeSlot,
                        "isBooked" to true,
                        "status" to "BOOKED"
                    )
                    db.collection("public_slots").document(slotId).set(slotData, SetOptions.merge()).await()
                }
                AppointmentStatus.REJECTED, AppointmentStatus.CANCELLED -> {
                    freePublicSlot(date, timeSlot)
                }
                else -> {}
            }
        }
    }

    suspend fun freePublicSlot(date: String, timeSlot: String) {
        val slotId = "${date}_${timeSlot}"
        val slotData = mapOf(
            "date" to date,
            "timeSlot" to timeSlot,
            "isBooked" to false,
            "status" to "FREE"
        )
        db.collection("public_slots").document(slotId).set(slotData, SetOptions.merge()).await()
    }

    suspend fun blockSlot(date: String, timeSlot: String) {
        val slotId = "${date}_${timeSlot}"
        val slotData = mapOf(
            "date" to date,
            "timeSlot" to timeSlot,
            "isBooked" to true,
            "status" to "BLOCKED"
        )
        db.collection("public_slots").document(slotId).set(slotData, SetOptions.merge()).await()
    }

    suspend fun unblockSlot(date: String, timeSlot: String) {
        freePublicSlot(date, timeSlot)
    }

    suspend fun closeDay(date: String) {
        val docRef = db.collection("salon").document("closed_days")
        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            @Suppress("UNCHECKED_CAST")
            val currentDates = (snapshot.get("dates") as? List<String>)?.toMutableList() ?: mutableListOf()
            if (!currentDates.contains(date)) {
                currentDates.add(date)
                transaction.set(docRef, mapOf("dates" to currentDates), SetOptions.merge())
            }
        }.await()
    }

    suspend fun openDay(date: String) {
        val docRef = db.collection("salon").document("closed_days")
        db.runTransaction { transaction ->
            val snapshot = transaction.get(docRef)
            @Suppress("UNCHECKED_CAST")
            val currentDates = (snapshot.get("dates") as? List<String>)?.toMutableList() ?: mutableListOf()
            if (currentDates.contains(date)) {
                currentDates.remove(date)
                transaction.set(docRef, mapOf("dates" to currentDates), SetOptions.merge())
            }
        }.await()
    }
}
