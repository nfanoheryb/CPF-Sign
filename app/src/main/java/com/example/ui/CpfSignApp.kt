package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.screens.CloudScreen
import com.example.ui.screens.SignScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.VerifyScreen

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_ITEMS = listOf(
    NavItem(AppTab.VERIFY, R.string.nav_verify, Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser, "nav_verify"),
    NavItem(AppTab.SIGN, R.string.nav_sign, Icons.Rounded.Draw, Icons.Outlined.Draw, "nav_sign"),
    NavItem(AppTab.CLOUD, R.string.nav_cloud, Icons.Rounded.Cloud, Icons.Outlined.Cloud, "nav_cloud"),
    NavItem(AppTab.VAULT, R.string.nav_vault, Icons.Rounded.Key, Icons.Outlined.Key, "nav_vault"),
)

@Composable
fun CpfSignApp(viewModel: CpfViewModel = viewModel()) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    val logs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val verifyState by viewModel.verifyState.collectAsStateWithLifecycle()
    val signState by viewModel.signState.collectAsStateWithLifecycle()
    val cloudState by viewModel.cloudState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back from secondary tabs returns to Verify
    BackHandler(enabled = currentTab != AppTab.VERIFY) {
        viewModel.selectTab(AppTab.VERIFY)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes),
                                    )
                                },
                                label = { Text(stringResource(item.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }

                Crossfade(
                    targetState = currentTab,
                    label = "main_tab_crossfade",
                    modifier = Modifier.weight(1f),
                ) { tab ->
                    when (tab) {
                        AppTab.VERIFY -> VerifyScreen(
                            state = verifyState,
                            keys = keys,
                            onSelectKey = viewModel::updateVerifyKey,
                            onAlgorithmChange = viewModel::updateVerifyAlgorithm,
                            onEncodingChange = viewModel::updateVerifyEncoding,
                            onEnvelopeModeChange = viewModel::updateVerifyEnvelopeMode,
                            onPayloadChange = viewModel::updateVerifyPayload,
                            onSignatureChange = viewModel::updateVerifySignature,
                            onTimestampChange = viewModel::updateVerifyTimestamp,
                            onMethodChange = viewModel::updateVerifyMethod,
                            onPathChange = viewModel::updateVerifyPath,
                            onHmacSecretChange = viewModel::updateVerifyHmacSecret,
                            onCanonicalize = viewModel::canonicalizeVerifyPayload,
                            onPrettyJson = viewModel::prettyVerifyPayload,
                            onVerifyClick = viewModel::runVerify,
                            onShowMessage = viewModel::emitMessage,
                            onNavigateToVault = { viewModel.selectTab(AppTab.VAULT) },
                        )
                        AppTab.SIGN -> SignScreen(
                            state = signState,
                            keys = keys,
                            onSelectKey = viewModel::updateSignKey,
                            onAlgorithmChange = viewModel::updateSignAlgorithm,
                            onEncodingChange = viewModel::updateSignEncoding,
                            onEnvelopeModeChange = viewModel::updateSignEnvelopeMode,
                            onPayloadChange = viewModel::updateSignPayload,
                            onTimestampChange = viewModel::updateSignTimestamp,
                            onRefreshTimestamp = viewModel::refreshSignTimestamp,
                            onMethodChange = viewModel::updateSignMethod,
                            onPathChange = viewModel::updateSignPath,
                            onHmacSecretChange = viewModel::updateSignHmacSecret,
                            onCanonicalize = viewModel::canonicalizeSignPayload,
                            onApplyTemplate = viewModel::applySignTemplate,
                            onSignClick = viewModel::runSign,
                            onSendToVerify = viewModel::sendSignedToVerify,
                            onSendToCloud = viewModel::sendSignedToCloud,
                            onQuickGenerateEd25519 = { viewModel.generateEd25519Key("Ed25519 Device Key") },
                            onQuickGenerateEcdsa = { viewModel.generateHardwareEcdsaKey("ECDSA Keystore Key") },
                            onShowMessage = viewModel::emitMessage,
                        )
                        AppTab.CLOUD -> CloudScreen(
                            state = cloudState,
                            onConfigChange = viewModel::updateCloudConfig,
                            onTestPayloadChange = viewModel::updateCloudTestPayload,
                            onTestSignatureChange = viewModel::updateCloudTestSignature,
                            onTestAlgorithmChange = viewModel::updateCloudTestAlgorithm,
                            onSaveConfig = viewModel::saveCloudConfig,
                            onPingClick = viewModel::pingCloud,
                            onSendVerifyClick = viewModel::sendCloudVerify,
                            onSendSignClick = viewModel::sendCloudSign,
                            onVerifyCloudSigLocally = viewModel::verifyCloudSignatureLocally,
                            onShowMessage = viewModel::emitMessage,
                        )
                        AppTab.VAULT -> VaultScreen(
                            keys = keys,
                            logs = logs,
                            onGenerateEd25519 = { label -> viewModel.generateEd25519Key(label, selectForSign = true) },
                            onGenerateEcdsa = { label -> viewModel.generateHardwareEcdsaKey(label, selectForSign = true) },
                            onImportSeed = { label, seed -> viewModel.importEd25519Seed(label, seed, selectForSign = true) },
                            onImportPublicKey = viewModel::importPublicKey,
                            onDeleteKey = viewModel::deleteKey,
                            onClearHistory = viewModel::clearHistory,
                            onDeleteHistoryItem = viewModel::deleteHistoryItem,
                            onShowMessage = viewModel::emitMessage,
                        )
                    }
                }
            }
        }
    }
}
