package com.app.radioapp

import androidx.compose.runtime.*

private val GENRE_LABELS = mapOf("hiphop" to "Hip-hop", "bossanova" to "Bossa nova")

fun genreLabel(genre: String): String = GENRE_LABELS[genre] ?: genre.replaceFirstChar { it.uppercase() }

/** The genres of the stations, the ones with most stations first */
fun genresOf(channels: List<SomaChannel>): List<String> = channels
    .flatMap { it.genres }
    .groupingBy { it }.eachCount()
    .entries
    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    .map { it.key }

@Composable
fun SomaScreen(viewModel: SomaViewModel, onBack: () -> Unit) {
    val channels by viewModel.channels.collectAsState()
    val currentId by viewModel.currentId.collectAsState()
    val picked by viewModel.genre.collectAsState()
    val track by viewModel.track.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val lastPlayed by viewModel.lastPlayed.collectAsState()
    val recentTracks by viewModel.recentTracks.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val defaults by viewModel.defaults.collectAsState()
    val saveStatus by viewModel.saveStatus.collectAsState()
    val playStatus by viewModel.playStatus.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val syncedLyrics by viewModel.syncedLyrics.collectAsState()
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()

    val genres = remember(channels) { genresOf(channels) }
    // A genre remembered from before that no station has any more means all
    val genre = picked?.takeIf { it in genres }
    val shown = if (genre == null) channels else channels.filter { genre in it.genres }

    PlayerScreen(
        name = "SomaFM",
        onBack = onBack,
        label = liveLabel(loading, track),
        track = track,
        playing = isPlaying,
        onTogglePlay = { viewModel.togglePlayback() },
        stationId = "SOMA_$currentId",
        recent = recentTracks,
        lyrics = lyrics,
        syncedLyrics = syncedLyrics,
        lyricsLoading = lyricsLoading,
        onRefresh = { viewModel.refreshNow() },
        listenClock = viewModel.listenClock,
        refreshLabel = "↻ Refresh",
        channels = ChannelRowState(
            stations = shown.map { Station(id = it.id, title = it.title) },
            selected = currentId,
            lastPlayed = lastPlayed,
            onSelect = { viewModel.selectChannel(it) }
        ),
        filter = if (genres.isEmpty()) null else FilterRowState(
            options = listOf(null to "All") + genres.map { it to genreLabel(it) },
            selected = genre,
            onSelect = { viewModel.selectGenre(it) }
        ),
        spotify = SpotifyState(
            playlists, defaults, saveStatus, playStatus,
            onPrepareSave = { viewModel.prepareSaveDialog() },
            onSave = { t, playlistId, remember -> viewModel.saveTrackToPlaylist(t, playlistId, remember) },
            onResetSave = { viewModel.resetSaveStatus() },
            onPlay = { viewModel.playTrackOnSpotify(it) }
        )
    )
}
