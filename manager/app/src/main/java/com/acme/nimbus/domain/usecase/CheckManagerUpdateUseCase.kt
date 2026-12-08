package com.acme.nimbus.domain.usecase

import com.acme.nimbus.data.update.ManagerUpdateRepository
import com.acme.nimbus.domain.model.ManagerUpdateChannel
import com.acme.nimbus.domain.model.ManagerUpdateInfo

class CheckManagerUpdateUseCase(
    private val repository: ManagerUpdateRepository,
) {
    suspend operator fun invoke(channel: ManagerUpdateChannel): ManagerUpdateInfo? = when (channel) {
        ManagerUpdateChannel.STABLE -> repository.checkStableUpdate()
        ManagerUpdateChannel.BETA -> repository.checkBetaUpdate()
    }
}
