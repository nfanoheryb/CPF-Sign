package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.data.CloudConfig
import com.example.ui.CloudUiState
import com.example.ui.components.MonoCopyCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.MonoBodyStyle

@Composable
fun CloudScreen(
    state: CloudUiState,
    onConfigChange: ((CloudConfig) -> CloudConfig) -> Unit,
    onTestPayloadChange: (String) -> Unit,
    onTestSignatureChange: (String) -> Unit,
    onTestAlgorithmChange: (CryptoAlgorithm) -> Unit,
    onSaveConfig: () -> Unit,
    onPingClick: () -> Unit,
    onSendVerifyClick: () -> Unit,
    onSendSignClick: () -> Unit,
    onVerifyCloudSigLocally: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showToken by remember { mutableStateOf(false) }

    val hasUrl = state.config.baseUrl.isNotBlank()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cloud_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.cloud_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(
                    text = if (state.lastResult?.isSuccess == true) "ONLINE"
                    else if (hasUrl) "READY" else "CONFIG",
                    containerColor = if (state.lastResult?.isSuccess == true) MaterialTheme.colorScheme.primaryContainer
                    else if (hasUrl) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (state.lastResult?.isSuccess == true) MaterialTheme.colorScheme.onPrimaryContainer
                    else if (hasUrl) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Setup note when URL is not entered yet
            if (!hasUrl) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Rounded.CloudSync,
                            contentDescription = stringResource(R.string.cd_cloud_status),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Ampidiro ny Base URL tena izy an'ny CashPointF Cloud v1.5 (ohatra: https://api.domain.mg) mba handefasana /health, /v1.5/verify, sy /v1.5/sign mivantana.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // Server Configuration Card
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
                    SectionHeader(
                        title = "Server & Endpoints",
                        subtitle = "Key ID voatahiry: ${state.config.keyId.take(12)}…",
                    )

                    OutlinedTextField(
                        value = state.config.baseUrl,
                        onValueChange = { url -> onConfigChange { it.copy(baseUrl = url) } },
                        label = { Text(stringResource(R.string.cloud_base_url_label)) },
                        placeholder = { Text(stringResource(R.string.cloud_base_url_hint)) },
                        singleLine = true,
                        textStyle = MonoBodyStyle,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_base_url_input"),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.config.healthPath,
                            onValueChange = { v -> onConfigChange { it.copy(healthPath = v) } },
                            label = { Text(stringResource(R.string.cloud_health_path_label)) },
                            singleLine = true,
                            textStyle = MonoBodyStyle,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.config.verifyPath,
                            onValueChange = { v -> onConfigChange { it.copy(verifyPath = v) } },
                            label = { Text(stringResource(R.string.cloud_verify_path_label)) },
                            singleLine = true,
                            textStyle = MonoBodyStyle,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.config.signPath,
                            onValueChange = { v -> onConfigChange { it.copy(signPath = v) } },
                            label = { Text(stringResource(R.string.cloud_sign_path_label)) },
                            singleLine = true,
                            textStyle = MonoBodyStyle,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.config.timeoutSeconds.toString(),
                            onValueChange = { v ->
                                val num = v.filter { it.isDigit() }.toIntOrNull() ?: 15
                                onConfigChange { it.copy(timeoutSeconds = num) }
                            },
                            label = { Text("Timeout (s)") },
                            singleLine = true,
                            textStyle = MonoBodyStyle,
                            modifier = Modifier.weight(0.6f),
                        )
                    }

                    OutlinedTextField(
                        value = state.config.keyId,
                        onValueChange = { v -> onConfigChange { it.copy(keyId = v) } },
                        label = { Text("X-CPF-Key-Id") },
                        singleLine = true,
                        textStyle = MonoBodyStyle,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = state.config.bearerToken,
                        onValueChange = { v -> onConfigChange { it.copy(bearerToken = v) } },
                        label = { Text(stringResource(R.string.cloud_token_label)) },
                        singleLine = true,
                        textStyle = MonoBodyStyle,
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    imageVector = if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = stringResource(R.string.cd_toggle_visibility),
                                )
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.cloud_https_only),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Switch(
                            checked = state.config.httpsOnly,
                            onCheckedChange = { checked -> onConfigChange { it.copy(httpsOnly = checked) } },
                            modifier = Modifier.testTag("cloud_https_only_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onSaveConfig,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_save_config_btn"),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.cloud_save_config))
                        }
                        Button(
                            onClick = onPingClick,
                            enabled = !state.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_ping_btn"),
                        ) {
                            if (state.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.cloud_test_ping))
                        }
                    }
                }
            }

            // Live Payload Test Card
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Fangatahana Sign / Verify (Cloud)",
                    subtitle = "Alefa amin'ny header X-CPF-Key-Id & X-CPF-Version: 1.5",
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CryptoAlgorithm.entries.forEach { algo ->
                        FilterChip(
                            selected = state.testAlgorithm == algo,
                            onClick = { onTestAlgorithmChange(algo) },
                            label = { Text(algo.displayName, maxLines = 1, softWrap = false) },
                        )
                    }
                }
                OutlinedTextField(
                    value = state.testPayload,
                    onValueChange = onTestPayloadChange,
                    label = { Text("Payload JSON / Text") },
                    textStyle = MonoBodyStyle,
                    minLines = 3,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_payload_input"),
                )
                OutlinedTextField(
                    value = state.testSignature,
                    onValueChange = onTestSignatureChange,
                    label = { Text("Signature (ho an'ny POST Verify)") },
                    textStyle = MonoBodyStyle,
                    minLines = 2,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_signature_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onSendSignClick,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cloud_post_sign_btn"),
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cloud_send_sign), maxLines = 1)
                    }
                    Button(
                        onClick = onSendVerifyClick,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cloud_post_verify_btn"),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cloud_send_verify), maxLines = 1)
                    }
                }

                // Export curl snippet
                val curlUrl = if (state.config.baseUrl.isNotBlank()) {
                    "${state.config.baseUrl.trimEnd('/')}${state.config.verifyPath}"
                } else {
                    "https://api.your-cashpointf-server.com${state.config.verifyPath}"
                }
                val curlBody = CryptoEngine.buildSignedJsonEnvelope(
                    payload = state.testPayload.ifBlank { """{"ping":true}""" },
                    signature = state.testSignature,
                    algorithm = state.testAlgorithm,
                    encoding = com.example.crypto.ByteEncoding.BASE64URL,
                    keyId = state.config.keyId,
                    timestamp = state.testTimestamp,
                    envelopeMode = com.example.crypto.EnvelopeMode.RAW,
                )
                val curlCmd = CryptoEngine.buildCurlCommand(
                    url = curlUrl,
                    keyId = state.config.keyId,
                    algorithm = state.testAlgorithm,
                    timestamp = state.testTimestamp,
                    signature = state.testSignature,
                    bodyJson = curlBody,
                    bearerToken = state.config.bearerToken,
                )
                OutlinedButton(
                    onClick = {
                        copyToClipboard(context, "curl", curlCmd) {
                            onShowMessage("curl command nadika")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cloud_copy_curl_btn"),
                ) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.cloud_copy_curl))
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            // Response Inspector
            AnimatedVisibility(visible = state.lastResult != null) {
                state.lastResult?.let { res ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (res.isSuccess) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.5.dp,
                            if (res.isSuccess) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_response_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (res.isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (res.isSuccess) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${res.action} • ${res.httpCode?.let { "HTTP $it" } ?: "Network Error"}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${res.latencyMs}ms • ${res.url}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            res.errorMessage?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }

                            if (!res.extractedSignature.isNullOrBlank()) {
                                MonoCopyCard(
                                    label = "Signature avy amin'ny Cloud",
                                    value = res.extractedSignature,
                                    onCopy = {
                                        copyToClipboard(context, "Cloud Signature", res.extractedSignature) {
                                            onShowMessage("Signature nadika")
                                        }
                                    },
                                )
                                Button(
                                    onClick = onVerifyCloudSigLocally,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Hamarina ao anaty App (Verify Local)")
                                }
                            }

                            if (res.responseBody.isNotBlank()) {
                                MonoCopyCard(
                                    label = "Response Body",
                                    value = res.responseBody,
                                    onCopy = {
                                        copyToClipboard(context, "Response Body", res.responseBody) {
                                            onShowMessage("Response nadika")
                                        }
                                    },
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
