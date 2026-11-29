package work.socialhub.kbsky.model.app.bsky.feed


import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import work.socialhub.kbsky.BlueskyTypes
import work.socialhub.kbsky.model.app.bsky.embed.EmbedUnion
import work.socialhub.kbsky.model.app.bsky.richtext.RichtextFacet
import work.socialhub.kbsky.model.com.atproto.label.LabelDefsSelfLabels
import work.socialhub.kbsky.model.com.atproto.repo.RepoStrongRef
import work.socialhub.kbsky.model.share.RecordUnion
import kotlin.js.JsExport

@Serializable
@JsExport
data class FeedPost(
    @SerialName("\$type")
    override var type: String = TYPE,
    var text: String? = null,
    var langs: List<String>? = null,
    var labels: LabelDefsSelfLabels? = null,
    var facets: List<RichtextFacet>? = null,
    var reply: FeedPostReplyRef? = null,
    var embed: EmbedUnion? = null,
    var createdAt: String? = null,
    var via: String? = null,
    @SerialName("uk.skyblur.post.uri")
    var skyblurPostUri: String? = null,
    var bridgyOriginalText: String? = null,
    var bridgyOriginalUrl: String? = null,
    /** Reference to the long-form article of mochott (site.mochott.article). */
    @SerialName("site.mochott.longPost")
    var mochottLongPost: RepoStrongRef? = null,
    /** Seiran-specific metadata that links the post to its Fediverse counterpart. */
    var seiranPost: FeedPostSeiranPost? = null,
) : RecordUnion() {
    companion object {
        const val TYPE = BlueskyTypes.FeedPost
    }
}
