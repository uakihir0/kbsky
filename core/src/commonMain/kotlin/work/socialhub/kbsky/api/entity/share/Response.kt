package work.socialhub.kbsky.api.entity.share


import kotlin.js.JsExport

/**
 * @author uakihir0
 */
@JsExport
data class Response<T>(
    val data: T,
    val json: String,
    /** HTTP response headers returned by the server. */
    val headers: Map<String, List<String>> = emptyMap(),
) {

    /** Parsed rate limit values from the response headers, if present. */
    val rateLimit: RateLimit?
        get() = RateLimit.from(headers)
}

@JsExport
data class ResponseUnit(
    val json: String,
    /** HTTP response headers returned by the server. */
    val headers: Map<String, List<String>> = emptyMap(),
) {

    /** Parsed rate limit values from the response headers, if present. */
    val rateLimit: RateLimit?
        get() = RateLimit.from(headers)
}
