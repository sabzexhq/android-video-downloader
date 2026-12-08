package app.videodownloader.resolver

import app.videodownloader.data.model.MediaKind
import app.videodownloader.data.model.Platform
import app.videodownloader.data.model.QualityOption
import app.videodownloader.data.model.ResolvedMedia
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient

@Serializable
data class AllDlResponse(
    val success: Boolean = false,
    val mediaInfo: AllDlMediaInfo? = null
)

@Serializable
data class AllDlMediaInfo(
    val title: String? = null,
    val platform: String? = null,
    val videoUrl: String? = null,
    val audioUrl: String? = null,
    val thumbnail: String? = null,
    val qualities: List<AllDlQuality> = emptyList()
)

@Serializable
data class AllDlQuality(
    val quality: String = "",
    val url: String = ""
)

/**
 * PRIMARY resolver — AllDL (freeapi.pro).
 * GET https://freeapi.pro/api/alldl?url=<encoded> — no key, no signup.
 * One-line reason it is primary: it is the only candidate that is simultaneously
 * keyless, account-free, publicly documented, live, covers YouTube plus all the
 * major social platforms, and returns quality variants plus a separate MP3 audio
 * link in a single GET.
 */
class AllDlResolver(okHttpClient: OkHttpClient) : MediaResolver {
    override val name: String = "AllDL"

    private val json = Json { ignoreUnknownKeys = true }
    private val api: AllDlApi = Retrofit.Builder()
        .baseUrl("https://freeapi.pro/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(AllDlApi::class.java)

    override suspend fun resolve(url: String): ResolvedMedia {
        val response = api.resolve(url)
        if (!response.success || response.mediaInfo == null) {
            throw Exception("AllDL returned success=false")
        }
        val info = response.mediaInfo
        val qualities = mutableListOf<QualityOption>()
        info.qualities.forEachIndexed { index, q ->
            if (q.url.isNotBlank()) {
                qualities += QualityOption(
                    id = "alldl-${q.quality}",
                    label = q.quality.ifBlank { "Video" },
                    kind = MediaKind.VIDEO,
                    url = q.url,
                    isRecommended = index == 0
                )
            }
        }
        if (info.videoUrl != null && qualities.none { it.url == info.videoUrl }) {
            qualities.add(
                0, QualityOption(
                    id = "alldl-best",
                    label = "Best",
                    kind = MediaKind.VIDEO,
                    url = info.videoUrl,
                    isRecommended = qualities.isEmpty()
                )
            )
        }
        if (info.audioUrl != null) {
            qualities += QualityOption(
                id = "alldl-audio",
                label = "MP3",
                kind = MediaKind.AUDIO,
                url = info.audioUrl
            )
        }
        if (qualities.isEmpty()) throw Exception("AllDL returned no media URLs")
        return ResolvedMedia(
            sourceUrl = url,
            title = info.title?.ifBlank { null } ?: "Video",
            platform = platformFromName(info.platform) ?: PlatformDetector.detect(url),
            thumbnailUrl = info.thumbnail,
            author = null,
            durationSeconds = null,
            qualities = qualities
        )
    }

    private fun platformFromName(name: String?): Platform? {
        if (name.isNullOrBlank()) return null
        val n = name.lowercase()
        return Platform.entries.firstOrNull {
            it != Platform.UNKNOWN && n.contains(it.displayName.lowercase())
        }
    }

    private interface AllDlApi {
        @GET("api/alldl")
        suspend fun resolve(@Query("url") url: String): AllDlResponse
    }
}
