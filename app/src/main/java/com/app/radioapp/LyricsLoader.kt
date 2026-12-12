package com.app.radioapp

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The lyrics of the song on screen. Only one request runs at a time: a new
 * song, or a station change, cancels the request for the song before it, so
 * a slow or failed answer for an old song can never replace the lyrics of
 * the one playing now.
 */
class LyricsLoader(private val scope: CoroutineScope) {

    private val _lyrics = MutableStateFlow<String?>(null)
    val lyrics: StateFlow<String?> = _lyrics

    // Time-stamped lyrics ("[mm:ss.xx] line"), when the server has them
    private val _synced = MutableStateFlow<String?>(null)
    val synced: StateFlow<String?> = _synced

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading

    private var job: Job? = null

    /** Show the lyrics of [track], or nothing when it has no title or artist */
    fun load(track: Track?) {
        job?.cancel()
        _lyrics.value = null
        _synced.value = null

        val title = track?.title
        val artist = track?.artist
        if (title.isNullOrBlank() || artist.isNullOrBlank()) {
            _loading.value = false
            return
        }

        // How long the song runs on air, unless that is only a guess
        val start = track?.starts_at
        val end = track?.ends_at
        val duration = if (start != null && end != null && track?.estimated != true)
            (end - start).roundToInt().takeIf { it > 0 } else null

        _loading.value = true
        job = scope.launch {
            // One more try after a short pause when the request itself fails;
            // an answer without lyrics is final
            val response = orNull { ApiClient.api.getLyrics(title, artist, duration) } ?: run {
                delay(RETRY_DELAY_MS)
                orNull { ApiClient.api.getLyrics(title, artist, duration) }
            }
            _lyrics.value = response?.lyrics
            _synced.value = response?.synced
            _loading.value = false
        }
    }

    /** Forget the lyrics shown, and stop any request still running */
    fun clear() = load(null)

    private companion object {
        const val RETRY_DELAY_MS = 3000L
    }
}
