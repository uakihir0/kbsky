package work.socialhub.kbsky

import work.socialhub.kbsky.api.entity.share.ErrorResponse
import work.socialhub.kbsky.api.entity.share.RateLimit

data class ATProtocolException(
    override val message: String?,
    val exception: Exception?,
    val status: Int?,
    val body: String?,
    var response: ErrorResponse? = null,
    /** HTTP response headers returned by the server. */
    val headers: Map<String, List<String>> = emptyMap(),
) : RuntimeException(
    message,
    exception,
) {

    /** Parsed rate limit values from the response headers, if present. */
    val rateLimit: RateLimit?
        get() = RateLimit.from(headers)

    constructor(message: String?) : this(message, null, null, null)
    constructor(exception: Exception?) : this(null, exception, null, null)
}
