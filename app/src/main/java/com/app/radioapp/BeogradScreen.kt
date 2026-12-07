package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun BeogradScreen(viewModel: BeogradViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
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
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()

    var showRecent by remember { mutableStateOf(false) }

    val dummyTrack: Track = Track(title = "Unknown", artist = "Unknown", album = "Unknown",
        image = "https://tse1.mm.bing.net/th/id/OIP.-8teqbM-AowbMaUCr1GGlAHaHa?pid=Api",
        starts_at = null, ends_at = null, "a", "", "")

    val displayTrack = track ?: dummyTrack

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item { AppHeader(logo = "202", onBack = onBack) }

        item {
            RecognitionButton(
                status = status,
                onStart = { viewModel.startRecognition() },
                onStop = { viewModel.stopRecognition() }
            )
        }

        item {
            BeogradTrackCard(
                track = displayTrack,
                status = status,
                isAudioPlaying = isAudioPlaying,
                isAudioBuffering = isAudioBuffering,
                onToggleAudio = { viewModel.toggleAudio() },
                playlists = playlists,
                defaults = defaults,
                saveStatus = saveStatus,
                playStatus = playStatus,
                onPrepareSave = { viewModel.prepareSaveDialog() },
                onSave = { playlistId, remember -> viewModel.saveTrackToPlaylist(displayTrack, "BEOGRAD_202", playlistId, remember) },
                onResetSave = { viewModel.resetSaveStatus() },
                onPlaySpotify = { viewModel.playTrackOnSpotify(displayTrack) }
            )
        }

        item {
            LyricsPanel(
                lyrics = lyrics,
                loading = lyricsLoading,
                endsAt = displayTrack.ends_at
            )
        }

        if (recentTracks.isNotEmpty()) {
            item {
                TextButton(onClick = { showRecent = !showRecent }) {
                    Text(if (showRecent) "▲ Hide recent" else "▼ Recently played · ${recentTracks.size} tracks")
                }
            }
            if (showRecent) {
                items(recentTracks.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { t ->
                            Box(modifier = Modifier.weight(1f)) {
                                RecentTrackCard(
                                    track = t,
                                    stationId = "BEOGRAD_202",
                                    playlists = playlists,
                                    defaults = defaults,
                                    saveStatus = saveStatus,
                                    onPrepareSave = { viewModel.prepareSaveDialog() },
                                    onSave = { playlistId, remember -> viewModel.saveTrackToPlaylist(t, "BEOGRAD_202", playlistId, remember) },
                                    onResetSave = { viewModel.resetSaveStatus() }
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecognitionButton(status: BeogradViewModel.RecognitionStatus, onStart: () -> Unit, onStop: () -> Unit) {
    val label = when (status) {
        BeogradViewModel.RecognitionStatus.Idle -> "▶ Start recognition"
        BeogradViewModel.RecognitionStatus.Recognizing -> "Recognizing..."
        BeogradViewModel.RecognitionStatus.Retrying -> "Retrying..."
        BeogradViewModel.RecognitionStatus.Playing -> "● Stop"
        BeogradViewModel.RecognitionStatus.Failed -> "Recognition failed — try again"
        BeogradViewModel.RecognitionStatus.RateLimit -> "Daily limit reached"
    }
    val clickable = status == BeogradViewModel.RecognitionStatus.Idle ||
            status == BeogradViewModel.RecognitionStatus.Playing ||
            status == BeogradViewModel.RecognitionStatus.Failed

    Button(
        onClick = {
            when (status) {
                BeogradViewModel.RecognitionStatus.Idle,
                BeogradViewModel.RecognitionStatus.Failed -> onStart()
                BeogradViewModel.RecognitionStatus.Playing -> onStop()
                else -> {}
            }
        },
        enabled = clickable,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(label) }
}

@Composable
private fun BeogradTrackCard(
    track: Track,
    status: BeogradViewModel.RecognitionStatus,
    isAudioPlaying: Boolean,
    isAudioBuffering: Boolean,
    onToggleAudio: () -> Unit,
    playlists: List<Playlist>,
    defaults: Map<String, String>,
    saveStatus: SaveStatus,
    playStatus: PlayStatus,
    onPrepareSave: () -> Unit,
    onSave: (String, Boolean) -> Unit,
    onResetSave: () -> Unit,
    onPlaySpotify: () -> Unit
) {
    val label = when (status) {
        BeogradViewModel.RecognitionStatus.Recognizing -> "Recognizing..."
        BeogradViewModel.RecognitionStatus.Retrying -> "Retrying..."
        BeogradViewModel.RecognitionStatus.Idle -> "Not started"
        BeogradViewModel.RecognitionStatus.Failed -> "Recognition failed"
        BeogradViewModel.RecognitionStatus.RateLimit -> "Daily limit reached"
        BeogradViewModel.RecognitionStatus.Playing -> "Now playing"
    }

    Card(modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = !isAudioBuffering, onClick = onToggleAudio),
                contentAlignment = Alignment.Center
            ) {
                when {
                    track.image != null -> AsyncImage(
                        model = track.image, contentDescription = track.title,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                    track.track_uri == null -> Text("Not on Spotify", style = MaterialTheme.typography.labelMedium)
                    else -> Text("♪", style = MaterialTheme.typography.displayMedium)
                }

                if (isAudioBuffering) {
                    Box(
                        modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("", style = MaterialTheme.typography.displayMedium, color = Color.White.copy(alpha = 0.9f))
                    }
                } else if (!isAudioPlaying) {
                    Box(
                        modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("▶", style = MaterialTheme.typography.displayLarge, color = Color.White.copy(alpha = 0.9f))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))

            ProgressBar(startsAt = track.starts_at, endsAt = track.ends_at)
            Spacer(Modifier.height(8.dp))

            TrackInfoButtons(track = track)
            Spacer(Modifier.height(12.dp))


            if (track.album_uri != "") {
                SpotifyActions(
                    track = track, stationId = "BEOGRAD_202",
                    playlists = playlists, defaults = defaults,
                    saveStatus = saveStatus, playStatus = playStatus,
                    onPrepareSave = onPrepareSave, onSave = onSave,
                    onResetSave = onResetSave, onPlay = onPlaySpotify
                )
            }
        }
    }
}

