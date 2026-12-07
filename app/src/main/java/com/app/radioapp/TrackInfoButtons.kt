package com.app.radioapp

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun TrackInfoButtons(track: Track, vertical: Boolean = false, modifier: Modifier = Modifier) {
    val context = LocalContext.current

    fun openSpotify(uri: String?) {
        if (uri == null) return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        } catch (e: Exception) {
            println("Could not open Spotify URI: ${e.message}")
        }
    }

    if (vertical) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TrackInfoButton("Artist", track.artist ?: "—", track.artist_uri != null,
                MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer,
                { openSpotify(track.artist_uri) }, Modifier.fillMaxWidth())
            TrackInfoButton("Title", track.title ?: "—", track.track_uri != null,
                MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer,
                { openSpotify(track.track_uri) }, Modifier.fillMaxWidth())
            TrackInfoButton("Album", track.album ?: "—", track.album_uri != null,
                MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer,
                { openSpotify(track.album_uri) }, Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TrackInfoButton("Artist", track.artist ?: "—", track.artist_uri != null,
                MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer,
                { openSpotify(track.artist_uri) }, Modifier.weight(1f))
            TrackInfoButton("Title", track.title ?: "—", track.track_uri != null,
                MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer,
                { openSpotify(track.track_uri) }, Modifier.weight(1f))
            TrackInfoButton("Album", track.album ?: "—", track.album_uri != null,
                MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer,
                { openSpotify(track.album_uri) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TrackInfoButton(
    label: String,
    value: String,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.7f)
            )
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
        }
    }
}