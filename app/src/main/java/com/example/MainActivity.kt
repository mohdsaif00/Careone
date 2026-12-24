package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.BookingRepository
import com.example.data.Doctor
import com.example.data.HealthConnectRepository
import com.example.data.PLATFORM_BRAND_NAME
import com.example.data.WorkspaceRole
import com.example.ui.HealthConnectViewModel
import com.example.ui.components.FeedbackBanners
import com.example.ui.screens.AppointmentsRecordsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClinicDashboardScreen
import com.example.ui.screens.DoctorProfileBookingScreen
import com.example.ui.screens.DoctorWorkspaceScreen
import com.example.ui.screens.PatientHomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SuperAdminScreen
import com.example.ui.theme.HealthConnectTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HealthConnectTheme {
                HealthConnectAppRoot()
            }
        }
    }
}

@Composable
private fun HealthConnectAppRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val vm: HealthConnectViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        HealthConnectViewModel(
                            repository = HealthConnectRepository(db),
                            bookingRepository = BookingRepository(db),
                            currentUserId = user.uid,
                            currentUserEmail = user.email.orEmpty(),
                            currentUserDisplayName = user.displayName.orEmpty().ifBlank { "Member" },
                            isEmailVerified = user.isEmailVerified,
                        )
                    }
                },
            )
            HealthConnectMainShell(vm)
        }
    }
}

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DISCOVER("Discover", Icons.Filled.Search, Icons.Outlined.Search),
    VISITS("Visits", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    PORTAL("Portal", Icons.Filled.Business, Icons.Outlined.Business),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthConnectMainShell(vm: HealthConnectViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val activeWorkspace by vm.activeWorkspace.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val specializations by vm.specializations.collectAsStateWithLifecycle()
    val tenants by vm.tenants.collectAsStateWithLifecycle()
    val branches by vm.branches.collectAsStateWithLifecycle()
    val doctors by vm.doctors.collectAsStateWithLifecycle()
    val plans by vm.plans.collectAsStateWithLifecycle()
    val subscriptions by vm.subscriptions.collectAsStateWithLifecycle()
    val members by vm.tenantMembers.collectAsStateWithLifecycle()
    val patientAppts by vm.patientAppointments.collectAsStateWithLifecycle()
    val managedAppts by vm.managedAppointments.collectAsStateWithLifecycle()
    val patientRx by vm.patientPrescriptions.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogs.collectAsStateWithLifecycle()
    val userAccount by vm.userAccount.collectAsStateWithLifecycle()
    val activeSlotLocks by vm.activeSlotLocks.collectAsStateWithLifecycle()
    val activeHold by vm.activeHold.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val selectedSpecialty by vm.selectedSpecialtySlug.collectAsStateWithLifecycle()
    val selectedCity by vm.selectedCity.collectAsStateWithLifecycle()
    val sortOption by vm.sortOption.collectAsStateWithLifecycle()
    val verifiedOnly by vm.verifiedOnly.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val errorBanner by vm.errorBanner.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DISCOVER) }
    var selectedDoctor by remember { mutableStateOf<Doctor?>(null) }

    if (selectedDoctor != null) {
        val doc = doctors.firstOrNull { it.id == selectedDoctor!!.id } ?: selectedDoctor!!
        DoctorProfileBookingScreen(
            doctor = doc,
            branches = branches,
            slotLocks = activeSlotLocks,
            activeHold = activeHold,
            currentUserId = vm.currentUserId,
            defaultPatientName = userAccount?.displayName?.ifBlank { vm.currentUserDisplayName } ?: vm.currentUserDisplayName,
            defaultPatientPhone = userAccount?.phone.orEmpty(),
            isBusy = isBusy,
            statusMessage = statusBanner,
            errorMessage = errorBanner,
            onWatchAvailability = vm::watchSlotAvailability,
            onHoldSlot = vm::holdSlot,
            onReleaseHold = vm::releaseActiveHold,
            onConfirmBooking = { d, b, dateIso, time, name, phone, reason, cb ->
                vm.confirmBooking(d, b, dateIso, time, name, phone, reason, "app", cb)
            },
            onDismissBanners = vm::clearBanners,
            onBack = { selectedDoctor = null },
            onGoToAppointments = {
                selectedDoctor = null
                currentTab = AppTab.VISITS
            },
        )
        return
    }

    val portalLabel = when (activeWorkspace) {
        WorkspaceRole.DOCTOR -> "Doctor"
        WorkspaceRole.ADMIN -> "Admin"
        else -> "Clinic"
    }
    val portalIconSelected = when (activeWorkspace) {
        WorkspaceRole.DOCTOR -> Icons.Filled.MedicalServices
        WorkspaceRole.ADMIN -> Icons.Filled.AdminPanelSettings
        else -> Icons.Filled.Business
    }
    val portalIconUnselected = when (activeWorkspace) {
        WorkspaceRole.DOCTOR -> Icons.Outlined.MedicalServices
        WorkspaceRole.ADMIN -> Icons.Outlined.AdminPanelSettings
        else -> Icons.Outlined.Business
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = when (currentTab) {
                                    AppTab.DISCOVER -> PLATFORM_BRAND_NAME
                                    AppTab.VISITS -> "Appointments & Records"
                                    AppTab.PORTAL -> "$portalLabel Workspace"
                                    AppTab.PROFILE -> "Profile & Preferences"
                                },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = if (vm.isSuperAdmin) "Super Admin • Demo Sandbox" else "Sample Healthcare Marketplace",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val label = if (tab == AppTab.PORTAL) portalLabel else tab.label
                            val selected = currentTab == tab
                            val icon = if (tab == AppTab.PORTAL) {
                                if (selected) portalIconSelected else portalIconUnselected
                            } else {
                                if (selected) tab.selectedIcon else tab.unselectedIcon
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val label = if (tab == AppTab.PORTAL) portalLabel else tab.label
                            val selected = currentTab == tab
                            val icon = if (tab == AppTab.PORTAL) {
                                if (selected) portalIconSelected else portalIconUnselected
                            } else {
                                if (selected) tab.selectedIcon else tab.unselectedIcon
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (!statusBanner.isNullOrBlank() || !errorBanner.isNullOrBlank()) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            FeedbackBanners(statusBanner, errorBanner, vm::clearBanners)
                        }
                    }
                    when (currentTab) {
                        AppTab.DISCOVER -> PatientHomeScreen(
                            categories = categories,
                            doctors = doctors,
                            tenants = tenants,
                            searchQuery = searchQuery,
                            selectedSpecialtySlug = selectedSpecialty,
                            selectedCity = selectedCity,
                            sortOption = sortOption,
                            verifiedOnly = verifiedOnly,
                            isSuperAdmin = vm.isSuperAdmin,
                            onSearchChange = vm::setSearchQuery,
                            onSelectSpecialty = vm::setSpecialtyFilter,
                            onSelectCity = vm::setCityFilter,
                            onSelectSort = vm::setSortOption,
                            onToggleVerifiedOnly = vm::setVerifiedOnly,
                            onDoctorClick = { selectedDoctor = it },
                            onSeedDemoClick = vm::seedDemoMarketplace,
                        )
                        AppTab.VISITS -> AppointmentsRecordsScreen(
                            appointments = patientAppts,
                            prescriptions = patientRx,
                            notifications = notifications,
                            doctors = doctors,
                            onCancelAppointment = vm::cancelAppointment,
                            onRescheduleAppointment = vm::rescheduleAppointment,
                            onMarkNotificationRead = vm::markNotificationRead,
                        )
                        AppTab.PORTAL -> when (activeWorkspace) {
                            WorkspaceRole.DOCTOR -> DoctorWorkspaceScreen(
                                doctors = doctors,
                                branches = branches,
                                appointments = managedAppts,
                                slotLocks = activeSlotLocks,
                                currentUserId = vm.currentUserId,
                                onWatchAvailability = vm::watchSlotAvailability,
                                onUpdateAppointmentStatus = vm::updateAppointmentStatus,
                                onCreatePrescription = vm::createPrescription,
                                onUpdateSchedule = vm::updateDoctorSchedule,
                                onToggleBlockSlot = vm::toggleBlockSlot,
                            )
                            WorkspaceRole.ADMIN -> SuperAdminScreen(
                                isSuperAdmin = vm.isSuperAdmin,
                                tenants = tenants,
                                doctors = doctors,
                                appointments = managedAppts,
                                plans = plans,
                                subscriptions = subscriptions,
                                auditLogs = auditLogs,
                                onSeedDemo = vm::seedDemoMarketplace,
                                onSetTenantStatus = vm::setTenantStatus,
                                onSetTenantVerification = vm::setTenantVerification,
                                onSetDoctorVerification = vm::setDoctorVerification,
                                onUpdatePlan = vm::updatePlan,
                            )
                            else -> ClinicDashboardScreen(
                                tenants = tenants,
                                branches = branches,
                                doctors = doctors,
                                appointments = managedAppts,
                                plans = plans,
                                subscriptions = subscriptions,
                                members = members,
                                specializations = specializations,
                                onAddDoctor = vm::addDoctor,
                                onAddBranch = vm::addBranch,
                                onUpdateAppointmentStatus = vm::updateAppointmentStatus,
                                onRequestPlanUpgrade = vm::requestPlanUpgrade,
                            )
                        }
                        AppTab.PROFILE -> ProfileScreen(
                            userAccount = userAccount,
                            email = vm.currentUserEmail,
                            defaultName = vm.currentUserDisplayName,
                            isSuperAdmin = vm.isSuperAdmin,
                            activeWorkspace = activeWorkspace,
                            onSwitchWorkspace = { role ->
                                vm.setWorkspace(role)
                                if (role != WorkspaceRole.PATIENT) currentTab = AppTab.PORTAL
                            },
                            onSavePreferences = vm::savePreferences,
                            onSignOut = { signOutUser(credentialManager, scope) },
                        )
                    }
                }
            }
        }
    }
}
