package work.socialhub.kbsky.internal.app.bsky

import io.ktor.http.URLBuilder
import work.socialhub.kbsky.ATProtocolException
import work.socialhub.kbsky.ATProtocolTypes
import work.socialhub.kbsky.BlueskyConfig
import work.socialhub.kbsky.BlueskyTypes.VideoGetJobStatus
import work.socialhub.kbsky.BlueskyTypes.VideoGetUploadLimits
import work.socialhub.kbsky.BlueskyTypes.VideoUploadVideo
import work.socialhub.kbsky.api.app.bsky.VideoResource
import work.socialhub.kbsky.api.entity.app.bsky.video.VideoGetJobStatusRequest
import work.socialhub.kbsky.api.entity.app.bsky.video.VideoGetJobStatusResponse
import work.socialhub.kbsky.api.entity.app.bsky.video.VideoGetUploadLimitsRequest
import work.socialhub.kbsky.api.entity.app.bsky.video.VideoGetUploadLimitsResponse
import work.socialhub.kbsky.api.entity.app.bsky.video.VideoUploadVideoRequest
import work.socialhub.kbsky.api.entity.app.bsky.video.VideoUploadVideoResponse
import work.socialhub.kbsky.api.entity.com.atproto.server.ServerGetServiceAuthRequest
import work.socialhub.kbsky.api.entity.share.Response
import work.socialhub.kbsky.auth.AuthProvider
import work.socialhub.kbsky.auth.BearerTokenAuthProvider
import work.socialhub.kbsky.internal.com.atproto.ServerResourceImpl
import work.socialhub.kbsky.internal.share.InternalUtility.fromJson
import work.socialhub.kbsky.internal.share.InternalUtility.httpRequest
import work.socialhub.kbsky.internal.share.InternalUtility.proceed
import work.socialhub.kbsky.internal.share.InternalUtility.xrpc
import work.socialhub.kbsky.util.MediaType
import work.socialhub.kbsky.util.toBlocking

class VideoResourceImpl(
    private val config: BlueskyConfig
) : VideoResource {

    override suspend fun getJobStatus(
        request: VideoGetJobStatusRequest
    ): Response<VideoGetJobStatusResponse> {

        // get token for video service
        val videoToken = getVideoTokenFromPds(
            config = config,
            auth = request.auth,
            aud = config.videoServiceDid,
            lxm = VideoGetJobStatus,
        )

        return proceed {
            httpRequest(config)
                .url(xrpc(config.videoServiceUri, VideoGetJobStatus))
                .header("Authorization", videoToken)
                .accept(MediaType.JSON)
                .queries(request.toMap())
                .get()
        }
    }

    override fun getJobStatusBlocking(
        request: VideoGetJobStatusRequest
    ): Response<VideoGetJobStatusResponse> = toBlocking { getJobStatus(request) }

    override suspend fun getUploadLimits(
        request: VideoGetUploadLimitsRequest
    ): Response<VideoGetUploadLimitsResponse> {

        // get token for video service
        val videoToken = getVideoTokenFromPds(
            config = config,
            auth = request.auth,
            aud = config.videoServiceDid,
            lxm = VideoGetUploadLimits,
        )

        return proceed {
            httpRequest(config)
                .url(xrpc(config.videoServiceUri, VideoGetUploadLimits))
                .header("Authorization", videoToken)
                .accept(MediaType.JSON)
                .get()
        }
    }

    override fun getUploadLimitsBlocking(
        request: VideoGetUploadLimitsRequest
    ): Response<VideoGetUploadLimitsResponse> = toBlocking { getUploadLimits(request) }

    override suspend fun uploadVideo(
        request: VideoUploadVideoRequest
    ): Response<VideoUploadVideoResponse> {


        // get token for uploadVideo
        // (note: own pds as aud, "uploadBlob" as lxm required)
        val videoToken = getVideoTokenFromPds(
            config = config,
            auth = request.auth,
            aud = request.auth.pdsDid,
            lxm = ATProtocolTypes.RepoUploadBlob,
        )

        try {
            return proceed {
                httpRequest(config)
                    .url(
                        URLBuilder(xrpc(config.videoServiceUri, VideoUploadVideo))
                            .also {
                                it.parameters.append("did", request.auth.did)
                                it.parameters.append("name", request.name)
                            }
                            .buildString()
                    )
                    .header("Authorization", videoToken)
                    .header("Content-Type", request.contentType)
                    .accept(MediaType.JSON)
                    .file(
                        key = "file",
                        fileName = request.name,
                        fileBody = request.bytes
                    )
                    .post()
            }
        } catch (e: ATProtocolException) {

            // If 409 comes in, convert to JobState.
            if (e.status == 409 && e.body != null) {
                val body = e.body
                val response = try {
                    fromJson<VideoUploadVideoResponse>(body)
                } catch (_: Exception) {
                    null
                }
                if (response != null) {
                    return Response(response, body, e.headers)
                }
            }

            throw e
        }
    }

    override fun uploadVideoBlocking(
        request: VideoUploadVideoRequest
    ): Response<VideoUploadVideoResponse> = toBlocking { uploadVideo(request) }

    private suspend fun getVideoTokenFromPds(
        config: BlueskyConfig,
        auth: AuthProvider,
        aud: String,
        lxm: String,
    ): String {

        val videoTokenResponse =
            ServerResourceImpl(config)
                .getServiceAuth(
                    ServerGetServiceAuthRequest(
                        auth = auth,
                        aud = aud,
                        lxm = lxm,
                    )
                )

        return BearerTokenAuthProvider(
            videoTokenResponse.data.token
        ).bearerToken
    }
}
