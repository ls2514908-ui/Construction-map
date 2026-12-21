package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.round

class JobsAndFsmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Inicia sesión con Google para continuar.")

    private fun handleStreamError(error: Throwable, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        if (auth.currentUser != null) {
            handleFirestoreError(root, op, path)
        }
    }

    fun observeMyJobs(uid: String): Flow<List<Job>> =
        db.collection("jobs")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Job::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "jobs")
                throw error
            }

    fun observeMessages(jobId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("jobs").document(jobId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "jobs/$jobId/messages")
                throw error
            }

    fun observeQuotes(jobId: String, uid: String): Flow<List<QuoteRecord>> =
        db.collection("jobs").document(jobId).collection("quotes")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(QuoteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "jobs/$jobId/quotes")
                throw error
            }

    fun observeAppointments(jobId: String, uid: String): Flow<List<Appointment>> =
        db.collection("jobs").document(jobId).collection("appointments")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Appointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "jobs/$jobId/appointments")
                throw error
            }

    fun observeMyDisputes(uid: String): Flow<List<Dispute>> =
        db.collection("disputes")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Dispute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "disputes")
                throw error
            }

    suspend fun createJobRequest(
        clientProfile: PublicProfile,
        providerProfile: PublicProfile,
        trade: String,
        title: String,
        problemDescription: String,
        rawLat: Double,
        rawLng: Double,
        requestPhotoBase64: String?,
        existingJobs: List<Job>,
    ): Result<String> {
        return try {
            val uid = requireUid()
            check(clientProfile.accountStatus == AccountStatus.ACTIVE.name) {
                "Tu cuenta está bloqueada por reputación (< 3.0 estrellas)."
            }
            check(providerProfile.accountStatus == AccountStatus.ACTIVE.name) {
                "Este prestador no está disponible actualmente."
            }
            val pendingForClient = existingJobs.count {
                it.clientId == uid &&
                    it.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name &&
                    !it.clientClosureDone
            }
            check(pendingForClient == 0) {
                "Tienes $pendingForClient trabajo(s) pendiente(s) de cierre obligatorio. Complétalos antes de contratar."
            }
            val hasCrossDispute = existingJobs.any {
                it.status == JobStatus.EN_DISPUTA.name &&
                    ((it.clientId == uid && it.providerId == providerProfile.userId) ||
                        (it.providerId == uid && it.clientId == providerProfile.userId))
            }
            check(!hasCrossDispute) {
                "Contratación cruzada bloqueada: existe una disputa abierta con este usuario."
            }
            require(title.trim().length in 3..120) { "Título requerido (3–120 caracteres)." }
            require(problemDescription.trim().length in 3..1000) { "Describe el problema (3–1000 caracteres)." }

            val jobRef = db.collection("jobs").document()
            val memberUids = listOf(uid, providerProfile.userId)
            val payload = mapOf(
                "clientId" to uid,
                "providerId" to providerProfile.userId,
                "clientName" to clientProfile.displayName.take(80),
                "providerName" to (providerProfile.businessName?.takeIf { it.isNotBlank() }
                    ?: providerProfile.displayName).take(80),
                "memberUids" to memberUids,
                "trade" to trade.take(50),
                "title" to title.trim().take(120),
                "problemDescription" to problemDescription.trim().take(1000),
                "requestPhotoBase64" to requestPhotoBase64,
                "approxLat" to snapToPrivacyGrid(rawLat),
                "approxLng" to snapToPrivacyGrid(rawLng),
                "status" to JobStatus.SOLICITUD_CREADA.name,
                "currency" to "MXN",
                "clientReviewed" to false,
                "providerReviewed" to false,
                "clientClosureDone" to false,
                "providerClosureDone" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val logRef = db.collection("audit_logs").document()
            db.runBatch { batch ->
                @Suppress("UNCHECKED_CAST")
                batch.set(jobRef, payload as Map<String, Any>)
                batch.set(
                    logRef,
                    mapOf(
                        "actorId" to uid,
                        "entityType" to "jobs",
                        "entityId" to jobRef.id,
                        "action" to "JOB_REQUESTED",
                        "details" to "trade=$trade provider=${providerProfile.userId}",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(jobRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "jobs")
            Result.failure(e)
        }
    }

    suspend fun sendChatMessage(
        job: Job,
        senderName: String,
        body: String,
        messageType: String = "TEXT",
        imageBase64: String? = null,
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            require(body.isNotBlank() || !imageBase64.isNullOrBlank()) { "El mensaje no puede estar vacío." }
            val msgRef = db.collection("jobs").document(job.id).collection("messages").document()
            val payload = mapOf(
                "jobId" to job.id,
                "senderId" to uid,
                "senderName" to senderName.take(80),
                "memberUids" to job.memberUids,
                "messageType" to messageType,
                "body" to body.trim().take(1000),
                "imageBase64" to imageBase64,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            msgRef.set(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "jobs/${job.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun sendQuoteSheet(
        job: Job,
        providerProfile: PublicProfile,
        businessName: String,
        logoBase64: String?,
        items: List<QuoteLineItemDraft>,
        estimatedDays: Int,
        validityDays: Int,
        terms: String,
        allJobs: List<Job>,
    ): Result<String> {
        return try {
            val uid = requireUid()
            check(job.providerId == uid) { "Solo el prestador asignado puede emitir cotizaciones." }
            check(providerProfile.accountStatus == AccountStatus.ACTIVE.name) {
                "Cuenta bloqueada: no puedes enviar cotizaciones."
            }
            val pendingForProvider = allJobs.count {
                it.providerId == uid &&
                    it.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name &&
                    !it.providerClosureDone
            }
            check(pendingForProvider == 0) {
                "Bloqueo operativo: registra tu respuesta de pago en $pendingForProvider trabajo(s) pendiente(s)."
            }

            val cleanItems = items.filter { it.description.trim().isNotEmpty() }
            require(cleanItems.isNotEmpty()) { "Agrega al menos un concepto." }
            val materialsTotal = cleanItems.filter { it.category == QuoteCategory.MATERIAL }.sumOf { it.subtotal }
            val laborTotal = cleanItems.filter { it.category == QuoteCategory.LABOR }.sumOf { it.subtotal }
            val extrasTotal = cleanItems.filter { it.category == QuoteCategory.EXTRA }.sumOf { it.subtotal }
            val grandTotal = materialsTotal + laborTotal + extrasTotal
            require(grandTotal > 0.0) { "El total de la cotización debe ser mayor a $0." }

            val quoteRef = db.collection("jobs").document(job.id).collection("quotes").document()
            val msgRef = db.collection("jobs").document(job.id).collection("messages").document()
            val jobRef = db.collection("jobs").document(job.id)

            val quotePayload = mapOf(
                "jobId" to job.id,
                "providerId" to uid,
                "clientId" to job.clientId,
                "memberUids" to job.memberUids,
                "businessName" to businessName.trim().take(100),
                "logoBase64" to logoBase64,
                "lineItems" to cleanItems.map { it.toMap() },
                "materialsTotal" to round(materialsTotal * 100) / 100.0,
                "laborTotal" to round(laborTotal * 100) / 100.0,
                "extrasTotal" to round(extrasTotal * 100) / 100.0,
                "grandTotal" to round(grandTotal * 100) / 100.0,
                "currency" to job.currency,
                "estimatedDays" to estimatedDays.coerceIn(1, 365).toLong(),
                "validityDays" to validityDays.coerceIn(1, 90).toLong(),
                "terms" to terms.trim().take(600).takeIf { it.isNotEmpty() },
                "status" to "SENT",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val msgPayload = mapOf(
                "jobId" to job.id,
                "senderId" to uid,
                "senderName" to businessName.trim().take(80),
                "memberUids" to job.memberUids,
                "messageType" to "QUOTE_CARD",
                "body" to "Cotización enviada por ${formatMoney(grandTotal, job.currency)}",
                "quoteId" to quoteRef.id,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            db.runBatch { batch ->
                @Suppress("UNCHECKED_CAST")
                batch.set(quoteRef, quotePayload as Map<String, Any>)
                batch.set(msgRef, msgPayload)
                if (job.status == JobStatus.SOLICITUD_CREADA.name) {
                    batch.update(
                        jobRef,
                        mapOf("status" to JobStatus.COTIZADO.name, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
            }.await()
            Result.success(quoteRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "jobs/${job.id}/quotes")
            Result.failure(e)
        }
    }

    suspend fun respondToQuote(
        job: Job,
        quote: QuoteRecord,
        approve: Boolean,
        clientName: String,
        exactAddress: String?,
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            check(job.clientId == uid) { "Solo el cliente puede aprobar o rechazar la cotización." }
            val quoteRef = db.collection("jobs").document(job.id).collection("quotes").document(quote.id)
            val jobRef = db.collection("jobs").document(job.id)
            val msgRef = db.collection("jobs").document(job.id).collection("messages").document()
            val logRef = db.collection("audit_logs").document()

            db.runBatch { batch ->
                batch.update(
                    quoteRef,
                    mapOf(
                        "status" to if (approve) "APPROVED" else "REJECTED",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (approve) {
                    val jobUpdates = mutableMapOf<String, Any?>(
                        "status" to JobStatus.EN_PROGRESO.name,
                        "agreedAmount" to quote.grandTotal,
                        "exactAddress" to exactAddress?.trim()?.take(240)?.takeIf { it.isNotEmpty() },
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    @Suppress("UNCHECKED_CAST")
                    batch.update(jobRef, jobUpdates.filterValues { it != null } as Map<String, Any>)
                }
                batch.set(
                    msgRef,
                    mapOf(
                        "jobId" to job.id,
                        "senderId" to uid,
                        "senderName" to clientName.take(80),
                        "memberUids" to job.memberUids,
                        "messageType" to "TEXT",
                        "body" to if (approve) {
                            "Cotización aprobada (${formatMoney(quote.grandTotal, quote.currency)}). Ubicación exacta desbloqueada."
                        } else {
                            "Cotización rechazada. Puedes ajustar el desglose y reenviar."
                        },
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    logRef,
                    mapOf(
                        "actorId" to uid,
                        "entityType" to "quotes",
                        "entityId" to quote.id,
                        "action" to if (approve) "QUOTE_APPROVED" else "QUOTE_REJECTED",
                        "details" to "job=${job.id} total=${quote.grandTotal}",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "jobs/${job.id}/quotes/${quote.id}")
            Result.failure(e)
        }
    }

    suspend fun proposeAppointment(
        job: Job,
        senderName: String,
        type: AppointmentType,
        dateLabel: String,
        notes: String,
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            require(dateLabel.trim().length in 3..80) { "Indica fecha y hora de la cita." }
            val apptRef = db.collection("jobs").document(job.id).collection("appointments").document()
            val msgRef = db.collection("jobs").document(job.id).collection("messages").document()
            val payload = mapOf(
                "jobId" to job.id,
                "proposedBy" to uid,
                "memberUids" to job.memberUids,
                "appointmentType" to type.name,
                "dateLabel" to dateLabel.trim().take(80),
                "notes" to notes.trim().take(400).takeIf { it.isNotEmpty() },
                "status" to "PROPOSED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            db.runBatch { batch ->
                @Suppress("UNCHECKED_CAST")
                batch.set(apptRef, payload as Map<String, Any>)
                batch.set(
                    msgRef,
                    mapOf(
                        "jobId" to job.id,
                        "senderId" to uid,
                        "senderName" to senderName.take(80),
                        "memberUids" to job.memberUids,
                        "messageType" to "APPOINTMENT_CARD",
                        "body" to "${type.label}: ${dateLabel.trim()}",
                        "appointmentId" to apptRef.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "jobs/${job.id}/appointments")
            Result.failure(e)
        }
    }

    suspend fun updateAppointmentStatus(jobId: String, appointmentId: String, newStatus: String, dateLabel: String? = null): Result<Unit> {
        return try {
            requireUid()
            val updates = mutableMapOf<String, Any?>(
                "status" to newStatus,
                "dateLabel" to dateLabel?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            @Suppress("UNCHECKED_CAST")
            db.collection("jobs").document(jobId).collection("appointments").document(appointmentId)
                .update(updates.filterValues { it != null } as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "jobs/$jobId/appointments/$appointmentId")
            Result.failure(e)
        }
    }

    suspend fun markJobFinished(job: Job): Result<Unit> {
        return try {
            val uid = requireUid()
            check(job.status == JobStatus.EN_PROGRESO.name) {
                "Solo un trabajo en progreso puede marcarse como concluido."
            }
            val jobRef = db.collection("jobs").document(job.id)
            val logRef = db.collection("audit_logs").document()
            db.runBatch { batch ->
                batch.update(
                    jobRef,
                    mapOf(
                        "status" to JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    logRef,
                    mapOf(
                        "actorId" to uid,
                        "entityType" to "jobs",
                        "entityId" to job.id,
                        "action" to "MARKED_CONCLUIDO_PENDIENTE_CIERRE",
                        "details" to "Operational closure locks activated for both parties",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "jobs/${job.id}")
            Result.failure(e)
        }
    }

    /**
     * Mandatory "Trabajo Concluido y Pagado" submission:
     * 1. Writes immutable verified review (/reviews/{jobId}_{uid})
     * 2. Reconciles double payment confirmation (CERRADO_PAGADO / PENDIENTE_PAGO / EN_DISPUTA)
     * 3. Recalculates peer reputation & enforces < 3.0 star lock after >= 3 verified reviews
     * 4. Logs auditable FSM event
     */
    suspend fun submitJobClosure(
        job: Job,
        myProfile: PublicProfile,
        rating: Int,
        comment: String,
        paymentDeclaration: PaymentDeclaration,
        paymentNotes: String,
        evidenceBase64: String?,
    ): Result<JobStatus> {
        return try {
            val uid = requireUid()
            val isClient = uid == job.clientId
            val isProvider = uid == job.providerId
            check(isClient || isProvider) { "Solo los participantes pueden cerrar este trabajo." }
            check(job.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name || job.status == JobStatus.PENDIENTE_PAGO.name) {
                "Este trabajo no se encuentra en estado de cierre."
            }
            require(rating in 1..5) { "Selecciona una calificación de 1 a 5 estrellas." }
            if (isClient) {
                require(paymentDeclaration == PaymentDeclaration.PAID || paymentDeclaration == PaymentDeclaration.UNPAID) {
                    "El cliente debe indicar Pagado o No pagado."
                }
                require(!evidenceBase64.isNullOrBlank() || !job.finalEvidenceBase64.isNullOrBlank()) {
                    "Adjunta evidencia fotográfica final antes de cerrar."
                }
            }

            val revieweeId = if (isClient) job.providerId else job.clientId
            val reviewerSide = if (isClient) "CLIENT" else "PROVIDER"
            val newClientPay = if (isClient) paymentDeclaration.name else job.clientPaymentStatus
            val newProviderPay = if (isProvider) paymentDeclaration.name else job.providerPaymentStatus
            val newClientReviewed = job.clientReviewed || isClient
            val newProviderReviewed = job.providerReviewed || isProvider
            val finalEvidence = evidenceBase64 ?: job.finalEvidenceBase64
            val newClientDone = !finalEvidence.isNullOrBlank() && newClientReviewed && !newClientPay.isNullOrBlank()
            val newProviderDone = newProviderReviewed && !newProviderPay.isNullOrBlank()

            val nextStatus: JobStatus = when {
                newClientPay == null || newProviderPay == null -> JobStatus.CONCLUIDO_PENDIENTE_CIERRE
                newClientPay == PaymentDeclaration.PAID.name && newProviderPay == PaymentDeclaration.PAID.name ->
                    if (newClientDone && newProviderDone) JobStatus.CERRADO_PAGADO else JobStatus.CONCLUIDO_PENDIENTE_CIERRE
                (newClientPay == PaymentDeclaration.PAID.name && newProviderPay == PaymentDeclaration.UNPAID.name) ||
                    (newClientPay == PaymentDeclaration.UNPAID.name && newProviderPay == PaymentDeclaration.PAID.name) ->
                    JobStatus.EN_DISPUTA
                else -> JobStatus.PENDIENTE_PAGO
            }

            val reviewId = "${job.id}_$uid"
            val reviewRef = db.collection("reviews").document(reviewId)
            val existingReview = reviewRef.get().await()
            val jobRef = db.collection("jobs").document(job.id)
            val logRef = db.collection("audit_logs").document()

            val disputeRef = db.collection("disputes").document(job.id)
            val existingDispute = if (nextStatus == JobStatus.EN_DISPUTA) disputeRef.get().await() else null

            val batch = db.batch()
            if (!existingReview.exists()) {
                val reviewPayload = mapOf(
                    "jobId" to job.id,
                    "reviewerId" to uid,
                    "revieweeId" to revieweeId,
                    "reviewerName" to myProfile.displayName.take(80),
                    "reviewerSide" to reviewerSide,
                    "rating" to rating.toLong(),
                    "comment" to comment.trim().take(600).takeIf { it.isNotEmpty() },
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                batch.set(reviewRef, reviewPayload as Map<String, Any>)
            }

            val jobUpdates = mutableMapOf<String, Any?>(
                "status" to nextStatus.name,
                "finalEvidenceBase64" to finalEvidence,
                "clientPaymentStatus" to newClientPay,
                "providerPaymentStatus" to newProviderPay,
                "clientPaymentNotes" to if (isClient) paymentNotes.trim().take(500).takeIf { it.isNotEmpty() } else job.clientPaymentNotes,
                "providerPaymentNotes" to if (isProvider) paymentNotes.trim().take(500).takeIf { it.isNotEmpty() } else job.providerPaymentNotes,
                "clientReviewed" to newClientReviewed,
                "providerReviewed" to newProviderReviewed,
                "clientClosureDone" to newClientDone,
                "providerClosureDone" to newProviderDone,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            @Suppress("UNCHECKED_CAST")
            batch.update(jobRef, jobUpdates.filterValues { it != null } as Map<String, Any>)

            if (nextStatus == JobStatus.EN_DISPUTA) {
                if (existingDispute?.exists() == true) {
                    batch.update(
                        disputeRef,
                        mapOf(
                            "clientDeclaration" to (newClientPay ?: "UNPAID"),
                            "providerDeclaration" to (newProviderPay ?: "UNPAID"),
                            "evidenceSummary" to "Contradicción de pago detectada: Cliente=$newClientPay, Prestador=$newProviderPay.",
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    batch.set(
                        disputeRef,
                        mapOf(
                            "jobId" to job.id,
                            "clientId" to job.clientId,
                            "providerId" to job.providerId,
                            "memberUids" to job.memberUids,
                            "clientDeclaration" to (newClientPay ?: "UNPAID"),
                            "providerDeclaration" to (newProviderPay ?: "UNPAID"),
                            "evidenceSummary" to "Contradicción de pago detectada: Cliente=$newClientPay, Prestador=$newProviderPay.",
                            "status" to "OPEN",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            batch.set(
                logRef,
                mapOf(
                    "actorId" to uid,
                    "entityType" to "jobs",
                    "entityId" to job.id,
                    "action" to "CLOSURE_${nextStatus.name}",
                    "details" to "side=$reviewerSide pay=${paymentDeclaration.name} rating=$rating",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            // Recalculate peer reputation & trigger automatic < 3.0 block (min 3 reviews grace period)
            recalculateAndEnforceReputationBlock(revieweeId)

            // Sync provider CRM solvency flag if current user is provider
            if (isProvider) {
                val flag = when (nextStatus) {
                    JobStatus.EN_DISPUTA -> "DISPUTED"
                    JobStatus.PENDIENTE_PAGO -> "PENDING_PAYMENT"
                    else -> "SOLVENT"
                }
                val crmRef = db.collection("users").document(uid).collection("crm_clients").document(job.clientId)
                val existingCrm = crmRef.get().await()
                if (existingCrm.exists()) {
                    crmRef.update(
                        mapOf(
                            "solvencyFlag" to flag,
                            "totalJobs" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    crmRef.set(
                        mapOf(
                            "clientUid" to job.clientId,
                            "clientName" to job.clientName.take(80),
                            "privateNotes" to "",
                            "solvencyFlag" to flag,
                            "totalJobs" to 1L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            Result.success(nextStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "jobs/${job.id}/closure")
            Result.failure(e)
        }
    }

    private suspend fun recalculateAndEnforceReputationBlock(targetUserId: String) {
        try {
            val reviewsSnap = db.collection("reviews")
                .whereEqualTo("visibility", "PUBLIC")
                .whereEqualTo("revieweeId", targetUserId)
                .get()
                .await()
            val ratings = reviewsSnap.documents.mapNotNull { it.getLong("rating") }
            val count = ratings.size.toLong()
            val avg = if (count > 0) round((ratings.average()) * 100.0) / 100.0 else 0.0

            val profileRef = db.collection("public_profiles").document(targetUserId)
            val snap = profileRef.get().await()
            if (!snap.exists()) return
            val currentStatus = snap.getString("accountStatus") ?: AccountStatus.ACTIVE.name
            val shouldBlock = count >= 3L && avg < 3.0 && currentStatus == AccountStatus.ACTIVE.name

            val updates = mutableMapOf<String, Any>(
                "ratingAvg" to avg,
                "completedReviewsCount" to count,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (shouldBlock) {
                updates["accountStatus"] = AccountStatus.BLOCKED_REPUTATION.name
                updates["availability"] = AvailabilityStatus.OFFLINE.name
            }
            profileRef.update(updates).await()

            if (shouldBlock) {
                db.collection("audit_logs").document().set(
                    mapOf(
                        "actorId" to requireUid(),
                        "entityType" to "public_profiles",
                        "entityId" to targetUserId,
                        "action" to "AUTO_BLOCKED_REPUTATION",
                        "details" to "ratingAvg=$avg reviews=$count (<3.0 rule)",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$targetUserId")
        }
    }
}
