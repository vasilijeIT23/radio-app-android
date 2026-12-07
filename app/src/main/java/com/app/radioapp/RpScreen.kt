package com.app.radioapp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun RpScreen(viewModel: RpViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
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
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()

    var showRecent by remember { mutableStateOf(false) }
    val stationId = "RP_$currentChan"

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item { AppHeader(logo = "RP", onBack = onBack) }

        item {
            // RP channels reuse the FIP station chips — same shape, so map
            // each channel onto the Station model StationList expects.
            StationList(
                stations = channels.map { Station(id = it.chan.toString(), title = it.title) },
                selected = currentChan.toString(),
                lastPlayed = lastPlayed,
                onSelect = { id ->
                    id.toIntOrNull()?.let { viewModel.selectChannel(it) }
                    showRecent = false
                }
            )
        }

        item {
            NowPlayingCard(
                track = track,
                loading = loading,
                isPlaying = isPlaying,
                onTogglePlayback = { viewModel.togglePlayback() },
                stationId = stationId,
                playlists = playlists,
                defaults = defaults,
                saveStatus = saveStatus,
                playStatus = playStatus,
                onPrepareSave = { viewModel.prepareSaveDialog() },
                onSave = { playlistId, remember ->
                    track?.let { viewModel.saveTrackToPlaylist(it, playlistId, remember) }
                },
                onResetSave = { viewModel.resetSaveStatus() },
                onPlay = { track?.let { viewModel.playTrackOnSpotify(it) } }
            )
        }

        item {
            LyricsPanel(
                lyrics = lyrics,
                loading = lyricsLoading,
                endsAt = track?.ends_at
            )
        }

        item {
            TextButton(onClick = { showRecent = !showRecent }) {
                Text(if (showRecent) "▲ Hide recent" else "▼ Recently played")
            }
        }

        if (showRecent) {
            if (recentTracks.isEmpty()) {
                item {
                    Text(
                        "No recent tracks found.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                items(recentTracks.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { t ->
                            Box(modifier = Modifier.weight(1f)) {
                                RecentTrackCard(
                                    track = t,
                                    stationId = stationId,
                                    playlists = playlists,
                                    defaults = defaults,
                                    saveStatus = saveStatus,
                                    onPrepareSave = { viewModel.prepareSaveDialog() },
                                    onSave = { playlistId, remember ->
                                        viewModel.saveTrackToPlaylist(t, playlistId, remember)
                                    },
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