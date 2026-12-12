package com.app.radioapp

import androidx.compose.runtime.*

/** A station whose songs are recognised while it plays (Radio Skadar, RP KFAT, ...) */
@Composable
fun StationScreen(stationId: String, viewModel: StationViewModel, onBack: () -> Unit) {
    LaunchedEffect(stationId) { viewModel.load(stationId) }

    val station by viewModel.station.collectAsState()
    val status by viewModel.status.collectAsState()
    val track by viewModel.track.collectAsState()
    val recentTracks by viewModel.recentTracks.collectAsState()
    val isAudioPlaying by viewModel.isAudioPlaying.collectAsState()
    val isAudioBuffering by viewModel.isAudioBuffering.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val defaults by viewModel.defaults.collectAsState()
    val saveStatus by viewModel.saveStatus.collectAsState()
    val playStatus by viewModel.playStatus.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val syncedLyrics by viewModel.syncedLyrics.collectAsState()
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()

    val label = when (status) {
        StationViewModel.RecognitionStatus.Recognizing -> "Recognizing..."
        StationViewModel.RecognitionStatus.Retrying    -> "Retrying..."
        StationViewModel.RecognitionStatus.Idle        -> "Tap the cover to play"
        StationViewModel.RecognitionStatus.Failed      -> "Recognition failed"
        StationViewModel.RecognitionStatus.RateLimit   -> "Daily limit reached"
        StationViewModel.RecognitionStatus.Playing     -> "Now playing"
    }

    val recognizing = status == StationViewModel.RecognitionStatus.Recognizing ||
        status == StationViewModel.RecognitionStatus.Retrying

    PlayerScreen(
        name = station?.name ?: "…",
        onBack = onBack,
        label = label,
        track = track,
        playing = isAudioPlaying,
        buffering = isAudioBuffering,
        playEnabled = station != null,
        onTogglePlay = { viewModel.toggleAudio() },
        stationId = stationId,
        recent = recentTracks,
        lyrics = lyrics,
        syncedLyrics = syncedLyrics,
        lyricsLoading = lyricsLoading,
        onRefresh = { viewModel.recognizeNow() },
        listenClock = viewModel.listenClock,
        refreshLabel = if (recognizing) "Recognizing…" else "↻ Recognize again",
        refreshEnabled = station != null && !recognizing,
        spotify = SpotifyState(
            playlists, defaults, saveStatus, playStatus,
            onPrepareSave = { viewModel.prepareSaveDialog() },
            onSave = { t, playlistId, remember -> viewModel.saveTrackToPlaylist(t, playlistId, remember) },
            onResetSave = { viewModel.resetSaveStatus() },
            onPlay = { viewModel.playTrackOnSpotify(it) }
        )
    )
}
