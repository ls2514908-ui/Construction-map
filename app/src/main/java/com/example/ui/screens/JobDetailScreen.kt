package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.ImageUtils
import com.example.data.Job
import com.example.data.JobStatus
import com.example.data.PrivateAccount
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.ui.components.Base64OrFallbackImage
import com.example.ui.components.JobStatusBadge
import com.example.ui.theme.AmberObra
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.EmeraldSoft
import com.example.viewmodel.ObraLinkViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobDetailScreen(
    job: Job,
    viewModel: ObraLinkViewModel,
    myProfile: PublicProfile?,
    myPrivateAccount: PrivateAccount?,
    allJobs: List<Job>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenClosure: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val messagesState by remember(job.id) { viewModel.observeJobMessages(job.id) }.collectAsState()
    val quotesState by remember(job.id) { viewModel.observeJobQuotes(job.id) }.collectAsState()
    val appointmentsState by remember(job.id) { viewModel.observeJobAppointments(job.id) }.collectAsState()

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val quotes = (quotesState as? UiState.Success)?.data.orEmpty()
    val appointments = (appointmentsState as? UiState.Success)?.data.orEmpty()

    val isClient = job.clientId == viewModel.currentUserId
    val isProvider = job.providerId == viewModel.currentUserId
    val revealExactAddress = job.status in setOf(
        JobStatus.EN_PROGRESO.name,
        JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name,
        JobStatus.CERRADO_PAGADO.name,
        JobStatus.PENDIENTE_PAGO.name,
    ) || quotes.any { it.status == "APPROVED" }

    var activeTab by remember { mutableStateOf(0) } // 0=Chat, 1=Agenda
    var messageInput by remember { mutableStateOf("") }
    var showQuoteSheet by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val base64 = ImageUtils.compressUriToBase64(context, uri)
                if (base64 != null) {
                    viewModel.sendChatMessage(job, myProfile?.displayName ?: "Usuario", "Foto adjunta", base64)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Top header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("job_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = job.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${if (isClient) job.providerName else job.clientName} · ${job.trade}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    JobStatusBadge(job.status)
                }

                // Progressive address privacy banner
                Surface(
                    color = if (revealExactAddress) EmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (revealExactAddress) Icons.Rounded.LocationOn else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (revealExactAddress) EmeraldInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (revealExactAddress) {
                                "Dirección confirmada: ${job.exactAddress?.takeIf { it.isNotBlank() } ?: "Acordar por chat"}"
                            } else {
                                "Ubicación aproximada protegida hasta aprobar cotización."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (revealExactAddress) EmeraldInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isProvider && job.status in setOf(JobStatus.SOLICITUD_CREADA.name, JobStatus.COTIZADO.name, JobStatus.EN_PROGRESO.name)) {
                        OutlinedButton(
                            onClick = { showQuoteSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_quote_editor_button"),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cotizar")
                        }
                    }
                    if (job.status == JobStatus.EN_PROGRESO.name) {
                        Button(
                            onClick = { viewModel.markJobFinished(job) },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mark_job_finished_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberObra, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Finalizar")
                        }
                    } else if (job.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name) {
                        Button(
                            onClick = { onOpenClosure(job.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("go_to_closure_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberObra, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Ir al cierre obligatorio")
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    SegmentedButton(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Chat y cotizaciones") }
                    SegmentedButton(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Agenda (${appointments.size})") }
                }
            }
        }

        if (activeTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Initial job brief card
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Descripción inicial", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(job.problemDescription, style = MaterialTheme.typography.bodySmall)
                            if (!job.requestPhotoBase64.isNullOrBlank()) {
                                Base64OrFallbackImage(
                                    base64 = job.requestPhotoBase64,
                                    contentDescription = "Foto de la solicitud",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    val quote = msg.quoteId?.let { qid -> quotes.firstOrNull { it.id == qid } }
                    if (msg.messageType == "QUOTE_CARD" && quote != null) {
                        QuoteMessageCard(
                            quote = quote,
                            isClient = isClient,
                            isBusy = isBusy,
                            onApprove = {
                                viewModel.respondToQuote(
                                    job = job,
                                    quote = quote,
                                    approve = true,
                                    clientName = myProfile?.displayName ?: job.clientName,
                                    exactAddress = myPrivateAccount?.exactAddress,
                                )
                            },
                            onReject = {
                                viewModel.respondToQuote(
                                    job = job,
                                    quote = quote,
                                    approve = false,
                                    clientName = myProfile?.displayName ?: job.clientName,
                                    exactAddress = null,
                                )
                            },
                        )
                    } else {
                        ChatBubble(msg = msg, isMine = msg.senderId == viewModel.currentUserId)
                    }
                }
            }

            // Message composer
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.testTag("chat_attach_photo"),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Adjuntar foto")
                    }
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        placeholder = { Text("Escribe un mensaje...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        shape = RoundedCornerShape(24.dp),
                    )
                    IconButton(
                        onClick = {
                            val text = messageInput.trim()
                            if (text.isNotEmpty()) {
                                viewModel.sendChatMessage(job, myProfile?.displayName ?: "Usuario", text)
                                messageInput = ""
                            }
                        },
                        modifier = Modifier.testTag("chat_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar", tint = AmberObra)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
            ) {
                item {
                    AgendaSectionContent(
                        appointments = appointments,
                        currentUserId = viewModel.currentUserId,
                        onPropose = { type, dateLabel, notes ->
                            viewModel.proposeAppointment(job, myProfile?.displayName ?: "Usuario", type, dateLabel, notes)
                        },
                        onUpdateStatus = { apptId, status ->
                            viewModel.updateAppointmentStatus(job.id, apptId, status)
                        },
                    )
                }
            }
        }
    }

    if (showQuoteSheet && myProfile != null) {
        ModalBottomSheet(onDismissRequest = { showQuoteSheet = false }) {
            QuoteEditorSheetContent(
                providerProfile = myProfile,
                isBusy = isBusy,
                onSendQuote = { businessName, logoBase64, items, estimatedDays, validityDays, terms ->
                    viewModel.sendQuoteSheet(
                        job = job,
                        providerProfile = myProfile,
                        businessName = businessName,
                        logoBase64 = logoBase64,
                        items = items,
                        estimatedDays = estimatedDays,
                        validityDays = validityDays,
                        terms = terms,
                        allJobs = allJobs,
                        onSent = { showQuoteSheet = false },
                    )
                },
            )
        }
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage, isMine: Boolean) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .align(if (isMine) Alignment.CenterEnd else Alignment.CenterStart),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp,
            ),
            color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isMine) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberObra,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (!msg.imageBase64.isNullOrBlank()) {
                    Base64OrFallbackImage(
                        base64 = msg.imageBase64,
                        contentDescription = "Imagen del chat",
                        modifier = Modifier
                            .size(width = 210.dp, height = 160.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                }
                if (msg.body.isNotBlank()) {
                    Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
