package tv.hackertube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.core.content.edit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * The videos the viewer liked, disliked, saved for later and opened, oldest first.
 * Like the website, it stays on the device and only travels to the API to shape the Home feed.
 */
class Library(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val videoCache = loadCache()

    val liked = load("liked")
    val disliked = load("disliked")
    val later = load("later")
    val seen = load("seen")
    var player by mutableStateOf(loadPlayer())
        private set

    fun togglePlayer() {
        player = when (player) {
            VideoPlayer.YouTube -> VideoPlayer.SmartTube
            VideoPlayer.SmartTube -> VideoPlayer.YouTube
        }
        prefs.edit { putString(KEY_PLAYER, player.name) }
    }

    fun like(vid: String) = vote(vid, liked, disliked)

    fun dislike(vid: String) = vote(vid, disliked, liked)

    fun toggleLater(vid: String) {
        later.toggle(vid)
        save()
    }

    fun markSeen(vid: String) {
        seen.remove(vid)
        seen.add(vid)
        if (seen.size > MAX_SEEN) seen.removeRange(0, seen.size - MAX_SEEN)
        save()
    }

    private fun vote(vid: String, list: SnapshotStateList<String>, opposite: SnapshotStateList<String>) {
        opposite.remove(vid)
        list.toggle(vid)
        save()
    }

    private fun load(key: String) = mutableStateListOf<String>().apply {
        addAll(prefs.getString(key, "").orEmpty().split(",").filter { it.isNotEmpty() })
    }

    private fun save() = prefs.edit {
        putString("liked", liked.joinToString(","))
        putString("disliked", disliked.joinToString(","))
        putString("later", later.joinToString(","))
        putString("seen", seen.joinToString(","))
    }

    private fun MutableList<String>.toggle(vid: String) {
        if (!remove(vid)) add(vid)
    }

    fun cachedVideo(vid: String): Video? = videoCache[vid]

    fun cache(video: Video) {
        if (video.hnStoryId == null) return
        videoCache.remove(video.vid)
        videoCache[video.vid] = video
        while (videoCache.size > MAX_CACHE) {
            val oldest = videoCache.keys.firstOrNull() ?: break
            videoCache.remove(oldest)
        }
        prefs.edit { putString(KEY_CACHE, json.encodeToString(ListSerializer(Video.serializer()), videoCache.values.toList())) }
    }

    private fun loadCache(): LinkedHashMap<String, Video> {
        val raw = prefs.getString(KEY_CACHE, null) ?: return LinkedHashMap()
        val list = runCatching { json.decodeFromString(ListSerializer(Video.serializer()), raw) }.getOrDefault(emptyList())
        return LinkedHashMap<String, Video>(list.size).apply {
            for (v in list) put(v.vid, v)
        }
    }

    private fun loadPlayer(): VideoPlayer {
        val saved = prefs.getString(KEY_PLAYER, null)
        return VideoPlayer.entries.firstOrNull { it.name == saved } ?: VideoPlayer.YouTube
    }

    private companion object {
        const val MAX_SEEN = 1000
        const val MAX_CACHE = 200
        const val KEY_PLAYER = "player"
        const val KEY_CACHE = "video_cache"
    }
}
