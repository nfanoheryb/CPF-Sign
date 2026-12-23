package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.LicenseHelper
import com.example.crypto.LicensePayload
import com.example.data.IssuedLicense
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.MonoBodyStyle

enum class LicenseFilter(val label: String) {
    ALL("Rehetra"),
    ACTIVE("Efa nahazo"),
    LIFETIME("Mandrakizay"),
    REVOKED_OR_EXPIRED("Tapaka"),
}

@Composable
fun LicensesListScreen(
    licenses: List<IssuedLicense>,
    onToggleRevoked: (IssuedLicense) -> Unit,
    onVerifyToken: (String) -> Unit,
    onDeleteLicense: (IssuedLicense) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf(LicenseFilter.ALL) }
    var search by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<IssuedLicense?>(null) }

    val nowSec = remember(licenses) { System.currentTimeMillis() / 1000L }

    val activeCount = remember(licenses, nowSec) {
        licenses.count { it.isActiveAt(nowSec) }
    }
    val lifetimeCount = remember(licenses, nowSec) {
        licenses.count { it.isLifetime && !it.isRevoked }
    }
    val cutCount = remember(licenses, nowSec) {
        licenses.count { !it.isActiveAt(nowSec) }
    }

    val filtered = remember(licenses, filter, search, nowSec) {
        val q = search.trim().lowercase()
        licenses.filter { item ->
            val matchFilter = when (filter) {
                LicenseFilter.ALL -> true
                LicenseFilter.ACTIVE -> item.isActiveAt(nowSec)
                LicenseFilter.LIFETIME -> item.isLifetime && !item.isRevoked
                LicenseFilter.REVOKED_OR_EXPIRED -> !item.isActiveAt(nowSec)
            }
            val matchQuery = q.isEmpty() ||
                item.accountId.lowercase().contains(q) ||
                item.email.lowercase().contains(q) ||
                item.note.lowercase().contains(q)
            matchFilter && matchQuery
        }
    }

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
            Column {
                Text(
                    text = stringResource(R.string.registry_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.registry_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Summary KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatPill(
                    label = "Efa nahazo",
                    count = activeCount,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatPill(
                    label = "Mandrakizay",
                    count = lifetimeCount,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                StatPill(
                    label = "Tapaka",
                    count = cutCount,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
            }

            // Search bar
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Hitady CPF-… na Gmail") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("registry_search_input"),
            )

            // Filter chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LicenseFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("registry_filter_${f.name.lowercase()}"),
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = if (licenses.isEmpty()) {
                                "Tsy mbola misy lisansa natao. Mandehana ao amin'ny 'Lisansa' hamorona ny voalohany."
                            } else {
                                "Tsy misy lisansa mifanaraka amin'io sivana io."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { lic ->
                        IssuedLicenseCard(
                            license = lic,
                            nowSec = nowSec,
                            onCopy = {
                                copyToClipboard(context, "Lisansa ${lic.accountId}", lic.token) {
                                    onShowMessage("Lisansa nadika!")
                                }
                            },
                            onShare = {
                                val payload = LicensePayload(
                                    version = "1.5",
                                    app = "CashPointF",
                                    accountId = lic.accountId,
                                    email = lic.email,
                                    issuedAtEpochSec = lic.issuedAtEpochSec,
                                    expiresAtEpochSec = lic.expiresAtEpochSec,
                                    durationDays = lic.durationDays,
                                    keyId = "",
                                    isLifetime = lic.isLifetime,
                                    note = lic.note,
                                )
                                val msg = LicenseHelper.buildWhatsAppReply(payload, lic.token)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(intent, "Alefa WhatsApp"))
                            },
                            onVerify = { onVerifyToken(lic.token) },
                            onToggleRevoked = { onToggleRevoked(lic) },
                            onDelete = { confirmDelete = lic },
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    confirmDelete?.let { lic ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Hamafa ${lic.accountId}?") },
            text = { Text("Ho esorina amin'ny lisitra ity lisansa ity. Tsy azo averina izany.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteLicense(lic)
                    confirmDelete = null
                }) {
                    Text("Fafao", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Ajanony") }
            },
        )
    }
}

@Composable
private fun StatPill(
    label: String,
    count: Int,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IssuedLicenseCard(
    license: IssuedLicense,
    nowSec: Long,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onVerify: () -> Unit,
    onToggleRevoked: () -> Unit,
    onDelete: () -> Unit,
) {
    val isExpired = license.isExpiredAt(nowSec)
    val isActive = license.isActiveAt(nowSec)
    val daysLeft = license.daysRemainingAt(nowSec)

    val statusText = when {
        license.isRevoked -> "TAPAKA"
        isExpired -> "LANY DATY"
        license.isLifetime -> "MANDRAKIZAY"
        else -> "MANDEHA ($daysLeft a)"
    }
    val statusBg = when {
        !isActive -> MaterialTheme.colorScheme.errorContainer
        license.isLifetime -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val statusFg = when {
        !isActive -> MaterialTheme.colorScheme.onErrorContainer
        license.isLifetime -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val borderColor = when {
        !isActive -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        license.isLifetime -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("license_item_${license.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = when {
                            !isActive -> Icons.Outlined.Block
                            license.isLifetime -> Icons.Rounded.AllInclusive
                            else -> Icons.Rounded.CheckCircle
                        },
                        contentDescription = null,
                        tint = when {
                            !isActive -> MaterialTheme.colorScheme.error
                            license.isLifetime -> MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = license.accountId,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusBadge(
                    text = statusText,
                    containerColor = statusBg,
                    contentColor = statusFg,
                )
            }

            if (license.email.isNotBlank()) {
                Text(
                    text = license.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = buildString {
                    append("Natao: ${LicenseHelper.formatDate(license.issuedAtEpochSec)}")
                    append(" • ")
                    append(
                        if (license.isLifetime) "Hifarana: Tsy misy fetra"
                        else "Hifarana: ${LicenseHelper.formatDate(license.expiresAtEpochSec)}"
                    )
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (license.note.isNotBlank()) {
                Text(
                    text = license.note,
                    style = MonoBodyStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OutlinedButton(
                    onClick = onToggleRevoked,
                    modifier = Modifier.testTag("registry_toggle_revoke_${license.id}"),
                ) {
                    Icon(
                        imageVector = if (license.isRevoked) Icons.Rounded.Restore else Icons.Outlined.Block,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (license.isRevoked) "Velomy" else "Tapaho", maxLines = 1)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onVerify) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = "Hamarina",
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Alefa WhatsApp",
                            modifier = Modifier.size(19.dp),
                        )
                    }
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
        }
    }
}
