package work.socialhub.kbsky.app.bsky.feed

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import work.socialhub.kbsky.api.entity.app.bsky.feed.FeedGetPostVersionsRequest
import work.socialhub.kbsky.api.entity.app.bsky.feed.FeedGetPostVersionsResponse
import work.socialhub.kbsky.api.entity.com.atproto.repo.RepoPutRecordRequest
import work.socialhub.kbsky.auth.BearerTokenAuthProvider
import work.socialhub.kbsky.internal.share.InternalUtility.fromJson
import work.socialhub.kbsky.internal.share.InternalUtility.json
import work.socialhub.kbsky.model.app.bsky.embed.EmbedRecordView
import work.socialhub.kbsky.model.app.bsky.feed.FeedPost
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Tests for post editing (editedAt, app.bsky.feed.getPostVersions, putRecord swap). No network required.
 */
class FeedPostEditTest {

    // dummy JWT whose "sub" is did:plc:example
    private val auth = BearerTokenAuthProvider(
        "eyJhbGciOiJub25lIn0." +
                Base64.getEncoder().encodeToString("""{"sub":"did:plc:example"}""".toByteArray()) +
                ".sig"
    )

    @Test
    fun testDecodePostVersions() {
        val response = fromJson<FeedGetPostVersionsResponse>(
            """
            {
                "uri": "at://did:plc:example/app.bsky.feed.post/3kpost",
                "versions": [
                    {
                        "uri": "at://did:plc:example/app.bsky.feed.post/3kpost",
                        "cid": "bafyreiv2",
                        "author": { "did": "did:plc:example", "handle": "example.bsky.social" },
                        "record": {
                            "${'$'}type": "app.bsky.feed.post",
                            "text": "Hello (edited)",
                            "createdAt": "2026-12-01T00:00:00.000Z"
                        },
                        "embed": {
                            "${'$'}type": "app.bsky.embed.record#view",
                            "record": {
                                "${'$'}type": "app.bsky.embed.record#viewRecord",
                                "uri": "at://did:plc:other/app.bsky.feed.post/3kquoted",
                                "cid": "bafyreiquoted",
                                "author": { "did": "did:plc:other", "handle": "other.bsky.social" },
                                "value": {
                                    "${'$'}type": "app.bsky.feed.post",
                                    "text": "Quoted",
                                    "createdAt": "2026-11-30T00:00:00.000Z"
                                },
                                "indexedAt": "2026-11-30T00:00:01.000Z",
                                "editedAt": "2026-11-30T12:00:00.000Z"
                            }
                        },
                        "indexedAt": "2026-12-01T00:00:01.000Z",
                        "editedAt": "2026-12-02T00:00:00.000Z"
                    },
                    {
                        "uri": "at://did:plc:example/app.bsky.feed.post/3kpost",
                        "cid": "bafyreiv1",
                        "author": { "did": "did:plc:example", "handle": "example.bsky.social" },
                        "record": {
                            "${'$'}type": "app.bsky.feed.post",
                            "text": "Hello",
                            "createdAt": "2026-12-01T00:00:00.000Z"
                        },
                        "indexedAt": "2026-12-01T00:00:01.000Z"
                    }
                ]
            }
            """.trimIndent()
        )

        assertEquals("at://did:plc:example/app.bsky.feed.post/3kpost", response.uri)
        assertEquals(2, response.versions.size)

        val latest = response.versions[0]
        assertEquals("bafyreiv2", latest.cid)
        assertEquals("2026-12-02T00:00:00.000Z", latest.editedAt)
        assertEquals("Hello (edited)", (latest.record as FeedPost).text)

        val quoted = (latest.embed as EmbedRecordView).record?.asRecord
        assertNotNull(quoted)
        assertEquals("2026-11-30T12:00:00.000Z", quoted.editedAt)

        val original = response.versions[1]
        assertEquals("bafyreiv1", original.cid)
        assertNull(original.editedAt)
    }

    @Test
    fun testPostVersionsRequestParams() {
        val request = FeedGetPostVersionsRequest(auth).also {
            it.uri = "at://did:plc:example/app.bsky.feed.post/3kpost"
        }
        assertEquals(
            mapOf("uri" to "at://did:plc:example/app.bsky.feed.post/3kpost"),
            request.toMap(),
        )
    }

    @Test
    fun testPutRecordSwap() {
        val record = FeedPost().also {
            it.text = "Hello (edited)"
            it.createdAt = "2026-12-01T00:00:00.000Z"
        }

        val withSwap = RepoPutRecordRequest(
            auth = auth,
            repo = "did:plc:example",
            collection = "app.bsky.feed.post",
            rkey = "3kpost",
            record = record,
            swapRecord = "bafyreiv1",
            swapCommit = "bafyreicommit",
        )
        val body = json.parseToJsonElement(withSwap.toMappedJson()).jsonObject
        assertEquals("bafyreiv1", body["swapRecord"]?.jsonPrimitive?.content)
        assertEquals("bafyreicommit", body["swapCommit"]?.jsonPrimitive?.content)
        assertEquals("Hello (edited)", body["record"]?.jsonObject?.get("text")?.jsonPrimitive?.content)

        val withoutSwap = RepoPutRecordRequest(
            auth = auth,
            repo = "did:plc:example",
            collection = "app.bsky.feed.post",
            rkey = "3kpost",
            record = record,
        )
        val body2 = json.parseToJsonElement(withoutSwap.toMappedJson()).jsonObject
        assertFalse(body2.containsKey("swapRecord"))
        assertFalse(body2.containsKey("swapCommit"))
    }
}
