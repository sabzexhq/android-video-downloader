package app.videodownloader.resolver

import app.videodownloader.data.model.ResolvedMedia

/** One resolver in the fallback chain. Implementations must be keyless by default. */
interface MediaResolver {
    val name: String
    suspend fun resolve(url: String): ResolvedMedia
}

class ResolverUnavailableException(message: String) : Exception(message)

/**
 * Tries resolvers SEQUENTIALLY (never in parallel — don't burn two free backends per URL).
 * Returns the first success, or a failure carrying every resolver's error.
 */
class ResolverChain(private val resolvers: List<MediaResolver>) {

    suspend fun resolve(url: String): Result<ResolvedMedia> {
        val errors = mutableListOf<String>()
        for (resolver in resolvers) {
            try {
                val media = resolver.resolve(url)
                if (media.qualities.isNotEmpty()) return Result.success(media)
                errors += "${resolver.name}: no downloadable media returned"
            } catch (e: Exception) {
                errors += "${resolver.name}: ${e.message}"
            }
        }
        return Result.failure(
            Exception("Couldn't resolve this link. ${errors.joinToString("; ")}")
        )
    }
}
