package com.app.radioapp

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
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

private const val FIRST_CHANNEL = "groovesalad"
// SomaFM gives when a song started but not its length; the server adds the
// length from Spotify, and without it the song is checked this often
private const val NO_TIMING_DELAY_MS = 20000L

class SomaViewModel(application: Application) : AndroidViewModel(application) {

    private val _channels = MutableStateFlow<List<SomaChannel>>(emptyList())
    val channels: StateFlow<List<SomaChannel>> = _channels

    // The last station and genre picked, for next time
    private val prefs = application.getSharedPreferences("somafm", Context.MODE_PRIVATE)

    private val _currentId = MutableStateFlow(prefs.getString("channel", null) ?: FIRST_CHANNEL)
    val currentId: StateFlow<String> = _currentId

    // The genre the stations are narrowed to; null shows them all
    private val _genre = MutableStateFlow(prefs.getString("genre", null))
    val genre: StateFlow<String?> = _genre

    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    // What each channel is playing, for the station row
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

    // Lyrics of the song on screen; a newer song cancels the older request
    private val lyricsLoader = LyricsLoader(viewModelScope)
    val lyrics: StateFlow<String?> = lyricsLoader.lyrics
    val syncedLyrics: StateFlow<String?> = lyricsLoader.synced
    val lyricsLoading: StateFlow<Boolean> = lyricsLoader.loading

    // When the audio you hear went out live, for the timed lyrics. All SomaFM
    // channels share one remembered delay.
    val listenClock = ListenClock(application).apply { useStation("SOMA") }

    private var pollJob: Job? = null
    private var controller: MediaController? = null

    // When playback was paused, to start again at the live point after long pauses
    private var pausedAt: Long? = null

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
                listenClock.attach(controller)
                // Channels may already be loaded by now — start playing if so
                currentChannel()?.let { playChannel(it) }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun currentChannel(): SomaChannel? = _channels.value.find { it.id == _currentId.value }

    private fun loadChannels() {
        viewModelScope.launch {
            try {
                val channels = ApiClient.api.getSomaChannels()
                _channels.value = channels
                // The station remembered from before may be gone
                if (channels.none { it.id == _currentId.value }) _currentId.value = FIRST_CHANNEL
                selectChannel(_currentId.value)
            } catch (e: Exception) {
                println("Failed to load SomaFM channels: ${e.message}")
            }
        }
        loadRecentAll()
    }

    fun selectGenre(genre: String?) {
        _genre.value = genre
        prefs.edit().putString("genre", genre).apply()
    }

    fun selectChannel(id: String) {
        _currentId.value = id
        prefs.edit().putString("channel", id).apply()
        _loading.value = true
        _track.value = null
        lyricsLoader.clear()

        loadRecentTracks(id)
        loadRecentAll()

        currentChannel()?.let { playChannel(it) }

        pollJob?.cancel()
        pollJob = viewModelScope.launch { pollLoop(id) }
    }

    private fun playChannel(channel: SomaChannel) {
        val c = controller ?: return
        c.setMediaItem(buildMediaItem(channel, _track.value))
        c.prepare()
        c.playWhenReady = true
        listenClock.streamOpened()
        pausedAt = null
        _isPlaying.value = true
    }

    private fun buildMediaItem(channel: SomaChannel, track: Track?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: channel.title)
            .setArtist(track?.artist ?: "SomaFM")
            .apply { (track?.image ?: channel.image)?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder().setUri(channel.stream_url).setMediaMetadata(metadata).build()
    }

    /** Ask the server for the current song now, instead of waiting for the next check */
    fun refreshNow() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch { pollLoop(_currentId.value) }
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
            currentChannel()?.let { playChannel(it) }
        }
    }

    private suspend fun pollLoop(id: String) {
        while (true) {
            try {
                val newTrack = ApiClient.api.getSomaLive(id)
                val titleChanged = songKey(newTrack) != songKey(_track.value)
                _track.value = newTrack
                _loading.value = false

                if (titleChanged) {
                    lyricsLoader.load(newTrack)
                    loadRecentTracks(id)
                    loadRecentAll()
                    currentChannel()?.let { ch ->
                        controller?.replaceMediaItem(0, buildMediaItem(ch, newTrack))
                    }
                }

                val endsAt = newTrack.ends_at
                val delayMs = if (endsAt != null) {
                    maxOf((endsAt * 1000).toLong() - System.currentTimeMillis() + 2000, 5000L)
                } else NO_TIMING_DELAY_MS
                delay(delayMs)
            } catch (e: Exception) {
                if (e is retrofit2.HttpException && e.code() == 404 && _track.value == null) {
                    _loading.value = false
                }
                println("SomaFM poll error: ${e.message}")
                delay(15000)
            }
        }
    }

    private fun loadRecentTracks(id: String) {
        viewModelScope.launch {
            try { _recentTracks.value = ApiClient.api.getSomaRecent(id) }
            catch (e: Exception) { println("Failed to load SomaFM recent: ${e.message}") }
        }
    }

    private fun loadRecentAll() {
        viewModelScope.launch {
            try {
                _lastPlayed.value = ApiClient.api.getSomaRecentAll()
                    .filterValues { it != null }
                    .mapValues { it.value!! }
            } catch (e: Exception) {
                println("Failed to load SomaFM recent-all: ${e.message}")
            }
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

    fun stationId(): String = "SOMA_${_currentId.value}"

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
