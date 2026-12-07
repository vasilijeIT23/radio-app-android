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
import kotlin.time.Duration.Companion.milliseconds

private const val DEFAULT_CHAN = 3   // The Globe

class RpViewModel(application: Application) : AndroidViewModel(application) {

    private val _channels = MutableStateFlow<List<RpChannel>>(emptyList())
    val channels: StateFlow<List<RpChannel>> = _channels

    private val _currentChan = MutableStateFlow(DEFAULT_CHAN)
    val currentChan: StateFlow<Int> = _currentChan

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
                // Channels may already be loaded by now — start playing if so
                _channels.value.find { it.chan == _currentChan.value }?.let { playChannel(it) }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun loadChannels() {
        viewModelScope.launch {
            try {
                _channels.value = ApiClient.api.getRpChannels()
                selectChannel(_currentChan.value)
            } catch (e: Exception) {
                println("Failed to load RP channels: ${e.message}")
            }
        }
        loadRecentAll()
    }

    fun selectChannel(chan: Int) {
        _currentChan.value = chan
        _loading.value = true
        _track.value = null
        _lyrics.value = null

        loadRecentTracks(chan)
        loadRecentAll()

        _channels.value.find { it.chan == chan }?.let { playChannel(it) }

        pollJob?.cancel()
        pollJob = viewModelScope.launch { pollLoop(chan) }
    }

    private fun playChannel(channel: RpChannel) {
        val c = controller ?: return
        c.setMediaItem(buildMediaItem(channel, _track.value))
        c.prepare()
        c.playWhenReady = true
        _isPlaying.value = true
    }

    private fun buildMediaItem(channel: RpChannel, track: Track?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: channel.title)
            .setArtist(track?.artist ?: "Radio Paradise")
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

    private suspend fun pollLoop(chan: Int) {
        while (true) {
            try {
                val newTrack = ApiClient.api.getRpLive(chan)
                val titleChanged = _track.value?.title != newTrack.title
                _track.value = newTrack
                _loading.value = false

                if (titleChanged) {
                    fetchLyrics(newTrack)
                    loadRecentTracks(chan)
                    _channels.value.find { it.chan == chan }?.let { ch ->
                        controller?.replaceMediaItem(0, buildMediaItem(ch, newTrack))
                    }
                }

                // RP gives exact ends_at, so poll right when the song finishes
                val endsAt = newTrack.ends_at
                val delayMs = if (endsAt != null) {
                    maxOf((endsAt * 1000).toLong() - System.currentTimeMillis() + 2000, 5000L)
                } else 20000L
                delay(delayMs)
            } catch (e: Exception) {
                println("RP poll error: ${e.message}")
                delay(15000)
            }
        }
    }

    private fun loadRecentTracks(chan: Int) {
        viewModelScope.launch {
            try { _recentTracks.value = ApiClient.api.getRpRecent(chan) }
            catch (e: Exception) { println("Failed to load RP recent: ${e.message}") }
        }
    }

    private fun loadRecentAll() {
        viewModelScope.launch {
            try {
                _lastPlayed.value = ApiClient.api.getRpRecentAll()
                    .filterValues { it != null }
                    .mapValues { it.value!! }
            } catch (e: Exception) {
                println("Failed to load RP recent-all: ${e.message}")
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

    fun stationId(): String = "RP_${_currentChan.value}"

    fun saveTrackToPlaylist(track: Track, playlistId: String, remember: Boolean) {
        val sid = stationId()
        viewModelScope.launch {
            _saveStatus.value = SaveStatus.Saving
            try {
                if (remember) {
                    ApiClient.api.setDefault(DefaultBody(sid, playlistId))
                    _defaults.value = _defaults.value + (sid to playlistId)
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
            delay(3000.milliseconds)
            _playStatus.value = PlayStatus.Idle
        }
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
        controller?.release()
    }
}