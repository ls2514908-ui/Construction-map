package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.AppointmentType
import com.example.data.ImageUtils
import com.example.data.PublicProfile
import com.example.data.QuoteCategory
import com.example.data.QuoteLineItemDraft
import com.example.data.QuoteRecord
import com.example.data.formatMoney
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
import com.example.ui.theme.EmeraldVerified
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuoteEditorSheetContent(
    providerProfile: PublicProfile,
    isBusy: Boolean,
    onSendQuote: (
        businessName: String,
        logoBase64: String?,
        items: List<QuoteLineItemDraft>,
        estimatedDays: Int,
        validityDays: Int,
        terms: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var businessName by remember {
        mutableStateOf(providerProfile.businessName?.takeIf { it.isNotBlank() } ?: providerProfile.displayName)
    }
    var logoBase64 by remember { mutableStateOf(providerProfile.logoBase64) }
    var estimatedDaysText by remember { mutableStateOf("3") }
    var validityDaysText by remember { mutableStateOf("7") }
    var terms by remember { mutableStateOf("50% anticipo al aprobar, 50% al entregar obra.") }

    val lineItems = remember {
        mutableStateListOf(
            QuoteLineItemDraft(id = UUID.randomUUID().toString(), category = QuoteCategory.LABOR, description = "Mano de obra", quantity = "1", unitPrice = ""),
            QuoteLineItemDraft(id = UUID.randomUUID().toString(), category = QuoteCategory.MATERIAL, description = "Materiales", quantity = "1", unitPrice = ""),
        )
    }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageUtils.compressUriToBase64(context, uri, maxDimension = 360, quality = 65)?.let { logoBase64 = it }
            }
        }
    }

    val matTotal = lineItems.filter { it.category == QuoteCategory.MATERIAL }.sumOf { it.subtotal }
    val laborTotal = lineItems.filter { it.category == QuoteCategory.LABOR }.sumOf { it.subtotal }
    val extraTotal = lineItems.filter { it.category == QuoteCategory.EXTRA }.sumOf { it.subtotal }
    val grandTotal = matTotal + laborTotal + extraTotal

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UserAvatar(name = businessName, logoBase64 = logoBase64, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text("Hoja de cotización", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Se enviará directamente al chat del trabajo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(
                onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Subir logo", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Logo")
            }
        }

        OutlinedTextField(
            value = businessName,
            onValueChange = { businessName = it },
            label = { Text("Razón social o nombre comercial") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        lineItems.forEachIndexed { idx, item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            QuoteCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = item.category == cat,
                                    onClick = { lineItems[idx] = item.copy(category = cat) },
                                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }
                        if (lineItems.size > 1) {
                            IconButton(onClick = { lineItems.removeAt(idx) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar concepto", tint = CrimsonDispute)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = item.description,
                        onValueChange = { lineItems[idx] = item.copy(description = it) },
                        label = { Text("Concepto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = item.quantity,
                            onValueChange = { lineItems[idx] = item.copy(quantity = it) },
                            label = { Text("Cant.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = item.unitPrice,
                            onValueChange = { lineItems[idx] = item.copy(unitPrice = it) },
                            label = { Text("P. Unit. (MXN)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1.6f),
                        )
                    }
                }
            }
        }

        TextButton(
            onClick = {
                lineItems.add(
                    QuoteLineItemDraft(id = UUID.randomUUID().toString(), category = QuoteCategory.EXTRA, description = "", quantity = "1", unitPrice = "")
                )
            },
            modifier = Modifier.testTag("add_quote_line_button"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Agregar concepto")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = estimatedDaysText,
                onValueChange = { estimatedDaysText = it },
                label = { Text("Entrega (días)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = validityDaysText,
                onValueChange = { validityDaysText = it },
                label = { Text("Vigencia (días)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = terms,
            onValueChange = { terms = it },
            label = { Text("Condiciones y garantías") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = AmberSoft),
            border = BorderStroke(1.dp, AmberObra.copy(alpha = 0.4f)),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Materiales: ${formatMoney(matTotal)}", style = MaterialTheme.typography.bodySmall, color = AmberInk)
                Text("Mano de obra: ${formatMoney(laborTotal)}", style = MaterialTheme.typography.bodySmall, color = AmberInk)
                Text("Costos extra: ${formatMoney(extraTotal)}", style = MaterialTheme.typography.bodySmall, color = AmberInk)
                HorizontalDivider(color = AmberObra.copy(alpha = 0.3f), modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Total cotizado: ${formatMoney(grandTotal)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberInk,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Button(
            onClick = {
                onSendQuote(
                    businessName.trim().ifBlank { providerProfile.displayName },
                    logoBase64,
                    lineItems.toList(),
                    (estimatedDaysText.toIntOrNull() ?: 1).coerceAtLeast(1),
                    (validityDaysText.toIntOrNull() ?: 7).coerceAtLeast(1),
                    terms.trim(),
                )
            },
            enabled = grandTotal > 0.0 && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("send_quote_sheet_button"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Enviar cotización al chat")
        }
    }
}

@Composable
fun QuoteMessageCard(
    quote: QuoteRecord,
    isClient: Boolean,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val (bg, fg, statusLabel) = when (quote.status) {
        "APPROVED" -> Triple(EmeraldSoft, EmeraldInk, "Aprobada")
        "REJECTED" -> Triple(CrimsonSoft, CrimsonInk, "Rechazada")
        else -> Triple(AmberSoft, AmberInk, "Pendiente")
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quote_card_${quote.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, if (quote.status == "APPROVED") EmeraldVerified else AmberObra.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UserAvatar(name = quote.businessName, logoBase64 = quote.logoBase64, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(quote.businessName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Hoja de cotización", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(statusLabel, bg, fg)
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            quote.lineItems.forEach { raw ->
                val desc = raw["description"]?.toString().orEmpty()
                val qty = (raw["quantity"] as? Number)?.toDouble() ?: 1.0
                val unit = (raw["unitPrice"] as? Number)?.toDouble() ?: 0.0
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${desc.ifBlank { "Concepto" }} (x${if (qty % 1.0 == 0.0) qty.toInt() else qty})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(formatMoney(qty * unit, quote.currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(formatMoney(quote.grandTotal, quote.currency), style = MaterialTheme.typography.titleSmall, color = AmberObra, fontWeight = FontWeight.Bold)
            }

            Text(
                text = "Entrega estimada: ${quote.estimatedDays} día(s) · Vigencia: ${quote.validityDays} día(s)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!quote.terms.isNullOrBlank()) {
                Text(quote.terms, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (isClient && quote.status == "SENT") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reject_quote_${quote.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonDispute),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Rechazar")
                    }
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("approve_quote_${quote.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = Color.White),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Aprobar")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgendaSectionContent(
    appointments: List<Appointment>,
    currentUserId: String,
    onPropose: (AppointmentType, String, String) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
) {
    var type by remember { mutableStateOf(AppointmentType.TECHNICAL_VISIT) }
    var dateLabel by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Proponer cita o entrega", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppointmentType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Fecha y hora (ej. Viernes 10:30 AM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas / detalles de acceso") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onPropose(type, dateLabel.trim(), notes.trim())
                        dateLabel = ""
                        notes = ""
                    },
                    enabled = dateLabel.trim().length >= 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Agendar propuesta")
                }
            }
        }

        appointments.forEach { appt ->
            val tLabel = AppointmentType.fromRaw(appt.appointmentType).label
            val (bg, fg, stLbl) = when (appt.status) {
                "CONFIRMED" -> Triple(EmeraldSoft, EmeraldInk, "Confirmada")
                "RESCHEDULED" -> Triple(AmberSoft, AmberInk, "Reagendada")
                "CANCELLED" -> Triple(CrimsonSoft, CrimsonInk, "Cancelada")
                else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Propuesta")
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(tLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(stLbl, bg, fg)
                    }
                    Text(appt.dateLabel, style = MaterialTheme.typography.bodyMedium)
                    if (!appt.notes.isNullOrBlank()) {
                        Text(appt.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (appt.status == "PROPOSED" && appt.proposedBy != currentUserId) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onUpdateStatus(appt.id, "CONFIRMED") }) { Text("Confirmar") }
                            OutlinedButton(onClick = { onUpdateStatus(appt.id, "RESCHEDULED") }) { Text("Reagendar") }
                        }
                    }
                }
            }
        }
    }
}
