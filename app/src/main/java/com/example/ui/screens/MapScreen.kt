package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AccountStatus
import com.example.data.AvailabilityStatus
import com.example.data.Job
import com.example.data.ObraTrades
import com.example.data.PublicProfile
import com.example.data.UserRole
import com.example.data.haversineKm
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.RatingSummaryChip
import com.example.ui.components.StatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AmberObra
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.Graphite900
import com.example.ui.theme.OutlineSand
import com.example.viewmodel.ObraLinkViewModel
import com.example.viewmodel.hasPendingClosureFor
import com.example.viewmodel.isAccountBlocked
import com.google.android.gms.location.LocationServices
import kotlin.math.cos
import kotlin.math.hypot

private data class MapCluster(
    val members: List<PublicProfile>,
    val screenPos: Offset,
)

@Composable
fun MapScreen(
    viewModel: ObraLinkViewModel,
    myProfile: PublicProfile?,
    publicProfiles: List<PublicProfile>,
    myJobs: List<Job>,
    userLat: Double,
    userLng: Double,
    hasRealGps: Boolean,
    isBusy: Boolean,
    onOpenJob: (String) -> Unit,
) {
    val context = LocalContext.current
    var selectedTrade by remember { mutableStateOf("Todos") }
    var onlineOnly by remember { mutableStateOf(false) }
    var minRating by remember { mutableFloatStateOf(0f) }
    var maxDistanceKm by remember { mutableFloatStateOf(50f) }

    var zoom by remember { mutableFloatStateOf(1.2f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedProvider by remember { mutableStateOf<PublicProfile?>(null) }
    var showRequestDialogFor by remember { mutableStateOf<PublicProfile?>(null) }
    var locationNotice by remember { mutableStateOf<String?>(null) }

    val pendingClosureJob = remember(myJobs, viewModel.currentUserId) {
        hasPendingClosureFor(viewModel.currentUserId, myJobs)
    }
    val blocked = isAccountBlocked(myProfile)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchLastLocation(context) { lat, lng ->
                viewModel.updateDeviceLocation(lat, lng)
                panOffset = Offset.Zero
                locationNotice = "Ubicación aproximada actualizada (privacidad activa)."
            }
        } else {
            locationNotice = "Sin permiso GPS: mostrando vista zonal aproximada."
        }
    }

    val eligibleProviders = remember(publicProfiles, selectedTrade, onlineOnly, minRating, maxDistanceKm, userLat, userLng) {
        publicProfiles.filter { p ->
            val isServiceRole = p.activeRole == UserRole.PROVIDER.name || p.activeRole == UserRole.DUAL.name || p.trades.isNotEmpty()
            val notBlocked = p.accountStatus == AccountStatus.ACTIVE.name
            val tradeMatch = selectedTrade == "Todos" || selectedTrade in p.trades
            val onlineMatch = !onlineOnly || p.availability == AvailabilityStatus.ONLINE.name
            val ratingMatch = minRating <= 0f || p.ratingAvg >= minRating
            val dist = haversineKm(userLat, userLng, p.approxLat, p.approxLng)
            val distMatch = dist <= maxDistanceKm
            isServiceRole && notBlocked && tradeMatch && onlineMatch && ratingMatch && distMatch
        }
    }

    var renderedClusters by remember { mutableStateOf<List<MapCluster>>(emptyList()) }

    val mapBg = MaterialTheme.colorScheme.surfaceVariant
    val roadColor = MaterialTheme.colorScheme.surface
    val gridColor = OutlineSand

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + privacy pill
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mapa en vivo", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${eligibleProviders.size} prestador(es) cercano(s) · radio aproximado",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(
                        text = "Privacidad activa",
                        containerColor = EmeraldSoft,
                        contentColor = EmeraldInk,
                        icon = Icons.Rounded.Shield,
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 2.dp),
                ) {
                    item {
                        FilterChip(
                            selected = onlineOnly,
                            onClick = { onlineOnly = !onlineOnly },
                            label = { Text("En línea") },
                            modifier = Modifier.testTag("map_filter_online"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = minRating >= 4f,
                            onClick = { minRating = if (minRating >= 4f) 0f else 4f },
                            label = { Text("4.0+ ★") },
                            modifier = Modifier.testTag("map_filter_rating"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = maxDistanceKm <= 15f,
                            onClick = { maxDistanceKm = if (maxDistanceKm <= 15f) 50f else 15f },
                            label = { Text("≤ 15 km") },
                            modifier = Modifier.testTag("map_filter_distance"),
                        )
                    }
                    items(listOf("Todos") + ObraTrades.ALL) { trade ->
                        FilterChip(
                            selected = selectedTrade == trade,
                            onClick = { selectedTrade = trade },
                            label = { Text(trade) },
                        )
                    }
                }
            }
        }

        // Interactive Canvas Map
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(mapBg),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(0.6f, 4.0f)
                            panOffset += pan
                        }
                    }
                    .pointerInput(renderedClusters) {
                        detectTapGestures { tap ->
                            val hit = renderedClusters.minByOrNull { hypot(it.screenPos.x - tap.x, it.screenPos.y - tap.y) }
                            if (hit != null && hypot(hit.screenPos.x - tap.x, hit.screenPos.y - tap.y) < 62f) {
                                if (hit.members.size == 1) {
                                    selectedProvider = hit.members.first()
                                } else {
                                    zoom = (zoom * 1.5f).coerceAtMost(4.0f)
                                    selectedProvider = hit.members.first()
                                }
                            } else {
                                selectedProvider = null
                            }
                        }
                    },
            ) {
                val w = size.width
                val h = size.height
                val center = Offset(w / 2f + panOffset.x, h / 2f + panOffset.y)

                // Cartographic grid
                val step = 70f * zoom
                var gx = ((center.x % step) + step) % step
                while (gx < w) {
                    drawLine(gridColor.copy(alpha = 0.55f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    gx += step
                }
                var gy = ((center.y % step) + step) % step
                while (gy < h) {
                    drawLine(gridColor.copy(alpha = 0.55f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    gy += step
                }

                // Stylized arterial roads
                drawLine(roadColor, Offset(0f, center.y - 40f * zoom), Offset(w, center.y + 85f * zoom), strokeWidth = 16f * zoom)
                drawLine(roadColor, Offset(center.x - 95f * zoom, 0f), Offset(center.x + 55f * zoom, h), strokeWidth = 14f * zoom)
                drawLine(roadColor, Offset(0f, center.y + 130f * zoom), Offset(w, center.y - 95f * zoom), strokeWidth = 9f * zoom)

                // User approximate privacy zone (~1.5km halo)
                val pxPerKm = 18f * zoom
                drawCircle(
                    color = AmberObra.copy(alpha = 0.14f),
                    radius = (2.5f * pxPerKm).coerceAtLeast(36f),
                    center = center,
                )
                drawCircle(
                    color = AmberObra.copy(alpha = 0.45f),
                    radius = (2.5f * pxPerKm).coerceAtLeast(36f),
                    center = center,
                    style = Stroke(width = 2f),
                )
                drawCircle(color = AmberObra, radius = 10f, center = center)
                drawCircle(color = Color.White, radius = 4f, center = center)

                // Project providers into screen coordinates using equirectangular projection around userLat/Lng
                val cosLat = cos(Math.toRadians(userLat)).coerceAtLeast(0.2)
                val rawPoints = eligibleProviders.map { p ->
                    val dxKm = (p.approxLng - userLng) * 111.32 * cosLat
                    val dyKm = (userLat - p.approxLat) * 110.57
                    p to Offset(center.x + (dxKm * pxPerKm).toFloat(), center.y + (dyKm * pxPerKm).toFloat())
                }

                // Lightweight zoom-based clustering
                val clusterDist = if (zoom < 1.1f) 76f else if (zoom < 1.8f) 44f else 18f
                val clusters = mutableListOf<MapCluster>()
                rawPoints.forEach { (profile, pos) ->
                    val existingIdx = clusters.indexOfFirst { hypot(it.screenPos.x - pos.x, it.screenPos.y - pos.y) < clusterDist }
                    if (existingIdx >= 0) {
                        val c = clusters[existingIdx]
                        val all = c.members + profile
                        val avgPos = Offset(
                            (c.screenPos.x * c.members.size + pos.x) / all.size,
                            (c.screenPos.y * c.members.size + pos.y) / all.size,
                        )
                        clusters[existingIdx] = MapCluster(all, avgPos)
                    } else {
                        clusters.add(MapCluster(listOf(profile), pos))
                    }
                }
                renderedClusters = clusters

                clusters.forEach { cluster ->
                    val p = cluster.members.first()
                    val isSelected = selectedProvider?.userId == p.userId
                    val isCluster = cluster.members.size > 1
                    val pinColor = when {
                        isCluster -> Graphite900
                        p.availability == AvailabilityStatus.ONLINE.name -> EmeraldVerified
                        p.availability == AvailabilityStatus.BUSY.name -> AmberObra
                        else -> Graphite900.copy(alpha = 0.7f)
                    }

                    // Approximate privacy radius circle per provider
                    val covRadius = (p.coverageRadiusKm.toFloat() * pxPerKm * 0.25f).coerceIn(20f, 90f)
                    drawCircle(
                        color = pinColor.copy(alpha = 0.11f),
                        radius = covRadius,
                        center = cluster.screenPos,
                    )
                    if (isSelected) {
                        drawCircle(
                            color = AmberObra,
                            radius = 30f,
                            center = cluster.screenPos,
                            style = Stroke(width = 4f),
                        )
                    }
                    drawCircle(
                        color = Color.White,
                        radius = if (isCluster) 24f else 20f,
                        center = cluster.screenPos,
                    )
                    drawCircle(
                        color = pinColor,
                        radius = if (isCluster) 20f else 16f,
                        center = cluster.screenPos,
                    )
                }
            }

            if (!locationNotice.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                ) {
                    Text(
                        text = locationNotice ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            // Map zoom & GPS controls
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column {
                        IconButton(
                            onClick = { zoom = (zoom * 1.25f).coerceAtMost(4.0f) },
                            modifier = Modifier.testTag("map_zoom_in"),
                        ) { Icon(Icons.Rounded.Add, contentDescription = "Acercar") }
                        IconButton(
                            onClick = { zoom = (zoom / 1.25f).coerceAtLeast(0.6f) },
                            modifier = Modifier.testTag("map_zoom_out"),
                        ) { Icon(Icons.Rounded.Remove, contentDescription = "Alejar") }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    IconButton(
                        onClick = {
                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (fine || coarse) {
                                fetchLastLocation(context) { lat, lng ->
                                    viewModel.updateDeviceLocation(lat, lng)
                                    panOffset = Offset.Zero
                                    locationNotice = "Centrado en tu zona aproximada."
                                }
                            } else {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    )
                                )
                            }
                        },
                        modifier = Modifier.testTag("map_gps_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Mi ubicación aproximada",
                            tint = if (hasRealGps) EmeraldVerified else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Bottom sheet / selection card
            val active = selectedProvider
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                if (active != null) {
                    val dist = haversineKm(userLat, userLng, active.approxLat, active.approxLng)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_selected_provider_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                UserAvatar(name = active.displayName, logoBase64 = active.logoBase64, size = 48.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = active.businessName?.takeIf { it.isNotBlank() } ?: active.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${active.trades.joinToString(", ").ifBlank { "Servicios generales" }} · ~$dist km",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                RatingSummaryChip(active.ratingAvg, active.completedReviewsCount)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvailabilityBadge(active.availability)
                                Text(
                                    text = "Zona: ${active.zoneLabel?.ifBlank { "Aproximada" } ?: "Aproximada"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (active.userId != viewModel.currentUserId && !blocked && pendingClosureJob == null && myProfile != null) {
                                Button(
                                    onClick = { showRequestDialogFor = active },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("map_request_quote_button"),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(Icons.Rounded.RequestQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Solicitar cotización rápida")
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(EmeraldVerified, CircleShape)
                            )
                            Text(
                                text = if (eligibleProviders.isEmpty()) {
                                    "Aún no hay prestadores visibles en este filtro. Cambia tu rol a Prestador/Dual en Perfil para aparecer aquí."
                                } else {
                                    "Toca un marcador para ver el oficio y solicitar cotización. Dirección exacta oculta hasta aprobar."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    showRequestDialogFor?.let { provider ->
        if (myProfile != null) {
            val trade = provider.trades.firstOrNull() ?: "Contratista"
            QuickQuoteRequestDialog(
                targetName = provider.businessName?.takeIf { it.isNotBlank() } ?: provider.displayName,
                defaultTrade = trade,
                defaultTitle = "Solicitud rápida ($trade)",
                isBusy = isBusy,
                onDismiss = { showRequestDialogFor = null },
                onSubmit = { title, desc, photoBase64 ->
                    viewModel.createJobRequest(
                        clientProfile = myProfile,
                        providerProfile = provider,
                        trade = trade,
                        title = title,
                        description = desc,
                        photoBase64 = photoBase64,
                        existingJobs = myJobs,
                        onCreated = { jobId ->
                            showRequestDialogFor = null
                            onOpenJob(jobId)
                        },
                    )
                },
            )
        }
    }
}

@SuppressLint("MissingPermission")
private fun fetchLastLocation(
    context: android.content.Context,
    onLocation: (Double, Double) -> Unit,
) {
    try {
        LocationServices.getFusedLocationProviderClient(context)
            .lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) onLocation(loc.latitude, loc.longitude)
            }
    } catch (_: Exception) {
        // Ignore safely if Play Services location unavailable
    }
}
