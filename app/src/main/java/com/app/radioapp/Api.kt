package com.app.radioapp

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import com.app.radioapp.BuildConfig
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

// ── The API contract ────────────────────────────────────────────────
interface FipApi {

    @GET("api/stations")
    suspend fun getStations(@Query("brand") brand: String): List<Station>

    @GET("api/live/{stationId}")
    suspend fun getLiveTrack(@Path("stationId") stationId: String): Track

    @GET("api/recent/{stationId}")
    suspend fun getRecentTracks(@Path("stationId") stationId: String): List<Track>

    @POST("api/active")
    suspend fun setActiveStation(@Body body: ActiveBody)

    @POST("api/heartbeat")
    suspend fun heartbeat()

    @GET("api/recent-all")
    suspend fun getRecentAll(): Map<String, Track?>

    @GET("api/spotify/status")
    suspend fun getSpotifyStatus(): SpotifyStatusResponse

    @GET("api/spotify/lookup")
    suspend fun lookupSpotify(@Query("title") title: String, @Query("artist") artist: String): Track

    @GET("api/spotify/playlists")
    suspend fun getPlaylists(): List<Playlist>?

    @GET("api/spotify/defaults")
    suspend fun getDefaults(): Map<String, String>

    @POST("api/spotify/defaults")
    suspend fun setDefault(@Body body: DefaultBody): OkResponse

    @POST("api/spotify/save")
    suspend fun saveTrack(@Body body: SaveBody): SaveResult

    @POST("api/spotify/play")
    suspend fun playOnSpotify(@Body body: PlayBody): OkResponse

    @GET("api/likes")
    suspend fun getLikes(): LikesResponse

    @POST("api/likes")
    suspend fun likeSong(@Body body: LikeBody): LikeResult

    @POST("api/likes/remove")
    suspend fun unlikeSong(@Body body: UnlikeBody): UnlikeResult

    @POST("api/likes/playlist")
    suspend fun setLikesPlaylist(@Body body: LikesPlaylistBody): LikesPlaylistResult

    @POST("api/likes/sync")
    suspend fun syncLikes(): LikesSyncResult

    // From the top, or starting at one liked song
    @POST("api/likes/play")
    suspend fun playLikes(@Body body: PlayLikesBody): OkResponse

    @POST("api/beograd/recognize")
    suspend fun recognizeBeograd(): BeogradRecognizeResponse

    @GET("api/beograd/recent")
    suspend fun getBeogradRecent(): List<Track>

    @GET("api/lyrics")
    suspend fun getLyrics(
        @Query("title") title: String,
        @Query("artist") artist: String,
        // The song's length on air in seconds, so the server picks the
        // version whose timings fit; left out when not known
        @Query("duration") duration: Int?
    ): LyricsResponse

    @GET("api/custom-stations")
    suspend fun getCustomStations(): List<CustomStation>

    @POST("api/custom/{stationId}/recognize")
    suspend fun recognizeCustom(@Path("stationId") stationId: String): BeogradRecognizeResponse

    @GET("api/custom/{stationId}/recent")
    suspend fun getCustomRecent(@Path("stationId") stationId: String): List<Track>

    @GET("api/rp/channels")
    suspend fun getRpChannels(): List<RpChannel>

    @GET("api/rp/live/{chan}")
    suspend fun getRpLive(@Path("chan") chan: Int): Track

    @GET("api/rp/recent/{chan}")
    suspend fun getRpRecent(@Path("chan") chan: Int): List<Track>

    @GET("api/rp/recent-all")
    suspend fun getRpRecentAll(): Map<String, Track?>

    @GET("api/soma/channels")
    suspend fun getSomaChannels(): List<SomaChannel>

    @GET("api/soma/live/{cid}")
    suspend fun getSomaLive(@Path("cid") cid: String): Track

    @GET("api/soma/recent/{cid}")
    suspend fun getSomaRecent(@Path("cid") cid: String): List<Track>

    @GET("api/soma/recent-all")
    suspend fun getSomaRecentAll(): Map<String, Track?>

    @GET("api/linn/channels")
    suspend fun getLinnChannels(): List<LinnChannel>

    @GET("api/linn/live/{cid}")
    suspend fun getLinnLive(@Path("cid") cid: String): Track

    @GET("api/linn/recent/{cid}")
    
    suspend fun getLinnRecent(@Path("cid") cid: String): List<Track>

    @GET("api/linn/recent-all")
    suspend fun getLinnRecentAll(): Map<String, Track?>

}


data class BeogradRecognizeResponse(
    val recognized: Boolean = false,
    val track: Track? = null,
    val error: String? = null
)
data class DefaultBody(val station_id: String, val playlist_id: String)
data class SaveBody(val title: String, val artist: String, val playlist_id: String)
data class PlayBody(val title: String, val artist: String)
data class SaveResult(val saved: Boolean = false)
data class LikeBody(
    val title: String, val artist: String, val album: String, val image: String?,
    val station_id: String?, val station_name: String?
)
data class UnlikeBody(val id: String)
data class LikesPlaylistBody(val playlist_id: String, val name: String)
data class PlayLikesBody(val track_uri: String?)
data class OkResponse(val ok: Boolean = false)

// Request body for setting the active station
data class ActiveBody(val station_id: String)

data class LyricsResponse(
    val lyrics: String? = null,
    // Time-stamped lines, "[mm:ss.xx] text", when the server has them
    val synced: String? = null
)

// ── The client that builds it ───────────────────────────────────────
object ApiClient {
    // Your backend's Tailscale IP — change if it differs
    private const val BASE_URL = BuildConfig.BASE_URL

    // The server tries several lyrics sites and recognition services in turn,
    // which can take longer than the 10 seconds OkHttp waits by default
    private val http = OkHttpClient.Builder()
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val api: FipApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FipApi::class.java)
    }
}
/** The server's answer, or null when the request fails */
suspend fun <T> orNull(call: suspend () -> T): T? = try {
    call()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    println("Request failed: ${e.message}")
    null
}
