package com.app.radioapp

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Linn's streaminfo endpoint gives no song timing, so there's nothing to
// schedule against — just poll on a fixed interval.
private const val LINN_POLL_INTERVAL = 20000L
private const val DEFAULT_CID = "LINN"

class LinnViewModel(application: Application) : AndroidViewModel(application) {

    private val _channels = MutableStateFlow<List<LinnChannel>>(emptyList())
    val channels: StateFlow<List<LinnChannel>> = _channels

    private val _currentCid = MutableStateFlow(DEFAULT_CID)
    val currentCid: StateFlow<String> = _currentCid

    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _lastPlayed = MutableStateFlow<Map<String, Track>>(emptyMap())
    val lastPlayed: StateFlow<Map<String, Track>> = _lastPlayed

    private val _recentTracks = MutableStateFlow<List<Track>>(emptyList())
    val recentTracks: StateFlow<List<Track>> = _recentTracks

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists

    private val _defaults = MutableStateFlow<Map<String, String>>(emptyMap())
    val defaults: StateFlow<Map<String, String>> = _defaults

    private val _saveStatus = MutableStateFlow(SaveStatus.Idle)
    val saveStatus: StateFlow<SaveStatus> = _saveStatus

    private val _playStatus = MutableStateFlow(PlayStatus.Idle)
    val playStatus: StateFlow<PlayStatus> = _playStatus

    private val _lyrics = MutableStateFlow<String?>(null)
    val lyrics: StateFlow<String?> = _lyrics

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading

    private var pollJob: Job? = null
    private var controller: MediaController? = null

    init {
        connectController()
        loadChannels()
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                controller = controllerFuture.get()
                _channels.value.find { it.id == _currentCid.value }?.let { playChannel(it) }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun loadChannels() {
        viewModelScope.launch {
            try {
                _channels.value = ApiClient.api.getLinnChannels()
                selectChannel(_currentCid.value)
            } catch (e: Exception) {
                println("Failed to load Linn channels: ${e.message}")
            }
        }
        loadRecentAll()
    }

    fun selectChannel(cid: String) {
        _currentCid.value = cid
        _loading.value = true
        _track.value = null
        _lyrics.value = null

        loadRecentTracks(cid)
        loadRecentAll()

        _channels.value.find { it.id == cid }?.let { playChannel(it) }

        pollJob?.cancel()
        pollJob = viewModelScope.launch { pollLoop(cid) }
    }

    private fun playChannel(channel: LinnChannel) {
        val c = controller ?: return
        c.setMediaItem(buildMediaItem(channel, _track.value))
        c.prepare()
        c.playWhenReady = true
        _isPlaying.value = true
    }

    private fun buildMediaItem(channel: LinnChannel, track: Track?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: channel.name)
            .setArtist(track?.artist ?: "Linn")
            .apply { track?.image?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder().setUri(channel.stream_url).setMediaMetadata(metadata).build()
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

    private suspend fun pollLoop(cid: String) {
        while (true) {
            try {
                val newTrack = ApiClient.api.getLinnLive(cid)
                val titleChanged = _track.value?.title != newTrack.title
                _track.value = newTrack
                _loading.value = false

                if (titleChanged) {
                    fetchLyrics(newTrack)
                    loadRecentTracks(cid)
                    _channels.value.find { it.id == cid }?.let { ch ->
                        controller?.replaceMediaItem(0, buildMediaItem(ch, newTrack))
                    }
                }
            } catch (e: Exception) {
                println("Linn poll error: ${e.message}")
            }
            delay(LINN_POLL_INTERVAL)
        }
    }

    private fun loadRecentTracks(cid: String) {
        viewModelScope.launch {
            try { _recentTracks.value = ApiClient.api.getLinnRecent(cid) }
            catch (e: Exception) { println("Failed to load Linn recent: ${e.message}") }
        }
    }

    private fun loadRecentAll() {
        viewModelScope.launch {
            try {
                _lastPlayed.value = ApiClient.api.getLinnRecentAll()
                    .filterValues { it != null }
                    .mapValues { it.value!! }
            } catch (e: Exception) {
                println("Failed to load Linn recent-all: ${e.message}")
            }
        }
    }

    private fun fetchLyrics(track: Track) {
        viewModelScope.launch {
            _lyrics.value = null
            _lyricsLoading.value = true
            try {
                _lyrics.value = ApiClient.api.getLyrics(
                    track.title ?: "", track.artist ?: ""
                ).lyrics
            } catch (e: Exception) {
                _lyrics.value = null
            }
            _lyricsLoading.value = false
        }
    }

    // ── Spotify actions ─────────────────────────────────────────────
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

    fun saveTrackToPlaylist(track: Track, playlistId: String, remember: Boolean) {
        val sid = _currentCid.value
        viewModelScope.launch {
            _saveStatus.value = SaveStatus.Saving
            try {
                if (remember) {
                    ApiClient.api.setDefault(DefaultBody(sid, playlistId))
                    _defaults.value += (sid to playlistId)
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

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
        controller?.release()
    }
}