package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DiseaseCategory
import com.example.data.Doctor
import com.example.data.DoctorSortOption
import com.example.data.Tenant
import com.example.data.formatCurrencyMinor
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.DoctorAvatar
import com.example.ui.components.EmergencyDisclaimerBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionTitle
import com.example.ui.components.VerificationBadge
import com.example.ui.components.categoryIcon

@Composable
fun PatientHomeScreen(
    categories: List<DiseaseCategory>,
    doctors: List<Doctor>,
    tenants: List<Tenant>,
    searchQuery: String,
    selectedSpecialtySlug: String?,
    selectedCity: String,
    sortOption: DoctorSortOption,
    verifiedOnly: Boolean,
    isSuperAdmin: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectSpecialty: (String?) -> Unit,
    onSelectCity: (String) -> Unit,
    onSelectSort: (DoctorSortOption) -> Unit,
    onToggleVerifiedOnly: (Boolean) -> Unit,
    onDoctorClick: (Doctor) -> Unit,
    onSeedDemoClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cities = remember(doctors) {
        listOf("All Cities") + doctors.map { it.city }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredDoctors = remember(doctors, searchQuery, selectedSpecialtySlug, selectedCity, sortOption, verifiedOnly) {
        val q = searchQuery.trim().lowercase()
        val list = doctors.filter { doc ->
            val matchActive = doc.activeStatus == "active"
            val matchSpec = selectedSpecialtySlug == null || doc.specializationSlug == selectedSpecialtySlug
            val matchCity = selectedCity == "All Cities" || doc.city.equals(selectedCity, ignoreCase = true)
            val matchVerified = !verifiedOnly || doc.verificationStatus == "verified"
            val matchQuery = q.isEmpty() ||
                doc.publicName.lowercase().contains(q) ||
                doc.specializationName.lowercase().contains(q) ||
                doc.clinicName.lowercase().contains(q) ||
                doc.city.lowercase().contains(q) ||
                doc.departmentName.lowercase().contains(q)
            matchActive && matchSpec && matchCity && matchVerified && matchQuery
        }
        when (sortOption) {
            DoctorSortOption.EARLIEST -> list.sortedBy { it.workStartHour }
            DoctorSortOption.FEE_LOW -> list.sortedBy { it.feeMinor }
            DoctorSortOption.EXPERIENCE -> list.sortedByDescending { it.experienceYears }
            DoctorSortOption.VERIFIED -> list.sortedByDescending { it.verificationStatus == "verified" }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial Hero Card
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_hero_healthcare_1798134052920)
            } else null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .aspectRatio(16f / 9f),
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_healthcare_1798134052920,
                    contentDescription = "HealthConnect modern medical center",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE80A3663),
                                    Color(0xAA0D5FA8),
                                    Color(0x280D5FA8),
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.78f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DemoDataBadge()
                        Text(
                            text = "Find the right doctor.\nBook with confidence.",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "Real-time availability across independent clinics and hospitals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search disease, specialty, doctor, clinic, or city") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doctor_search_input"),
            )
        }

        // Emergency & demo notice
        item { EmergencyDisclaimerBar() }

        // Informational Disease Categories (not diagnosis)
        item {
            SectionTitle(
                title = "Browse by Care Category",
                subtitle = "Informational taxonomy linked to specialties — not a diagnosis",
                actionLabel = if (selectedSpecialtySlug != null) "Clear" else null,
                onAction = { onSelectSpecialty(null) },
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(categories.filter { it.active }, key = { it.id }) { cat ->
                    val selected = selectedSpecialtySlug == cat.specialtySlug
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .width(126.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSelectSpecialty(if (selected) null else cat.specialtySlug)
                            }
                            .testTag("category_${cat.slug}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) Color.White.copy(alpha = 0.2f)
                                        else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = categoryIcon(cat.iconKey),
                                    contentDescription = null,
                                    tint = if (selected) Color.White else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = cat.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) Color.White.copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // City, Verified & Transparent Sort controls
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cities) { city ->
                        FilterChip(
                            selected = selectedCity == city,
                            onClick = { onSelectCity(city) },
                            label = { Text(city) },
                            leadingIcon = if (city != "All Cities") {
                                { Icon(Icons.Outlined.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                        )
                    }
                    item {
                        FilterChip(
                            selected = verifiedOnly,
                            onClick = { onToggleVerifiedOnly(!verifiedOnly) },
                            label = { Text("Verified Only") },
                        )
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Sort:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(DoctorSortOption.entries) { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { onSelectSort(opt) },
                            label = { Text(opt.label) },
                        )
                    }
                }
            }
        }

        // Doctor Directory Header
        item {
            SectionTitle(
                title = "Doctors & Specialists",
                subtitle = "${filteredDoctors.size} sample listing(s) • Transparent sorting, no paid medical rankings",
            )
        }

        if (doctors.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No clinic listings loaded yet",
                    subtitle = if (isSuperAdmin) {
                        "Tap below to populate clearly labelled sample clinics, branches, doctors, and subscription plans."
                    } else {
                        "Sample directory listings will appear once the platform admin seeds the demo catalog."
                    },
                )
                if (isSuperAdmin) {
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSeedDemoClick,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("seed_demo_button"),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Load Demo Healthcare Catalog")
                    }
                }
            }
        } else if (filteredDoctors.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No matching doctors",
                    subtitle = "Try clearing your search or selecting All Cities.",
                )
            }
        } else {
            items(filteredDoctors, key = { it.id }) { doctor ->
                DoctorDirectoryCard(
                    doctor = doctor,
                    onClick = { onDoctorClick(doctor) },
                )
            }
        }

        // Featured Clinics section
        if (tenants.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionTitle(
                    title = "Partner Clinics & Hospitals",
                    subtitle = "Multi-tenant verified & pending sample facilities",
                )
            }
            items(tenants.take(3), key = { it.id }) { tenant ->
                ClinicPreviewCard(
                    tenant = tenant,
                    onClick = { onSearchChange(tenant.name.substringBefore(" (")) },
                )
            }
        }
    }
}

@Composable
private fun DoctorDirectoryCard(
    doctor: Doctor,
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("doctor_card_${doctor.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DoctorAvatar(
                    avatarKey = doctor.avatarKey,
                    contentDescription = "Sample portrait of ${doctor.publicName}",
                    size = 62.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VerificationBadge(doctor.verificationStatus)
                        if (doctor.demoRecord) DemoDataBadge()
                    }
                    Text(
                        text = doctor.publicName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${doctor.specializationName} • ${doctor.experienceYears} yrs exp (demo)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = doctor.qualification,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        Icons.Outlined.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${doctor.city} • ${doctor.clinicName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        Icons.Outlined.Language,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = doctor.languages.take(2).joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Consultation Fee",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatCurrencyMinor(doctor.feeMinor, doctor.currency),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "View Slots",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClinicPreviewCard(tenant: Tenant, onClick: () -> Unit) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_clinic_modern_1798134051191)
    } else null
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_clinic_modern_1798134051191,
                contentDescription = "Clinic lobby for ${tenant.name}",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(74.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    VerificationBadge(tenant.verificationStatus)
                    DemoDataBadge()
                }
                Text(
                    text = tenant.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${tenant.city}, ${tenant.state} • ${tenant.operatingHours}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
