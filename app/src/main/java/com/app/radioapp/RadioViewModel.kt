package com.app.radioapp


import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.flow.asStateFlow
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.MediaMetadata
import kotlin.time.Duration.Companion.milliseconds

/** The screen of one Radio France brand (FIP, France Musique): its channels and player */
open class RadioViewModel(application: Application, val brand: RadioFranceBrand) : AndroidViewModel(application) {

    private val _stations = MutableStateFlow<List<Station>>(emptyList())
    val stations: StateFlow<List<Station>> = _stations

    private val _currentStation = MutableStateFlow(brand.firstStation)
    val currentStation: StateFlow<String> = _currentStation

    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _lastPlayed = MutableStateFlow<Map<String, Track>>(emptyMap())
    val lastPlayed: StateFlow<Map<String, Track>> = _lastPlayed

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists

    private val _defaults = MutableStateFlow<Map<String, String>>(emptyMap())
    val defaults: StateFlow<Map<String, String>> = _defaults

    private val _saveStatus = MutableStateFlow(SaveStatus.Idle)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus

    private val _playStatus = MutableStateFlow(PlayStatus.Idle)
    val playStatus: StateFlow<PlayStatus> = _playStatus

    private val _recentTracks = MutableStateFlow<List<Track>>(emptyList())
    val recentTracks: StateFlow<List<Track>> = _recentTracks

    // Lyrics of the song on screen; a newer song cancels the older request
    private val lyricsLoader = LyricsLoader(viewModelScope)
    val lyrics: StateFlow<String?> = lyricsLoader.lyrics
    val syncedLyrics: StateFlow<String?> = lyricsLoader.synced
    val lyricsLoading: StateFlow<Boolean> = lyricsLoader.loading

    // When the audio you hear went out live, for the timed lyrics. All the
    // brand's channels share one remembered delay.
    val listenClock = ListenClock(application).apply { useStation(brand.id) }

    private var currentStreamUrl: String? = null

    private var pollJob: Job? = null

    private var controller: MediaController? = null

    // When playback was paused, to start again at the live point after long pauses
    private var pausedAt: Long? = null

    init {
        connectController()
        loadStations()
        loadRecentAll()
        selectStation(_currentStation.value)
        startHeartbeat()

    }

    private fun loadRecentTracks(stationId: String) {
        viewModelScope.launch {
            try { _recentTracks.value = ApiClient.api.getRecentTracks(stationId) }
            catch (e: Exception) { println("Failed to load recent tracks: ${e.message}") }
        }
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                controller = controllerFuture.get()
                listenClock.attach(controller)
                // The first station was chosen before the player was reachable
                if (_isPlaying.value) playStream(_currentStation.value)
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun playStream(stationId: String) {
        val url = brand.streams[stationId] ?: return
        currentStreamUrl = url
        controller?.let { c ->
            c.setMediaItem(buildMediaItem(url, _track.value))
            c.prepare()
            c.playWhenReady = true
            listenClock.streamOpened()
        }
        pausedAt = null
        _isPlaying.value = true
    }

    private fun loadStations() {
        viewModelScope.launch {
            try {
                // Only channels we have a stream for can be played
                _stations.value = ApiClient.api.getStations(brand.id).filter { it.id in brand.streams }
            } catch (e: Exception) {
                println("Failed to load stations: ${e.message}")
            }
        }
    }

    fun selectStation(stationId: String) {
        _currentStation.value = stationId
        _loading.value = true
        _track.value = null
        lyricsLoader.clear()
        loadRecentAll()
        loadRecentTracks(stationId)

        playStream(stationId)

        viewModelScope.launch {
            try { ApiClient.api.setActiveStation(ActiveBody(stationId)) }
            catch (e: Exception) { println("setActive failed: ${e.message}") }
        }

        pollJob?.cancel()
        pollJob = viewModelScope.launch { pollLoop(stationId) }
    }

    /** Ask the server for the current song now, instead of waiting for the next check */
    fun refreshNow() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch { pollLoop(_currentStation.value) }
    }

    fun togglePlayback() {
        val c = controller ?: return
        if (c.playWhenReady) {
            c.pause()
            _isPlaying.value = false
            pausedAt = SystemClock.elapsedRealtime()
        } else if (resumesInPlace(pausedAt, c)) {
            c.play()
            pausedAt = null
            _isPlaying.value = true
        } else {
            playStream(_currentStation.value)
        }
    }

    private suspend fun pollLoop(stationId: String) {
        while (true) {
            try {
                val newTrack = ApiClient.api.getLiveTrack(stationId)
                val titleChanged = songKey(newTrack) != songKey(_track.value)
                _track.value = newTrack
                currentStreamUrl?.let { url -> controller?.replaceMediaItem(0, buildMediaItem(url, newTrack)) }
                _loading.value = false

                if (titleChanged) {
                    lyricsLoader.load(newTrack)
                }

                val endsAt = newTrack.ends_at
                if (endsAt != null) {
                    val msUntilEnd = (endsAt * 1000).toLong() - System.currentTimeMillis()
                    delay(maxOf(msUntilEnd + 2000, 5000).milliseconds)
                } else {
                    delay(30000.milliseconds)
                }
            } catch (e: Exception) {
                // No song on air (talk, a whole concert): say so instead of
                // "Loading..." for as long as it lasts
                if (e is retrofit2.HttpException && e.code() == 404 && _track.value == null) {
                    _loading.value = false
                }
                println("Poll error: ${e.message}")
                delay(15000.milliseconds)
            }
        }
    }

    private fun startHeartbeat() {
        viewModelScope.launch {
            while (true) {
                try { ApiClient.api.heartbeat() } catch (e: Exception) { }
                delay(30000)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        controller?.release()
    }

    private fun loadRecentAll() {
        viewModelScope.launch {
            try {
                _lastPlayed.value = ApiClient.api.getRecentAll()
                    .filterValues { it != null }
                    .mapValues { it.value!! }
            } catch (e: Exception) {
                println("Failed to load recent-all: ${e.message}")
            }
        }
    }

    fun prepareSaveDialog() {
        viewModelScope.launch {
            try { _playlists.value = ApiClient.api.getPlaylists() ?: emptyList() }
            catch (e: Exception) { println("Failed to load playlists: ${e.message}") }
        }
        viewModelScope.launch {
            try { _defaults.value = ApiClient.api.getDefaults() }
            catch (e: Exception) { }
        }
    }

    fun saveTrackToPlaylist(track: Track, stationId: String, playlistId: String, remember: Boolean) {
        viewModelScope.launch {
            _saveStatus.value = SaveStatus.Saving
            try {
                if (remember) {
                    ApiClient.api.setDefault(DefaultBody(stationId, playlistId))
                    _defaults.value = _defaults.value + (stationId to playlistId)
                }
                val res = ApiClient.api.saveTrack(
                    SaveBody(track.title ?: "", track.artist ?: "", playlistId)
                )
                _saveStatus.value = if (res.saved) SaveStatus.Saved else SaveStatus.NotFound
            } catch (e: Exception) {
                _saveStatus.value = SaveStatus.Error
            }
        }
    }

    fun resetSaveStatus() { _saveStatus.value = SaveStatus.Idle }

    fun playTrackOnSpotify(track: Track) {
        viewModelScope.launch {
            _playStatus.value = PlayStatus.Loading
            try {
                ApiClient.api.playOnSpotify(PlayBody(track.title ?: "", track.artist ?: ""))
                _playStatus.value = PlayStatus.Playing
            } catch (e: Exception) {
                _playStatus.value = PlayStatus.Error
            }
            delay(3000)
            _playStatus.value = PlayStatus.Idle
        }
    }

    private fun buildMediaItem(url: String, track: Track?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: "")
            .setArtist(track?.artist ?: "")
            .apply { track?.image?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder().setUri(url).setMediaMetadata(metadata).build()
    }
}

class FipViewModel(application: Application) : RadioViewModel(application, FIP_BRAND)

class FranceMusiqueViewModel(application: Application) : RadioViewModel(application, FRANCE_MUSIQUE_BRAND)
