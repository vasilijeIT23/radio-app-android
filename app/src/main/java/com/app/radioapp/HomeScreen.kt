package com.app.radioapp

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val HubCardColor    = Color(0xFF7A1F14)  // muted red — FIP / France Musique / Radio Paradise / SomaFM / Linn
private val SingleCardColor = Color(0xFF7A5C12)  // muted amber — standalone stations

// The standalone stations that have a logo; the others show their first letters
private val StationLogos = mapOf("BEOGRAD_202" to R.drawable.radio_beograd202)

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
                        item { RadioCard(FIP_BRAND.name, R.drawable.radio_fip, HubCardColor, onSelectFip) }
                        item { RadioCard(FRANCE_MUSIQUE_BRAND.name, R.drawable.radio_francemusique, HubCardColor, onSelectFranceMusique) }
                        item { RadioCard("Radio Paradise", R.drawable.radio_radioparadise, HubCardColor, onSelectRp) }
                        item { RadioCard("SomaFM", R.drawable.radio_somafm, HubCardColor, onSelectSoma) }
                        item { RadioCard("Linn", R.drawable.radio_linn, HubCardColor, onSelectLinn) }
                        items(stations, key = { it.id }) { s ->
                            RadioCard(s.name, StationLogos[s.id], SingleCardColor) { onSelectStation(s.id) }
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

/** A radio: its logo on the left, then its name */
@Composable
private fun RadioCard(title: String, logo: Int?, containerColor: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(ButtonShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        RadioLogo(title, logo)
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

/** A radio's logo, or the first letters of its name when there is none */
@Composable
private fun RadioLogo(title: String, logo: Int?) {
    val box = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
    if (logo != null) {
        Image(painterResource(logo), contentDescription = null, modifier = box, contentScale = ContentScale.Crop)
        return
    }
    val letters = title.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }
    Box(box.background(Color.Black.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
        MonoText(letters, 15.sp, Color.White.copy(alpha = 0.8f), bold = true)
    }
}

/**
 * The bar at the bottom: Radios and Liked, in words. The open tab is in the
 * primary colour with a short bar on its top edge. Sideways it is lower.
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
                .height(if (sideways) 44.dp else 56.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            HomeTab.entries.forEach { t ->
                val on = t == tab
                val color = if (on) cs.primary else cs.onSurfaceVariant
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
                    MonoText(t.label, 13.sp, color, bold = true, spacing = 1.6.sp)
                }
            }
        }
        Spacer(Modifier.height(navBottom))
    }
}
