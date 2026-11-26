package com.example.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalRecordDao {

    @Query(
        """
        SELECT * FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND syncState != 'PENDING_DELETE'
        ORDER BY updatedAt DESC
        """
    )
    fun observeCollection(
        schoolId: String,
        collectionName: String
    ): Flow<List<LocalRecordEntity>>

    @Query(
        """
        SELECT * FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND syncState != 'PENDING_DELETE'
        """
    )
    suspend fun getCollectionOnce(
        schoolId: String,
        collectionName: String
    ): List<LocalRecordEntity>

    @Query(
        """
        SELECT * FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND docId = :docId
          AND syncState != 'PENDING_DELETE'
        LIMIT 1
        """
    )
    suspend fun getRecord(
        schoolId: String,
        collectionName: String,
        docId: String
    ): LocalRecordEntity?

    @Query(
        """
        SELECT * FROM school_records
        WHERE schoolId = :schoolId
          AND syncState IN ('PENDING_UPSERT', 'PENDING_DELETE')
        """
    )
    suspend fun getPendingRecords(schoolId: String): List<LocalRecordEntity>

    @Query(
        """
        SELECT COUNT(*) FROM school_records
        WHERE schoolId = :schoolId
          AND syncState IN ('PENDING_UPSERT', 'PENDING_DELETE')
        """
    )
    fun observePendingCount(schoolId: String): Flow<Int>

    @Query(
        """
        SELECT docId FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND syncState IN ('PENDING_UPSERT', 'PENDING_DELETE')
        """
    )
    suspend fun getPendingDocIds(
        schoolId: String,
        collectionName: String
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(entity: LocalRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecords(entities: List<LocalRecordEntity>)

    @Query(
        """
        UPDATE school_records
        SET syncState = 'PENDING_DELETE', updatedAt = :updatedAt
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND docId = :docId
        """
    )
    suspend fun markPendingDelete(
        schoolId: String,
        collectionName: String,
        docId: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        DELETE FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND docId = :docId
        """
    )
    suspend fun hardDeleteRecord(
        schoolId: String,
        collectionName: String,
        docId: String
    )

    @Query(
        """
        DELETE FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND syncState = 'SYNCED'
          AND docId NOT IN (:keepDocIds)
        """
    )
    suspend fun deleteStaleSyncedRecords(
        schoolId: String,
        collectionName: String,
        keepDocIds: List<String>
    )

    @Query(
        """
        DELETE FROM school_records
        WHERE schoolId = :schoolId
          AND collectionName = :collectionName
          AND syncState = 'SYNCED'
        """
    )
    suspend fun deleteAllSyncedInCollection(
        schoolId: String,
        collectionName: String
    )

    @Transaction
    suspend fun replaceSyncedCollectionForSchool(
        schoolId: String,
        collectionName: String,
        incomingDocs: List<LocalRecordEntity>
    ) {
        val pendingIds = getPendingDocIds(schoolId, collectionName).toSet()
        val safeUpserts = incomingDocs.filter { it.docId !in pendingIds }
        if (safeUpserts.isNotEmpty()) {
            upsertRecords(safeUpserts)
        }
        val incomingIds = incomingDocs.map { it.docId }
        if (incomingIds.isEmpty()) {
            deleteAllSyncedInCollection(schoolId, collectionName)
        } else {
            deleteStaleSyncedRecords(schoolId, collectionName, incomingIds)
        }
    }
}
