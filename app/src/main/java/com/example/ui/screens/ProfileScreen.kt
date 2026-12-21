package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.AvailabilityStatus
import com.example.data.CrmClient
import com.example.data.ImageUtils
import com.example.data.ObraTrades
import com.example.data.PrivateAccount
import com.example.data.PublicProfile
import com.example.data.Review
import com.example.data.UserRole
import com.example.ui.components.AccountBlockedBanner
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RatingSummaryChip
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberInk
import com.example.ui.theme.AmberObra
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonInk
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.EmeraldSoft
import com.example.viewmodel.ObraLinkViewModel
import com.example.viewmodel.isAccountBlocked
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ObraLinkViewModel,
    profile: PublicProfile?,
    privateAccount: PrivateAccount?,
    crmClients: List<CrmClient>,
    reviews: List<Review>,
    isBusy: Boolean,
    openAppealInitially: Boolean = false,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(0) } // 0=Perfil, 1=CRM, 2=Reseñas
    var showAppealDialog by remember { mutableStateOf(openAppealInitially) }

    var displayName by remember { mutableStateOf("") }
    var businessName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.CLIENT) }
    var selectedTrades by remember { mutableStateOf(setOf<String>()) }
    var zoneLabel by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var availability by remember { mutableStateOf(AvailabilityStatus.OFFLINE) }
    var coverageKm by remember { mutableDoubleStateOf(12.0) }
    var logoBase64 by remember { mutableStateOf<String?>(null) }

    var contactEmail by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var exactAddress by remember { mutableStateOf("") }
    var taxId by remember { mutableStateOf("") }

    var initializedProfile by remember { mutableStateOf(false) }
    var initializedPrivate by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.userId, profile?.updatedAt) {
        if (profile != null && !initializedProfile) {
            displayName = profile.displayName
            businessName = profile.businessName.orEmpty()
            role = UserRole.fromRaw(profile.activeRole)
            selectedTrades = profile.trades.toSet()
            zoneLabel = profile.zoneLabel.orEmpty()
            bio = profile.bio.orEmpty()
            availability = AvailabilityStatus.fromRaw(profile.availability)
            coverageKm = profile.coverageRadiusKm.coerceIn(2.0, 50.0)
            logoBase64 = profile.logoBase64
            initializedProfile = true
        }
    }

    LaunchedEffect(privateAccount?.userId, privateAccount?.updatedAt) {
        if (privateAccount != null && !initializedPrivate) {
            contactEmail = privateAccount.email
            birthDate = privateAccount.birthDate.orEmpty()
            phone = privateAccount.phone.orEmpty()
            exactAddress = privateAccount.exactAddress.orEmpty()
            taxId = privateAccount.taxId.orEmpty()
            initializedPrivate = true
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUtils.compressUriToBase64(context, uri, maxDimension = 420, quality = 65)?.let {
                    logoBase64 = it
                }
            }
        }
    }

    var editingCrmClient by remember { mutableStateOf<CrmClient?>(null) }
    val blocked = isAccountBlocked(profile)
    val profileInitError by viewModel.profileInitError.collectAsState()

    LaunchedEffect(profile, privateAccount) {
        if (profile != null && displayName.isBlank()) {
            displayName = profile.displayName
        }
        if (privateAccount != null && contactEmail.isBlank()) {
            contactEmail = privateAccount.email
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        UserAvatar(
                            name = profile?.displayName ?: displayName,
                            logoBase64 = logoBase64 ?: profile?.logoBase64,
                            size = 64.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = profile?.businessName?.takeIf { it.isNotBlank() }
                                    ?: profile?.displayName ?: "Mi perfil",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RatingSummaryChip(
                                    ratingAvg = profile?.ratingAvg ?: 0.0,
                                    reviewsCount = profile?.completedReviewsCount ?: 0L,
                                )
                                AvailabilityBadge(profile?.availability ?: AvailabilityStatus.OFFLINE.name)
                            }
                            if ((profile?.pendingPaymentCount ?: 0L) > 0L) {
                                StatusPill(
                                    text = "${profile?.pendingPaymentCount} pago(s) pendiente(s)",
                                    containerColor = AmberSoft,
                                    contentColor = AmberInk,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("upload_logo_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Logo / Foto")
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.signOut()
                                onSignedOut()
                            },
                            modifier = Modifier.testTag("sign_out_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDispute),
                            border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.4f)),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Cerrar sesión", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salir")
                        }
                    }
                }
            }
        }

        if (profileInitError != null && profile == null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_init_error_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CrimsonSoft),
                    border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "No se pudo inicializar tu perfil",
                            style = MaterialTheme.typography.titleSmall,
                            color = CrimsonInk,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = profileInitError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonInk,
                        )
                        Button(
                            onClick = { viewModel.retryProfileInitialization() },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonDispute, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("retry_profile_init_button"),
                        ) {
                            Text("Reintentar crear perfil")
                        }
                    }
                }
            }
        }

        if (blocked && profile != null) {
            item {
                AccountBlockedBanner(
                    accountStatusRaw = profile.accountStatus,
                    ratingAvg = profile.ratingAvg,
                    onAppealClick = { showAppealDialog = true },
                )
            }
        }

        // Section tabs
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf("Perfil", "CRM (${crmClients.size})", "Reseñas (${reviews.size})")
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("profile_tab_$idx"),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Datos rápidos (sin aprobación)", style = MaterialTheme.typography.titleMedium)

                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Nombre completo") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_name_input"),
                            )

                            OutlinedTextField(
                                value = contactEmail,
                                onValueChange = { contactEmail = it },
                                label = { Text("Correo electrónico") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_email_input"),
                            )

                            OutlinedTextField(
                                value = birthDate,
                                onValueChange = { birthDate = it },
                                label = { Text("Fecha (DD/MM/AAAA)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_date_input"),
                            )

                            Button(
                                onClick = {
                                    viewModel.saveProfile(
                                        displayName = displayName.trim().ifBlank { profile?.displayName ?: "Usuario" },
                                        businessName = businessName.trim().takeIf { it.isNotBlank() },
                                        activeRole = role,
                                        trades = selectedTrades.toList(),
                                        zoneLabel = zoneLabel.trim().takeIf { it.isNotBlank() },
                                        bio = bio.trim().takeIf { it.isNotBlank() },
                                        availability = if (blocked) AvailabilityStatus.OFFLINE else availability,
                                        coverageRadiusKm = coverageKm,
                                        email = contactEmail.trim().takeIf { it.isNotBlank() },
                                        birthDate = birthDate.trim().takeIf { it.isNotBlank() },
                                        phone = phone.trim().takeIf { it.isNotBlank() },
                                        exactAddress = exactAddress.trim().takeIf { it.isNotBlank() },
                                        taxId = taxId.trim().takeIf { it.isNotBlank() },
                                        logoBase64 = logoBase64,
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("save_profile_quick_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Guardar perfil")
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Text("Rol y datos opcionales de servicio", style = MaterialTheme.typography.titleSmall)

                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                UserRole.entries.forEachIndexed { idx, option ->
                                    SegmentedButton(
                                        selected = role == option,
                                        onClick = { role = option },
                                        shape = SegmentedButtonDefaults.itemShape(idx, UserRole.entries.size),
                                        modifier = Modifier.testTag("role_option_${option.name.lowercase()}"),
                                    ) {
                                        Text(option.label)
                                    }
                                }
                            }

                            if (role != UserRole.CLIENT && profile != null) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AvailabilityStatus.entries.forEach { st ->
                                        val isEnabled = !blocked || st == AvailabilityStatus.OFFLINE
                                        FilterChip(
                                            selected = availability == st,
                                            enabled = isEnabled,
                                            onClick = {
                                                availability = st
                                                viewModel.toggleAvailability(st, profile)
                                            },
                                            label = { Text(st.label) },
                                            modifier = Modifier.testTag("availability_${st.name.lowercase()}"),
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it },
                                label = { Text("Nombre comercial (opcional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = zoneLabel,
                                onValueChange = { zoneLabel = it },
                                label = { Text("Zona / Alcaldía / Colonia aproximada") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = bio,
                                onValueChange = { bio = it },
                                label = { Text("Especialidad y experiencia") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (role != UserRole.CLIENT) {
                                Text("Oficios / Rubros", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ObraTrades.ALL.forEach { trade ->
                                        val picked = trade in selectedTrades
                                        FilterChip(
                                            selected = picked,
                                            onClick = {
                                                selectedTrades = if (picked) selectedTrades - trade else selectedTrades + trade
                                            },
                                            label = { Text(trade) },
                                        )
                                    }
                                }

                                Text(
                                    text = "Radio de cobertura aproximado: ${coverageKm.roundToInt()} km",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Slider(
                                    value = coverageKm.toFloat(),
                                    onValueChange = { coverageKm = it.toDouble() },
                                    valueRange = 2f..50f,
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Text("Datos privados (no públicos)", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                text = "Correo / usuario: ${privateAccount?.email.orEmpty().ifBlank { "Sin correo" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Teléfono") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = exactAddress,
                                onValueChange = { exactAddress = it },
                                label = { Text("Dirección exacta (solo revelada al aprobar cotización)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = taxId,
                                onValueChange = { taxId = it },
                                label = { Text("RFC / Datos fiscales (opcional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Button(
                                onClick = {
                                    viewModel.saveProfile(
                                        displayName = displayName.trim().ifBlank { profile?.displayName ?: "Usuario" },
                                        businessName = businessName.trim().takeIf { it.isNotBlank() },
                                        activeRole = role,
                                        trades = selectedTrades.toList(),
                                        zoneLabel = zoneLabel.trim().takeIf { it.isNotBlank() },
                                        bio = bio.trim().takeIf { it.isNotBlank() },
                                        availability = if (blocked) AvailabilityStatus.OFFLINE else availability,
                                        coverageRadiusKm = coverageKm,
                                        email = contactEmail.trim().takeIf { it.isNotBlank() },
                                        birthDate = birthDate.trim().takeIf { it.isNotBlank() },
                                        phone = phone.trim().takeIf { it.isNotBlank() },
                                        exactAddress = exactAddress.trim().takeIf { it.isNotBlank() },
                                        taxId = taxId.trim().takeIf { it.isNotBlank() },
                                        logoBase64 = logoBase64,
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("save_profile_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Guardar perfil")
                            }
                        }
                    }
                }
            }

            1 -> {
                if (crmClients.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Groups,
                            title = "Tu cartera CRM está vacía",
                            subtitle = "Cuando un cliente te envíe una solicitud o apruebe una cotización, podrás registrar notas privadas y su solvencia aquí.",
                        )
                    }
                } else {
                    items(crmClients, key = { it.clientUid.ifBlank { it.id } }) { client ->
                        val (bg, fg, label) = when (client.solvencyFlag) {
                            "DISPUTED" -> Triple(CrimsonSoft, CrimsonInk, "En disputa")
                            "PENDING_PAYMENT" -> Triple(AmberSoft, AmberInk, "Pago pendiente")
                            else -> Triple(EmeraldSoft, EmeraldInk, "Solvente")
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(client.clientName, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(text = label, containerColor = bg, contentColor = fg)
                                }
                                Text(
                                    text = client.privateNotes?.takeIf { it.isNotBlank() } ?: "Sin notas privadas aún.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(
                                    onClick = { editingCrmClient = client },
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Editar nota y estado")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                if (reviews.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Star,
                            title = "Aún no tienes reseñas verificadas",
                            subtitle = "Las calificaciones solo se crean al completar el cierre bidireccional de un trabajo real.",
                        )
                    }
                } else {
                    items(reviews, key = { it.id }) { rev ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(rev.reviewerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = AmberObra, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = " ${rev.rating}.0",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                if (!rev.comment.isNullOrBlank()) {
                                    Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(
                                    text = if (rev.reviewerSide == "CLIENT") "Reseña de cliente verificado" else "Reseña de prestador verificado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    editingCrmClient?.let { target ->
        var noteText by remember(target.clientUid) { mutableStateOf(target.privateNotes.orEmpty()) }
        var flag by remember(target.clientUid) { mutableStateOf(target.solvencyFlag) }
        AlertDialog(
            onDismissRequest = { editingCrmClient = null },
            title = { Text("CRM: ${target.clientName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Notas privadas de obra y pago") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SOLVENT" to "Solvente", "PENDING_PAYMENT" to "Pago pendiente", "DISPUTED" to "En disputa").forEach { (code, lbl) ->
                            FilterChip(
                                selected = flag == code,
                                onClick = { flag = code },
                                label = { Text(lbl) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveCrmNote(target.clientUid, target.clientName, noteText, flag)
                    editingCrmClient = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { editingCrmClient = null }) { Text("Cancelar") }
            },
        )
    }

    if (showAppealDialog && profile != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAppealDialog = false },
            title = { Text("Apelar bloqueo por reputación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (profile.accountStatus == AccountStatus.APPEAL_PENDING.name) {
                            "Ya tienes una apelación pendiente de revisión."
                        } else {
                            "Explica brevemente por qué solicitas revisar tu historial de calificaciones (< 3.0). Se registrará un expediente para soporte."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (profile.accountStatus != AccountStatus.APPEAL_PENDING.name) {
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it },
                            label = { Text("Motivo y evidencia de soporte") },
                            supportingText = {
                                Text("Mínimo 20 caracteres (${reason.trim().length}/20)")
                            },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("appeal_reason_input"),
                        )
                    }
                }
            },
            confirmButton = {
                if (profile.accountStatus != AccountStatus.APPEAL_PENDING.name) {
                    Button(
                        enabled = reason.trim().length >= 20 && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonDispute, contentColor = Color.White),
                        onClick = {
                            viewModel.submitAppeal(profile, reason.trim()) { showAppealDialog = false }
                        },
                        modifier = Modifier.testTag("submit_appeal_button"),
                    ) { Text("Enviar apelación") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppealDialog = false }) { Text("Cerrar") }
            },
        )
    }
}
