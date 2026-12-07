package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun NowPlayingCard(
    track: Track?,
    loading: Boolean,
    modifier: Modifier = Modifier,
    isPlaying: Boolean,
    onTogglePlayback: () -> Unit,
    stationId: String,
    playlists: List<Playlist>,
    defaults: Map<String, String>,
    saveStatus: SaveStatus,
    playStatus: PlayStatus,
    onPrepareSave: () -> Unit,
    onSave: (String, Boolean) -> Unit,
    onResetSave: () -> Unit,
    onPlay: () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onTogglePlayback),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !loading && track?.image != null -> AsyncImage(
                        model = track.image,
                        contentDescription = track.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    !loading && track != null && track.track_uri == null -> Text(
                        "Not on Spotify",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> Text("♪", style = MaterialTheme.typography.displayMedium)
                }

                if (!isPlaying) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "▶",
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                "Now playing",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))

            if (track != null) {
                ProgressBar(startsAt = track.starts_at, endsAt = track.ends_at)
                Spacer(Modifier.height(8.dp))
                TrackInfoButtons(track = track)
            } else {
                Text(
                    if (loading) "Loading..." else "Nothing playing",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (track != null) {
                Spacer(Modifier.height(12.dp))
                SpotifyActions(
                    track = track,
                    stationId = stationId,
                    playlists = playlists,
                    defaults = defaults,
                    saveStatus = saveStatus,
                    playStatus = playStatus,
                    onPrepareSave = onPrepareSave,
                    onSave = onSave,
                    onResetSave = onResetSave,
                    onPlay = onPlay
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}