package work.socialhub.kbsky.app.bsky.feed

import work.socialhub.kbsky.api.entity.com.atproto.repo.RepoGetRecordResponse
import work.socialhub.kbsky.internal.share.InternalUtility.fromJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Tests for the seiranPost field of app.bsky.feed.post. No network required.
 */
class FeedPostSeiranPostTest {

    @Test
    fun testDecode() {
        val response = fromJson<RepoGetRecordResponse>(
            """
            {
                "uri": "at://did:plc:example/app.bsky.feed.post/3kpost",
                "cid": "bafyreipost",
                "value": {
                    "${'$'}type": "app.bsky.feed.post",
                    "text": "Hello",
                    "createdAt": "2026-11-29T00:00:00.000Z",
                    "seiranPost": {
                        "body": "Hello",
                        "language": "ja",
                        "visibility": "public",
                        "counterpartPostId": "https://seiran.org/notes/abcdef"
                    }
                }
            }
            """.trimIndent()
        )

        val post = response.value.asFeedPost
        assertNotNull(post)
        assertEquals("https://seiran.org/notes/abcdef", post.seiranPost?.counterpartPostId)
    }

    @Test
    fun testDecodeWithoutSeiranPost() {
        val response = fromJson<RepoGetRecordResponse>(
            """
            {
                "uri": "at://did:plc:example/app.bsky.feed.post/3kpost",
                "cid": "bafyreipost",
                "value": {
                    "${'$'}type": "app.bsky.feed.post",
                    "text": "Hello",
                    "createdAt": "2026-11-29T00:00:00.000Z"
                }
            }
            """.trimIndent()
        )

        val post = response.value.asFeedPost
        assertNotNull(post)
        assertNull(post.seiranPost)
    }
}
