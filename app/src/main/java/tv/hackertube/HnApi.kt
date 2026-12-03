package tv.hackertube

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class FreshFilter(val label: String, val daysBack: Long?) {
    Newest("Newest", null),
    Top7d("Top (7d)", 7),
    Top30d("Top (30d)", 30),
}

/** Direct, unauthenticated Hacker News Algolia client for fresh YouTube submissions. */
object HnApi {
    private val base = "https://hn.algolia.com/api/v1/".toHttpUrl()
    private val http = OkHttpClient.Builder().readTimeout(30, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun videos(filter: FreshFilter, page: Int, perPage: Int = 30): List<Video> {
        val endpoint = if (filter == FreshFilter.Newest) "search_by_date" else "search"
        val url = base.newBuilder().addPathSegment(endpoint).apply {
            addQueryParameter("query", "youtube.com")
            addQueryParameter("tags", "story")
            addQueryParameter("restrictSearchableAttributes", "url")
            addQueryParameter("hitsPerPage", "$perPage")
            addQueryParameter("page", "$page")
            filter.daysBack?.let { days ->
                val cutoff = System.currentTimeMillis() / 1000L - days * 86_400L
                addQueryParameter("numericFilters", "created_at_i>$cutoff,points>=3")
            }
        }.build()

        val response = json.decodeFromString(HnSearchResponse.serializer(), fetch(url))
        return response.hits.mapNotNull { hit -> hit.toVideo() }
    }

    suspend fun videoPage(video: Video): VideoPage {
        val storyId = video.hnStoryId ?: return VideoPage(video)
        val url = base.newBuilder().addPathSegment("items").addPathSegment("$storyId").build()
        val item = json.decodeFromString(HnItem.serializer(), fetch(url))
        val comments = flattenComments(item.children, storyTitle = video.title)
        val channelName = fetchOembedAuthor(video.vid)
        val enriched = if (channelName != null) {
            video.copy(channel = channelName, whyHn = video.channel)
        } else {
            video
        }
        return VideoPage(enriched, comments)
    }

    private suspend fun fetchOembedAuthor(vid: String): String? = runCatching {
        val url = "https://www.youtube.com/oembed".toHttpUrl().newBuilder()
            .addQueryParameter("url", "https://www.youtube.com/watch?v=$vid")
            .addQueryParameter("format", "json")
            .build()
        json.decodeFromString(OembedResponse.serializer(), fetch(url)).authorName?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun flattenComments(
        items: List<HnItem>,
        storyTitle: String,
        limit: Int = 40,
    ): List<Comment> {
        val out = mutableListOf<Comment>()
        fun walk(list: List<HnItem>) {
            for (item in list) {
                if (out.size >= limit) return
                val cleanText = item.text?.let(::stripHtml).orEmpty()
                val author = item.author.orEmpty()
                if (cleanText.isNotEmpty() && author.isNotEmpty()) {
                    out += Comment(
                        id = item.id,
                        author = author,
                        ym = item.createdAt?.take(10).orEmpty(),
                        story = storyTitle,
                        text = cleanText,
                    )
                }
                if (item.children.isNotEmpty()) walk(item.children)
            }
        }
        walk(items)
        return out
    }

    private suspend fun fetch(url: HttpUrl): String = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw HttpError(response.code)
            response.body.string()
        }
    }

    private fun HnHit.toVideo(): Video? {
        val vid = extractYouTubeId(url) ?: return null
        val storyId = objectId.toLongOrNull() ?: return null
        val cleanTitle = title.orEmpty().removeSuffix(" [video]").trim().ifEmpty { "YouTube Video" }
        val pts = points ?: 0
        val comments = numComments ?: 0
        val year = createdAt?.take(4).orEmpty()
        return Video(
            vid = vid,
            title = cleanTitle,
            channel = "$pts pts · $comments comment${if (comments == 1) "" else "s"}",
            published = createdAt,
            hn = HnStats(
                mentions = 1,
                recommenders = pts,
                first = year,
                last = year,
            ),
            hnStoryId = storyId,
        )
    }

    private fun stripHtml(raw: String): String =
        Html.fromHtml(raw, Html.FROM_HTML_MODE_COMPACT).toString().trim()

    companion object {
        private val ytIdRegex = Regex(
            """(?:youtube\.com/(?:watch\?(?:.*&)?v=|shorts/|live/|embed/)|youtu\.be/)([A-Za-z0-9_-]{11})""",
        )

        fun extractYouTubeId(url: String?): String? =
            url?.let { ytIdRegex.find(it)?.groupValues?.getOrNull(1) }
    }
}

@Serializable
private data class HnSearchResponse(val hits: List<HnHit> = emptyList())

@Serializable
private data class HnHit(
    @SerialName("objectID") val objectId: String = "",
    val title: String? = null,
    val url: String? = null,
    val author: String? = null,
    val points: Int? = null,
    @SerialName("num_comments") val numComments: Int? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
private data class HnItem(
    val id: Long = 0L,
    val author: String? = null,
    val text: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val children: List<HnItem> = emptyList(),
)

@Serializable
private data class OembedResponse(
    @SerialName("author_name") val authorName: String? = null,
)
