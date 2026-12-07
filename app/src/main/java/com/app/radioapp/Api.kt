package com.app.radioapp

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import com.app.radioapp.BuildConfig

// ── The API contract ────────────────────────────────────────────────
interface FipApi {

    @GET("api/stations")
    suspend fun getStations(): List<Station>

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

    @POST("api/beograd/recognize")
    suspend fun recognizeBeograd(): BeogradRecognizeResponse

    @GET("api/beograd/recent")
    suspend fun getBeogradRecent(): List<Track>

    @GET("api/lyrics")
    suspend fun getLyrics(
        @Query("title") title: String,
        @Query("artist") artist: String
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
data class OkResponse(val ok: Boolean = false)

// Request body for setting the active station
data class ActiveBody(val station_id: String)

data class LyricsResponse(
    val lyrics: String? = null
)

// ── The client that builds it ───────────────────────────────────────
object ApiClient {
    // Your backend's Tailscale IP — change if it differs
    private const val BASE_URL = BuildConfig.BASE_URL

    val api: FipApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FipApi::class.java)
    }
}