package com.app.radioapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import com.app.radioapp.ui.theme.SpaceMono

// Building blocks for the station screens, laid out like the web app's phone
// view. The colours are the app's own: its Material theme, plus the few fixed
// colours it already used (lyrics, home cards).

internal val ButtonShape = RoundedCornerShape(10.dp)

// Fixed colours the app already used for lyrics
private val LyricsHeader = Color(0xFFE8481C)
private val LyricsLine   = Color(0xFFF0F0F0)
private val LyricsNote   = Color(0xFF888888)
// The line being sung: the lavender the app already used for its lyrics button
private val LyricsLit    = Color(0xFFC4B5FD)

@Composable
internal fun MonoText(
    text: String,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    spacing: TextUnit = 0.sp,
    upper: Boolean = true,
    maxLines: Int = 1,
    align: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    Text(
        if (upper) text.uppercase() else text,
        modifier = modifier,
        color = color,
        fontFamily = SpaceMono,
        fontSize = size,
        lineHeight = lineHeight,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        letterSpacing = spacing,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
    )
}

/** Why a song has no cover: a login problem or an outage isn't "not on Spotify". */
fun spotifyLabel(track: Track?): String? = when (track?.spotify_status) {
    "not_found"     -> "Not on Spotify"
    "not_connected" -> "Spotify not connected"
    "error"         -> "Spotify unavailable"
    else            -> null
}

/** A box of fixed size. The whole picture shows, whatever its shape. */
@Composable
fun Cover(
    track: Track?,
    modifier: Modifier = Modifier,
    noteSize: TextUnit = 40.sp,
    emptyColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    noteColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.background(emptyColor), contentAlignment = Alignment.Center) {
        val image = track?.image
        val label = spotifyLabel(track)
        when {
            image != null -> {
                // Blurred copy behind, to fill the box around non-square pictures
                AsyncImage(
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .blur(26.dp)
                        .drawWithContent {
                            drawContent()
                            drawRect(Color.Black.copy(alpha = 0.45f))
                        }
                )
                AsyncImage(
                    model = image,
                    contentDescription = track.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.matchParentSize()
                )
            }
            label != null -> Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(8.dp)
            )
            else -> Text("♪", fontSize = noteSize, color = noteColor)
        }
    }
}

/** Save and Play on Spotify: same size, side by side, whatever the label says. */
@Composable
internal fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = false,
    height: Dp = 40.dp,
) {
    // The colours of the app's OutlinedButton (Save) and Button (Play)
    val cs = MaterialTheme.colorScheme
    val background = when {
        !filled -> Color.Transparent
        enabled -> cs.primary
        else    -> cs.onSurface.copy(alpha = 0.12f)
    }
    val content = when {
        !enabled -> cs.onSurface.copy(alpha = 0.38f)
        filled   -> cs.onPrimary
        else     -> cs.primary
    }
    val outline = if (filled) Modifier else Modifier.border(1.dp, cs.outline, ButtonShape)
    Box(
        modifier
            .height(height)
            .clip(ButtonShape)
            .background(background)
            .then(outline)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        MonoText(text, 11.sp, content, upper = false)
    }
}

/**
 * Lyrics. With time-stamped lyrics and a song start time, the line being sung
 * is lit and kept in the middle; otherwise the plain text, with [Chorus]-style
 * labels and the gaps between verses kept.
 */
@Composable
fun LyricsBox(
    hasSong: Boolean,
    lyrics: String?,
    synced: String?,
    loading: Boolean,
    startsAt: Double?,
    clock: ListenClock?,
    modifier: Modifier = Modifier,
) {
    val timed = remember(synced) { synced?.let(::parseSynced).orEmpty() }
    val note = when {
        !hasSong                                -> "Lyrics show here when a song is playing"
        loading                                 -> "Loading lyrics…"
        lyrics.isNullOrBlank() && timed.isEmpty() -> "No lyrics available"
        else                                    -> null
    }
    when {
        note != null -> Column(
            modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MonoText(note, 12.sp, LyricsNote, upper = false, maxLines = 3, align = TextAlign.Center)
        }
        timed.isNotEmpty() && startsAt != null -> FollowingLyrics(timed, startsAt, clock, modifier)
        else -> PlainLyrics(lyrics ?: timed.joinToString("\n") { it.text }, modifier)
    }
}

@Composable
private fun PlainLyrics(lyrics: String, modifier: Modifier) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        lyrics.trim().split("\n").forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(12.dp))
                line.startsWith("[") && line.endsWith("]") -> MonoText(
                    line, 12.sp, LyricsHeader, bold = true, upper = false,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                else -> LyricsLineText(line, LyricsLine)
            }
        }
    }
}

@Composable
private fun LyricsLineText(text: String, color: Color, modifier: Modifier = Modifier, bold: Boolean = false) = Text(
    text,
    color = color,
    fontSize = 15.sp,
    lineHeight = 26.sp,
    fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
    textAlign = TextAlign.Center,
    modifier = modifier.fillMaxWidth().padding(vertical = 2.dp)
)

internal data class TimedLine(val ms: Long, val text: String)

private val LrcTime = Regex("""\[(\d+):(\d+(?:[.:]\d+)?)]""")

/** "[01:02.50] text" lines (a line may carry several times) -> sorted lines */
internal fun parseSynced(synced: String): List<TimedLine> = synced.lines().flatMap { line ->
    val times = LrcTime.findAll(line).toList()
    val text = LrcTime.replace(line, "").trim()
    times.mapNotNull { m ->
        val minutes = m.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val seconds = m.groupValues[2].replace(':', '.').toDoubleOrNull() ?: return@mapNotNull null
        TimedLine(minutes * 60_000 + (seconds * 1000).toLong(), text)
    }
}.sortedBy { it.ms }

/**
 * Follows the song: where in the song the audio you hear is picks the line,
 * which is lit and kept in the middle of the box. Scrolling the box yourself
 * stops the following until the next song, which starts again from the top
 * (the box is made afresh for each song).
 *
 * With a [clock], tapping the line you hear syncs the lyrics to it, and the
 * station remembers it.
 */
@Composable
private fun FollowingLyrics(lines: List<TimedLine>, startsAt: Double, clock: ListenClock?, modifier: Modifier) {
    val songStart = (startsAt * 1000).toLong()
    fun heard() = (clock?.heardNow() ?: System.currentTimeMillis()) - songStart
    var position by remember { mutableLongStateOf(heard()) }
    LaunchedEffect(clock) {
        while (true) { position = heard(); delay(200) }
    }
    val current = lines.indexOfLast { it.ms <= position }

    // Where each line sits, to scroll the current one to the middle
    val scroll = rememberScrollState()
    val tops = remember(lines) { IntArray(lines.size) }
    val heights = remember(lines) { IntArray(lines.size) }
    var viewport by remember { mutableIntStateOf(0) }
    var following by remember { mutableStateOf(true) }
    LaunchedEffect(scroll.interactionSource) {
        scroll.interactionSource.interactions.collect {
            // Only a finger starts a drag: the box's own scrolling doesn't
            if (it is androidx.compose.foundation.interaction.DragInteraction.Start) following = false
        }
    }
    LaunchedEffect(current, viewport, following) {
        if (!following || current < 0 || viewport == 0) return@LaunchedEffect
        val target = tops[current] + heights[current] / 2 - viewport / 2
        scroll.animateScrollTo(target.coerceIn(0, scroll.maxValue))
    }

    // "Saved" shows for a moment after each change
    var changes by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(changes) {
        if (changes == 0) return@LaunchedEffect
        saved = true; delay(2000); saved = false
    }
    fun changed() { position = heard(); following = true; changes++ }

    Column(modifier) {
        if (clock != null) {
            MonoText(
                if (saved) "Saved for this station" else "Tap the line you hear",
                10.sp, LyricsNote, upper = false, maxLines = 1, align = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp)
            )
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewport = it.height }
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            lines.forEachIndexed { i, line ->
                var m = Modifier.onGloballyPositioned {
                    tops[i] = it.positionInParent().y.toInt()
                    heights[i] = it.size.height
                }
                if (clock != null && line.text.isNotEmpty()) {
                    // You tap a moment after you hear the line begin
                    m = m.clip(ButtonShape).clickable {
                        clock.syncTo(songStart + line.ms + TAP_DELAY_MS); changed()
                    }
                }
                if (line.text.isEmpty()) Spacer(m.height(12.dp))
                else if (i == current) LyricsLineText(line.text, LyricsLit, m, bold = true)
                else LyricsLineText(line.text, LyricsLine.copy(alpha = 0.5f), m)
            }
        }
    }
}

private const val TAP_DELAY_MS = 300L

/** Square play / stop button */
@Composable
fun PlaySquare(
    playing: Boolean,
    buffering: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .size(44.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) cs.primary else cs.onSurface.copy(alpha = 0.12f))
            .clickable(enabled = enabled && !buffering, onClick = onToggle)
            .semantics { contentDescription = if (playing) "Stop" else "Play" },
        contentAlignment = Alignment.Center
    ) {
        if (buffering) {
            androidx.compose.material3.CircularProgressIndicator(
                Modifier.size(18.dp), color = cs.onPrimary, strokeWidth = 2.dp
            )
        } else {
            val iconColor = if (enabled) cs.onPrimary else cs.onSurface.copy(alpha = 0.38f)
            Canvas(Modifier.size(18.dp)) {
                val u = size.width / 24f
                if (playing) {
                    drawRect(iconColor, Offset(5 * u, 5 * u), Size(14 * u, 14 * u))
                } else {
                    val p = Path().apply {
                        moveTo(7 * u, 4 * u); lineTo(7 * u, 20 * u); lineTo(20 * u, 12 * u); close()
                    }
                    drawPath(p, iconColor)
                }
            }
        }
    }
}

/** ‹ and › next to a sliding row */
@Composable
internal fun ArrowButton(left: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(ButtonShape)
            .background(cs.surfaceVariant)
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(14.dp)) {
            val u = size.width / 24f
            val p = Path().apply {
                if (left) { moveTo(15 * u, 5 * u); lineTo(8 * u, 12 * u); lineTo(15 * u, 19 * u) }
                else { moveTo(9 * u, 5 * u); lineTo(16 * u, 12 * u); lineTo(9 * u, 19 * u) }
            }
            drawPath(p, cs.onSurfaceVariant, style = Stroke(2.5f * u, cap = StrokeCap.Round))
        }
    }
}
