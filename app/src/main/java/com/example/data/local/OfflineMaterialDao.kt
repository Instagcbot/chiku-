package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineMaterialDao {
    @Query("SELECT * FROM offline_materials ORDER BY savedAtMillis DESC")
    fun observeAllOfflineMaterials(): Flow<List<OfflineMaterialEntity>>

    @Query("SELECT * FROM offline_materials WHERE materialId = :materialId LIMIT 1")
    suspend fun getById(materialId: String): OfflineMaterialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OfflineMaterialEntity)

    @Query("DELETE FROM offline_materials WHERE materialId = :materialId")
    suspend fun deleteById(materialId: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarked_items ORDER BY createdAtMillis DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarked_items WHERE itemId = :itemId")
    suspend fun deleteById(itemId: String)
}
