package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.AuditLog
import com.example.data.AvailabilityEngine
import com.example.data.BookingRepository
import com.example.data.Branch
import com.example.data.Department
import com.example.data.DiseaseCategory
import com.example.data.Doctor
import com.example.data.DoctorSortOption
import com.example.data.HealthConnectRepository
import com.example.data.NotificationItem
import com.example.data.Prescription
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.SeedData
import com.example.data.SlotLock
import com.example.data.Specialization
import com.example.data.SubscriptionPlan
import com.example.data.Tenant
import com.example.data.TenantMember
import com.example.data.TenantSubscription
import com.example.data.UserAccount
import com.example.data.WorkspaceRole
import com.example.data.friendlyFirestoreMessage
import com.example.data.unwrapFirestoreCatch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HealthConnectViewModel(
    val repository: HealthConnectRepository,
    val bookingRepository: BookingRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDisplayName: String,
    val isEmailVerified: Boolean,
) : ViewModel() {

    val isSuperAdmin: Boolean =
        currentUserEmail.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && isEmailVerified

    private val _activeWorkspace = MutableStateFlow(WorkspaceRole.PATIENT)
    val activeWorkspace: StateFlow<WorkspaceRole> = _activeWorkspace.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedSpecialtySlug = MutableStateFlow<String?>(null)
    val selectedSpecialtySlug: StateFlow<String?> = _selectedSpecialtySlug.asStateFlow()

    private val _selectedCity = MutableStateFlow("All Cities")
    val selectedCity: StateFlow<String> = _selectedCity.asStateFlow()

    private val _sortOption = MutableStateFlow(DoctorSortOption.EARLIEST)
    val sortOption: StateFlow<DoctorSortOption> = _sortOption.asStateFlow()

    private val _verifiedOnly = MutableStateFlow(false)
    val verifiedOnly: StateFlow<Boolean> = _verifiedOnly.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activeHold = MutableStateFlow<SlotLock?>(null)
    val activeHold: StateFlow<SlotLock?> = _activeHold.asStateFlow()

    private val _selectedSlotTarget = MutableStateFlow<Triple<String, String, String>?>(null)

    val userAccount: StateFlow<UserAccount?> = repository.observeUserAccount(currentUserId)
        .unwrapFirestoreCatch { Log.w(TAG, "userAccount stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val categories: StateFlow<List<DiseaseCategory>> = repository.observeCategories()
        .unwrapFirestoreCatch { Log.w(TAG, "categories stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SeedData.categories)

    val specializations: StateFlow<List<Specialization>> = repository.observeSpecializations()
        .unwrapFirestoreCatch { Log.w(TAG, "specializations stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SeedData.specializations)

    val tenants: StateFlow<List<Tenant>> = repository.observeTenants()
        .unwrapFirestoreCatch { Log.w(TAG, "tenants stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val branches: StateFlow<List<Branch>> = repository.observeBranches()
        .unwrapFirestoreCatch { Log.w(TAG, "branches stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val departments: StateFlow<List<Department>> = repository.observeDepartments()
        .unwrapFirestoreCatch { Log.w(TAG, "departments stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val doctors: StateFlow<List<Doctor>> = repository.observeDoctors()
        .unwrapFirestoreCatch { Log.w(TAG, "doctors stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val plans: StateFlow<List<SubscriptionPlan>> = repository.observePlans()
        .unwrapFirestoreCatch { Log.w(TAG, "plans stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SeedData.plans)

    val subscriptions: StateFlow<List<TenantSubscription>> = repository.observeSubscriptions(currentUserId, isSuperAdmin)
        .unwrapFirestoreCatch { Log.w(TAG, "subscriptions stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val tenantMembers: StateFlow<List<TenantMember>> = repository.observeTenantMembers(currentUserId, isSuperAdmin)
        .unwrapFirestoreCatch { Log.w(TAG, "tenantMembers stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val patientAppointments: StateFlow<List<Appointment>> = bookingRepository.observePatientAppointments(currentUserId)
        .unwrapFirestoreCatch { Log.w(TAG, "patientAppointments stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val managedAppointments: StateFlow<List<Appointment>> = bookingRepository.observeTenantAppointments(currentUserId, isSuperAdmin)
        .unwrapFirestoreCatch { Log.w(TAG, "managedAppointments stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val patientPrescriptions: StateFlow<List<Prescription>> = repository.observePatientPrescriptions(currentUserId)
        .unwrapFirestoreCatch { Log.w(TAG, "patientPrescriptions stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val managedPrescriptions: StateFlow<List<Prescription>> = repository.observeManagedPrescriptions(currentUserId, isSuperAdmin)
        .unwrapFirestoreCatch { Log.w(TAG, "managedPrescriptions stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<NotificationItem>> = repository.observeNotifications(currentUserId)
        .unwrapFirestoreCatch { Log.w(TAG, "notifications stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = repository.observeAuditLogs(currentUserId, isSuperAdmin)
        .unwrapFirestoreCatch { Log.w(TAG, "auditLogs stream error", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeSlotLocks: StateFlow<List<SlotLock>> = _selectedSlotTarget
        .flatMapLatest { target ->
            if (target == null) flowOf(emptyList())
            else bookingRepository.observeSlotLocks(target.first, target.second, target.third)
                .unwrapFirestoreCatch { Log.w(TAG, "slotLocks stream error", it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureUserAccount(currentUserEmail, currentUserDisplayName)
            if (isSuperAdmin) {
                val seedRes = repository.seedDemoMarketplaceIfEmpty()
                seedRes.onSuccess { count ->
                    if (count > 0) _statusBanner.value = "Loaded $count clearly labelled demo healthcare records."
                }.onFailure { err ->
                    Log.w(TAG, "Auto-seed skipped or failed", err)
                }
            }
        }
    }

    fun watchSlotAvailability(doctorId: String, branchId: String, dateIso: String) {
        _selectedSlotTarget.value = Triple(doctorId, branchId, dateIso)
    }

    fun setWorkspace(role: WorkspaceRole) {
        _activeWorkspace.value = role
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setSpecialtyFilter(slug: String?) { _selectedSpecialtySlug.value = slug }
    fun setCityFilter(city: String) { _selectedCity.value = city }
    fun setSortOption(option: DoctorSortOption) { _sortOption.value = option }
    fun setVerifiedOnly(only: Boolean) { _verifiedOnly.value = only }
    fun clearBanners() { _statusBanner.value = null; _errorBanner.value = null }

    fun seedDemoMarketplace() {
        runAction("Seeded demo catalog.") {
            repository.seedDemoMarketplaceIfEmpty().map { "Seeded $it demo records." }
        }
    }

    fun holdSlot(doctor: Doctor, branch: Branch, dateIso: String, timeSlot: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorBanner.value = null
            bookingRepository.holdSlot(doctor, branch, dateIso, timeSlot)
                .onSuccess { lock ->
                    _activeHold.value = lock
                    _statusBanner.value = "Slot $timeSlot held for 5 minutes."
                }
                .onFailure { _errorBanner.value = friendlyFirestoreMessage(it) }
            _isBusy.value = false
        }
    }

    fun releaseActiveHold() {
        val hold = _activeHold.value ?: return
        viewModelScope.launch {
            bookingRepository.releaseHold(hold.id)
            _activeHold.value = null
        }
    }

    fun confirmBooking(
        doctor: Doctor,
        branch: Branch,
        dateIso: String,
        timeSlot: String,
        patientName: String,
        patientPhone: String,
        visitReason: String,
        source: String = "app",
        onConfirmed: (Appointment) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorBanner.value = null
            bookingRepository.confirmBookingAtomic(
                doctor = doctor,
                branch = branch,
                dateIso = dateIso,
                timeSlot = timeSlot,
                patientName = patientName,
                patientPhone = patientPhone,
                visitReason = visitReason,
                source = source,
            ).onSuccess { appt ->
                _activeHold.value = null
                _statusBanner.value = "Booking confirmed! Reference: ${appt.bookingReference}"
                onConfirmed(appt)
            }.onFailure { err ->
                _errorBanner.value = friendlyFirestoreMessage(err)
            }
            _isBusy.value = false
        }
    }

    fun cancelAppointment(appointment: Appointment, reason: String) {
        runAction("Appointment ${appointment.bookingReference} cancelled & slot released.") {
            bookingRepository.cancelAppointmentAtomic(appointment, reason)
        }
    }

    fun rescheduleAppointment(appointment: Appointment, doctor: Doctor, newDateIso: String, newTimeSlot: String) {
        runAction("Appointment ${appointment.bookingReference} rescheduled to $newDateIso $newTimeSlot.") {
            bookingRepository.rescheduleAppointmentAtomic(appointment, doctor, newDateIso, newTimeSlot)
        }
    }

    fun updateAppointmentStatus(appointment: Appointment, status: AppointmentStatus) {
        runAction("Marked ${appointment.bookingReference} as ${status.label}.") {
            bookingRepository.updateAppointmentStatus(appointment, status)
        }
    }

    fun toggleBlockSlot(doctor: Doctor, branch: Branch, dateIso: String, timeSlot: String, currentlyBlocked: Boolean) {
        runAction(if (currentlyBlocked) "Slot unblocked." else "Slot blocked for leave/break.") {
            bookingRepository.toggleBlockSlot(doctor, branch, dateIso, timeSlot, currentlyBlocked)
        }
    }

    fun addDoctor(
        tenant: Tenant,
        branchId: String,
        publicName: String,
        qualification: String,
        specialization: Specialization,
        feeRupees: Long,
        experienceYears: Long,
        avatarKey: String,
    ) {
        val currentCount = doctors.value.count { it.tenantId == tenant.id && it.activeStatus == "active" }
        val plan = plans.value.firstOrNull { it.id == tenant.planId }
        runAction("Added $publicName (pending verification).") {
            repository.addDoctorToTenant(tenant, branchId, publicName, qualification, specialization, feeRupees, experienceYears, avatarKey, currentCount, plan)
        }
    }

    fun addBranch(tenant: Tenant, name: String, address: String, city: String, state: String, postalCode: String, phone: String) {
        val currentCount = branches.value.count { it.tenantId == tenant.id && it.status == "active" }
        val plan = plans.value.firstOrNull { it.id == tenant.planId }
        runAction("Branch $name created.") {
            repository.addBranchToTenant(tenant, name, address, city, state, postalCode, phone, currentCount, plan)
        }
    }

    fun updateDoctorSchedule(doctorId: String, startHour: Long, endHour: Long, durationMin: Long, bufferMin: Long) {
        runAction("Schedule updated.") {
            repository.updateDoctorSchedule(doctorId, startHour, endHour, durationMin, bufferMin)
        }
    }

    fun createPrescription(appointment: Appointment, diagnosisNote: String, medsRaw: String, adviceNote: String, docRef: String) {
        val meds = medsRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        runAction("Visit summary shared securely with patient.") {
            repository.createPrescription(appointment, diagnosisNote, meds, adviceNote, docRef)
        }
    }

    fun requestPlanUpgrade(tenant: Tenant, plan: SubscriptionPlan, interval: String) {
        runAction("Checkout requested for ${plan.name} ($interval). Pending Razorpay webhook verification.") {
            repository.requestPlanUpgrade(tenant, plan, interval)
        }
    }

    fun setTenantStatus(tenantId: String, status: String) {
        runAction("Tenant marked $status (audited).") {
            repository.setTenantStatus(tenantId, status)
        }
    }

    fun setTenantVerification(tenantId: String, status: String) {
        runAction("Tenant verification: $status (audited).") {
            repository.setTenantVerification(tenantId, status)
        }
    }

    fun setDoctorVerification(doctorId: String, tenantId: String, status: String) {
        runAction("Doctor verification: $status (audited).") {
            repository.setDoctorVerification(doctorId, tenantId, status)
        }
    }

    fun updatePlan(planId: String, monthlyRupees: Long, annualRupees: Long, doctorLimit: Long, branchLimit: Long) {
        runAction("Subscription plan updated (audited).") {
            repository.updateSubscriptionPlan(planId, monthlyRupees, annualRupees, doctorLimit, branchLimit)
        }
    }

    fun savePreferences(displayName: String, phone: String, emailN: Boolean, smsN: Boolean, waN: Boolean, consent: Boolean) {
        runAction("Preferences saved.") {
            repository.updateUserPreferences(displayName, phone, emailN, smsN, waN, consent, _activeWorkspace.value.wireValue)
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun defaultDateIso(): String = AvailabilityEngine.upcomingDates(1).first().dateIso

    private fun runAction(successMsg: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            _errorBanner.value = null
            block().onSuccess {
                _statusBanner.value = successMsg
            }.onFailure { err ->
                _errorBanner.value = friendlyFirestoreMessage(err)
            }
            _isBusy.value = false
        }
    }

    private companion object {
        const val TAG = "HealthConnectVM"
    }
}
