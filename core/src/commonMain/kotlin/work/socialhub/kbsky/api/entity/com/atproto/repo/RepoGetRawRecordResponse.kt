package work.socialhub.kbsky.api.entity.com.atproto.repo


import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.js.JsExport

/**
 * Response of com.atproto.repo.getRecord with the record as raw JSON.
 * Unlike [RepoGetRecordResponse], all fields of the record (including ones unknown to this library) are kept.
 */
@Serializable
@JsExport
data class RepoGetRawRecordResponse(
    var uri: String = "",
    var cid: String? = null,
    /** The record (with `$type`) as returned by the server. */
    var value: JsonObject,
)
