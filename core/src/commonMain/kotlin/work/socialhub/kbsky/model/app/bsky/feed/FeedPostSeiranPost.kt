package work.socialhub.kbsky.model.app.bsky.feed


import kotlinx.serialization.Serializable
import kotlin.js.JsExport

/**
 * Seiran-specific metadata attached to app.bsky.feed.post records (seiranPost).
 * Seiran is a server that acts as both a Fediverse server and a Bluesky PDS.
 */
@Serializable
@JsExport
data class FeedPostSeiranPost(
    /** URL (or AT URI) of the counterpart post on the other protocol. */
    var counterpartPostId: String? = null,
)
