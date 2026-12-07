package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun RecentTrackCard(
    track: Track,
    stationId: String,
    playlists: List<Playlist>,
    defaults: Map<String, String>,
    saveStatus: SaveStatus,
    onPrepareSave: () -> Unit,
    onSave: (String, Boolean) -> Unit,
    onResetSave: () -> Unit
) {
    Card(shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (track.image != null) {
                    AsyncImage(
                        model = track.image, contentDescription = track.title,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Crop
                    )
                } else { Text("♪") }
            }
            Spacer(Modifier.height(6.dp))
            TrackInfoButtons(track = track, vertical = true)
            Spacer(Modifier.height(6.dp))
            SpotifyActions(
                track = track, stationId = stationId,
                playlists = playlists, defaults = defaults,
                saveStatus = saveStatus, playStatus = PlayStatus.Idle,
                onPrepareSave = onPrepareSave, onSave = onSave,
                onResetSave = onResetSave, onPlay = {},
                showPlayButton = false
            )
        }
    }
}