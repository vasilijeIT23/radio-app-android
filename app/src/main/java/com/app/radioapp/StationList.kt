package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val ChipWidth = 136.dp
private val RowHeight = 72.dp

private val SHORT_NAMES = mapOf(
    "FIP" to "Main",
    "FIP_ROCK" to "Rock",
    "FIP_JAZZ" to "Jazz",
    "FIP_GROOVE" to "Groove",
    "FIP_WORLD" to "Monde",
    "FIP_NOUVEAUTES" to "Nouveautés",
    "FIP_REGGAE" to "Reggae",
    "FIP_ELECTRO" to "Electro",
    "FIP_METAL" to "Metal",
    "FIP_POP" to "Pop",
    "FIP_HIP_HOP" to "Hip-Hop",
    "FIP_CULTES" to "Cultes",
    "FIP_SACREFRANCAIS" to "Sacré fr.",
    "FRANCEMUSIQUE" to "Main",
    "FRANCEMUSIQUE_CLASSIQUE_EASY" to "Easy",
    "FRANCEMUSIQUE_CLASSIQUE_PLUS" to "Classique+",
    "FRANCEMUSIQUE_CONCERT_RF" to "Concerts",
    "FRANCEMUSIQUE_OCORA_MONDE" to "Ocora",
    "FRANCEMUSIQUE_LA_JAZZ" to "Jazz",
    "FRANCEMUSIQUE_LA_CONTEMPORAINE" to "Contemp.",
    "FRANCEMUSIQUE_LA_BO" to "Films",
    "FRANCEMUSIQUE_LA_BAROQUE" to "Baroque",
    "FRANCEMUSIQUE_OPERA" to "Opéra",
)

internal val FilterRowHeight = 32.dp

/** Buttons above the stations that narrow them to one kind (SomaFM's genres) */
data class FilterRowState(
    val options: List<Pair<String?, String>>,   // what it picks (null = all) to its label
    val selected: String?,
    val onSelect: (String?) -> Unit,
)

/** A row of buttons that slides; the chosen one has the selected station's colours */
@Composable
fun FilterRow(filter: FilterRowState, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val state = rememberLazyListState()

    // Bring the chosen one into view when the buttons arrive
    LaunchedEffect(filter.options.size) {
        val index = filter.options.indexOfFirst { it.first == filter.selected }
        if (index > 0) state.scrollToItem(index - 1)
    }

    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth().height(FilterRowHeight).clip(ButtonShape)
    ) {
        items(filter.options, key = { it.first ?: "" }) { (value, label) ->
            val isSelected = value == filter.selected
            Box(
                Modifier
                    .fillMaxHeight()
                    .clip(ButtonShape)
                    .background(if (isSelected) cs.primary else cs.surfaceVariant)
                    .clickable { filter.onSelect(value) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                MonoText(label, 11.sp, if (isSelected) cs.onPrimary else cs.onSurfaceVariant, bold = true, spacing = 0.6.sp)
            }
        }
    }
}

/** Stations in a row that slides left and right, with ‹ › at its ends. */
@Composable
fun StationList(
    stations: List<Station>,
    selected: String,
    lastPlayed: Map<String, Track>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var rowWidth by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(false) }
    val chipPx = with(LocalDensity.current) { ChipWidth.toPx() }

    // Once the list has arrived: bring the selected station into the middle
    LaunchedEffect(stations.size, rowWidth) {
        if (shown || rowWidth == 0) return@LaunchedEffect
        val index = stations.indexOfFirst { it.id == selected }
        if (index < 0) return@LaunchedEffect
        shown = true
        state.scrollToItem(index)
        state.scrollBy(-(rowWidth - chipPx) / 2f)
    }

    Row(
        modifier.fillMaxWidth().height(RowHeight),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ArrowButton(
            left = true, label = "Previous stations",
            onClick = { scope.launch { state.animateScrollBy(-rowWidth * 0.8f) } },
            modifier = Modifier.width(28.dp).fillMaxHeight()
        )
        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(ButtonShape)
                .onSizeChanged { rowWidth = it.width }
        ) {
            items(stations, key = { it.id }) { station ->
                StationChip(
                    station = station,
                    isSelected = station.id == selected,
                    lastTrack = lastPlayed[station.id],
                    onClick = { onSelect(station.id) }
                )
            }
        }
        ArrowButton(
            left = false, label = "More stations",
            onClick = { scope.launch { state.animateScrollBy(rowWidth * 0.8f) } },
            modifier = Modifier.width(28.dp).fillMaxHeight()
        )
    }
}

@Composable
private fun StationChip(
    station: Station,
    isSelected: Boolean,
    lastTrack: Track?,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val backgroundColor = if (isSelected) cs.primary else cs.surfaceVariant
    val textColor = if (isSelected) cs.onPrimary else cs.onSurfaceVariant
    val name = SHORT_NAMES[station.id] ?: station.title.removePrefix("FIP ")

    Box(
        modifier = Modifier
            .width(ChipWidth)
            .fillMaxHeight()
            .clip(ButtonShape)
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (lastTrack?.image != null) {
            AsyncImage(
                model = lastTrack.image,
                contentDescription = null,
                modifier = Modifier.matchParentSize().alpha(0.18f),
                contentScale = ContentScale.Crop
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MonoText(name, 12.sp, textColor, bold = true, spacing = 0.6.sp)
            Text(
                // A blank line when there is no song, so every chip is the same
                lastTrack?.let { listOfNotNull(it.artist, it.title).joinToString(" — ") } ?: " ",
                color = textColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
