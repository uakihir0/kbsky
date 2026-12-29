package work.socialhub.kbsky.com.atproto.repo

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import work.socialhub.kbsky.ATProtocolException
import work.socialhub.kbsky.api.entity.com.atproto.repo.RepoGetRawRecordResponse
import work.socialhub.kbsky.api.entity.com.atproto.repo.RepoPutRawRecordRequest
import work.socialhub.kbsky.auth.BearerTokenAuthProvider
import work.socialhub.kbsky.internal.share.InternalUtility
import work.socialhub.kbsky.internal.share.InternalUtility.fromJson
import work.socialhub.kbsky.internal.share.InternalUtility.json
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Tests for putRawRecord / getRawRecord (com.atproto.repo.putRecord / getRecord with raw JSON). No network required.
 */
class PutRawRecordTest {

    // dummy JWT whose "sub" is did:plc:example
    private val auth = BearerTokenAuthProvider(
        "eyJhbGciOiJub25lIn0." +
                Base64.getEncoder().encodeToString("""{"sub":"did:plc:example"}""".toByteArray()) +
                ".sig"
    )

    // A post record with fields unknown to FeedPost, in a non-alphabetical key order.
    private val recordJson = "{" +
            "\"text\":\"Hello (edited)\"," +
            "\"\$type\":\"app.bsky.feed.post\"," +
            "\"x.unknown.field\":{\"nested\":[1,2.5,true,null,\"s\"]}," +
            "\"langs\":[\"ja\"]," +
            "\"createdAt\":\"2026-12-01T00:00:00.000Z\"," +
            "\"unknownNumber\":12345678901234567890" +
            "}"

    @Test
    fun testRequestJsonKeepsRecordAsIs() {
        val record = json.parseToJsonElement(recordJson).jsonObject

        val request = RepoPutRawRecordRequest(
            auth = auth,
            repo = "did:plc:example",
            collection = "app.bsky.feed.post",
            rkey = "3kpost",
            record = record,
            validate = true,
            swapRecord = "bafyreiv1",
            swapCommit = "bafyreicommit",
        )

        val mapped = request.toMappedJson()

        // The record is embedded byte-for-byte (no keys added, removed or reordered).
        assertTrue(mapped.contains("\"record\":$recordJson"), mapped)

        val body = json.parseToJsonElement(mapped).jsonObject
        assertEquals(
            listOf("repo", "collection", "rkey", "validate", "record", "swapRecord", "swapCommit"),
            body.keys.toList(),
        )
        assertEquals("did:plc:example", body["repo"]?.jsonPrimitive?.content)
        assertEquals("app.bsky.feed.post", body["collection"]?.jsonPrimitive?.content)
        assertEquals("3kpost", body["rkey"]?.jsonPrimitive?.content)
        assertEquals("true", body["validate"]?.jsonPrimitive?.content)
        assertEquals("bafyreiv1", body["swapRecord"]?.jsonPrimitive?.content)
        assertEquals("bafyreicommit", body["swapCommit"]?.jsonPrimitive?.content)

        val sentRecord = body["record"]!!.jsonObject
        assertEquals(record, sentRecord)
        assertEquals(record.keys.toList(), sentRecord.keys.toList())
    }

    @Test
    fun testRequestJsonWithoutOptionalFields() {
        val record = json.parseToJsonElement("""{"foo":"bar"}""").jsonObject

        val request = RepoPutRawRecordRequest(
            auth = auth,
            repo = "did:plc:example",
            collection = "com.example.record",
            rkey = "self",
            record = record,
        )

        val body = json.parseToJsonElement(request.toMappedJson()).jsonObject
        assertEquals(listOf("repo", "collection", "rkey", "record"), body.keys.toList())
        assertFalse(body.containsKey("validate"))
        assertFalse(body.containsKey("swapRecord"))
        assertFalse(body.containsKey("swapCommit"))

        // `$type` is not added to the record.
        assertEquals("""{"foo":"bar"}""", body["record"].toString())
    }

    @Test
    fun testDecodeRawRecord() {
        val response = fromJson<RepoGetRawRecordResponse>(
            "{" +
                    "\"uri\":\"at://did:plc:example/app.bsky.feed.post/3kpost\"," +
                    "\"cid\":\"bafyreiv1\"," +
                    "\"value\":$recordJson" +
                    "}"
        )

        assertEquals("at://did:plc:example/app.bsky.feed.post/3kpost", response.uri)
        assertEquals("bafyreiv1", response.cid)
        assertEquals(json.parseToJsonElement(recordJson), response.value)
        assertEquals(recordJson, response.value.toString())

        // Round trip: the fetched record can be sent back as is.
        val request = RepoPutRawRecordRequest(
            auth = auth,
            repo = "did:plc:example",
            collection = "app.bsky.feed.post",
            rkey = "3kpost",
            record = response.value,
            swapRecord = response.cid,
        )
        assertTrue(request.toMappedJson().contains("\"record\":$recordJson"))
    }

    @Test
    fun testInvalidSwapError() {
        val e = InternalUtility.handleError(
            exception = null,
            status = 400,
            body = """{"error":"InvalidSwap","message":"Record was at bafyreiv2"}""",
        )

        assertIs<ATProtocolException>(e)
        assertEquals(400, e.status)
        assertEquals("InvalidSwap", e.response?.error)
        assertEquals("Record was at bafyreiv2", e.message)
    }
}
