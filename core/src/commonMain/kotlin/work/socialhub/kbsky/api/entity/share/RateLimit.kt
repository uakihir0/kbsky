package work.socialhub.kbsky.api.entity.share

import kotlin.js.JsExport

/**
 * Rate limit information from AT Protocol HTTP response headers.
 *
 * AT Protocol servers expose the current quota through standard headers:
 * `RateLimit-Limit`, `RateLimit-Remaining`, `RateLimit-Reset` and `RateLimit-Policy`.
 * A `429 Too Many Requests` response may also include `Retry-After`.
 */
@JsExport
data class RateLimit(
    /** Total number of points allowed in the current window (`RateLimit-Limit`). */
    val limit: Int? = null,
    /** Number of points remaining in the current window (`RateLimit-Remaining`). */
    val remaining: Int? = null,
    /** Unix timestamp in seconds when the current window resets (`RateLimit-Reset`). */
    val reset: Long? = null,
    /** Raw policy value, e.g. `3000;w=300000` (`RateLimit-Policy`). */
    val policy: String? = null,
    /** Seconds to wait before retrying (`Retry-After`). */
    val retryAfter: Int? = null,
) {

    companion object {

        private const val LIMIT = "RateLimit-Limit"
        private const val REMAINING = "RateLimit-Remaining"
        private const val RESET = "RateLimit-Reset"
        private const val POLICY = "RateLimit-Policy"
        private const val RETRY_AFTER = "Retry-After"

        /**
         * Parse rate limit values from HTTP response headers.
         *
         * Header names are matched case-insensitively. Returns null when none of
         * the rate limit headers are present.
         */
        fun from(headers: Map<String, List<String>>): RateLimit? {
            val limit = headers.value(LIMIT)?.toIntOrNull()
            val remaining = headers.value(REMAINING)?.toIntOrNull()
            val reset = headers.value(RESET)?.toLongOrNull()
            val policy = headers.value(POLICY)
            val retryAfter = headers.value(RETRY_AFTER)?.toIntOrNull()

            if (limit == null &&
                remaining == null &&
                reset == null &&
                policy == null &&
                retryAfter == null
            ) {
                return null
            }

            return RateLimit(
                limit = limit,
                remaining = remaining,
                reset = reset,
                policy = policy,
                retryAfter = retryAfter,
            )
        }

        private fun Map<String, List<String>>.value(name: String): String? {
            return entries
                .firstOrNull { it.key.equals(name, ignoreCase = true) }
                ?.value
                ?.firstOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
    }
}
