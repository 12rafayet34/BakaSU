package com.acme.nimbus.ui.screen.license

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.twotone.ArrowBack
import androidx.compose.material.icons.twotone.Badge
import androidx.compose.material.icons.twotone.CalendarMonth
import androidx.compose.material.icons.twotone.ContentCopy
import androidx.compose.material.icons.twotone.Fingerprint
import androidx.compose.material.icons.twotone.Timer
import androidx.compose.material.icons.twotone.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.acme.nimbus.R
import com.acme.nimbus.data.license.LicenseState
import com.acme.nimbus.ui.component.AppTopAppBar
import com.acme.nimbus.ui.component.settings.AppBackButton
import com.acme.nimbus.ui.component.settings.SegmentedColumn
import com.acme.nimbus.ui.component.settings.SettingsBaseWidget
import com.acme.nimbus.ui.navigation.LocalNavigator
import com.acme.nimbus.ui.theme.blurSource
import com.acme.nimbus.ui.util.adaptiveScaffoldWindowInsets
import com.acme.nimbus.ui.viewmodel.LicenseViewModel
import org.koin.compose.viewmodel.koinViewModel

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LicenseScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = koinViewModel<LicenseViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    var showReplaceDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = adaptiveScaffoldWindowInsets(),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            AppTopAppBar(
                title = { Text(text = stringResource(id = R.string.license_settings)) },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    AppBackButton(
                        onClick = { navigator.pop() },
                        icon = Icons.AutoMirrored.TwoTone.ArrowBack,
                    )
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .blurSource(),
            contentPadding = paddingValues,
        ) {
            item {
                SegmentedColumn(title = stringResource(R.string.license_status)) {
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Badge,
                            title = stringResource(R.string.license_status),
                            description = when (val current = state) {
                                is LicenseState.Active -> stringResource(
                                    R.string.license_settings_active,
                                    current.daysLeft,
                                )

                                LicenseState.Missing -> stringResource(R.string.license_settings_inactive)
                                is LicenseState.Invalid -> stringResource(current.error.messageRes())
                            },
                            descriptionColor = if (state is LicenseState.Active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }

                    val active = state as? LicenseState.Active
                    if (active != null) {
                        item {
                            SettingsBaseWidget(
                                icon = Icons.TwoTone.Timer,
                                title = stringResource(R.string.license_time_left),
                                description = stringResource(
                                    R.string.license_time_left_value,
                                    active.daysLeft,
                                    active.hoursLeft % 24,
                                ),
                            )
                        }
                        item {
                            SettingsBaseWidget(
                                icon = Icons.TwoTone.CalendarMonth,
                                title = stringResource(R.string.license_expires),
                                description = format(active.expiresAtMillis),
                            )
                        }
                        item {
                            SettingsBaseWidget(
                                icon = Icons.TwoTone.VpnKey,
                                title = stringResource(R.string.license_token_id),
                                description = active.tokenId +
                                    if (active.deviceBound) {
                                        " · " + stringResource(R.string.license_device_bound)
                                    } else {
                                        " · " + stringResource(R.string.license_any_device)
                                    },
                                descriptionStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                ),
                            )
                        }
                        if (active.note.isNotBlank()) {
                            item {
                                SettingsBaseWidget(
                                    icon = Icons.TwoTone.Badge,
                                    title = stringResource(R.string.license_note),
                                    description = active.note,
                                )
                            }
                        }
                    }
                }
            }

            item {
                SegmentedColumn(title = stringResource(R.string.license_device)) {
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.Fingerprint,
                            title = stringResource(R.string.license_device_id),
                            description = viewModel.deviceId,
                            descriptionStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.TwoTone.ContentCopy,
                                    contentDescription = stringResource(R.string.license_copy_device_id),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            onClick = {
                                copyToClipboard(context, viewModel.deviceId)
                            },
                        )
                    }
                    item {
                        SettingsBaseWidget(
                            icon = Icons.TwoTone.VpnKey,
                            title = stringResource(R.string.license_replace_token),
                            onClick = { showReplaceDialog = true },
                        )
                    }
                }
            }
        }
    }

    if (showReplaceDialog) {
        ReplaceTokenDialog(
            onDismiss = { showReplaceDialog = false },
            onSubmit = { token ->
                val result = viewModel.activate(token)
                showReplaceDialog = false
                if (result is LicenseState.Active) {
                    Toast.makeText(context, R.string.license_replaced, Toast.LENGTH_SHORT).show()
                } else {
                    val error = (result as? LicenseState.Invalid)?.error
                    Toast.makeText(
                        context,
                        context.getString(error?.messageRes() ?: R.string.license_error_signature),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }
}

@Composable
private fun ReplaceTokenDialog(onDismiss: () -> Unit, onSubmit: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.license_replace_token)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                placeholder = { Text(stringResource(R.string.license_token_hint)) },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                ),
                minLines = 2,
                maxLines = 5,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.license_activate))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

private fun format(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DATE_FORMAT)

internal fun copyToClipboard(context: Context, value: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    manager?.setPrimaryClip(android.content.ClipData.newPlainText("device id", value))
    Toast.makeText(context, R.string.license_copied, Toast.LENGTH_SHORT).show()
}
