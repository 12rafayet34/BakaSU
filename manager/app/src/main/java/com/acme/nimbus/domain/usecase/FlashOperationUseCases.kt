package com.acme.nimbus.domain.usecase

import com.acme.nimbus.data.flash.FlashRepository
import com.acme.nimbus.domain.model.FlashOperation

class ExecuteFlashOperationUseCase(private val repository: FlashRepository) {
    operator fun invoke(operation: FlashOperation) = repository.execute(operation)
}
