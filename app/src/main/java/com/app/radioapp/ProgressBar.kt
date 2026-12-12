package com.app.radioapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun ProgressBar(startsAt: Double?, endsAt: Double?, modifier: Modifier = Modifier, line: Boolean = false) {
    // No song times (Linn): keep the bar's space so nothing below it moves
    if (startsAt == null || endsAt == null) {
        // As the top line of the docked bar, the empty track still shows
        if (line) Box(modifier.fillMaxWidth().height(4.dp).background(MaterialTheme.colorScheme.surfaceVariant))
        else Spacer(modifier.fillMaxWidth().height(4.dp))
        return
    }

    var progress by remember(startsAt, endsAt) { mutableStateOf(0f) }

    LaunchedEffect(startsAt, endsAt) {
        while (true) {
            val now = System.currentTimeMillis() / 1000.0
            val total = endsAt - startsAt
            val elapsed = now - startsAt
            progress = (elapsed / total).toFloat().coerceIn(0f, 1f)
            delay(1000)
        }
    }

    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(if (line) RectangleShape else RoundedCornerShape(2.dp)),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        strokeCap = if (line) StrokeCap.Butt else ProgressIndicatorDefaults.LinearStrokeCap,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
