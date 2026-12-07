package com.nickwoluff.fawoo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickwoluff.fawoo.data.network.GitHubUpdates
import com.nickwoluff.fawoo.data.network.UpdateResult
import com.nickwoluff.fawoo.data.preferences.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UpdateState(
    val checking: Boolean = false,
    val result: UpdateResult? = null,
    val failed: Boolean = false,
    val manual: Boolean = false,
)

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updates: GitHubUpdates,
    private val preferences: AppPreferences,
) : ViewModel() {
    val autoCheck = preferences.autoCheckUpdates.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    private val _state = MutableStateFlow(UpdateState())
    val state = _state.asStateFlow()
    private var startupChecked = false

    fun setAutoCheck(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoCheckUpdates(enabled) }
    }

    fun checkOnStartup() {
        if (startupChecked) return
        startupChecked = true
        viewModelScope.launch {
            if (preferences.autoCheckUpdates.first()) check(manual = false)
        }
    }

    fun check(manual: Boolean = true) {
        if (_state.value.checking) return
        _state.value = UpdateState(checking = true, manual = manual)
        viewModelScope.launch {
            _state.value = try {
                val result = updates.check()
                UpdateState(result = result.takeIf { manual || it is UpdateResult.Available }, manual = manual)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                UpdateState(failed = manual, manual = manual)
            }
        }
    }

    fun dismiss() {
        _state.value = UpdateState()
    }
}
