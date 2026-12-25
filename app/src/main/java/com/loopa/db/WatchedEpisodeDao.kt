package com.loopa.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchedEpisodeDao {
    @Query("SELECT * FROM watched_episodes WHERE mediaId = :mediaId AND mediaType = :mediaType")
    fun getWatchedEpisodesForMedia(mediaId: Int, mediaType: String): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes WHERE mediaId = :mediaId AND mediaType = :mediaType ORDER BY seasonNumber ASC, episodeNumber ASC")
    suspend fun getWatchedEpisodesForMediaSync(mediaId: Int, mediaType: String): List<WatchedEpisodeEntity>

    @Query("SELECT * FROM watched_episodes WHERE mediaId = :mediaId AND mediaType = :mediaType AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber LIMIT 1")
    suspend fun getWatchedEpisodeSync(mediaId: Int, mediaType: String, seasonNumber: Int, episodeNumber: Int): WatchedEpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedEpisode(episode: WatchedEpisodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchedEpisodes(episodes: List<WatchedEpisodeEntity>)

    @Query("DELETE FROM watched_episodes WHERE mediaId = :mediaId AND mediaType = :mediaType AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber")
    suspend fun deleteWatchedEpisode(mediaId: Int, mediaType: String, seasonNumber: Int, episodeNumber: Int)

    @Query("DELETE FROM watched_episodes WHERE mediaId = :mediaId AND mediaType = :mediaType")
    suspend fun deleteAllForMedia(mediaId: Int, mediaType: String)

    @Query("SELECT * FROM watched_episodes")
    fun getAllWatchedEpisodes(): Flow<List<WatchedEpisodeEntity>>

    @Query("SELECT * FROM watched_episodes")
    suspend fun getAllWatchedEpisodesSync(): List<WatchedEpisodeEntity>

    @Query("SELECT COUNT(*) FROM watched_episodes WHERE mediaId = :mediaId AND mediaType = :mediaType")
    suspend fun countWatchedForMedia(mediaId: Int, mediaType: String): Int

    @Query("DELETE FROM watched_episodes")
    suspend fun deleteAllWatchedEpisodes()
}
