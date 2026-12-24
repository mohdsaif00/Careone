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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.AuditLog
import com.example.data.Doctor
import com.example.data.SubscriptionPlan
import com.example.data.Tenant
import com.example.data.TenantSubscription
import com.example.data.formatCurrencyMinor
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.VerificationBadge

@Composable
fun SuperAdminScreen(
    isSuperAdmin: Boolean,
    tenants: List<Tenant>,
    doctors: List<Doctor>,
    appointments: List<Appointment>,
    plans: List<SubscriptionPlan>,
    subscriptions: List<TenantSubscription>,
    auditLogs: List<AuditLog>,
    onSeedDemo: () -> Unit,
    onSetTenantStatus: (String, String) -> Unit,
    onSetTenantVerification: (String, String) -> Unit,
    onSetDoctorVerification: (String, String, String) -> Unit,
    onUpdatePlan: (String, Long, Long, Long, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isSuperAdmin) {
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                title = "Restricted Super Admin Console",
                subtitle = "Server-side Firestore security rules restrict platform administration to verified Super Admin accounts.",
                icon = Icons.Outlined.AdminPanelSettings,
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab, containerColor = MaterialTheme.colorScheme.surface) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Verify") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Plans") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Audit") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (selectedTab) {
                0 -> {
                    item {
                        val activeTenants = tenants.count { it.status == "active" }
                        val suspendedTenants = tenants.count { it.status == "suspended" }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Tenants", tenants.size.toString(), "$activeTenants active • $suspendedTenants suspended", modifier = Modifier.weight(1f))
                            MetricCard("Doctors", doctors.size.toString(), "${doctors.count { it.verificationStatus == "pending" }} pending", MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        val activeSubs = subscriptions.filter { it.status == "active" }
                        val mrrMinor = activeSubs.sumOf { if (it.billingInterval == "annual") it.amountMinor / 12L else it.amountMinor }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricCard("Appointments", appointments.size.toString(), "Platform-wide", modifier = Modifier.weight(1f))
                            MetricCard("Est. MRR", formatCurrencyMinor(mrrMinor), "${activeSubs.size} active subs", MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                        }
                    }
                    item {
                        OutlinedButton(onClick = onSeedDemo, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null)
                            Spacer(Modifier.padding(horizontal = 4.dp))
                            Text("Seed Demo Catalog (If Empty)")
                        }
                    }
                    item { Text("All Tenants (${tenants.size})", style = MaterialTheme.typography.titleMedium) }
                    items(tenants, key = { it.id }) { tenant ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tenant.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${tenant.city} • Plan: ${tenant.planId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusBadge(
                                        tenant.status.uppercase(),
                                        if (tenant.status == "active") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                        if (tenant.status == "active") MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (tenant.status == "active") {
                                        OutlinedButton(
                                            onClick = { onSetTenantStatus(tenant.id, "suspended") },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) { Text("Suspend") }
                                    } else {
                                        Button(
                                            onClick = { onSetTenantStatus(tenant.id, "active") },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) { Text("Reactivate") }
                                    }
                                    if (tenant.verificationStatus != "verified") {
                                        Button(
                                            onClick = { onSetTenantVerification(tenant.id, "verified") },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                        ) { Text("Verify Clinic") }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val pendingDocs = doctors.filter { it.verificationStatus == "pending" }
                    item { Text("Pending Doctor Verifications (${pendingDocs.size})", style = MaterialTheme.typography.titleMedium) }
                    if (pendingDocs.isEmpty()) {
                        item { EmptyStateCard("Queue clear", "All doctor profiles have been reviewed.") }
                    } else {
                        items(pendingDocs, key = { it.id }) { doc ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(doc.publicName, style = MaterialTheme.typography.titleMedium)
                                        VerificationBadge(doc.verificationStatus)
                                    }
                                    Text("${doc.specializationName} • ${doc.qualification}", style = MaterialTheme.typography.bodySmall)
                                    Text("Clinic: ${doc.clinicName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onSetDoctorVerification(doc.id, doc.tenantId, "rejected") }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Reject") }
                                        Button(onClick = { onSetDoctorVerification(doc.id, doc.tenantId, "verified") }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Approve") }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    item { Text("Editable Database Plans", style = MaterialTheme.typography.titleMedium) }
                    items(plans, key = { it.id }) { plan ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(plan.name, style = MaterialTheme.typography.titleMedium)
                                    Text("${formatCurrencyMinor(plan.priceMonthlyMinor)}/mo", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text("Annual: ${formatCurrencyMinor(plan.priceAnnualMinor)}/yr • ${plan.doctorLimit} doctors • ${plan.branchLimit} branch(es)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = { editingPlan = plan }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    Text("Edit Price & Limits")
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item { Text("Immutable Audit Trail (${auditLogs.size})", style = MaterialTheme.typography.titleMedium) }
                    if (auditLogs.isEmpty()) {
                        item { EmptyStateCard("No audit logs yet", "Every sensitive admin, verification, and prescription action is appended here.") }
                    } else {
                        items(auditLogs, key = { it.id }) { log ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(log.action, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(log.resourceType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall)
                                    Text("By ${log.actorEmail} • Tenant: ${log.tenantId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingPlan != null) {
        val p = editingPlan!!
        var mo by remember { mutableStateOf((p.priceMonthlyMinor / 100L).toString()) }
        var yr by remember { mutableStateOf((p.priceAnnualMinor / 100L).toString()) }
        var dLim by remember { mutableStateOf(p.doctorLimit.toString()) }
        var bLim by remember { mutableStateOf(p.branchLimit.toString()) }
        AlertDialog(
            onDismissRequest = { editingPlan = null },
            title = { Text("Edit ${p.name} Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mo, onValueChange = { mo = it.filter(Char::isDigit) }, label = { Text("Monthly Price (INR)") }, singleLine = true)
                    OutlinedTextField(value = yr, onValueChange = { yr = it.filter(Char::isDigit) }, label = { Text("Annual Price (INR)") }, singleLine = true)
                    OutlinedTextField(value = dLim, onValueChange = { dLim = it.filter(Char::isDigit) }, label = { Text("Doctor Limit") }, singleLine = true)
                    OutlinedTextField(value = bLim, onValueChange = { bLim = it.filter(Char::isDigit) }, label = { Text("Branch Limit") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePlan(
                        p.id,
                        mo.toLongOrNull() ?: (p.priceMonthlyMinor / 100L),
                        yr.toLongOrNull() ?: (p.priceAnnualMinor / 100L),
                        dLim.toLongOrNull() ?: p.doctorLimit,
                        bLim.toLongOrNull() ?: p.branchLimit,
                    )
                    editingPlan = null
                }) { Text("Save Plan") }
            },
            dismissButton = { TextButton(onClick = { editingPlan = null }) { Text("Cancel") } },
        )
    }
}
