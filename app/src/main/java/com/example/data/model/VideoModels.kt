package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

object VideoCategories {
    const val ALL = "সকল"
    val LIST = listOf(
        ALL,
        "মিউজিক",
        "টেক",
        "ইসলামিক",
        "বিনোদন",
        "শিক্ষা",
        "নিউজ",
        "গেমিং",
        "ভ্লগ",
        "স্পোর্টস"
    )
    val UPLOAD_LIST = LIST.filter { it != ALL }
}

object VideoTypes {
    const val VIDEO = "video"
    const val SHORT = "short"
}

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: String,
    val youtubeId: String,
    val title: String,
    val thumbnailUrl: String,
    val description: String,
    val tags: String,
    val category: String,
    val videoType: String = VideoTypes.VIDEO,
    val channelName: String = "Youtube MS",
    val duration: String = "",
    val views: Int = 0,
    val likes: Int = 0,
    val publishedAt: Long = System.currentTimeMillis(),
    val isLikedLocal: Boolean = false,
    val isSavedLocal: Boolean = false,
    val watchedAt: Long = 0L,
    val syncedToSheet: Boolean = false
) {
    val isShort: Boolean
        get() = videoType.equals(VideoTypes.SHORT, ignoreCase = true)

    val tagList: List<String>
        get() = tags.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotEmpty() }
}

@Entity(tableName = "comments")
data class CommentEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val author: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class FetchedVideoMetadata(
    val youtubeId: String,
    val title: String,
    val thumbnailUrl: String,
    val authorName: String,
    val detectedIsShort: Boolean
)

@JsonClass(generateAdapter = true)
data class OEmbedResponse(
    val title: String? = null,
    val author_name: String? = null,
    val thumbnail_url: String? = null
)

@JsonClass(generateAdapter = true)
data class SheetVideoDto(
    val id: String = "",
    val youtubeId: String = "",
    val title: String = "",
    val thumbnailUrl: String = "",
    val description: String = "",
    val tags: String = "",
    val category: String = "",
    val videoType: String = VideoTypes.VIDEO,
    val channelName: String = "Youtube MS",
    val duration: String = "",
    val views: Int = 0,
    val likes: Int = 0,
    val publishedAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class SheetListResponse(
    val ok: Boolean = false,
    val videos: List<SheetVideoDto> = emptyList(),
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class SheetCommentDto(
    val id: String = "",
    val videoId: String = "",
    val author: String = "",
    val text: String = "",
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class SheetCommentsResponse(
    val ok: Boolean = false,
    val comments: List<SheetCommentDto> = emptyList(),
    val error: String? = null
)

@JsonClass(generateAdapter = true)
data class SheetActionResponse(
    val ok: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

sealed interface SyncState {
    data object NotConfigured : SyncState
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Success(val count: Int, val syncedAt: Long) : SyncState
    data class Error(val message: String) : SyncState
}
