package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.UserAccount
import com.example.data.WorkspaceRole
import com.example.ui.components.StatusBadge

@Composable
fun ProfileScreen(
    userAccount: UserAccount?,
    email: String,
    defaultName: String,
    isSuperAdmin: Boolean,
    activeWorkspace: WorkspaceRole,
    onSwitchWorkspace: (WorkspaceRole) -> Unit,
    onSavePreferences: (String, String, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayName by remember(userAccount?.displayName) { mutableStateOf(userAccount?.displayName?.ifBlank { defaultName } ?: defaultName) }
    var phone by remember(userAccount?.phone) { mutableStateOf(userAccount?.phone.orEmpty()) }
    var emailNotif by remember(userAccount?.emailNotifications) { mutableStateOf(userAccount?.emailNotifications ?: true) }
    var smsNotif by remember(userAccount?.smsNotifications) { mutableStateOf(userAccount?.smsNotifications ?: false) }
    var waNotif by remember(userAccount?.whatsappNotifications) { mutableStateOf(userAccount?.whatsappNotifications ?: false) }
    var consent by remember(userAccount?.privacyConsentAccepted) { mutableStateOf(userAccount?.privacyConsentAccepted ?: true) }
    var showPolicyDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(displayName.ifBlank { defaultName }, style = MaterialTheme.typography.titleLarge)
                        Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (isSuperAdmin) {
                            StatusBadge("Super Admin Verified", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
            }
        }

        // Workspace switcher
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Active Role Workspace", style = MaterialTheme.typography.titleMedium)
                    Text("Server-side Firestore rules enforce access independently of UI navigation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkspaceRole.entries.forEach { role ->
                            FilterChip(
                                selected = activeWorkspace == role,
                                onClick = { onSwitchWorkspace(role) },
                                label = { Text(role.label) },
                                enabled = role != WorkspaceRole.ADMIN || isSuperAdmin,
                            )
                        }
                    }
                }
            }
        }

        // Profile & consent preferences
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Profile & Notification Preferences", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    PrefRow("Email Confirmations", "Receive booking references by email", emailNotif) { emailNotif = it }
                    PrefRow("SMS Reminders", "Subject to provider setup & no medical text", smsNotif) { smsNotif = it }
                    PrefRow("WhatsApp Updates", "Opt-in only via approved business API", waNotif) { waNotif = it }
                    PrefRow("Data Processing Consent", "Allow appointment coordination with selected clinics", consent) { consent = it }
                    Button(
                        onClick = { onSavePreferences(displayName, phone, emailNotif, smsNotif, waNotif, consent) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_preferences_button"),
                    ) { Text("Save Preferences") }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = { showPolicyDialog = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Outlined.PrivacyTip, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Privacy, Terms & Cancellation Policy")
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Sign Out")
            }
        }
    }

    if (showPolicyDialog) {
        AlertDialog(
            onDismissRequest = { showPolicyDialog = false },
            title = { Text("Privacy & Cancellation Policy") },
            text = {
                Text(
                    "• HealthConnect is strictly for doctor discovery and appointment management — not diagnosis, emergency triage, or medical advice.\n\n" +
                        "• Multi-tenant isolation protects patient appointments and prescriptions.\n\n" +
                        "• Cancellations release booked slots atomically so other patients may book them.\n\n" +
                        "• SMS/WhatsApp reminders never include sensitive medical details.\n\n" +
                        "• All sample clinic and doctor entries in this demo build are clearly marked DEMO DATA.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPolicyDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun PrefRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
