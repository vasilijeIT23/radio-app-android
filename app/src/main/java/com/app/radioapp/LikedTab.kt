package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.launch

private val Clock = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
private val DayThisYear = DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK)
private val DayOtherYear = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.UK)

private class LoggedSong(val song: LikedSong, val time: String)
private class LoggedDay(val date: LocalDate, val songs: List<LoggedSong>)

/** Newest first, one group per day, in the phone's time zone */
private fun byDay(songs: List<LikedSong>): List<LoggedDay> {
    val zone = ZoneId.systemDefault()
    return songs
        .sortedByDescending { it.liked_at }
        .map { it to Instant.ofEpochMilli((it.liked_at * 1000).toLong()).atZone(zone) }
        .groupBy({ it.second.toLocalDate() }, { LoggedSong(it.first, Clock.format(it.second)) })
        .map { (date, list) -> LoggedDay(date, list) }
}

/** "Today", "Yesterday", or "Wed 9 Dec" (with the year if it isn't this one) */
private fun dayName(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(date, today)) {
    0L -> "Today"
    1L -> "Yesterday"
    else -> (if (date.year == today.year) DayThisYear else DayOtherYear).format(date)
}

/**
 * The Liked tab of the home screen: every liked song, day by day, with the
 * time it was liked and where it was heard. Tap a song to play it on Spotify;
 * its heart unlikes it. headerEnd goes at the end of the header.
 */
@Composable
fun LikedTab(headerEnd: @Composable RowScope.() -> Unit = {}) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    // Fresh from the server each time: songs may have been liked on the web
    LaunchedEffect(Unit) { Likes.load() }

    val songs = Likes.songs
    val playlist = Likes.playlist
    val days = remember(songs) { byDay(songs) }
    val today = LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AppHeader("Liked", onBack = null, logoColor = cs.onBackground) {
                if (Likes.status == Likes.Status.Ready && songs.isNotEmpty()) {
                    MonoText(plural(songs.size, "song"), 11.sp, cs.onSurfaceVariant, spacing = 0.9.sp)
                }
                headerEnd()
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    "▶ Play on Spotify", { Likes.play(context, null) }, Modifier.weight(1f),
                    enabled = songs.any { it.track_uri != null }, filled = true
                )
                ActionButton(
                    playlist?.let { "Playlist: ${it.name}" } ?: "Pick a Spotify playlist",
                    { picking = true }, Modifier.weight(1f)
                )
            }
        }

        if (playlist != null && Likes.waiting > 0) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${plural(Likes.waiting, "song")} not in ${playlist.name} yet · ",
                        fontSize = 13.sp, color = cs.onSurfaceVariant
                    )
                    Text(
                        if (adding) "Adding..." else "Add them",
                        fontSize = 13.sp, color = cs.primary, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable(enabled = !adding) {
                            adding = true
                            scope.launch {
                                Likes.say(context, Likes.addWaiting())
                                adding = false
                            }
                        }
                    )
                }
            }
        }

        items(days, key = { it.date.toEpochDay() }) { day ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val name = dayName(day.date, today)
                MonoText(name, 11.sp, if (name == "Today") cs.primary else cs.onSurfaceVariant, bold = true, spacing = 0.9.sp)
                // A card per day, a line between its songs
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(ButtonShape)
                        .background(cs.surfaceContainer)
                        .border(1.dp, cs.outlineVariant, ButtonShape)
                ) {
                    day.songs.forEachIndexed { i, logged ->
                        if (i > 0) HorizontalDivider(color = cs.outlineVariant)
                        key(logged.song.id) { LogRow(logged) }
                    }
                }
            }
        }

        if (songs.isEmpty()) {
            item {
                Text(
                    when (Likes.status) {
                        Likes.Status.Loading, Likes.Status.Idle -> "Loading liked songs..."
                        Likes.Status.Error -> "Couldn't load liked songs."
                        Likes.Status.Ready -> "No liked songs yet. Press the heart next to a song on any radio and it shows up here."
                    },
                    fontSize = 14.sp,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            }
        }
    }

    if (picking) {
        PlaylistPicker(current = playlist?.id, onDismiss = { picking = false })
    }
}

/** One line of the log: when, the song, where it was heard, and the heart */
@Composable
private fun LogRow(logged: LoggedSong) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val song = logged.song
    val track = song.asTrack()
    // A small picture: no "Not on Spotify" written on it, the ♪ instead
    val picture = track.copy(spotify_status = null)
    Row(Modifier.fillMaxWidth().height(62.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(enabled = song.track_uri != null, onClickLabel = "Play on Spotify") { Likes.play(context, song) }
                .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MonoText(logged.time, 11.sp, cs.onSurfaceVariant, modifier = Modifier.width(40.dp))
            Cover(picture, Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)), noteSize = 16.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    song.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = cs.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                ArtistAndPlace(song.artist.orEmpty(), song.station_name)
            }
        }
        LikeButton(track, song.station_id, song.station_name, size = 46.dp, outlined = false)
    }
}

/**
 * The artist, then where the song was heard in a small box. The artist is
 * kept whole unless it is longer than the line less a little for the box;
 * the box gets what room is left.
 */
@Composable
private fun ArtistAndPlace(artist: String, place: String?) {
    val cs = MaterialTheme.colorScheme
    Layout(
        content = {
            Text(artist, fontSize = 13.sp, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!place.isNullOrBlank()) {
                MonoText(
                    place, 8.5.sp, cs.onSurfaceVariant, spacing = 0.7.sp,
                    modifier = Modifier
                        .border(1.dp, cs.outlineVariant, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    ) { parts, c ->
        val gap = 6.dp.roundToPx()
        val reserve = if (parts.size > 1) 60.dp.roundToPx() else 0
        val loose = c.copy(minWidth = 0)
        val a = parts[0].measure(loose.copy(maxWidth = (c.maxWidth - reserve).coerceAtLeast(0)))
        val p = parts.getOrNull(1)?.measure(loose.copy(maxWidth = (c.maxWidth - a.width - gap).coerceAtLeast(0)))
        val height = maxOf(a.height, p?.height ?: 0)
        layout(c.maxWidth, height) {
            a.place(0, (height - a.height) / 2)
            p?.place(a.width + if (a.width > 0) gap else 0, (height - p.height) / 2)
        }
    }
}

/** Which Spotify playlist liked songs go in, sliding up like the save window */
@Composable
private fun PlaylistPicker(current: String?, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var playlists by remember { mutableStateOf<List<Playlist>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val got = orNull { ApiClient.api.getPlaylists() }
        if (got == null) failed = true else playlists = got
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(cs.surfaceContainerHigh)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 20.dp)
            ) {
                Text("Spotify playlist for liked songs", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Every song you like goes in this playlist too. The songs liked so far are added to it.",
                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                when {
                    failed -> Text("Couldn't load your playlists. Is Spotify connected?", color = cs.error, modifier = Modifier.padding(vertical = 8.dp))
                    playlists == null -> Text("Loading playlists...", color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                    playlists!!.isEmpty() -> Text("You have no playlists yet. Create one in Spotify first.", color = cs.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                }
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(playlists.orEmpty(), key = { it.id }) { pl ->
                        val chosen = pl.id == (saving ?: current)
                        Text(
                            pl.name + if (saving == pl.id) " · adding songs..." else "",
                            color = if (chosen) cs.onPrimary else cs.onSurfaceVariant,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (chosen) cs.primary else Color.Transparent)
                                .clickable(enabled = saving == null) {
                                    saving = pl.id
                                    problem = null
                                    scope.launch {
                                        val note = Likes.setPlaylist(pl)
                                        if (note == null) {
                                            saving = null
                                            problem = "Couldn't change the playlist. Try again."
                                        } else {
                                            Likes.say(context, note)
                                            onDismiss()
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                        )
                    }
                }
                problem?.let { Text(it, color = cs.error, modifier = Modifier.padding(top = 8.dp)) }
            }
        }
    }
}
