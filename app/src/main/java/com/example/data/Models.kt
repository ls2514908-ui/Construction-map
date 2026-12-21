package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

object ObraTrades {
    val ALL = listOf(
        "Contratista",
        "Arquitectura",
        "Albañilería",
        "Plomería",
        "Electricidad",
        "Pintura",
        "Carpintería",
        "Herrería",
        "Impermeabilización",
    )
}

enum class UserRole(val label: String) {
    CLIENT("Cliente"),
    PROVIDER("Prestador"),
    DUAL("Dual");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CLIENT
    }
}

enum class AccountStatus(val label: String) {
    ACTIVE("Activa"),
    BLOCKED_REPUTATION("Bloqueada (< 3.0)"),
    APPEAL_PENDING("Apelación en revisión");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class AvailabilityStatus(val label: String) {
    ONLINE("En línea"),
    BUSY("Ocupado"),
    OFFLINE("Desconectado");

    companion object {
        fun fromRaw(raw: String?): AvailabilityStatus =
            entries.firstOrNull { it.name == raw } ?: OFFLINE
    }
}

enum class JobStatus(val label: String) {
    SOLICITUD_CREADA("Solicitud creada"),
    COTIZADO("Cotizado"),
    EN_PROGRESO("En progreso"),
    CONCLUIDO_PENDIENTE_CIERRE("Pendiente de cierre"),
    CERRADO_PAGADO("Cerrado y pagado"),
    PENDIENTE_PAGO("Pago pendiente"),
    EN_DISPUTA("En disputa"),
    CANCELADO("Cancelado");

    companion object {
        fun fromRaw(raw: String?): JobStatus =
            entries.firstOrNull { it.name == raw } ?: SOLICITUD_CREADA
    }
}

enum class PaymentDeclaration(val label: String) {
    PAID("Pagado"),
    UNPAID("No pagado"),
    PENDING("Pendiente");

    companion object {
        fun fromRaw(raw: String?): PaymentDeclaration? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class QuoteCategory(val label: String) {
    MATERIAL("Materiales"),
    LABOR("Mano de obra"),
    EXTRA("Costos extra");

    companion object {
        fun fromRaw(raw: String?): QuoteCategory =
            entries.firstOrNull { it.name == raw } ?: EXTRA
    }
}

enum class AppointmentType(val label: String) {
    TECHNICAL_VISIT("Visita técnica"),
    START_DATE("Inicio de obra"),
    DELIVERY("Entrega final");

    companion object {
        fun fromRaw(raw: String?): AppointmentType =
            entries.firstOrNull { it.name == raw } ?: TECHNICAL_VISIT
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val businessName: String? = null,
    val activeRole: String = UserRole.CLIENT.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val trades: List<String> = emptyList(),
    val zoneLabel: String? = null,
    val bio: String? = null,
    val logoBase64: String? = null,
    val availability: String = AvailabilityStatus.OFFLINE.name,
    val coverageRadiusKm: Double = 10.0,
    val approxLat: Double = 19.43,
    val approxLng: Double = -99.13,
    val ratingAvg: Double = 0.0,
    val completedReviewsCount: Long = 0L,
    val pendingClosureCount: Long = 0L,
    val pendingPaymentCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val birthDate: String? = null,
    val phone: String? = null,
    val exactAddress: String? = null,
    val taxId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FeedPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorZone: String? = null,
    val authorRating: Double = 0.0,
    val authorReviewsCount: Long = 0L,
    val postType: String = "SERVICE_PACKAGE", // PORTFOLIO | SERVICE_PACKAGE
    val title: String = "",
    val description: String? = null,
    val trade: String = "Contratista",
    val referencePrice: Double? = null,
    val currency: String = "MXN",
    val showcaseKey: String? = null,
    val imageBase64: String? = null,
    val visibility: String = "PUBLIC",
    val savesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CrmClient(
    @DocumentId val id: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val privateNotes: String? = null,
    val solvencyFlag: String = "SOLVENT", // SOLVENT | PENDING_PAYMENT | DISPUTED
    val totalJobs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Job(
    @DocumentId val id: String = "",
    val clientId: String = "",
    val providerId: String = "",
    val clientName: String = "",
    val providerName: String = "",
    val memberUids: List<String> = emptyList(),
    val trade: String = "",
    val title: String = "",
    val problemDescription: String = "",
    val requestPhotoBase64: String? = null,
    val finalEvidenceBase64: String? = null,
    val approxLat: Double = 19.43,
    val approxLng: Double = -99.13,
    val exactAddress: String? = null,
    val status: String = JobStatus.SOLICITUD_CREADA.name,
    val agreedAmount: Double? = null,
    val currency: String = "MXN",
    val clientPaymentStatus: String? = null,
    val providerPaymentStatus: String? = null,
    val clientPaymentNotes: String? = null,
    val providerPaymentNotes: String? = null,
    val clientReviewed: Boolean = false,
    val providerReviewed: Boolean = false,
    val clientClosureDone: Boolean = false,
    val providerClosureDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "TEXT", // TEXT | IMAGE | LOCATION | QUOTE_CARD | APPOINTMENT_CARD
    val body: String = "",
    val imageBase64: String? = null,
    val quoteId: String? = null,
    val appointmentId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuoteRecord(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val providerId: String = "",
    val clientId: String = "",
    val memberUids: List<String> = emptyList(),
    val businessName: String = "",
    val logoBase64: String? = null,
    val lineItems: List<Map<String, Any>> = emptyList(),
    val materialsTotal: Double = 0.0,
    val laborTotal: Double = 0.0,
    val extrasTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val currency: String = "MXN",
    val estimatedDays: Long = 1L,
    val validityDays: Long = 7L,
    val terms: String? = null,
    val status: String = "SENT", // SENT | APPROVED | REJECTED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class QuoteLineItemDraft(
    val id: String,
    val category: QuoteCategory = QuoteCategory.LABOR,
    val description: String = "",
    val quantity: String = "1",
    val unitPrice: String = "",
) {
    val subtotal: Double
        get() = (quantity.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) *
            (unitPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)

    fun toMap(): Map<String, Any> = mapOf(
        "category" to category.name,
        "description" to description.trim().take(120),
        "quantity" to (quantity.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
        "unitPrice" to (unitPrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
    )
}

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val proposedBy: String = "",
    val memberUids: List<String> = emptyList(),
    val appointmentType: String = AppointmentType.TECHNICAL_VISIT.name,
    val dateLabel: String = "",
    val notes: String? = null,
    val status: String = "PROPOSED", // PROPOSED | CONFIRMED | RESCHEDULED | COMPLETED | CANCELLED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val reviewerId: String = "",
    val revieweeId: String = "",
    val reviewerName: String = "",
    val reviewerSide: String = "CLIENT",
    val rating: Long = 5L,
    val comment: String? = null,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Dispute(
    @DocumentId val id: String = "",
    val jobId: String = "",
    val clientId: String = "",
    val providerId: String = "",
    val memberUids: List<String> = emptyList(),
    val clientDeclaration: String = "PAID",
    val providerDeclaration: String = "UNPAID",
    val evidenceSummary: String? = null,
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * Progressive privacy helper: snaps raw GPS coordinates to an approximate ~1.1km grid
 * so exact home/street addresses are never exposed on the public map.
 */
fun snapToPrivacyGrid(coord: Double): Double = round(coord * 100.0) / 100.0

fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return (2 * r * asin(sqrt(a))).let { round(it * 10.0) / 10.0 }
}

fun formatMoney(amount: Double, currency: String = "MXN"): String =
    "$${"%,.2f".format(amount)} $currency"
