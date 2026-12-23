package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.Ed25519
import com.example.data.AuditRecord
import com.example.data.AuditType
import com.example.data.KeyOrigin
import com.example.data.SavedKey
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
    onGenerateEd25519: (String) -> Unit,
    onGenerateEcdsa: (String) -> Unit,
    onImportSeed: (String, String) -> Unit,
    onImportPublicKey: (String, String, CryptoAlgorithm) -> Unit,
    onDeleteKey: (SavedKey) -> Unit,
    onClearHistory: () -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Keys, 1 = History
    var logFilter by remember { mutableStateOf<AuditType?>(null) }
    var inspectKey by remember { mutableStateOf<SavedKey?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showGenerateDialog by remember { mutableStateOf<CryptoAlgorithm?>(null) }
    var selectedLog by remember { mutableStateOf<AuditRecord?>(null) }

    val filteredLogs = remember(logs, logFilter) {
        if (logFilter == null) logs else logs.filter { it.type == logFilter }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                    text = if (selectedSection == 0) "${keys.size} KEYS" else "${logs.size} LOGS",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("vault_segment_keys"),
                ) {
                    Text(stringResource(R.string.vault_tab_keys))
                }
                SegmentedButton(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("vault_segment_history"),
                ) {
                    Text(stringResource(R.string.vault_tab_history))
                }
            }

            if (selectedSection == 0) {
                // Action row
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showGenerateDialog = CryptoAlgorithm.ED25519 },
                        modifier = Modifier.testTag("vault_gen_ed25519_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vault_gen_ed25519), maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { showGenerateDialog = CryptoAlgorithm.ECDSA_P256 },
                        modifier = Modifier.testTag("vault_gen_ecdsa_btn"),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vault_gen_ecdsa), maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.testTag("vault_import_key_btn"),
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vault_import_key), maxLines = 1, softWrap = false)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(keys, key = { it.id }) { key ->
                        VaultKeyCard(
                            key = key,
                            onInspect = { inspectKey = key },
                            onDelete = { onDeleteKey(key) },
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = logFilter == null,
                            onClick = { logFilter = null },
                            label = { Text("All", maxLines = 1, softWrap = false) },
                        )
                        AuditType.entries.forEach { t ->
                            FilterChip(
                                selected = logFilter == t,
                                onClick = { logFilter = t },
                                label = { Text(t.label, maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                    if (logs.isNotEmpty()) {
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("vault_clear_history_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.vault_clear_history),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                if (filteredLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp),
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
                        items(filteredLogs, key = { it.id }) { item ->
                            AuditLogCard(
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

    showGenerateDialog?.let { algo ->
        GenerateKeyDialog(
            algorithm = algo,
            onDismiss = { showGenerateDialog = null },
            onConfirm = { label ->
                if (algo == CryptoAlgorithm.ED25519) onGenerateEd25519(label)
                else onGenerateEcdsa(label)
                showGenerateDialog = null
            },
        )
    }

    if (showImportDialog) {
        ImportKeyDialog(
            onDismiss = { showImportDialog = false },
            onImportPublic = { label, raw, algo ->
                onImportPublicKey(label, raw, algo)
                showImportDialog = false
            },
            onImportSeed = { label, seed ->
                onImportSeed(label, seed)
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
                    Text(rec.details, style = MaterialTheme.typography.bodySmall)
                    Text("Algo: ${rec.algorithm}", style = MonoBodyStyle)
                    Text("Key: ${shortenKey(rec.keyId)}", style = MonoBodyStyle)
                    if (rec.sha256Hex.isNotBlank()) {
                        Text("SHA-256:\n${rec.sha256Hex}", style = MonoBodyStyle)
                    }
                    if (rec.payloadPreview.isNotBlank()) {
                        Text("Payload:\n${rec.payloadPreview}", style = MonoBodyStyle)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyToClipboard(context, "Audit Record", rec.sha256Hex.ifBlank { rec.payloadPreview }) {
                            onShowMessage("Nadika")
                        }
                        selectedLog = null
                    }
                ) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = { selectedLog = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun VaultKeyCard(
    key: SavedKey,
    onInspect: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onInspect)
            .testTag("vault_key_card_${key.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (key.isPinned) 1.5.dp else 1.dp,
            color = if (key.isPinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = when {
                        key.isPinned -> Icons.Rounded.VerifiedUser
                        key.origin == KeyOrigin.ANDROID_KEYSTORE_ECDSA -> Icons.Rounded.Lock
                        else -> Icons.Rounded.Key
                    },
                    contentDescription = null,
                    tint = if (key.isPinned || key.canSign) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = key.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "FP ${key.fingerprint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onInspect) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.cd_inspect_key),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (!key.isPinned) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Text(
                text = key.keyValue,
                style = MonoKeyStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(
                    text = key.algorithm.shortBadge,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StatusBadge(
                    text = when (key.origin) {
                        KeyOrigin.PINNED_DEFAULT -> stringResource(R.string.pinned_badge)
                        KeyOrigin.ANDROID_KEYSTORE_ECDSA -> stringResource(R.string.hardware_badge)
                        KeyOrigin.LOCAL_ED25519_PAIR -> stringResource(R.string.signing_ready_badge)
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
}

@Composable
private fun AuditLogCard(
    record: AuditRecord,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val formatter = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }
    val timeText = formatter.format(Date(record.timestampMillis))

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
                        text = record.type.label,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusBadge(
                        text = record.status,
                        containerColor = if (record.isSuccess) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (record.isSuccess) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                    )
                    Text(
                        text = record.algorithm,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = record.payloadPreview.ifBlank { record.details },
                    style = MonoBodyStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$timeText • ${record.details}",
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
private fun GenerateKeyDialog(
    algorithm: CryptoAlgorithm,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var label by remember {
        mutableStateOf(
            if (algorithm == CryptoAlgorithm.ED25519) "CashPointF Ed25519"
            else "CashPointF ECDSA HW"
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (algorithm == CryptoAlgorithm.ED25519) "Hamorona Ed25519 Keypair"
                else "Hamorona ECDSA P-256 (Keystore)"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (algorithm == CryptoAlgorithm.ED25519) {
                        "Ny private seed 32 bytes dia voatahiry voaarovy amin'ny AES-256-GCM (AndroidKeyStore)."
                    } else {
                        "Voatahiry ao anaty Hardware AndroidKeyStore (tsy azo avoaka ny private key)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Anaran'ny lakile") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(label) }) { Text("Hamorona") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Ajanony") }
        },
    )
}

@Composable
private fun ImportKeyDialog(
    onDismiss: () -> Unit,
    onImportPublic: (String, String, CryptoAlgorithm) -> Unit,
    onImportSeed: (String, String) -> Unit,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Public Key, 1 = Ed25519 Seed
    var label by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf("") }
    var pubAlgo by remember { mutableStateOf(CryptoAlgorithm.ED25519) }

    // Live check if pasted Ed25519 seed derives the pinned CashPointF key!
    val derivedMatch: String? = remember(mode, keyInput) {
        if (mode != 1 || keyInput.isBlank()) null
        else runCatching {
            val raw = runCatching { ByteCodecs.decodeBase64Flexible(keyInput) }
                .getOrElse { ByteCodecs.decodeHex(keyInput) }
            val seed = if (raw.size == 64) raw.copyOfRange(0, 32) else raw
            if (seed.size != 32) null
            else ByteCodecs.encodeBase64Url(Ed25519.derivePublicKey(seed))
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
                    ) { Text("Public Key", maxLines = 1) }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Ed25519 Seed", maxLines = 1) }
                }

                if (mode == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(CryptoAlgorithm.ED25519, CryptoAlgorithm.ECDSA_P256).forEach { a ->
                            FilterChip(
                                selected = pubAlgo == a,
                                onClick = { pubAlgo = a },
                                label = { Text(a.shortBadge, maxLines = 1) },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (safidy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = {
                        Text(if (mode == 0) "Public Key (Base64url)" else "32B Seed / 64B Secret (Base64url na Hex)")
                    },
                    textStyle = MonoBodyStyle,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                derivedMatch?.let { pub ->
                    val isPinnedMatch = pub == CryptoEngine.PINNED_DEFAULT_KEY_ID
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (isPinnedMatch) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = if (isPinnedMatch) {
                                "MIFANARAKA amin'ny 7FdldnjV…fdo! Azonao soniavina izao."
                            } else {
                                "Derived Pub: ${shortenKey(pub)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPinnedMatch) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mode == 0) onImportPublic(label, keyInput, pubAlgo)
                    else onImportSeed(label, keyInput)
                },
                enabled = keyInput.isNotBlank(),
            ) { Text("Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Ajanony") }
        },
    )
}
