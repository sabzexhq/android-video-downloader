package app.videodownloader.resolver

import app.videodownloader.data.model.MediaKind
import app.videodownloader.data.model.QualityOption
import app.videodownloader.data.model.ResolvedMedia
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * FALLBACK 2 — self-hosted Cobalt (API 11.x).
 * POST {baseUrl}/ with { url, videoQuality, audioFormat, ... }.
 * Returns { status: "tunnel"|"redirect"|"picker"|"error", url?, picker?, ... }.
 *
 * Skipped entirely when no base URL is configured (empty = skipped, the app
 * works fine without it). The public api.cobalt.tools instance must NOT be
 * used — its docs forbid use by other projects and YouTube is disabled there.
 * Configure your own instance URL in Settings → Advanced.
 */
class CobaltResolver(
    okHttpClient: OkHttpClient,
    private val baseUrlProvider: () -> String
) : MediaResolver {
    override val name: String = "Cobalt"

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun resolve(url: String): ResolvedMedia {
        val base = baseUrlProvider().trim().trimEnd('/')
        if (base.isBlank()) throw ResolverUnavailableException("Cobalt not configured")
        val api = Retrofit.Builder()
            .baseUrl("$base/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(CobaltApi::class.java)
        val response = api.resolve(
            CobaltRequest(url = url, videoQuality = "720", audioFormat = "mp3")
        )
        val qualities = mutableListOf<QualityOption>()
        when (response.status) {
            "tunnel", "redirect" -> {
                val mediaUrl = response.url
                    ?: throw Exception("Cobalt returned no URL")
                qualities += QualityOption(
                    id = "cobalt-720", label = "720p", kind = MediaKind.VIDEO,
                    url = mediaUrl, isRecommended = true
                )
            }
            "picker" -> {
                response.picker?.forEachIndexed { index, item ->
                    val itemUrl = item.jsonObject["url"]?.jsonPrimitive?.content ?: return@forEachIndexed
                    val type = item.jsonObject["type"]?.jsonPrimitive?.content ?: "video"
                    qualities += QualityOption(
                        id = "cobalt-picker-$index",
                        label = type.replaceFirstChar { it.uppercase() },
                        kind = if (type == "photo") MediaKind.PHOTO else MediaKind.VIDEO,
                        url = itemUrl,
                        isRecommended = index == 0
                    )
                }
            }
            "error" -> throw Exception("Cobalt: ${response.error?.code ?: "unknown error"}")
            else -> throw Exception("Cobalt: unexpected status ${response.status}")
        }
        if (qualities.isEmpty()) throw Exception("Cobalt returned no media")
        return ResolvedMedia(
            sourceUrl = url,
            title = response.filename?.substringBeforeLast('.') ?: "Video",
            platform = PlatformDetector.detect(url),
            thumbnailUrl = null,
            author = null,
            durationSeconds = null,
            qualities = qualities
        )
    }

    @Serializable
    private data class CobaltRequest(
        val url: String,
        val videoQuality: String = "720",
        val audioFormat: String = "mp3"
    )

    @Serializable
    private data class CobaltResponse(
        val status: String = "",
        val url: String? = null,
        val filename: String? = null,
        val picker: JsonArray? = null,
        val error: CobaltError? = null
    )

    @Serializable
    private data class CobaltError(val code: String? = null)

    private interface CobaltApi {
        @POST
        suspend fun resolve(@Body body: CobaltRequest): CobaltResponse
    }
}
