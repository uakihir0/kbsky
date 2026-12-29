package work.socialhub.kbsky.internal.share

import io.ktor.http.HttpMethod.Companion.Get
import io.ktor.http.HttpMethod.Companion.Post
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import work.socialhub.kbsky.ATProtocolConfig
import work.socialhub.kbsky.ATProtocolException
import work.socialhub.kbsky.NetworkConfig
import work.socialhub.kbsky.api.entity.share.ErrorResponse
import work.socialhub.kbsky.api.entity.share.Response
import work.socialhub.kbsky.api.entity.share.ResponseUnit
import work.socialhub.kbsky.auth.AuthProvider
import work.socialhub.kbsky.util.DateFormatter
import work.socialhub.kbsky.util.json.AnySerializer
import work.socialhub.khttpclient.HttpRequest
import work.socialhub.khttpclient.HttpResponse

/**
 * @author uakihir0
 */
object InternalUtility {

    val json = Json {
        explicitNulls = false
        encodeDefaults = true
        ignoreUnknownKeys = true
        serializersModule = SerializersModule {
            contextual(Any::class, AnySerializer)
        }
    }

    inline fun <reified T> toJson(obj: T): String {
        return json.encodeToString(obj)
    }

    inline fun <reified T> fromJson(obj: String): T {
        return json.decodeFromString(obj)
    }

    val dateFormat = DateFormatter(
        format = "yyyy-MM-ddTHH:mm:ss.SSSZ",
        timezone = TimeZone.UTC,
    )

    suspend fun proceedUnit(function: suspend () -> HttpResponse): ResponseUnit {
        try {
            val response: HttpResponse = function()
            if (response.status in 200..299) {
                return ResponseUnit(
                    json = "",
                    headers = response.headers,
                )
            }

            throw handleError(
                exception = null,
                status = response.status,
                body = response.stringBody,
                headers = response.headers,
            )
        } catch (e: Exception) {
            throw handleError(e)
        }
    }

    suspend inline fun <reified T> proceed(crossinline function: suspend () -> HttpResponse): Response<T> {
        val response: HttpResponse = try {
            function()
        } catch (e: Exception) {
            throw handleError(e)
        }

        if (response.status in 200..299) {
            val data: T = try {
                response.typedBody(json)
            } catch (e: Exception) {
                throw handleError(
                    exception = e,
                    status = response.status,
                    body = response.stringBody,
                    headers = response.headers,
                )
            }
            return Response(
                data = data,
                json = response.stringBody,
                headers = response.headers,
            )
        }

        throw handleError(
            exception = null,
            status = response.status,
            body = response.stringBody,
            headers = response.headers,
        )
    }

    fun xrpc(config: ATProtocolConfig, path: String? = null): String {
        return xrpc(config.pdsUri, path)
    }

    fun xrpc(uri: String, path: String? = null): String {
        var url = uri
        if (!uri.endsWith("/")) {
            url += "/"
        }
        url += "xrpc/"
        if (path != null) {
            url += path
        }
        return url
    }

    fun handleError(
        exception: Exception?,
        status: Int? = null,
        body: String? = null,
        headers: Map<String, List<String>> = emptyMap(),
    ): RuntimeException {

        // ATProtocolException is already handled.
        if (exception is ATProtocolException) {
            return exception
        }

        if (body != null) {
            val response = try {
                fromJson<ErrorResponse>(body)
            } catch (_: Exception) {
                null
            }
            return ATProtocolException(
                message = response?.messageForDisplay() ?: body,
                exception = exception,
                status = status,
                body = body,
                response = response,
                headers = headers,
            )
        }

        return ATProtocolException(
            message = null,
            exception = exception,
            status = status,
            body = null,
            headers = headers,
        )
    }

    fun httpRequest(config: ATProtocolConfig): HttpRequest {
        return HttpRequest().also {
            it.skipSSLValidation(config.skipSSLValidation)
        }
    }

    suspend fun HttpRequest.getWithAuth(
        auth: AuthProvider
    ): HttpResponse {
        addContentLabelersHeader(auth.acceptLabelers)
        addAppViewProxyHeader()
        // TODO timeout setting

        val method = Get.value
        auth.beforeRequestHook(method, this)
        val first = this.get()
        if (!auth.afterRequestHook(method, this, first))
            return first

        auth.beforeRequestHook(method, this)
        val second = this.get()
        auth.afterRequestHook(method, this, second)
        return second
    }

    suspend fun HttpRequest.postWithAuth(
        auth: AuthProvider
    ): HttpResponse {
        addContentLabelersHeader(auth.acceptLabelers)
        addAppViewProxyHeader()
        // TODO timeout setting

        val method = Post.value
        auth.beforeRequestHook(method, this)
        val first = this.post()
        if (!auth.afterRequestHook(method, this, first))
            return first

        auth.beforeRequestHook(method, this)
        val second = this.post()
        auth.afterRequestHook(method, this, second)
        return second
    }

    private fun HttpRequest.addContentLabelersHeader(acceptLabelers: List<String>) {

        if (acceptLabelers.isNotEmpty()) {
            val labelers = acceptLabelers.joinToString(", ")
            this.header("atproto-accept-labelers", labelers)
        }
    }

    /**
     * Service that `app.bsky.*` requests are proxied to (the Bluesky AppView).
     */
    const val BSKY_APPVIEW_PROXY = "did:web:api.bsky.app#bsky_appview"

    /**
     * Add the `atproto-proxy` header to `app.bsky.*` requests.
     *
     * The reference PDS forwards `app.bsky.*` requests to its configured AppView
     * when the header is absent, but some other PDS implementations
     * (e.g. Tranquil PDS) reject them with 501 MethodNotImplemented.
     * A header that is already set (e.g. by XrpcQueryRequest.proxy) is kept.
     */
    private fun HttpRequest.addAppViewProxyHeader() {

        val isAppBskyMethod = url?.contains("/xrpc/app.bsky.") == true
        if (!isAppBskyMethod) {
            return
        }

        val hasProxyHeader = header.keys.any { it.equals("atproto-proxy", ignoreCase = true) }
        if (!hasProxyHeader) {
            this.header("atproto-proxy", BSKY_APPVIEW_PROXY)
        }
    }

    fun HttpRequest.setTimeouts(config: NetworkConfig) = also {

        this.requestTimeoutMillis = config.requestTimeoutMillis
        this.connectTimeoutMillis = config.connectTimeoutMillis
        this.socketTimeoutMillis = config.socketTimeoutMillis
    }
}
