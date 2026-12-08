package com.acme.nimbus.domain.model

data class WebUiModuleInfo(
    val name: String,
    val enabled: Boolean,
    val remove: Boolean,
    val hasWebUi: Boolean,
)
