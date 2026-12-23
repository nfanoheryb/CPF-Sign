package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.ByteCodecs
import com.example.crypto.ByteEncoding
import com.example.crypto.CryptoAlgorithm
import com.example.crypto.CryptoEngine
import com.example.crypto.EnvelopeMode
import com.example.data.AuditRecord
import com.example.data.AuditType
import com.example.data.CashPointFCloudClient
import com.example.data.CloudCallResult
import com.example.data.CloudConfig
import com.example.data.CpfRepository
import com.example.data.SavedKey
import com.example.data.SignResult
import com.example.data.VerifyResult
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
    VERIFY("verify"),
    SIGN("sign"),
    CLOUD("cloud"),
    VAULT("vault"),
}

data class VerifyUiState(
    val selectedKeyId: String = CpfRepository.PINNED_ID,
    val algorithm: CryptoAlgorithm = CryptoAlgorithm.ED25519,
    val encoding: ByteEncoding = ByteEncoding.BASE64URL,
    val envelopeMode: EnvelopeMode = EnvelopeMode.RAW,
    val payload: String = "",
    val signature: String = "",
    val timestamp: String = currentIsoEpoch(),
    val method: String = "POST",
    val path: String = "/v1.5/verify",
    val hmacSecret: String = "",
    val result: VerifyResult = VerifyResult.Idle,
)

data class SignUiState(
    val selectedKeyId: String = CpfRepository.PINNED_ID,
    val algorithm: CryptoAlgorithm = CryptoAlgorithm.ED25519,
    val outputEncoding: ByteEncoding = ByteEncoding.BASE64URL,
    val envelopeMode: EnvelopeMode = EnvelopeMode.RAW,
    val payload: String = "",
    val timestamp: String = currentIsoEpoch(),
    val method: String = "POST",
    val path: String = "/v1.5/verify",
    val hmacSecret: String = "",
    val isSigning: Boolean = false,
    val signError: String? = null,
    val result: SignResult? = null,
)

data class CloudUiState(
    val config: CloudConfig = CloudConfig(),
    val testPayload: String = "",
    val testSignature: String = "",
    val testAlgorithm: CryptoAlgorithm = CryptoAlgorithm.ED25519,
    val testTimestamp: String = currentIsoEpoch(),
    val isBusy: Boolean = false,
    val lastResult: CloudCallResult? = null,
)

private fun currentIsoEpoch(): String = (System.currentTimeMillis() / 1000L).toString()

class CpfViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CpfRepository(application)
    private val cloudClient = CashPointFCloudClient()

    val keys: StateFlow<List<SavedKey>> = repository.keys
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditRecord>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentTab = MutableStateFlow(AppTab.VERIFY)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _verifyState = MutableStateFlow(VerifyUiState())
    val verifyState: StateFlow<VerifyUiState> = _verifyState.asStateFlow()

    private val _signState = MutableStateFlow(SignUiState())
    val signState: StateFlow<SignUiState> = _signState.asStateFlow()

    private val _cloudState = MutableStateFlow(CloudUiState(config = repository.cloudConfig.value))
    val cloudState: StateFlow<CloudUiState> = _cloudState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    // --- VERIFY ACTIONS ---
    fun updateVerifyKey(key: SavedKey) {
        _verifyState.update {
            it.copy(
                selectedKeyId = key.id,
                algorithm = if (it.algorithm == CryptoAlgorithm.HMAC_SHA256) it.algorithm else key.algorithm,
                result = VerifyResult.Idle,
            )
        }
    }

    fun updateVerifyAlgorithm(algorithm: CryptoAlgorithm) {
        _verifyState.update { it.copy(algorithm = algorithm, result = VerifyResult.Idle) }
    }

    fun updateVerifyEncoding(encoding: ByteEncoding) {
        _verifyState.update { it.copy(encoding = encoding, result = VerifyResult.Idle) }
    }

    fun updateVerifyEnvelopeMode(mode: EnvelopeMode) {
        _verifyState.update {
            it.copy(
                envelopeMode = mode,
                timestamp = if (it.timestamp.isBlank()) currentIsoEpoch() else it.timestamp,
                result = VerifyResult.Idle,
            )
        }
    }

    fun updateVerifyPayload(text: String) {
        _verifyState.update { it.copy(payload = text, result = VerifyResult.Idle) }
    }

    fun updateVerifySignature(text: String) {
        _verifyState.update { it.copy(signature = text, result = VerifyResult.Idle) }
    }

    fun updateVerifyTimestamp(text: String) {
        _verifyState.update { it.copy(timestamp = text, result = VerifyResult.Idle) }
    }

    fun updateVerifyMethod(text: String) {
        _verifyState.update { it.copy(method = text, result = VerifyResult.Idle) }
    }

    fun updateVerifyPath(text: String) {
        _verifyState.update { it.copy(path = text, result = VerifyResult.Idle) }
    }

    fun updateVerifyHmacSecret(text: String) {
        _verifyState.update { it.copy(hmacSecret = text, result = VerifyResult.Idle) }
    }

    fun canonicalizeVerifyPayload() {
        val current = _verifyState.value.payload
        if (current.isBlank()) return
        runCatching { ByteCodecs.canonicalizeJson(current) }
            .onSuccess {
                _verifyState.update { s -> s.copy(payload = it, result = VerifyResult.Idle) }
                emitMessage("JSON voalahatra (canonicalized)")
            }
            .onFailure { emitMessage(it.message ?: "Tsy JSON manan-kery") }
    }

    fun prettyVerifyPayload() {
        val current = _verifyState.value.payload
        if (current.isBlank()) return
        runCatching { ByteCodecs.prettyJson(current) }
            .onSuccess { _verifyState.update { s -> s.copy(payload = it) } }
            .onFailure { emitMessage(it.message ?: "Tsy JSON manan-kery") }
    }

    fun runVerify() {
        val s = _verifyState.value
        val activeKey = keys.value.firstOrNull { it.id == s.selectedKeyId }
            ?: keys.value.firstOrNull()

        if (s.payload.isEmpty()) {
            _verifyState.update { it.copy(result = VerifyResult.Error("Ampidiro aloha ny payload / hafatra hohamarinina.")) }
            return
        }
        if (s.signature.isBlank()) {
            _verifyState.update { it.copy(result = VerifyResult.Error("Ampidiro ny sonia (signature) hohamarinina.")) }
            return
        }
        if (s.algorithm == CryptoAlgorithm.HMAC_SHA256 && s.hmacSecret.isEmpty()) {
            _verifyState.update { it.copy(result = VerifyResult.Error("Ampidiro ny HMAC secret.")) }
            return
        }
        if (s.algorithm != CryptoAlgorithm.HMAC_SHA256 && activeKey == null) {
            _verifyState.update { it.copy(result = VerifyResult.Error("Tsy misy lakile voafidy.")) }
            return
        }

        _verifyState.update { it.copy(result = VerifyResult.Working) }
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val outcome = withContext(Dispatchers.Default) {
                try {
                    val ts = s.timestamp.ifBlank { currentIsoEpoch() }
                    val messageBytes = CryptoEngine.buildSigningInput(
                        payload = s.payload,
                        mode = s.envelopeMode,
                        timestamp = ts,
                        method = s.method.ifBlank { "POST" },
                        path = s.path.ifBlank { "/v1.5/verify" },
                    )
                    val sigBytes = ByteCodecs.decode(s.signature, s.encoding)
                    val payloadHash = ByteCodecs.sha256Hex(s.payload)
                    val preview = String(messageBytes, Charsets.UTF_8)

                    val isValid: Boolean
                    val displayKeyId: String
                    val displayFp: String

                    when (s.algorithm) {
                        CryptoAlgorithm.ED25519 -> {
                            val key = activeKey!!
                            val pubBytes = ByteCodecs.decodeBase64Flexible(key.keyValue)
                            if (pubBytes.size != 32) {
                                return@withContext VerifyResult.Error(
                                    "Ed25519 public key tokony ho 32 bytes (nahita ${pubBytes.size} bytes)"
                                )
                            }
                            if (sigBytes.size != 64) {
                                return@withContext VerifyResult.Error(
                                    "Ed25519 signature tokony ho 64 bytes (nahita ${sigBytes.size} bytes). Hamarino ny encoding (${s.encoding.label})."
                                )
                            }
                            isValid = CryptoEngine.verifyEd25519(messageBytes, sigBytes, pubBytes)
                            displayKeyId = key.keyValue
                            displayFp = key.fingerprint
                        }
                        CryptoAlgorithm.ECDSA_P256 -> {
                            val key = activeKey!!
                            val pubDer = ByteCodecs.decodeBase64Flexible(key.keyValue)
                            isValid = CryptoEngine.verifyEcdsaP256(messageBytes, sigBytes, pubDer)
                            displayKeyId = key.keyValue
                            displayFp = key.fingerprint
                        }
                        CryptoAlgorithm.HMAC_SHA256 -> {
                            if (sigBytes.size != 32) {
                                return@withContext VerifyResult.Error(
                                    "HMAC-SHA256 signature tokony ho 32 bytes (nahita ${sigBytes.size} bytes)."
                                )
                            }
                            isValid = CryptoEngine.verifyHmacSha256(messageBytes, sigBytes, s.hmacSecret)
                            displayKeyId = activeKey?.keyValue ?: CryptoEngine.PINNED_DEFAULT_KEY_ID
                            displayFp = ByteCodecs.shortFingerprint(s.hmacSecret.toByteArray(Charsets.UTF_8))
                        }
                    }

                    val elapsed = System.currentTimeMillis() - start
                    if (isValid) {
                        VerifyResult.Valid(
                            algorithm = s.algorithm,
                            keyId = displayKeyId,
                            fingerprint = displayFp,
                            payloadSha256 = payloadHash,
                            signingInputPreview = preview,
                            timestamp = ts,
                            durationMs = elapsed,
                        )
                    } else {
                        VerifyResult.Invalid(
                            algorithm = s.algorithm,
                            keyId = displayKeyId,
                            reason = "Tsy mifanaraka amin'ny payload, encoding (${s.encoding.label}), na lakile voafidy ity sonia ity.",
                            payloadSha256 = payloadHash,
                            durationMs = elapsed,
                        )
                    }
                } catch (e: Exception) {
                    VerifyResult.Error(e.message ?: "Nisy hadisoana nandritra ny fanamarinana.")
                }
            }

            _verifyState.update { it.copy(result = outcome) }
            val (statusLabel, ok, detail) = when (outcome) {
                is VerifyResult.Valid -> Triple("VALID", true, "Sonia marina (${outcome.durationMs}ms)")
                is VerifyResult.Invalid -> Triple("INVALID", false, outcome.reason)
                is VerifyResult.Error -> Triple("ERROR", false, outcome.message)
                else -> Triple("IDLE", false, "")
            }
            if (statusLabel != "IDLE") {
                repository.logAudit(
                    type = AuditType.VERIFY,
                    status = statusLabel,
                    isSuccess = ok,
                    algorithm = s.algorithm.headerValue,
                    keyId = activeKey?.keyValue ?: CryptoEngine.PINNED_DEFAULT_KEY_ID,
                    payload = s.payload,
                    signature = s.signature,
                    details = detail,
                )
            }
        }
    }

    // --- SIGN ACTIONS ---
    fun updateSignKey(key: SavedKey) {
        _signState.update {
            it.copy(
                selectedKeyId = key.id,
                algorithm = if (it.algorithm == CryptoAlgorithm.HMAC_SHA256) it.algorithm else key.algorithm,
                signError = null,
            )
        }
    }

    fun updateSignAlgorithm(algorithm: CryptoAlgorithm) {
        _signState.update { it.copy(algorithm = algorithm, signError = null) }
    }

    fun updateSignEncoding(encoding: ByteEncoding) {
        _signState.update { it.copy(outputEncoding = encoding) }
    }

    fun updateSignEnvelopeMode(mode: EnvelopeMode) {
        _signState.update {
            it.copy(
                envelopeMode = mode,
                timestamp = if (it.timestamp.isBlank()) currentIsoEpoch() else it.timestamp,
            )
        }
    }

    fun updateSignPayload(text: String) {
        _signState.update { it.copy(payload = text, signError = null) }
    }

    fun updateSignTimestamp(text: String) {
        _signState.update { it.copy(timestamp = text) }
    }

    fun refreshSignTimestamp() {
        _signState.update { it.copy(timestamp = currentIsoEpoch()) }
    }

    fun updateSignMethod(text: String) {
        _signState.update { it.copy(method = text) }
    }

    fun updateSignPath(text: String) {
        _signState.update { it.copy(path = text) }
    }

    fun updateSignHmacSecret(text: String) {
        _signState.update { it.copy(hmacSecret = text, signError = null) }
    }

    fun canonicalizeSignPayload() {
        val current = _signState.value.payload
        if (current.isBlank()) return
        runCatching { ByteCodecs.canonicalizeJson(current) }
            .onSuccess {
                _signState.update { s -> s.copy(payload = it) }
                emitMessage("JSON voalahatra (canonicalized)")
            }
            .onFailure { emitMessage(it.message ?: "Tsy JSON manan-kery") }
    }

    fun applySignTemplate(template: String) {
        val ts = currentIsoEpoch()
        val body = when (template) {
            "transfer" -> """{"type":"cash_in","amount":50000,"currency":"MGA","ref":"CPF-${ts.takeLast(6)}","ts":$ts}"""
            "webhook" -> """{"event":"tx.settled","version":"1.5","keyId":"${CryptoEngine.PINNED_DEFAULT_KEY_ID}","ts":$ts}"""
            "nonce" -> """{"challenge":"cpf_${ByteCodecs.sha256Hex(ts).take(16)}","ts":$ts}"""
            else -> "CashPointF Cloud v1.5 test @ $ts"
        }
        _signState.update { it.copy(payload = body, timestamp = ts, signError = null) }
    }

    fun runSign() {
        val s = _signState.value
        val activeKey = keys.value.firstOrNull { it.id == s.selectedKeyId }
            ?: keys.value.firstOrNull()

        if (s.payload.isEmpty()) {
            _signState.update { it.copy(signError = "Ampidiro aloha ny payload hosoniavina.") }
            return
        }
        if (s.algorithm == CryptoAlgorithm.HMAC_SHA256 && s.hmacSecret.isEmpty()) {
            _signState.update { it.copy(signError = "Ampidiro ny HMAC secret hanaovana sonia.") }
            return
        }
        if (s.algorithm != CryptoAlgorithm.HMAC_SHA256 && (activeKey == null || !activeKey.canSign)) {
            _signState.update {
                it.copy(
                    signError = "Tsy manana private key ny lakile '${activeKey?.label ?: ""}'. Mamoròna Ed25519 / ECDSA HW na import private seed aloha."
                )
            }
            return
        }

        _signState.update { it.copy(isSigning = true, signError = null) }
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val resultPair = withContext(Dispatchers.Default) {
                try {
                    val ts = s.timestamp.ifBlank { currentIsoEpoch() }
                    val messageBytes = CryptoEngine.buildSigningInput(
                        payload = s.payload,
                        mode = s.envelopeMode,
                        timestamp = ts,
                        method = s.method.ifBlank { "POST" },
                        path = s.path.ifBlank { "/v1.5/verify" },
                    )
                    val sigBytes: ByteArray
                    val keyIdStr: String
                    when (s.algorithm) {
                        CryptoAlgorithm.ED25519 -> {
                            val key = activeKey!!
                            val seed = repository.decryptSeed(key)
                                ?: error("Tsy voavaha ny private seed voatahiry.")
                            sigBytes = CryptoEngine.signEd25519(messageBytes, seed)
                            keyIdStr = key.keyValue
                        }
                        CryptoAlgorithm.ECDSA_P256 -> {
                            val key = activeKey!!
                            val alias = key.keystoreAlias
                                ?: error("Tsy misy AndroidKeyStore alias.")
                            sigBytes = CryptoEngine.signWithHardwareEcdsa(alias, messageBytes)
                            keyIdStr = key.keyValue
                        }
                        CryptoAlgorithm.HMAC_SHA256 -> {
                            sigBytes = CryptoEngine.signHmacSha256(messageBytes, s.hmacSecret)
                            keyIdStr = activeKey?.keyValue ?: CryptoEngine.PINNED_DEFAULT_KEY_ID
                        }
                    }
                    val elapsed = System.currentTimeMillis() - start
                    Result.success(
                        SignResult(
                            algorithm = s.algorithm,
                            keyId = keyIdStr,
                            payload = s.payload,
                            signatureBytes = sigBytes,
                            timestamp = ts,
                            envelopeMode = s.envelopeMode,
                            payloadSha256 = ByteCodecs.sha256Hex(s.payload),
                            signingInputPreview = String(messageBytes, Charsets.UTF_8),
                            durationMs = elapsed,
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

            resultPair.onSuccess { res ->
                _signState.update { it.copy(isSigning = false, result = res, signError = null) }
                repository.logAudit(
                    type = AuditType.SIGN,
                    status = "SIGNED",
                    isSuccess = true,
                    algorithm = res.algorithm.headerValue,
                    keyId = res.keyId,
                    payload = res.payload,
                    signature = res.signatureIn(s.outputEncoding),
                    details = "Sonia vita (${res.durationMs}ms, ${res.envelopeMode.label})",
                )
            }.onFailure { err ->
                _signState.update {
                    it.copy(isSigning = false, signError = err.message ?: "Tsy nahomby ny fanaovana sonia.")
                }
            }
        }
    }

    fun sendSignedToVerify() {
        val s = _signState.value
        val res = s.result ?: return
        _verifyState.update {
            it.copy(
                selectedKeyId = s.selectedKeyId,
                algorithm = res.algorithm,
                encoding = s.outputEncoding,
                envelopeMode = res.envelopeMode,
                payload = res.payload,
                signature = res.signatureIn(s.outputEncoding),
                timestamp = res.timestamp,
                method = s.method,
                path = s.path,
                hmacSecret = if (res.algorithm == CryptoAlgorithm.HMAC_SHA256) s.hmacSecret else it.hmacSecret,
                result = VerifyResult.Idle,
            )
        }
        _currentTab.value = AppTab.VERIFY
        emitMessage("Nalefa ao amin'ny Verify")
    }

    fun sendSignedToCloud() {
        val s = _signState.value
        val res = s.result ?: return
        _cloudState.update {
            it.copy(
                config = it.config.copy(keyId = res.keyId),
                testPayload = res.payload,
                testSignature = res.signatureIn(s.outputEncoding),
                testAlgorithm = res.algorithm,
                testTimestamp = res.timestamp,
            )
        }
        _currentTab.value = AppTab.CLOUD
        emitMessage("Vonona halefa amin'ny CashPointF Cloud v1.5")
    }

    // --- CLOUD v1.5 ACTIONS ---
    fun updateCloudConfig(transform: (CloudConfig) -> CloudConfig) {
        _cloudState.update { it.copy(config = transform(it.config)) }
    }

    fun updateCloudTestPayload(text: String) {
        _cloudState.update { it.copy(testPayload = text) }
    }

    fun updateCloudTestSignature(text: String) {
        _cloudState.update { it.copy(testSignature = text) }
    }

    fun updateCloudTestAlgorithm(algo: CryptoAlgorithm) {
        _cloudState.update { it.copy(testAlgorithm = algo) }
    }

    fun saveCloudConfig() {
        repository.saveCloudConfig(_cloudState.value.config)
        _cloudState.update { it.copy(config = repository.cloudConfig.value) }
        emitMessage("Voatahiry ny firafitry ny Cloud v1.5")
    }

    fun pingCloud() {
        val cfg = _cloudState.value.config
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
                details = res.errorMessage ?: "Latency: ${res.latencyMs}ms",
            )
        }
    }

    fun sendCloudVerify() {
        val cs = _cloudState.value
        if (cs.testPayload.isBlank() || cs.testSignature.isBlank()) {
            emitMessage("Ampidiro ny payload sy signature aloha.")
            return
        }
        repository.saveCloudConfig(cs.config)
        _cloudState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val ts = cs.testTimestamp.ifBlank { currentIsoEpoch() }
            val res = cloudClient.sendVerify(
                config = cs.config,
                payload = cs.testPayload,
                signature = cs.testSignature,
                algorithm = cs.testAlgorithm,
                timestamp = ts,
            )
            _cloudState.update { it.copy(isBusy = false, lastResult = res) }
            repository.logAudit(
                type = AuditType.CLOUD,
                status = res.httpCode?.let { "HTTP $it" } ?: "ERROR",
                isSuccess = res.isSuccess,
                algorithm = cs.testAlgorithm.headerValue,
                keyId = cs.config.keyId,
                payload = cs.testPayload,
                signature = cs.testSignature,
                details = res.errorMessage ?: "POST Verify (${res.latencyMs}ms)",
            )
        }
    }

    fun sendCloudSign() {
        val cs = _cloudState.value
        if (cs.testPayload.isBlank()) {
            emitMessage("Ampidiro ny payload hosoniavin'ny Cloud.")
            return
        }
        repository.saveCloudConfig(cs.config)
        _cloudState.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val ts = cs.testTimestamp.ifBlank { currentIsoEpoch() }
            val res = cloudClient.sendSign(
                config = cs.config,
                payload = cs.testPayload,
                algorithm = cs.testAlgorithm,
                timestamp = ts,
            )
            _cloudState.update {
                it.copy(
                    isBusy = false,
                    lastResult = res,
                    testSignature = res.extractedSignature ?: it.testSignature,
                )
            }
            repository.logAudit(
                type = AuditType.CLOUD,
                status = res.httpCode?.let { "HTTP $it" } ?: "ERROR",
                isSuccess = res.isSuccess,
                algorithm = cs.testAlgorithm.headerValue,
                keyId = cs.config.keyId,
                payload = cs.testPayload,
                signature = res.extractedSignature.orEmpty(),
                details = res.errorMessage ?: "POST Sign (${res.latencyMs}ms)",
            )
        }
    }

    fun verifyCloudSignatureLocally() {
        val cs = _cloudState.value
        val sig = cs.lastResult?.extractedSignature ?: cs.testSignature
        if (sig.isBlank()) {
            emitMessage("Tsy misy signature azo avy amin'ny Cloud.")
            return
        }
        _verifyState.update {
            it.copy(
                algorithm = cs.testAlgorithm,
                payload = cs.testPayload,
                signature = sig,
                timestamp = cs.testTimestamp,
                result = VerifyResult.Idle,
            )
        }
        _currentTab.value = AppTab.VERIFY
        emitMessage("Nalefa ho hamarinina ao anaty App")
    }

    // --- VAULT ACTIONS ---
    fun generateEd25519Key(label: String, selectForSign: Boolean = true) {
        viewModelScope.launch {
            runCatching { repository.generateEd25519Key(label) }
                .onSuccess { key ->
                    if (selectForSign) {
                        _signState.update {
                            it.copy(selectedKeyId = key.id, algorithm = CryptoAlgorithm.ED25519, signError = null)
                        }
                    }
                    emitMessage("Ed25519 vaovao voaforona (${key.fingerprint.take(9)}…)")
                }
                .onFailure { emitMessage(it.message ?: "Tsy nahomby") }
        }
    }

    fun generateHardwareEcdsaKey(label: String, selectForSign: Boolean = true) {
        viewModelScope.launch {
            runCatching { repository.generateHardwareEcdsaKey(label) }
                .onSuccess { key ->
                    if (selectForSign) {
                        _signState.update {
                            it.copy(selectedKeyId = key.id, algorithm = CryptoAlgorithm.ECDSA_P256, signError = null)
                        }
                    }
                    emitMessage("ECDSA Keystore voaforona")
                }
                .onFailure { emitMessage(it.message ?: "Tsy nahomby ny AndroidKeyStore") }
        }
    }

    fun importEd25519Seed(label: String, rawSeed: String, selectForSign: Boolean = true) {
        viewModelScope.launch {
            runCatching { repository.importEd25519Seed(label, rawSeed) }
                .onSuccess { key ->
                    if (selectForSign) {
                        _signState.update {
                            it.copy(selectedKeyId = key.id, algorithm = CryptoAlgorithm.ED25519, signError = null)
                        }
                    }
                    val matchNote = if (key.keyValue == CryptoEngine.PINNED_DEFAULT_KEY_ID) {
                        "Mifanaraka amin'ny 7FdldnjV…fdo!"
                    } else {
                        "Voatahiry voaarovy (AES-GCM)"
                    }
                    emitMessage(matchNote)
                }
                .onFailure { emitMessage(it.message ?: "Diso ny private seed") }
        }
    }

    fun importPublicKey(label: String, rawKey: String, algorithm: CryptoAlgorithm) {
        viewModelScope.launch {
            runCatching { repository.importPublicKey(label, rawKey, algorithm) }
                .onSuccess { emitMessage("Public key '${it.label}' voatahiry") }
                .onFailure { emitMessage(it.message ?: "Tsy manan-kery ny public key") }
        }
    }

    fun deleteKey(key: SavedKey) {
        viewModelScope.launch {
            repository.deleteKey(key)
            if (_verifyState.value.selectedKeyId == key.id) {
                _verifyState.update { it.copy(selectedKeyId = CpfRepository.PINNED_ID) }
            }
            if (_signState.value.selectedKeyId == key.id) {
                _signState.update { it.copy(selectedKeyId = CpfRepository.PINNED_ID) }
            }
            emitMessage("Lakile voafafa")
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
