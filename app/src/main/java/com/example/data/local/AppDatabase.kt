package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CommentEntity
import com.example.data.model.VideoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY publishedAt DESC")
    fun observeAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE videoType = 'short' ORDER BY publishedAt DESC")
    fun observeShorts(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE isSavedLocal = 1 ORDER BY publishedAt DESC")
    fun observeSavedVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE isLikedLocal = 1 ORDER BY publishedAt DESC")
    fun observeLikedVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE watchedAt > 0 ORDER BY watchedAt DESC LIMIT 30")
    fun observeHistory(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    fun observeVideoById(id: String): Flow<VideoEntity?>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: String): VideoEntity?

    @Query("SELECT * FROM videos")
    suspend fun getAllVideosOnce(): List<VideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoEntity>)

    @Query("UPDATE videos SET isLikedLocal = :liked, likes = :likes WHERE id = :id")
    suspend fun updateLike(id: String, liked: Boolean, likes: Int)

    @Query("UPDATE videos SET isSavedLocal = :saved WHERE id = :id")
    suspend fun updateSaved(id: String, saved: Boolean)

    @Query("UPDATE videos SET watchedAt = :watchedAt, views = :views WHERE id = :id")
    suspend fun markWatched(id: String, watchedAt: Long, views: Int)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteVideoById(id: String)

    @Query("DELETE FROM videos")
    suspend fun clearAll()
}

@Dao
interface CommentDao {
    @Query("SELECT * FROM comments WHERE videoId = :videoId ORDER BY createdAt DESC")
    fun observeComments(videoId: String): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComments(comments: List<CommentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: CommentEntity)

    @Query("DELETE FROM comments WHERE videoId = :videoId")
    suspend fun deleteCommentsForVideo(videoId: String)

    @Query("DELETE FROM comments")
    suspend fun clearAll()
}

@Database(
    entities = [VideoEntity::class, CommentEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun videoDao(): VideoDao
    abstract fun commentDao(): CommentDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "youtube_ms_db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
