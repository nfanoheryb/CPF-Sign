package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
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

@Database(
    entities = [AuditEntity::class, SavedKeyEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun auditDao(): AuditDao
    abstract fun savedKeyDao(): SavedKeyDao
}
