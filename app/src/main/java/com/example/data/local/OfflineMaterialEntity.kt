package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_materials")
data class OfflineMaterialEntity(
    @PrimaryKey val materialId: String,
    val title: String,
    val category: String,
    val subject: String,
    val examName: String,
    val year: Long,
    val description: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val localPdfPath: String,
    val savedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarked_items")
data class BookmarkEntity(
    @PrimaryKey val itemId: String,
    val itemType: String, // "MATERIAL" or "TEST"
    val title: String,
    val subtitle: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)
