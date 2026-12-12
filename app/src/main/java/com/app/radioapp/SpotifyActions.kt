package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * Save to Spotify. The window remembers the song it was opened for: the radio
 * moves on while it is open, and the song being saved must not change.
 */
@Composable
fun SaveButton(
    track: Track?,
    stationId: String,
    playlists: List<Playlist>,
    defaults: Map<String, String>,
    saveStatus: SaveStatus,
    onPrepareSave: () -> Unit,
    onSave: (track: Track, playlistId: String, remember: Boolean) -> Unit,
    onResetSave: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 40.dp,
) {
    var saving by remember { mutableStateOf<Track?>(null) }

    LaunchedEffect(saveStatus, saving) {
        if (saving != null && saveStatus == SaveStatus.Saved) {
            delay(1500)
            saving = null
            onResetSave()
        }
    }

    ActionButton(
        "Save to Spotify",
        onClick = { onResetSave(); onPrepareSave(); saving = track },
        enabled = track != null,
        height = height,
        modifier = modifier
    )

    saving?.let { song ->
        SaveSheet(
            track = song,
            playlists = playlists,
            initialSelected = defaults[stationId],
            saveStatus = saveStatus,
            onSave = { playlistId, remember -> onSave(song, playlistId, remember) },
            onDismiss = { saving = null; onResetSave() }
        )
    }
}

@Composable
fun PlayOnSpotifyButton(
    track: Track?,
    playStatus: PlayStatus,
    onPlay: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    ActionButton(
        when (playStatus) {
            PlayStatus.Loading -> "..."
            PlayStatus.Playing -> "▶ Playing"
            PlayStatus.Error   -> "No device"
            else               -> "▶ Play on Spotify"
        },
        onClick = { track?.let(onPlay) },
        enabled = track != null && playStatus != PlayStatus.Loading,
        filled = true,
        modifier = modifier
    )
}

/** The old pair, kept for screens that still use it */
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
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SaveButton(
            track, stationId, playlists, defaults, saveStatus, onPrepareSave,
            onSave = { _, playlistId, remember -> onSave(playlistId, remember) },
            onResetSave = onResetSave,
            modifier = Modifier.weight(1f)
        )
        if (showPlayButton) {
            PlayOnSpotifyButton(track, playStatus, { onPlay() }, Modifier.weight(1f))
        }
    }
}

/**
 * Slides up from the bottom, like the web app's phone view, with the same
 * colours and controls as the app's old save dialog.
 */
@Composable
private fun SaveSheet(
    track: Track,
    playlists: List<Playlist>,
    initialSelected: String?,
    saveStatus: SaveStatus,
    onSave: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var picked by remember { mutableStateOf<String?>(null) }
    var remember by remember { mutableStateOf(false) }
    // The default can arrive after the window opened; a pick by hand wins
    val selected = picked ?: initialSelected

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(cs.surfaceContainerHigh)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { }
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)
            ) {
                Text("Save to playlist", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                Spacer(Modifier.height(16.dp))
                Text(
                    "${track.artist} — ${track.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { picked = pl.id }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = pl.id == selected, onClick = { picked = pl.id })
                            Spacer(Modifier.width(8.dp))
                            Text(pl.name, color = cs.onSurfaceVariant)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = remember, onCheckedChange = { remember = it })
                    Spacer(Modifier.width(4.dp))
                    Text("Set as default for this station", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                when (saveStatus) {
                    SaveStatus.NotFound -> Text("This song isn't on Spotify, so it wasn't saved.", color = cs.error)
                    SaveStatus.Error    -> Text("Something went wrong. Try again.", color = cs.error)
                    else -> {}
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(
                        onClick = { selected?.let { onSave(it, remember) } },
                        enabled = selected != null && saveStatus != SaveStatus.Saving && saveStatus != SaveStatus.Saved
                    ) {
                        Text(
                            when (saveStatus) {
                                SaveStatus.Saving -> "Saving..."
                                SaveStatus.Saved  -> "Saved ✓"
                                else              -> "Save"
                            }
                        )
                    }
                }
            }
        }
    }
}
