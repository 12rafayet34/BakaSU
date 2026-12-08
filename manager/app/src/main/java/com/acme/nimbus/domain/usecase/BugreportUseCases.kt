package com.acme.nimbus.domain.usecase

import java.io.File
import com.acme.nimbus.data.logging.BugreportRepository

class GenerateBugreportUseCase(
    private val repository: BugreportRepository,
) {
    operator fun invoke(): File = repository.create()
}
