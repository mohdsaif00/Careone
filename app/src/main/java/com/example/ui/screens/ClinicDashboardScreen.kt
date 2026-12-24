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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.AppointmentStatus
import com.example.data.Branch
import com.example.data.Doctor
import com.example.data.Specialization
import com.example.data.SubscriptionPlan
import com.example.data.Tenant
import com.example.data.TenantMember
import com.example.data.TenantSubscription
import com.example.data.formatCurrencyMinor
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerificationBadge

@Composable
fun ClinicDashboardScreen(
    tenants: List<Tenant>,
    branches: List<Branch>,
    doctors: List<Doctor>,
    appointments: List<Appointment>,
    plans: List<SubscriptionPlan>,
    subscriptions: List<TenantSubscription>,
    members: List<TenantMember>,
    specializations: List<Specialization>,
    onAddDoctor: (Tenant, String, String, String, Specialization, Long, Long, String) -> Unit,
    onAddBranch: (Tenant, String, String, String, String, String, String) -> Unit,
    onUpdateAppointmentStatus: (Appointment, AppointmentStatus) -> Unit,
    onRequestPlanUpgrade: (Tenant, SubscriptionPlan, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tenants.isEmpty()) {
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                title = "No clinic tenants available",
                subtitle = "Seed demo data from the Discover or Admin tab to explore multi-tenant clinic management.",
                icon = Icons.Outlined.Business,
            )
        }
        return
    }

    var selectedTenantId by remember(tenants) { mutableStateOf(tenants.first().id) }
    val tenant = tenants.firstOrNull { it.id == selectedTenantId } ?: tenants.first()
    val tenantBranches = branches.filter { it.tenantId == tenant.id }
    val tenantDoctors = doctors.filter { it.tenantId == tenant.id }
    val tenantAppts = appointments.filter { it.tenantId == tenant.id }
    val tenantMembers = members.filter { it.tenantId == tenant.id }
    val tenantSub = subscriptions.firstOrNull { it.tenantId == tenant.id }
    val currentPlan = plans.firstOrNull { it.id == (tenantSub?.planId ?: tenant.planId) } ?: plans.firstOrNull()

    var selectedTab by remember { mutableIntStateOf(0) }
    var annualBilling by remember { mutableStateOf(false) }
    var showAddDoctorDialog by remember { mutableStateOf(false) }
    var showAddBranchDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Tenant switcher
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tenants, key = { it.id }) { t ->
                FilterChip(
                    selected = t.id == tenant.id,
                    onClick = { selectedTenantId = t.id },
                    label = { Text(t.name.substringBefore(" (")) },
                )
            }
        }

        TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Doctors") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Branches") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Billing") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tenant.name, style = MaterialTheme.typography.titleLarge)
                                Text("${tenant.city}, ${tenant.state} • ${tenant.operatingHours}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            VerificationBadge(tenant.verificationStatus)
                        }
                    }
                    item {
                        val completed = tenantAppts.count { it.status == "completed" }
                        val cancelled = tenantAppts.count { it.status == "cancelled" }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Appointments", tenantAppts.size.toString(), "$completed done • $cancelled cancelled", modifier = Modifier.weight(1f))
                            MetricCard("Active Doctors", tenantDoctors.count { it.activeStatus == "active" }.toString(), "Limit ${currentPlan?.doctorLimit ?: 2}", MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        val docCount = tenantDoctors.count { it.activeStatus == "active" }
                        val docLimit = (currentPlan?.doctorLimit ?: 2L).coerceAtLeast(1L)
                        val brCount = tenantBranches.count { it.status == "active" }
                        val brLimit = (currentPlan?.branchLimit ?: 1L).coerceAtLeast(1L)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Plan: ${currentPlan?.name ?: "Starter"}", style = MaterialTheme.typography.titleMedium)
                                    StatusBadge(
                                        (tenantSub?.status ?: "trial").uppercase(),
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Text("Doctors used: $docCount / $docLimit", style = MaterialTheme.typography.bodySmall)
                                LinearProgressIndicator(progress = { (docCount.toFloat() / docLimit).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                                Text("Branches used: $brCount / $brLimit", style = MaterialTheme.typography.bodySmall)
                                LinearProgressIndicator(progress = { (brCount.toFloat() / brLimit).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    item { Text("Recent Tenant Appointments", style = MaterialTheme.typography.titleMedium) }
                    if (tenantAppts.isEmpty()) {
                        item { EmptyStateCard("No appointments for this clinic", "Bookings made for this tenant will appear here.") }
                    } else {
                        items(tenantAppts.take(8), key = { it.id }) { appt ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${appt.bookingReference} • ${appt.patientName}", style = MaterialTheme.typography.titleSmall)
                                        StatusBadge(AppointmentStatus.fromWire(appt.status).label, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)
                                    }
                                    Text("${appt.doctorName} • ${appt.dateIso} ${appt.timeSlot}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (appt.status == "confirmed") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { onUpdateAppointmentStatus(appt, AppointmentStatus.ARRIVED) }, modifier = Modifier.height(48.dp)) { Text("Check In") }
                                            OutlinedButton(onClick = { onUpdateAppointmentStatus(appt, AppointmentStatus.NO_SHOW) }, modifier = Modifier.height(48.dp)) { Text("No-Show") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Text("Staff & RBAC Roster (${tenantMembers.size})", style = MaterialTheme.typography.titleMedium) }
                    items(tenantMembers, key = { it.id }) { mem ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mem.memberName, style = MaterialTheme.typography.titleSmall)
                                    Text("${mem.memberEmail} • ${mem.permissions.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusBadge(mem.memberRole.uppercase(), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Button(
                            onClick = { showAddDoctorDialog = true },
                            enabled = tenantBranches.isNotEmpty() && specializations.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("Add Doctor (Enforces Plan Limit)")
                        }
                    }
                    items(tenantDoctors, key = { it.id }) { doc ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(doc.publicName, style = MaterialTheme.typography.titleMedium)
                                    VerificationBadge(doc.verificationStatus)
                                }
                                Text("${doc.specializationName} • ${doc.qualification}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Fee: ${formatCurrencyMinor(doc.feeMinor, doc.currency)} • ${doc.workStartHour}:00–${doc.workEndHour}:00 (${doc.slotDurationMinutes} min)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        Button(
                            onClick = { showAddBranchDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null)
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("Add Branch (Enforces Plan Limit)")
                        }
                    }
                    items(tenantBranches, key = { it.id }) { br ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(br.name, style = MaterialTheme.typography.titleMedium)
                                Text("${br.address}, ${br.city}, ${br.state} ${br.postalCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Timezone: ${br.timezone} • ${br.contactPhone}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text(
                                    "Razorpay adapter mode: selecting a plan creates a pending_checkout request in Firestore. Live activation requires server-side webhook signature verification.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !annualBilling, onClick = { annualBilling = false }, label = { Text("Monthly Billing") })
                            FilterChip(selected = annualBilling, onClick = { annualBilling = true }, label = { Text("Annual Billing") })
                        }
                    }
                    items(plans.filter { it.active }, key = { it.id }) { plan ->
                        val isCurrent = currentPlan?.id == plan.id
                        val price = if (annualBilling) plan.priceAnnualMinor else plan.priceMonthlyMinor
                        val suffix = if (annualBilling) "/yr" else "/mo"
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(if (isCurrent) 2.dp else 1.dp, if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(plan.name, style = MaterialTheme.typography.titleLarge)
                                    Text(formatCurrencyMinor(price, plan.currency) + suffix, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Text("Up to ${plan.doctorLimit} doctors • ${plan.branchLimit} branch location(s)", style = MaterialTheme.typography.labelMedium)
                                plan.features.forEach { feat ->
                                    Text("• $feat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { onRequestPlanUpgrade(tenant, plan, if (annualBilling) "annual" else "monthly") },
                                    enabled = !isCurrent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text(if (isCurrent) "Current Plan" else "Request Plan Checkout")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDoctorDialog && tenantBranches.isNotEmpty() && specializations.isNotEmpty()) {
        var name by remember { mutableStateOf("") }
        var qual by remember { mutableStateOf("MBBS, MD (Demo)") }
        var feeStr by remember { mutableStateOf("700") }
        var expStr by remember { mutableStateOf("6") }
        var avatar by remember { mutableStateOf("female") }
        val spec = specializations.first()
        AlertDialog(
            onDismissRequest = { showAddDoctorDialog = false },
            title = { Text("Add Doctor to ${tenant.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Doctor Name (e.g. Dr. Sample X)") }, singleLine = true)
                    OutlinedTextField(value = qual, onValueChange = { qual = it }, label = { Text("Qualification") }, singleLine = true)
                    OutlinedTextField(value = feeStr, onValueChange = { feeStr = it.filter(Char::isDigit) }, label = { Text("Consultation Fee (INR)") }, singleLine = true)
                    OutlinedTextField(value = expStr, onValueChange = { expStr = it.filter(Char::isDigit) }, label = { Text("Years Experience") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = avatar == "female", onClick = { avatar = "female" }, label = { Text("Portrait A") })
                        FilterChip(selected = avatar == "male", onClick = { avatar = "male" }, label = { Text("Portrait B") })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onAddDoctor(tenant, tenantBranches.first().id, name, qual, spec, feeStr.toLongOrNull() ?: 700L, expStr.toLongOrNull() ?: 5L, avatar)
                        showAddDoctorDialog = false
                    },
                ) { Text("Add (Pending)") }
            },
            dismissButton = { TextButton(onClick = { showAddDoctorDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAddBranchDialog) {
        var bName by remember { mutableStateOf("") }
        var bAddr by remember { mutableStateOf("") }
        var bCity by remember { mutableStateOf(tenant.city) }
        var bPin by remember { mutableStateOf("400001") }
        AlertDialog(
            onDismissRequest = { showAddBranchDialog = false },
            title = { Text("Add Branch Location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bName, onValueChange = { bName = it }, label = { Text("Branch Name") }, singleLine = true)
                    OutlinedTextField(value = bAddr, onValueChange = { bAddr = it }, label = { Text("Address") }, singleLine = true)
                    OutlinedTextField(value = bCity, onValueChange = { bCity = it }, label = { Text("City") }, singleLine = true)
                    OutlinedTextField(value = bPin, onValueChange = { bPin = it.filter(Char::isDigit) }, label = { Text("Postal Code") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = bName.isNotBlank() && bAddr.isNotBlank(),
                    onClick = {
                        onAddBranch(tenant, bName, bAddr, bCity, tenant.state, bPin, tenant.contactPhone)
                        showAddBranchDialog = false
                    },
                ) { Text("Create Branch") }
            },
            dismissButton = { TextButton(onClick = { showAddBranchDialog = false }) { Text("Cancel") } },
        )
    }
}
