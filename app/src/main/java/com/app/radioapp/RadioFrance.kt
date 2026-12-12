package com.app.radioapp

/**
 * A Radio France brand that gets its own card. The server lists the brand's
 * channels; the streams are here because the API doesn't give them.
 */
class RadioFranceBrand(
    val id: String,              // the brand on the server, and the prefix of its channels
    val name: String,
    val firstStation: String,    // the channel the screen opens on
    val streams: Map<String, String>,
)

private fun stream(mount: String) = "https://icecast.radiofrance.fr/$mount-midfi.mp3"

val FIP_BRAND = RadioFranceBrand(
    id = "FIP",
    name = "FIP",
    firstStation = "FIP_CULTES",
    streams = mapOf(
        "FIP"               to stream("fip"),
        "FIP_ROCK"          to stream("fiprock"),
        "FIP_JAZZ"          to stream("fipjazz"),
        "FIP_GROOVE"        to stream("fipgroove"),
        "FIP_WORLD"         to stream("fipworld"),
        "FIP_REGGAE"        to stream("fipreggae"),
        "FIP_ELECTRO"       to stream("fipelectro"),
        "FIP_METAL"         to stream("fipmetal"),
        "FIP_POP"           to stream("fippop"),
        "FIP_HIP_HOP"       to stream("fiphiphop"),
        "FIP_CULTES"        to stream("fipcultes"),
        "FIP_NOUVEAUTES"    to stream("fipnouveautes"),
        "FIP_SACREFRANCAIS" to stream("fipsacrefrancais"),
    ),
)

val FRANCE_MUSIQUE_BRAND = RadioFranceBrand(
    id = "FRANCEMUSIQUE",
    name = "France Musique",
    firstStation = "FRANCEMUSIQUE_LA_JAZZ",
    streams = mapOf(
        "FRANCEMUSIQUE"                  to stream("francemusique"),
        "FRANCEMUSIQUE_CLASSIQUE_EASY"   to stream("francemusiqueeasyclassique"),
        "FRANCEMUSIQUE_CLASSIQUE_PLUS"   to stream("francemusiqueclassiqueplus"),
        "FRANCEMUSIQUE_CONCERT_RF"       to stream("francemusiqueconcertsradiofrance"),
        "FRANCEMUSIQUE_OCORA_MONDE"      to stream("francemusiqueocoramonde"),
        "FRANCEMUSIQUE_LA_JAZZ"          to stream("francemusiquelajazz"),
        "FRANCEMUSIQUE_LA_CONTEMPORAINE" to stream("francemusiquelacontemporaine"),
        "FRANCEMUSIQUE_LA_BO"            to stream("francemusiquelabo"),
        "FRANCEMUSIQUE_LA_BAROQUE"       to stream("francemusiquebaroque"),
        "FRANCEMUSIQUE_OPERA"            to stream("francemusiqueopera"),
    ),
)
