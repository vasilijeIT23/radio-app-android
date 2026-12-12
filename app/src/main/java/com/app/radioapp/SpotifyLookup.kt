package com.app.radioapp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred

/**
 * Spotify covers and links for songs the server hasn't looked up yet
 * (SomaFM's recently played). A song is asked about only when its card is
 * composed, which in a LazyColumn means when it scrolls into view.
 */
object SpotifyLookup {
    // songKey -> Spotify's answer, shared by every card
    private val found = mutableStateMapOf<String, Track>()
    // Questions on their way, so two cards for one song ask once
    private val asking = mutableMapOf<String, Deferred<Unit>>()

    suspend fun lookUp(track: Track) {
        val key = songKey(track)
        if (key in found) return
        asking[key]?.let { it.await(); return }
        val done = CompletableDeferred<Unit>()
        asking[key] = done
        try {
            val answer = orNull { ApiClient.api.lookupSpotify(track.title.orEmpty(), track.artist.orEmpty()) }
            // A login problem or an outage isn't kept: the card asks again next time
            if (answer?.spotify_status == "found" || answer?.spotify_status == "not_found") {
                found[key] = answer
            }
        } finally {
            asking.remove(key)
            done.complete(Unit)
        }
    }

    fun answerFor(track: Track): Track? = found[songKey(track)]
}

/** The song with its Spotify cover and links, looked up once it is on screen */
@Composable
fun withSpotifyLookup(track: Track): Track {
    val wanted = track.lookup_pending == true && !track.title.isNullOrBlank()
    LaunchedEffect(songKey(track), wanted) {
        if (wanted) SpotifyLookup.lookUp(track)
    }
    val answer = SpotifyLookup.answerFor(track) ?: return track
    return track.copy(
        // No cover on Spotify: keep the picture the song already has
        image = answer.image ?: track.image,
        track_uri = answer.track_uri,
        artist_uri = answer.artist_uri,
        album_uri = answer.album_uri,
        spotify_status = answer.spotify_status,
        lookup_pending = false
    )
}
