package com.app.radioapp

import android.app.Application
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.media3.common.MediaMetadata

private const val BEOGRAD_STREAM_URL = "https://rtsradio-live.morescreens.com/RTS_2_004/playlist.m3u8"
private const val BUFFER_DELAY_MS = 15000L
private const val SCHEDULE_AHEAD_MS = 15000L
private const val MAX_FAILURES = 5
private const val RETRY_DELAY_MS = 30000L

class BeogradViewModel(application: Application) : AndroidViewModel(application) {

    enum class RecognitionStatus { Idle, Recognizing, Retrying, Playing, Failed, RateLimit }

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

    private val _lyrics = MutableStateFlow<String?>(null)
    val lyrics: StateFlow<String?> = _lyrics

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading: StateFlow<Boolean> = _lyricsLoading

    private var audioStarted = false


    private var recognizeJob: Job? = null
    private var failureCount = 0
    private var controller: MediaController? = null

    val dummyTrack: Track = Track(title = "Unknown", artist = "Unknown", album = "Unknown",
        image = "https://tse1.mm.bing.net/th/id/OIP.-8teqbM-AowbMaUCr1GGlAHaHa?pid=Api",
        starts_at = null, ends_at = null, "", "", "")

    init {
        connectController()
        loadRecentTracks()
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

    private fun loadRecentTracks() {
        viewModelScope.launch {
            try { _recentTracks.value = ApiClient.api.getBeogradRecent() }
            catch (e: Exception) { println("Failed to load Beograd recent: ${e.message}") }
        }
    }

    // ── Recognition state machine ──────────────────────────────────
    fun startRecognition() {
        failureCount = 0
        recognizeJob?.cancel()
        recognizeJob = viewModelScope.launch { recognize(isRetry = false) }
    }

    fun stopRecognition() {
        recognizeJob?.cancel()
        _status.value = RecognitionStatus.Idle
    }

    private suspend fun recognize(isRetry: Boolean) {
        _status.value = if (isRetry) RecognitionStatus.Retrying else RecognitionStatus.Recognizing

        try {
            val res = ApiClient.api.recognizeBeograd()

            if (res.error == "rate_limit") {
                _status.value = RecognitionStatus.RateLimit
                return
            }

            if (!res.recognized || res.track == null) {
                failureCount += 1
                if (failureCount >= MAX_FAILURES) {
                    _track.value = dummyTrack
                    _status.value = RecognitionStatus.Failed

                    return
                }
                _status.value = if (_track.value != null) RecognitionStatus.Playing else RecognitionStatus.Retrying
                scheduleRetry(RETRY_DELAY_MS, isRetry = true)
                return
            }

            failureCount = 0
            val newTrack = res.track
            val titleChanged = _track.value?.title != newTrack.title
            _track.value = newTrack
            if (audioStarted) controller?.replaceMediaItem(0, buildMediaItem(newTrack))
            _status.value = RecognitionStatus.Playing
            if (titleChanged) {
                loadRecentTracks()
                fetchLyrics(newTrack)
            }

            val endsAt = newTrack.ends_at
            val delayMs = if (endsAt != null) {
                val msLeft = (endsAt * 1000).toLong() - System.currentTimeMillis()
                maxOf(msLeft - SCHEDULE_AHEAD_MS, 5000L)
            } else 15000L
            scheduleRetry(delayMs, isRetry = false)

        } catch (e: Exception) {
            failureCount += 1
            if (failureCount >= MAX_FAILURES) {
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

    // ── Audio playback (independent of recognition) ─────────────────
    fun toggleAudio() {
        val c = controller ?: return
        if (_isAudioPlaying.value) {
            c.pause()
            _isAudioPlaying.value = false
            return
        }

        _isAudioBuffering.value = true
        c.setMediaItem(buildMediaItem(_track.value))
        audioStarted = true
        c.prepare()

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = c.duration
                    if (dur != C.TIME_UNSET && dur > 0) {
                        c.seekTo(maxOf(dur - BUFFER_DELAY_MS, 0L))
                    }
                    c.playWhenReady = true
                    _isAudioPlaying.value = true
                    _isAudioBuffering.value = false
                    c.removeListener(this)
                }
            }
        }
        c.addListener(listener)
    }

    // ── Spotify save / play — same pattern as RadioViewModel ─────────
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
                val res = ApiClient.api.saveTrack(SaveBody(track.title ?: "", track.artist ?: "", playlistId))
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
                val response = ApiClient.api.getLyrics(title, artist, null)
                _lyrics.value = response.lyrics
            } catch (e: Exception) {
                println("Lyrics fetch failed: ${e.message}")
                _lyrics.value = null
            } finally {
                _lyricsLoading.value = false
            }
        }
    }

    private fun buildMediaItem(track: Track?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(track?.title ?: "Radio Beograd 202")
            .setArtist(track?.artist ?: "")
            .apply { track?.image?.let { setArtworkUri(Uri.parse(it)) } }
            .build()
        return MediaItem.Builder().setUri(BEOGRAD_STREAM_URL).setMediaMetadata(metadata).build()
    }
}