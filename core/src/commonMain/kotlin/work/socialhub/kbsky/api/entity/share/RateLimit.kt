package work.socialhub.kbsky.api.entity.share

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toInstant
import kotlin.js.JsExport
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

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

        // IMF-fixdate, e.g. `Sun, 06 Nov 1994 08:49:37 GMT` (RFC 9110, Section 5.6.7).
        private val HTTP_DATE_FORMAT = LocalDateTime.Format {
            dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED)
            chars(", ")
            day(Padding.ZERO)
            char(' ')
            monthName(MonthNames.ENGLISH_ABBREVIATED)
            char(' ')
            year(Padding.ZERO)
            char(' ')
            hour(Padding.ZERO)
            char(':')
            minute(Padding.ZERO)
            char(':')
            second(Padding.ZERO)
            chars(" GMT")
        }

        // Obsolete RFC 850 format, e.g. `Sunday, 06-Nov-94 08:49:37 GMT`.
        // Two-digit years are interpreted within the 1950..2049 window.
        private val RFC850_DATE_FORMAT = LocalDateTime.Format {
            dayOfWeek(DayOfWeekNames.ENGLISH_FULL)
            chars(", ")
            day(Padding.ZERO)
            char('-')
            monthName(MonthNames.ENGLISH_ABBREVIATED)
            char('-')
            yearTwoDigits(1950)
            char(' ')
            hour(Padding.ZERO)
            char(':')
            minute(Padding.ZERO)
            char(':')
            second(Padding.ZERO)
            chars(" GMT")
        }

        // ANSI C's asctime() format, e.g. `Sun Nov  6 08:49:37 1994`.
        private val ASCTIME_DATE_FORMAT = LocalDateTime.Format {
            dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED)
            char(' ')
            monthName(MonthNames.ENGLISH_ABBREVIATED)
            char(' ')
            day(Padding.SPACE)
            char(' ')
            hour(Padding.ZERO)
            char(':')
            minute(Padding.ZERO)
            char(':')
            second(Padding.ZERO)
            char(' ')
            year(Padding.ZERO)
        }

        /**
         * Parse rate limit values from HTTP response headers.
         *
         * Header names are matched case-insensitively. Returns null when none of
         * the rate limit headers are present.
         */
        @OptIn(ExperimentalTime::class)
        fun from(headers: Map<String, List<String>>): RateLimit? {
            return from(headers, Clock.System.now())
        }

        @OptIn(ExperimentalTime::class)
        internal fun from(
            headers: Map<String, List<String>>,
            now: Instant,
        ): RateLimit? {
            val limit = headers.value(LIMIT)?.toIntOrNull()
            val remaining = headers.value(REMAINING)?.toIntOrNull()
            val reset = headers.value(RESET)?.toLongOrNull()
            val policy = headers.value(POLICY)
            val retryAfter = headers.value(RETRY_AFTER)?.let { parseRetryAfter(it, now) }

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

        @OptIn(ExperimentalTime::class)
        private fun parseRetryAfter(
            value: String,
            now: Instant,
        ): Int? {
            value.toIntOrNull()?.let {
                return it.coerceAtLeast(0)
            }

            val date = parseHttpDate(value) ?: return null
            val delay = date.toInstant(TimeZone.UTC) - now
            if (delay <= 0.seconds) {
                return 0
            }

            // Round positive delays up so callers do not retry before the given date.
            val wholeSeconds = delay.inWholeSeconds
            val seconds = if (delay > wholeSeconds.seconds) wholeSeconds + 1 else wholeSeconds
            return seconds.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }

        private fun parseHttpDate(value: String): LocalDateTime? {
            return listOf(
                HTTP_DATE_FORMAT,
                RFC850_DATE_FORMAT,
                ASCTIME_DATE_FORMAT,
            ).firstNotNullOfOrNull { format ->
                try {
                    LocalDateTime.parse(value, format)
                } catch (_: Exception) {
                    null
                }
            }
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
