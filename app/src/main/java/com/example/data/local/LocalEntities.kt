package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_accounts")
data class LocalAccountEntity(
    @PrimaryKey val uid: String,
    val usernameLower: String,
    val usernameDisplay: String,
    val passwordHash: String,
    val passwordSalt: String,
    val email: String = "",
    val birthDate: String? = null,
    val phone: String? = null,
    val exactAddress: String? = null,
    val taxId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_profiles")
data class LocalProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val businessName: String? = null,
    val activeRole: String = "CLIENT",
    val accountStatus: String = "ACTIVE",
    val tradesJson: String = "[]",
    val zoneLabel: String? = null,
    val bio: String? = null,
    val logoBase64: String? = null,
    val availability: String = "OFFLINE",
    val coverageRadiusKm: Double = 12.0,
    val approxLat: Double = 19.43,
    val approxLng: Double = -99.13,
    val ratingAvg: Double = 0.0,
    val completedReviewsCount: Long = 0L,
    val pendingClosureCount: Long = 0L,
    val pendingPaymentCount: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_posts")
data class LocalPostEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val authorName: String,
    val authorZone: String? = null,
    val authorRating: Double = 0.0,
    val authorReviewsCount: Long = 0L,
    val postType: String = "SERVICE_PACKAGE",
    val title: String,
    val description: String? = null,
    val trade: String,
    val referencePrice: Double? = null,
    val currency: String = "MXN",
    val showcaseKey: String? = null,
    val imageBase64: String? = null,
    val savesCount: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_favorites", primaryKeys = ["ownerUid", "postId"])
data class LocalFavoriteEntity(
    val ownerUid: String,
    val postId: String,
    val savedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_crm_clients", primaryKeys = ["providerUid", "clientUid"])
data class LocalCrmClientEntity(
    val providerUid: String,
    val clientUid: String,
    val clientName: String,
    val privateNotes: String? = null,
    val solvencyFlag: String = "SOLVENT",
    val totalJobs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_jobs")
data class LocalJobEntity(
    @PrimaryKey val id: String,
    val clientId: String,
    val providerId: String,
    val clientName: String,
    val providerName: String,
    val trade: String,
    val title: String,
    val problemDescription: String,
    val requestPhotoBase64: String? = null,
    val finalEvidenceBase64: String? = null,
    val approxLat: Double = 19.43,
    val approxLng: Double = -99.13,
    val exactAddress: String? = null,
    val status: String = "SOLICITUD_CREADA",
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
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_messages")
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val senderId: String,
    val senderName: String,
    val messageType: String = "TEXT",
    val body: String,
    val imageBase64: String? = null,
    val quoteId: String? = null,
    val appointmentId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_quotes")
data class LocalQuoteEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val providerId: String,
    val clientId: String,
    val businessName: String,
    val logoBase64: String? = null,
    val lineItemsJson: String = "[]",
    val materialsTotal: Double = 0.0,
    val laborTotal: Double = 0.0,
    val extrasTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val currency: String = "MXN",
    val estimatedDays: Long = 1L,
    val validityDays: Long = 7L,
    val terms: String? = null,
    val status: String = "SENT",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_appointments")
data class LocalAppointmentEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val proposedBy: String,
    val appointmentType: String,
    val dateLabel: String,
    val notes: String? = null,
    val status: String = "PROPOSED",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_reviews")
data class LocalReviewEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val reviewerId: String,
    val revieweeId: String,
    val reviewerName: String,
    val reviewerSide: String,
    val rating: Long,
    val comment: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_disputes")
data class LocalDisputeEntity(
    @PrimaryKey val id: String,
    val jobId: String,
    val clientId: String,
    val providerId: String,
    val clientDeclaration: String,
    val providerDeclaration: String,
    val evidenceSummary: String? = null,
    val status: String = "OPEN",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_appeals")
data class LocalAppealEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val reason: String,
    val ratingAtAppeal: Double,
    val reviewsCountAtAppeal: Long,
    val status: String = "PENDING",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "local_audit_logs")
data class LocalAuditLogEntity(
    @PrimaryKey val id: String,
    val actorId: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val details: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
)
