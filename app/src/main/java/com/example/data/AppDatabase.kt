package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "audit_logs")
data class AuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val status: String,
    val isSuccess: Boolean,
    val algorithm: String,
    val keyId: String,
    val payloadPreview: String,
    val signaturePreview: String,
    val sha256Hex: String,
    val details: String,
    val timestampMillis: Long,
)

@Entity(tableName = "saved_keys")
data class SavedKeyEntity(
    @PrimaryKey val id: String,
    val label: String,
    val keyValue: String,
    val algorithm: String,
    val origin: String,
    val fingerprint: String,
    val encryptedSeed: String?,
    val keystoreAlias: String?,
    val createdAtMillis: Long,
)

@Entity(tableName = "issued_licenses")
data class IssuedLicenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val email: String,
    val token: String,
    val issuedAtEpochSec: Long,
    val expiresAtEpochSec: Long,
    val durationDays: Int,
    val isLifetime: Boolean,
    val isRevoked: Boolean,
    val keyLabel: String,
    val note: String,
)

data class IssuedLicense(
    val id: Long,
    val accountId: String,
    val email: String,
    val token: String,
    val issuedAtEpochSec: Long,
    val expiresAtEpochSec: Long,
    val durationDays: Int,
    val isLifetime: Boolean,
    val isRevoked: Boolean,
    val keyLabel: String,
    val note: String,
) {
    fun isExpiredAt(nowEpochSec: Long): Boolean =
        !isLifetime && expiresAtEpochSec > 0L && nowEpochSec > expiresAtEpochSec

    fun isActiveAt(nowEpochSec: Long): Boolean =
        !isRevoked && !isExpiredAt(nowEpochSec)

    fun daysRemainingAt(nowEpochSec: Long): Long = when {
        isLifetime || expiresAtEpochSec == 0L -> -1L
        expiresAtEpochSec >= nowEpochSec -> (expiresAtEpochSec - nowEpochSec + 86399L) / 86400L
        else -> (expiresAtEpochSec - nowEpochSec) / 86400L
    }
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC LIMIT 200")
    fun observeAll(): Flow<List<AuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AuditEntity): Long

    @Query("DELETE FROM audit_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()
}

@Dao
interface SavedKeyDao {
    @Query("SELECT * FROM saved_keys ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<SavedKeyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedKeyEntity)

    @Query("DELETE FROM saved_keys WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface IssuedLicenseDao {
    @Query("SELECT * FROM issued_licenses ORDER BY issuedAtEpochSec DESC, id DESC")
    fun observeAll(): Flow<List<IssuedLicenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: IssuedLicenseEntity): Long

    @Query("UPDATE issued_licenses SET isRevoked = :revoked WHERE id = :id")
    suspend fun setRevoked(id: Long, revoked: Boolean)

    @Query("DELETE FROM issued_licenses WHERE id = :id")
    suspend fun deleteById(id: Long)
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS issued_licenses (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                accountId TEXT NOT NULL,
                email TEXT NOT NULL,
                token TEXT NOT NULL,
                issuedAtEpochSec INTEGER NOT NULL,
                expiresAtEpochSec INTEGER NOT NULL,
                durationDays INTEGER NOT NULL,
                isLifetime INTEGER NOT NULL,
                isRevoked INTEGER NOT NULL,
                keyLabel TEXT NOT NULL,
                note TEXT NOT NULL
            )
            """.trimIndent()
        )
    }
}

@Database(
    entities = [AuditEntity::class, SavedKeyEntity::class, IssuedLicenseEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun auditDao(): AuditDao
    abstract fun savedKeyDao(): SavedKeyDao
    abstract fun issuedLicenseDao(): IssuedLicenseDao
}
