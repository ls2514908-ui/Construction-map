package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.QuoteLineItemDraft
import com.example.data.QuoteRecord
import com.example.data.Review
import com.example.data.UiState
import com.example.data.UserRole
import com.example.data.local.LocalDataRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ObraLinkViewModel(
    private val repo: LocalDataRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _userLat = MutableStateFlow(19.4326)
    val userLat: StateFlow<Double> = _userLat.asStateFlow()

    private val _userLng = MutableStateFlow(-99.1332)
    val userLng: StateFlow<Double> = _userLng.asStateFlow()

    private val _hasRealGps = MutableStateFlow(false)
    val hasRealGps: StateFlow<Boolean> = _hasRealGps.asStateFlow()

    private val _profileInitError = MutableStateFlow<String?>(null)
    val profileInitError: StateFlow<String?> = _profileInitError.asStateFlow()

    fun retryProfileInitialization() {
        _profileInitError.value = null
    }

    private fun <T> safeStateFlow(
        flow: Flow<T>,
        fallbackMessage: String,
    ): StateFlow<UiState<T>> = flow
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(UiState.Error(error.message ?: fallbackMessage))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val myProfile: StateFlow<UiState<PublicProfile?>> =
        safeStateFlow(repo.observeMyProfile(currentUserId), "Error cargando perfil")

    val myPrivateAccount: StateFlow<UiState<PrivateAccount?>> =
        safeStateFlow(repo.observePrivateAccount(currentUserId), "Error cargando cuenta local")

    val publicProfiles: StateFlow<UiState<List<PublicProfile>>> =
        safeStateFlow(repo.observePublicProfiles(), "Error cargando prestadores")

    val feedPosts: StateFlow<UiState<List<FeedPost>>> =
        safeStateFlow(repo.observeFeedPosts(), "Error cargando feed")

    val favoriteIds: StateFlow<UiState<Set<String>>> =
        safeStateFlow(repo.observeFavoriteIds(currentUserId), "Error cargando favoritos")

    val myJobs: StateFlow<UiState<List<Job>>> =
        safeStateFlow(repo.observeMyJobs(currentUserId), "Error cargando trabajos")

    val myDisputes: StateFlow<UiState<List<Dispute>>> =
        safeStateFlow(repo.observeMyDisputes(currentUserId), "Error cargando disputas")

    val crmClients: StateFlow<UiState<List<CrmClient>>> =
        safeStateFlow(repo.observeCrmClients(currentUserId), "Error cargando cartera CRM")

    val myReviews: StateFlow<UiState<List<Review>>> =
        safeStateFlow(repo.observeReviewsFor(currentUserId), "Error cargando reseñas")

    fun observeJobMessages(jobId: String): StateFlow<UiState<List<ChatMessage>>> =
        safeStateFlow(repo.observeMessages(jobId), "Error cargando mensajes")

    fun observeJobQuotes(jobId: String): StateFlow<UiState<List<QuoteRecord>>> =
        safeStateFlow(repo.observeQuotes(jobId), "Error cargando cotizaciones")

    fun observeJobAppointments(jobId: String): StateFlow<UiState<List<Appointment>>> =
        safeStateFlow(repo.observeAppointments(jobId), "Error cargando agenda")

    fun clearFeedback() {
        _feedback.value = null
    }

    fun updateDeviceLocation(lat: Double, lng: Double) {
        _userLat.value = lat
        _userLng.value = lng
        _hasRealGps.value = true
    }

    fun signOut() {
        repo.signOutLocal()
    }

    fun saveProfile(
        displayName: String,
        businessName: String?,
        activeRole: UserRole,
        trades: List<String>,
        zoneLabel: String?,
        bio: String?,
        availability: AvailabilityStatus,
        coverageRadiusKm: Double,
        email: String?,
        birthDate: String?,
        phone: String?,
        exactAddress: String?,
        taxId: String?,
        logoBase64: String? = null,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.updateProfile(
                uid = currentUserId,
                displayName = displayName,
                businessName = businessName,
                activeRole = activeRole,
                trades = trades,
                zoneLabel = zoneLabel,
                bio = bio,
                availability = availability,
                coverageRadiusKm = coverageRadiusKm,
                rawLat = if (_hasRealGps.value) _userLat.value else null,
                rawLng = if (_hasRealGps.value) _userLng.value else null,
                logoBase64 = logoBase64,
                email = email,
                birthDate = birthDate,
                phone = phone,
                exactAddress = exactAddress,
                taxId = taxId,
            )
            _isBusy.value = false
            res.onSuccess {
                _profileInitError.value = null
                _feedback.value = "Perfil guardado en este dispositivo."
            }.onFailure {
                _feedback.value = it.message ?: "Error al guardar perfil."
            }
        }
    }

    fun toggleAvailability(status: AvailabilityStatus, profile: PublicProfile) {
        viewModelScope.launch {
            repo.setAvailability(currentUserId, status)
                .onSuccess { _feedback.value = "Disponibilidad: ${status.label}" }
                .onFailure { _feedback.value = it.message ?: "No se pudo cambiar disponibilidad." }
        }
    }

    fun publishPost(
        author: PublicProfile,
        postType: String,
        title: String,
        description: String,
        trade: String,
        referencePrice: Double?,
        showcaseKey: String,
        imageBase64: String?,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.createPost(currentUserId, author, postType, title, description, trade, referencePrice, showcaseKey, imageBase64)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = "Publicación compartida en el feed."
                onSuccess()
            }.onFailure {
                _feedback.value = it.message ?: "Error al publicar."
            }
        }
    }

    fun toggleFavorite(postId: String, currentlySaved: Boolean) {
        viewModelScope.launch {
            repo.toggleFavorite(currentUserId, postId, currentlySaved)
                .onFailure { _feedback.value = it.message ?: "Error al actualizar favorito." }
        }
    }

    fun saveCrmNote(clientUid: String, clientName: String, note: String, solvencyFlag: String) {
        viewModelScope.launch {
            repo.saveCrmNote(currentUserId, clientUid, clientName, note, solvencyFlag)
                .onSuccess { _feedback.value = "Nota privada guardada en CRM." }
                .onFailure { _feedback.value = it.message ?: "Error al guardar nota." }
        }
    }

    fun createJobRequest(
        clientProfile: PublicProfile,
        providerProfile: PublicProfile,
        trade: String,
        title: String,
        description: String,
        photoBase64: String?,
        existingJobs: List<Job>,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.createJobRequest(
                uid = currentUserId,
                clientProfile = clientProfile,
                providerProfile = providerProfile,
                trade = trade,
                title = title,
                problemDescription = description,
                rawLat = _userLat.value,
                rawLng = _userLng.value,
                requestPhotoBase64 = photoBase64,
                existingJobs = existingJobs,
            )
            _isBusy.value = false
            res.onSuccess { jobId ->
                _feedback.value = "Solicitud enviada. Chat abierto."
                onCreated(jobId)
            }.onFailure {
                _feedback.value = it.message ?: "No se pudo crear la solicitud."
            }
        }
    }

    fun sendChatMessage(job: Job, senderName: String, body: String, imageBase64: String? = null) {
        viewModelScope.launch {
            repo.sendChatMessage(currentUserId, job, senderName, body, if (imageBase64 != null) "IMAGE" else "TEXT", imageBase64)
                .onFailure { _feedback.value = it.message ?: "No se pudo enviar el mensaje." }
        }
    }

    fun sendQuoteSheet(
        job: Job,
        providerProfile: PublicProfile,
        businessName: String,
        logoBase64: String?,
        items: List<QuoteLineItemDraft>,
        estimatedDays: Int,
        validityDays: Int,
        terms: String,
        allJobs: List<Job>,
        onSent: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.sendQuoteSheet(
                currentUserId, job, providerProfile, businessName, logoBase64,
                items, estimatedDays, validityDays, terms, allJobs
            )
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = "Cotización enviada al chat."
                onSent()
            }.onFailure {
                _feedback.value = it.message ?: "No se pudo enviar la cotización."
            }
        }
    }

    fun respondToQuote(
        job: Job,
        quote: QuoteRecord,
        approve: Boolean,
        clientName: String,
        exactAddress: String?,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.respondToQuote(currentUserId, job, quote, approve, clientName, exactAddress)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = if (approve) {
                    "Cotización aprobada. Trabajo en progreso."
                } else {
                    "Cotización rechazada."
                }
            }.onFailure {
                _feedback.value = it.message ?: "No se pudo responder la cotización."
            }
        }
    }

    fun proposeAppointment(job: Job, senderName: String, type: AppointmentType, dateLabel: String, notes: String) {
        viewModelScope.launch {
            repo.proposeAppointment(currentUserId, job, senderName, type, dateLabel, notes)
                .onSuccess { _feedback.value = "Cita propuesta en la agenda." }
                .onFailure { _feedback.value = it.message ?: "Error al agendar." }
        }
    }

    fun updateAppointmentStatus(jobId: String, appointmentId: String, status: String) {
        viewModelScope.launch {
            repo.updateAppointmentStatus(appointmentId, status)
                .onSuccess { _feedback.value = "Agenda actualizada." }
                .onFailure { _feedback.value = it.message ?: "No se pudo actualizar cita." }
        }
    }

    fun markJobFinished(job: Job) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.markJobFinished(currentUserId, job)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = "Trabajo marcado como concluido. Cierre obligatorio activado."
            }.onFailure {
                _feedback.value = it.message ?: "Error al finalizar trabajo."
            }
        }
    }

    fun submitJobClosure(
        job: Job,
        myProfile: PublicProfile,
        rating: Int,
        comment: String,
        declaration: PaymentDeclaration,
        paymentNotes: String,
        evidenceBase64: String?,
        onDone: (JobStatus) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitJobClosure(
                currentUserId, job, myProfile, rating, comment, declaration, paymentNotes, evidenceBase64
            )
            _isBusy.value = false
            res.onSuccess { status ->
                _feedback.value = when (status) {
                    JobStatus.CERRADO_PAGADO -> "Trabajo cerrado y pagado. Ambos desbloqueados."
                    JobStatus.EN_DISPUTA -> "Contradicción detectada: expediente EN_DISPUTA abierto."
                    JobStatus.PENDIENTE_PAGO -> "Registrado como pago pendiente en el historial."
                    else -> "Tu cierre fue registrado. Falta la confirmación de la otra parte."
                }
                onDone(status)
            }.onFailure {
                _feedback.value = it.message ?: "No se pudo registrar el cierre."
            }
        }
    }

    fun submitAppeal(profile: PublicProfile, reason: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitAppeal(currentUserId, profile, reason)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = "Apelación registrada en este dispositivo."
                onDone()
            }.onFailure {
                _feedback.value = it.message ?: "Error al enviar apelación."
            }
        }
    }
}

fun hasPendingClosureFor(userId: String, jobs: List<Job>): Job? =
    jobs.firstOrNull {
        it.status == JobStatus.CONCLUIDO_PENDIENTE_CIERRE.name &&
            ((it.clientId == userId && !it.clientClosureDone) ||
                (it.providerId == userId && !it.providerClosureDone))
    }

fun isAccountBlocked(profile: PublicProfile?): Boolean =
    profile?.accountStatus == AccountStatus.BLOCKED_REPUTATION.name ||
        profile?.accountStatus == AccountStatus.APPEAL_PENDING.name
