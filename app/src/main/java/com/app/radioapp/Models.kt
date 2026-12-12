package com.app.radioapp

// A station, e.g. { "id": "FIP_ROCK", "title": "FIP Rock" }
data class Station(
    val id: String,
    val title: String
)

// A track from /api/live/<station> or recently played
data class Track(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val image: String? = null,
    val starts_at: Double? = null,
    val ends_at: Double? = null,
    val track_uri: String? = null,
    val artist_uri: String? = null,
    val album_uri: String? = null,
    // found | not_found | not_connected | error — why there may be no cover or links
    val spotify_status: String? = null,
    // True when the song's end is a guess (a recognised song of unknown length)
    val estimated: Boolean? = null,
    // True when the server hasn't looked the song up on Spotify yet; the app
    // asks once the song's card is on screen (SomaFM's recently played)
    val lookup_pending: Boolean? = null
)

data class SpotifyStatusResponse(val connected: Boolean? = null)

// A Spotify playlist for the save modal
data class Playlist(
    val id: String,
    val name: String
)

data class CustomStation(
    val id: String,
    val name: String,
    val subtitle: String? = null,
    val emoji: String? = null,
    val stream_url: String,
    val chunklist_url: String? = null,
    val stream_type: String? = null
)

data class RpChannel(
    val chan: Int,
    val title: String,
    val emoji: String? = null,
    val stream_url: String
)

data class SomaChannel(
    val id: String,
    val title: String,
    val genre: String? = null,
    val genres: List<String> = emptyList(),
    val image: String? = null,
    val stream_url: String
)

data class LinnChannel(
    val id: String,
    val name: String,
    val subtitle: String? = null,
    val emoji: String? = null,
    val stream_url: String,
    val stream_type: String? = null
)
// ── Liked songs: kept by the server, also put in a Spotify playlist ─────

data class LikedSong(
    val id: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val image: String? = null,
    val track_uri: String? = null,
    val artist_uri: String? = null,
    val album_uri: String? = null,
    val duration_ms: Long? = null,
    // Where it was heard, e.g. "SOMA_groovesalad" and "SomaFM · Groove Salad"
    val station_id: String? = null,
    val station_name: String? = null,
    // Seconds since 1970
    val liked_at: Double = 0.0,
    // The Spotify playlist it is in, if any
    val in_playlist: String? = null,
    val spotify_status: String? = null,
) {
    fun asTrack() = Track(
        title = title, artist = artist, album = album, image = image,
        track_uri = track_uri, artist_uri = artist_uri, album_uri = album_uri,
        spotify_status = spotify_status
    )
}

data class LikedPlaylist(val id: String, val name: String)

data class LikesResponse(
    val playlist: LikedPlaylist? = null,
    val songs: List<LikedSong> = emptyList(),
    // Liked songs not in the playlist yet (Spotify was logged out or down)
    val waiting: Int = 0
)

// spotify: what happened in Spotify — added | in_playlist | no_playlist |
// not_found | not_connected | error (liking); removed | kept | ... (unliking)
data class LikeResult(val song: LikedSong, val spotify: String, val waiting: Int = 0)
data class UnlikeResult(val id: String, val spotify: String, val waiting: Int = 0)
data class LikesPlaylistResult(val playlist: LikedPlaylist?, val added: Int = 0, val spotify: String = "ok", val waiting: Int = 0)
data class LikesSyncResult(val added: Int = 0, val spotify: String = "ok", val waiting: Int = 0)
