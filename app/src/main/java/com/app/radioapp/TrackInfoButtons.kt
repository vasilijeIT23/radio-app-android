package com.app.radioapp

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Artist, Title and Album. Each sits in a box of fixed size: a name too long
 * for it scrolls inside the box instead of making the box bigger.
 */
@Composable
fun TrackInfoButtons(
    track: Track?,
    vertical: Boolean = false,
    modifier: Modifier = Modifier,
    itemHeight: Dp = if (vertical) 42.dp else 48.dp,
    small: Boolean = false,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    fun openSpotify(uri: String?) {
        if (uri == null) return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        } catch (e: Exception) {
            println("Could not open Spotify URI: ${e.message}")
        }
    }

    @Composable
    fun item(label: String, value: String?, uri: String?, fill: Color, content: Color, m: Modifier) =
        TrackInfoButton(label, value?.takeIf { it.isNotBlank() } ?: "—", uri != null, fill, content, { openSpotify(uri) }, itemHeight, small, m)

    if (vertical) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            item("Artist", track?.artist, track?.artist_uri, cs.primaryContainer, cs.onPrimaryContainer, Modifier.fillMaxWidth())
            item("Title", track?.title, track?.track_uri, cs.secondaryContainer, cs.onSecondaryContainer, Modifier.fillMaxWidth())
            item("Album", track?.album, track?.album_uri, cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item("Artist", track?.artist, track?.artist_uri, cs.primaryContainer, cs.onPrimaryContainer, Modifier.weight(1f))
            item("Title", track?.title, track?.track_uri, cs.secondaryContainer, cs.onSecondaryContainer, Modifier.weight(1f))
            item("Album", track?.album, track?.album_uri, cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.weight(1f))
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
    height: Dp,
    small: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(ButtonShape)
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            MonoText(label, 9.5.sp, contentColor.copy(alpha = 0.7f), spacing = 0.76.sp, lineHeight = 12.sp)
            Text(
                value,
                fontSize = if (small) 12.5.sp else 14.sp,
                lineHeight = if (small) 15.sp else 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                maxLines = 1,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = 1500,
                    repeatDelayMillis = 1500
                )
            )
        }
    }
}
