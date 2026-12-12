package com.app.radioapp

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HubCardColor    = Color(0xFF7A1F14)  // muted red — FIP / France Musique / Radio Paradise / SomaFM / Linn
private val SingleCardColor = Color(0xFF7A5C12)  // muted amber — standalone stations

private enum class HomeTab(val label: String) { Radios("Radios"), Liked("Liked") }

/**
 * The home screen: the radios, or the liked songs, picked in the bar docked
 * at the bottom. Back on the Liked tab goes to the radios.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSelectFip: () -> Unit,
    onSelectFranceMusique: () -> Unit,
    onSelectRp: () -> Unit,
    onSelectSoma: () -> Unit,
    onSelectLinn: () -> Unit,
    onSelectStation: (String) -> Unit,
    modifier: Modifier = Modifier,
    // Called once the radios are in, even if asking for them failed
    onReady: () -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val stations by viewModel.stations.collectAsState()
    val connected by viewModel.connected.collectAsState()
    val ready by viewModel.ready.collectAsState()
    var tab by rememberSaveable { mutableStateOf(HomeTab.Radios) }

    LaunchedEffect(Unit) { viewModel.refresh() }
    LaunchedEffect(Unit) { Likes.load() }
    LaunchedEffect(ready) { if (ready) onReady() }
    BackHandler(enabled = tab == HomeTab.Liked) { tab = HomeTab.Radios }

    // Asks to connect Spotify when it isn't, at the end of either tab's header
    val connect: @Composable RowScope.() -> Unit = { if (connected == false) ConnectSpotify() }

    BoxWithConstraints(modifier.fillMaxSize().background(cs.background)) {
        // A phone held sideways, as on the station screens
        val sideways = maxHeight < 480.dp
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    HomeTab.Radios -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp, end = 16.dp,
                            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                            bottom = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { AppHeader("Radio", onBack = null, logoColor = cs.onBackground, trailing = connect) }
                        item { RadioCard(FIP_BRAND.name, HubCardColor, onSelectFip) }
                        item { RadioCard(FRANCE_MUSIQUE_BRAND.name, HubCardColor, onSelectFranceMusique) }
                        item { RadioCard("Radio Paradise", HubCardColor, onSelectRp) }
                        item { RadioCard("SomaFM", HubCardColor, onSelectSoma) }
                        item { RadioCard("Linn", HubCardColor, onSelectLinn) }
                        items(stations, key = { it.id }) { s ->
                            RadioCard(s.name, SingleCardColor) { onSelectStation(s.id) }
                        }
                    }
                    HomeTab.Liked -> LikedTab(headerEnd = connect)
                }
            }
            HomeDock(tab, sideways, onPick = { tab = it })
        }
    }
}

@Composable
private fun ConnectSpotify() {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    MonoText(
        "Connect Spotify", 11.sp, cs.primary, upper = false,
        modifier = Modifier
            .clip(ButtonShape)
            .border(1.dp, cs.primary, ButtonShape)
            .clickable {
                // Spotify's own login page, in the browser
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.BASE_URL + "api/spotify/login"))
                )
            }
            .padding(horizontal = 11.dp, vertical = 8.dp)
    )
}

/** A radio: just its name */
@Composable
private fun RadioCard(title: String, containerColor: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(ButtonShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The bar at the bottom: Radios and Liked. The open tab is in the primary
 * colour with a short bar on its top edge. Sideways it is lower, the icon
 * beside the name.
 */
@Composable
private fun HomeDock(tab: HomeTab, sideways: Boolean, onPick: (HomeTab) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(Modifier.fillMaxWidth().background(cs.surfaceContainer)) {
        HorizontalDivider(color = cs.outlineVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .height(if (sideways) 48.dp else 64.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            HomeTab.entries.forEach { t ->
                val on = t == tab
                val color = if (on) cs.primary else cs.onSurfaceVariant
                val icon = when (t) {
                    HomeTab.Radios -> RadioIcon
                    HomeTab.Liked -> if (on) HeartFilled else HeartOutline
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Tab) { if (!on) onPick(t) }
                        .semantics { selected = on },
                    contentAlignment = Alignment.Center
                ) {
                    if (on) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .size(36.dp, 3.dp)
                                .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(cs.primary)
                        )
                    }
                    if (sideways) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                            MonoText(t.label, 11.sp, color, spacing = 1.1.sp)
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                            MonoText(t.label, 11.sp, color, spacing = 1.1.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(navBottom))
    }
}
