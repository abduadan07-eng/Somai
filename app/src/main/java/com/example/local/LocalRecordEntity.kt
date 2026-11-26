package com.example.local

import androidx.room.Entity

@Entity(
    tableName = "school_records",
    primaryKeys = ["schoolId", "collectionName", "docId"]
)
data class LocalRecordEntity(
    val collectionName: String,
    val docId: String,
    val schoolId: String,
    val jsonPayload: String,
    val syncState: String = "SYNCED",
    val updatedAt: Long = System.currentTimeMillis()
)
