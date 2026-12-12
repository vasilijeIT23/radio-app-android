package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// The station screen: header and stations on top, then the cover (tap it to
// start or stop), the Spotify buttons and the lyrics, which scroll with the
// page. Docked at the bottom: the progress bar as its top edge, play/stop and
// recognise-again buttons, and what is playing. Recently played opens from a
// tab on the right edge.
// Every part has a fixed size, so nothing moves when the song changes.

private val DockHeight = 124.dp  // 4 line + 10 + 44 buttons + 8 + 48 names + 10
private val StationsHeight = 72.dp
private val ButtonsHeight = 40.dp
private val Gap = 12.dp

/** Stations to pick from, if the screen has more than one */
data class ChannelRowState(
    val stations: List<Station>,
    val selected: String,
    val lastPlayed: Map<String, Track>,
    val onSelect: (String) -> Unit,
)

data class SpotifyState(
    val playlists: List<Playlist>,
    val defaults: Map<String, String>,
    val saveStatus: SaveStatus,
    val playStatus: PlayStatus,
    val onPrepareSave: () -> Unit,
    val onSave: (Track, String, Boolean) -> Unit,
    val onResetSave: () -> Unit,
    val onPlay: (Track) -> Unit,
)

@Composable
fun PlayerScreen(
    name: String,
    onBack: () -> Unit,
    label: String,
    track: Track?,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    stationId: String,
    recent: List<Track>,
    spotify: SpotifyState,
    lyrics: String?,
    syncedLyrics: String?,
    lyricsLoading: Boolean,
    // Recognise the song again (recognition stations) or ask for it again (others)
    onRefresh: () -> Unit,
    refreshLabel: String,
    refreshEnabled: Boolean = true,
    channels: ChannelRowState? = null,
    // Buttons above the stations that narrow them (SomaFM's genres)
    filter: FilterRowState? = null,
    buffering: Boolean = false,
    playEnabled: Boolean = true,
    // Where in the song you are, for timed lyrics; null follows the station's clock
    listenClock: ListenClock? = null,
) {
    val cs = MaterialTheme.colorScheme
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val stationName = stationNameOf(name, channels)

    // Save and Play side by side, then the heart
    @Composable
    fun actions() = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SaveButton(
            track, stationId, spotify.playlists, spotify.defaults, spotify.saveStatus,
            spotify.onPrepareSave, spotify.onSave, spotify.onResetSave, Modifier.weight(1f),
            height = ButtonsHeight
        )
        PlayOnSpotifyButton(track, spotify.playStatus, spotify.onPlay, Modifier.weight(1f))
        LikeButton(track, stationId, stationName, size = ButtonsHeight)
    }

    @Composable
    fun nowLabel() = Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1)

    @Composable
    fun cover(modifier: Modifier) = PlayableCover(track, playing, buffering, playEnabled, onTogglePlay, modifier)

    // Square play/stop on the left, recognise again on the right
    @Composable
    fun controlRow(showLabel: Boolean) = Row(
        Modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PlaySquare(playing, buffering, playEnabled, onTogglePlay)
        Box(Modifier.weight(1f)) { if (showLabel) nowLabel() }
        ActionButton(refreshLabel, onRefresh, enabled = refreshEnabled, height = 44.dp, modifier = Modifier.width(160.dp))
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
    ) {
        val screenHeight = maxHeight
        val screenWidth = maxWidth
        // A short screen (a phone held sideways) has no room for a dock
        val docked = maxHeight >= 480.dp
        val dock = DockHeight + navBottom
        val filterSpace = if (filter != null) FilterRowHeight + Gap else 0.dp
        val coverSize = (maxHeight - HeaderHeight - filterSpace - StationsHeight - ButtonsHeight - dock - Gap * 4)
            .coerceIn(140.dp, maxWidth - 32.dp)

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                bottom = if (docked) dock + 14.dp else 16.dp + navBottom
            ),
            verticalArrangement = Arrangement.spacedBy(Gap)
        ) {
            item { AppHeader(name, onBack, logoAtEnd = true) }

            if (filter != null) {
                item { FilterRow(filter) }
            }

            if (channels != null) {
                item {
                    // A new row for each filter, so it opens on the station playing
                    key(filter?.selected) {
                        StationList(channels.stations, channels.selected, channels.lastPlayed, channels.onSelect)
                    }
                }
            }

            if (docked) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        cover(Modifier.size(coverSize))
                    }
                }
            } else {
                item {
                    // No dock: the controls and what is playing sit beside the cover
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cover(Modifier.size(196.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ProgressBar(track?.starts_at, track?.ends_at)
                            controlRow(showLabel = true)
                            TrackInfoButtons(track, vertical = true, small = true)
                        }
                    }
                }
            }

            item { actions() }

            // Always open: scroll down to read them. Half the screen tall,
            // and the lyrics scroll inside it.
            item {
                key(songKey(track)) {
                    LyricsBox(
                        track != null, lyrics, syncedLyrics, lyricsLoading, track?.starts_at, listenClock,
                        Modifier
                            .fillMaxWidth()
                            .height(screenHeight * 0.5f)
                            .clip(ButtonShape)
                            .background(cs.surface)
                    )
                }
            }
        }

        if (docked) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(dock)
                    .background(cs.surfaceContainerHighest)
            ) {
                // The progress bar is the dock's top edge, from side to side
                ProgressBar(track?.starts_at, track?.ends_at, line = true)
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp + navBottom),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    controlRow(showLabel = true)
                    TrackInfoButtons(track)
                }
            }
        }

        RecentSidebar(
            tracks = recent,
            stationId = stationId,
            stationName = stationName,
            spotify = spotify,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            bottomInset = navBottom,
            // Below the stations (and genres), so it doesn't cover the arrow
            // that slides them, and above the dock
            tabTop = HeaderHeight + filterSpace + (if (channels != null) StationsHeight + Gap else 0.dp) + Gap,
            tabBottom = if (docked) DockHeight + Gap else Gap,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * The cover, which is also the play button: tap to start or stop. While
 * stopped it is dimmed with a ▶ on it, as the app always showed.
 */
@Composable
private fun PlayableCover(
    track: Track?,
    playing: Boolean,
    buffering: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .clip(ButtonShape)
            .clickable(
                enabled = enabled && !buffering,
                onClickLabel = if (playing) "Stop" else "Play",
                onClick = onToggle
            )
            .semantics { contentDescription = if (playing) "Playing. Tap to stop" else "Stopped. Tap to play" }
    ) {
        Cover(track, Modifier.fillMaxSize())
        when {
            buffering -> Box(
                Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White.copy(alpha = 0.9f))
            }
            !playing -> Box(
                Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Text("▶", style = MaterialTheme.typography.displayLarge, color = Color.White.copy(alpha = 0.9f))
            }
        }
    }
}

/**
 * Where a song was heard, for the Liked songs list: "SomaFM · Groove Salad",
 * or just the channel when its name says the radio already ("FIP Rock")
 */
fun stationNameOf(name: String, channels: ChannelRowState?): String {
    val channel = channels?.stations?.find { it.id == channels.selected }?.title ?: return name
    return if (channel.contains(name, ignoreCase = true)) channel else "$name · $channel"
}

/** Changes when the song changes, and only then */
fun songKey(track: Track?): String = track?.let { "${it.title}|${it.artist}" } ?: ""

/** The label above the progress bar on FIP, Radio Paradise and Linn */
fun liveLabel(loading: Boolean, track: Track?): String = when {
    loading       -> "Loading..."
    track != null -> "Now playing"
    else          -> "Nothing playing"
}
