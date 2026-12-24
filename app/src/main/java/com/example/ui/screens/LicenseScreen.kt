package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.LicenseHelper
import com.example.data.SavedKey
import com.example.ui.LicenseUiState
import com.example.ui.components.StatusBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.readFromClipboard
import com.example.ui.theme.HeroBannerAccent
import com.example.ui.theme.HeroBannerBg
import com.example.ui.theme.HeroBannerMuted
import com.example.ui.theme.HeroBannerText
import com.example.ui.theme.MonoBodyStyle

private val DURATION_PRESETS = listOf(
    30 to "1 Volana",
    90 to "3 Volana",
    180 to "6 Volana",
    365 to "1 Taona",
    0 to "Mandrakizay",
)

@Composable
fun LicenseScreen(
    state: LicenseUiState,
    keys: List<SavedKey>,
    onAccountIdChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onDurationChange: (Int) -> Unit,
    onNoteChange: (String) -> Unit,
    onPasteWhatsApp: (String) -> Unit,
    onClearForm: () -> Unit,
    onGenerateClick: () -> Unit,
    onSendToVerify: () -> Unit,
    onQuickCreateKey: () -> Unit,
    onOpenVault: () -> Unit,
    onShowMessage: (String) -> Unit,
    showLockButton: Boolean = false,
    onLockClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val signingKey = keys.firstOrNull { it.canSign && it.algorithm == CryptoAlgorithm.ED25519 }
    val previewExpiry = if (state.durationDays <= 0) {
        "Tsy misy fetra"
    } else {
        LicenseHelper.formatDate(
            (System.currentTimeMillis() / 1000L) + (state.durationDays.toLong() * 86400L)
        )
    }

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
            // Simple clean header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.license_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.license_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showLockButton) {
                        IconButton(
                            onClick = onLockClick,
                            modifier = Modifier.testTag("license_lock_now_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = stringResource(R.string.cd_lock_app),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (state.accountId.isNotEmpty() || state.email.isNotEmpty() || state.generatedToken != null) {
                        IconButton(onClick = onClearForm) {
                            Icon(
                                Icons.Outlined.Clear,
                                contentDescription = stringResource(R.string.cd_clear),
                            )
                        }
                    }
                }
            }

            // Key Status Hero Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = HeroBannerBg,
                border = BorderStroke(
                    1.dp,
                    if (signingKey != null) HeroBannerAccent.copy(alpha = 0.45f)
                    else Color(0xFFFBBF24).copy(alpha = 0.45f),
                ),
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
                                    listOf(
                                        HeroBannerBg.copy(alpha = 0.92f),
                                        HeroBannerBg.copy(alpha = 0.65f),
                                        Color.Transparent,
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusBadge(
                                text = if (signingKey != null) "VONONA HANAO SONIA" else "MILA LAKILE",
                                containerColor = if (signingKey != null) HeroBannerAccent.copy(alpha = 0.22f)
                                else Color(0xFFFBBF24).copy(alpha = 0.24f),
                                contentColor = if (signingKey != null) HeroBannerAccent else Color(0xFFFDE68A),
                            )
                        }
                        if (signingKey != null) {
                            Text(
                                text = signingKey.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = HeroBannerText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "FP: ${signingKey.fingerprint}",
                                style = MaterialTheme.typography.labelSmall,
                                color = HeroBannerMuted,
                            )
                        } else {
                            Text(
                                text = "Tsindrio 'Hamorona Lakile' indray mandeha dia afaka manao lisansa avy hatrany.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HeroBannerText,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onQuickCreateKey,
                                    modifier = Modifier.testTag("license_quick_create_key"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Hamorona Lakile")
                                }
                                TextButton(onClick = onOpenVault) {
                                    Text("Manana Seed?", color = HeroBannerAccent)
                                }
                            }
                        }
                    }
                }
            }

            // 1-Tap WhatsApp Paste Button!
            OutlinedButton(
                onClick = {
                    val clip = readFromClipboard(context)
                    if (clip.isBlank()) {
                        onShowMessage("Tsy misy lahatsoratra nadika ao amin'ny clipboard.")
                    } else {
                        onPasteWhatsApp(clip)
                    }
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("license_paste_whatsapp_btn"),
            ) {
                Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.license_paste_whatsapp))
            }

            // Simple 3-Field Form
            OutlinedTextField(
                value = state.accountId,
                onValueChange = onAccountIdChange,
                label = { Text(stringResource(R.string.license_account_id_label)) },
                placeholder = { Text(stringResource(R.string.license_account_id_hint)) },
                singleLine = true,
                textStyle = MonoBodyStyle,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_account_id_input"),
            )

            OutlinedTextField(
                value = state.email,
                onValueChange = onEmailChange,
                label = { Text(stringResource(R.string.license_email_label)) },
                placeholder = { Text(stringResource(R.string.license_email_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("license_email_input"),
            )

            // Duration presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.license_duration_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Hifarana: $previewExpiry",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DURATION_PRESETS.forEach { (days, label) ->
                        FilterChip(
                            selected = state.durationDays == days,
                            onClick = { onDurationChange(days) },
                            label = { Text(label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("license_days_$days"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.note,
                onValueChange = onNoteChange,
                label = { Text(stringResource(R.string.license_note_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )

            // Error notice
            state.error?.let { err ->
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

            // Big Generate Button
            Button(
                onClick = onGenerateClick,
                enabled = !state.isSigning,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("license_generate_btn"),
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
                    text = stringResource(R.string.license_generate_btn),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            // Generated License Output Card
            AnimatedVisibility(
                visible = state.generatedToken != null && state.generatedPayload != null,
                enter = fadeIn() + expandVertically(),
            ) {
                val token = state.generatedToken.orEmpty()
                val payload = state.generatedPayload
                if (payload != null) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("license_output_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column {
                                    Text(
                                        text = "VITA NY LISANSA!",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = if (payload.isLifetime) "${payload.accountId} • Maharitra mandrakizay"
                                        else "${payload.accountId} • Hifarana ${LicenseHelper.formatDate(payload.expiresAtEpochSec)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = token,
                                    style = MonoBodyStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        copyToClipboard(context, "Lisansa CPF", token) {
                                            onShowMessage("Lisansa nadika!")
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("license_copy_btn"),
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.license_copy_btn), maxLines = 1)
                                }
                                Button(
                                    onClick = {
                                        val msg = LicenseHelper.buildWhatsAppReply(payload, token)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, msg)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Alefa WhatsApp"))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("license_share_btn"),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.license_whatsapp_btn), maxLines = 1)
                                }
                            }

                            OutlinedButton(
                                onClick = onSendToVerify,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("license_test_verify_btn"),
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Andramo hamarinina (Verify)")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
