package com.app.radioapp

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.app.radioapp.ui.theme.RadioAppTheme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            RadioAppTheme {
                val navController = rememberNavController()
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "loading",
                        modifier = Modifier.padding(innerPadding)
                    ) {

                        composable("loading") {
                            LandingPage()

                            LaunchedEffect(Unit) {
                                delay(2000.milliseconds) // 2 seconds

                                navController.navigate("home") {
                                    popUpTo("loading") {
                                        inclusive = true
                                    }
                                }
                            }
                        }

                        composable("home") {
                            HomeScreen(
                                onSelectFip = { navController.navigate("fip") },
                                onSelectRp = { navController.navigate("rp") },
                                onSelectLinn = { navController.navigate("linn") },
                                onSelectStation = { id -> navController.navigate("station/$id") }
                            )
                        }

                        composable("fip") {
                            val viewModel: RadioViewModel = viewModel()
                            RadioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("rp") {
                            val viewModel: RpViewModel = viewModel()
                            RpScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }

                        composable("linn") {
                            val viewModel: LinnViewModel = viewModel()
                            LinnScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                        }

                        composable(
                            route = "station/{stationId}",
                            arguments = listOf(navArgument("stationId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("stationId")
                                ?: return@composable
                            val viewModel: StationViewModel = viewModel()
                            StationScreen(
                                stationId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RadioScreen(viewModel: RadioViewModel, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val stations by viewModel.stations.collectAsState()
    val currentStation by viewModel.currentStation.collectAsState()
    val track by viewModel.track.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val lastPlayed by viewModel.lastPlayed.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val defaults by viewModel.defaults.collectAsState()
    val saveStatus by viewModel.saveStatus.collectAsState()
    val playStatus by viewModel.playStatus.collectAsState()
    val recentTracks by viewModel.recentTracks.collectAsState()
    val lyrics by viewModel.lyrics.collectAsState()
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()

    var showRecent by remember { mutableStateOf(false) }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item { AppHeader(logo = "FIP", onBack = onBack) }

        item {
            StationList(
                stations = stations,
                selected = currentStation,
                lastPlayed = lastPlayed,
                onSelect = {
                    viewModel.selectStation(it)
                    showRecent = false
                }
            )
        }

        item {
            NowPlayingCard(
                track = track,
                loading = loading,
                isPlaying = isPlaying,
                onTogglePlayback = { viewModel.togglePlayback() },
                stationId = currentStation,
                playlists = playlists,
                defaults = defaults,
                saveStatus = saveStatus,
                playStatus = playStatus,
                onPrepareSave = { viewModel.prepareSaveDialog() },
                onSave = { playlistId, remember ->
                    track?.let { viewModel.saveTrackToPlaylist(it, currentStation, playlistId, remember) }
                },
                onResetSave = { viewModel.resetSaveStatus() },
                onPlay = { track?.let { viewModel.playTrackOnSpotify(it) } }
            )
        }

        item {
            LyricsPanel(
                lyrics = lyrics,
                loading = lyricsLoading,
                endsAt = track?.ends_at
            )
        }

        item {
            TextButton(onClick = { showRecent = !showRecent }) {
                Text(if (showRecent) "▲ Hide recent" else "▼ Recently played")
            }
        }

        if (showRecent) {
            if (recentTracks.isEmpty()) {
                item {
                    Text(
                        "No recent tracks found.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                items(recentTracks.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { t ->
                            Box(modifier = Modifier.weight(1f)) {
                                RecentTrackCard(
                                    track = t,
                                    stationId = currentStation,
                                    playlists = playlists,
                                    defaults = defaults,
                                    saveStatus = saveStatus,
                                    onPrepareSave = { viewModel.prepareSaveDialog() },
                                    onSave = { playlistId, remember -> viewModel.saveTrackToPlaylist(t, currentStation, playlistId, remember) },
                                    onResetSave = { viewModel.resetSaveStatus() }
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}