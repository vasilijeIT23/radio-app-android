package com.app.radioapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun SpotifyActions(
    track: Track,
    stationId: String,
    playlists: List<Playlist>,
    defaults: Map<String, String>,
    saveStatus: SaveStatus,
    playStatus: PlayStatus,
    onPrepareSave: () -> Unit,
    onSave: (playlistId: String, remember: Boolean) -> Unit,
    onResetSave: () -> Unit,
    onPlay: () -> Unit,
    showPlayButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(saveStatus) {
        if (saveStatus == SaveStatus.Saved) {
            delay(1500)
            showDialog = false
            onResetSave()
        }
    }

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onPrepareSave(); showDialog = true }) {
            Text("Save to Spotify")
        }
        if (showPlayButton) {
            Button(onClick = onPlay, enabled = playStatus != PlayStatus.Loading) {
                Text(
                    when (playStatus) {
                        PlayStatus.Loading -> "..."
                        PlayStatus.Playing -> "▶ Playing"
                        PlayStatus.Error -> "No device"
                        else -> "▶ Play on Spotify"
                    }
                )
            }
        }
    }


    if (showDialog) {
        SaveDialog(
            track = track,
            playlists = playlists,
            initialSelected = defaults[stationId],
            saveStatus = saveStatus,
            onSave = onSave,
            onDismiss = { showDialog = false; onResetSave() }
        )
    }
}

@Composable
private fun SaveDialog(
    track: Track,
    playlists: List<Playlist>,
    initialSelected: String?,
    saveStatus: SaveStatus,
    onSave: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(initialSelected) }
    var remember by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to playlist") },
        text = {
            Column {
                Text("${track.artist} — ${track.title}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                    items(playlists) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = pl.id }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = pl.id == selected, onClick = { selected = pl.id })
                            Spacer(Modifier.width(8.dp))
                            Text(pl.name)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = remember, onCheckedChange = { remember = it })
                    Spacer(Modifier.width(4.dp))
                    Text("Set as default for this station", style = MaterialTheme.typography.bodySmall)
                }
                if (saveStatus == SaveStatus.Error) {
                    Text("Something went wrong. Try again.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selected?.let { onSave(it, remember) } },
                enabled = selected != null && saveStatus != SaveStatus.Saving
            ) {
                Text(
                    when (saveStatus) {
                        SaveStatus.Saving -> "Saving..."
                        SaveStatus.Saved -> "Saved ✓"
                        else -> "Save"
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}