package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ObraLinkDao {
    // Accounts
    @Query("SELECT * FROM local_accounts WHERE usernameLower = :usernameLower LIMIT 1")
    suspend fun findAccountByUsername(usernameLower: String): LocalAccountEntity?

    @Query("SELECT * FROM local_accounts WHERE uid = :uid LIMIT 1")
    suspend fun getAccountByUid(uid: String): LocalAccountEntity?

    @Query("SELECT * FROM local_accounts WHERE uid = :uid LIMIT 1")
    fun observeAccount(uid: String): Flow<LocalAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: LocalAccountEntity)

    // Profiles
    @Query("SELECT * FROM local_profiles WHERE userId = :uid LIMIT 1")
    suspend fun getProfileByUid(uid: String): LocalProfileEntity?

    @Query("SELECT * FROM local_profiles WHERE userId = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<LocalProfileEntity?>

    @Query("SELECT * FROM local_profiles")
    fun observeAllProfiles(): Flow<List<LocalProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: LocalProfileEntity)

    // Posts & favorites
    @Query("SELECT * FROM local_posts ORDER BY createdAtMs DESC")
    fun observeAllPosts(): Flow<List<LocalPostEntity>>

    @Query("SELECT * FROM local_posts WHERE id = :postId LIMIT 1")
    suspend fun getPostById(postId: String): LocalPostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPost(post: LocalPostEntity)

    @Query("SELECT postId FROM local_favorites WHERE ownerUid = :uid")
    fun observeFavoriteIds(uid: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(fav: LocalFavoriteEntity)

    @Query("DELETE FROM local_favorites WHERE ownerUid = :uid AND postId = :postId")
    suspend fun removeFavorite(uid: String, postId: String)

    // CRM
    @Query("SELECT * FROM local_crm_clients WHERE providerUid = :providerUid ORDER BY updatedAtMs DESC")
    fun observeCrmClients(providerUid: String): Flow<List<LocalCrmClientEntity>>

    @Query("SELECT * FROM local_crm_clients WHERE providerUid = :providerUid AND clientUid = :clientUid LIMIT 1")
    suspend fun getCrmClient(providerUid: String, clientUid: String): LocalCrmClientEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrmClient(client: LocalCrmClientEntity)

    // Jobs
    @Query("SELECT * FROM local_jobs WHERE clientId = :uid OR providerId = :uid ORDER BY updatedAtMs DESC")
    fun observeJobsForUser(uid: String): Flow<List<LocalJobEntity>>

    @Query("SELECT * FROM local_jobs WHERE id = :jobId LIMIT 1")
    suspend fun getJobById(jobId: String): LocalJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertJob(job: LocalJobEntity)

    // Messages
    @Query("SELECT * FROM local_messages WHERE jobId = :jobId ORDER BY createdAtMs ASC")
    fun observeMessages(jobId: String): Flow<List<LocalMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: LocalMessageEntity)

    // Quotes
    @Query("SELECT * FROM local_quotes WHERE jobId = :jobId ORDER BY createdAtMs DESC")
    fun observeQuotes(jobId: String): Flow<List<LocalQuoteEntity>>

    @Query("SELECT * FROM local_quotes WHERE id = :quoteId LIMIT 1")
    suspend fun getQuoteById(quoteId: String): LocalQuoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuote(quote: LocalQuoteEntity)

    // Appointments
    @Query("SELECT * FROM local_appointments WHERE jobId = :jobId ORDER BY createdAtMs DESC")
    fun observeAppointments(jobId: String): Flow<List<LocalAppointmentEntity>>

    @Query("SELECT * FROM local_appointments WHERE id = :appointmentId LIMIT 1")
    suspend fun getAppointmentById(appointmentId: String): LocalAppointmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppointment(appointment: LocalAppointmentEntity)

    // Reviews
    @Query("SELECT * FROM local_reviews WHERE revieweeId = :targetUid ORDER BY createdAtMs DESC")
    fun observeReviewsFor(targetUid: String): Flow<List<LocalReviewEntity>>

    @Query("SELECT * FROM local_reviews WHERE revieweeId = :targetUid")
    suspend fun getReviewsFor(targetUid: String): List<LocalReviewEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReviewIfAbsent(review: LocalReviewEntity)

    // Disputes
    @Query("SELECT * FROM local_disputes WHERE clientId = :uid OR providerId = :uid ORDER BY updatedAtMs DESC")
    fun observeDisputesForUser(uid: String): Flow<List<LocalDisputeEntity>>

    @Query("SELECT * FROM local_disputes WHERE id = :disputeId LIMIT 1")
    suspend fun getDisputeById(disputeId: String): LocalDisputeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDispute(dispute: LocalDisputeEntity)

    // Appeals & Audit
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppeal(appeal: LocalAppealEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: LocalAuditLogEntity)
}

@Database(
    entities = [
        LocalAccountEntity::class,
        LocalProfileEntity::class,
        LocalPostEntity::class,
        LocalFavoriteEntity::class,
        LocalCrmClientEntity::class,
        LocalJobEntity::class,
        LocalMessageEntity::class,
        LocalQuoteEntity::class,
        LocalAppointmentEntity::class,
        LocalReviewEntity::class,
        LocalDisputeEntity::class,
        LocalAppealEntity::class,
        LocalAuditLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ObraLinkDatabase : RoomDatabase() {
    abstract fun obraLinkDao(): ObraLinkDao

    companion object {
        @Volatile
        private var INSTANCE: ObraLinkDatabase? = null

        fun getInstance(context: Context): ObraLinkDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ObraLinkDatabase::class.java,
                    "obralink_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}
