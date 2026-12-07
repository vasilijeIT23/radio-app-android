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
import androidx.media3.common.MediaMetadata
import kotlin.time.Duration.Companion.milliseconds


private val STREAM_URLS = mapOf(
    "FIP"                to "https://icecast.radiofrance.fr/fip-midfi.mp3",
    "FIP_ROCK"           to "https://icecast.radiofrance.fr/fiprock-midfi.mp3",
    "FIP_JAZZ"           to "https://icecast.radiofrance.fr/fipjazz-midfi.mp3",
    "FIP_GROOVE"         to "https://icecast.radiofrance.fr/fipgroove-midfi.mp3",
    "FIP_WORLD"          to "https://icecast.radiofrance.fr/fipworld-midfi.mp3",
    "FIP_REGGAE"         to "https://icecast.radiofrance.fr/fipreggae-midfi.mp3",
    "FIP_ELECTRO"        to "https://icecast.radiofrance.fr/fipelectro-midfi.mp3",
    "FIP_METAL"          to "https://icecast.radiofrance.fr/fipmetal-midfi.mp3",
    "FIP_POP"            to "https://icecast.radiofrance.fr/fippop-midfi.mp3",
    "FIP_HIP_HOP"        to "https://icecast.radiofrance.fr/fiphiphop-midfi.mp3",
    "FIP_CULTES"         to "https://icecast.radiofrance.fr/fipcultes-midfi.mp3",
    "FIP_NOUVEAUTES"     to "https://icecast.radiofrance.fr/fipnouveautes-midfi.mp3",
    "FIP_SACREFRANCAIS"  to "https://icecast.radiofrance.fr/fipsacrefrancais-midfi.mp3",
)


class RadioViewModel(application: Application) : AndroidViewModel(application) {

    private val _stations = MutableStateFlow<List<Station>>(emptyList())
    val stations: StateFlow<List<Station>> = _stations

    private val _currentStation = MutableStateFlow("FIP_CULTES")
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

    private val _lyrics = MutableStateFlow<String?>(null)
    val lyrics: StateFlow<String?> = _lyrics

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading

    private var currentStreamUrl: String? = null

    private var pollJob: Job? = null

    private var controller: MediaController? = null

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
            { controller = controllerFuture.get() },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun playStream(stationId: String) {
        val url = STREAM_URLS[stationId] ?: return
        currentStreamUrl = url
        controller?.apply {
            setMediaItem(buildMediaItem(url, null))
            prepare()
            playWhenReady = true
        }
        _isPlaying.value = true
    }

    private fun loadStations() {
        viewModelScope.launch {
            try {
                _stations.value = ApiClient.api.getStations()
            } catch (e: Exception) {
                println("Failed to load stations: ${e.message}")
            }
        }
    }

    fun selectStation(stationId: String) {
        _currentStation.value = stationId
        _loading.value = true
        _track.value = null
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

    fun togglePlayback() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
            _isPlaying.value = false
        } else {
            c.play()
            _isPlaying.value = true
        }
    }

    private suspend fun pollLoop(stationId: String) {
        while (true) {
            try {
                val newTrack = ApiClient.api.getLiveTrack(stationId)
                val titleChanged = newTrack.title != _track.value?.title
                _track.value = newTrack
                currentStreamUrl?.let { url -> controller?.replaceMediaItem(0, buildMediaItem(url, newTrack)) }
                _loading.value = false

                if (titleChanged) {
                    fetchLyrics(newTrack)
                }

                val endsAt = newTrack.ends_at
                if (endsAt != null) {
                    val msUntilEnd = (endsAt * 1000).toLong() - System.currentTimeMillis()
                    delay(maxOf(msUntilEnd + 2000, 5000).milliseconds)
                } else {
                    delay(30000.milliseconds)
                }
            } catch (e: Exception) {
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
                _saveStatus.value = if (res.saved) SaveStatus.Saved else SaveStatus.Error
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

    private fun fetchLyrics(track: Track) {
        val title = track.title
        val artist = track.artist
        if (title.isNullOrBlank() || artist.isNullOrBlank()) {
            _lyrics.value = null
            return
        }

        viewModelScope.launch {
            _lyricsLoading.value = true
            _lyrics.value = null
            try {
                val response = ApiClient.api.getLyrics(title, artist)
                _lyrics.value = response.lyrics
            } catch (e: Exception) {
                println("Lyrics fetch failed: ${e.message}")
                _lyrics.value = null
            } finally {
                _lyricsLoading.value = false
            }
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