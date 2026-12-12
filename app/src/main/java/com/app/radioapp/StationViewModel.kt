package com.app.radioapp

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private const val BUFFER_DELAY_MS   = 15000L
private const val SCHEDULE_AHEAD_MS = 15000L
private const val NO_TIMING_DELAY   = 15000L
private const val MAX_FAILURES      = 5
private const val RETRY_DELAY_MS    = 30000L

class StationViewModel(application: Application) : AndroidViewModel(application) {

    enum class RecognitionStatus { Idle, Recognizing, Retrying, Playing, Failed, RateLimit }

    private val _station = MutableStateFlow<CustomStation?>(null)
    val station: StateFlow<CustomStation?> = _station

    private val _status = MutableStateFlow(RecognitionStatus.Idle)
    val status: StateFlow<RecognitionStatus> = _status

    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track

    private val _recentTracks = MutableStateFlow<List<Track>>(emptyList())
    val recentTracks: StateFlow<List<Track>> = _recentTracks

    private val _isAudioPlaying = MutableStateFlow(false)
    val isAudioPlaying: StateFlow<Boolean> = _isAudioPlaying

    private val _isAudioBuffering = MutableStateFlow(false)
    val isAudioBuffering: StateFlow<Boolean> = _isAudioBuffering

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

    // When the audio you hear went out live, for the timed lyrics; each
    // station remembers its own delay
    val listenClock = ListenClock(application)

    private var recognizeJob: Job? = null
    private var failureCount = 0
    private var controller: MediaController? = null
    private var stationId: String? = null

    init {
        connectController()
    }

    /** Called once from the screen with the id from the nav route. */
    fun load(id: String) {
        if (stationId == id) return
        stationId = id
        listenClock.useStation(id)
        viewModelScope.launch {
            try {
                _station.value = ApiClient.api.getCustomStations().find { it.id == id }
            } catch (e: Exception) {
                println("Failed to load station $id: ${e.message}")
            }
        }
        loadRecentTracks()
    }

    private fun connectController() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                controller = controllerFuture.get()
                listenClock.attach(controller)
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun loadRecentTracks() {
        val id = stationId ?: return
        viewModelScope.launch {
            try { _recentTracks.value = ApiClient.api.getCustomRecent(id) }
            catch (e: Exception) { println("Failed to load recent: ${e.message}") }
        }
    }

    // ── Playback drives recognition ─────────────────────────────────
    fun toggleAudio() {
        val c = controller ?: return
        val st = _station.value ?: return

        if (_isAudioPlaying.value) {
            c.pause()
            _isAudioPlaying.value = false
            stopRecognition()
            return
        }

        _isAudioBuffering.value = true
        c.setMediaItem(buildMediaItem(st, _track.value))
        c.prepare()
        listenClock.streamOpened()

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    if (st.stream_type == "hls") {
                        val dur = c.duration
                        if (dur != C.TIME_UNSET && dur > 0) {
                            c.seekTo(maxOf(dur - BUFFER_DELAY_MS, 0L))
                        }
                    }
                    c.playWhenReady = true
                    _isAudioPlaying.value = true
                    _isAudioBuffering.value = false
                    c.removeListener(this)
                    startRecognition()
                }
            }
        }
        c.addListener(listener)
    }

    private fun buildMediaItem(st: CustomStation, track: Track?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: st.name)
            .setArtist(track?.artist ?: "")
            .apply { track?.image?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder().setUri(st.stream_url).setMediaMetadata(metadata).build()
    }

    private fun startRecognition() {
        failureCount = 0
        recognizeJob?.cancel()
        recognizeJob = viewModelScope.launch { recognize(isRetry = false) }
    }

    private fun stopRecognition() {
        recognizeJob?.cancel()
        _status.value = RecognitionStatus.Idle
    }

    /** Recognise the song again now, without waiting for the next scheduled check */
    fun recognizeNow() {
        if (_station.value == null) return
        failureCount = 0
        recognizeJob?.cancel()
        val keepGoing = _isAudioPlaying.value
        recognizeJob = viewModelScope.launch { recognize(isRetry = false, keepGoing = keepGoing) }
    }

    private suspend fun recognize(isRetry: Boolean, keepGoing: Boolean = true) {
        val id = stationId ?: return
        _status.value = if (isRetry) RecognitionStatus.Retrying else RecognitionStatus.Recognizing

        try {
            val res = ApiClient.api.recognizeCustom(id)

            if (res.error == "rate_limit") {
                _status.value = RecognitionStatus.RateLimit
                return
            }

            if (!res.recognized || res.track == null) {
                failureCount += 1
                if (failureCount >= MAX_FAILURES) {
                    _status.value = RecognitionStatus.Failed
                    return
                }
                if (!keepGoing) {
                    _status.value = if (_track.value != null) RecognitionStatus.Playing else RecognitionStatus.Failed
                    return
                }
                _status.value = if (_track.value != null) RecognitionStatus.Playing else RecognitionStatus.Retrying
                scheduleRetry(RETRY_DELAY_MS, isRetry = true)
                return
            }

            failureCount = 0
            val newTrack = res.track
            val titleChanged = songKey(newTrack) != songKey(_track.value)
            _track.value = newTrack
            _status.value = RecognitionStatus.Playing

            if (titleChanged) {
                loadRecentTracks()
                lyricsLoader.load(newTrack)
                _station.value?.let { st ->
                    controller?.replaceMediaItem(0, buildMediaItem(st, newTrack))
                }
            }

            val endsAt = newTrack.ends_at
            val delayMs = if (endsAt != null) {
                val msLeft = (endsAt * 1000).toLong() - System.currentTimeMillis()
                maxOf(msLeft - SCHEDULE_AHEAD_MS, 5000L)
            } else NO_TIMING_DELAY
            if (keepGoing) scheduleRetry(delayMs, isRetry = false)

        } catch (e: Exception) {
            // The server answers 429 when the recognition limit is reached
            if (e is retrofit2.HttpException && e.code() == 429) {
                _status.value = RecognitionStatus.RateLimit
                return
            }
            failureCount += 1
            if (failureCount >= MAX_FAILURES || !keepGoing) {
                _status.value = RecognitionStatus.Failed
                return
            }
            scheduleRetry(RETRY_DELAY_MS, isRetry = true)
        }
    }

    private fun scheduleRetry(delayMs: Long, isRetry: Boolean) {
        recognizeJob = viewModelScope.launch {
            delay(delayMs)
            recognize(isRetry)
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
        val id = stationId ?: return
        viewModelScope.launch {
            _saveStatus.value = SaveStatus.Saving
            try {
                if (remember) {
                    ApiClient.api.setDefault(DefaultBody(id, playlistId))
                    _defaults.value = _defaults.value + (id to playlistId)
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

    override fun onCleared() {
        super.onCleared()
        recognizeJob?.cancel()
        controller?.release()
    }
}