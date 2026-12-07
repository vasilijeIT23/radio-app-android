package com.app.radioapp

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun ProgressBar(startsAt: Double?, endsAt: Double?, modifier: Modifier = Modifier) {
    if (startsAt == null || endsAt == null) return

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
                .clip(RoundedCornerShape(2.dp)),
    color = MaterialTheme.colorScheme.primary,
    trackColor = MaterialTheme.colorScheme.surfaceVariant,
    strokeCap = ProgressIndicatorDefaults.LinearStrokeCap,
    )
}