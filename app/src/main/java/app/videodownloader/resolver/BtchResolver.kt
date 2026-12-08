package app.videodownloader.resolver

import app.videodownloader.data.model.MediaKind
import app.videodownloader.data.model.Platform
import app.videodownloader.data.model.QualityOption
import app.videodownloader.data.model.ResolvedMedia
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query
import okhttp3.MediaType.Companion.toMediaType

/**
 * FALLBACK 1 — btch-downloader shared backend.
 *
 * Endpoints reverse-engineered from the official SDK source at build time
 * (PyPI btch-downloader 6.0.38, downloader.py; same shapes as the TS SDK):
 *   GET https://backend1.tioo.eu.org/{endpoint}?url=<encoded>
 *   Headers: Content-Type: application/json, User-Agent: btch/<version>
 *   Per-platform endpoints: ttdl (TikTok), igdl (Instagram), twitter (X),
 *   youtube, fbdown, capcut, gdrive, pinterest, douyin, rednote (Xiaohongshu),
 *   snackvideo, cocofun, spotify, soundcloud, threads, kuaishou, yts, mediafire.
 *   The generic `aio` endpoint exists but is marked UNMAINTAINED in the SDK,
 *   so we call the platform-specific endpoint when the platform is known and
 *   only use `aio` as a last resort inside this resolver.
 *
 * TODO: the backend is undocumented and its response shapes are not contractual.
 * This resolver parses leniently (best-effort key search). If the backend changes
 * shape, this resolver degrades to "no media found" and the chain falls through
 * to Cobalt / the error message — AllDL keeps working regardless.
 */
class BtchResolver(okHttpClient: OkHttpClient) : MediaResolver {
    override val name: String = "btch-downloader"

    private val json = Json { ignoreUnknownKeys = true }
    private val api: BtchApi = Retrofit.Builder()
        .baseUrl("https://backend1.tioo.eu.org/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(BtchApi::class.java)

    override suspend fun resolve(url: String): ResolvedMedia {
        val platform = PlatformDetector.detect(url)
        val endpoints = when (platform) {
            Platform.TIKTOK -> listOf("ttdl")
            Platform.INSTAGRAM -> listOf("igdl")
            Platform.X -> listOf("twitter")
            Platform.YOUTUBE -> listOf("youtube")
            Platform.FACEBOOK -> listOf("fbdown")
            Platform.CAPCUT -> listOf("capcut")
            Platform.GOOGLE_DRIVE -> listOf("gdrive")
            Platform.PINTEREST -> listOf("pinterest")
            Platform.DOUYIN -> listOf("douyin")
            Platform.SNACKVIDEO -> listOf("snackvideo")
            Platform.SOUNDCLOUD -> listOf("soundcloud")
            Platform.THREADS -> listOf("threads")
            Platform.KUAISHOU -> listOf("kuaishou")
            Platform.SPOTIFY -> listOf("spotify")
            Platform.MEDIAFIRE -> listOf("mediafire")
            else -> emptyList()
        } + "aio"

        var lastError: Exception? = null
        for (endpoint in endpoints) {
            try {
                val data = api.fetch(endpoint, url)
                val media = parse(data, url, platform) ?: continue
                if (media.qualities.isNotEmpty()) return media
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: Exception("btch backend returned no usable media")
    }

    /** Best-effort parse of the backend's loosely-typed JSON. */
    private fun parse(data: JsonElement, url: String, platform: Platform): ResolvedMedia? {
        val root = unwrap(data) ?: return null
        val title = root.string("title") ?: "Video"
        val thumbnail = root.string("thumbnail")
        val author = root.string("author")
        val qualities = mutableListOf<QualityOption>()

        // Single video/audio fields.
        root.string("video")?.let { qualities += videoOption("btch-video", "Video", it, true) }
        root.string("mp4")?.let { qualities += videoOption("btch-mp4", "MP4", it, qualities.isEmpty()) }
        root.string("HD")?.let { qualities += videoOption("btch-hd", "HD", it, false) }
        root.string("Normal_video")?.let {
            qualities += videoOption("btch-sd", "Normal", it, qualities.isEmpty())
        }
        root.string("audio")?.let { qualities += audioOption("btch-audio", "Audio", it) }
        root.string("mp3")?.let { qualities += audioOption("btch-mp3", "MP3", it) }

        // A bare direct URL (twitter returns {title, url}).
        if (qualities.isEmpty()) {
            root.string("url")?.let {
                qualities += videoOption("btch-url", "Video", it, true)
            }
        }
        // Instagram carousel / list response: each item is a photo or video.
        if (qualities.isEmpty() && data is JsonArray) {
            data.forEachIndexed { index, item ->
                val obj = runCatching { item.jsonObject }.getOrNull() ?: return@forEachIndexed
                obj.string("url")?.let {
                    qualities += QualityOption(
                        id = "btch-item-$index",
                        label = if (it.contains(".mp4")) "Video ${index + 1}" else "Photo ${index + 1}",
                        kind = if (it.contains(".mp4")) MediaKind.VIDEO else MediaKind.PHOTO,
                        url = it
                    )
                }
            }
        }
        if (qualities.isEmpty()) return null
        return ResolvedMedia(
            sourceUrl = url,
            title = title,
            platform = platform,
            thumbnailUrl = thumbnail,
            author = author,
            durationSeconds = null,
            qualities = qualities,
            isPhoto = qualities.all { it.kind == MediaKind.PHOTO }
        )
    }

    /** Unwraps {"result": ...} wrappers (aio/capcut/etc. return raw result). */
    private fun unwrap(data: JsonElement): JsonObject? {
        if (data is JsonObject) {
            if (data["status"] is JsonPrimitive &&
                data["status"]?.jsonPrimitive?.content == "false"
            ) return null
            val result = data["result"]
            if (result is JsonObject) return result
            if (result is JsonArray && result.isNotEmpty()) {
                return runCatching { result[0].jsonObject }.getOrNull() ?: data
            }
            return data
        }
        if (data is JsonArray && data.isNotEmpty()) {
            return runCatching { data[0].jsonObject }.getOrNull()
        }
        return null
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    private fun videoOption(id: String, label: String, url: String, recommended: Boolean) =
        QualityOption(id, label, MediaKind.VIDEO, url, isRecommended = recommended)

    private fun audioOption(id: String, label: String, url: String) =
        QualityOption(id, label, MediaKind.AUDIO, url)

    private interface BtchApi {
        @GET("{endpoint}")
        suspend fun fetch(
            @Path("endpoint") endpoint: String,
            @Query("url") url: String,
            @Header("User-Agent") userAgent: String = "btch/6.0.38"
        ): JsonElement
    }
}
