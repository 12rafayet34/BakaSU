package com.acme.nimbus.ui.screen.applock

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Lock
import androidx.compose.material.icons.twotone.VpnKey
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.acme.nimbus.R
import com.acme.nimbus.data.applock.AppLockStore
import com.acme.nimbus.ui.component.settings.SegmentedColumn
import com.acme.nimbus.ui.component.settings.SettingsJumpPageWidget
import com.acme.nimbus.ui.component.settings.SettingsSwitchWidget

/**
 * Settings section for the PIN app lock:
 *  - a switch to turn the lock on/off
 *  - a row to set / change the PIN
 *
 * Turning the switch on without a stored PIN opens the PIN dialog first.
 */
@Composable
fun AppLockSettingsSection() {
    val context = LocalContext.current
    val store = remember { AppLockStore(context) }
    var enabled by remember { mutableStateOf(store.isEnabled) }
    var showPinDialog by remember { mutableStateOf(false) }

    SegmentedColumn(
        title = stringResource(R.string.app_lock),
        content = {
            item {
                SettingsSwitchWidget(
                    icon = Icons.TwoTone.Lock,
                    title = stringResource(R.string.app_lock),
                    description = stringResource(
                        if (enabled) R.string.app_lock_summary_on else R.string.app_lock_summary_off,
                    ),
                    checked = enabled,
                    onCheckedChange = { want ->
                        if (want && !store.hasPin) {
                            // No PIN yet — ask for one, the dialog switches the lock on.
                            showPinDialog = true
                        } else {
                            store.setEnabled(want)
                            enabled = store.isEnabled
                        }
                    },
                )
            }

            item {
                SettingsJumpPageWidget(
                    icon = Icons.TwoTone.VpnKey,
                    title = stringResource(R.string.app_lock_change_pin),
                    description = stringResource(R.string.app_lock_change_pin_summary),
                    onClick = { showPinDialog = true },
                )
            }
        },
    )

    if (showPinDialog) {
        PinSetupDialog(
            onDismiss = { showPinDialog = false },
            onSaved = {
                showPinDialog = false
                enabled = store.isEnabled
            },
        )
    }
}
