package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.ByteEncoding
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.EnvelopeMode
import com.example.data.SavedKey
import com.example.data.VerifyResult
import com.example.ui.VerifyUiState
import com.example.ui.components.KeyInspectorSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.readFromClipboard
import com.example.ui.components.shortenKey
import com.example.ui.theme.HeroBannerAccent
import com.example.ui.theme.HeroBannerBg
import com.example.ui.theme.HeroBannerMuted
import com.example.ui.theme.HeroBannerText
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.MonoKeyStyle

@Composable
fun VerifyScreen(
    state: VerifyUiState,
    keys: List<SavedKey>,
    onSelectKey: (SavedKey) -> Unit,
    onAlgorithmChange: (CryptoAlgorithm) -> Unit,
    onEncodingChange: (ByteEncoding) -> Unit,
    onEnvelopeModeChange: (EnvelopeMode) -> Unit,
    onPayloadChange: (String) -> Unit,
    onSignatureChange: (String) -> Unit,
    onTimestampChange: (String) -> Unit,
    onMethodChange: (String) -> Unit,
    onPathChange: (String) -> Unit,
    onHmacSecretChange: (String) -> Unit,
    onCanonicalize: () -> Unit,
    onPrettyJson: () -> Unit,
    onVerifyClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    onNavigateToVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activeKey = keys.firstOrNull { it.id == state.selectedKeyId } ?: keys.firstOrNull()
    var inspectKey by remember { mutableStateOf<SavedKey?>(null) }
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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                StatusBadge(
                    text = "CLOUD v1.5",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            // Pinned Key Hero Card with generated security banner background
            PinnedKeyHeroCard(
                activeKey = activeKey,
                onInspect = { activeKey?.let { inspectKey = it } },
                onCopyKey = {
                    val value = activeKey?.keyValue ?: CryptoEngine.PINNED_DEFAULT_KEY_ID
                    copyToClipboard(context, "CPF Key", value) {
                        onShowMessage("Key nadika")
                    }
                },
                onSwitchKey = onNavigateToVault,
            )

            // Algorithm chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(title = "Algorithm")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CryptoAlgorithm.entries.forEach { algo ->
                        FilterChip(
                            selected = state.algorithm == algo,
                            onClick = { onAlgorithmChange(algo) },
                            label = {
                                Text(
                                    text = algo.displayName,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.testTag("verify_algo_${algo.name.lowercase()}"),
                        )
                    }
                }
            }

            // Key selector shortcut when user has multiple keys
            if (keys.size > 1 && state.algorithm != CryptoAlgorithm.HMAC_SHA256) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    keys.forEach { key ->
                        FilterChip(
                            selected = key.id == state.selectedKeyId,
                            onClick = { onSelectKey(key) },
                            label = {
                                Text(
                                    text = if (key.isPinned) "7Fdld…fdo (Pinned)" else key.label.take(18),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            modifier = Modifier.testTag("verify_key_chip_${key.id}"),
                        )
                    }
                }
            }

            // Envelope Mode
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(
                    title = "Format Fanamarinana",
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
                            modifier = Modifier.testTag("verify_mode_${mode.name.lowercase()}"),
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
                            label = { Text("Timestamp (Unix s / ISO)") },
                            singleLine = true,
                            textStyle = MonoBodyStyle,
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

            // Payload input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(
                    title = stringResource(R.string.verify_payload_label),
                    trailing = {
                        Row {
                            IconButton(
                                onClick = {
                                    val pasted = readFromClipboard(context)
                                    if (pasted.isNotEmpty()) onPayloadChange(pasted)
                                },
                                modifier = Modifier.testTag("verify_paste_payload"),
                            ) {
                                Icon(
                                    Icons.Outlined.ContentPaste,
                                    contentDescription = stringResource(R.string.cd_paste),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            if (state.payload.isNotEmpty()) {
                                IconButton(
                                    onClick = { onPayloadChange("") },
                                    modifier = Modifier.testTag("verify_clear_payload"),
                                ) {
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
                OutlinedTextField(
                    value = state.payload,
                    onValueChange = onPayloadChange,
                    placeholder = { Text(stringResource(R.string.verify_payload_hint)) },
                    textStyle = MonoBodyStyle,
                    minLines = 4,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_payload_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCanonicalize,
                        modifier = Modifier.testTag("verify_canonical_json_btn"),
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Canonical JSON")
                    }
                    OutlinedButton(
                        onClick = onPrettyJson,
                        modifier = Modifier.testTag("verify_pretty_json_btn"),
                    ) {
                        Text("Format JSON")
                    }
                }
            }

            // HMAC Secret (only when HMAC selected)
            AnimatedVisibility(visible = state.algorithm == CryptoAlgorithm.HMAC_SHA256) {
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
                        .testTag("verify_hmac_secret_input"),
                )
            }

            // Signature encoding + input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionHeader(
                    title = stringResource(R.string.verify_signature_label),
                    trailing = {
                        Row {
                            IconButton(
                                onClick = {
                                    val pasted = readFromClipboard(context)
                                    if (pasted.isNotEmpty()) onSignatureChange(pasted.trim())
                                },
                                modifier = Modifier.testTag("verify_paste_signature"),
                            ) {
                                Icon(
                                    Icons.Outlined.ContentPaste,
                                    contentDescription = stringResource(R.string.cd_paste),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            if (state.signature.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSignatureChange("") },
                                    modifier = Modifier.testTag("verify_clear_signature"),
                                ) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ByteEncoding.entries.forEach { enc ->
                        FilterChip(
                            selected = state.encoding == enc,
                            onClick = { onEncodingChange(enc) },
                            label = { Text(enc.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("verify_enc_${enc.name.lowercase()}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = state.signature,
                    onValueChange = onSignatureChange,
                    placeholder = { Text(stringResource(R.string.verify_signature_hint)) },
                    textStyle = MonoBodyStyle,
                    minLines = 2,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_signature_input"),
                )
            }

            // Primary Verify Button
            Button(
                onClick = onVerifyClick,
                enabled = state.result !is VerifyResult.Working,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("verify_submit_button"),
            ) {
                if (state.result is VerifyResult.Working) {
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

            // Result Card
            AnimatedVisibility(
                visible = state.result !is VerifyResult.Idle && state.result !is VerifyResult.Working,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                VerifyResultBanner(
                    result = state.result,
                    onCopyHash = { hash ->
                        copyToClipboard(context, "SHA-256", hash) {
                            onShowMessage("SHA-256 nadika")
                        }
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    inspectKey?.let { key ->
        KeyInspectorSheet(
            key = key,
            onDismiss = { inspectKey = null },
            onCopied = onShowMessage,
        )
    }
}

@Composable
private fun PinnedKeyHeroCard(
    activeKey: SavedKey?,
    onInspect: () -> Unit,
    onCopyKey: () -> Unit,
    onSwitchKey: () -> Unit,
) {
    val keyValue = activeKey?.keyValue ?: CryptoEngine.PINNED_DEFAULT_KEY_ID
    val label = activeKey?.label ?: CryptoEngine.PINNED_KEY_LABEL
    val fingerprint = activeKey?.fingerprint ?: CryptoEngine.inspectKey(keyValue).sha256Fingerprint

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onInspect)
            .testTag("pinned_key_hero_card"),
        shape = MaterialTheme.shapes.large,
        color = HeroBannerBg,
        border = BorderStroke(1.dp, HeroBannerAccent.copy(alpha = 0.28f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.img_crypto_banner),
                contentDescription = stringResource(R.string.cd_verify_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                HeroBannerBg.copy(alpha = 0.90f),
                                HeroBannerBg.copy(alpha = 0.62f),
                                Color.Transparent,
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusBadge(
                            text = if (activeKey?.isPinned != false) stringResource(R.string.pinned_badge)
                            else activeKey.algorithm.shortBadge,
                            containerColor = HeroBannerAccent.copy(alpha = 0.20f),
                            contentColor = HeroBannerAccent,
                        )
                        StatusBadge(
                            text = if (activeKey?.canSign == true) "SIGN+VERIFY" else "32B B64URL",
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = HeroBannerText,
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onInspect,
                            modifier = Modifier.testTag("hero_inspect_key_button"),
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = stringResource(R.string.cd_inspect_key),
                                tint = HeroBannerText,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = onCopyKey,
                            modifier = Modifier.testTag("hero_copy_key_button"),
                        ) {
                            Icon(
                                Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy),
                                tint = HeroBannerAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = HeroBannerMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = keyValue,
                    style = MonoKeyStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = HeroBannerText,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "FP  $fingerprint",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeroBannerMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Vault →",
                        style = MaterialTheme.typography.labelLarge,
                        color = HeroBannerAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSwitchKey)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VerifyResultBanner(
    result: VerifyResult,
    onCopyHash: (String) -> Unit,
) {
    when (result) {
        is VerifyResult.Valid -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_result_valid"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.cd_result_icon),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.verify_valid_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "${result.algorithm.displayName} • ${result.durationMs}ms • FP ${result.fingerprint}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = "Key: ${shortenKey(result.keyId)}",
                        style = MonoBodyStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = { onCopyHash(result.payloadSha256) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SHA-256: ${result.payloadSha256.take(16)}…", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        is VerifyResult.Invalid -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_result_invalid"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            Icons.Rounded.GppBad,
                            contentDescription = stringResource(R.string.cd_result_icon),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.verify_invalid_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = "${result.algorithm.displayName} • ${result.durationMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                    Text(
                        text = result.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
        is VerifyResult.Error -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_result_error"),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = stringResource(R.string.cd_result_icon),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(24.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.verify_error_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
        else -> Unit
    }
}
