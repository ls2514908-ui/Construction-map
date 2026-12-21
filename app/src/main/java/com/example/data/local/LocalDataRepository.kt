package com.example.data.local

import com.example.data.AccountStatus
import com.example.data.Appointment
import com.example.data.AppointmentType
import com.example.data.AvailabilityStatus
import com.example.data.ChatMessage
import com.example.data.CrmClient
import com.example.data.Dispute
import com.example.data.FeedPost
import com.example.data.Job
import com.example.data.JobStatus
import com.example.data.PaymentDeclaration
import com.example.data.PrivateAccount
import com.example.data.PublicProfile
import com.example.data.QuoteCategory
import com.example.data.QuoteLineItemDraft
import com.example.data.QuoteRecord
import com.example.data.Review
import com.example.data.UserRole
import com.example.data.formatMoney
import com.example.data.snapToPrivacyGrid
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID
import kotlin.math.round

private fun Long.toTs(): Timestamp = Timestamp(Date(this))

private fun encodeStringList(items: List<String>): String =
    JSONArray(items).toString()

private fun decodeStringList(json: String): List<String> = try {
    val arr = JSONArray(json)
    List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
} catch (_: Exception) {
    emptyList()
}

private fun encodeQuoteItems(items: List<Map<String, Any>>): String {
    val arr = JSONArray()
    items.forEach { map ->
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        arr.put(obj)
    }
    return arr.toString()
}

private fun decodeQuoteItems(json: String): List<Map<String, Any>> = try {
    val arr = JSONArray(json)
    List(arr.length()) { idx ->
        val obj = arr.getJSONObject(idx)
        mapOf(
            "category" to obj.optString("category", QuoteCategory.EXTRA.name),
            "description" to obj.optString("description", ""),
            "quantity" to obj.optDouble("quantity", 1.0),
            "unitPrice" to obj.optDouble("unitPrice", 0.0),
        )
    }
} catch (_: Exception) {
    emptyList()
}

class LocalDataRepository(
    private val dao: ObraLinkDao,
    private val sessionStore: LocalSessionStore,
) {
    // --- Local Auth (PBKDF2 salted hash, no email verification or Google required) ---

    suspend fun registerLocalAccount(
        usernameOrEmail: String,
        displayName: String,
        birthDate: String?,
        password: String,
    ): Result<String> {
        return try {
            val cleanUser = usernameOrEmail.trim()
            val cleanName = displayName.trim().ifBlank { cleanUser }
            require(cleanUser.length >= 2) { "Escribe un usuario o correo (mínimo 2 caracteres)." }
            require(password.length >= 4) { "La contraseña debe tener al menos 4 caracteres." }

            val key = cleanUser.lowercase()
            if (dao.findAccountByUsername(key) != null) {
                return Result.failure(IllegalStateException("Ese usuario ya existe. Cambia a \"Iniciar sesión\"."))
            }

            val now = System.currentTimeMillis()
            val uid = "local_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val salt = LocalPasswordHasher.generateSalt()
            val hash = LocalPasswordHasher.hashPassword(password, salt)

            dao.upsertAccount(
                LocalAccountEntity(
                    uid = uid,
                    usernameLower = key,
                    usernameDisplay = cleanUser,
                    passwordHash = hash,
                    passwordSalt = salt,
                    email = if (cleanUser.contains("@")) cleanUser else "",
                    birthDate = birthDate?.trim()?.takeIf { it.isNotBlank() },
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
            dao.upsertProfile(
                LocalProfileEntity(
                    userId = uid,
                    displayName = cleanName.take(80),
                    activeRole = UserRole.CLIENT.name,
                    accountStatus = AccountStatus.ACTIVE.name,
                    availability = AvailabilityStatus.OFFLINE.name,
                    coverageRadiusKm = 12.0,
                    approxLat = 19.43,
                    approxLng = -99.13,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )
            dao.insertAuditLog(
                LocalAuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    actorId = uid,
                    entityType = "accounts",
                    entityId = uid,
                    action = "LOCAL_ACCOUNT_CREATED",
                    details = "username=$cleanUser",
                    createdAtMs = now,
                )
            )
            sessionStore.setActiveUid(uid)
            Result.success(uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginLocalAccount(usernameOrEmail: String, password: String): Result<String> {
        return try {
            val cleanUser = usernameOrEmail.trim()
            require(cleanUser.isNotBlank() && password.isNotBlank()) { "Ingresa usuario y contraseña." }
            val account = dao.findAccountByUsername(cleanUser.lowercase())
                ?: return Result.failure(IllegalStateException("Usuario no encontrado. Crea una cuenta primero."))
            val ok = LocalPasswordHasher.verifyPassword(password, account.passwordSalt, account.passwordHash)
            if (!ok) {
                return Result.failure(IllegalStateException("Contraseña incorrecta."))
            }
            sessionStore.setActiveUid(account.uid)
            Result.success(account.uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOutLocal() {
        sessionStore.setActiveUid(null)
    }

    // --- Reactive Observations ---

    fun observeMyProfile(uid: String): Flow<PublicProfile?> =
        dao.observeProfile(uid).map { it?.toDomain() }

    fun observePrivateAccount(uid: String): Flow<PrivateAccount?> =
        dao.observeAccount(uid).map { it?.toPrivateDomain() }

    fun observePublicProfiles(): Flow<List<PublicProfile>> =
        dao.observeAllProfiles().map { list -> list.map { it.toDomain() } }

    fun observeFeedPosts(): Flow<List<FeedPost>> =
        dao.observeAllPosts().map { list -> list.map { it.toDomain() } }

    fun observeFavoriteIds(uid: String): Flow<Set<String>> =
        dao.observeFavoriteIds(uid).map { it.toSet() }

    fun observeCrmClients(providerUid: String): Flow<List<CrmClient>> =
        dao.observeCrmClients(providerUid).map { list -> list.map { it.toDomain() } }

    fun observeReviewsFor(targetUid: String): Flow<List<Review>> =
        dao.observeReviewsFor(targetUid).map { list -> list.map { it.toDomain() } }

    fun observeMyJobs(uid: String): Flow<List<Job>> =
        dao.observeJobsForUser(uid).map { list -> list.map { it.toDomain() } }

    fun observeMyDisputes(uid: String): Flow<List<Dispute>> =
        dao.observeDisputesForUser(uid).map { list -> list.map { it.toDomain() } }

    fun observeMessages(jobId: String): Flow<List<ChatMessage>> =
        dao.observeMessages(jobId).map { list -> list.map { it.toDomain() } }

    fun observeQuotes(jobId: String): Flow<List<QuoteRecord>> =
        dao.observeQuotes(jobId).map { list -> list.map { it.toDomain() } }

    fun observeAppointments(jobId: String): Flow<List<Appointment>> =
        dao.observeAppointments(jobId).map { list -> list.map { it.toDomain() } }

    // --- Profile & CRM Mutations ---

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        businessName: String?,
        activeRole: UserRole,
        trades: List<String>,
        zoneLabel: String?,
        bio: String?,
        availability: AvailabilityStatus,
        coverageRadiusKm: Double,
        rawLat: Double?,
        rawLng: Double?,
        logoBase64: String?,
        email: String?,
        birthDate: String?,
        phone: String?,
        exactAddress: String?,
        taxId: String?,
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val prevProfile = dao.getProfileByUid(uid)
        val cleanName = displayName.trim().take(80).ifBlank { prevProfile?.displayName ?: "Usuario ConstruRed" }
        val status = prevProfile?.accountStatus ?: AccountStatus.ACTIVE.name
        val safeAvail = if (status != AccountStatus.ACTIVE.name) AvailabilityStatus.OFFLINE.name else availability.name

        dao.upsertProfile(
            LocalProfileEntity(
                userId = uid,
                displayName = cleanName,
                businessName = businessName?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                activeRole = activeRole.name,
                accountStatus = status,
                tradesJson = encodeStringList(trades.take(10)),
                zoneLabel = zoneLabel?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                bio = bio?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                logoBase64 = logoBase64 ?: prevProfile?.logoBase64,
                availability = safeAvail,
                coverageRadiusKm = coverageRadiusKm.coerceIn(1.0, 150.0),
                approxLat = if (rawLat != null) snapToPrivacyGrid(rawLat) else prevProfile?.approxLat ?: 19.43,
                approxLng = if (rawLng != null) snapToPrivacyGrid(rawLng) else prevProfile?.approxLng ?: -99.13,
                ratingAvg = prevProfile?.ratingAvg ?: 0.0,
                completedReviewsCount = prevProfile?.completedReviewsCount ?: 0L,
                pendingClosureCount = prevProfile?.pendingClosureCount ?: 0L,
                pendingPaymentCount = prevProfile?.pendingPaymentCount ?: 0L,
                createdAtMs = prevProfile?.createdAtMs ?: now,
                updatedAtMs = now,
            )
        )

        val prevAccount = dao.getAccountByUid(uid)
        if (prevAccount != null) {
            dao.upsertAccount(
                prevAccount.copy(
                    email = email?.trim()?.take(160).orEmpty(),
                    birthDate = birthDate?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                    phone = phone?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                    exactAddress = exactAddress?.trim()?.take(240)?.takeIf { it.isNotEmpty() },
                    taxId = taxId?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                    updatedAtMs = now,
                )
            )
        }
    }

    suspend fun setAvailability(uid: String, status: AvailabilityStatus): Result<Unit> = runCatching {
        val profile = dao.getProfileByUid(uid) ?: error("Perfil no encontrado.")
        if (status == AvailabilityStatus.ONLINE && profile.accountStatus != AccountStatus.ACTIVE.name) {
            error("Cuenta bloqueada: no puedes aparecer en línea.")
        }
        dao.upsertProfile(profile.copy(availability = status.name, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun createPost(
        uid: String,
        author: PublicProfile,
        postType: String,
        title: String,
        description: String,
        trade: String,
        referencePrice: Double?,
        showcaseKey: String,
        imageBase64: String?,
    ): Result<Unit> = runCatching {
        check(author.accountStatus == AccountStatus.ACTIVE.name) { "Tu cuenta no está activa para publicar." }
        require(title.trim().length in 3..120) { "El título debe tener entre 3 y 120 caracteres." }
        val now = System.currentTimeMillis()
        dao.upsertPost(
            LocalPostEntity(
                id = UUID.randomUUID().toString(),
                authorId = uid,
                authorName = (author.businessName?.takeIf { it.isNotBlank() } ?: author.displayName).take(80),
                authorZone = author.zoneLabel?.take(100),
                authorRating = author.ratingAvg,
                authorReviewsCount = author.completedReviewsCount,
                postType = if (postType == "PORTFOLIO") "PORTFOLIO" else "SERVICE_PACKAGE",
                title = title.trim().take(120),
                description = description.trim().take(1000).takeIf { it.isNotEmpty() },
                trade = trade.take(50),
                referencePrice = referencePrice?.coerceAtLeast(0.0),
                currency = "MXN",
                showcaseKey = showcaseKey,
                imageBase64 = imageBase64,
                savesCount = 0L,
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
    }

    suspend fun toggleFavorite(uid: String, postId: String, currentlySaved: Boolean): Result<Unit> = runCatching {
        val post = dao.getPostById(postId)
        if (currentlySaved) {
            dao.removeFavorite(uid, postId)
            if (post != null) {
                dao.upsertPost(post.copy(savesCount = (post.savesCount - 1L).coerceAtLeast(0L), updatedAtMs = System.currentTimeMillis()))
            }
        } else {
            dao.addFavorite(LocalFavoriteEntity(ownerUid = uid, postId = postId))
            if (post != null) {
                dao.upsertPost(post.copy(savesCount = post.savesCount + 1L, updatedAtMs = System.currentTimeMillis()))
            }
        }
    }

    suspend fun saveCrmNote(providerUid: String, clientUid: String, clientName: String, note: String, solvencyFlag: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = dao.getCrmClient(providerUid, clientUid)
        dao.upsertCrmClient(
            LocalCrmClientEntity(
                providerUid = providerUid,
                clientUid = clientUid,
                clientName = existing?.clientName ?: clientName.take(80),
                privateNotes = note.trim().take(1000),
                solvencyFlag = solvencyFlag,
                totalJobs = existing?.totalJobs ?: 0L,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now,
            )
        )
    }

    suspend fun submitAppeal(uid: String, profile: PublicProfile, reason: String): Result<Unit> = runCatching {
        require(profile.accountStatus == AccountStatus.BLOCKED_REPUTATION.name) {
            "Solo las cuentas bloqueadas por reputación pueden enviar apelación."
        }
        require(reason.trim().length in 20..1000) {
            "Describe tu apelación con al menos 20 caracteres."
        }
        val now = System.currentTimeMillis()
        dao.upsertAppeal(
            LocalAppealEntity(
                id = UUID.randomUUID().toString(),
                userId = uid,
                reason = reason.trim().take(1000),
                ratingAtAppeal = profile.ratingAvg,
                reviewsCountAtAppeal = profile.completedReviewsCount,
                status = "PENDING",
                createdAtMs = now,
            )
        )
        dao.getProfileByUid(uid)?.let {
            dao.upsertProfile(it.copy(accountStatus = AccountStatus.APPEAL_PENDING.name, updatedAtMs = now))
        }
        dao.insertAuditLog(
            LocalAuditLogEntity(
                id = UUID.randomUUID().toString(),
                actorId = uid,
                entityType = "appeals",
                entityId = uid,
                action = "APPEAL_SUBMITTED",
                details = reason.trim().take(200),
                createdAtMs = now,
            )
        )
    }

    // --- Jobs, Chat, Quotes, Agenda, FSM Closure & < 3.0 Reputation Lock ---

    suspend fun createJobRequest(
        uid: String,
        clientProfile: PublicProfile,
        providerProfile: PublicProfile,
        trade: String,
        title: String,
        problemDescription: String,
        rawLat: Double,
        rawLng: Double,
        requestPhotoBase64: String?,
        existingJobs: List<Job>,
    ): Result<String> = runCatching {
        check(clientProfile.accountStatus == AccountStatus.ACTIVE.name) {
            "Tu cuenta está bloqueada por reputación (< 3.0 estrellas)."
        }
        check(providerProfile.accountStatus == AccountStatus.ACTIVE.name) {
            "Este prestador no está disponible actualmente."
        }
        val pendingForClient = existingJobs.count {
            it.clientId == uid && it.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name && !it.clientClosureDone
        }
        check(pendingForClient == 0) {
            "Tienes $pendingForClient trabajo(s) pendiente(s) de cierre obligatorio."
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

        val now = System.currentTimeMillis()
        val jobId = UUID.randomUUID().toString()
        dao.upsertJob(
            LocalJobEntity(
                id = jobId,
                clientId = uid,
                providerId = providerProfile.userId,
                clientName = clientProfile.displayName.take(80),
                providerName = (providerProfile.businessName?.takeIf { it.isNotBlank() }
                    ?: providerProfile.displayName).take(80),
                trade = trade.take(50),
                title = title.trim().take(120),
                problemDescription = problemDescription.trim().take(1000),
                requestPhotoBase64 = requestPhotoBase64,
                approxLat = snapToPrivacyGrid(rawLat),
                approxLng = snapToPrivacyGrid(rawLng),
                status = JobStatus.SOLICITUD_CREADA.name,
                currency = "MXN",
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        dao.insertAuditLog(
            LocalAuditLogEntity(
                id = UUID.randomUUID().toString(),
                actorId = uid,
                entityType = "jobs",
                entityId = jobId,
                action = "JOB_REQUESTED",
                details = "trade=$trade provider=${providerProfile.userId}",
                createdAtMs = now,
            )
        )
        jobId
    }

    suspend fun sendChatMessage(
        uid: String,
        job: Job,
        senderName: String,
        body: String,
        messageType: String,
        imageBase64: String?,
    ): Result<Unit> = runCatching {
        require(body.isNotBlank() || !imageBase64.isNullOrBlank()) { "El mensaje no puede estar vacío." }
        dao.upsertMessage(
            LocalMessageEntity(
                id = UUID.randomUUID().toString(),
                jobId = job.id,
                senderId = uid,
                senderName = senderName.take(80),
                messageType = messageType,
                body = body.trim().take(1000),
                imageBase64 = imageBase64,
                createdAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun sendQuoteSheet(
        uid: String,
        job: Job,
        providerProfile: PublicProfile,
        businessName: String,
        logoBase64: String?,
        items: List<QuoteLineItemDraft>,
        estimatedDays: Int,
        validityDays: Int,
        terms: String,
        allJobs: List<Job>,
    ): Result<String> = runCatching {
        check(job.providerId == uid) { "Solo el prestador asignado puede emitir cotizaciones." }
        check(providerProfile.accountStatus == AccountStatus.ACTIVE.name) { "Cuenta bloqueada: no puedes cotizar." }
        val pendingForProvider = allJobs.count {
            it.providerId == uid && it.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name && !it.providerClosureDone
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

        val now = System.currentTimeMillis()
        val quoteId = UUID.randomUUID().toString()
        dao.upsertQuote(
            LocalQuoteEntity(
                id = quoteId,
                jobId = job.id,
                providerId = uid,
                clientId = job.clientId,
                businessName = businessName.trim().take(100),
                logoBase64 = logoBase64,
                lineItemsJson = encodeQuoteItems(cleanItems.map { it.toMap() }),
                materialsTotal = round(materialsTotal * 100) / 100.0,
                laborTotal = round(laborTotal * 100) / 100.0,
                extrasTotal = round(extrasTotal * 100) / 100.0,
                grandTotal = round(grandTotal * 100) / 100.0,
                currency = job.currency,
                estimatedDays = estimatedDays.coerceIn(1, 365).toLong(),
                validityDays = validityDays.coerceIn(1, 90).toLong(),
                terms = terms.trim().take(600).takeIf { it.isNotEmpty() },
                status = "SENT",
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        dao.upsertMessage(
            LocalMessageEntity(
                id = UUID.randomUUID().toString(),
                jobId = job.id,
                senderId = uid,
                senderName = businessName.trim().take(80),
                messageType = "QUOTE_CARD",
                body = "Cotización enviada por ${formatMoney(grandTotal, job.currency)}",
                quoteId = quoteId,
                createdAtMs = now,
            )
        )
        dao.getJobById(job.id)?.let { current ->
            if (current.status == JobStatus.SOLICITUD_CREADA.name) {
                dao.upsertJob(current.copy(status = JobStatus.COTIZADO.name, updatedAtMs = now))
            }
        }
        quoteId
    }

    suspend fun respondToQuote(
        uid: String,
        job: Job,
        quote: QuoteRecord,
        approve: Boolean,
        clientName: String,
        exactAddress: String?,
    ): Result<Unit> = runCatching {
        check(job.clientId == uid) { "Solo el cliente puede aprobar o rechazar la cotización." }
        val now = System.currentTimeMillis()
        dao.getQuoteById(quote.id)?.let {
            dao.upsertQuote(it.copy(status = if (approve) "APPROVED" else "REJECTED", updatedAtMs = now))
        }
        if (approve) {
            dao.getJobById(job.id)?.let {
                dao.upsertJob(
                    it.copy(
                        status = JobStatus.EN_PROGRESO.name,
                        agreedAmount = quote.grandTotal,
                        exactAddress = exactAddress?.trim()?.take(240)?.takeIf { a -> a.isNotEmpty() } ?: it.exactAddress,
                        updatedAtMs = now,
                    )
                )
            }
        }
        dao.upsertMessage(
            LocalMessageEntity(
                id = UUID.randomUUID().toString(),
                jobId = job.id,
                senderId = uid,
                senderName = clientName.take(80),
                messageType = "TEXT",
                body = if (approve) {
                    "Cotización aprobada (${formatMoney(quote.grandTotal, quote.currency)}). Ubicación exacta desbloqueada."
                } else {
                    "Cotización rechazada. Puedes ajustar el desglose y reenviar."
                },
                createdAtMs = now,
            )
        )
    }

    suspend fun proposeAppointment(
        uid: String,
        job: Job,
        senderName: String,
        type: AppointmentType,
        dateLabel: String,
        notes: String,
    ): Result<Unit> = runCatching {
        require(dateLabel.trim().length in 3..80) { "Indica fecha y hora de la cita." }
        val now = System.currentTimeMillis()
        val apptId = UUID.randomUUID().toString()
        dao.upsertAppointment(
            LocalAppointmentEntity(
                id = apptId,
                jobId = job.id,
                proposedBy = uid,
                appointmentType = type.name,
                dateLabel = dateLabel.trim().take(80),
                notes = notes.trim().take(400).takeIf { it.isNotEmpty() },
                status = "PROPOSED",
                createdAtMs = now,
                updatedAtMs = now,
            )
        )
        dao.upsertMessage(
            LocalMessageEntity(
                id = UUID.randomUUID().toString(),
                jobId = job.id,
                senderId = uid,
                senderName = senderName.take(80),
                messageType = "APPOINTMENT_CARD",
                body = "${type.label}: ${dateLabel.trim()}",
                appointmentId = apptId,
                createdAtMs = now,
            )
        )
    }

    suspend fun updateAppointmentStatus(appointmentId: String, newStatus: String): Result<Unit> = runCatching {
        dao.getAppointmentById(appointmentId)?.let {
            dao.upsertAppointment(it.copy(status = newStatus, updatedAtMs = System.currentTimeMillis()))
        }
    }

    suspend fun markJobFinished(uid: String, job: Job): Result<Unit> = runCatching {
        check(job.status == JobStatus.EN_PROGRESO.name) {
            "Solo un trabajo en progreso puede marcarse como concluido."
        }
        val now = System.currentTimeMillis()
        dao.getJobById(job.id)?.let {
            dao.upsertJob(it.copy(status = JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name, updatedAtMs = now))
        }
        dao.insertAuditLog(
            LocalAuditLogEntity(
                id = UUID.randomUUID().toString(),
                actorId = uid,
                entityType = "jobs",
                entityId = job.id,
                action = "MARKED_CONCLUIDO_PENDIENTE_CIERRE",
                details = "Operational closure locks activated",
                createdAtMs = now,
            )
        )
    }

    suspend fun submitJobClosure(
        uid: String,
        job: Job,
        myProfile: PublicProfile,
        rating: Int,
        comment: String,
        paymentDeclaration: PaymentDeclaration,
        paymentNotes: String,
        evidenceBase64: String?,
    ): Result<JobStatus> = runCatching {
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

        val now = System.currentTimeMillis()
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

        dao.insertReviewIfAbsent(
            LocalReviewEntity(
                id = "${job.id}_$uid",
                jobId = job.id,
                reviewerId = uid,
                revieweeId = revieweeId,
                reviewerName = myProfile.displayName.take(80),
                reviewerSide = reviewerSide,
                rating = rating.toLong(),
                comment = comment.trim().take(600).takeIf { it.isNotEmpty() },
                createdAtMs = now,
            )
        )

        dao.getJobById(job.id)?.let { current ->
            dao.upsertJob(
                current.copy(
                    status = nextStatus.name,
                    finalEvidenceBase64 = finalEvidence,
                    clientPaymentStatus = newClientPay,
                    providerPaymentStatus = newProviderPay,
                    clientPaymentNotes = if (isClient) paymentNotes.trim().take(500).takeIf { it.isNotEmpty() } else current.clientPaymentNotes,
                    providerPaymentNotes = if (isProvider) paymentNotes.trim().take(500).takeIf { it.isNotEmpty() } else current.providerPaymentNotes,
                    clientReviewed = newClientReviewed,
                    providerReviewed = newProviderReviewed,
                    clientClosureDone = newClientDone,
                    providerClosureDone = newProviderDone,
                    updatedAtMs = now,
                )
            )
        }

        if (nextStatus == JobStatus.EN_DISPUTA) {
            val existingDispute = dao.getDisputeById(job.id)
            dao.upsertDispute(
                LocalDisputeEntity(
                    id = job.id,
                    jobId = job.id,
                    clientId = job.clientId,
                    providerId = job.providerId,
                    clientDeclaration = newClientPay ?: "UNPAID",
                    providerDeclaration = newProviderPay ?: "UNPAID",
                    evidenceSummary = "Contradicción de pago detectada: Cliente=$newClientPay, Prestador=$newProviderPay.",
                    status = existingDispute?.status ?: "OPEN",
                    createdAtMs = existingDispute?.createdAtMs ?: now,
                    updatedAtMs = now,
                )
            )
        }

        // Recalculate peer reputation & enforce < 3.0 block after >= 3 reviews
        val targetReviews = dao.getReviewsFor(revieweeId)
        val count = targetReviews.size.toLong()
        val avg = if (count > 0) round(targetReviews.map { it.rating }.average() * 100.0) / 100.0 else 0.0
        dao.getProfileByUid(revieweeId)?.let { peer ->
            val shouldBlock = count >= 3L && avg < 3.0 && peer.accountStatus == AccountStatus.ACTIVE.name
            dao.upsertProfile(
                peer.copy(
                    ratingAvg = avg,
                    completedReviewsCount = count,
                    accountStatus = if (shouldBlock) AccountStatus.BLOCKED_REPUTATION.name else peer.accountStatus,
                    availability = if (shouldBlock) AvailabilityStatus.OFFLINE.name else peer.availability,
                    updatedAtMs = now,
                )
            )
            if (shouldBlock) {
                dao.insertAuditLog(
                    LocalAuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        actorId = uid,
                        entityType = "profiles",
                        entityId = revieweeId,
                        action = "AUTO_BLOCKED_REPUTATION",
                        details = "ratingAvg=$avg reviews=$count (<3.0 rule)",
                        createdAtMs = now,
                    )
                )
            }
        }

        if (isProvider) {
            val flag = when (nextStatus) {
                JobStatus.EN_DISPUTA -> "DISPUTED"
                JobStatus.PENDIENTE_PAGO -> "PENDING_PAYMENT"
                else -> "SOLVENT"
            }
            val existingCrm = dao.getCrmClient(uid, job.clientId)
            dao.upsertCrmClient(
                LocalCrmClientEntity(
                    providerUid = uid,
                    clientUid = job.clientId,
                    clientName = job.clientName.take(80),
                    privateNotes = existingCrm?.privateNotes.orEmpty(),
                    solvencyFlag = flag,
                    totalJobs = (existingCrm?.totalJobs ?: 0L) + 1L,
                    createdAtMs = existingCrm?.createdAtMs ?: now,
                    updatedAtMs = now,
                )
            )
        }

        nextStatus
    }
}

// --- Mappers ---

private fun LocalProfileEntity.toDomain() = PublicProfile(
    id = userId,
    userId = userId,
    displayName = displayName,
    businessName = businessName,
    activeRole = activeRole,
    accountStatus = accountStatus,
    trades = decodeStringList(tradesJson),
    zoneLabel = zoneLabel,
    bio = bio,
    logoBase64 = logoBase64,
    availability = availability,
    coverageRadiusKm = coverageRadiusKm,
    approxLat = approxLat,
    approxLng = approxLng,
    ratingAvg = ratingAvg,
    completedReviewsCount = completedReviewsCount,
    pendingClosureCount = pendingClosureCount,
    pendingPaymentCount = pendingPaymentCount,
    visibility = "PUBLIC",
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalAccountEntity.toPrivateDomain() = PrivateAccount(
    id = uid,
    userId = uid,
    email = email.ifBlank { usernameDisplay },
    birthDate = birthDate,
    phone = phone,
    exactAddress = exactAddress,
    taxId = taxId,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalPostEntity.toDomain() = FeedPost(
    id = id,
    authorId = authorId,
    authorName = authorName,
    authorZone = authorZone,
    authorRating = authorRating,
    authorReviewsCount = authorReviewsCount,
    postType = postType,
    title = title,
    description = description,
    trade = trade,
    referencePrice = referencePrice,
    currency = currency,
    showcaseKey = showcaseKey,
    imageBase64 = imageBase64,
    visibility = "PUBLIC",
    savesCount = savesCount,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalCrmClientEntity.toDomain() = CrmClient(
    id = clientUid,
    clientUid = clientUid,
    clientName = clientName,
    privateNotes = privateNotes,
    solvencyFlag = solvencyFlag,
    totalJobs = totalJobs,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalJobEntity.toDomain() = Job(
    id = id,
    clientId = clientId,
    providerId = providerId,
    clientName = clientName,
    providerName = providerName,
    memberUids = listOf(clientId, providerId),
    trade = trade,
    title = title,
    problemDescription = problemDescription,
    requestPhotoBase64 = requestPhotoBase64,
    finalEvidenceBase64 = finalEvidenceBase64,
    approxLat = approxLat,
    approxLng = approxLng,
    exactAddress = exactAddress,
    status = status,
    agreedAmount = agreedAmount,
    currency = currency,
    clientPaymentStatus = clientPaymentStatus,
    providerPaymentStatus = providerPaymentStatus,
    clientPaymentNotes = clientPaymentNotes,
    providerPaymentNotes = providerPaymentNotes,
    clientReviewed = clientReviewed,
    providerReviewed = providerReviewed,
    clientClosureDone = clientClosureDone,
    providerClosureDone = providerClosureDone,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalMessageEntity.toDomain() = ChatMessage(
    id = id,
    jobId = jobId,
    senderId = senderId,
    senderName = senderName,
    memberUids = emptyList(),
    messageType = messageType,
    body = body,
    imageBase64 = imageBase64,
    quoteId = quoteId,
    appointmentId = appointmentId,
    createdAt = createdAtMs.toTs(),
)

private fun LocalQuoteEntity.toDomain() = QuoteRecord(
    id = id,
    jobId = jobId,
    providerId = providerId,
    clientId = clientId,
    memberUids = listOf(clientId, providerId),
    businessName = businessName,
    logoBase64 = logoBase64,
    lineItems = decodeQuoteItems(lineItemsJson),
    materialsTotal = materialsTotal,
    laborTotal = laborTotal,
    extrasTotal = extrasTotal,
    grandTotal = grandTotal,
    currency = currency,
    estimatedDays = estimatedDays,
    validityDays = validityDays,
    terms = terms,
    status = status,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalAppointmentEntity.toDomain() = Appointment(
    id = id,
    jobId = jobId,
    proposedBy = proposedBy,
    memberUids = emptyList(),
    appointmentType = appointmentType,
    dateLabel = dateLabel,
    notes = notes,
    status = status,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)

private fun LocalReviewEntity.toDomain() = Review(
    id = id,
    jobId = jobId,
    reviewerId = reviewerId,
    revieweeId = revieweeId,
    reviewerName = reviewerName,
    reviewerSide = reviewerSide,
    rating = rating,
    comment = comment,
    visibility = "PUBLIC",
    createdAt = createdAtMs.toTs(),
)

private fun LocalDisputeEntity.toDomain() = Dispute(
    id = id,
    jobId = jobId,
    clientId = clientId,
    providerId = providerId,
    memberUids = listOf(clientId, providerId),
    clientDeclaration = clientDeclaration,
    providerDeclaration = providerDeclaration,
    evidenceSummary = evidenceSummary,
    status = status,
    createdAt = createdAtMs.toTs(),
    updatedAt = updatedAtMs.toTs(),
)
