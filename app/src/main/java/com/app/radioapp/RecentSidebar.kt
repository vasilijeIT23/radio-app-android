package com.app.radioapp

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val TabShape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)

/**
 * Recently played, out of the way: a see-through tab on the right edge, a
 * quarter of the screen tall and a tenth of it wide, below tabTop. Tapping it
 * slides out a see-through panel with the songs one under another, like the
 * rungs of a ladder. Tap the tab, outside the panel, or Back to close it.
 */
@Composable
fun RecentSidebar(
    tracks: List<Track>,
    stationId: String,
    spotify: SpotifyState,
    screenWidth: Dp,
    screenHeight: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    // Keeps the tab below what it would cover, such as the stations' arrows
    tabTop: Dp = 0.dp,
    // Room at the bottom the tab must stay above, such as the dock
    tabBottom: Dp = 0.dp,
    // Where the songs were heard, kept with a liked song
    stationName: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    var open by remember(stationId) { mutableStateOf(false) }
    BackHandler(enabled = open) { open = false }

    Box(modifier) {
        // Tapping anywhere outside the panel closes it
        if (open) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { open = false }
            )
        }

        Row(
            Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .padding(bottom = bottomInset),
            verticalAlignment = Alignment.Top
        ) {
            val tabWidth = screenWidth / 10
            val tabHeight = screenHeight / 4
            // From 1/8 to 3/8 of the screen height, unless that is above
            // tabTop; never down into the room kept at the bottom
            val top = maxOf(screenHeight / 8, tabTop)
                .coerceAtMost(screenHeight - bottomInset - tabBottom - tabHeight)
                .coerceAtLeast(0.dp)
            Box(
                Modifier
                    .padding(top = top)
                    .size(tabWidth, tabHeight)
                    .clip(TabShape)
                    .background(cs.primary.copy(alpha = 0.6f))
                    .clickable(onClickLabel = if (open) "Close recently played" else "Open recently played") { open = !open },
                contentAlignment = Alignment.Center
            ) {
                // Turned on its side to fit the narrow tab
                MonoText(
                    if (open) "▼ Recently played" else "▲ Recently played",
                    10.sp, cs.onPrimary, bold = true, spacing = 1.sp,
                    modifier = Modifier
                        .requiredWidth(tabHeight - 12.dp)
                        .rotate(-90f),
                    align = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            AnimatedVisibility(
                visible = open,
                enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut()
            ) {
                Column(
                    Modifier
                        .width(screenWidth * 0.5f)
                        .fillMaxHeight()
                        .background(cs.surface.copy(alpha = 0.6f))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) { }
                ) {
                    Text(
                        "Recently played · ${tracks.size} tracks",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary,
                        modifier = Modifier.padding(start = 14.dp, top = 14.dp, bottom = 6.dp)
                    )
                    if (tracks.isEmpty()) {
                        Text(
                            "No recent tracks found.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    // Songs already shown since the panel opened don't drop in again
                    // when they are scrolled back into view
                    val dropped = remember { mutableSetOf<Int>() }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(tracks) { index, song ->
                            // Composed only when it scrolls into view, so this
                            // looks the song up on Spotify then, not before
                            val t = withSpotifyLookup(song)
                            LadderRung(index, dropped) {
                                // The usual Recently played card; only its background is see-through
                                RecentTrackCard(
                                    track = t,
                                    stationId = stationId,
                                    stationName = stationName,
                                    playlists = spotify.playlists,
                                    defaults = spotify.defaults,
                                    saveStatus = spotify.saveStatus,
                                    onPrepareSave = spotify.onPrepareSave,
                                    onSave = { playlistId, remember -> spotify.onSave(t, playlistId, remember) },
                                    onResetSave = spotify.onResetSave,
                                    background = cs.surfaceContainerHighest.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Each song drops into place a moment after the one above it */
@Composable
private fun LadderRung(index: Int, dropped: MutableSet<Int>, content: @Composable () -> Unit) {
    val firstTime = remember { dropped.add(index) }
    val shown = remember { Animatable(if (firstTime) 0f else 1f) }
    val shift = with(LocalDensity.current) { 40.dp.toPx() }
    LaunchedEffect(Unit) {
        if (!firstTime) return@LaunchedEffect
        delay(60L * index.coerceAtMost(8))
        shown.animateTo(1f, tween(220))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = shown.value
            translationX = (1f - shown.value) * shift
        }
    ) { content() }
}
