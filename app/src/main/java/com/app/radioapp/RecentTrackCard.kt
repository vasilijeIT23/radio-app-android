package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RecentTrackCard(
    track: Track,
    stationId: String,
    playlists: List<Playlist>,
    defaults: Map<String, String>,
    saveStatus: SaveStatus,
    onPrepareSave: () -> Unit,
    onSave: (String, Boolean) -> Unit,
    onResetSave: () -> Unit,
    // The card's own colour. Only this changes in the Recently played panel,
    // where it is see-through; everything on the card keeps its colours.
    background: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    // Where it was heard, kept with the song if it is liked
    stationName: String? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(ButtonShape)
            .background(background)
    ) {
        Cover(track, Modifier.fillMaxWidth().aspectRatio(1f), noteSize = 32.sp)
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            TrackInfoButtons(track = track, vertical = true, small = true)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SaveButton(
                    track = track, stationId = stationId,
                    playlists = playlists, defaults = defaults, saveStatus = saveStatus,
                    onPrepareSave = onPrepareSave,
                    onSave = { _, playlistId, remember -> onSave(playlistId, remember) },
                    onResetSave = onResetSave,
                    height = 36.dp,
                    modifier = Modifier.weight(1f)
                )
                LikeButton(track, stationId, stationName, size = 36.dp)
            }
        }
    }
}
