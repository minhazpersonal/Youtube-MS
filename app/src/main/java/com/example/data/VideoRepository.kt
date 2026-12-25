package com.example.data

import com.example.data.local.AppDatabase
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesManager
import com.example.data.model.CommentEntity
import com.example.data.model.FetchedVideoMetadata
import com.example.data.model.SyncState
import com.example.data.model.VideoEntity
import com.example.data.remote.GoogleSheetService
import com.example.data.remote.SecretCodeVerifier
import com.example.data.remote.YouTubeMetadataService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class VideoRepository(
    private val database: AppDatabase,
    private val preferencesManager: PreferencesManager,
    val metadataService: YouTubeMetadataService = YouTubeMetadataService(),
    val sheetService: GoogleSheetService = GoogleSheetService()
) {
    private val videoDao = database.videoDao()
    private val commentDao = database.commentDao()
    private val sheetUrl: String = GoogleSheetService.DEFAULT_SHEET_WEB_APP_URL

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    val allVideos: Flow<List<VideoEntity>> = videoDao.observeAllVideos()
    val shorts: Flow<List<VideoEntity>> = videoDao.observeShorts()
    val savedVideos: Flow<List<VideoEntity>> = videoDao.observeSavedVideos()
    val likedVideos: Flow<List<VideoEntity>> = videoDao.observeLikedVideos()
    val history: Flow<List<VideoEntity>> = videoDao.observeHistory()
    val preferences: Flow<AppPreferences> = preferencesManager.preferences

    fun observeVideo(id: String): Flow<VideoEntity?> = videoDao.observeVideoById(id)
    fun observeComments(videoId: String): Flow<List<CommentEntity>> = commentDao.observeComments(videoId)

    suspend fun fetchVideoMetadata(rawUrl: String): Result<FetchedVideoMetadata> =
        metadataService.fetchMetadata(rawUrl)

    suspend fun syncFromGoogleSheet(): Result<Int> {
        _syncState.value = SyncState.Syncing
        val result = sheetService.fetchVideos(sheetUrl)
        return result.fold(
            onSuccess = { remoteVideos ->
                val existingById = videoDao.getAllVideosOnce().associateBy { it.id }
                val remoteIds = remoteVideos.map { it.id }.toSet()

                // Remove stale synced items that were deleted from Google Sheet
                existingById.values.forEach { local ->
                    if (local.syncedToSheet && local.id !in remoteIds) {
                        videoDao.deleteVideoById(local.id)
                    }
                }

                val merged = remoteVideos.map { remote ->
                    val local = existingById[remote.id]
                    if (local != null) {
                        remote.copy(
                            isLikedLocal = local.isLikedLocal,
                            isSavedLocal = local.isSavedLocal,
                            watchedAt = local.watchedAt,
                            views = maxOf(remote.views, local.views),
                            likes = maxOf(remote.likes, local.likes),
                            syncedToSheet = true
                        )
                    } else {
                        remote
                    }
                }
                if (merged.isNotEmpty()) {
                    videoDao.upsertVideos(merged)
                }
                val now = System.currentTimeMillis()
                preferencesManager.updateLastSync(now)
                _syncState.value = SyncState.Success(merged.size, now)
                Result.success(merged.size)
            },
            onFailure = { error ->
                _syncState.value = SyncState.Error(error.message ?: "সিঙ্ক ব্যর্থ হয়েছে")
                Result.failure(error)
            }
        )
    }

    suspend fun publishVideo(
        metadata: FetchedVideoMetadata,
        description: String,
        tags: String,
        category: String,
        videoType: String,
        duration: String,
        secretCode: String
    ): Result<VideoEntity> {
        if (!SecretCodeVerifier.verify(secretCode)) {
            return Result.failure(SecurityException("ভুল গোপন কোড! সঠিক কোড না দিলে প্রকাশ করা যাবে না।"))
        }

        val now = System.currentTimeMillis()
        val video = VideoEntity(
            id = "vid_${now}_${UUID.randomUUID().toString().take(6)}",
            youtubeId = metadata.youtubeId,
            title = metadata.title,
            thumbnailUrl = metadata.thumbnailUrl,
            description = description.trim(),
            tags = tags.trim(),
            category = category.trim(),
            videoType = videoType,
            channelName = "Youtube MS",
            duration = duration.trim(),
            views = 0,
            likes = 0,
            publishedAt = now,
            syncedToSheet = false
        )

        val remoteResult = sheetService.publishVideo(sheetUrl, video, secretCode)
        if (remoteResult.isFailure) {
            return Result.failure(
                IllegalStateException(
                    remoteResult.exceptionOrNull()?.message
                        ?: "ভিডিও প্রকাশ করা যায়নি। ইন্টারনেট সংযোগ বা গোপন কোড যাচাই করুন।"
                )
            )
        }
        val syncedVideo = video.copy(syncedToSheet = true)
        videoDao.upsertVideo(syncedVideo)
        preferencesManager.updateLastSync(System.currentTimeMillis())
        return Result.success(syncedVideo)
    }

    suspend fun deleteVideo(videoId: String, secretCode: String): Result<Unit> {
        if (!SecretCodeVerifier.verify(secretCode)) {
            return Result.failure(SecurityException("ভুল গোপন কোড!"))
        }
        val remote = sheetService.deleteVideo(sheetUrl, videoId, secretCode)
        if (remote.isFailure) {
            return Result.failure(
                IllegalStateException(remote.exceptionOrNull()?.message ?: "ভিডিও মোছা যায়নি")
            )
        }
        videoDao.deleteVideoById(videoId)
        commentDao.deleteCommentsForVideo(videoId)
        return Result.success(Unit)
    }

    suspend fun toggleLike(videoId: String) {
        val current = videoDao.getVideoById(videoId) ?: return
        val nextLiked = !current.isLikedLocal
        val delta = if (nextLiked) 1 else -1
        val nextLikes = (current.likes + delta).coerceAtLeast(0)
        videoDao.updateLike(videoId, nextLiked, nextLikes)
        sheetService.updateMetric(sheetUrl, videoId, "likes", delta)
    }

    suspend fun toggleSave(videoId: String) {
        val current = videoDao.getVideoById(videoId) ?: return
        videoDao.updateSaved(videoId, !current.isSavedLocal)
    }

    suspend fun recordView(videoId: String) {
        val current = videoDao.getVideoById(videoId) ?: return
        val nextViews = current.views + 1
        videoDao.markWatched(videoId, System.currentTimeMillis(), nextViews)
        sheetService.updateMetric(sheetUrl, videoId, "views", 1)
    }

    suspend fun refreshComments(videoId: String) {
        sheetService.fetchComments(sheetUrl, videoId).onSuccess { remoteComments ->
            if (remoteComments.isNotEmpty()) {
                commentDao.upsertComments(remoteComments)
            }
        }
    }

    suspend fun postComment(videoId: String, author: String, text: String): Result<CommentEntity> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("মন্তব্য লিখুন"))
        val comment = CommentEntity(
            id = "cmt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            videoId = videoId,
            author = author.trim().ifEmpty { "দর্শক" },
            text = cleanText,
            createdAt = System.currentTimeMillis()
        )
        commentDao.insertComment(comment)
        sheetService.addComment(sheetUrl, comment)
        return Result.success(comment)
    }

    suspend fun setDarkTheme(isDark: Boolean) = preferencesManager.setDarkTheme(isDark)
    suspend fun addRecentSearch(query: String) = preferencesManager.addRecentSearch(query)
    suspend fun clearRecentSearches() = preferencesManager.clearRecentSearches()
    suspend fun clearLocalCache() {
        videoDao.clearAll()
        commentDao.clearAll()
    }
}
