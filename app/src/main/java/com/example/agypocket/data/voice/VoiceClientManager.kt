package com.example.agypocket.data.voice

import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.VoiceCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Base64

/**
 * Reserved interface for future full-duplex Android AudioRecord PCM16 16kHz capture
 * (e.g. Gemini Live / local ASR+TTS computer-control voice loops).
 */
interface NativePcmAudioSource {
    val sampleRateHz: Int get() = 16_000
    val channels: Int get() = 1
    val encoding: String get() = "pcm16"
    fun isCaptureReady(): Boolean
}

data class VoiceClientUiState(
    val capabilities: VoiceCapabilities? = null,
    val activeSessionId: String? = null,
    val activeAdapterId: String = "ime-dictation",
    val sessionState: String = "idle",
    val logs: List<String> = listOf("[VoiceClient] 就绪（Android 原生通道）"),
)

/**
 * Kotlin client for the `agypocket.voice.v1` protocol (mirrors `src/web/voice-client.js`).
 */
class VoiceClientManager(
    private val sendWsFrame: (JSONObject) -> Boolean,
) {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _state = MutableStateFlow(VoiceClientUiState())
    val state: StateFlow<VoiceClientUiState> = _state.asStateFlow()

    fun setServerCapabilities(capabilities: VoiceCapabilities?) {
        _state.value = _state.value.copy(capabilities = capabilities)
    }

    fun appendLog(line: String) {
        val ts = LocalTime.now().format(timeFormatter)
        val next = (_state.value.logs + "[$ts] $line").takeLast(80)
        _state.value = _state.value.copy(logs = next)
    }

    fun startSession(
        adapterId: String = "ime-dictation",
        mode: String? = null,
        conversationId: String = "",
    ): Boolean {
        val resolvedMode = mode ?: if (adapterId == "ime-dictation") "ime_dictation" else "duplex_realtime"
        val frame = JSONObject()
            .put("type", "voice.session.start")
            .put("adapterId", adapterId)
            .put("mode", resolvedMode)
            .put("conversationId", conversationId)

        if (adapterId != "ime-dictation") {
            frame.put(
                "audioFormat",
                JSONObject()
                    .put("encoding", "pcm16")
                    .put("sampleRate", 16000)
                    .put("channels", 1),
            )
        } else {
            frame.put("audioFormat", JSONObject.NULL)
        }

        _state.value = _state.value.copy(
            activeAdapterId = adapterId,
            sessionState = "listening",
        )
        return dispatchFrame(frame)
    }

    fun sendVoiceTextUtterance(
        text: String,
        target: TargetMode = TargetMode.CURRENT,
        conversationId: String = "",
        inputSource: String = "android_ime_voice",
    ): Boolean {
        val frame = JSONObject()
            .put("type", "voice.transcript.final")
            .put("sessionId", _state.value.activeSessionId.orEmpty())
            .put("text", text)
            .put("target", target.wireValue)
            .put("conversationId", conversationId)
            .put("inputSource", inputSource)

        _state.value = _state.value.copy(sessionState = "thinking")
        val ok = dispatchFrame(frame)
        if (ok) {
            appendLog("-> voice.transcript.final: ${text.take(80)}")
        }
        return ok
    }

    /**
     * Sends one synthetic silent PCM16 frame (320 bytes = 10ms @ 16kHz mono) to verify
     * the reserved full-duplex audio pipeline end-to-end against VoiceControlGateway.
     */
    fun sendProbeAudioFrame(seq: Int = 1): Boolean {
        val sid = _state.value.activeSessionId ?: return false
        val silentBytes = ByteArray(320)
        val encoded = Base64.getEncoder().encodeToString(silentBytes)
        val frame = JSONObject()
            .put("type", "voice.audio.chunk")
            .put("sessionId", sid)
            .put("seq", seq)
            .put("encoding", "pcm16")
            .put("sampleRate", 16000)
            .put("data", encoded)
            .put("isSpeech", false)
        val ok = dispatchFrame(frame)
        if (ok) {
            appendLog("-> voice.audio.chunk (320B PCM16)")
        }
        return ok
    }

    fun sendBargeIn(): Boolean {
        val sid = _state.value.activeSessionId ?: return false
        val frame = JSONObject()
            .put("type", "voice.barge_in")
            .put("sessionId", sid)
        _state.value = _state.value.copy(sessionState = "interrupted")
        val ok = dispatchFrame(frame)
        if (ok) {
            appendLog("-> voice.barge_in")
        }
        return ok
    }

    fun stopSession(): Boolean {
        val sid = _state.value.activeSessionId
        if (sid.isNullOrBlank()) {
            _state.value = _state.value.copy(sessionState = "idle")
            return false
        }
        _state.value = _state.value.copy(activeSessionId = null, sessionState = "idle")
        val frame = JSONObject()
            .put("type", "voice.session.stop")
            .put("sessionId", sid)
        val ok = dispatchFrame(frame)
        if (ok) {
            appendLog("-> voice.session.stop")
        }
        return ok
    }

    fun handleServerEvent(type: String, raw: JSONObject) {
        val cur = _state.value
        val updated = when (type) {
            "voice.session.started" -> {
                val session = raw.optJSONObject("session")
                if (raw.optBoolean("ok", false) && session != null) {
                    cur.copy(
                        activeSessionId = session.optString("id", "").ifBlank { null },
                        activeAdapterId = session.optString("adapterId", cur.activeAdapterId),
                        sessionState = session.optString("state", "listening"),
                    )
                } else cur
            }

            "voice.session.stopped" -> cur.copy(activeSessionId = null, sessionState = "idle")
            "voice.state" -> cur.copy(sessionState = raw.optString("state", cur.sessionState))
            else -> cur
        }
        _state.value = updated
        appendLog("<- $type ${raw.toString().take(240)}")
    }

    private fun dispatchFrame(frame: JSONObject): Boolean {
        val sent = sendWsFrame(frame)
        if (!sent) {
            appendLog("WebSocket 未连接，无法发送 ${frame.optString("type")}")
        }
        return sent
    }
}
