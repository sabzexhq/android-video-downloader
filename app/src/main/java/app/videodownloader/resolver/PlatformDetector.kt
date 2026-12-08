package app.videodownloader.resolver

import app.videodownloader.data.model.Platform

/** Detects the platform of a pasted URL from its host. */
object PlatformDetector {

    fun detect(url: String): Platform {
        val host = runCatching {
            java.net.URI(url.trim()).host?.lowercase() ?: return Platform.UNKNOWN
        }.getOrElse { return Platform.UNKNOWN }
        return when {
            host.contains("youtu.be") || host.contains("youtube.com") -> Platform.YOUTUBE
            host.contains("instagram.com") -> Platform.INSTAGRAM
            host.contains("tiktok.com") || host.contains("vt.tiktok.com") -> Platform.TIKTOK
            host.contains("twitter.com") || host.contains("x.com") -> Platform.X
            host.contains("facebook.com") || host.contains("fb.watch") -> Platform.FACEBOOK
            host.contains("pinterest.") -> Platform.PINTEREST
            host.contains("reddit.com") || host.contains("redd.it") -> Platform.REDDIT
            host.contains("snapchat.com") -> Platform.SNAPCHAT
            host.contains("soundcloud.com") -> Platform.SOUNDCLOUD
            host.contains("capcut.com") -> Platform.CAPCUT
            host.contains("snackvideo.com") -> Platform.SNACKVIDEO
            host.contains("douyin.com") -> Platform.DOUYIN
            host.contains("mediafire.com") -> Platform.MEDIAFIRE
            host.contains("drive.google.com") -> Platform.GOOGLE_DRIVE
            host.contains("kuaishou.com") -> Platform.KUAISHOU
            host.contains("spotify.com") -> Platform.SPOTIFY
            host.contains("threads.net") || host.contains("threads.com") -> Platform.THREADS
            else -> Platform.UNKNOWN
        }
    }

    fun isSupported(url: String): Boolean = detect(url) != Platform.UNKNOWN

    fun isValidUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return runCatching {
            val uri = java.net.URI(trimmed)
            (uri.scheme == "http" || uri.scheme == "https") && uri.host != null
        }.getOrDefault(false)
    }

    /** Extracts the first http(s) URL from shared text. */
    fun extractUrl(text: String): String? {
        val regex = Regex("""https?://[^\s"']+""")
        return regex.find(text)?.value?.trimEnd('.', ',', ')', ']', '!')
    }
}
