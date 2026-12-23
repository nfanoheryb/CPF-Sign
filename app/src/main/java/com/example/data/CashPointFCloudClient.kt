package com.example.data

import com.example.crypto.ByteCodecs
import com.example.crypto.CryptoAlgorithm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Real OkHttp client for CashPointF Cloud v1.5 endpoints (/health, /v1.5/verify, /v1.5/sign).
 */
class CashPointFCloudClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun buildClient(timeoutSeconds: Int): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .readTimeout(timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .writeTimeout(timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .build()

    private fun validateUrl(config: CloudConfig, path: String): Result<String> {
        val base = config.baseUrl.trim().trimEnd('/')
        if (base.isEmpty()) {
            return Result.failure(IllegalArgumentException("Ampidiro aloha ny Base URL an'ny CashPointF Cloud v1.5"))
        }
        val lower = base.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Ny URL tokony hanomboka amin'ny https://"))
        }
        if (config.httpsOnly && lower.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Voasakana ny HTTP satria mandeha ny 'HTTPS ihany'"))
        }
        val normalizedPath = if (path.startsWith("/")) path else "/$path"
        return Result.success("$base$normalizedPath")
    }

    suspend fun pingHealth(config: CloudConfig): CloudCallResult = withContext(Dispatchers.IO) {
        val urlResult = validateUrl(config, config.healthPath)
        val url = urlResult.getOrElse {
            return@withContext CloudCallResult(
                action = "PING",
                url = config.baseUrl,
                httpCode = null,
                isSuccess = false,
                latencyMs = 0,
                responseBody = "",
                responseHeaders = "",
                errorMessage = it.message,
            )
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .get()
            .header("X-CPF-Version", "1.5")
            .header("X-CPF-Key-Id", config.keyId)
        if (config.bearerToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.bearerToken}")
        }
        execute("PING", url, reqBuilder.build(), config.timeoutSeconds)
    }

    suspend fun sendVerify(
        config: CloudConfig,
        payload: String,
        signature: String,
        algorithm: CryptoAlgorithm,
        timestamp: String,
    ): CloudCallResult = withContext(Dispatchers.IO) {
        val urlResult = validateUrl(config, config.verifyPath)
        val url = urlResult.getOrElse {
            return@withContext CloudCallResult(
                action = "VERIFY",
                url = config.baseUrl,
                httpCode = null,
                isSuccess = false,
                latencyMs = 0,
                responseBody = "",
                responseHeaders = "",
                errorMessage = it.message,
            )
        }
        val bodyObj = JSONObject().apply {
            put("version", "1.5")
            put("keyId", config.keyId)
            put("algorithm", algorithm.headerValue)
            put("timestamp", timestamp)
            put("sha256", ByteCodecs.sha256Hex(payload))
            put("payload", payload)
            put("signature", signature)
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyObj.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("X-CPF-Version", "1.5")
            .header("X-CPF-Key-Id", config.keyId)
            .header("X-CPF-Algorithm", algorithm.headerValue)
            .header("X-CPF-Timestamp", timestamp)
            .header("X-CPF-Signature", signature)
        if (config.bearerToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.bearerToken}")
        }
        execute("VERIFY", url, reqBuilder.build(), config.timeoutSeconds)
    }

    suspend fun sendSign(
        config: CloudConfig,
        payload: String,
        algorithm: CryptoAlgorithm,
        timestamp: String,
    ): CloudCallResult = withContext(Dispatchers.IO) {
        val urlResult = validateUrl(config, config.signPath)
        val url = urlResult.getOrElse {
            return@withContext CloudCallResult(
                action = "SIGN",
                url = config.baseUrl,
                httpCode = null,
                isSuccess = false,
                latencyMs = 0,
                responseBody = "",
                responseHeaders = "",
                errorMessage = it.message,
            )
        }
        val bodyObj = JSONObject().apply {
            put("version", "1.5")
            put("keyId", config.keyId)
            put("algorithm", algorithm.headerValue)
            put("timestamp", timestamp)
            put("sha256", ByteCodecs.sha256Hex(payload))
            put("payload", payload)
        }
        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyObj.toString().toRequestBody(jsonMediaType))
            .header("Content-Type", "application/json")
            .header("X-CPF-Version", "1.5")
            .header("X-CPF-Key-Id", config.keyId)
            .header("X-CPF-Algorithm", algorithm.headerValue)
            .header("X-CPF-Timestamp", timestamp)
        if (config.bearerToken.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.bearerToken}")
        }
        execute("SIGN", url, reqBuilder.build(), config.timeoutSeconds, extractSig = true)
    }

    private fun execute(
        action: String,
        url: String,
        request: Request,
        timeoutSeconds: Int,
        extractSig: Boolean = false,
    ): CloudCallResult {
        val start = System.currentTimeMillis()
        return try {
            buildClient(timeoutSeconds).newCall(request).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                val headersText = resp.headers.joinToString("\n") { (k, v) -> "$k: $v" }
                val sig = if (extractSig && body.isNotBlank()) {
                    extractSignatureFromJson(body) ?: resp.header("X-CPF-Signature")
                } else null
                CloudCallResult(
                    action = action,
                    url = url,
                    httpCode = resp.code,
                    isSuccess = resp.isSuccessful,
                    latencyMs = elapsed,
                    responseBody = body.take(8000),
                    responseHeaders = headersText,
                    extractedSignature = sig,
                )
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            CloudCallResult(
                action = action,
                url = url,
                httpCode = null,
                isSuccess = false,
                latencyMs = elapsed,
                responseBody = "",
                responseHeaders = "",
                errorMessage = e.localizedMessage ?: e::class.java.simpleName,
            )
        }
    }

    private fun extractSignatureFromJson(body: String): String? = runCatching {
        val json = JSONObject(body)
        when {
            json.has("signature") && !json.isNull("signature") -> json.getString("signature")
            json.has("sig") && !json.isNull("sig") -> json.getString("sig")
            json.has("data") && json.optJSONObject("data")?.has("signature") == true ->
                json.getJSONObject("data").getString("signature")
            else -> null
        }
    }.getOrNull()
}
