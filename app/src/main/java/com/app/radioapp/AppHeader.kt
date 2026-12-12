package com.app.radioapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val HeaderHeight = 56.dp

@Composable
fun AppHeader(
    logo: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    logoColor: Color = MaterialTheme.colorScheme.primary,
    // The player screens put the station name against the right edge
    logoAtEnd: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().height(HeaderHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (onBack != null) {
            // The primary colour the app's TextButton gave the old "⌂ HOME"
            MonoText(
                "← Back", 12.sp, cs.primary, spacing = 1.sp,
                modifier = Modifier
                    .clip(ButtonShape)
                    .clickable(onClick = onBack)
                    .padding(vertical = 8.dp)
            )
        }
        MonoText(
            logo, 17.5.sp, logoColor, bold = true, spacing = 2.1.sp,
            align = if (logoAtEnd) TextAlign.End else TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}
