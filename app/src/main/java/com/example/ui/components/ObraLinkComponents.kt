package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountStatus
import com.example.data.AvailabilityStatus
import com.example.data.ImageUtils
import com.example.data.JobStatus
import com.example.ui.theme.AmberInk
import com.example.ui.theme.AmberObra
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CrimsonDispute
import com.example.ui.theme.CrimsonInk
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.Graphite400

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = contentColor,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun JobStatusBadge(statusRaw: String, modifier: Modifier = Modifier) {
    val status = JobStatus.fromRaw(statusRaw)
    val (bg, fg, icon) = when (status) {
        JobStatus.SOLICITUD_CREADA -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.HourglassTop)
        JobStatus.COTIZADO -> Triple(AmberSoft, AmberInk, Icons.Rounded.Build)
        JobStatus.EN_PROGRESO -> Triple(EmeraldSoft, EmeraldInk, Icons.Rounded.Build)
        JobStatus.CONCLUIDO_PENDIENTE_CIERRE -> Triple(AmberSoft, AmberInk, Icons.Rounded.WarningAmber)
        JobStatus.CERRADO_PAGADO -> Triple(EmeraldSoft, EmeraldInk, Icons.Rounded.CheckCircle)
        JobStatus.PENDIENTE_PAGO -> Triple(AmberSoft, AmberInk, Icons.Rounded.WarningAmber)
        JobStatus.EN_DISPUTA -> Triple(CrimsonSoft, CrimsonInk, Icons.Rounded.ErrorOutline)
        JobStatus.CANCELADO -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Block)
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg, icon = icon, modifier = modifier)
}

@Composable
fun AvailabilityBadge(availabilityRaw: String, modifier: Modifier = Modifier) {
    val status = AvailabilityStatus.fromRaw(availabilityRaw)
    val (dotColor, bg, fg) = when (status) {
        AvailabilityStatus.ONLINE -> Triple(EmeraldVerified, EmeraldSoft, EmeraldInk)
        AvailabilityStatus.BUSY -> Triple(AmberObra, AmberSoft, AmberInk)
        AvailabilityStatus.OFFLINE -> Triple(Graphite400, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun PendingClosureBanner(
    jobTitle: String,
    onResolveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pending_closure_banner"),
        color = AmberSoft,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AmberObra.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AmberObra.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Cierre obligatorio",
                    tint = AmberInk,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.closure_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberInk,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = jobTitle.ifBlank { stringResource(R.string.closure_banner_subtitle) },
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberInk.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = onResolveClick,
                modifier = Modifier.testTag("resolve_closure_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberObra,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Cerrar")
            }
        }
    }
}

@Composable
fun AccountBlockedBanner(
    accountStatusRaw: String,
    ratingAvg: Double,
    onAppealClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPending = accountStatusRaw == AccountStatus.APPEAL_PENDING.name
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("account_blocked_banner"),
        color = CrimsonSoft,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CrimsonDispute.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = "Cuenta bloqueada",
                    tint = CrimsonDispute,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isPending) {
                        "Apelación en revisión (Promedio ${"%.1f".format(ratingAvg)})"
                    } else {
                        stringResource(R.string.blocked_banner_title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = CrimsonInk,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = if (isPending) {
                    "Tu solicitud de revisión fue registrada. Mientras tanto, publicar, cotizar, aparecer en el mapa y contratar permanecen restringidos."
                } else {
                    stringResource(R.string.blocked_banner_subtitle)
                },
                style = MaterialTheme.typography.bodySmall,
                color = CrimsonInk,
            )
            if (!isPending) {
                Button(
                    onClick = onAppealClick,
                    modifier = Modifier.testTag("open_appeal_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonDispute,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Apelar bloqueo")
                }
            }
        }
    }
}

@Composable
fun RatingSummaryChip(
    ratingAvg: Double,
    reviewsCount: Long,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = "Calificación promedio",
            tint = AmberObra,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = if (reviewsCount > 0) "${"%.1f".format(ratingAvg)} ($reviewsCount)" else "Nuevo",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun StarRatingSelector(
    rating: Int,
    onRatingSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (1..5).forEach { star ->
            IconButton(
                onClick = { onRatingSelected(star) },
                modifier = Modifier.testTag("star_rating_$star"),
            ) {
                Icon(
                    imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = "$star estrellas",
                    tint = if (star <= rating) AmberObra else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}

@Composable
fun Base64OrFallbackImage(
    base64: String?,
    showcaseKey: String? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val decoded = remember(base64) { ImageUtils.decodeBase64(base64) }
    val fallbackRes = remember(showcaseKey) {
        when (showcaseKey) {
            "tools" -> R.drawable.img_trade_tools_1797821474296
            "renovation" -> R.drawable.img_auth_hero_1797821472909
            else -> R.drawable.img_feed_showcase_1797821476124
        }
    }
    if (decoded != null) {
        Image(
            bitmap = decoded,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        Image(
            painter = painterResource(fallbackRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
    }
}

@Composable
fun UserAvatar(
    name: String,
    logoBase64: String? = null,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val decoded = remember(logoBase64) { ImageUtils.decodeBase64(logoBase64) }
    val initials = remember(name) {
        name.trim().split(" ").filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "OL" }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (decoded != null) {
            Image(
                bitmap = decoded,
                contentDescription = "Foto de $name",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun FullScreenLoading(message: String = "Cargando...") {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(color = AmberObra)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
