package com.app.radioapp

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.app.radioapp.ui.theme.RadioAppTheme
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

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

                // The landing page covers the home page while it loads its
                // songs and covers underneath, so it appears complete
                var homeReady by rememberSaveable { mutableStateOf(false) }
                var landingDone by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    if (landingDone) return@LaunchedEffect
                    val started = System.currentTimeMillis()
                    // A slow or unreachable server must not keep it up forever
                    withTimeoutOrNull(LANDING_MAX_MS.milliseconds) {
                        snapshotFlow { homeReady }.first { it }
                    }
                    delay((LANDING_MIN_MS - (System.currentTimeMillis() - started)).milliseconds)
                    landingDone = true
                }

                Box(Modifier.fillMaxSize()) {
                    // Each screen keeps clear of the status and navigation bars
                    // itself, so the docked controls can reach the bottom edge.
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        contentWindowInsets = WindowInsets(0)
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = "home",
                            modifier = Modifier.padding(innerPadding)
                        ) {

                            composable("home") {
                                val viewModel: HomeViewModel = viewModel()
                                HomeScreen(
                                    viewModel = viewModel,
                                    onSelectFip = { navController.navigate("fip") },
                                    onSelectFranceMusique = { navController.navigate("francemusique") },
                                    onSelectRp = { navController.navigate("rp") },
                                    onSelectSoma = { navController.navigate("somafm") },
                                    onSelectLinn = { navController.navigate("linn") },
                                    onSelectStation = { id -> navController.navigate("station/$id") },
                                    onReady = { homeReady = true }
                                )
                            }

                            composable("fip") {
                                val viewModel: FipViewModel = viewModel()
                                RadioScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("francemusique") {
                                val viewModel: FranceMusiqueViewModel = viewModel()
                                RadioScreen(
                                    viewModel = viewModel,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("rp") {
                                val viewModel: RpViewModel = viewModel()
                                RpScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
                            }

                            composable("somafm") {
                                val viewModel: SomaViewModel = viewModel()
                                SomaScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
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
                    if (!landingDone) LandingPage()
                }
            }
        }
    }
}

private const val LANDING_MIN_MS = 2000L   // as long as the landing page always showed
private const val LANDING_MAX_MS = 10000L

@Composable
fun RadioScreen(viewModel: RadioViewModel, onBack: () -> Unit) {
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
    val syncedLyrics by viewModel.syncedLyrics.collectAsState()
    val lyricsLoading by viewModel.lyricsLoading.collectAsState()

    PlayerScreen(
        name = viewModel.brand.name,
        onBack = onBack,
        label = liveLabel(loading, track),
        track = track,
        playing = isPlaying,
        onTogglePlay = { viewModel.togglePlayback() },
        stationId = currentStation,
        recent = recentTracks,
        lyrics = lyrics,
        syncedLyrics = syncedLyrics,
        lyricsLoading = lyricsLoading,
        onRefresh = { viewModel.refreshNow() },
        listenClock = viewModel.listenClock,
        refreshLabel = "↻ Refresh",
        channels = ChannelRowState(stations, currentStation, lastPlayed) { viewModel.selectStation(it) },
        spotify = SpotifyState(
            playlists, defaults, saveStatus, playStatus,
            onPrepareSave = { viewModel.prepareSaveDialog() },
            onSave = { t, playlistId, remember -> viewModel.saveTrackToPlaylist(t, currentStation, playlistId, remember) },
            onResetSave = { viewModel.resetSaveStatus() },
            onPlay = { viewModel.playTrackOnSpotify(it) }
        )
    )
}
