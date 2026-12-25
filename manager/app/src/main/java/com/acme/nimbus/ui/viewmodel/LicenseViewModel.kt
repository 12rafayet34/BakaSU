package com.acme.nimbus.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.acme.nimbus.data.license.LicenseRepository
import com.acme.nimbus.data.license.LicenseState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LicenseViewModel(private val repository: LicenseRepository) : ViewModel() {

    private val _state = MutableStateFlow(repository.evaluate())
    val state: StateFlow<LicenseState> = _state.asStateFlow()

    private val _failedAttempts = MutableStateFlow(0)
    val failedAttempts: StateFlow<Int> = _failedAttempts.asStateFlow()

    val deviceId: String = repository.deviceId

    fun refresh() {
        _state.value = repository.evaluate()
    }

    /** @return the resulting state. Counts consecutive failures so the gate can auto-exit. */
    fun activate(rawToken: String): LicenseState {
        val result = repository.activate(rawToken)
        _state.value = result
        if (result is LicenseState.Active) {
            _failedAttempts.value = 0
        } else {
            _failedAttempts.value += 1
        }
        return result
    }
}
