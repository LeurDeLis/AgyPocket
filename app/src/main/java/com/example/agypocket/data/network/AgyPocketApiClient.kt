package com.example.agypocket.data.network

import com.example.agypocket.data.model.BridgeStatus
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.DirectoryResponse
import com.example.agypocket.data.model.HealthInfo
import com.example.agypocket.data.model.MediaAttachment
import com.example.agypocket.data.model.ProtocolParsers
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.TranscriptResponse
import com.example.agypocket.data.model.UsageLiveSnapshot
import com.example.agypocket.data.model.UsageOverviewResponse
import com.example.agypocket.data.model.VoiceConfig
import com.example.agypocket.data.model.VoiceConfigTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Unauthorized(val message: String) : ApiResult<Nothing>()
    data class Error(val message: String, val httpCode: Int = 0) : ApiResult<Nothing>()
}

class AgyPocketApiClient(
    val okHttpClient: OkHttpClient = defaultClient(),
) {
    suspend fun checkHealth(baseUrl: String): ApiResult<HealthInfo> {
        return getJson("$baseUrl/api/health", token = null) { ProtocolParsers.parseHealth(it) }
    }

    suspend fun pairWithPin(baseUrl: String, pin: String): ApiResult<String> {
        val body = JSONObject().put("pin", pin.trim())
        return postJson("$baseUrl/api/pair", token = null, payload = body, treat401AsAuthRevoked = false) { json ->
            json.optString("token", "")
        }.let { result ->
            when (result) {
                is ApiResult.Success -> {
                    if (result.data.isBlank()) {
                        ApiResult.Error("配对响应缺少访问凭证")
                    } else {
                        result
                    }
                }
                else -> result
            }
        }
    }

    suspend fun getStatus(baseUrl: String, token: String): ApiResult<BridgeStatus> {
        return getJson("$baseUrl/api/status", token = token) { ProtocolParsers.parseBridgeStatus(it) }
    }

    suspend fun listConversations(
        baseUrl: String,
        token: String,
        projectId: String = "",
        limit: Int = 80,
    ): ApiResult<DirectoryResponse> {
        val query = buildString {
            append("?limit=").append(limit)
            if (projectId.isNotBlank()) {
                append("&projectId=").append(URLEncoder.encode(projectId, StandardCharsets.UTF_8.name()))
            }
        }
        return getJson("$baseUrl/api/conversations$query", token = token) {
            ProtocolParsers.parseDirectory(it)
        }
    }

    suspend fun getMessages(
        baseUrl: String,
        token: String,
        conversationId: String,
        limit: Int = 80,
    ): ApiResult<TranscriptResponse> {
        val encodedId = URLEncoder.encode(conversationId, StandardCharsets.UTF_8.name())
        return getJson("$baseUrl/api/conversations/$encodedId/messages?limit=$limit", token = token) {
            ProtocolParsers.parseTranscriptResponse(it)
        }
    }

    suspend fun uploadImage(
        baseUrl: String,
        token: String,
        bytes: ByteArray,
        mimeType: String,
        filename: String,
    ): ApiResult<MediaAttachment> = withContext(Dispatchers.IO) {
        val safeMime = mimeType.ifBlank { "image/jpeg" }
        val encodedName = URLEncoder.encode(filename.ifBlank { "photo.jpg" }, StandardCharsets.UTF_8.name())
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/api/media/upload")
            .post(bytes.toRequestBody(safeMime.toMediaType()))
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .header("X-File-Name", encodedName)
            .build()

        executeJson(request, treat401AsAuthRevoked = true) { json ->
            ProtocolParsers.parseMediaAttachment(json.optJSONObject("media"))
                ?: throw IllegalStateException("服务器未返回有效的图片元数据")
        }
    }

    suspend fun downloadImageBytes(
        fullUrl: String,
        token: String,
    ): ApiResult<Pair<ByteArray, String>> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(fullUrl)
            .get()
            .header("Authorization", "Bearer $token")
            .build()
        try {
            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 401) {
                    return@withContext ApiResult.Unauthorized("配对凭证已失效，请重新连接")
                }
                if (!response.isSuccessful) {
                    return@withContext ApiResult.Error("下载图片失败 (${response.code})", response.code)
                }
                val bytes = response.body?.bytes() ?: return@withContext ApiResult.Error("图片内容为空")
                val mime = response.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                    .ifBlank { "image/jpeg" }
                ApiResult.Success(bytes to mime)
            }
        } catch (e: IOException) {
            ApiResult.Error("下载图片失败：${e.localizedMessage ?: "请检查局域网连接"}")
        }
    }

    suspend fun sendMessage(
        baseUrl: String,
        token: String,
        text: String,
        target: TargetMode,
        conversationId: String,
        projectId: String = "",
        mediaIds: List<String> = emptyList(),
        clientName: String,
        inputSource: String = "android_app_ime",
    ): ApiResult<DeliveryItem?> {
        val payload = JSONObject()
            .put("text", text)
            .put("target", target.wireValue)
            .put("conversationId", conversationId)
            .put("projectId", projectId)
            .put("mediaIds", JSONArray(mediaIds))
            .put("clientName", clientName)
            .put("inputSource", inputSource)
        return postJson("$baseUrl/api/messages/send", token = token, payload = payload) { json ->
            ProtocolParsers.parseDeliveryItem(json.optJSONObject("item"))
        }
    }

    suspend fun getUsageOverview(
        baseUrl: String,
        token: String,
        range: String = "7d",
        sessionId: String = "",
        force: Boolean = false,
    ): ApiResult<UsageOverviewResponse> {
        val query = buildString {
            append("?range=").append(URLEncoder.encode(range, StandardCharsets.UTF_8.name()))
            if (sessionId.isNotBlank()) {
                append("&sessionId=").append(URLEncoder.encode(sessionId, StandardCharsets.UTF_8.name()))
            }
            if (force) {
                append("&force=1")
            }
        }
        return getJson("$baseUrl/api/usage/overview$query", token = token) {
            ProtocolParsers.parseUsageOverview(it)
        }
    }

    suspend fun getUsageQuota(
        baseUrl: String,
        token: String,
        force: Boolean = false,
    ): ApiResult<UsageLiveSnapshot> {
        val q = if (force) "?force=1" else ""
        return getJson("$baseUrl/api/usage/quota$q", token = token) { json ->
            ProtocolParsers.parseUsageLiveSnapshot(json) ?: UsageLiveSnapshot()
        }
    }

    suspend fun getVoiceConfig(
        baseUrl: String,
        token: String,
    ): ApiResult<VoiceConfig> {
        return getJson("$baseUrl/api/voice/config", token = token) { json ->
            ProtocolParsers.parseVoiceConfig(json.optJSONObject("config")) ?: VoiceConfig()
        }
    }

    suspend fun updateVoiceConfig(
        baseUrl: String,
        token: String,
        payload: JSONObject,
    ): ApiResult<VoiceConfig> {
        return putJson("$baseUrl/api/voice/config", token = token, payload = payload) { json ->
            ProtocolParsers.parseVoiceConfig(json.optJSONObject("config")) ?: VoiceConfig()
        }
    }

    suspend fun testVoiceConfig(
        baseUrl: String,
        token: String,
    ): ApiResult<VoiceConfigTestResult> {
        return postJson("$baseUrl/api/voice/config/test", token = token, payload = JSONObject()) { json ->
            ProtocolParsers.parseVoiceConfigTestResult(json)
        }
    }

    private suspend fun <T> getJson(
        url: String,
        token: String?,
        parser: (JSONObject) -> T,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        executeJson(builder.build(), treat401AsAuthRevoked = !token.isNullOrBlank(), parser = parser)
    }

    private suspend fun <T> postJson(
        url: String,
        token: String?,
        payload: JSONObject,
        treat401AsAuthRevoked: Boolean = !token.isNullOrBlank(),
        parser: (JSONObject) -> T,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        val builder = Request.Builder()
            .url(url)
            .post(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json; charset=utf-8")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        executeJson(builder.build(), treat401AsAuthRevoked = treat401AsAuthRevoked, parser = parser)
    }

    private suspend fun <T> putJson(
        url: String,
        token: String?,
        payload: JSONObject,
        treat401AsAuthRevoked: Boolean = !token.isNullOrBlank(),
        parser: (JSONObject) -> T,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
        val builder = Request.Builder()
            .url(url)
            .put(body)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json; charset=utf-8")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        executeJson(builder.build(), treat401AsAuthRevoked = treat401AsAuthRevoked, parser = parser)
    }

    private fun <T> executeJson(
        request: Request,
        treat401AsAuthRevoked: Boolean,
        parser: (JSONObject) -> T,
    ): ApiResult<T> {
        return try {
            okHttpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching {
                    if (raw.isBlank()) JSONObject() else JSONObject(raw)
                }.getOrElse { JSONObject() }

                if (response.code == 401) {
                    val serverErr = json.optString("error", "配对凭证已失效，请重新扫码或输入配对码")
                    return if (treat401AsAuthRevoked) {
                        ApiResult.Unauthorized(serverErr)
                    } else {
                        ApiResult.Error(serverErr, 401)
                    }
                }

                if (!response.isSuccessful || json.optBoolean("ok", true).not()) {
                    val err = json.optString("error", "请求失败 (${response.code})")
                    return ApiResult.Error(err, response.code)
                }

                ApiResult.Success(parser(json))
            }
        } catch (e: SocketTimeoutException) {
            ApiResult.Error("连接超时，请确认手机与电脑在同一局域网")
        } catch (e: ConnectException) {
            ApiResult.Error("无法连接到电脑端服务，请确认地址正确且电脑端已启动 AgyPocket")
        } catch (e: UnknownHostException) {
            ApiResult.Error("无法解析服务器地址，请检查局域网 IP")
        } catch (e: IOException) {
            ApiResult.Error("网络通信失败：${e.localizedMessage ?: "请检查局域网连接"}")
        } catch (e: Exception) {
            ApiResult.Error("解析响应失败：${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
    }
}
