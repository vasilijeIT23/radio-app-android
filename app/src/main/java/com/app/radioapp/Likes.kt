package com.app.radioapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.HttpException

/**
 * The liked songs, shared by every heart and the Liked tab. The
 * server keeps them and puts each one in the Spotify playlist picked for them.
 * A like or unlike shows at once and is undone if the server can't be reached.
 */
object Likes {
    enum class Status { Idle, Loading, Ready, Error }

    var songs by mutableStateOf<List<LikedSong>>(emptyList()); private set
    var playlist by mutableStateOf<LikedPlaylist?>(null); private set
    var waiting by mutableStateOf(0); private set
    var status by mutableStateOf(Status.Idle); private set

    // Likes go on when the screen they were pressed on closes
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loading = false
    // Songs with a like or unlike on its way: another press waits for it
    private val busy = mutableSetOf<String>()

    /** Same as the server's id: the song in any letter case is one song */
    fun idOf(title: String?, artist: String?) =
        "${title.orEmpty().trim().lowercase()}|${artist.orEmpty().trim().lowercase()}"

    fun isLiked(track: Track?) =
        !track?.title.isNullOrBlank() && songs.any { it.id == idOf(track?.title, track?.artist) }

    suspend fun load() {
        if (loading) return
        loading = true
        if (status != Status.Ready) status = Status.Loading
        try {
            val r = ApiClient.api.getLikes()
            songs = r.songs; playlist = r.playlist; waiting = r.waiting
            status = Status.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (status != Status.Ready) status = Status.Error
        } finally {
            loading = false
        }
    }

    /** Asked once for the whole app; again later if it failed */
    suspend fun loadOnce() {
        if (status == Status.Idle || status == Status.Error) load()
    }

    /** Like or unlike, then say what happened in a toast */
    fun toggle(context: Context, track: Track, stationId: String?, stationName: String?) {
        val app = context.applicationContext
        val id = idOf(track.title, track.artist)
        if (!busy.add(id)) return
        scope.launch {
            try {
                say(app, toggleNow(track, stationId, stationName))
            } finally {
                busy.remove(id)
            }
        }
    }

    private suspend fun toggleNow(track: Track, stationId: String?, stationName: String?): String {
        val id = idOf(track.title, track.artist)
        val name = playlist?.name ?: "the playlist"
        val index = songs.indexOfFirst { it.id == id }

        if (index >= 0) {
            val song = songs[index]
            songs = songs.filterNot { it.id == id }
            return try {
                val r = ApiClient.api.unlikeSong(UnlikeBody(song.id))
                waiting = r.waiting
                when (r.spotify) {
                    "not_connected" -> "Removed · still in $name, Spotify isn't connected"
                    "error"         -> "Removed · still in $name, Spotify didn't answer"
                    else            -> "Removed from liked songs"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                songs = songs.toMutableList().apply { add(index.coerceAtMost(size), song) }
                "Couldn't reach the server, try again"
            }
        }

        val body = LikeBody(
            title = track.title.orEmpty(), artist = track.artist.orEmpty(), album = track.album.orEmpty(),
            image = track.image, station_id = stationId, station_name = stationName
        )
        songs = listOf(
            LikedSong(
                id = id, title = body.title, artist = body.artist, album = body.album, image = body.image,
                station_id = stationId, station_name = stationName, liked_at = System.currentTimeMillis() / 1000.0
            )
        ) + songs
        return try {
            val r = ApiClient.api.likeSong(body)
            songs = songs.map { if (it.id == id) r.song else it }
            waiting = r.waiting
            when (r.spotify) {
                "added"         -> "Liked · added to $name"
                "in_playlist"   -> "Liked · already in $name"
                "no_playlist"   -> "Liked · pick a Spotify playlist for liked songs in the Liked tab"
                "not_found"     -> "Liked · this song isn't on Spotify"
                "not_connected" -> "Liked · Spotify isn't connected, it goes in the playlist later"
                else            -> "Liked · Spotify didn't answer, it goes in the playlist later"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            songs = songs.filterNot { it.id == id }
            "Couldn't reach the server, try again"
        }
    }

    /** Pick the playlist liked songs go in; the songs liked so far are added */
    suspend fun setPlaylist(pl: Playlist): String? {
        return try {
            val r = ApiClient.api.setLikesPlaylist(LikesPlaylistBody(pl.id, pl.name))
            playlist = r.playlist; waiting = r.waiting
            load()
            when {
                r.spotify != "ok" -> "Liked songs go in ${pl.name} · Spotify didn't take them all, try again later"
                r.added > 0       -> "${plural(r.added, "liked song")} added to ${pl.name}"
                else              -> "Liked songs go in ${pl.name}"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    /** Put the songs that aren't in the playlist yet in it */
    suspend fun addWaiting(): String {
        return try {
            val r = ApiClient.api.syncLikes()
            waiting = r.waiting
            load()
            if (r.waiting > 0) "${plural(r.added, "song")} added · Spotify didn't take the rest, try again later"
            else "${plural(r.added, "song")} added to ${playlist?.name ?: "the playlist"}"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Couldn't reach the server, try again"
        }
    }

    /**
     * Play on Spotify, from the top or from one song. With no Spotify device
     * open, open the Spotify app on the song (or the playlist) instead.
     */
    fun play(context: Context, song: LikedSong?) {
        val app = context.applicationContext
        scope.launch {
            try {
                ApiClient.api.playLikes(PlayLikesBody(song?.track_uri))
                say(app, if (song != null) "Playing ${song.title} on Spotify" else "Playing liked songs on Spotify")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val code = (e as? HttpException)?.response()?.errorBody()?.string()
                    ?.let { runCatching { JSONObject(it).optString("code") }.getOrNull() }
                val link = song?.track_uri ?: playlist?.let { "spotify:playlist:${it.id}" }
                if (code == "no_device" && link != null && openSpotify(app, link)) return@launch
                say(app, PLAY_ERRORS[code] ?: "Spotify didn't answer")
            }
        }
    }

    fun say(context: Context, text: String) =
        Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
}

private val PLAY_ERRORS = mapOf(
    "not_found" to "None of these songs is on Spotify",
    "no_device" to "Open Spotify on a device first",
    "not_connected" to "Spotify isn't connected",
    "refused" to "Playing on Spotify needs Premium",
    "device_refused" to "That Spotify device refused to play",
)

fun plural(n: Int, word: String) = "$n $word${if (n == 1) "" else "s"}"

/** Opens a spotify: link in the Spotify app. False if there is no app for it. */
fun openSpotify(context: Context, uri: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: Exception) {
    false
}

private const val HEART_PATH = "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"
private const val PLAY_PATH = "M8 5.14v13.72a1 1 0 0 0 1.52.85l10.6-6.86a1 1 0 0 0 0-1.7L9.52 4.29A1 1 0 0 0 8 5.14z"
// A radio with its aerial, drawn with lines like the web's
private const val RADIO_PATH = "M5 9h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2zM6.5 13h4M6.5 17h4M7 9l11-5M18 15a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0z"

private fun icon(name: String, path: String, filled: Boolean) =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(path),
        fill = if (filled) SolidColor(Color.Black) else null,
        stroke = if (filled) null else SolidColor(Color.Black),
        strokeLineWidth = if (filled) 0f else 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

val HeartFilled = icon("HeartFilled", HEART_PATH, filled = true)
val HeartOutline = icon("HeartOutline", HEART_PATH, filled = false)
val PlayIcon = icon("Play", PLAY_PATH, filled = true)
val RadioIcon = icon("Radio", RADIO_PATH, filled = false)

/**
 * The heart: likes the song, or unlikes it if it is liked. stationId and
 * stationName say where it was heard. Outlined like the Save button, or bare.
 */
@Composable
fun LikeButton(
    track: Track?,
    stationId: String?,
    stationName: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    outlined: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    LaunchedEffect(Unit) { Likes.loadOnce() }
    val liked = Likes.isLiked(track)
    val enabled = !track?.title.isNullOrBlank()
    Box(
        modifier
            .size(size)
            .clip(ButtonShape)
            .then(if (outlined) Modifier.border(1.dp, cs.outline, ButtonShape) else Modifier)
            .clickable(enabled = enabled) { track?.let { Likes.toggle(context, it, stationId, stationName) } }
            .semantics {
                contentDescription = if (liked) "Remove from liked songs" else "Like"
                selected = liked
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (liked) HeartFilled else HeartOutline,
            contentDescription = null,
            tint = if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(size * 0.5f)
        )
    }
}
