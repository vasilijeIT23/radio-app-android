package com.app.radioapp

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player

/**
 * When the audio you hear now went out live, so timed lyrics follow what
 * you hear rather than the station's clock. Two corrections:
 *
 *  - How far this phone has fallen behind the stream, measured: the time
 *    since the stream was opened minus the audio actually played. Buffering,
 *    network stalls and pauses all show up in it, and it changes as they
 *    happen.
 *  - A fixed delay per station, for the delay its own stream adds before
 *    the audio reaches the phone. Tapping the lyric line you hear sets it,
 *    and it is remembered.
 */
class ListenClock(context: Context) {

    private val prefs = context.getSharedPreferences("lyrics_sync", Context.MODE_PRIVATE)
    private var player: Player? = null
    private var station: String? = null
    private var openedAt: Long? = null       // SystemClock.elapsedRealtime()
    private var lastPosition = 0L

    // How much later than measured the lyrics should run, for this station
    var offsetMs = 0L
        private set

    fun attach(player: Player?) { this.player = player }

    /** Lyrics on [station] use that station's remembered delay */
    fun useStation(station: String) {
        this.station = station
        offsetMs = prefs.getLong(station, 0L)
    }

    /** The stream was just (re)opened, so playback starts at the live point */
    fun streamOpened() {
        openedAt = SystemClock.elapsedRealtime()
        lastPosition = 0L
    }

    /** How far behind the live stream the audio you hear is, in ms */
    fun lagMs(): Long {
        val p = player ?: return 0L
        // HLS streams carry their own clock and say how far from live they are
        if (p.isCurrentMediaItemLive) {
            val live = p.currentLiveOffset
            if (live != C.TIME_UNSET) return live.coerceAtLeast(0L)
        }
        val opened = openedAt ?: return 0L
        val now = SystemClock.elapsedRealtime()
        val position = p.currentPosition
        // The stream was reopened without us (after an error, say): it
        // started again at the live point
        if (position + 2000 < lastPosition) openedAt = now - position
        lastPosition = position
        return (now - (openedAt ?: opened) - position).coerceAtLeast(0L)
    }

    /** Epoch ms at which the audio you hear now went out live */
    fun heardNow(): Long = System.currentTimeMillis() - lagMs() - offsetMs

    /** The audio heard now went out live at [epochMs]: learn the station's delay */
    fun syncTo(epochMs: Long) = setOffset(System.currentTimeMillis() - lagMs() - epochMs)

    private fun setOffset(ms: Long) {
        offsetMs = ms
        station?.let { prefs.edit().putLong(it, ms).apply() }
    }
}

// Paused longer than this, a station has usually dropped the connection
private const val LIVE_AGAIN_AFTER_MS = 30_000L

/**
 * Whether play can carry on from what is buffered: only after a short pause
 * of ours. After a long one, or when the player stopped by itself (an error,
 * the stream ending), the stream is opened again at the live point.
 */
fun resumesInPlace(pausedAt: Long?, player: Player): Boolean =
    pausedAt != null &&
        SystemClock.elapsedRealtime() - pausedAt < LIVE_AGAIN_AFTER_MS &&
        player.playbackState.let { it == Player.STATE_READY || it == Player.STATE_BUFFERING }
