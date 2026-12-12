package com.app.radioapp

// NotFound: the server answered, but the song isn't on Spotify, so nothing was saved
enum class SaveStatus { Idle, Saving, Saved, NotFound, Error }
enum class PlayStatus { Idle, Loading, Playing, Error }
