package com.example.data.remote

import com.example.data.model.CommentEntity
import com.example.data.model.SheetActionResponse
import com.example.data.model.SheetCommentsResponse
import com.example.data.model.SheetListResponse
import com.example.data.model.VideoEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class GoogleSheetService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build(),
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    companion object {
        const val DEFAULT_SHEET_WEB_APP_URL =
            "https://script.google.com/macros/s/AKfycbxxB2CpcOHNzV4kBVXtE2LFreJYP8x73-01RS4RJlYuR2HhcT9fSxozCJvd5RiCpnQh5A/exec"
    }

    private val listAdapter = moshi.adapter(SheetListResponse::class.java)
    private val commentsAdapter = moshi.adapter(SheetCommentsResponse::class.java)
    private val actionAdapter = moshi.adapter(SheetActionResponse::class.java)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val allowedHosts = setOf(
        "script.google.com",
        "script.googleusercontent.com"
    )

    fun isValidScriptUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) return false
        return try {
            val uri = URI(clean)
            val scheme = uri.scheme?.lowercase()
            val host = uri.host?.lowercase()
            scheme == "https" && host in allowedHosts && uri.path.orEmpty().contains("/macros/s/")
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchVideos(webAppUrl: String): Result<List<VideoEntity>> = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidScriptUrl(cleanUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("সঠিক Google Apps Script HTTPS URL দিন (script.google.com/macros/s/...)")
            )
        }
        val sep = if (cleanUrl.contains("?")) "&" else "?"
        val request = Request.Builder()
            .url("${cleanUrl}${sep}action=list")
            .header("Accept", "application/json")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("গুগল শিট থেকে ডাটা আনতে ব্যর্থ (HTTP ${response.code})")
                    )
                }
                val body = response.body?.string().orEmpty()
                val parsed = listAdapter.fromJson(body)
                    ?: return@withContext Result.failure(IllegalStateException("শিটের রেসপন্স পড়া যায়নি"))
                if (!parsed.ok) {
                    return@withContext Result.failure(
                        IllegalStateException(parsed.error ?: "শিট এরর")
                    )
                }
                val entities = parsed.videos.mapNotNull { dto ->
                    if (dto.id.isBlank() || dto.youtubeId.isBlank()) return@mapNotNull null
                    VideoEntity(
                        id = dto.id,
                        youtubeId = dto.youtubeId,
                        title = dto.title.ifBlank { "শিরোনামহীন ভিডিও" },
                        thumbnailUrl = dto.thumbnailUrl.ifBlank {
                            "https://i.ytimg.com/vi/${dto.youtubeId}/hqdefault.jpg"
                        },
                        description = dto.description,
                        tags = dto.tags,
                        category = dto.category.ifBlank { "বিনোদন" },
                        videoType = dto.videoType.ifBlank { "video" },
                        channelName = dto.channelName.ifBlank { "Youtube MS" },
                        duration = dto.duration,
                        views = dto.views,
                        likes = dto.likes,
                        publishedAt = if (dto.publishedAt > 0L) dto.publishedAt else System.currentTimeMillis(),
                        syncedToSheet = true
                    )
                }
                Result.success(entities)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun publishVideo(
        webAppUrl: String,
        video: VideoEntity,
        secretCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidScriptUrl(cleanUrl)) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক Google Apps Script URL নয়"))
        }
        val videoJson = JSONObject().apply {
            put("id", video.id)
            put("youtubeId", video.youtubeId)
            put("title", video.title)
            put("thumbnailUrl", video.thumbnailUrl)
            put("description", video.description)
            put("tags", video.tags)
            put("category", video.category)
            put("videoType", video.videoType)
            put("channelName", video.channelName)
            put("duration", video.duration)
            put("views", video.views)
            put("likes", video.likes)
            put("publishedAt", video.publishedAt)
        }
        val payload = JSONObject().apply {
            put("action", "add")
            put("secretCode", secretCode.trim())
            put("video", videoJson)
        }
        executeActionPost(cleanUrl, payload.toString())
    }

    suspend fun deleteVideo(
        webAppUrl: String,
        videoId: String,
        secretCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidScriptUrl(cleanUrl)) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক Google Apps Script URL নয়"))
        }
        val payload = JSONObject().apply {
            put("action", "delete")
            put("id", videoId)
            put("secretCode", secretCode.trim())
        }
        executeActionPost(cleanUrl, payload.toString())
    }

    suspend fun updateMetric(
        webAppUrl: String,
        videoId: String,
        field: String,
        delta: Int
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = webAppUrl.trim()
        if (!isValidScriptUrl(cleanUrl)) return@withContext Result.failure(IllegalArgumentException("Invalid URL"))
        val payload = JSONObject().apply {
            put("action", "metric")
            put("id", videoId)
            put("field", field)
            put("delta", delta)
        }
        executeActionPost(cleanUrl, payload.toString())
    }

    suspend fun fetchComments(webAppUrl: String, videoId: String): Result<List<CommentEntity>> =
        withContext(Dispatchers.IO) {
            val cleanUrl = webAppUrl.trim()
            if (!isValidScriptUrl(cleanUrl)) return@withContext Result.failure(IllegalArgumentException("Invalid URL"))
            val encodedId = URLEncoder.encode(videoId, "UTF-8")
            val sep = if (cleanUrl.contains("?")) "&" else "?"
            val request = Request.Builder()
                .url("${cleanUrl}${sep}action=comments&videoId=$encodedId")
                .header("Accept", "application/json")
                .get()
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                    }
                    val parsed = commentsAdapter.fromJson(response.body?.string().orEmpty())
                        ?: return@withContext Result.failure(IllegalStateException("Invalid response"))
                    if (!parsed.ok) {
                        return@withContext Result.failure(IllegalStateException(parsed.error ?: "Sheet error"))
                    }
                    Result.success(
                        parsed.comments.map {
                            CommentEntity(
                                id = it.id,
                                videoId = it.videoId,
                                author = it.author.ifBlank { "দর্শক" },
                                text = it.text,
                                createdAt = if (it.createdAt > 0L) it.createdAt else System.currentTimeMillis()
                            )
                        }
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun addComment(webAppUrl: String, comment: CommentEntity): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanUrl = webAppUrl.trim()
            if (!isValidScriptUrl(cleanUrl)) return@withContext Result.failure(IllegalArgumentException("Invalid URL"))
            val commentJson = JSONObject().apply {
                put("id", comment.id)
                put("videoId", comment.videoId)
                put("author", comment.author)
                put("text", comment.text)
                put("createdAt", comment.createdAt)
            }
            val payload = JSONObject().apply {
                put("action", "addComment")
                put("comment", commentJson)
            }
            executeActionPost(cleanUrl, payload.toString())
        }

    private fun executeActionPost(cleanUrl: String, jsonBody: String): Result<String> {
        return try {
            val request = Request.Builder()
                .url(cleanUrl)
                .post(jsonBody.toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("সার্ভার এরর (HTTP ${response.code})"))
                }
                val body = response.body?.string().orEmpty()
                val parsed = actionAdapter.fromJson(body)
                if (parsed?.ok == true) {
                    Result.success(parsed.message ?: "সফল হয়েছে")
                } else {
                    Result.failure(IllegalStateException(parsed?.error ?: "অপারেশন সম্পন্ন হয়নি"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
