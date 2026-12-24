package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.AppLockManager
import com.example.crypto.ByteCodecs
import com.example.crypto.ByteEncoding
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.LicenseHelper
import com.example.crypto.LicensePayload
import com.example.crypto.LicenseVerifyOutcome
import com.example.crypto.SecureKeyVault
import com.example.data.AuditRecord
import com.example.data.AuditType
import com.example.data.CashPointFCloudClient
import com.example.data.CloudCallResult
import com.example.data.CloudConfig
import com.example.data.CpfRepository
import com.example.data.IssuedLicense
import com.example.data.SavedKey
import com.example.ui.screens.PinScreenMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val route: String) {
    LICENSE("license"),
    REGISTRY("registry"),
    VERIFY("verify"),
    VAULT("vault"),
}

data class LicenseUiState(
    val accountId: String = "",
    val email: String = "",
    val durationDays: Int = 30, // 0 = Mandrakizay (Lifetime)
    val note: String = "",
    val isSigning: Boolean = false,
    val error: String? = null,
    val generatedToken: String? = null,
    val generatedPayload: LicensePayload? = null,
    val usedKeyLabel: String = "",
)

data class SimpleVerifyUiState(
    val tokenInput: String = "",
    val isWorking: Boolean = false,
    val outcome: LicenseVerifyOutcome = LicenseVerifyOutcome.Idle,
    val showRawMode: Boolean = false,
    val rawPayload: String = "",
    val rawSignature: String = "",
    val rawEncoding: ByteEncoding = ByteEncoding.BASE64URL,
    val rawStatusMessage: String? = null,
    val rawIsValid: Boolean? = null,
)

data class CloudUiState(
    val config: CloudConfig = CloudConfig(),
    val isBusy: Boolean = false,
    val lastResult: CloudCallResult? = null,
)

data class AppLockUiState(
    val hasPinSet: Boolean = false,
    val isEnabled: Boolean = false,
    val autoLockOnBackground: Boolean = true,
    /** Non-null whenever the full-screen PIN gate must be displayed. */
    val activePinMode: PinScreenMode? = null,
    /** True when the modal PIN flow was launched from Vault settings to change/disable/setup. */
    val isSettingsFlow: Boolean = false,
    /** Pending action after verifying the old PIN. */
    val pendingAfterOldPin: PendingPinAction = PendingPinAction.NONE,
)

enum class PendingPinAction { NONE, CHANGE_PIN, DISABLE_PIN, REMOVE_PIN }

class CpfViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CpfRepository(application)
    private val lockManager = AppLockManager(SecureKeyVault(application))
    private val cloudClient = CashPointFCloudClient()
    private var lastBackgroundedAtMillis: Long = 0L

    val keys: StateFlow<List<SavedKey>> = repository.keys
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val issuedLicenses: StateFlow<List<IssuedLicense>> = repository.issuedLicenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditRecord>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(AppTab.LICENSE)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _licenseState = MutableStateFlow(LicenseUiState())
    val licenseState: StateFlow<LicenseUiState> = _licenseState.asStateFlow()

    private val _verifyState = MutableStateFlow(SimpleVerifyUiState())
    val verifyState: StateFlow<SimpleVerifyUiState> = _verifyState.asStateFlow()

    private val _cloudState = MutableStateFlow(CloudUiState(config = repository.cloudConfig.value))
    val cloudState: StateFlow<CloudUiState> = _cloudState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _lockState = MutableStateFlow(buildInitialLockState())
    val lockState: StateFlow<AppLockUiState> = _lockState.asStateFlow()

    private fun buildInitialLockState(): AppLockUiState {
        val hasPin = lockManager.hasPinSet()
        val enabled = lockManager.isLockEnabled()
        val autoBg = lockManager.isAutoLockOnBackground()
        val startMode = when {
            enabled -> PinScreenMode.UNLOCK
            lockManager.shouldPromptSetupOnLaunch() -> PinScreenMode.SETUP
            else -> null
        }
        return AppLockUiState(
            hasPinSet = hasPin,
            isEnabled = enabled,
            autoLockOnBackground = autoBg,
            activePinMode = startMode,
            isSettingsFlow = false,
        )
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    // --- APP LOCK (PIN) ACTIONS ---
    fun verifyPin(pin: String): Boolean = lockManager.verifyPin(pin)

    fun onUnlocked() {
        lastBackgroundedAtMillis = 0L
        _lockState.update {
            it.copy(
                activePinMode = null,
                isSettingsFlow = false,
                pendingAfterOldPin = PendingPinAction.NONE,
            )
        }
    }

    fun onPinCreated(pin: String) {
        val wasSettingsFlow = _lockState.value.isSettingsFlow
        lockManager.setPin(pin)
        _lockState.update {
            it.copy(
                hasPinSet = true,
                isEnabled = true,
                activePinMode = null,
                isSettingsFlow = false,
                pendingAfterOldPin = PendingPinAction.NONE,
            )
        }
        emitMessage(
            if (wasSettingsFlow) "Voatahiry ny kaody PIN vaovao!"
            else "Voahidy amin'ny kaody PIN ny CPF Sign!"
        )
    }

    fun skipInitialPinSetup() {
        lockManager.markInitialSetupSkipped()
        _lockState.update {
            it.copy(activePinMode = null, isSettingsFlow = false, pendingAfterOldPin = PendingPinAction.NONE)
        }
    }

    fun startPinSetupFromSettings() {
        _lockState.update {
            it.copy(
                activePinMode = PinScreenMode.CHANGE_NEW,
                isSettingsFlow = true,
                pendingAfterOldPin = PendingPinAction.NONE,
            )
        }
    }

    fun startPinChangeFromSettings() {
        if (!lockManager.hasPinSet()) {
            startPinSetupFromSettings()
            return
        }
        _lockState.update {
            it.copy(
                activePinMode = PinScreenMode.CHANGE_VERIFY_OLD,
                isSettingsFlow = true,
                pendingAfterOldPin = PendingPinAction.CHANGE_PIN,
            )
        }
    }

    fun requestTogglePinLock(enable: Boolean) {
        if (enable) {
            if (!lockManager.hasPinSet()) {
                startPinSetupFromSettings()
            } else {
                lockManager.setLockEnabled(true)
                _lockState.update { it.copy(isEnabled = true) }
                emitMessage("Naverina nalefa ny kaody PIN.")
            }
        } else {
            // Require verifying current PIN before disabling lock
            _lockState.update {
                it.copy(
                    activePinMode = PinScreenMode.CHANGE_VERIFY_OLD,
                    isSettingsFlow = true,
                    pendingAfterOldPin = PendingPinAction.DISABLE_PIN,
                )
            }
        }
    }

    fun requestRemovePin() {
        if (!lockManager.hasPinSet()) return
        _lockState.update {
            it.copy(
                activePinMode = PinScreenMode.CHANGE_VERIFY_OLD,
                isSettingsFlow = true,
                pendingAfterOldPin = PendingPinAction.REMOVE_PIN,
            )
        }
    }

    fun onOldPinVerified() {
        when (_lockState.value.pendingAfterOldPin) {
            PendingPinAction.CHANGE_PIN -> {
                _lockState.update {
                    it.copy(
                        activePinMode = PinScreenMode.CHANGE_NEW,
                        pendingAfterOldPin = PendingPinAction.NONE,
                    )
                }
            }
            PendingPinAction.DISABLE_PIN -> {
                lockManager.setLockEnabled(false)
                _lockState.update {
                    it.copy(
                        isEnabled = false,
                        activePinMode = null,
                        isSettingsFlow = false,
                        pendingAfterOldPin = PendingPinAction.NONE,
                    )
                }
                emitMessage("Voaato ny kaody PIN.")
            }
            PendingPinAction.REMOVE_PIN -> {
                lockManager.clearPin()
                _lockState.update {
                    it.copy(
                        hasPinSet = false,
                        isEnabled = false,
                        activePinMode = null,
                        isSettingsFlow = false,
                        pendingAfterOldPin = PendingPinAction.NONE,
                    )
                }
                emitMessage("Voafafa ny kaody PIN.")
            }
            PendingPinAction.NONE -> onUnlocked()
        }
    }

    fun cancelPinSettingsFlow() {
        if (_lockState.value.isSettingsFlow) {
            _lockState.update {
                it.copy(
                    activePinMode = null,
                    isSettingsFlow = false,
                    pendingAfterOldPin = PendingPinAction.NONE,
                )
            }
        } else if (_lockState.value.activePinMode == PinScreenMode.SETUP) {
            skipInitialPinSetup()
        }
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        lockManager.setAutoLockOnBackground(enabled)
        _lockState.update { it.copy(autoLockOnBackground = enabled) }
    }

    fun lockNow() {
        if (!lockManager.hasPinSet()) {
            startPinSetupFromSettings()
            return
        }
        lockManager.setLockEnabled(true)
        _lockState.update {
            it.copy(
                isEnabled = true,
                activePinMode = PinScreenMode.UNLOCK,
                isSettingsFlow = false,
                pendingAfterOldPin = PendingPinAction.NONE,
            )
        }
    }

    fun onAppBackgrounded() {
        lastBackgroundedAtMillis = System.currentTimeMillis()
    }

    fun onAppForegrounded() {
        val bgAt = lastBackgroundedAtMillis
        lastBackgroundedAtMillis = 0L
        if (bgAt == 0L) return
        val elapsed = System.currentTimeMillis() - bgAt
        // 30s grace period lets the user hop to WhatsApp to paste requests/send replies smoothly
        if (elapsed >= 30_000L && lockManager.isLockEnabled() && lockManager.isAutoLockOnBackground()) {
            _lockState.update {
                if (it.activePinMode == null) it.copy(activePinMode = PinScreenMode.UNLOCK, isSettingsFlow = false)
                else it
            }
        }
    }

    // --- LICENSE (SIGN) ACTIONS ---
    fun updateAccountId(v: String) {
        _licenseState.update { it.copy(accountId = v, error = null) }
    }

    fun updateEmail(v: String) {
        _licenseState.update { it.copy(email = v, error = null) }
    }

    fun updateDurationDays(days: Int) {
        _licenseState.update {
            it.copy(
                durationDays = if (days <= 0) 0 else days.coerceIn(1, 3650),
                error = null,
            )
        }
    }

    fun updateNote(v: String) {
        _licenseState.update { it.copy(note = v) }
    }

    fun clearLicenseForm() {
        _licenseState.value = LicenseUiState()
    }

    fun pasteWhatsAppRequest(rawText: String) {
        val parsed = LicenseHelper.parseWhatsAppRequest(rawText)
        if (parsed == null) {
            emitMessage("Tsy nahita ID Kaonty na Gmail tao amin'ny hafatra.")
            return
        }
        _licenseState.update {
            it.copy(
                accountId = parsed.accountId.ifBlank { it.accountId },
                email = parsed.email.ifBlank { it.email },
                durationDays = if (parsed.isLifetime) 0 else parsed.durationDays,
                error = null,
            )
        }
        emitMessage("Voafeno avy amin'ny WhatsApp!")
    }

    fun generateLicense() {
        val s = _licenseState.value
        val id = s.accountId.trim()
        if (id.isEmpty()) {
            _licenseState.update { it.copy(error = "Ampidiro ny ID Kaonty (ohatra: CPF-680729).") }
            return
        }
        val signingKey = keys.value.firstOrNull { it.canSign && it.algorithm == CryptoAlgorithm.ED25519 }
        if (signingKey == null) {
            _licenseState.update {
                it.copy(error = "Tsy mbola misy lakile Ed25519 fanaovana sonia. Tsindrio 'Hamorona Lakile' eo ambony.")
            }
            return
        }

        _licenseState.update { it.copy(isSigning = true, error = null) }
        viewModelScope.launch {
            val isLife = s.durationDays <= 0
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val seed = repository.decryptSeed(signingKey)
                        ?: error("Tsy voavaha ny private seed voatahiry.")
                    val nowSec = System.currentTimeMillis() / 1000L
                    val expSec = if (isLife) 0L else nowSec + (s.durationDays.toLong() * 86400L)
                    val payload = LicensePayload(
                        version = "1.5",
                        app = "CashPointF",
                        accountId = id,
                        email = s.email.trim(),
                        issuedAtEpochSec = nowSec,
                        expiresAtEpochSec = expSec,
                        durationDays = if (isLife) 0 else s.durationDays,
                        keyId = signingKey.keyValue,
                        isLifetime = isLife,
                        note = s.note.trim(),
                    )
                    val token = LicenseHelper.signLicenseToken(payload, seed)
                    payload to token
                }
            }

            result.onSuccess { (payload, token) ->
                _licenseState.update {
                    it.copy(
                        isSigning = false,
                        error = null,
                        generatedToken = token,
                        generatedPayload = payload,
                        usedKeyLabel = signingKey.label,
                    )
                }
                // Save automatically to the Alalana registry!
                repository.saveIssuedLicense(
                    accountId = payload.accountId,
                    email = payload.email,
                    token = token,
                    issuedAtEpochSec = payload.issuedAtEpochSec,
                    expiresAtEpochSec = payload.expiresAtEpochSec,
                    durationDays = payload.durationDays,
                    isLifetime = payload.isLifetime,
                    keyLabel = signingKey.label,
                    note = payload.note,
                )
                val expiryText = if (payload.isLifetime) "Mandrakizay"
                else "Hifarana: ${LicenseHelper.formatDate(payload.expiresAtEpochSec)}"
                repository.logAudit(
                    type = AuditType.SIGN,
                    status = if (payload.isLifetime) "MANDRAKIZAY" else "LISANSA",
                    isSuccess = true,
                    algorithm = "Ed25519",
                    keyId = signingKey.keyValue,
                    payload = "${payload.accountId} | ${payload.email} | ${if (payload.isLifetime) "Mandrakizay" else "${payload.durationDays} andro"}",
                    signature = token,
                    details = expiryText,
                )
                emitMessage("Voatahiry ao amin'ny Alalana!")
            }.onFailure { err ->
                _licenseState.update {
                    it.copy(isSigning = false, error = err.message ?: "Tsy nahomby ny fanaovana lisansa.")
                }
            }
        }
    }

    fun sendLicenseToVerify() {
        val token = _licenseState.value.generatedToken ?: return
        verifySpecificToken(token)
    }

    fun verifySpecificToken(token: String) {
        _verifyState.update {
            it.copy(
                tokenInput = token,
                outcome = LicenseVerifyOutcome.Idle,
                showRawMode = false,
            )
        }
        _currentTab.value = AppTab.VERIFY
        verifyLicense()
    }

    // --- REGISTRY (ALALANA) ACTIONS ---
    fun toggleLicenseRevoked(license: IssuedLicense) {
        viewModelScope.launch {
            val newRevoked = !license.isRevoked
            repository.setLicenseRevoked(license.id, newRevoked)
            emitMessage(if (newRevoked) "${license.accountId} notapahana (TAPAKA)" else "${license.accountId} novelomina indray!")
        }
    }

    fun deleteIssuedLicense(license: IssuedLicense) {
        viewModelScope.launch {
            repository.deleteIssuedLicense(license.id)
            emitMessage("${license.accountId} voafafa")
        }
    }

    // --- VERIFY ACTIONS ---
    fun updateTokenInput(v: String) {
        _verifyState.update { it.copy(tokenInput = v, outcome = LicenseVerifyOutcome.Idle) }
    }

    fun toggleRawMode() {
        _verifyState.update {
            it.copy(showRawMode = !it.showRawMode, rawStatusMessage = null, rawIsValid = null)
        }
    }

    fun updateRawPayload(v: String) {
        _verifyState.update { it.copy(rawPayload = v, rawStatusMessage = null, rawIsValid = null) }
    }

    fun updateRawSignature(v: String) {
        _verifyState.update { it.copy(rawSignature = v, rawStatusMessage = null, rawIsValid = null) }
    }

    fun updateRawEncoding(enc: ByteEncoding) {
        _verifyState.update { it.copy(rawEncoding = enc, rawStatusMessage = null, rawIsValid = null) }
    }

    fun verifyLicense() {
        val input = _verifyState.value.tokenInput
        _verifyState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val candidates = keys.value
                .filter { it.algorithm == CryptoAlgorithm.ED25519 }
                .map { it.label to it.keyValue }
                .ifEmpty {
                    listOf(CryptoEngine.PINNED_KEY_LABEL to CryptoEngine.PINNED_DEFAULT_KEY_ID)
                }
            val revokedSet = issuedLicenses.value
                .filter { it.isRevoked }
                .map { it.token.trim().replace("\\s+".toRegex(), "") }
                .toSet()

            val outcome = withContext(Dispatchers.Default) {
                LicenseHelper.verifyLicenseToken(
                    rawToken = input,
                    candidateKeys = candidates,
                    revokedTokens = revokedSet,
                )
            }
            _verifyState.update { it.copy(isWorking = false, outcome = outcome) }

            val (status, ok, summary, detail) = when (outcome) {
                is LicenseVerifyOutcome.Valid -> {
                    val label = when {
                        outcome.isRevokedLocally -> "TAPAKA"
                        outcome.isExpired -> "LANY DATY"
                        outcome.isLifetime -> "MANDRAKIZAY"
                        else -> "MARINA"
                    }
                    listOf(
                        label,
                        (!outcome.isRevokedLocally && !outcome.isExpired).toString(),
                        "${outcome.payload.accountId} | ${outcome.payload.email}",
                        if (outcome.isLifetime) "Maharitra mandrakizay"
                        else "Hifarana: ${LicenseHelper.formatDate(outcome.payload.expiresAtEpochSec)}",
                    )
                }
                is LicenseVerifyOutcome.Invalid -> listOf("DISO", "false", outcome.title, outcome.message)
                LicenseVerifyOutcome.Idle -> return@launch
            }
            repository.logAudit(
                type = AuditType.VERIFY,
                status = status,
                isSuccess = ok.toBoolean(),
                algorithm = "Ed25519",
                keyId = (outcome as? LicenseVerifyOutcome.Valid)?.usedKeyId
                    ?: CryptoEngine.PINNED_DEFAULT_KEY_ID,
                payload = summary,
                signature = input.trim().take(80),
                details = detail,
            )
        }
    }

    fun verifyRawEd25519() {
        val s = _verifyState.value
        if (s.rawPayload.isEmpty() || s.rawSignature.isBlank()) {
            _verifyState.update {
                it.copy(rawIsValid = false, rawStatusMessage = "Fenoy ny payload sy signature aloha.")
            }
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                runCatching {
                    val sig = ByteCodecs.decode(s.rawSignature, s.rawEncoding)
                    if (sig.size != 64) {
                        error("Tokony ho 64 bytes ny Ed25519 signature (nahita ${sig.size} bytes).")
                    }
                    val msg = s.rawPayload.toByteArray(Charsets.UTF_8)
                    keys.value
                        .filter { it.algorithm == CryptoAlgorithm.ED25519 }
                        .firstOrNull { key ->
                            val pub = runCatching { ByteCodecs.decodeBase64Flexible(key.keyValue) }.getOrNull()
                            pub != null && pub.size == 32 && CryptoEngine.verifyEd25519(msg, sig, pub)
                        }
                }
            }
            res.onSuccess { matchedKey ->
                _verifyState.update {
                    it.copy(
                        rawIsValid = matchedKey != null,
                        rawStatusMessage = if (matchedKey != null) "MARINA ny sonia (${matchedKey.label})"
                        else "DISO — tsy mifanaraka amin'ny lakile voatahiry.",
                    )
                }
            }.onFailure { err ->
                _verifyState.update {
                    it.copy(rawIsValid = false, rawStatusMessage = err.message ?: "Endrika diso.")
                }
            }
        }
    }

    // --- CLOUD OPTIONAL CONFIG ---
    fun updateCloudConfig(transform: (CloudConfig) -> CloudConfig) {
        _cloudState.update { it.copy(config = transform(it.config)) }
    }

    fun saveCloudConfig() {
        repository.saveCloudConfig(_cloudState.value.config)
        _cloudState.update { it.copy(config = repository.cloudConfig.value) }
        emitMessage("Voatahiry ny URL")
    }

    fun pingCloud() {
        val cfg = _cloudState.value.config
        if (cfg.baseUrl.isBlank()) {
            emitMessage("Ampidiro aloha ny URL https://...")
            return
        }
        repository.saveCloudConfig(cfg)
        _cloudState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val res = cloudClient.pingHealth(cfg)
            _cloudState.update { it.copy(isBusy = false, lastResult = res) }
            repository.logAudit(
                type = AuditType.CLOUD,
                status = res.httpCode?.let { "HTTP $it" } ?: "ERROR",
                isSuccess = res.isSuccess,
                algorithm = "HEALTH",
                keyId = cfg.keyId,
                payload = res.url,
                signature = "",
                details = res.errorMessage ?: "${res.latencyMs}ms",
            )
        }
    }

    // --- VAULT ACTIONS ---
    fun generateEd25519Key(label: String = "Lakile Lisansa Ed25519") {
        viewModelScope.launch {
            runCatching { repository.generateEd25519Key(label) }
                .onSuccess { key ->
                    _licenseState.update { it.copy(error = null) }
                    emitMessage("Lakile vonona hanao lisansa! (${key.fingerprint.take(9)}…)")
                }
                .onFailure { emitMessage(it.message ?: "Tsy nahomby") }
        }
    }

    fun importEd25519Seed(label: String, rawSeed: String) {
        viewModelScope.launch {
            runCatching { repository.importEd25519Seed(label, rawSeed) }
                .onSuccess { key ->
                    _licenseState.update { it.copy(error = null) }
                    val note = if (key.keyValue == CryptoEngine.PINNED_DEFAULT_KEY_ID) {
                        "MIFANARAKA amin'ny 7FdldnjV…fdo!"
                    } else {
                        "Seed voatahiry voaarovy!"
                    }
                    emitMessage(note)
                }
                .onFailure { emitMessage(it.message ?: "Diso ny private seed") }
        }
    }

    fun importPublicKey(label: String, rawKey: String) {
        viewModelScope.launch {
            runCatching { repository.importPublicKey(label, rawKey, CryptoAlgorithm.ED25519) }
                .onSuccess { emitMessage("Public key '${it.label}' voatahiry") }
                .onFailure { emitMessage(it.message ?: "Tsy manan-kery ny public key") }
        }
    }

    fun deleteKey(key: SavedKey) {
        viewModelScope.launch {
            repository.deleteKey(key)
            emitMessage("Lakile voafafa")
        }
    }

    fun loadHistoryToken(record: AuditRecord) {
        if (record.signaturePreview.startsWith("CPF1")) {
            verifySpecificToken(record.signaturePreview)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAuditLogs()
            emitMessage("Tantara voafafa")
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteAudit(id)
        }
    }
}
