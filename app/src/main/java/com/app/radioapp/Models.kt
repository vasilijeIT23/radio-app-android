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
    val album_uri: String? = null
)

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

data class LinnChannel(
    val id: String,
    val name: String,
    val subtitle: String? = null,
    val emoji: String? = null,
    val stream_url: String,
    val stream_type: String? = null
)