package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.ByteCodecs
import com.example.crypto.CryptoEngine
import com.example.crypto.Ed25519
import com.example.data.AuditRecord
import com.example.data.CloudConfig
import com.example.data.KeyOrigin
import com.example.data.SavedKey
import com.example.ui.AppLockUiState
import com.example.ui.CloudUiState
import com.example.ui.components.KeyInspectorSheet
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shortenKey
import com.example.ui.theme.MonoBodyStyle
import com.example.ui.theme.MonoKeyStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultScreen(
    keys: List<SavedKey>,
    logs: List<AuditRecord>,
    cloudState: CloudUiState,
    lockState: AppLockUiState,
    onTogglePinLock: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    onRemovePin: () -> Unit,
    onToggleAutoLockBg: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onGenerateEd25519: (String) -> Unit,
    onImportSeed: (String, String) -> Unit,
    onImportPublicKey: (String, String) -> Unit,
    onDeleteKey: (SavedKey) -> Unit,
    onLoadHistoryToken: (AuditRecord) -> Unit,
    onClearHistory: () -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onCloudConfigChange: ((CloudConfig) -> CloudConfig) -> Unit,
    onSaveCloudConfig: () -> Unit,
    onPingCloud: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Lakile, 1 = Tantara
    var inspectKey by remember { mutableStateOf<SavedKey?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showCloudSettings by remember { mutableStateOf(false) }
    var selectedLog by remember { mutableStateOf<AuditRecord?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.vault_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                StatusBadge(
                    text = if (selectedSection == 0) "${keys.size} LAKILE" else "${logs.size} LOGS",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text(stringResource(R.string.vault_tab_keys)) }
                SegmentedButton(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text(stringResource(R.string.vault_tab_history)) }
            }

            if (selectedSection == 0) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onGenerateEd25519("Lakile Lisansa Ed25519") },
                        modifier = Modifier.testTag("vault_gen_ed25519_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lakile Vaovao", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.testTag("vault_import_key_btn"),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Seed / Key", maxLines = 1, softWrap = false)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "pin_lock_settings_card") {
                        PinSettingsCard(
                            lockState = lockState,
                            onTogglePinLock = onTogglePinLock,
                            onChangePin = onChangePin,
                            onRemovePin = onRemovePin,
                            onToggleAutoLockBg = onToggleAutoLockBg,
                            onLockNow = onLockNow,
                        )
                    }
                    items(keys, key = { it.id }) { key ->
                        SimpleKeyCard(
                            key = key,
                            onInspect = { inspectKey = key },
                            onCopy = {
                                copyToClipboard(context, "CPF Key", key.keyValue) {
                                    onShowMessage("Lakile nadika")
                                }
                            },
                            onDelete = { onDeleteKey(key) },
                        )
                    }

                    // Optional Cloud URL accordion tucked cleanly at the bottom
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                TextButton(
                                    onClick = { showCloudSettings = !showCloudSettings },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Server Cloud v1.5 (Safidy)",
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        if (showCloudSettings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                    )
                                }
                                AnimatedVisibility(visible = showCloudSettings) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Raha tsy manana server HTTPS ianao dia tsy ilaina fenoina io.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        OutlinedTextField(
                                            value = cloudState.config.baseUrl,
                                            onValueChange = { url -> onCloudConfigChange { it.copy(baseUrl = url) } },
                                            label = { Text("Base URL (https://...)") },
                                            singleLine = true,
                                            textStyle = MonoBodyStyle,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = onSaveCloudConfig,
                                                modifier = Modifier.weight(1f),
                                            ) { Text("Tehirizo") }
                                            Button(
                                                onClick = onPingCloud,
                                                enabled = !cloudState.isBusy,
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Ping")
                                            }
                                        }
                                        cloudState.lastResult?.let { r ->
                                            Text(
                                                text = r.errorMessage ?: "HTTP ${r.httpCode} • ${r.latencyMs}ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (r.isSuccess) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Lisansa natao & nohamarinina",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (logs.isNotEmpty()) {
                        IconButton(onClick = onClearHistory) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.vault_clear_history),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (logs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = stringResource(R.string.vault_empty_history),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(logs, key = { it.id }) { item ->
                            SimpleLogCard(
                                record = item,
                                onClick = { selectedLog = item },
                                onDelete = { onDeleteHistoryItem(item.id) },
                            )
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    inspectKey?.let { key ->
        KeyInspectorSheet(
            key = key,
            onDismiss = { inspectKey = null },
            onCopied = onShowMessage,
        )
    }

    if (showImportDialog) {
        SimpleImportDialog(
            onDismiss = { showImportDialog = false },
            onImportSeed = { label, seed ->
                onImportSeed(label, seed)
                showImportDialog = false
            },
            onImportPublic = { label, pub ->
                onImportPublicKey(label, pub)
                showImportDialog = false
            },
        )
    }

    selectedLog?.let { rec ->
        AlertDialog(
            onDismissRequest = { selectedLog = null },
            title = { Text("${rec.type.label} • ${rec.status}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(rec.payloadPreview, style = MaterialTheme.typography.bodyMedium)
                    Text(rec.details, style = MaterialTheme.typography.bodySmall)
                    if (rec.signaturePreview.startsWith("CPF1")) {
                        Text(rec.signaturePreview, style = MonoBodyStyle)
                    }
                }
            },
            confirmButton = {
                if (rec.signaturePreview.startsWith("CPF1")) {
                    TextButton(onClick = {
                        onLoadHistoryToken(rec)
                        selectedLog = null
                    }) { Text("Hamarina") }
                } else {
                    TextButton(onClick = { selectedLog = null }) { Text("OK") }
                }
            },
            dismissButton = {
                if (rec.signaturePreview.startsWith("CPF1")) {
                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, rec.signaturePreview)
                        }
                        context.startActivity(Intent.createChooser(intent, "Alefa"))
                        selectedLog = null
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Alefa")
                    }
                }
            },
        )
    }
}

@Composable
private fun SimpleKeyCard(
    key: SavedKey,
    onInspect: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onInspect),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (key.isPinned || key.canSign) 1.5.dp else 1.dp,
            if (key.isPinned || key.canSign) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (key.isPinned) Icons.Rounded.VerifiedUser else Icons.Rounded.Key,
                    contentDescription = null,
                    tint = if (key.canSign || key.isPinned) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = key.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (key.canSign) "Afaka manao lisansa & manamarina"
                        else "Fanamarinana ihany (Public Key)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onCopy) {
                    Icon(
                        Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy),
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(onClick = onInspect) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.cd_inspect_key),
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (!key.isPinned) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
            Text(
                text = key.keyValue,
                style = MonoKeyStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatusBadge(
                text = when (key.origin) {
                    KeyOrigin.PINNED_DEFAULT -> stringResource(R.string.pinned_badge)
                    KeyOrigin.LOCAL_ED25519_PAIR -> stringResource(R.string.signing_ready_badge)
                    KeyOrigin.ANDROID_KEYSTORE_ECDSA -> stringResource(R.string.hardware_badge)
                    KeyOrigin.IMPORTED_PUBLIC -> stringResource(R.string.public_only_badge)
                },
                containerColor = if (key.canSign || key.isPinned) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = if (key.canSign || key.isPinned) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
private fun SimpleLogCard(
    record: AuditRecord,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val formatter = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusBadge(
                        text = record.status,
                        containerColor = if (record.isSuccess) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (record.isSuccess) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = formatter.format(Date(record.timestampMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = record.payloadPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = record.details,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SimpleImportDialog(
    onDismiss: () -> Unit,
    onImportSeed: (String, String) -> Unit,
    onImportPublic: (String, String) -> Unit,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Seed (sign), 1 = Public Key (verify)
    var label by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }

    val derivedPub: String? = remember(mode, value) {
        if (mode != 0 || value.isBlank()) null
        else runCatching {
            val raw = runCatching { ByteCodecs.decodeBase64Flexible(value) }
                .getOrElse { ByteCodecs.decodeHex(value) }
            val seed = if (raw.size == 64) raw.copyOfRange(0, 32) else raw
            if (seed.size != 32) null else ByteCodecs.encodeBase64Url(Ed25519.derivePublicKey(seed))
        }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Lakile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Private Seed", maxLines = 1) }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Public Key", maxLines = 1) }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Anarana (safidy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = {
                        Text(if (mode == 0) "Ed25519 Seed (32 bytes)" else "Public Key (Base64url)")
                    },
                    textStyle = MonoBodyStyle,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                derivedPub?.let { pub ->
                    val match = pub == CryptoEngine.PINNED_DEFAULT_KEY_ID
                    Text(
                        text = if (match) "MIFANARAKA amin'ny 7FdldnjV…fdo!"
                        else "Pub: ${shortenKey(pub)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (match) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mode == 0) onImportSeed(label, value)
                    else onImportPublic(label, value)
                },
                enabled = value.isNotBlank(),
            ) { Text("Tehirizo") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Ajanony") }
        },
    )
}

@Composable
private fun PinSettingsCard(
    lockState: AppLockUiState,
    onTogglePinLock: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    onRemovePin: () -> Unit,
    onToggleAutoLockBg: (Boolean) -> Unit,
    onLockNow: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            if (lockState.isEnabled) 1.5.dp else 1.dp,
            if (lockState.isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_pin_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (lockState.isEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.vault_pin_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (lockState.isEnabled) R.string.vault_pin_enabled
                            else R.string.vault_pin_disabled
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = lockState.isEnabled,
                    onCheckedChange = onTogglePinLock,
                    modifier = Modifier.testTag("vault_pin_switch"),
                )
            }

            if (lockState.hasPinSet) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hidio ho azy rehefa miala (>30s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Tsy manelingelina rehefa mandeha WhatsApp vetivety",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = lockState.autoLockOnBackground,
                        onCheckedChange = onToggleAutoLockBg,
                        modifier = Modifier.testTag("vault_pin_autolock_switch"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onChangePin,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_pin_change_btn"),
                ) {
                    Text(
                        text = if (lockState.hasPinSet) "Hanova PIN" else "Hamorona PIN",
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (lockState.hasPinSet) {
                    Button(
                        onClick = onLockNow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_pin_lock_now_btn"),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Hidio izao", maxLines = 1, softWrap = false)
                    }
                }
            }

            if (lockState.hasPinSet) {
                TextButton(
                    onClick = onRemovePin,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("vault_pin_remove_btn"),
                ) {
                    Text(
                        text = "Fafao ny PIN",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

