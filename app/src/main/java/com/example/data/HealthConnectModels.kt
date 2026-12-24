package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

const val SUPER_ADMIN_EMAIL = "msaifansari13@gmail.com"
const val PLATFORM_BRAND_NAME = "HealthConnect"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkspaceRole(val wireValue: String, val label: String) {
    PATIENT("patient", "Patient"),
    DOCTOR("doctor", "Doctor"),
    CLINIC("clinic", "Clinic"),
    ADMIN("admin", "Admin");

    companion object {
        fun fromWire(value: String?): WorkspaceRole =
            entries.firstOrNull { it.wireValue == value } ?: PATIENT
    }
}

enum class SlotStatus(val wireValue: String, val label: String) {
    AVAILABLE("available", "Available"),
    HELD("held", "Held"),
    BOOKED("booked", "Booked"),
    BLOCKED("blocked", "Blocked"),
    RELEASED("released", "Available"),
    EXPIRED("expired", "Available");

    companion object {
        fun fromWire(value: String?): SlotStatus =
            entries.firstOrNull { it.wireValue == value } ?: AVAILABLE
    }
}

enum class AppointmentStatus(val wireValue: String, val label: String) {
    CONFIRMED("confirmed", "Confirmed"),
    ARRIVED("arrived", "Arrived"),
    IN_CONSULTATION("in_consultation", "In Consultation"),
    COMPLETED("completed", "Completed"),
    CANCELLED("cancelled", "Cancelled"),
    NO_SHOW("no_show", "No-Show");

    companion object {
        fun fromWire(value: String?): AppointmentStatus =
            entries.firstOrNull { it.wireValue == value } ?: CONFIRMED
    }
}

enum class DoctorSortOption(val label: String) {
    EARLIEST("Earliest Slot"),
    FEE_LOW("Fee: Low to High"),
    EXPERIENCE("Experience"),
    VERIFIED("Verified First"),
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val activeWorkspace: String = "patient",
    val managedTenantId: String = "",
    val linkedDoctorId: String = "",
    val emailNotifications: Boolean = true,
    val smsNotifications: Boolean = false,
    val whatsappNotifications: Boolean = false,
    val privacyConsentAccepted: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DiseaseCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val description: String = "",
    val iconKey: String = "heart",
    val specialtySlug: String = "",
    val active: Boolean = true,
    val displayOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Specialization(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val description: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Tenant(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val tenantType: String = "clinic",
    val city: String = "",
    val state: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val timezone: String = "Asia/Kolkata",
    val operatingHours: String = "Mon–Sat, 09:00–19:00",
    val status: String = "active",
    val verificationStatus: String = "pending",
    val planId: String = "plan_starter",
    val adminUid: String = "",
    val memberUids: List<String> = emptyList(),
    val demoRecord: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val adminUid: String = "",
    val name: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val postalCode: String = "",
    val timezone: String = "Asia/Kolkata",
    val contactPhone: String = "",
    val status: String = "active",
    val demoRecord: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val adminUid: String = "",
    val branchId: String = "",
    val name: String = "",
    val description: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Doctor(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val adminUid: String = "",
    val doctorUserId: String = "",
    val branchIds: List<String> = emptyList(),
    val departmentName: String = "",
    val publicName: String = "",
    val qualification: String = "",
    val specializationSlug: String = "",
    val specializationName: String = "",
    val bio: String = "",
    val experienceYears: Long = 0L,
    val languages: List<String> = emptyList(),
    val city: String = "",
    val clinicName: String = "",
    val feeMinor: Long = 50000L,
    val currency: String = "INR",
    val verificationStatus: String = "pending",
    val activeStatus: String = "active",
    val avatarKey: String = "male",
    val workStartHour: Long = 9L,
    val workEndHour: Long = 17L,
    val slotDurationMinutes: Long = 30L,
    val bufferMinutes: Long = 0L,
    val demoRecord: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "starter",
    val priceMonthlyMinor: Long = 99900L,
    val priceAnnualMinor: Long = 999000L,
    val currency: String = "INR",
    val doctorLimit: Long = 2L,
    val branchLimit: Long = 1L,
    val features: List<String> = emptyList(),
    val active: Boolean = true,
    val displayOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TenantSubscription(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val adminUid: String = "",
    val planId: String = "",
    val planName: String = "",
    val billingInterval: String = "monthly",
    val amountMinor: Long = 0L,
    val currency: String = "INR",
    val status: String = "trial",
    val provider: String = "razorpay_adapter",
    val renewalDateIso: String = "",
    val cancelAtPeriodEnd: Boolean = false,
    val demoRecord: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SlotLock(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val tenantAdminUid: String = "",
    val doctorId: String = "",
    val doctorUserId: String = "",
    val branchId: String = "",
    val dateIso: String = "",
    val timeSlot: String = "",
    val status: String = "released",
    val holderUserId: String = "",
    val appointmentId: String = "",
    val idempotencyKey: String = "",
    val holdExpiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val bookingReference: String = "",
    val tenantId: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val clinicName: String = "",
    val doctorId: String = "",
    val doctorName: String = "",
    val doctorSpecialization: String = "",
    val doctorUserId: String = "",
    val patientUserId: String = "",
    val patientName: String = "",
    val patientPhone: String = "",
    val tenantMemberUids: List<String> = emptyList(),
    val slotKey: String = "",
    val dateIso: String = "",
    val timeSlot: String = "",
    val timezone: String = "Asia/Kolkata",
    val status: String = "confirmed",
    val feeMinor: Long = 0L,
    val currency: String = "INR",
    val source: String = "app",
    val visitReason: String = "",
    val cancellationReason: String = "",
    val statusHistory: List<String> = emptyList(),
    val idempotencyKey: String = "",
    val demoRecord: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Prescription(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val appointmentId: String = "",
    val bookingReference: String = "",
    val doctorId: String = "",
    val doctorName: String = "",
    val doctorUserId: String = "",
    val patientUserId: String = "",
    val patientName: String = "",
    val tenantMemberUids: List<String> = emptyList(),
    val diagnosisNote: String = "",
    val medications: List<String> = emptyList(),
    val adviceNote: String = "",
    val documentRefName: String = "",
    val sharedWithPatient: Boolean = true,
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val channel: String = "in_app",
    val eventType: String = "",
    val readStatus: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUserId: String = "",
    val actorEmail: String = "",
    val tenantId: String = "",
    val action: String = "",
    val resourceType: String = "",
    val resourceId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TenantMember(
    @DocumentId val id: String = "",
    val tenantId: String = "",
    val adminUid: String = "",
    val userId: String = "",
    val memberName: String = "",
    val memberEmail: String = "",
    val memberRole: String = "receptionist",
    val permissions: List<String> = emptyList(),
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ComputedSlot(
    val slotKey: String,
    val dateIso: String,
    val timeSlot: String,
    val displayTime: String,
    val status: SlotStatus,
    val holderUserId: String = "",
    val holdExpiresAtMillis: Long = 0L,
)

fun formatCurrencyMinor(minorUnits: Long, currency: String = "INR"): String {
    val major = minorUnits / 100L
    val rem = minorUnits % 100L
    val nf = NumberFormat.getIntegerInstance(Locale("en", "IN"))
    val symbol = if (currency.equals("INR", ignoreCase = true)) "₹" else "$currency "
    return if (rem == 0L) {
        "$symbol${nf.format(major)}"
    } else {
        "$symbol${nf.format(major)}.${rem.toString().padStart(2, '0')}"
    }
}
