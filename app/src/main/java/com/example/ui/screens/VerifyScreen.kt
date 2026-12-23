package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.ByteEncoding
import com.example.crypto.LicenseHelper
import com.example.crypto.LicenseVerifyOutcome
import com.example.ui.SimpleVerifyUiState
import com.example.ui.components.StatusBadge
import com.example.ui.components.readFromClipboard
import com.example.ui.theme.MonoBodyStyle

@Composable
fun VerifyScreen(
    state: SimpleVerifyUiState,
    onTokenInputChange: (String) -> Unit,
    onVerifyClick: () -> Unit,
    onToggleRawMode: () -> Unit,
    onRawPayloadChange: (String) -> Unit,
    onRawSignatureChange: (String) -> Unit,
    onRawEncodingChange: (ByteEncoding) -> Unit,
    onVerifyRawClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.verify_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.verify_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Single ultra-clear input card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.verify_token_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row {
                            IconButton(
                                onClick = {
                                    val pasted = readFromClipboard(context)
                                    if (pasted.isNotBlank()) onTokenInputChange(pasted.trim())
                                },
                                modifier = Modifier.testTag("verify_paste_token"),
                            ) {
                                Icon(
                                    Icons.Outlined.ContentPaste,
                                    contentDescription = stringResource(R.string.cd_paste),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (state.tokenInput.isNotEmpty()) {
                                IconButton(
                                    onClick = { onTokenInputChange("") },
                                    modifier = Modifier.testTag("verify_clear_token"),
                                ) {
                                    Icon(
                                        Icons.Outlined.Clear,
                                        contentDescription = stringResource(R.string.cd_clear),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = state.tokenInput,
                        onValueChange = onTokenInputChange,
                        placeholder = { Text(stringResource(R.string.verify_token_hint)) },
                        textStyle = MonoBodyStyle,
                        minLines = 4,
                        maxLines = 8,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_token_input"),
                    )

                    Button(
                        onClick = onVerifyClick,
                        enabled = !state.isWorking,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("verify_submit_button"),
                    ) {
                        if (state.isWorking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.verify_action),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }

            // Crystal-clear Result Card
            AnimatedVisibility(
                visible = state.outcome !is LicenseVerifyOutcome.Idle,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                when (val res = state.outcome) {
                    is LicenseVerifyOutcome.Valid -> {
                        val revoked = res.isRevokedLocally
                        val expired = res.isExpired
                        val blocked = revoked || expired
                        val lifetime = res.isLifetime && !blocked
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = when {
                                revoked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                expired -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                lifetime -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            },
                            border = BorderStroke(
                                1.5.dp,
                                when {
                                    revoked -> MaterialTheme.colorScheme.error
                                    expired -> MaterialTheme.colorScheme.tertiary
                                    lifetime -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.primary
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_result_valid"),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = when {
                                            revoked -> Icons.Rounded.GppBad
                                            expired -> Icons.Rounded.Schedule
                                            else -> Icons.Rounded.CheckCircle
                                        },
                                        contentDescription = stringResource(R.string.cd_result_icon),
                                        tint = when {
                                            revoked -> MaterialTheme.colorScheme.error
                                            expired -> MaterialTheme.colorScheme.tertiary
                                            lifetime -> MaterialTheme.colorScheme.secondary
                                            else -> MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Column {
                                        Text(
                                            text = when {
                                                revoked -> "LISANSA TAPAKA (REVOKED)"
                                                expired -> stringResource(R.string.verify_expired_title)
                                                lifetime -> "LISANSA MANDRAKIZAY"
                                                else -> stringResource(R.string.verify_valid_title)
                                            },
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = when {
                                                revoked -> MaterialTheme.colorScheme.onErrorContainer
                                                expired -> MaterialTheme.colorScheme.onTertiaryContainer
                                                lifetime -> MaterialTheme.colorScheme.onSecondaryContainer
                                                else -> MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                        )
                                        Text(
                                            text = when {
                                                revoked -> "Notapahanao tao amin'ny lisitry ny Alalana."
                                                expired -> "Lany daty (${-res.daysRemaining} andro lasa)"
                                                lifetime -> "Marina • Tsy misy fetra daty"
                                                else -> "Mbola mandeha (${res.daysRemaining} andro sisa)"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                InfoRow("ID Kaonty", res.payload.accountId)
                                if (res.payload.email.isNotBlank()) {
                                    InfoRow("Gmail", res.payload.email)
                                }
                                InfoRow(
                                    "Hifarana",
                                    if (res.isLifetime) "Mandrakizay (Tsy misy fetra)"
                                    else LicenseHelper.formatDate(res.payload.expiresAtEpochSec),
                                )
                                InfoRow(
                                    "Faharetany",
                                    if (res.isLifetime) "Mandrakizay" else "${res.payload.durationDays} andro",
                                )
                                if (res.payload.note.isNotBlank()) {
                                    InfoRow("Fanamarihana", res.payload.note)
                                }
                                InfoRow("Lakile", res.usedKeyLabel)
                            }
                        }
                    }

                    is LicenseVerifyOutcome.Invalid -> {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("verify_result_invalid"),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.GppBad,
                                    contentDescription = stringResource(R.string.cd_result_icon),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(30.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = res.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = res.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                            }
                        }
                    }

                    LicenseVerifyOutcome.Idle -> Unit
                }
            }

            // Collapsible Advanced Raw Verify section (hidden by default to keep screen ultra-clean!)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    TextButton(
                        onClick = onToggleRawMode,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.verify_advanced_toggle),
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (state.showRawMode) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                        )
                    }
                    AnimatedVisibility(visible = state.showRawMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = state.rawPayload,
                                onValueChange = onRawPayloadChange,
                                label = { Text("Payload (Raw Text / JSON)") },
                                textStyle = MonoBodyStyle,
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ByteEncoding.entries.forEach { enc ->
                                    FilterChip(
                                        selected = state.rawEncoding == enc,
                                        onClick = { onRawEncodingChange(enc) },
                                        label = { Text(enc.label, maxLines = 1) },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = state.rawSignature,
                                onValueChange = onRawSignatureChange,
                                label = { Text("Signature (64B Ed25519)") },
                                textStyle = MonoBodyStyle,
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = onVerifyRawClick,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Hamarina Raw Ed25519")
                            }
                            state.rawStatusMessage?.let { msg ->
                                StatusBadge(
                                    text = msg,
                                    containerColor = if (state.rawIsValid == true) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.errorContainer,
                                    contentColor = if (state.rawIsValid == true) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
