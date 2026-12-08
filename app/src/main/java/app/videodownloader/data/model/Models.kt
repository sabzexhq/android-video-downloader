package app.videodownloader.data.model

/** Platforms the resolvers can handle. */
enum class Platform(val displayName: String) {
    YOUTUBE("YouTube"),
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    X("X"),
    FACEBOOK("Facebook"),
    PINTEREST("Pinterest"),
    REDDIT("Reddit"),
    SNAPCHAT("Snapchat"),
    SOUNDCLOUD("SoundCloud"),
    CAPCUT("CapCut"),
    SNACKVIDEO("SnackVideo"),
    DOUYIN("Douyin"),
    MEDIAFIRE("MediaFire"),
    GOOGLE_DRIVE("Google Drive"),
    KUAISHOU("Kuaishou"),
    SPOTIFY("Spotify"),
    THREADS("Threads"),
    UNKNOWN("Unknown")
}

enum class MediaKind { VIDEO, AUDIO, PHOTO }

data class QualityOption(
    val id: String,
    val label: String,
    val kind: MediaKind,
    val url: String,
    val sizeBytes: Long? = null,
    val isRecommended: Boolean = false
)

data class ResolvedMedia(
    val sourceUrl: String,
    val title: String,
    val platform: Platform,
    val thumbnailUrl: String?,
    val author: String?,
    val durationSeconds: Long?,
    val qualities: List<QualityOption>,
    val isPhoto: Boolean = false
) {
    val bestVideo: QualityOption?
        get() = qualities.firstOrNull { it.kind == MediaKind.VIDEO && it.isRecommended }
            ?: qualities.firstOrNull { it.kind == MediaKind.VIDEO }
    val bestAudio: QualityOption?
        get() = qualities.firstOrNull { it.kind == MediaKind.AUDIO }
}
