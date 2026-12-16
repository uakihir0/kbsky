package work.socialhub.kbsky.api.entity.com.atproto.repo


import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import work.socialhub.kbsky.api.entity.share.AuthRequest
import work.socialhub.kbsky.auth.AuthProvider
import work.socialhub.kbsky.internal.share.InternalUtility
import kotlin.js.JsExport

/**
 * Request for com.atproto.repo.putRecord with a raw JSON record.
 *
 * Unlike [RepoPutRecordRequest], the record is sent exactly as given
 * (no fields are added, removed or reordered, and `$type` is not added).
 * Use this to rewrite a record fetched with getRawRecord without dropping
 * fields unknown to this library (e.g. when editing a post).
 */
@JsExport
data class RepoPutRawRecordRequest(
    override val auth: AuthProvider,
    /** The handle or DID of the repo. */
    var repo: String,
    /** The NSID of the record collection. */
    var collection: String,
    /** The key of the record. */
    var rkey: String,
    /** The record to put (with `$type`). Sent as is. */
    var record: JsonObject,
    /** Validate the record? */
    var validate: Boolean? = null,
    /** Compare and swap with the previous record by CID. */
    var swapRecord: String? = null,
    /** Compare and swap with the previous commit by CID. */
    var swapCommit: String? = null,
) : AuthRequest(auth) {

    fun toJsonObject(): JsonObject {
        return buildJsonObject {
            put("repo", JsonPrimitive(repo))
            put("collection", JsonPrimitive(collection))
            put("rkey", JsonPrimitive(rkey))
            validate?.let { put("validate", JsonPrimitive(it)) }
            put("record", record)
            swapRecord?.let { put("swapRecord", JsonPrimitive(it)) }
            swapCommit?.let { put("swapCommit", JsonPrimitive(it)) }
        }
    }

    fun toMappedJson(): String {
        return InternalUtility.json.encodeToString(
            JsonObject.serializer(),
            toJsonObject(),
        )
    }
}
