package com.example.fable.data.remote

import com.example.fable.data.remote.dto.ApiErrorDto
import com.example.fable.data.remote.dto.AuthResponseDto
import com.example.fable.data.remote.dto.ChapterDto
import com.example.fable.data.remote.dto.CreateStoryRequestDto
import com.example.fable.data.remote.dto.GenreDto
import com.example.fable.data.remote.dto.HealthDto
import com.example.fable.data.remote.dto.LoginRequestDto
import com.example.fable.data.remote.dto.PasswordResetAcceptedDto
import com.example.fable.data.remote.dto.PasswordResetConfirmRequestDto
import com.example.fable.data.remote.dto.PasswordResetRequestDto
import com.example.fable.data.remote.dto.ProfileUpdateRequestDto
import com.example.fable.data.remote.dto.ReadingSessionRequestDto
import com.example.fable.data.remote.dto.ReadingStatsDto
import com.example.fable.data.remote.dto.RegisterRequestDto
import com.example.fable.data.remote.dto.ShelfSyncRequestDto
import com.example.fable.data.remote.dto.ShelfSyncResponseDto
import com.example.fable.data.remote.dto.ShelfSyncItemDto
import com.example.fable.data.remote.dto.StoryDto
import com.example.fable.data.remote.dto.UpdateFeedDto
import com.example.fable.data.remote.dto.UpdateStoryRequestDto
import com.example.fable.data.remote.dto.UserDto
import com.example.fable.data.remote.dto.WriterDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class FableApiService(
    private val baseUrlProvider: () -> String,
    private val client: OkHttpClient = defaultHttpClient(),
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val accessTokenProvider: () -> String? = { null }
) : ReadingStatsRemoteDataSource {
    constructor(
        baseUrl: String,
        client: OkHttpClient = defaultHttpClient(),
        json: Json = Json { ignoreUnknownKeys = true },
        accessTokenProvider: () -> String? = { null }
    ) : this(
        baseUrlProvider = { baseUrl },
        client = client,
        json = json,
        accessTokenProvider = accessTokenProvider
    )

    suspend fun fetchHealth(): HealthDto = get(url("health"), accessToken = null)

    suspend fun fetchStories(
        genre: String? = null,
        search: String? = null,
        since: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): List<StoryDto> = get(
        url("stories") {
            genre?.takeIf(String::isNotBlank)?.let { addQueryParameter("genre", it) }
            search?.takeIf(String::isNotBlank)?.let { addQueryParameter("search", it) }
            since?.takeIf(String::isNotBlank)?.let { addQueryParameter("since", it) }
            addQueryParameter("limit", limit.toString())
            addQueryParameter("offset", offset.toString())
        }
    )

    suspend fun fetchStory(storyId: String): StoryDto = get(url("stories", storyId))

    suspend fun fetchChapters(storyId: String): List<ChapterDto> =
        get(url("stories", storyId, "chapters"))

    suspend fun fetchChapter(storyId: String, chapterNumber: Int): ChapterDto =
        get(url("stories", storyId, "chapters", chapterNumber.toString()))

    suspend fun fetchGutenbergStories(topic: String? = null, search: String? = null): List<StoryDto> =
        get(url("public", "gutenberg") {
            topic?.takeIf(String::isNotBlank)?.let { addQueryParameter("topic", it) }
            search?.takeIf(String::isNotBlank)?.let { addQueryParameter("search", it) }
        })

    suspend fun fetchGutenbergStory(gutenbergId: Int): StoryDto =
        get(url("public", "gutenberg", gutenbergId.toString()))

    suspend fun fetchGutenbergChapters(gutenbergId: Int): List<ChapterDto> =
        get(url("public", "gutenberg", gutenbergId.toString(), "chapters"))

    suspend fun fetchStandardEbooksStories(
        topic: String? = null,
        search: String? = null
    ): List<StoryDto> = get(url("public", "standard-ebooks") {
        topic?.takeIf(String::isNotBlank)?.let { addQueryParameter("topic", it) }
        search?.takeIf(String::isNotBlank)?.let { addQueryParameter("search", it) }
    })

    suspend fun fetchStandardEbooksStory(bookId: String): StoryDto =
        get(url("public", "standard-ebooks", "story") {
            addQueryParameter("book_id", bookId)
        })

    suspend fun fetchStandardEbooksChapters(bookId: String): List<ChapterDto> =
        get(url("public", "standard-ebooks", "chapters") {
            addQueryParameter("book_id", bookId)
        })

    suspend fun fetchMangaStories(
        search: String? = null,
        limit: Int = 20,
        offset: Int = 0
    ): List<StoryDto> = get(
        url("public", "manga") {
            search?.takeIf(String::isNotBlank)?.let { addQueryParameter("search", it) }
            addQueryParameter("limit", limit.toString())
            addQueryParameter("offset", offset.toString())
        }
    )

    suspend fun fetchMangaStory(mangaId: String): StoryDto =
        get(url("public", "manga", mangaId))

    suspend fun fetchMangaChapters(mangaId: String, limit: Int = 20): List<ChapterDto> =
        get(url("public", "manga", mangaId, "chapters") {
            addQueryParameter("limit", limit.toString())
        })

    suspend fun fetchGenres(): List<GenreDto> = get(url("genres"))

    suspend fun fetchTopAuthors(): List<WriterDto> = get(url("authors", "top"))

    suspend fun fetchUpdateFeed(): UpdateFeedDto = get(url("updates"))

    suspend fun createStory(request: CreateStoryRequestDto): StoryDto =
        postJson(url("stories"), request, accessTokenProvider())

    suspend fun updateStory(storyId: String, request: UpdateStoryRequestDto): StoryDto =
        patchJson(url("stories", storyId), request, accessTokenProvider())

    suspend fun deleteStory(storyId: String) =
        deleteNoContent(url("stories", storyId), accessTokenProvider())

    suspend fun register(request: RegisterRequestDto): AuthResponseDto =
        postJson(url("auth", "register"), request)

    suspend fun login(request: LoginRequestDto): AuthResponseDto =
        postJson(url("auth", "login"), request)

    suspend fun fetchCurrentUser(): UserDto = get(url("auth", "me"), accessTokenProvider())

    suspend fun fetchMyStories(
        accessToken: String? = accessTokenProvider()
    ): List<StoryDto> = get(url("auth", "me", "stories"), accessToken)

    override suspend fun recordReadingSession(
        request: ReadingSessionRequestDto,
        accessToken: String
    ) = postNoContentWithBody(url("auth", "me", "reading-sessions"), request, accessToken)

    override suspend fun fetchReadingStats(accessToken: String): ReadingStatsDto =
        get(url("auth", "me", "stats"), accessToken)

    suspend fun updateProfile(request: ProfileUpdateRequestDto): UserDto =
        patchJson(url("auth", "me"), request, accessTokenProvider())

    suspend fun logout() = postNoContent(url("auth", "logout"), accessTokenProvider())

    suspend fun deleteAccount() = deleteNoContent(url("auth", "me"), accessTokenProvider())

    suspend fun requestPasswordReset(request: PasswordResetRequestDto): PasswordResetAcceptedDto =
        postJson(url("auth", "password-reset", "request"), request)

    suspend fun confirmPasswordReset(request: PasswordResetConfirmRequestDto) =
        postNoContentWithBody(url("auth", "password-reset", "confirm"), request, null)

    suspend fun syncShelf(
        request: ShelfSyncRequestDto,
        accessToken: String? = accessTokenProvider()
    ): ShelfSyncResponseDto = postJson(url("shelf", "sync"), request, accessToken)

    suspend fun fetchShelf(
        deviceId: String,
        accessToken: String? = accessTokenProvider()
    ): List<ShelfSyncItemDto> = get(
        url("shelf") { addQueryParameter("deviceId", deviceId) },
        accessToken
    )

    private fun url(vararg segments: String, query: HttpUrl.Builder.() -> Unit = {}): HttpUrl {
        val resolvedBaseUrl = baseUrlProvider().takeIf(String::isNotBlank)?.toHttpUrlOrNull()
            ?: throw FableApiException(0, "Fable API URL is not configured.")
        return resolvedBaseUrl
            .newBuilder()
            .addPathSegments(segments.joinToString("/"))
            .apply(query)
            .build()
    }

    private suspend inline fun <reified T> get(
        url: HttpUrl,
        accessToken: String? = null
    ): T = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder().url(url).get()
        accessToken?.takeIf(String::isNotBlank)?.let { token ->
            requestBuilder.header("Authorization", "Bearer $token")
        }
        val request = requestBuilder.build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = parseErrorDetail(payload)
                throw FableApiException(response.code, detail ?: "The server could not complete the request.")
            }
            json.decodeFromString<T>(payload)
        }
    }

    private suspend inline fun <reified T, reified B> postJson(
        url: HttpUrl,
        body: B,
        accessToken: String? = null
    ): T =
        withContext(Dispatchers.IO) {
            val requestBody = json.encodeToString(body)
                .toRequestBody("application/json; charset=utf-8".toMediaType())
            val requestBuilder = Request.Builder().url(url).post(requestBody)
            accessToken?.takeIf(String::isNotBlank)?.let { requestBuilder.header("Authorization", "Bearer $it") }
            val request = requestBuilder.build()
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = parseErrorDetail(payload)
                    throw FableApiException(response.code, detail ?: "The server could not complete the request.")
                }
                json.decodeFromString<T>(payload)
            }
        }

    private suspend inline fun <reified T, reified B> patchJson(
        url: HttpUrl,
        body: B,
        accessToken: String?
    ): T = withContext(Dispatchers.IO) {
        val requestBody = json.encodeToString(body)
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val requestBuilder = Request.Builder().url(url).patch(requestBody)
        accessToken?.takeIf(String::isNotBlank)?.let { requestBuilder.header("Authorization", "Bearer $it") }
        client.newCall(requestBuilder.build()).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = parseErrorDetail(payload)
                throw FableApiException(response.code, detail ?: "The server could not complete the request.")
            }
            json.decodeFromString<T>(payload)
        }
    }

    private suspend fun postNoContent(url: HttpUrl, accessToken: String?) = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder().url(url).post(ByteArray(0).toRequestBody())
        accessToken?.takeIf(String::isNotBlank)?.let { requestBuilder.header("Authorization", "Bearer $it") }
        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val payload = response.body?.string().orEmpty()
                val detail = parseErrorDetail(payload)
                throw FableApiException(response.code, detail ?: "The server could not complete the request.")
            }
        }
    }

    private suspend fun deleteNoContent(url: HttpUrl, accessToken: String?) = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder().url(url).delete()
        accessToken?.takeIf(String::isNotBlank)?.let { requestBuilder.header("Authorization", "Bearer $it") }
        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val payload = response.body?.string().orEmpty()
                val detail = parseErrorDetail(payload)
                throw FableApiException(response.code, detail ?: "The server could not complete the request.")
            }
        }
    }

    private suspend inline fun <reified B> postNoContentWithBody(
        url: HttpUrl,
        body: B,
        accessToken: String?
    ) = withContext(Dispatchers.IO) {
        val requestBody = json.encodeToString(body).toRequestBody("application/json; charset=utf-8".toMediaType())
        val requestBuilder = Request.Builder().url(url).post(requestBody)
        accessToken?.takeIf(String::isNotBlank)?.let { requestBuilder.header("Authorization", "Bearer $it") }
        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                val payload = response.body?.string().orEmpty()
                val detail = parseErrorDetail(payload)
                throw FableApiException(response.code, detail ?: "The server could not complete the request.")
            }
        }
    }

    private fun parseErrorDetail(payload: String): String? = runCatching {
        val element = json.parseToJsonElement(payload)
        val detail = (element as? JsonObject)?.get("detail") ?: return null
        when (detail) {
            is JsonPrimitive -> detail.content.takeIf(String::isNotBlank)
            is JsonArray -> detail
                .mapNotNull { item ->
                    (item as? JsonObject)?.get("msg")?.let { (it as? JsonPrimitive)?.content }
                        ?: (item as? JsonPrimitive)?.content
                }
                .filter(String::isNotBlank)
                .joinToString("; ")
                .takeIf(String::isNotBlank)
            else -> null
        }
    }.getOrNull()

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}

class FableApiException(val statusCode: Int, message: String) : Exception(message)
