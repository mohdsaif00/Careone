package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.AvailabilityEngine
import com.example.data.Doctor
import com.example.data.NotificationItem
import com.example.data.Prescription
import com.example.data.formatCurrencyMinor
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge

@Composable
fun AppointmentsRecordsScreen(
    appointments: List<Appointment>,
    prescriptions: List<Prescription>,
    notifications: List<NotificationItem>,
    doctors: List<Doctor>,
    onCancelAppointment: (Appointment, String) -> Unit,
    onRescheduleAppointment: (Appointment, Doctor, String, String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var cancelTarget by remember { mutableStateOf<Appointment?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var rescheduleTarget by remember { mutableStateOf<Appointment?>(null) }
    var selectedNewDate by remember { mutableStateOf(AvailabilityEngine.upcomingDates(7).first().dateIso) }
    var selectedNewTime by remember { mutableStateOf("10:00") }

    val unreadCount = notifications.count { !it.readStatus }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Visits (${appointments.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Records (${prescriptions.size})") },
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(if (unreadCount > 0) "Alerts ($unreadCount)" else "Alerts") },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    if (appointments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No appointments yet",
                                subtitle = "Book a slot from the Discover tab to see your visit reference and status timeline here.",
                                icon = Icons.Outlined.CalendarMonth,
                            )
                        }
                    } else {
                        items(appointments, key = { it.id }) { appt ->
                            AppointmentCard(
                                appointment = appt,
                                onCancel = {
                                    cancelReason = ""
                                    cancelTarget = appt
                                },
                                onReschedule = {
                                    selectedNewDate = appt.dateIso
                                    selectedNewTime = appt.timeSlot
                                    rescheduleTarget = appt
                                },
                            )
                        }
                    }
                }
                1 -> {
                    if (prescriptions.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No shared prescriptions or notes",
                                subtitle = "Doctor-authored visit notes shared securely with your account will appear here.",
                                icon = Icons.Outlined.Description,
                            )
                        }
                    } else {
                        items(prescriptions, key = { it.id }) { rx ->
                            PrescriptionCard(rx)
                        }
                    }
                }
                2 -> {
                    if (notifications.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No notifications yet",
                                subtitle = "Booking confirmations, cancellations, and shared-record alerts appear here without sensitive medical details.",
                                icon = Icons.Outlined.Notifications,
                            )
                        }
                    } else {
                        items(notifications, key = { it.id }) { notif ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (notif.readStatus) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!notif.readStatus) onMarkNotificationRead(notif.id)
                                    },
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(notif.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusBadge(
                                            label = notif.channel.uppercase(),
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!notif.readStatus) {
                                        Text(
                                            "Tap to mark read",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (cancelTarget != null) {
        val target = cancelTarget!!
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Cancel ${target.bookingReference}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This will atomically release the slot on ${target.dateIso} at ${target.timeSlot} so other patients can book it.")
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelAppointment(target, cancelReason)
                        cancelTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Cancel Visit") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Keep") }
            },
        )
    }

    if (rescheduleTarget != null) {
        val target = rescheduleTarget!!
        val doc = doctors.firstOrNull { it.id == target.doctorId }
        val dateOpts = remember { AvailabilityEngine.upcomingDates(7) }
        val slotTimes = remember(doc) {
            val start = doc?.workStartHour?.toInt() ?: 9
            val end = doc?.workEndHour?.toInt() ?: 17
            (start until end).flatMap { h ->
                listOf(String.format("%02d:00", h), String.format("%02d:30", h))
            }.take(10)
        }
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            title = { Text("Reschedule ${target.bookingReference}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose new date:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(dateOpts) { d ->
                            FilterChip(
                                selected = selectedNewDate == d.dateIso,
                                onClick = { selectedNewDate = d.dateIso },
                                label = { Text("${d.dayLabel} ${d.shortDate}") },
                            )
                        }
                    }
                    Text("Choose new time:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(slotTimes) { t ->
                            FilterChip(
                                selected = selectedNewTime == t,
                                onClick = { selectedNewTime = t },
                                label = { Text(t) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = doc != null,
                    onClick = {
                        if (doc != null) onRescheduleAppointment(target, doc, selectedNewDate, selectedNewTime)
                        rescheduleTarget = null
                    },
                ) { Text("Swap Slot") }
            },
            dismissButton = {
                TextButton(onClick = { rescheduleTarget = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun AppointmentCard(
    appointment: Appointment,
    onCancel: () -> Unit,
    onReschedule: () -> Unit,
) {
    val st = AppointmentStatus.fromWire(appointment.status)
    val (bg, fg) = when (st) {
        AppointmentStatus.CONFIRMED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        AppointmentStatus.ARRIVED, AppointmentStatus.IN_CONSULTATION -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        AppointmentStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
        AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    val canMutate = st == AppointmentStatus.CONFIRMED || st == AppointmentStatus.ARRIVED

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("appointment_card_${appointment.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(appointment.bookingReference, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                StatusBadge(st.label, bg, fg)
            }
            Text(appointment.doctorName, style = MaterialTheme.typography.titleMedium)
            Text(
                "${appointment.doctorSpecialization} • ${appointment.branchName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${appointment.dateIso} • ${appointment.timeSlot}", style = MaterialTheme.typography.labelLarge)
                    Text(formatCurrencyMinor(appointment.feeMinor, appointment.currency), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (appointment.visitReason.isNotBlank()) {
                Text("Reason: ${appointment.visitReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (canMutate) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onReschedule,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Reschedule") }
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) { Text("Cancel") }
                }
            }
        }
    }
}

@Composable
private fun PrescriptionCard(rx: Prescription) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ref ${rx.bookingReference} • v${rx.version}", style = MaterialTheme.typography.labelSmall)
                StatusBadge(
                    "Private Record",
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(rx.doctorName, style = MaterialTheme.typography.titleMedium)
            Text("Visit note: ${rx.diagnosisNote}", style = MaterialTheme.typography.bodyMedium)
            if (rx.medications.isNotEmpty()) {
                Text("Doctor-authored items:", style = MaterialTheme.typography.labelMedium)
                rx.medications.forEach { med ->
                    Text("• $med", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (rx.adviceNote.isNotBlank()) {
                Text("Follow-up note: ${rx.adviceNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (rx.documentRefName.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text("Attachment ref: ${rx.documentRefName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
