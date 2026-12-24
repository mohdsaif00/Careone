package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class HealthConnectRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun safeId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun cleanMap(raw: Map<String, Any?>): Map<String, Any> =
        @Suppress("UNCHECKED_CAST")
        (raw.filterValues { it != null } as Map<String, Any>)

    // --- Real-time catalog streams ---

    fun observeCategories(): Flow<List<DiseaseCategory>> =
        db.collection("disease_categories").snapshots()
            .map { snap -> snap.toObjects(DiseaseCategory::class.java, est).sortedBy { it.displayOrder } }

    fun observeSpecializations(): Flow<List<Specialization>> =
        db.collection("specializations").snapshots()
            .map { snap -> snap.toObjects(Specialization::class.java, est).sortedBy { it.name } }

    fun observeTenants(): Flow<List<Tenant>> =
        db.collection("tenants").snapshots()
            .map { snap -> snap.toObjects(Tenant::class.java, est).sortedBy { it.name } }

    fun observeBranches(): Flow<List<Branch>> =
        db.collection("branches").snapshots()
            .map { snap -> snap.toObjects(Branch::class.java, est).sortedBy { it.name } }

    fun observeDepartments(): Flow<List<Department>> =
        db.collection("departments").snapshots()
            .map { snap -> snap.toObjects(Department::class.java, est).sortedBy { it.name } }

    fun observeDoctors(): Flow<List<Doctor>> =
        db.collection("doctors").snapshots()
            .map { snap -> snap.toObjects(Doctor::class.java, est).sortedBy { it.publicName } }

    fun observePlans(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans").snapshots()
            .map { snap -> snap.toObjects(SubscriptionPlan::class.java, est).sortedBy { it.displayOrder } }

    fun observeUserAccount(uid: String): Flow<UserAccount?> =
        db.collection("users").document(uid).snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(UserAccount::class.java, est) else null }

    fun observeSubscriptions(uid: String, isSuperAdmin: Boolean): Flow<List<TenantSubscription>> {
        val query = if (isSuperAdmin) {
            db.collection("tenant_subscriptions")
        } else {
            db.collection("tenant_subscriptions").whereEqualTo("adminUid", uid)
        }
        return query.snapshots().map { snap -> snap.toObjects(TenantSubscription::class.java, est) }
    }

    fun observeTenantMembers(uid: String, isSuperAdmin: Boolean): Flow<List<TenantMember>> {
        val query = if (isSuperAdmin) {
            db.collection("tenant_members")
        } else {
            db.collection("tenant_members").whereEqualTo("adminUid", uid)
        }
        return query.snapshots().map { snap -> snap.toObjects(TenantMember::class.java, est) }
    }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> =
        db.collection("notifications").whereEqualTo("userId", uid).snapshots()
            .map { snap ->
                snap.toObjects(NotificationItem::class.java, est)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeAuditLogs(uid: String, isSuperAdmin: Boolean): Flow<List<AuditLog>> {
        val query = if (isSuperAdmin) {
            db.collection("audit_logs")
        } else {
            db.collection("audit_logs").whereEqualTo("actorUserId", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(AuditLog::class.java, est)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observePatientPrescriptions(uid: String): Flow<List<Prescription>> =
        db.collection("prescriptions").whereEqualTo("patientUserId", uid).snapshots()
            .map { snap ->
                snap.toObjects(Prescription::class.java, est)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }

    fun observeManagedPrescriptions(uid: String, isSuperAdmin: Boolean): Flow<List<Prescription>> {
        val query = if (isSuperAdmin) {
            db.collection("prescriptions")
        } else {
            db.collection("prescriptions").whereArrayContains("tenantMemberUids", uid)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(Prescription::class.java, est)
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    // --- User bootstrap & preferences ---

    suspend fun ensureUserAccount(email: String, displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = cleanMap(
                    mapOf(
                        "userId" to uid,
                        "email" to email.ifBlank { "user@example.com" }.take(200),
                        "displayName" to displayName.ifBlank { "HealthConnect Member" }.take(120),
                        "phone" to "",
                        "activeWorkspace" to "patient",
                        "managedTenantId" to "",
                        "linkedDoctorId" to "",
                        "emailNotifications" to true,
                        "smsNotifications" to false,
                        "whatsappNotifications" to false,
                        "privacyConsentAccepted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        displayName: String,
        phone: String,
        emailNotifications: Boolean,
        smsNotifications: Boolean,
        whatsappNotifications: Boolean,
        privacyConsentAccepted: Boolean,
        activeWorkspace: String,
    ): Result<Unit> = runMutation("users/${auth.currentUser?.uid}", OperationType.UPDATE) {
        val uid = requireUserId()
        db.collection("users").document(uid).update(
            mapOf(
                "displayName" to displayName.trim().ifBlank { "HealthConnect Member" }.take(120),
                "phone" to phone.trim().take(30),
                "activeWorkspace" to activeWorkspace,
                "emailNotifications" to emailNotifications,
                "smsNotifications" to smsNotifications,
                "whatsappNotifications" to whatsappNotifications,
                "privacyConsentAccepted" to privacyConsentAccepted,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    // --- Seed clearly labelled demo data (Super Admin) ---

    suspend fun seedDemoMarketplaceIfEmpty(): Result<Int> = runMutation("seed_marketplace", OperationType.WRITE) {
        val uid = requireUserId()
        val email = auth.currentUser?.email.orEmpty()
        var seededCount = 0

        val existingCats = db.collection("disease_categories").limit(1).get().await()
        if (existingCats.isEmpty) {
            val batch = db.batch()
            SeedData.categories.forEach { cat ->
                batch.set(
                    db.collection("disease_categories").document(cat.id),
                    mapOf(
                        "name" to cat.name,
                        "slug" to cat.slug,
                        "description" to cat.description,
                        "iconKey" to cat.iconKey,
                        "specialtySlug" to cat.specialtySlug,
                        "active" to cat.active,
                        "displayOrder" to cat.displayOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.specializations.forEach { spec ->
                batch.set(
                    db.collection("specializations").document(spec.id),
                    mapOf(
                        "name" to spec.name,
                        "slug" to spec.slug,
                        "description" to spec.description,
                        "active" to spec.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.plans.forEach { plan ->
                batch.set(
                    db.collection("subscription_plans").document(plan.id),
                    mapOf(
                        "name" to plan.name,
                        "code" to plan.code,
                        "priceMonthlyMinor" to plan.priceMonthlyMinor,
                        "priceAnnualMinor" to plan.priceAnnualMinor,
                        "currency" to plan.currency,
                        "doctorLimit" to plan.doctorLimit,
                        "branchLimit" to plan.branchLimit,
                        "features" to plan.features,
                        "active" to plan.active,
                        "displayOrder" to plan.displayOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            batch.commit().await()
        }

        val existingTenants = db.collection("tenants").limit(1).get().await()
        if (existingTenants.isEmpty) {
            val batch = db.batch()
            SeedData.demoTenants(uid).forEach { tenant ->
                batch.set(
                    db.collection("tenants").document(tenant.id),
                    mapOf(
                        "name" to tenant.name,
                        "slug" to tenant.slug,
                        "tenantType" to tenant.tenantType,
                        "city" to tenant.city,
                        "state" to tenant.state,
                        "contactPhone" to tenant.contactPhone,
                        "contactEmail" to tenant.contactEmail,
                        "timezone" to tenant.timezone,
                        "operatingHours" to tenant.operatingHours,
                        "status" to tenant.status,
                        "verificationStatus" to tenant.verificationStatus,
                        "planId" to tenant.planId,
                        "adminUid" to tenant.adminUid,
                        "memberUids" to tenant.memberUids,
                        "demoRecord" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.demoBranches(uid).forEach { b ->
                batch.set(
                    db.collection("branches").document(b.id),
                    mapOf(
                        "tenantId" to b.tenantId,
                        "adminUid" to b.adminUid,
                        "name" to b.name,
                        "address" to b.address,
                        "city" to b.city,
                        "state" to b.state,
                        "postalCode" to b.postalCode,
                        "timezone" to b.timezone,
                        "contactPhone" to b.contactPhone,
                        "status" to b.status,
                        "demoRecord" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.demoDepartments(uid).forEach { d ->
                batch.set(
                    db.collection("departments").document(d.id),
                    mapOf(
                        "tenantId" to d.tenantId,
                        "adminUid" to d.adminUid,
                        "branchId" to d.branchId,
                        "name" to d.name,
                        "description" to d.description,
                        "status" to d.status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.demoDoctors(uid).forEach { doc ->
                batch.set(
                    db.collection("doctors").document(doc.id),
                    mapOf(
                        "tenantId" to doc.tenantId,
                        "adminUid" to doc.adminUid,
                        "doctorUserId" to doc.doctorUserId,
                        "branchIds" to doc.branchIds,
                        "departmentName" to doc.departmentName,
                        "publicName" to doc.publicName,
                        "qualification" to doc.qualification,
                        "specializationSlug" to doc.specializationSlug,
                        "specializationName" to doc.specializationName,
                        "bio" to doc.bio,
                        "experienceYears" to doc.experienceYears,
                        "languages" to doc.languages,
                        "city" to doc.city,
                        "clinicName" to doc.clinicName,
                        "feeMinor" to doc.feeMinor,
                        "currency" to doc.currency,
                        "verificationStatus" to doc.verificationStatus,
                        "activeStatus" to doc.activeStatus,
                        "avatarKey" to doc.avatarKey,
                        "workStartHour" to doc.workStartHour,
                        "workEndHour" to doc.workEndHour,
                        "slotDurationMinutes" to doc.slotDurationMinutes,
                        "bufferMinutes" to doc.bufferMinutes,
                        "demoRecord" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.demoSubscriptions(uid).forEach { sub ->
                batch.set(
                    db.collection("tenant_subscriptions").document(sub.id),
                    mapOf(
                        "tenantId" to sub.tenantId,
                        "adminUid" to sub.adminUid,
                        "planId" to sub.planId,
                        "planName" to sub.planName,
                        "billingInterval" to sub.billingInterval,
                        "amountMinor" to sub.amountMinor,
                        "currency" to sub.currency,
                        "status" to sub.status,
                        "provider" to sub.provider,
                        "renewalDateIso" to sub.renewalDateIso,
                        "cancelAtPeriodEnd" to sub.cancelAtPeriodEnd,
                        "demoRecord" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            SeedData.demoMembers(uid, email).forEach { mem ->
                batch.set(
                    db.collection("tenant_members").document(mem.id),
                    mapOf(
                        "tenantId" to mem.tenantId,
                        "adminUid" to mem.adminUid,
                        "userId" to mem.userId,
                        "memberName" to mem.memberName,
                        "memberEmail" to mem.memberEmail,
                        "memberRole" to mem.memberRole,
                        "permissions" to mem.permissions,
                        "status" to mem.status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                seededCount++
            }
            batch.commit().await()
            writeAuditLogInternal(
                tenantId = "platform",
                action = "SEED_DEMO_MARKETPLACE",
                resourceType = "platform",
                resourceId = "seed_v1",
                summary = "Seeded $seededCount clearly labelled demo records across taxonomy, clinics, doctors, and plans.",
            )
        }
        seededCount
    }

    // --- Clinic / Doctor / Branch Management (enforces plan limits!) ---

    suspend fun addDoctorToTenant(
        tenant: Tenant,
        branchId: String,
        publicName: String,
        qualification: String,
        specialization: Specialization,
        feeRupees: Long,
        experienceYears: Long,
        avatarKey: String,
        currentActiveDoctorCount: Int,
        plan: SubscriptionPlan?,
    ): Result<Unit> = runMutation("doctors", OperationType.CREATE) {
        val uid = requireUserId()
        val limit = plan?.doctorLimit ?: 2L
        require(currentActiveDoctorCount < limit) {
            "Plan limit reached: your ${plan?.name ?: "Starter"} plan allows up to $limit active doctors."
        }
        val id = safeId("doc")
        db.collection("doctors").document(id).set(
            mapOf(
                "tenantId" to tenant.id,
                "adminUid" to tenant.adminUid.ifBlank { uid },
                "doctorUserId" to "",
                "branchIds" to listOf(branchId),
                "departmentName" to specialization.name,
                "publicName" to publicName.trim().take(120),
                "qualification" to qualification.trim().take(160),
                "specializationSlug" to specialization.slug,
                "specializationName" to specialization.name,
                "bio" to "Added via ${tenant.name} dashboard. Verification pending platform review.",
                "experienceYears" to experienceYears.coerceIn(0L, 60L),
                "languages" to listOf("English", "Hindi"),
                "city" to tenant.city,
                "clinicName" to tenant.name,
                "feeMinor" to (feeRupees.coerceAtLeast(100L) * 100L),
                "currency" to "INR",
                "verificationStatus" to "pending",
                "activeStatus" to "active",
                "avatarKey" to if (avatarKey == "female") "female" else "male",
                "workStartHour" to 9L,
                "workEndHour" to 17L,
                "slotDurationMinutes" to 30L,
                "bufferMinutes" to 0L,
                "demoRecord" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            tenantId = tenant.id,
            action = "DOCTOR_ADDED",
            resourceType = "doctor",
            resourceId = id,
            summary = "Added doctor $publicName (${specialization.name}) with status pending verification.",
        )
    }

    suspend fun addBranchToTenant(
        tenant: Tenant,
        name: String,
        address: String,
        city: String,
        state: String,
        postalCode: String,
        phone: String,
        currentBranchCount: Int,
        plan: SubscriptionPlan?,
    ): Result<Unit> = runMutation("branches", OperationType.CREATE) {
        val uid = requireUserId()
        val limit = plan?.branchLimit ?: 1L
        require(currentBranchCount < limit) {
            "Plan limit reached: your ${plan?.name ?: "Starter"} plan allows up to $limit branch location(s)."
        }
        val id = safeId("br")
        db.collection("branches").document(id).set(
            mapOf(
                "tenantId" to tenant.id,
                "adminUid" to tenant.adminUid.ifBlank { uid },
                "name" to name.trim().take(120),
                "address" to address.trim().take(240),
                "city" to city.trim().take(80),
                "state" to state.trim().take(80),
                "postalCode" to postalCode.trim().take(20),
                "timezone" to tenant.timezone,
                "contactPhone" to phone.trim().take(30),
                "status" to "active",
                "demoRecord" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            tenantId = tenant.id,
            action = "BRANCH_CREATED",
            resourceType = "branch",
            resourceId = id,
            summary = "Created branch $name in $city.",
        )
    }

    suspend fun updateDoctorSchedule(
        doctorId: String,
        workStartHour: Long,
        workEndHour: Long,
        slotDurationMinutes: Long,
        bufferMinutes: Long,
    ): Result<Unit> = runMutation("doctors/$doctorId", OperationType.UPDATE) {
        requireUserId()
        val safeStart = workStartHour.coerceIn(6L, 20L)
        val safeEnd = workEndHour.coerceIn(safeStart + 1L, 23L)
        db.collection("doctors").document(doctorId).update(
            mapOf(
                "workStartHour" to safeStart,
                "workEndHour" to safeEnd,
                "slotDurationMinutes" to slotDurationMinutes.coerceIn(15L, 60L),
                "bufferMinutes" to bufferMinutes.coerceIn(0L, 30L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun requestPlanUpgrade(
        tenant: Tenant,
        plan: SubscriptionPlan,
        billingInterval: String,
    ): Result<Unit> = runMutation("tenant_subscriptions", OperationType.WRITE) {
        val uid = requireUserId()
        val amountMinor = if (billingInterval == "annual") plan.priceAnnualMinor else plan.priceMonthlyMinor
        val subId = "sub_${tenant.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val ref = db.collection("tenant_subscriptions").document(subId)
        val snap = ref.get().await()
        if (snap.exists()) {
            ref.update(
                mapOf(
                    "planId" to plan.id,
                    "planName" to plan.name,
                    "billingInterval" to billingInterval,
                    "amountMinor" to amountMinor,
                    "status" to "pending_checkout",
                    "cancelAtPeriodEnd" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            ref.set(
                mapOf(
                    "tenantId" to tenant.id,
                    "adminUid" to tenant.adminUid.ifBlank { uid },
                    "planId" to plan.id,
                    "planName" to plan.name,
                    "billingInterval" to billingInterval,
                    "amountMinor" to amountMinor,
                    "currency" to plan.currency,
                    "status" to "pending_checkout",
                    "provider" to "razorpay_adapter",
                    "renewalDateIso" to "2027-01-24",
                    "cancelAtPeriodEnd" to false,
                    "demoRecord" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        writeAuditLogInternal(
            tenantId = tenant.id,
            action = "PLAN_CHECKOUT_REQUESTED",
            resourceType = "subscription",
            resourceId = subId,
            summary = "Requested ${plan.name} ($billingInterval) checkout — awaiting Razorpay server webhook verification.",
        )
    }

    // --- Super Admin Audited Actions ---

    suspend fun setTenantStatus(tenantId: String, newStatus: String): Result<Unit> =
        runMutation("tenants/$tenantId", OperationType.UPDATE) {
            db.collection("tenants").document(tenantId).update(
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeAuditLogInternal(
                tenantId = tenantId,
                action = "TENANT_STATUS_${newStatus.uppercase()}",
                resourceType = "tenant",
                resourceId = tenantId,
                summary = "Updated tenant status to $newStatus.",
            )
        }

    suspend fun setTenantVerification(tenantId: String, status: String): Result<Unit> =
        runMutation("tenants/$tenantId", OperationType.UPDATE) {
            db.collection("tenants").document(tenantId).update(
                mapOf("verificationStatus" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeAuditLogInternal(
                tenantId = tenantId,
                action = "TENANT_VERIFICATION_${status.uppercase()}",
                resourceType = "tenant",
                resourceId = tenantId,
                summary = "Marked tenant verification as $status.",
            )
        }

    suspend fun setDoctorVerification(doctorId: String, tenantId: String, status: String): Result<Unit> =
        runMutation("doctors/$doctorId", OperationType.UPDATE) {
            db.collection("doctors").document(doctorId).update(
                mapOf("verificationStatus" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeAuditLogInternal(
                tenantId = tenantId,
                action = "DOCTOR_VERIFICATION_${status.uppercase()}",
                resourceType = "doctor",
                resourceId = doctorId,
                summary = "Doctor verification set to $status.",
            )
        }

    suspend fun updateSubscriptionPlan(
        planId: String,
        priceMonthlyRupees: Long,
        priceAnnualRupees: Long,
        doctorLimit: Long,
        branchLimit: Long,
    ): Result<Unit> = runMutation("subscription_plans/$planId", OperationType.UPDATE) {
        db.collection("subscription_plans").document(planId).update(
            mapOf(
                "priceMonthlyMinor" to (priceMonthlyRupees.coerceAtLeast(0L) * 100L),
                "priceAnnualMinor" to (priceAnnualRupees.coerceAtLeast(0L) * 100L),
                "doctorLimit" to doctorLimit.coerceIn(1L, 1000L),
                "branchLimit" to branchLimit.coerceIn(1L, 200L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            tenantId = "platform",
            action = "PLAN_UPDATED",
            resourceType = "subscription_plan",
            resourceId = planId,
            summary = "Updated plan pricing (₹$priceMonthlyRupees/mo) and limits ($doctorLimit doctors, $branchLimit branches).",
        )
    }

    suspend fun createPrescription(
        appointment: Appointment,
        diagnosisNote: String,
        medications: List<String>,
        adviceNote: String,
        documentRefName: String,
    ): Result<Unit> = runMutation("prescriptions", OperationType.CREATE) {
        val uid = requireUserId()
        val rxId = safeId("rx")
        val memberUids = (appointment.tenantMemberUids + uid).distinct().take(20)
        db.collection("prescriptions").document(rxId).set(
            mapOf(
                "tenantId" to appointment.tenantId,
                "appointmentId" to appointment.id,
                "bookingReference" to appointment.bookingReference,
                "doctorId" to appointment.doctorId,
                "doctorName" to appointment.doctorName,
                "doctorUserId" to appointment.doctorUserId.ifBlank { uid },
                "patientUserId" to appointment.patientUserId,
                "patientName" to appointment.patientName,
                "tenantMemberUids" to memberUids,
                "diagnosisNote" to diagnosisNote.trim().take(500),
                "medications" to medications.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
                "adviceNote" to adviceNote.trim().take(600),
                "documentRefName" to documentRefName.trim().take(160),
                "sharedWithPatient" to true,
                "version" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        db.collection("notifications").document(safeId("notif")).set(
            mapOf(
                "userId" to appointment.patientUserId,
                "title" to "Visit summary shared",
                "body" to "A visit note from ${appointment.doctorName} (${appointment.bookingReference}) is available in your private records.",
                "channel" to "in_app",
                "eventType" to "prescription_shared",
                "readStatus" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        writeAuditLogInternal(
            tenantId = appointment.tenantId,
            action = "PRESCRIPTION_SHARED",
            resourceType = "prescription",
            resourceId = rxId,
            summary = "Doctor-authored visit note shared for booking ${appointment.bookingReference}.",
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        runMutation("notifications/$notificationId", OperationType.UPDATE) {
            db.collection("notifications").document(notificationId).update(
                mapOf("readStatus" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun writeAuditLogInternal(
        tenantId: String,
        action: String,
        resourceType: String,
        resourceId: String,
        summary: String,
    ) {
        val uid = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email.orEmpty()
        db.collection("audit_logs").document(safeId("aud")).set(
            mapOf(
                "actorUserId" to uid,
                "actorEmail" to email.take(200),
                "tenantId" to tenantId.take(128),
                "action" to action.take(80),
                "resourceType" to resourceType.take(60),
                "resourceId" to resourceId.take(128),
                "summary" to summary.take(400),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    internal suspend fun <T> runMutation(
        path: String,
        op: OperationType,
        block: suspend () -> T,
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}

internal fun <T> Flow<T>.unwrapFirestoreCatch(
    onError: (Throwable) -> Unit,
): Flow<T> = catch { error ->
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (fsErr == null && error is CancellationException) throw error
    onError(fsErr ?: error)
}
