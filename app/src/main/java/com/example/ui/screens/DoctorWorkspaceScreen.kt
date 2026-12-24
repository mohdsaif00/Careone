package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.AvailabilityEngine
import com.example.data.Branch
import com.example.data.Doctor
import com.example.data.SlotLock
import com.example.data.SlotStatus
import com.example.ui.components.DoctorAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge

@Composable
fun DoctorWorkspaceScreen(
    doctors: List<Doctor>,
    branches: List<Branch>,
    appointments: List<Appointment>,
    slotLocks: List<SlotLock>,
    currentUserId: String,
    onWatchAvailability: (String, String, String) -> Unit,
    onUpdateAppointmentStatus: (Appointment, AppointmentStatus) -> Unit,
    onCreatePrescription: (Appointment, String, String, String, String) -> Unit,
    onUpdateSchedule: (String, Long, Long, Long, Long) -> Unit,
    onToggleBlockSlot: (Doctor, Branch, String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (doctors.isEmpty()) {
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                title = "No doctor workspace assigned",
                subtitle = "Seed demo catalog to preview the doctor schedule, consultation queue, and prescription workflow.",
                icon = Icons.Outlined.MedicalServices,
            )
        }
        return
    }

    val doctor = doctors.firstOrNull { it.doctorUserId == currentUserId } ?: doctors.first()
    val branch = branches.firstOrNull { it.id in doctor.branchIds } ?: Branch(
        id = doctor.branchIds.firstOrNull() ?: "br_default",
        tenantId = doctor.tenantId,
        adminUid = doctor.adminUid,
        name = doctor.clinicName,
        timezone = "Asia/Kolkata",
    )
    val myAppts = appointments.filter { it.doctorId == doctor.id }
    val dates = remember { AvailabilityEngine.upcomingDates(5) }
    var selectedDate by remember { mutableStateOf(dates.first()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var rxTarget by remember { mutableStateOf<Appointment?>(null) }

    LaunchedEffect(doctor.id, branch.id, selectedDate.dateIso) {
        onWatchAvailability(doctor.id, branch.id, selectedDate.dateIso)
    }

    val computedSlots = remember(doctor, branch.id, selectedDate.dateIso, slotLocks, currentUserId) {
        AvailabilityEngine.computeSlots(doctor, branch.id, selectedDate.dateIso, slotLocks, currentUserId)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DoctorAvatar(doctor.avatarKey, doctor.publicName, size = 50.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(doctor.publicName, style = MaterialTheme.typography.titleMedium)
                    Text("${doctor.specializationName} • ${branch.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Queue (${myAppts.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Schedule & Blocks") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedTab == 0) {
                if (myAppts.isEmpty()) {
                    item {
                        EmptyStateCard("No patient visits queued", "Confirmed appointments booked with this doctor appear here.")
                    }
                } else {
                    items(myAppts, key = { it.id }) { appt ->
                        val st = AppointmentStatus.fromWire(appt.status)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${appt.bookingReference} • ${appt.dateIso} ${appt.timeSlot}", style = MaterialTheme.typography.labelSmall)
                                    StatusBadge(st.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Text(appt.patientName, style = MaterialTheme.typography.titleMedium)
                                if (appt.visitReason.isNotBlank()) {
                                    Text("Reason: ${appt.visitReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (st == AppointmentStatus.CONFIRMED) {
                                        OutlinedButton(onClick = { onUpdateAppointmentStatus(appt, AppointmentStatus.ARRIVED) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Arrived") }
                                    }
                                    if (st == AppointmentStatus.CONFIRMED || st == AppointmentStatus.ARRIVED) {
                                        OutlinedButton(onClick = { onUpdateAppointmentStatus(appt, AppointmentStatus.IN_CONSULTATION) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Start") }
                                    }
                                    if (st == AppointmentStatus.ARRIVED || st == AppointmentStatus.IN_CONSULTATION) {
                                        Button(onClick = { onUpdateAppointmentStatus(appt, AppointmentStatus.COMPLETED) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Complete") }
                                    }
                                }
                                if (st != AppointmentStatus.CANCELLED) {
                                    OutlinedButton(
                                        onClick = { rxTarget = appt },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Text("Author & Share Visit Note / Rx")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    var startHr by remember(doctor.workStartHour) { mutableStateOf(doctor.workStartHour.toString()) }
                    var endHr by remember(doctor.workEndHour) { mutableStateOf(doctor.workEndHour.toString()) }
                    var durMin by remember(doctor.slotDurationMinutes) { mutableStateOf(doctor.slotDurationMinutes.toString()) }
                    var bufMin by remember(doctor.bufferMinutes) { mutableStateOf(doctor.bufferMinutes.toString()) }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Working Hours & Slot Buffers", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = startHr, onValueChange = { startHr = it.filter(Char::isDigit) }, label = { Text("Start Hr") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = endHr, onValueChange = { endHr = it.filter(Char::isDigit) }, label = { Text("End Hr") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = durMin, onValueChange = { durMin = it.filter(Char::isDigit) }, label = { Text("Duration (m)") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(value = bufMin, onValueChange = { bufMin = it.filter(Char::isDigit) }, label = { Text("Buffer (m)") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Button(
                                onClick = {
                                    onUpdateSchedule(
                                        doctor.id,
                                        startHr.toLongOrNull() ?: 9L,
                                        endHr.toLongOrNull() ?: 17L,
                                        durMin.toLongOrNull() ?: 30L,
                                        bufMin.toLongOrNull() ?: 0L,
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) { Text("Save Working Hours") }
                        }
                    }
                }
                item {
                    Text("Block / Unblock Individual Slots", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(dates) { d ->
                            FilterChip(
                                selected = selectedDate.dateIso == d.dateIso,
                                onClick = { selectedDate = d },
                                label = { Text("${d.dayLabel} ${d.shortDate}") },
                            )
                        }
                    }
                }
                items(computedSlots.chunked(2)) { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { slot ->
                            val isBlocked = slot.status == SlotStatus.BLOCKED
                            val isBooked = slot.status == SlotStatus.BOOKED
                            OutlinedButton(
                                onClick = { onToggleBlockSlot(doctor, branch, selectedDate.dateIso, slot.timeSlot, isBlocked) },
                                enabled = !isBooked,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(50.dp),
                            ) {
                                Text(
                                    when {
                                        isBooked -> "${slot.displayTime} (Booked)"
                                        isBlocked -> "${slot.displayTime} (Unblock)"
                                        else -> "${slot.displayTime} (Block)"
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (rxTarget != null) {
        val appt = rxTarget!!
        var note by remember { mutableStateOf("") }
        var meds by remember { mutableStateOf("") }
        var advice by remember { mutableStateOf("") }
        var docRef by remember { mutableStateOf("visit-summary-${appt.bookingReference}.pdf") }
        AlertDialog(
            onDismissRequest = { rxTarget = null },
            title = { Text("Author Visit Note (${appt.bookingReference})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Doctor-authored only. Stored privately for ${appt.patientName}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Clinical Summary / Observation") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = meds, onValueChange = { meds = it }, label = { Text("Items (one per line)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                    OutlinedTextField(value = advice, onValueChange = { advice = it }, label = { Text("Follow-up Note") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = docRef, onValueChange = { docRef = it }, label = { Text("Document Reference Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = note.isNotBlank(),
                    onClick = {
                        onCreatePrescription(appt, note, meds, advice, docRef)
                        rxTarget = null
                    },
                ) { Text("Share Securely") }
            },
            dismissButton = { TextButton(onClick = { rxTarget = null }) { Text("Cancel") } },
        )
    }
}
