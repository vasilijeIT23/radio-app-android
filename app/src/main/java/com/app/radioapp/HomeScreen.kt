package com.app.radioapp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val HubCardColor    = Color(0xFF7A1F14)  // muted red — FIP / Radio Paradise
private val SingleCardColor = Color(0xFF7A5C12)  // muted amber — standalone stations

@Composable
fun HomeScreen(
    onSelectFip: () -> Unit,
    onSelectRp: () -> Unit,
    onSelectLinn: () -> Unit,
    onSelectStation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var stations by remember { mutableStateOf<List<CustomStation>>(emptyList()) }

    LaunchedEffect(Unit) {
        try { stations = ApiClient.api.getCustomStations() }
        catch (e: Exception) { println("Failed to load custom stations: ${e.message}") }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                "Radio",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        item { HomeCard("", "FIP", "", HubCardColor, onSelectFip) }

        item { HomeCard("", "Radio Paradise", "", HubCardColor, onSelectRp) }

        item { HomeCard("", "Linn", "", HubCardColor, onSelectLinn) }

        items(stations) { s ->
            HomeCard(
                emoji = "",
                title = s.name,
                subtitle = "",
                containerColor = SingleCardColor,
                onClick = { onSelectStation(s.id) }
            )
        }
    }
}

@Composable
private fun HomeCard(
    emoji: String,
    title: String,
    subtitle: String,
    containerColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(20.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }
    }
}