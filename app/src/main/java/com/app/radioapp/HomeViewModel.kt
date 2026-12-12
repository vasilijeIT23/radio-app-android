package com.app.radioapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {

    private val _stations = MutableStateFlow<List<CustomStation>>(emptyList())
    val stations: StateFlow<List<CustomStation>> = _stations

    private val _connected = MutableStateFlow<Boolean?>(null)
    val connected: StateFlow<Boolean?> = _connected

    // True once the radios are in, even if asking for them failed
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready

    private var loadJob: Job? = null

    /** Fetch the radios again; the ones on screen stay until the new ones are in */
    fun refresh() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            coroutineScope {
                launch { orNull { ApiClient.api.getCustomStations() }?.let { _stations.value = it } }
                launch { orNull { ApiClient.api.getSpotifyStatus() }?.let { _connected.value = it.connected } }
            }
            _ready.value = true
        }
    }
}
