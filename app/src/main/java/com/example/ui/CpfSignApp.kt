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
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.FormatListBulleted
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.screens.LicenseScreen
import com.example.ui.screens.LicensesListScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PinScreenMode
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
    NavItem(AppTab.LICENSE, R.string.nav_license, Icons.Rounded.Draw, Icons.Outlined.Draw, "nav_license"),
    NavItem(AppTab.REGISTRY, R.string.nav_registry, Icons.Rounded.FormatListBulleted, Icons.Outlined.FormatListBulleted, "nav_registry"),
    NavItem(AppTab.VERIFY, R.string.nav_verify, Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser, "nav_verify"),
    NavItem(AppTab.VAULT, R.string.nav_vault, Icons.Rounded.Key, Icons.Outlined.Key, "nav_vault"),
)

@Composable
fun CpfSignApp(viewModel: CpfViewModel = viewModel()) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    val issuedLicenses by viewModel.issuedLicenses.collectAsStateWithLifecycle()
    val logs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val licenseState by viewModel.licenseState.collectAsStateWithLifecycle()
    val verifyState by viewModel.verifyState.collectAsStateWithLifecycle()
    val cloudState by viewModel.cloudState.collectAsStateWithLifecycle()
    val lockState by viewModel.lockState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val activePinMode = lockState.activePinMode
    if (activePinMode != null) {
        BackHandler(enabled = lockState.isSettingsFlow || activePinMode == PinScreenMode.SETUP) {
            viewModel.cancelPinSettingsFlow()
        }
        PinLockScreen(
            mode = activePinMode,
            canSkipOrCancel = lockState.isSettingsFlow || activePinMode == PinScreenMode.SETUP,
            skipLabel = if (lockState.isSettingsFlow) "Ajanony" else "Mandalo aloha",
            onVerifyPin = viewModel::verifyPin,
            onPinCreated = viewModel::onPinCreated,
            onOldPinVerified = viewModel::onOldPinVerified,
            onUnlocked = viewModel::onUnlocked,
            onSkipOrCancel = viewModel::cancelPinSettingsFlow,
        )
        return
    }

    BackHandler(enabled = currentTab != AppTab.LICENSE) {
        viewModel.selectTab(AppTab.LICENSE)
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
                        AppTab.LICENSE -> LicenseScreen(
                            state = licenseState,
                            keys = keys,
                            onAccountIdChange = viewModel::updateAccountId,
                            onEmailChange = viewModel::updateEmail,
                            onDurationChange = viewModel::updateDurationDays,
                            onNoteChange = viewModel::updateNote,
                            onPasteWhatsApp = viewModel::pasteWhatsAppRequest,
                            onClearForm = viewModel::clearLicenseForm,
                            onGenerateClick = viewModel::generateLicense,
                            onSendToVerify = viewModel::sendLicenseToVerify,
                            onQuickCreateKey = { viewModel.generateEd25519Key() },
                            onOpenVault = { viewModel.selectTab(AppTab.VAULT) },
                            onShowMessage = viewModel::emitMessage,
                            showLockButton = lockState.hasPinSet,
                            onLockClick = viewModel::lockNow,
                        )
                        AppTab.REGISTRY -> LicensesListScreen(
                            licenses = issuedLicenses,
                            onToggleRevoked = viewModel::toggleLicenseRevoked,
                            onVerifyToken = viewModel::verifySpecificToken,
                            onDeleteLicense = viewModel::deleteIssuedLicense,
                            onShowMessage = viewModel::emitMessage,
                        )
                        AppTab.VERIFY -> VerifyScreen(
                            state = verifyState,
                            onTokenInputChange = viewModel::updateTokenInput,
                            onVerifyClick = viewModel::verifyLicense,
                            onToggleRawMode = viewModel::toggleRawMode,
                            onRawPayloadChange = viewModel::updateRawPayload,
                            onRawSignatureChange = viewModel::updateRawSignature,
                            onRawEncodingChange = viewModel::updateRawEncoding,
                            onVerifyRawClick = viewModel::verifyRawEd25519,
                        )
                        AppTab.VAULT -> VaultScreen(
                            keys = keys,
                            logs = logs,
                            cloudState = cloudState,
                            lockState = lockState,
                            onTogglePinLock = viewModel::requestTogglePinLock,
                            onChangePin = viewModel::startPinChangeFromSettings,
                            onRemovePin = viewModel::requestRemovePin,
                            onToggleAutoLockBg = viewModel::setAutoLockOnBackground,
                            onLockNow = viewModel::lockNow,
                            onGenerateEd25519 = viewModel::generateEd25519Key,
                            onImportSeed = viewModel::importEd25519Seed,
                            onImportPublicKey = viewModel::importPublicKey,
                            onDeleteKey = viewModel::deleteKey,
                            onLoadHistoryToken = viewModel::loadHistoryToken,
                            onClearHistory = viewModel::clearHistory,
                            onDeleteHistoryItem = viewModel::deleteHistoryItem,
                            onCloudConfigChange = viewModel::updateCloudConfig,
                            onSaveCloudConfig = viewModel::saveCloudConfig,
                            onPingCloud = viewModel::pingCloud,
                            onShowMessage = viewModel::emitMessage,
                        )
                    }
                }
            }
        }
    }
}
