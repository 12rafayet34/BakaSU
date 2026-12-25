package com.acme.nimbus.ui.screen.license

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.ContentCopy
import androidx.compose.material.icons.twotone.ContentPaste
import androidx.compose.material.icons.twotone.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acme.nimbus.R
import com.acme.nimbus.data.license.LicenseState
import com.acme.nimbus.ui.viewmodel.LicenseViewModel
import com.acme.nimbus.token.LicenseError
import org.koin.compose.viewmodel.koinViewModel

/** How many bad tokens in a row before the app closes itself. Set to 1 for instant exit. */
const val MAX_ACTIVATION_ATTEMPTS = 3

@Composable
fun ActivationScreen(
    viewModel: LicenseViewModel = koinViewModel(),
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val attempts by viewModel.failedAttempts.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var lastError by remember { mutableStateOf<LicenseError?>(null) }

    val error = lastError ?: (state as? LicenseState.Invalid)?.error
    val attemptsLeft = (MAX_ACTIVATION_ATTEMPTS - attempts).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.TwoTone.VerifiedUser,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.license_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.license_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = input,
            onValueChange = {
                input = it
                lastError = null
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.license_token_hint)) },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            minLines = 2,
            maxLines = 5,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                imeAction = ImeAction.Done,
            ),
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextButton(
                onClick = {
                    input = readClipboard(context)
                    lastError = null
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.TwoTone.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.license_paste))
            }
            Button(
                onClick = {
                    val result = viewModel.activate(input)
                    if (result !is LicenseState.Active) {
                        lastError = (result as? LicenseState.Invalid)?.error ?: LicenseError.MALFORMED
                        input = ""
                        if (viewModel.failedAttempts.value >= MAX_ACTIVATION_ATTEMPTS) onExit()
                    }
                },
                enabled = input.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.license_activate))
            }
        }

        if (error != null) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(error.messageRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            if (attemptsLeft in 1 until MAX_ACTIVATION_ATTEMPTS) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.license_attempts_left, attemptsLeft),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { copyToClipboard(context, viewModel.deviceId) },
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.license_device_id),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = viewModel.deviceId,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                        )
                    }
                    Icon(
                        imageVector = Icons.TwoTone.ContentCopy,
                        contentDescription = stringResource(R.string.license_copy_device_id),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.license_device_id_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = onExit) {
                Text(
                    text = stringResource(R.string.license_exit),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun readClipboard(context: Context): String {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val text = manager?.primaryClip?.let { clip ->
        if (clip.itemCount == 0) null else clip.getItemAt(0).coerceToText(context)?.toString()
    }.orEmpty()
    if (text.isBlank()) {
        Toast.makeText(context, R.string.license_clipboard_empty, Toast.LENGTH_SHORT).show()
    }
    return text.filterNot { it.isWhitespace() }
}

fun LicenseError.messageRes(): Int = when (this) {
    LicenseError.MALFORMED -> R.string.license_error_malformed
    LicenseError.UNSUPPORTED_VERSION -> R.string.license_error_unsupported
    LicenseError.BAD_SIGNATURE -> R.string.license_error_signature
    LicenseError.EXPIRED -> R.string.license_error_expired
    LicenseError.NOT_YET_VALID -> R.string.license_error_not_yet_valid
    LicenseError.DEVICE_MISMATCH -> R.string.license_error_device
    LicenseError.CLOCK_ROLLBACK -> R.string.license_error_clock
    LicenseError.REVOKED -> R.string.license_error_revoked
    LicenseError.TAMPERED -> R.string.license_error_tampered
}
