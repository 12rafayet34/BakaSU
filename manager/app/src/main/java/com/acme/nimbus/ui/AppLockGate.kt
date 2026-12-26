package com.acme.nimbus.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.acme.nimbus.data.applock.AppLockStore
import com.acme.nimbus.ui.screen.applock.AppLockScreen

/**
 * Shows the PIN screen when the app lock is switched on, otherwise the normal UI.
 *
 * [AppLockStore.unlocked] is a per-process flag: a fresh start asks for the PIN again,
 * while a configuration change (rotation/theme) does not.
 */
@Composable
fun AppLockGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val store = remember { AppLockStore(context) }
    var unlocked by remember { mutableStateOf(AppLockStore.unlocked || !store.isEnabled) }

    if (unlocked) {
        content()
    } else {
        AppLockScreen(
            onUnlocked = {
                AppLockStore.unlocked = true
                unlocked = true
            },
        )
    }
}
