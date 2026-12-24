package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

/**
 * Concurrency-safe atomic booking repository.
 * Every hold, confirmation, cancellation, reschedule, and manual slot block runs inside
 * a Firestore transaction keyed by deterministic slotKey = doctorId_branchId_dateIso_HHmm.
 */
class BookingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    private val holdDurationMillis = 5 * 60 * 1000L // 5-minute configurable hold

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before booking.")

    fun observeSlotLocks(doctorId: String, branchId: String, dateIso: String): Flow<List<SlotLock>> =
        db.collection("slot_locks")
            .whereEqualTo("doctorId", doctorId)
            .whereEqualTo("branchId", branchId)
            .whereEqualTo("dateIso", dateIso)
            .snapshots()
            .map { snap -> snap.toObjects(SlotLock::class.java, est) }

    fun observePatientAppointments(uid: String): Flow<List<Appointment>> =
        db.collection("appointments")
            .whereEqualTo("patientUserId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Appointment::class.java, est)
                    .sortedWith(compareByDescending<Appointment> { it.dateIso }.thenBy { it.timeSlot })
            }

    fun observeTenantAppointments(uid: String, isSuperAdmin: Boolean): Flow<List<Appointment>> {
        val query = if (isSuperAdmin) {
            db.collection("appointments")
        } else {
            db.collection("appointments").whereArrayContains("tenantMemberUids", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(Appointment::class.java, est)
                .sortedWith(compareByDescending<Appointment> { it.dateIso }.thenBy { it.timeSlot })
        }
    }

    /**
     * Atomically places a 5-minute temporary hold on a slot.
     * Prevents two users from holding or booking the same slot simultaneously.
     */
    suspend fun holdSlot(
        doctor: Doctor,
        branch: Branch,
        dateIso: String,
        timeSlot: String,
    ): Result<SlotLock> {
        val slotKey = AvailabilityEngine.buildSlotKey(doctor.id, branch.id, dateIso, timeSlot)
        val path = "slot_locks/$slotKey"
        return try {
            val uid = requireUserId()
            val lockRef = db.collection("slot_locks").document(slotKey)
            val idempKey = "hold_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val nowMs = System.currentTimeMillis()
            val expiresTs = Timestamp(Date(nowMs + holdDurationMillis))

            val result = db.runTransaction { tx ->
                val snap = tx.get(lockRef)
                if (snap.exists()) {
                    val existingStatus = snap.getString("status").orEmpty()
                    val existingHolder = snap.getString("holderUserId").orEmpty()
                    val existingExpMs = snap.getTimestamp("holdExpiresAt")?.toDate()?.time ?: 0L
                    when (existingStatus) {
                        "booked", "blocked" ->
                            throw IllegalStateException("Slot is no longer available")
                        "held" -> {
                            if (existingExpMs > nowMs && existingHolder != uid) {
                                throw IllegalStateException("Slot is temporarily held by another patient")
                            }
                        }
                    }
                    tx.update(
                        lockRef,
                        mapOf(
                            "status" to "held",
                            "holderUserId" to uid,
                            "appointmentId" to "",
                            "idempotencyKey" to idempKey,
                            "holdExpiresAt" to expiresTs,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    tx.set(
                        lockRef,
                        mapOf(
                            "tenantId" to doctor.tenantId,
                            "tenantAdminUid" to doctor.adminUid,
                            "doctorId" to doctor.id,
                            "doctorUserId" to doctor.doctorUserId,
                            "branchId" to branch.id,
                            "dateIso" to dateIso,
                            "timeSlot" to timeSlot,
                            "status" to "held",
                            "holderUserId" to uid,
                            "appointmentId" to "",
                            "idempotencyKey" to idempKey,
                            "holdExpiresAt" to expiresTs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                SlotLock(
                    id = slotKey,
                    tenantId = doctor.tenantId,
                    tenantAdminUid = doctor.adminUid,
                    doctorId = doctor.id,
                    doctorUserId = doctor.doctorUserId,
                    branchId = branch.id,
                    dateIso = dateIso,
                    timeSlot = timeSlot,
                    status = "held",
                    holderUserId = uid,
                    idempotencyKey = idempKey,
                    holdExpiresAt = expiresTs,
                )
            }.await()
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun releaseHold(slotKey: String): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("slot_locks").document(slotKey)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists() && snap.getString("status") == "held" && snap.getString("holderUserId") == uid) {
                tx.update(
                    ref,
                    mapOf(
                        "status" to "released",
                        "appointmentId" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "slot_locks/$slotKey")
        Result.failure(e)
    }

    /**
     * Atomically confirms a held (or open) slot into a confirmed Appointment and locks the slot.
     */
    suspend fun confirmBookingAtomic(
        doctor: Doctor,
        branch: Branch,
        dateIso: String,
        timeSlot: String,
        patientName: String,
        patientPhone: String,
        visitReason: String,
        source: String = "app",
        patientUserIdOverride: String? = null,
    ): Result<Appointment> {
        val slotKey = AvailabilityEngine.buildSlotKey(doctor.id, branch.id, dateIso, timeSlot)
        val apptId = "apt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "appointments/$apptId"
        return try {
            val callerUid = requireUserId()
            val patientUid = patientUserIdOverride?.takeIf { it.isNotBlank() } ?: callerUid
            val bookingRef = AvailabilityEngine.generateBookingReference(apptId)
            val idempKey = "cfm_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val nowMs = System.currentTimeMillis()
            val memberUids = listOf(doctor.adminUid, doctor.doctorUserId, callerUid)
                .filter { it.isNotBlank() }.distinct().take(20)
            val history = listOf("confirmed @ $dateIso $timeSlot (${source})")

            val lockRef = db.collection("slot_locks").document(slotKey)
            val apptRef = db.collection("appointments").document(apptId)
            val notifRef = db.collection("notifications").document("notif_${apptId.take(12)}")

            db.runTransaction { tx ->
                val lockSnap = tx.get(lockRef)
                if (lockSnap.exists()) {
                    val status = lockSnap.getString("status").orEmpty()
                    val holder = lockSnap.getString("holderUserId").orEmpty()
                    val expMs = lockSnap.getTimestamp("holdExpiresAt")?.toDate()?.time ?: 0L
                    when (status) {
                        "booked", "blocked" ->
                            throw IllegalStateException("Slot is no longer available")
                        "held" -> {
                            if (holder != callerUid && expMs > nowMs) {
                                throw IllegalStateException("Slot is temporarily held by another patient")
                            }
                        }
                    }
                    tx.update(
                        lockRef,
                        mapOf(
                            "status" to "booked",
                            "holderUserId" to callerUid,
                            "appointmentId" to apptId,
                            "idempotencyKey" to idempKey,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    tx.set(
                        lockRef,
                        mapOf(
                            "tenantId" to doctor.tenantId,
                            "tenantAdminUid" to doctor.adminUid,
                            "doctorId" to doctor.id,
                            "doctorUserId" to doctor.doctorUserId,
                            "branchId" to branch.id,
                            "dateIso" to dateIso,
                            "timeSlot" to timeSlot,
                            "status" to "booked",
                            "holderUserId" to callerUid,
                            "appointmentId" to apptId,
                            "idempotencyKey" to idempKey,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }

                tx.set(
                    apptRef,
                    mapOf(
                        "bookingReference" to bookingRef,
                        "tenantId" to doctor.tenantId,
                        "branchId" to branch.id,
                        "branchName" to branch.name,
                        "clinicName" to doctor.clinicName,
                        "doctorId" to doctor.id,
                        "doctorName" to doctor.publicName,
                        "doctorSpecialization" to doctor.specializationName,
                        "doctorUserId" to doctor.doctorUserId,
                        "patientUserId" to patientUid,
                        "patientName" to patientName.trim().ifBlank { "Patient" }.take(120),
                        "patientPhone" to patientPhone.trim().take(30),
                        "tenantMemberUids" to memberUids,
                        "slotKey" to slotKey,
                        "dateIso" to dateIso,
                        "timeSlot" to timeSlot,
                        "timezone" to branch.timezone.ifBlank { "Asia/Kolkata" },
                        "status" to "confirmed",
                        "feeMinor" to doctor.feeMinor,
                        "currency" to doctor.currency,
                        "source" to if (source == "walk_in") "walk_in" else "app",
                        "visitReason" to visitReason.trim().take(300),
                        "cancellationReason" to "",
                        "statusHistory" to history,
                        "idempotencyKey" to idempKey,
                        "demoRecord" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                tx.set(
                    notifRef,
                    mapOf(
                        "userId" to callerUid,
                        "title" to "Appointment confirmed ($bookingRef)",
                        "body" to "${doctor.publicName} on $dateIso at $timeSlot • ${branch.name}. No sensitive medical details are included in alerts.",
                        "channel" to "in_app",
                        "eventType" to "appointment_confirmed",
                        "readStatus" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()

            Result.success(
                Appointment(
                    id = apptId,
                    bookingReference = bookingRef,
                    tenantId = doctor.tenantId,
                    branchId = branch.id,
                    branchName = branch.name,
                    clinicName = doctor.clinicName,
                    doctorId = doctor.id,
                    doctorName = doctor.publicName,
                    doctorSpecialization = doctor.specializationName,
                    doctorUserId = doctor.doctorUserId,
                    patientUserId = patientUid,
                    patientName = patientName.trim().ifBlank { "Patient" },
                    patientPhone = patientPhone.trim(),
                    tenantMemberUids = memberUids,
                    slotKey = slotKey,
                    dateIso = dateIso,
                    timeSlot = timeSlot,
                    timezone = branch.timezone,
                    status = "confirmed",
                    feeMinor = doctor.feeMinor,
                    currency = doctor.currency,
                    source = source,
                    visitReason = visitReason.trim(),
                    statusHistory = history,
                    idempotencyKey = idempKey,
                    demoRecord = true,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelAppointmentAtomic(
        appointment: Appointment,
        reason: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val apptRef = db.collection("appointments").document(appointment.id)
        val lockRef = db.collection("slot_locks").document(appointment.slotKey)
        val notifRef = db.collection("notifications").document("notif_cxl_${appointment.id.take(10)}")
        val newHistory = (appointment.statusHistory + "cancelled: ${reason.ifBlank { "Requested" }}").takeLast(20)

        db.runTransaction { tx ->
            val lockSnap = tx.get(lockRef)
            if (lockSnap.exists() && lockSnap.getString("status") == "booked") {
                tx.update(
                    lockRef,
                    mapOf(
                        "status" to "released",
                        "appointmentId" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            tx.update(
                apptRef,
                mapOf(
                    "status" to "cancelled",
                    "cancellationReason" to reason.trim().ifBlank { "Cancelled by user" }.take(300),
                    "statusHistory" to newHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            tx.set(
                notifRef,
                mapOf(
                    "userId" to uid,
                    "title" to "Appointment cancelled (${appointment.bookingReference})",
                    "body" to "Your slot on ${appointment.dateIso} at ${appointment.timeSlot} has been released.",
                    "channel" to "in_app",
                    "eventType" to "appointment_cancelled",
                    "readStatus" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "appointments/${appointment.id}")
        Result.failure(e)
    }

    suspend fun rescheduleAppointmentAtomic(
        appointment: Appointment,
        doctor: Doctor,
        newDateIso: String,
        newTimeSlot: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val newSlotKey = AvailabilityEngine.buildSlotKey(appointment.doctorId, appointment.branchId, newDateIso, newTimeSlot)
        if (newSlotKey == appointment.slotKey) return Result.success(Unit)

        val oldLockRef = db.collection("slot_locks").document(appointment.slotKey)
        val newLockRef = db.collection("slot_locks").document(newSlotKey)
        val apptRef = db.collection("appointments").document(appointment.id)
        val newHistory = (appointment.statusHistory + "rescheduled to $newDateIso $newTimeSlot").takeLast(20)
        val nowMs = System.currentTimeMillis()

        db.runTransaction { tx ->
            val newSnap = tx.get(newLockRef)
            if (newSnap.exists()) {
                val st = newSnap.getString("status").orEmpty()
                val holder = newSnap.getString("holderUserId").orEmpty()
                val expMs = newSnap.getTimestamp("holdExpiresAt")?.toDate()?.time ?: 0L
                if (st == "booked" || st == "blocked" || (st == "held" && holder != uid && expMs > nowMs)) {
                    throw IllegalStateException("Selected reschedule slot is no longer available")
                }
                tx.update(
                    newLockRef,
                    mapOf(
                        "status" to "booked",
                        "holderUserId" to uid,
                        "appointmentId" to appointment.id,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                tx.set(
                    newLockRef,
                    mapOf(
                        "tenantId" to appointment.tenantId,
                        "tenantAdminUid" to doctor.adminUid,
                        "doctorId" to appointment.doctorId,
                        "doctorUserId" to appointment.doctorUserId,
                        "branchId" to appointment.branchId,
                        "dateIso" to newDateIso,
                        "timeSlot" to newTimeSlot,
                        "status" to "booked",
                        "holderUserId" to uid,
                        "appointmentId" to appointment.id,
                        "idempotencyKey" to "resched_${appointment.id.take(8)}",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            val oldSnap = tx.get(oldLockRef)
            if (oldSnap.exists() && oldSnap.getString("status") == "booked") {
                tx.update(
                    oldLockRef,
                    mapOf(
                        "status" to "released",
                        "appointmentId" to "",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            tx.update(
                apptRef,
                mapOf(
                    "slotKey" to newSlotKey,
                    "dateIso" to newDateIso,
                    "timeSlot" to newTimeSlot,
                    "status" to "confirmed",
                    "statusHistory" to newHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "appointments/${appointment.id}")
        Result.failure(e)
    }

    suspend fun updateAppointmentStatus(
        appointment: Appointment,
        newStatus: AppointmentStatus,
    ): Result<Unit> = try {
        requireUserId()
        val apptRef = db.collection("appointments").document(appointment.id)
        val lockRef = db.collection("slot_locks").document(appointment.slotKey)
        val newHistory = (appointment.statusHistory + "${newStatus.wireValue} updated").takeLast(20)
        db.runTransaction { tx ->
            if (newStatus == AppointmentStatus.CANCELLED || newStatus == AppointmentStatus.NO_SHOW) {
                val lockSnap = tx.get(lockRef)
                if (lockSnap.exists() && lockSnap.getString("status") == "booked") {
                    tx.update(
                        lockRef,
                        mapOf("status" to "released", "appointmentId" to "", "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
            }
            tx.update(
                apptRef,
                mapOf(
                    "status" to newStatus.wireValue,
                    "statusHistory" to newHistory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "appointments/${appointment.id}")
        Result.failure(e)
    }

    suspend fun toggleBlockSlot(
        doctor: Doctor,
        branch: Branch,
        dateIso: String,
        timeSlot: String,
        currentlyBlocked: Boolean,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val slotKey = AvailabilityEngine.buildSlotKey(doctor.id, branch.id, dateIso, timeSlot)
        val ref = db.collection("slot_locks").document(slotKey)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists()) {
                val status = snap.getString("status").orEmpty()
                if (status == "booked") {
                    throw IllegalStateException("Cancel the booked appointment before blocking this slot.")
                }
                tx.update(
                    ref,
                    mapOf(
                        "status" to if (currentlyBlocked) "released" else "blocked",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else if (!currentlyBlocked) {
                tx.set(
                    ref,
                    mapOf(
                        "tenantId" to doctor.tenantId,
                        "tenantAdminUid" to doctor.adminUid,
                        "doctorId" to doctor.id,
                        "doctorUserId" to doctor.doctorUserId,
                        "branchId" to branch.id,
                        "dateIso" to dateIso,
                        "timeSlot" to timeSlot,
                        "status" to "blocked",
                        "holderUserId" to uid,
                        "appointmentId" to "",
                        "idempotencyKey" to "blk_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "slot_locks")
        Result.failure(e)
    }
}
