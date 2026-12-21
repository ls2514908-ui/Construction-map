package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProfileAndFeedRepository(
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

    suspend fun ensureUserInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            try {
                user.getIdToken(false).await()
            } catch (_: Exception) {
                // Continue with existing auth session if cached token fetch fails
            }
            val publicRef = db.collection("public_profiles").document(uid)
            val snap = publicRef.get().await()
            if (!snap.exists()) {
                val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "Usuario ObraLink").take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "activeRole" to UserRole.CLIENT.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "trades" to emptyList<String>(),
                    "availability" to AvailabilityStatus.OFFLINE.name,
                    "coverageRadiusKm" to 12.0,
                    "approxLat" to 19.43,
                    "approxLng" to -99.13,
                    "ratingAvg" to 0.0,
                    "completedReviewsCount" to 0L,
                    "pendingClosureCount" to 0L,
                    "pendingPaymentCount" to 0L,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                publicRef.set(payload).await()
            }

            val privateRef = db.collection("users").document(uid).collection("private").document("account")
            val privSnap = privateRef.get().await()
            if (!privSnap.exists()) {
                val email = (user.email?.takeIf { it.isNotBlank() } ?: "$uid@obralink.local").take(160)
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<PublicProfile?> =
        db.collection("public_profiles").document(uid)
            .snapshots()
            .map { it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "public_profiles/$uid")
                throw error
            }

    fun observePrivateAccount(uid: String): Flow<PrivateAccount?> =
        db.collection("users").document(uid).collection("private").document("account")
            .snapshots()
            .map { it.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                handleStreamError(error, OperationType.GET, "users/$uid/private/account")
                throw error
            }

    fun observePublicProfiles(): Flow<List<PublicProfile>> =
        db.collection("public_profiles")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snap ->
                snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "public_profiles")
                throw error
            }

    fun observeFeedPosts(): Flow<List<FeedPost>> =
        db.collection("posts")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snap ->
                snap.toObjects(FeedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "posts")
                throw error
            }

    fun observeFavoriteIds(uid: String): Flow<Set<String>> =
        db.collection("users").document(uid).collection("favorites")
            .snapshots()
            .map { snap -> snap.documents.map { it.id }.toSet() }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$uid/favorites")
                throw error
            }

    fun observeReviewsFor(targetUid: String): Flow<List<Review>> =
        db.collection("reviews")
            .whereEqualTo("visibility", "PUBLIC")
            .whereEqualTo("revieweeId", targetUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Review::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "reviews")
                throw error
            }

    fun observeCrmClients(providerUid: String): Flow<List<CrmClient>> =
        db.collection("users").document(providerUid).collection("crm_clients")
            .snapshots()
            .map { snap ->
                snap.toObjects(CrmClient::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, "users/$providerUid/crm_clients")
                throw error
            }

    suspend fun updatePublicProfile(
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
        logoBase64: String? = null,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada"))
        return try {
            val cleanName = displayName.trim().take(80).ifBlank { "Usuario ObraLink" }
            val ref = db.collection("public_profiles").document(uid)
            val snap = ref.get().await()
            val updates = mutableMapOf<String, Any?>(
                "displayName" to cleanName,
                "businessName" to businessName?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "activeRole" to activeRole.name,
                "trades" to trades.take(10),
                "zoneLabel" to zoneLabel?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "bio" to bio?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "availability" to availability.name,
                "coverageRadiusKm" to coverageRadiusKm.coerceIn(1.0, 150.0),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (rawLat != null && rawLng != null) {
                updates["approxLat"] = snapToPrivacyGrid(rawLat)
                updates["approxLng"] = snapToPrivacyGrid(rawLng)
            }
            if (!logoBase64.isNullOrBlank()) {
                updates["logoBase64"] = logoBase64
            }
            if (!snap.exists()) {
                updates["userId"] = uid
                updates["accountStatus"] = AccountStatus.ACTIVE.name
                updates["visibility"] = "PUBLIC"
                updates["ratingAvg"] = 0.0
                updates["completedReviewsCount"] = 0L
                updates["pendingClosureCount"] = 0L
                updates["pendingPaymentCount"] = 0L
                updates.putIfAbsent("approxLat", 19.43)
                updates.putIfAbsent("approxLng", -99.13)
                updates["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                ref.set(updates.filterValues { it != null } as Map<String, Any>).await()
            } else {
                @Suppress("UNCHECKED_CAST")
                ref.update(updates.filterValues { it != null } as Map<String, Any>).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivateAccount(
        email: String,
        birthDate: String?,
        phone: String?,
        exactAddress: String?,
        taxId: String?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada"))
        return try {
            val ref = db.collection("users").document(uid).collection("private").document("account")
            val snap = ref.get().await()
            val safeEmail = email.trim().take(160).takeIf { it.length >= 3 } ?: "$uid@obralink.local"
            val updates = mutableMapOf<String, Any?>(
                "email" to safeEmail,
                "birthDate" to birthDate?.trim()?.take(20)?.takeIf { it.isNotEmpty() },
                "phone" to phone?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                "exactAddress" to exactAddress?.trim()?.take(240)?.takeIf { it.isNotEmpty() },
                "taxId" to taxId?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!snap.exists()) {
                updates["userId"] = uid
                updates["createdAt"] = FieldValue.serverTimestamp()
                @Suppress("UNCHECKED_CAST")
                ref.set(updates.filterValues { it != null } as Map<String, Any>).await()
            } else {
                @Suppress("UNCHECKED_CAST")
                ref.update(updates.filterValues { it != null } as Map<String, Any>).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/private/account")
            Result.failure(e)
        }
    }

    suspend fun setAvailability(status: AvailabilityStatus, profile: PublicProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada"))
        return try {
            if (status == AvailabilityStatus.ONLINE && profile.accountStatus != AccountStatus.ACTIVE.name) {
                return Result.failure(IllegalStateException("Cuenta bloqueada: no puedes aparecer en línea."))
            }
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "availability" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun createPost(
        author: PublicProfile,
        postType: String,
        title: String,
        description: String,
        trade: String,
        referencePrice: Double?,
        showcaseKey: String,
        imageBase64: String?,
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            check(author.accountStatus == AccountStatus.ACTIVE.name) {
                "Tu cuenta no está activa para publicar."
            }
            require(title.trim().length in 3..120) { "El título debe tener entre 3 y 120 caracteres." }
            val docRef = db.collection("posts").document()
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to (author.businessName?.takeIf { it.isNotBlank() } ?: author.displayName).take(80),
                "authorZone" to author.zoneLabel?.take(100),
                "authorRating" to author.ratingAvg,
                "authorReviewsCount" to author.completedReviewsCount,
                "postType" to if (postType == "PORTFOLIO") "PORTFOLIO" else "SERVICE_PACKAGE",
                "title" to title.trim().take(120),
                "description" to description.trim().take(1000).takeIf { it.isNotEmpty() },
                "trade" to trade.take(50),
                "referencePrice" to referencePrice?.coerceAtLeast(0.0),
                "currency" to "MXN",
                "showcaseKey" to showcaseKey,
                "imageBase64" to imageBase64,
                "visibility" to "PUBLIC",
                "savesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts")
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(postId: String, currentlySaved: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada"))
        return try {
            val favRef = db.collection("users").document(uid).collection("favorites").document(postId)
            val postRef = db.collection("posts").document(postId)
            db.runTransaction { tx ->
                if (currentlySaved) {
                    tx.delete(favRef)
                    tx.update(postRef, mapOf("savesCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    tx.set(favRef, mapOf("postId" to postId, "savedAt" to FieldValue.serverTimestamp()))
                    tx.update(postRef, mapOf("savesCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/favorites/$postId")
            Result.failure(e)
        }
    }

    suspend fun saveCrmClientNote(clientUid: String, clientName: String, note: String, solvencyFlag: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada"))
        return try {
            val ref = db.collection("users").document(uid).collection("crm_clients").document(clientUid)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "privateNotes" to note.trim().take(1000),
                        "solvencyFlag" to solvencyFlag,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "clientUid" to clientUid,
                        "clientName" to clientName.take(80),
                        "privateNotes" to note.trim().take(1000),
                        "solvencyFlag" to solvencyFlag,
                        "totalJobs" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/crm_clients/$clientUid")
            Result.failure(e)
        }
    }

    suspend fun submitAppeal(profile: PublicProfile, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sesión no iniciada"))
        return try {
            require(profile.accountStatus == AccountStatus.BLOCKED_REPUTATION.name) {
                "Solo las cuentas bloqueadas por reputación pueden enviar apelación."
            }
            require(reason.trim().length in 20..1000) {
                "Describe tu apelación con al menos 20 caracteres."
            }
            val appealRef = db.collection("appeals").document()
            val profileRef = db.collection("public_profiles").document(uid)
            val logRef = db.collection("audit_logs").document()
            db.runBatch { batch ->
                batch.set(
                    appealRef,
                    mapOf(
                        "userId" to uid,
                        "reason" to reason.trim().take(1000),
                        "ratingAtAppeal" to profile.ratingAvg,
                        "reviewsCountAtAppeal" to profile.completedReviewsCount,
                        "status" to "PENDING",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.update(
                    profileRef,
                    mapOf(
                        "accountStatus" to AccountStatus.APPEAL_PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    logRef,
                    mapOf(
                        "actorId" to uid,
                        "entityType" to "appeals",
                        "entityId" to appealRef.id,
                        "action" to "APPEAL_SUBMITTED",
                        "details" to "rating=${profile.ratingAvg} reviews=${profile.completedReviewsCount}",
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "appeals")
            Result.failure(e)
        }
    }
}
