package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.AvailabilityEngine
import com.example.data.Branch
import com.example.data.ComputedSlot
import com.example.data.Doctor
import com.example.data.SlotLock
import com.example.data.formatCurrencyMinor
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.DoctorAvatar
import com.example.ui.components.FeedbackBanners
import com.example.ui.components.SlotChip
import com.example.ui.components.VerificationBadge
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorProfileBookingScreen(
    doctor: Doctor,
    branches: List<Branch>,
    slotLocks: List<SlotLock>,
    activeHold: SlotLock?,
    currentUserId: String,
    defaultPatientName: String,
    defaultPatientPhone: String,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onWatchAvailability: (String, String, String) -> Unit,
    onHoldSlot: (Doctor, Branch, String, String) -> Unit,
    onReleaseHold: () -> Unit,
    onConfirmBooking: (Doctor, Branch, String, String, String, String, String, (Appointment) -> Unit) -> Unit,
    onDismissBanners: () -> Unit,
    onBack: () -> Unit,
    onGoToAppointments: () -> Unit,
) {
    BackHandler { onBack() }

    val doctorBranches = remember(branches, doctor) {
        val matched = branches.filter { it.id in doctor.branchIds }
        if (matched.isNotEmpty()) matched else listOf(
            Branch(
                id = doctor.branchIds.firstOrNull() ?: "br_default",
                tenantId = doctor.tenantId,
                adminUid = doctor.adminUid,
                name = doctor.clinicName,
                address = doctor.city,
                city = doctor.city,
                timezone = "Asia/Kolkata",
            )
        )
    }

    var selectedBranch by remember(doctor.id) { mutableStateOf(doctorBranches.first()) }
    val dates = remember(selectedBranch.timezone) {
        AvailabilityEngine.upcomingDates(7, selectedBranch.timezone.ifBlank { "Asia/Kolkata" })
    }
    var selectedDate by remember(selectedBranch.id) { mutableStateOf(dates.first()) }
    var selectedSlot by remember { mutableStateOf<ComputedSlot?>(null) }
    var patientName by remember { mutableStateOf(defaultPatientName) }
    var patientPhone by remember { mutableStateOf(defaultPatientPhone) }
    var visitReason by remember { mutableStateOf("") }
    var confirmedAppt by remember { mutableStateOf<Appointment?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LaunchedEffect(doctor.id, selectedBranch.id, selectedDate.dateIso) {
        selectedSlot = null
        onWatchAvailability(doctor.id, selectedBranch.id, selectedDate.dateIso)
    }

    val computedSlots = remember(doctor, selectedBranch.id, selectedDate.dateIso, slotLocks, currentUserId, nowMillis) {
        AvailabilityEngine.computeSlots(
            doctor = doctor,
            branchId = selectedBranch.id,
            dateIso = selectedDate.dateIso,
            locks = slotLocks,
            currentUserId = currentUserId,
            nowMillis = nowMillis,
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Doctor Profile & Booking") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_from_doctor_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                FeedbackBanners(statusMessage, errorMessage, onDismissBanners)
            }

            // Profile Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            DoctorAvatar(doctor.avatarKey, doctor.publicName, size = 76.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VerificationBadge(doctor.verificationStatus)
                                    if (doctor.demoRecord) DemoDataBadge()
                                }
                                Text(doctor.publicName, style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    "${doctor.specializationName} • ${doctor.experienceYears} yrs",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(doctor.qualification, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(doctor.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("Consultation Fee", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatCurrencyMinor(doctor.feeMinor, doctor.currency), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Timezone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(selectedBranch.timezone, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // Branch Selector
            item {
                Text("1. Select Clinic Branch", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    doctorBranches.forEach { branch ->
                        val isSel = branch.id == selectedBranch.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                if (isSel) 1.5.dp else 1.dp,
                                if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedBranch = branch },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(branch.name, style = MaterialTheme.typography.titleSmall)
                                    Text(branch.address.ifBlank { branch.city }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (isSel) Icon(Icons.Outlined.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // Date Selector
            item {
                Text("2. Select Date", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dates, key = { it.dateIso }) { opt ->
                        FilterChip(
                            selected = selectedDate.dateIso == opt.dateIso,
                            onClick = { selectedDate = opt },
                            label = { Text("${opt.dayLabel} • ${opt.shortDate}") },
                        )
                    }
                }
            }

            // Active Hold Countdown Banner
            if (activeHold != null && activeHold.doctorId == doctor.id && activeHold.dateIso == selectedDate.dateIso) {
                val secsLeft = (((activeHold.holdExpiresAt?.toDate()?.time ?: 0L) - nowMillis) / 1000L).coerceAtLeast(0L)
                if (secsLeft > 0) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Outlined.LockClock, contentDescription = null)
                                    Text(
                                        text = "Slot ${activeHold.timeSlot} held for ${secsLeft / 60}:${(secsLeft % 60).toString().padStart(2, '0')}",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                                TextButton(onClick = onReleaseHold) { Text("Release") }
                            }
                        }
                    }
                }
            }

            // Real-time Slot Grid
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("3. Choose Time Slot", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${doctor.slotDurationMinutes} min slots", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    computedSlots.chunked(3).forEach { rowSlots ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowSlots.forEach { slot ->
                                SlotChip(
                                    slot = slot,
                                    selected = selectedSlot?.slotKey == slot.slotKey,
                                    isHeldByMe = slot.holderUserId == currentUserId,
                                    onClick = { selectedSlot = slot },
                                    modifier = Modifier.weight(1f).testTag("slot_${slot.timeSlot.replace(":", "")}"),
                                )
                            }
                            repeat(3 - rowSlots.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Slots are locked atomically via Firestore transactions. Booked slots hide patient identity.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Patient Details & Hold / Confirm CTAs
            item {
                Text("4. Patient Details & Confirm", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = patientName,
                            onValueChange = { patientName = it },
                            label = { Text("Patient Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = patientPhone,
                            onValueChange = { patientPhone = it },
                            label = { Text("Contact Phone (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = visitReason,
                            onValueChange = { visitReason = it },
                            label = { Text("Reason for visit (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val slot = selectedSlot ?: return@OutlinedButton
                                    onHoldSlot(doctor, selectedBranch, selectedDate.dateIso, slot.timeSlot)
                                },
                                enabled = selectedSlot != null && !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("hold_slot_button"),
                            ) {
                                Text("Hold 5 min")
                            }
                            Button(
                                onClick = {
                                    val slot = selectedSlot ?: return@Button
                                    onConfirmBooking(
                                        doctor,
                                        selectedBranch,
                                        selectedDate.dateIso,
                                        slot.timeSlot,
                                        patientName.ifBlank { "Patient" },
                                        patientPhone,
                                        visitReason,
                                    ) { appt ->
                                        confirmedAppt = appt
                                    }
                                },
                                enabled = selectedSlot != null && patientName.isNotBlank() && !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(50.dp)
                                    .testTag("confirm_booking_button"),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text("Confirm Booking")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmedAppt != null) {
        val appt = confirmedAppt!!
        AlertDialog(
            onDismissRequest = { confirmedAppt = null },
            icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
            title = { Text("Appointment Confirmed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Reference: ${appt.bookingReference}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("${appt.doctorName} (${appt.doctorSpecialization})")
                    Text("${appt.dateIso} at ${appt.timeSlot} (${appt.timezone})")
                    Text("Location: ${appt.branchName}")
                    Text("Consultation fee: ${formatCurrencyMinor(appt.feeMinor, appt.currency)} (pay at clinic)")
                }
            },
            confirmButton = {
                Button(onClick = {
                    confirmedAppt = null
                    onGoToAppointments()
                }) {
                    Text("View My Appointments")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmedAppt = null }) { Text("Done") }
            },
        )
    }
}
