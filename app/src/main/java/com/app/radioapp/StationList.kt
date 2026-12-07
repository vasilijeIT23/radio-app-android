package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@Composable
fun StationList(
    stations: List<Station>,
    selected: String,
    lastPlayed: Map<String, Track>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(stations) { station ->
            StationChip(
                station = station,
                isSelected = station.id == selected,
                lastTrack = lastPlayed[station.id],
                onClick = { onSelect(station.id) }
            )
        }
    }
}

@Composable
private fun StationChip(
    station: Station,
    isSelected: Boolean,
    lastTrack: Track?,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .width(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
    ) {
        if (lastTrack?.image != null) {
            AsyncImage(
                model = lastTrack.image,
                contentDescription = null,
                modifier = Modifier.matchParentSize().alpha(0.18f),
                contentScale = ContentScale.Crop
            )
        }
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                station.title,
                color = textColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (lastTrack != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "${lastTrack.artist} — ${lastTrack.title}",
                    color = textColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}