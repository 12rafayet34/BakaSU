package com.acme.nimbus.domain.usecase

import com.acme.nimbus.data.startup.StartupRepository

class ObserveStartupStateUseCase(
    private val repository: StartupRepository,
) {
    operator fun invoke() = repository.state
}
