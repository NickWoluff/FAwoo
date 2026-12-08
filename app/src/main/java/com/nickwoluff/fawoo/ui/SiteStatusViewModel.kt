package com.nickwoluff.fawoo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickwoluff.fawoo.data.network.FaHttpClient
import com.nickwoluff.fawoo.data.network.FaOfflineException
import com.nickwoluff.fawoo.data.network.FaRateLimitedException
import com.nickwoluff.fawoo.data.network.SiteAccessIssue
import com.nickwoluff.fawoo.data.network.SiteStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

data class SiteStatusState(
    val status: SiteStatus? = null,
    val loading: Boolean = false,
    val error: SiteAccessIssue? = null,
)

@HiltViewModel
class SiteStatusViewModel @Inject constructor(
    private val http: FaHttpClient,
    private val json: Json,
) : ViewModel() {
    private val _state = MutableStateFlow(SiteStatusState())
    val state = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        val previous = _state.value
        if (previous.loading) return
        _state.value = previous.copy(loading = true, error = null)
        viewModelScope.launch {
            _state.value = try {
                val response = http.siteStatus()
                if (response.statusCode !in 200..299 || response.isCloudflareChallenge) {
                    previous.copy(error = SiteAccessIssue.NETWORK)
                } else SiteStatusState(status = json.decodeFromString<SiteStatus>(response.body))
            } catch (_: FaOfflineException) {
                previous.copy(error = SiteAccessIssue.OFFLINE)
            } catch (_: FaRateLimitedException) {
                previous.copy(error = SiteAccessIssue.RATE_LIMITED)
            } catch (_: IOException) {
                previous.copy(error = SiteAccessIssue.NETWORK)
            } catch (_: SerializationException) {
                previous.copy(error = SiteAccessIssue.NETWORK)
            }
        }
    }
}
