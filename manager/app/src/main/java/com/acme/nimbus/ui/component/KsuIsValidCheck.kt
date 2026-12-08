package com.acme.nimbus.ui.component

import androidx.compose.runtime.Composable
import com.acme.nimbus.domain.model.KernelStatus

@Composable
inline fun KsuIsValid(
    status: KernelStatus,
    content: @Composable () -> Unit,
) {
    if (status.isFullFeatured) {
        content()
    }
}
