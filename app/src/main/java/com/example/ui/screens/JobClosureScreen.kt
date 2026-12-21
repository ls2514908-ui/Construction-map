package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.example.data.ImageUtils
import com.example.data.Job
import com.example.data.PaymentDeclaration
import com.example.data.PublicProfile
import com.example.data.formatMoney
import com.example.ui.components.Base64OrFallbackImage
import com.example.ui.components.StarRatingSelector
import com.example.ui.theme.AmberInk
import com.example.ui.theme.AmberObra
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.EmeraldVerified
import com.example.viewmodel.ObraLinkViewModel
import kotlinx.coroutines.launch

@Composable
fun JobClosureScreen(
    job: Job,
    viewModel: ObraLinkViewModel,
    myProfile: PublicProfile,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCompleted: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isClient = job.clientId == viewModel.currentUserId

    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var declaration by remember { mutableStateOf(PaymentDeclaration.PAID) }
    var paymentNotes by remember { mutableStateOf("") }
    var evidenceBase64 by remember { mutableStateOf<String?>(null) }

    val evidencePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUtils.compressUriToBase64(context, uri)?.let { evidenceBase64 = it }
            }
        }
    }

    val options = if (isClient) {
        listOf(
            PaymentDeclaration.PAID to "Sí, pagué el monto acordado",
            PaymentDeclaration.UNPAID to "No he pagado / en desacuerdo",
        )
    } else {
        listOf(
            PaymentDeclaration.PAID to "Sí, recibí el pago completo",
            PaymentDeclaration.UNPAID to "No recibí el pago",
            PaymentDeclaration.PENDING to "Pago pendiente / parcial",
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("closure_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Trabajo Concluido y Pagado", style = MaterialTheme.typography.titleLarge)
                    Text(job.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = AmberSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AmberObra.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Ambas partes deben confirmar este cierre. Si hay contradicción en el pago (ej. uno marca Pagado y el otro No pagado), se abre automáticamente un expediente EN_DISPUTA. Si el promedio de calificaciones cae debajo de 3.0★ tras 3 reseñas, la cuenta se bloquea automáticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberInk,
                    modifier = Modifier.padding(12.dp),
                )
            }

            if (job.agreedAmount != null && job.agreedAmount > 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Monto acordado", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = formatMoney(job.agreedAmount, job.currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Evidence (required/primary for client)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isClient) "Evidencia final del trabajo (obligatoria)" else "Foto de respaldo (opcional)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!evidenceBase64.isNullOrBlank()) {
                        Base64OrFallbackImage(
                            base64 = evidenceBase64,
                            contentDescription = "Evidencia final",
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                    OutlinedButton(
                        onClick = { evidencePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("closure_evidence_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (evidenceBase64 != null) "Cambiar evidencia" else "Subir evidencia fotográfica")
                    }
                }
            }

            // Mutual star rating
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Califica a ${if (isClient) job.providerName else job.clientName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    StarRatingSelector(rating = rating, onRatingSelected = { rating = it })
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Comentario verificado") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("closure_comment_input"),
                    )
                }
            }

            // Payment confirmation
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Declaración de pago", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    options.forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { declaration = value }
                                .padding(vertical = 4.dp)
                                .testTag("payment_option_${value.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = declaration == value, onClick = { declaration = value })
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    OutlinedTextField(
                        value = paymentNotes,
                        onValueChange = { paymentNotes = it },
                        label = { Text("Notas o referencia de pago (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Button(
                onClick = {
                    viewModel.submitJobClosure(
                        job = job,
                        myProfile = myProfile,
                        rating = rating,
                        comment = comment.trim(),
                        declaration = declaration,
                        paymentNotes = paymentNotes.trim(),
                        evidenceBase64 = evidenceBase64,
                        onDone = { onCompleted() },
                    )
                },
                enabled = !isBusy && (!isClient || !evidenceBase64.isNullOrBlank() || !job.finalEvidenceBase64.isNullOrBlank()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_closure_button"),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Confirmar cierre y calificación")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
