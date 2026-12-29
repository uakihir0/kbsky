package work.socialhub.kbsky.api.entity.share

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import work.socialhub.kbsky.ATProtocolException
import work.socialhub.kbsky.internal.share.InternalUtility.proceed
import work.socialhub.kbsky.internal.share.InternalUtility.proceedUnit
import work.socialhub.khttpclient.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class ResponseHeadersTest {

    private val rateLimitHeaders = mapOf(
        "ratelimit-limit" to listOf("3000"),
        "RateLimit-Remaining" to listOf("2999"),
        "RATELIMIT-RESET" to listOf("1767225600"),
        "ratelimit-policy" to listOf("3000;w=300000"),
    )

    @Test
    fun testRateLimitFromHeaders() {
        val rateLimit = assertNotNull(RateLimit.from(rateLimitHeaders))

        assertEquals(3000, rateLimit.limit)
        assertEquals(2999, rateLimit.remaining)
        assertEquals(1767225600L, rateLimit.reset)
        assertEquals("3000;w=300000", rateLimit.policy)
        assertNull(rateLimit.retryAfter)
    }

    @Test
    fun testRateLimitFromEmptyHeaders() {
        assertNull(RateLimit.from(emptyMap()))
        assertNull(RateLimit.from(mapOf("content-type" to listOf("application/json"))))
        assertNull(RateLimit.from(mapOf("ratelimit-remaining" to emptyList())))
    }

    @Test
    fun testRateLimitFromInvalidValues() {
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf(
                    "RateLimit-Limit" to listOf("not-a-number"),
                    "RateLimit-Remaining" to listOf("10"),
                )
            )
        )

        assertNull(rateLimit.limit)
        assertEquals(10, rateLimit.remaining)
    }

    @Test
    @OptIn(ExperimentalTime::class)
    fun testRetryAfterHttpDate() {
        val now = Instant.fromEpochSeconds(1767225600L)
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf("Retry-After" to listOf("Thu, 01 Jan 2026 00:05:00 GMT")),
                now,
            )
        )

        assertNull(rateLimit.limit)
        assertEquals(300, rateLimit.retryAfter)
    }

    @Test
    @OptIn(ExperimentalTime::class)
    fun testRetryAfterHttpDateInPast() {
        val now = Instant.fromEpochSeconds(1924992000L)
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf("Retry-After" to listOf("Thu, 01 Jan 2026 00:05:00 GMT")),
                now,
            )
        )

        assertEquals(0, rateLimit.retryAfter)
    }

    @Test
    @OptIn(ExperimentalTime::class)
    fun testRetryAfterHttpDateFractionalDelayRoundsUp() {
        val now = Instant.fromEpochSeconds(1767225899L) + 500.milliseconds
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf("Retry-After" to listOf("Thu, 01 Jan 2026 00:05:00 GMT")),
                now,
            )
        )

        assertEquals(1, rateLimit.retryAfter)
    }

    @Test
    @OptIn(ExperimentalTime::class)
    fun testRetryAfterRfc850HttpDate() {
        val now = Instant.fromEpochSeconds(1767225600L)
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf("Retry-After" to listOf("Wednesday, 01-Jan-31 00:00:00 GMT")),
                now,
            )
        )

        assertEquals(157766400, rateLimit.retryAfter)
    }

    @Test
    @OptIn(ExperimentalTime::class)
    fun testRetryAfterAsctimeHttpDate() {
        val now = Instant.fromEpochSeconds(1767225600L)
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf("Retry-After" to listOf("Wed Jan  1 00:00:00 2031")),
                now,
            )
        )

        assertEquals(157766400, rateLimit.retryAfter)
    }

    @Test
    @OptIn(ExperimentalTime::class)
    fun testRetryAfterAsctimeHttpDateInPast() {
        val now = Instant.fromEpochSeconds(1767225600L)
        val rateLimit = assertNotNull(
            RateLimit.from(
                mapOf("Retry-After" to listOf("Sun Nov  6 08:49:37 1994")),
                now,
            )
        )

        assertEquals(0, rateLimit.retryAfter)
    }

    @Test
    fun testProceedExposesHeaders() = runTest {
        val response = proceed<JsonElement> {
            HttpResponse(
                status = 200,
                headers = rateLimitHeaders,
                body = """{"ok":true}""".encodeToByteArray(),
            )
        }

        assertEquals(rateLimitHeaders, response.headers)
        val rateLimit = assertNotNull(response.rateLimit)
        assertEquals(3000, rateLimit.limit)
        assertEquals(2999, rateLimit.remaining)
    }

    @Test
    fun testProceedUnitExposesHeaders() = runTest {
        val response = proceedUnit {
            HttpResponse(
                status = 200,
                headers = rateLimitHeaders,
                body = ByteArray(0),
            )
        }

        assertEquals(rateLimitHeaders, response.headers)
        assertEquals(3000, response.rateLimit?.limit)
    }

    @Test
    fun testErrorExposesHeaders() = runTest {
        val exception = assertFailsWith<ATProtocolException> {
            proceed<JsonElement> {
                HttpResponse(
                    status = 429,
                    headers = rateLimitHeaders + mapOf("Retry-After" to listOf("30")),
                    body = """{"error":"RateLimitExceeded","message":"Rate Limit Exceeded"}""".encodeToByteArray(),
                )
            }
        }

        assertEquals(429, exception.status)
        assertEquals(rateLimitHeaders.size + 1, exception.headers.size)
        assertEquals(3000, exception.rateLimit?.limit)
        assertEquals(30, exception.rateLimit?.retryAfter)
    }

    @Test
    fun testSuccessfulResponseDecodeFailurePreservesHeaders() = runTest {
        val exception = assertFailsWith<ATProtocolException> {
            proceed<JsonElement> {
                HttpResponse(
                    status = 200,
                    headers = rateLimitHeaders,
                    body = "{invalid".encodeToByteArray(),
                )
            }
        }

        assertEquals(200, exception.status)
        assertEquals("{invalid", exception.body)
        assertEquals(rateLimitHeaders, exception.headers)
        assertEquals(3000, exception.rateLimit?.limit)
    }

    @Test
    fun testNonJsonErrorExposesHeaders() = runTest {
        val exception = assertFailsWith<ATProtocolException> {
            proceed<JsonElement> {
                HttpResponse(
                    status = 429,
                    headers = rateLimitHeaders,
                    body = "<html>Too Many Requests</html>".encodeToByteArray(),
                )
            }
        }

        assertEquals(429, exception.status)
        assertEquals("<html>Too Many Requests</html>", exception.body)
        assertNull(exception.response)
        assertEquals(rateLimitHeaders, exception.headers)
        assertEquals(3000, exception.rateLimit?.limit)
    }
}
