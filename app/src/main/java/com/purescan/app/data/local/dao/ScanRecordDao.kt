package com.purescan.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.purescan.app.data.local.entity.ScanRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanRecordDao {

    @Query("SELECT * FROM scan_records WHERE owner_id = :ownerId ORDER BY scanned_at DESC")
    fun observeAllByOwner(ownerId: Long): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records WHERE owner_id = :ownerId ORDER BY scanned_at DESC LIMIT :limit")
    fun observeRecentByOwner(ownerId: Long, limit: Int = 8): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records WHERE owner_id = :ownerId AND scanned_at >= :sinceMillis ORDER BY scanned_at ASC")
    fun observeSinceByOwner(ownerId: Long, sinceMillis: Long): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<ScanRecordEntity?>

    @Query("SELECT * FROM scan_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScanRecordEntity?

    @Query("SELECT * FROM scan_records WHERE owner_id = :ownerId ORDER BY scanned_at DESC")
    suspend fun getAllSnapshotByOwner(ownerId: Long): List<ScanRecordEntity>

    @Query(
        """
        SELECT * FROM scan_records
        WHERE owner_id = :ownerId AND barcode = :barcode AND scanned_at >= :sinceMillis
        ORDER BY scanned_at DESC LIMIT 1
        """
    )
    suspend fun findRecentByBarcode(ownerId: Long, barcode: String, sinceMillis: Long): ScanRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ScanRecordEntity): Long

    @Query("UPDATE scan_records SET is_favorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE scan_records SET ai_summary = :summary WHERE id = :id")
    suspend fun updateAiSummary(id: Long, summary: String)

    @Query("DELETE FROM scan_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}
