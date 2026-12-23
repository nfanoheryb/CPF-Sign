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
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.crypto.ByteEncoding
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.EnvelopeMode
import com.example.data.SavedKey
import com.example.ui.SignUiState
import com.example.ui.components.KeySelectorRow
import com.example.ui.components.MonoCopyCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.readFromClipboard
import com.example.ui.theme.MonoBodyStyle

@Composable
fun SignScreen(
    state: SignUiState,
    keys: List<SavedKey>,
    onSelectKey: (SavedKey) -> Unit,
    onAlgorithmChange: (CryptoAlgorithm) -> Unit,
    onEncodingChange: (ByteEncoding) -> Unit,
    onEnvelopeModeChange: (EnvelopeMode) -> Unit,
    onPayloadChange: (String) -> Unit,
    onTimestampChange: (String) -> Unit,
    onRefreshTimestamp: () -> Unit,
    onMethodChange: (String) -> Unit,
    onPathChange: (String) -> Unit,
    onHmacSecretChange: (String) -> Unit,
    onCanonicalize: () -> Unit,
    onApplyTemplate: (String) -> Unit,
    onSignClick: () -> Unit,
    onSendToVerify: () -> Unit,
    onSendToCloud: () -> Unit,
    onQuickGenerateEd25519: () -> Unit,
    onQuickGenerateEcdsa: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activeKey = keys.firstOrNull { it.id == state.selectedKeyId } ?: keys.firstOrNull()
    var showHmacSecret by remember { mutableStateOf(false) }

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
                        text = stringResource(R.string.sign_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.sign_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(
                    text = state.algorithm.shortBadge,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            // Algorithm selection
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CryptoAlgorithm.entries.forEach { algo ->
                    FilterChip(
                        selected = state.algorithm == algo,
                        onClick = { onAlgorithmChange(algo) },
                        label = { Text(algo.displayName, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("sign_algo_${algo.name.lowercase()}"),
                    )
                }
            }

            // Public-only warning & 1-tap keygen when no signing key selected
            if (state.algorithm != CryptoAlgorithm.HMAC_SHA256) {
                val signableKeys = keys.filter { it.canSign }
                if (activeKey == null || !activeKey.canSign) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.sign_public_key_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onQuickGenerateEd25519,
                                    modifier = Modifier.testTag("sign_quick_gen_ed25519"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ed25519 Vaovao")
                                }
                                OutlinedButton(
                                    onClick = onQuickGenerateEcdsa,
                                    modifier = Modifier.testTag("sign_quick_gen_ecdsa"),
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("ECDSA Keystore")
                                }
                            }
                        }
                    }
                }
                if (signableKeys.isNotEmpty()) {
                    SectionHeader(title = "Lakile Fanaovana Sonia")
                    KeySelectorRow(
                        keys = signableKeys,
                        selectedKeyId = state.selectedKeyId,
                        onSelectKey = onSelectKey,
                    )
                }
            } else {
                OutlinedTextField(
                    value = state.hmacSecret,
                    onValueChange = onHmacSecretChange,
                    label = { Text(stringResource(R.string.verify_hmac_secret_label)) },
                    placeholder = { Text(stringResource(R.string.verify_hmac_secret_hint)) },
                    textStyle = MonoBodyStyle,
                    singleLine = true,
                    visualTransformation = if (showHmacSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showHmacSecret = !showHmacSecret }) {
                            Icon(
                                imageVector = if (showHmacSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.cd_toggle_visibility),
                            )
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_hmac_secret_input"),
                )
            }

            // Envelope mode
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(
                    title = "Format Envelope",
                    subtitle = state.envelopeMode.description,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EnvelopeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.envelopeMode == mode,
                            onClick = { onEnvelopeModeChange(mode) },
                            label = { Text(mode.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("sign_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
                AnimatedVisibility(visible = state.envelopeMode != EnvelopeMode.RAW) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = state.timestamp,
                            onValueChange = onTimestampChange,
                            label = { Text("Timestamp") },
                            singleLine = true,
                            textStyle = MonoBodyStyle,
                            trailingIcon = {
                                IconButton(onClick = onRefreshTimestamp) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh timestamp")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state.envelopeMode == EnvelopeMode.CLOUD_V15_CANONICAL) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = state.method,
                                    onValueChange = onMethodChange,
                                    label = { Text("Method") },
                                    singleLine = true,
                                    textStyle = MonoBodyStyle,
                                    modifier = Modifier.weight(0.35f),
                                )
                                OutlinedTextField(
                                    value = state.path,
                                    onValueChange = onPathChange,
                                    label = { Text("Path") },
                                    singleLine = true,
                                    textStyle = MonoBodyStyle,
                                    modifier = Modifier.weight(0.65f),
                                )
                            }
                        }
                    }
                }
            }

            // Templates & Payload
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(
                    title = stringResource(R.string.sign_payload_label),
                    trailing = {
                        Row {
                            IconButton(
                                onClick = {
                                    val pasted = readFromClipboard(context)
                                    if (pasted.isNotEmpty()) onPayloadChange(pasted)
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.ContentPaste,
                                    contentDescription = stringResource(R.string.cd_paste),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            if (state.payload.isNotEmpty()) {
                                IconButton(onClick = { onPayloadChange("") }) {
                                    Icon(
                                        Icons.Outlined.Clear,
                                        contentDescription = stringResource(R.string.cd_clear),
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    },
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = false, onClick = { onApplyTemplate("transfer") }, label = { Text("Cash-In JSON") })
                    FilterChip(selected = false, onClick = { onApplyTemplate("webhook") }, label = { Text("Webhook v1.5") })
                    FilterChip(selected = false, onClick = { onApplyTemplate("nonce") }, label = { Text("Auth Nonce") })
                    FilterChip(selected = false, onClick = { onApplyTemplate("raw") }, label = { Text("Raw Text") })
                }
                OutlinedTextField(
                    value = state.payload,
                    onValueChange = onPayloadChange,
                    placeholder = { Text("Ampidiro na fidio ny modelin-dahatsoratra etsy ambony…") },
                    textStyle = MonoBodyStyle,
                    minLines = 4,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_payload_input"),
                )
                OutlinedButton(onClick = onCanonicalize) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Canonical JSON")
                }
            }

            // Output encoding picker
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Output:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ByteEncoding.entries.forEach { enc ->
                    FilterChip(
                        selected = state.outputEncoding == enc,
                        onClick = { onEncodingChange(enc) },
                        label = { Text(enc.label, maxLines = 1, softWrap = false) },
                    )
                }
            }

            // Sign error banner
            state.signError?.let { err ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = onSignClick,
                enabled = !state.isSigning,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("sign_submit_button"),
            ) {
                if (state.isSigning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Rounded.Draw, contentDescription = null, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.sign_action),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            // Signed output
            state.result?.let { res ->
                val sigText = res.signatureIn(state.outputEncoding)
                val headersBlock = CryptoEngine.buildHttpHeadersBlock(
                    keyId = res.keyId,
                    algorithm = res.algorithm,
                    timestamp = res.timestamp,
                    signature = sigText,
                )
                val envelopeJson = CryptoEngine.buildSignedJsonEnvelope(
                    payload = res.payload,
                    signature = sigText,
                    algorithm = res.algorithm,
                    encoding = state.outputEncoding,
                    keyId = res.keyId,
                    timestamp = res.timestamp,
                    envelopeMode = res.envelopeMode,
                )

                SectionHeader(
                    title = stringResource(R.string.sign_output_label),
                    subtitle = "${res.algorithm.displayName} • ${res.durationMs}ms",
                )

                MonoCopyCard(
                    label = "Signature (${state.outputEncoding.label})",
                    value = sigText,
                    badge = "${res.signatureBytes.size}B",
                    onCopy = {
                        copyToClipboard(context, "Signature", sigText) {
                            onShowMessage("Signature nadika")
                        }
                    },
                    modifier = Modifier.testTag("sign_output_signature_card"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onSendToVerify,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sign_send_verify_btn"),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_send_verify), maxLines = 1)
                    }
                    Button(
                        onClick = onSendToCloud,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sign_send_cloud_btn"),
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_send_cloud), maxLines = 1)
                    }
                }

                MonoCopyCard(
                    label = "HTTP Headers (CashPointF Cloud v1.5)",
                    value = headersBlock,
                    onCopy = {
                        copyToClipboard(context, "HTTP Headers", headersBlock) {
                            onShowMessage("Headers nadika")
                        }
                    },
                )

                MonoCopyCard(
                    label = "JSON Signed Envelope",
                    value = envelopeJson,
                    onCopy = {
                        copyToClipboard(context, "JSON Envelope", envelopeJson) {
                            onShowMessage("Envelope JSON nadika")
                        }
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
