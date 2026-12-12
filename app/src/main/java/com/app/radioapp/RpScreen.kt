package com.app.radioapp

import androidx.compose.runtime.*

@Composable
fun RpScreen(viewModel: RpViewModel, onBack: () -> Unit) {
    val channels by viewModel.channels.collectAsState()
    val currentChan by viewModel.currentChan.collectAsState()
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

    PlayerScreen(
        name = "RP",
        onBack = onBack,
        label = liveLabel(loading, track),
        track = track,
        playing = isPlaying,
        onTogglePlay = { viewModel.togglePlayback() },
        stationId = "RP_$currentChan",
        recent = recentTracks,
        lyrics = lyrics,
        syncedLyrics = syncedLyrics,
        lyricsLoading = lyricsLoading,
        onRefresh = { viewModel.refreshNow() },
        listenClock = viewModel.listenClock,
        refreshLabel = "↻ Refresh",
        // RP channels reuse the station row: map each onto the Station model
        channels = ChannelRowState(
            stations = channels.map { Station(id = it.chan.toString(), title = it.title) },
            selected = currentChan.toString(),
            lastPlayed = lastPlayed,
            onSelect = { id -> id.toIntOrNull()?.let { viewModel.selectChannel(it) } }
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
