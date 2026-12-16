package work.socialhub.kbsky.api.entity.app.bsky.feed


import kotlinx.serialization.Serializable
import work.socialhub.kbsky.model.app.bsky.feed.FeedDefsPostView
import kotlin.js.JsExport

@Serializable
@JsExport
data class FeedGetPostVersionsResponse(
    var uri: String = "",
    /**
     * Versions of the post, newest first.
     * Includes the current version, so an unedited post has a single entry.
     */
    var versions: List<FeedDefsPostView> = emptyList(),
)
