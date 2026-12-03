package com.loopa.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaItemDao {
    @Query("SELECT * FROM media_items ORDER BY listName ASC")
    fun getAllMediaItems(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items")
    suspend fun getAllMediaItemsSync(): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE id = :id AND mediaType = :mediaType LIMIT 1")
    suspend fun getMediaItem(id: Int, mediaType: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaItem(item: MediaItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaItems(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE id = :id AND mediaType = :mediaType")
    suspend fun deleteMediaItem(id: Int, mediaType: String)

    @Query("DELETE FROM media_items")
    suspend fun deleteAllMediaItems()
}
