package com.example.data.remote

import com.example.data.model.FetchedVideoMetadata
import com.example.data.model.OEmbedResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class YouTubeMetadataService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val oEmbedAdapter = moshi.adapter(OEmbedResponse::class.java)

    private val allowedHosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "youtu.be",
        "www.youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    private val idPattern = Regex("^[A-Za-z0-9_-]{11}$")

    fun extractVideoId(rawUrl: String): String? {
        val cleaned = rawUrl.trim()
        if (cleaned.isEmpty()) return null
        val uri = try {
            URI(if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) cleaned else "https://$cleaned")
        } catch (_: Exception) {
            return null
        }

        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in allowedHosts) return null

        val path = uri.path.orEmpty()
        val candidate: String? = when {
            host == "youtu.be" || host == "www.youtu.be" -> {
                path.trim('/').substringBefore('/')
            }
            path.startsWith("/shorts/") -> {
                path.removePrefix("/shorts/").substringBefore('/').substringBefore('?')
            }
            path.startsWith("/embed/") -> {
                path.removePrefix("/embed/").substringBefore('/').substringBefore('?')
            }
            path.startsWith("/live/") -> {
                path.removePrefix("/live/").substringBefore('/').substringBefore('?')
            }
            path == "/watch" || path.startsWith("/watch/") -> {
                parseQueryParam(uri.rawQuery, "v")
            }
            else -> {
                parseQueryParam(uri.rawQuery, "v")
            }
        }

        return candidate?.takeIf { idPattern.matches(it) }
    }

    fun isShortUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase()
        return lower.contains("/shorts/")
    }

    fun buildSafeThumbnailUrl(videoId: String): String {
        val safeId = videoId.takeIf { idPattern.matches(it) } ?: return ""
        return "https://i.ytimg.com/vi/$safeId/hqdefault.jpg"
    }

    suspend fun fetchMetadata(rawUrl: String): Result<FetchedVideoMetadata> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(rawUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("সঠিক ভিডিও লিঙ্ক নয়"))
        val detectedShort = isShortUrl(rawUrl)

        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val encodedWatch = URLEncoder.encode(watchUrl, "UTF-8")
        val endpoint = "https://www.youtube.com/oembed?url=$encodedWatch&format=json"

        try {
            val request = Request.Builder()
                .url(endpoint)
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("ভিডিওর তথ্য পাওয়া যায়নি (কোড: ${response.code})")
                    )
                }
                val body = response.body?.string().orEmpty()
                val parsed = oEmbedAdapter.fromJson(body)
                val title = parsed?.title?.trim().orEmpty()
                if (title.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("ভিডিওর টাইটেল পাওয়া যায়নি"))
                }
                val thumb = parsed?.thumbnail_url?.takeIf { it.startsWith("https://") }
                    ?: buildSafeThumbnailUrl(videoId)
                val author = parsed?.author_name?.trim().orEmpty().ifEmpty { "Youtube MS" }
                Result.success(
                    FetchedVideoMetadata(
                        youtubeId = videoId,
                        title = title,
                        thumbnailUrl = thumb,
                        authorName = author,
                        detectedIsShort = detectedShort
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseQueryParam(rawQuery: String?, key: String): String? {
        if (rawQuery.isNullOrEmpty()) return null
        return rawQuery.split("&")
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter("$key=")
    }
}
