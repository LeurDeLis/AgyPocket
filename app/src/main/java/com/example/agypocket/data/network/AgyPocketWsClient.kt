package com.example.agypocket.data.network

import com.example.agypocket.data.model.BridgeStatus
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.ProtocolParsers
import com.example.agypocket.data.model.TranscriptMessage
import com.example.agypocket.data.model.UsageLiveSnapshot
import com.example.agypocket.data.model.VoiceCapabilities
import com.example.agypocket.data.model.VoiceConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

sealed class WsEvent {
    data class AuthOk(
        val clientId: String,
        val status: BridgeStatus,
        val voiceCapabilities: VoiceCapabilities?,
        val voiceConfig: VoiceConfig?,
        val usageSnapshot: UsageLiveSnapshot?,
    ) : WsEvent()

    data class AuthRevoked(val reason: String) : WsEvent()
    data class BridgeStatusUpdated(val status: BridgeStatus) : WsEvent()
    data class UsageSnapshotUpdated(val snapshot: UsageLiveSnapshot) : WsEvent()
    data class VoiceConfigUpdated(val config: VoiceConfig) : WsEvent()
    data class TranscriptAppended(
        val conversationId: String,
        val items: List<TranscriptMessage>,
    ) : WsEvent()

    data class TranscriptReplaced(
        val conversationId: String,
        val messages: List<TranscriptMessage>,
        val runState: String = "RUN_STATE_IDLE",
    ) : WsEvent()

    data class DeliveryUpdated(val item: DeliveryItem) : WsEvent()
    data class TaskCompleted(
        val conversationId: String,
        val title: String,
        val projectName: String,
        val preview: String,
        val terminationReason: String,
        val completedAt: String,
    ) : WsEvent()
    data object ConversationsUpdated : WsEvent()
    data class VoiceFrame(
        val type: String,
        val raw: JSONObject,
        val dispatchItem: DeliveryItem?,
    ) : WsEvent()
}

class AgyPocketWsClient(
    private val okHttpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val clientName: String,
) {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _events = MutableSharedFlow<WsEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<WsEvent> = _events.asSharedFlow()

    private var webSocket: WebSocket? = null
    private var activeBaseUrl: String = ""
    private var activeToken: String = ""
    private var subscribedConversationId: String = ""
    private var shouldReconnect: Boolean = false
    private var autoReconnectEnabled: Boolean = true
    private var reconnectJob: Job? = null
    private var generation: Long = 0L

    @Synchronized
    fun setAutoReconnectEnabled(enabled: Boolean) {
        autoReconnectEnabled = enabled
        if (!enabled) {
            reconnectJob?.cancel()
        }
    }

    fun requestUsageRefresh(): Boolean {
        if (!_isConnected.value) return false
        return sendFrame(JSONObject().put("type", "usage.refresh"))
    }

    @Synchronized
    fun connect(baseUrl: String, token: String) {
        activeBaseUrl = baseUrl
        activeToken = token
        shouldReconnect = true
        reconnectJob?.cancel()
        openSocketLocked()
    }

    @Synchronized
    fun disconnect() {
        shouldReconnect = false
        reconnectJob?.cancel()
        generation += 1
        val current = webSocket
        webSocket = null
        _isConnected.value = false
        runCatching { current?.close(1000, "Client disconnected") }
    }

    @Synchronized
    fun subscribe(conversationId: String) {
        subscribedConversationId = conversationId
        if (_isConnected.value && conversationId.isNotBlank()) {
            sendFrame(
                JSONObject()
                    .put("type", "subscribe")
                    .put("conversationId", conversationId),
            )
        }
    }

    @Synchronized
    fun unsubscribe() {
        val prev = subscribedConversationId
        subscribedConversationId = ""
        if (_isConnected.value && prev.isNotBlank()) {
            sendFrame(
                JSONObject()
                    .put("type", "unsubscribe")
                    .put("conversationId", prev),
            )
        }
    }

    fun sendFrame(frame: JSONObject): Boolean {
        val ws = webSocket ?: return false
        return runCatching { ws.send(frame.toString()) }.getOrDefault(false)
    }

    private fun openSocketLocked() {
        generation += 1
        val currentGen = generation
        val old = webSocket
        webSocket = null
        runCatching { old?.close(1000, "Reconnecting") }

        val wsUrl = PairingUrlParser.toWebSocketUrl(activeBaseUrl)
        val request = Request.Builder().url(wsUrl).build()

        webSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (currentGen != generation) {
                        webSocket.close(1000, "Stale socket")
                        return
                    }
                    val authFrame = JSONObject()
                        .put("type", "auth")
                        .put("token", activeToken)
                        .put("clientName", clientName)
                        .put("deviceType", "android")
                    webSocket.send(authFrame.toString())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (currentGen != generation) return
                    val msg = runCatching { JSONObject(text) }.getOrNull() ?: return
                    val type = msg.optString("type", "")
                    if (type.isEmpty()) return

                    if (type == "voice.config.updated") {
                        ProtocolParsers.parseVoiceConfig(msg.optJSONObject("config"))?.let { cfg ->
                            _events.tryEmit(WsEvent.VoiceConfigUpdated(cfg))
                        }
                        return
                    }

                    if (type.startsWith("voice.")) {
                        val dispatchItem = msg.optJSONObject("dispatch")
                            ?.optJSONObject("item")
                            ?.let { ProtocolParsers.parseDeliveryItem(it) }
                        _events.tryEmit(WsEvent.VoiceFrame(type = type, raw = msg, dispatchItem = dispatchItem))
                        return
                    }

                    when (type) {
                        "auth.ok" -> {
                            _isConnected.value = true
                            val status = ProtocolParsers.parseBridgeStatus(msg.optJSONObject("status") ?: JSONObject())
                            val voiceCaps = ProtocolParsers.parseVoiceCapabilities(msg.optJSONObject("voiceCapabilities"))
                            val voiceCfg = ProtocolParsers.parseVoiceConfig(msg.optJSONObject("voiceConfig"))
                            val usageSnap = ProtocolParsers.parseUsageLiveSnapshot(msg.optJSONObject("usageSnapshot"))
                            _events.tryEmit(
                                WsEvent.AuthOk(
                                    clientId = msg.optString("clientId", ""),
                                    status = status,
                                    voiceCapabilities = voiceCaps,
                                    voiceConfig = voiceCfg,
                                    usageSnapshot = usageSnap,
                                ),
                            )
                            val sub = subscribedConversationId
                            if (sub.isNotBlank()) {
                                webSocket.send(
                                    JSONObject()
                                        .put("type", "subscribe")
                                        .put("conversationId", sub)
                                        .toString(),
                                )
                            }
                        }

                        "auth.error", "auth.revoked" -> {
                            shouldReconnect = false
                            _isConnected.value = false
                            val reason = msg.optString("error", msg.optString("reason", "电脑端已重置配对密钥，请重新连接"))
                            _events.tryEmit(WsEvent.AuthRevoked(reason))
                        }

                        "bridge.status" -> {
                            val statusObj = msg.optJSONObject("status") ?: return
                            _events.tryEmit(WsEvent.BridgeStatusUpdated(ProtocolParsers.parseBridgeStatus(statusObj)))
                        }

                        "transcript.append" -> {
                            val convId = msg.optString("conversationId", "")
                            val items = ProtocolParsers.parseTranscriptList(msg.optJSONArray("items"))
                            if (convId.isNotBlank() && items.isNotEmpty()) {
                                _events.tryEmit(WsEvent.TranscriptAppended(convId, items))
                            }
                        }

                        "transcript.replace" -> {
                            val convId = msg.optString("conversationId", "")
                            val messages = ProtocolParsers.parseTranscriptList(msg.optJSONArray("messages"))
                            val runState = msg.optString("runState", "RUN_STATE_IDLE")
                            if (convId.isNotBlank()) {
                                _events.tryEmit(WsEvent.TranscriptReplaced(convId, messages, runState))
                            }
                        }

                        "message.queued", "message.delivery" -> {
                            val item = ProtocolParsers.parseDeliveryItem(msg.optJSONObject("item")) ?: return
                            _events.tryEmit(WsEvent.DeliveryUpdated(item))
                        }

                        "task.completed" -> {
                            _events.tryEmit(
                                WsEvent.TaskCompleted(
                                    conversationId = msg.optString("conversationId", ""),
                                    title = msg.optString("title", "电脑端任务"),
                                    projectName = msg.optString("projectName", ""),
                                    preview = msg.optString("preview", "任务已完成，点击查看最新回复"),
                                    terminationReason = msg.optString("terminationReason", "NO_TOOL_CALL"),
                                    completedAt = msg.optString("completedAt", ""),
                                ),
                            )
                        }

                        "conversations.updated", "conversation.status" -> {
                            _events.tryEmit(WsEvent.ConversationsUpdated)
                        }

                        "usage.snapshot" -> {
                            ProtocolParsers.parseUsageLiveSnapshot(msg.optJSONObject("snapshot"))?.let { snap ->
                                _events.tryEmit(WsEvent.UsageSnapshotUpdated(snap))
                            }
                        }
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    handleDisconnect(currentGen, code)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    handleDisconnect(currentGen, 0)
                }
            },
        )
    }

    @Synchronized
    private fun handleDisconnect(socketGen: Long, closeCode: Int) {
        if (socketGen != generation) return
        _isConnected.value = false
        webSocket = null
        if (closeCode == 4001 || closeCode == 4003) {
            shouldReconnect = false
            return
        }
        if (shouldReconnect && autoReconnectEnabled && activeBaseUrl.isNotBlank() && activeToken.isNotBlank()) {
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(2500)
                synchronized(this@AgyPocketWsClient) {
                    if (shouldReconnect && socketGen == generation) {
                        openSocketLocked()
                    }
                }
            }
        }
    }
}
