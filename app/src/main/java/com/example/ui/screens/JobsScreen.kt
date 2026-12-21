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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Dispute
import com.example.data.Job
import com.example.data.JobStatus
import com.example.data.formatMoney
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.JobStatusBadge
import com.example.ui.components.PendingClosureBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberObra
import com.example.ui.theme.CrimsonInk
import com.example.ui.theme.CrimsonSoft
import com.example.viewmodel.hasPendingClosureFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
    currentUserId: String,
    jobs: List<Job>,
    disputes: List<Dispute>,
    onOpenJob: (String) -> Unit,
    onOpenClosure: (String) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(0) } // 0=Activos, 1=Cierre, 2=Cerrados, 3=Disputas
    val pendingClosureJob = remember(jobs, currentUserId) {
        hasPendingClosureFor(currentUserId, jobs)
    }

    val filteredJobs = remember(jobs, selectedTab) {
        when (selectedTab) {
            0 -> jobs.filter {
                it.status in setOf(
                    JobStatus.SOLICITUD_CREADA.name,
                    JobStatus.COTIZADO.name,
                    JobStatus.EN_PROGRESO.name,
                )
            }
            1 -> jobs.filter { it.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name }
            2 -> jobs.filter {
                it.status in setOf(
                    JobStatus.CERRADO_PAGADO.name,
                    JobStatus.PENDIENTE_PAGO.name,
                    JobStatus.CANCELADO.name,
                )
            }
            else -> jobs.filter { it.status == JobStatus.EN_DISPUTA.name }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Mis trabajos", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Seguimiento de solicitudes, cotizaciones, agenda y cierres",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (pendingClosureJob != null) {
            item {
                PendingClosureBanner(
                    jobTitle = pendingClosureJob.title,
                    onResolveClick = { onOpenClosure(pendingClosureJob.id) },
                )
            }
        }

        item {
            val labels = listOf("Activos", "Cierre", "Cerrados", "Disputas")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                labels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, labels.size),
                        modifier = Modifier.testTag("jobs_tab_$idx"),
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        if (selectedTab == 3 && disputes.isNotEmpty()) {
            items(disputes, key = { it.id }) { dispute ->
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
                            Text("Expediente de disputa", style = MaterialTheme.typography.titleSmall)
                            StatusPill(dispute.status, CrimsonSoft, CrimsonInk, Icons.Rounded.Gavel)
                        }
                        Text(
                            text = "Cliente reportó: ${dispute.clientDeclaration} · Prestador reportó: ${dispute.providerDeclaration}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!dispute.evidenceSummary.isNullOrBlank()) {
                            Text(dispute.evidenceSummary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (filteredJobs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Assignment,
                    title = when (selectedTab) {
                        1 -> "Sin cierres pendientes"
                        2 -> "Aún no hay trabajos cerrados"
                        3 -> "Sin disputas activas"
                        else -> "No tienes trabajos activos"
                    },
                    subtitle = "Solicita una cotización desde el Feed o el Mapa en vivo para abrir tu primer proyecto y chat.",
                )
            }
        } else {
            items(filteredJobs, key = { it.id }) { job ->
                val isClient = job.clientId == currentUserId
                val counterpart = if (isClient) job.providerName else job.clientName
                val needsMyClosure = job.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name &&
                    ((isClient && !job.clientClosureDone) || (!isClient && !job.providerClosureDone))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("job_card_${job.id}")
                        .clickable {
                            if (needsMyClosure) onOpenClosure(job.id) else onOpenJob(job.id)
                        },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = job.trade.ifBlank { "Servicio" },
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberObra,
                                fontWeight = FontWeight.Bold,
                            )
                            JobStatusBadge(job.status)
                        }
                        Text(
                            text = job.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${if (isClient) "Prestador" else "Cliente"}: $counterpart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (job.agreedAmount != null && job.agreedAmount > 0) {
                            Text(
                                text = "Monto acordado: ${formatMoney(job.agreedAmount, job.currency)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (needsMyClosure) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Button(
                                onClick = { onOpenClosure(job.id) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Completar cierre obligatorio")
                            }
                        }
                    }
                }
            }
        }
    }
}
