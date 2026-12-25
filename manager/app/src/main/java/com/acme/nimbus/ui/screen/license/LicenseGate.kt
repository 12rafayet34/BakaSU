package com.acme.nimbus.ui.screen.license

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.system.exitProcess
import com.acme.nimbus.data.license.isActive
import com.acme.nimbus.ui.viewmodel.LicenseViewModel
import org.koin.compose.viewmodel.koinViewModel

private const val CHECK_INTERVAL_MILLIS = 60_000L

/**
 * Wraps the whole UI. Nothing inside [content] is composed until a valid token is in place,
 * and the token is re-checked every minute so an expiry that happens while the app is open
 * still closes the door.
 */
@Composable
fun LicenseGate(
    viewModel: LicenseViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val activity = LocalActivity.current
    val state by viewModel.state.collectAsStateWithLifecycle()

    if (state.isActive) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(CHECK_INTERVAL_MILLIS)
                viewModel.refresh()
            }
        }
        content()
    } else {
        ActivationScreen(
            viewModel = viewModel,
            onExit = {
                activity?.finishAffinity()
                exitProcess(0)
            },
        )
    }
}
