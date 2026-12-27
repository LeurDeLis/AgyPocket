package com.example.agypocket.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class TargetMode(val wireValue: String) {
    CONTINUE("continue"),
    CURRENT("current"),
    NEW("new"),
}

enum class MainTab {
    MESSAGES,
    MONITOR,
    SETTINGS,
}

enum class ThemeMode(val wireValue: String, val label: String) {
    LIGHT("light", "浅色"),
    DARK("dark", "深色"),
    SYSTEM("system", "跟随系统");

    companion object {
        fun fromWire(value: String?): ThemeMode =
            entries.find { it.wireValue.equals(value, ignoreCase = true) } ?: LIGHT
    }
}

enum class ChatFontSize(val wireValue: String, val label: String, val bodySp: Float, val lineHeightSp: Float) {
    SMALL("sm", "小", 13.5f, 20f),
    MEDIUM("md", "标准", 15f, 22.5f),
    LARGE("lg", "大", 17f, 25.5f);

    companion object {
        fun fromWire(value: String?): ChatFontSize =
            entries.find { it.wireValue.equals(value, ignoreCase = true) } ?: MEDIUM
    }
}

enum class MonitorModule(val key: String, val label: String) {
    QUOTA("quota", "配额池"),
    CONTEXT("context", "实时上下文"),
    KPI("kpi", "指标汇总"),
    CHART("chart", "消耗走势"),
    RANK("rank", "消耗排行");

    companion object {
        val defaultVisible: Set<MonitorModule> = entries.toSet()
    }
}

enum class ChatNotchSide(val wireValue: String, val label: String) {
    LEFT("left", "左侧"),
    RIGHT("right", "右侧");

    companion object {
        fun fromWire(value: String?): ChatNotchSide =
            entries.find { it.wireValue.equals(value, ignoreCase = true) } ?: RIGHT
    }
}

enum class ChatNotchVertical(val wireValue: String, val label: String) {
    TOP("top", "顶部"),
    CENTER("center", "居中"),
    BOTTOM("bottom", "底部");

    companion object {
        fun fromWire(value: String?): ChatNotchVertical =
            entries.find { it.wireValue.equals(value, ignoreCase = true) } ?: CENTER
    }
}

data class ChatSessionTelemetry(
    val conversationId: String,
    val title: String = "",
    val model: String = "",
    val stepCount: Int = 0,
    val usedPct: Double? = null,
    val ttftSec: Double? = null,
    val avgTtftSec: Double? = null,
    val tps: Double? = null,
    val avgTps: Double? = null,
    val cacheHitPct: Double? = null,
    val contextTokens: Long? = null,
    val limitTokens: Long? = null,
    val totalTokens: Long = 0L,
    val costUsd: Double = 0.0,
    val savedCostUsd: Double = 0.0,
    val recentSteps: List<UsageRecentStep> = emptyList(),
)

data class VoiceConfig(
    val provider: String = "ime_dictation",
    val mode: String = "ime_dictation",
    val endpoint: String = "",
    val model: String = "",
    val hasApiKey: Boolean = false,
    val apiKeyMasked: String = "",
    val autoTts: Boolean = false,
    val bargeInEnabled: Boolean = true,
    val computerControlEnabled: Boolean = false,
    val callReady: Boolean = false,
    val sampleRate: Int = 16000,
    val storageLocation: String = "desktop_plugin",
    val updatedAt: String = "",
)

data class VoiceConfigTestResult(
    val ok: Boolean = false,
    val ready: Boolean = false,
    val provider: String = "",
    val summary: String = "",
    val checks: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

data class UsageQuotaPool(
    val poolKey: String,
    val poolName: String,
    val family: String,
    val remaining5hPct: Int?,
    val remainingWeeklyPct: Int?,
    val reset5hMs: Long?,
    val resetWeeklyMs: Long?,
    val cycle5hTokens: Long = 0L,
    val cycle5hCostUsd: Double = 0.0,
    val cycleWeeklyTokens: Long = 0L,
    val cycleWeeklyCostUsd: Double = 0.0,
)

data class UsageQuotas(
    val updatedAtMs: Long,
    val ageMs: Long,
    val isStale: Boolean,
    val pools: List<UsageQuotaPool>,
)

data class UsageHealthSummary(
    val tone: String = "ok",
    val statusText: String = "等待监控同步",
    val tightestPoolName: String = "配额池",
    val tightestPoolPct: Int? = null,
    val contextUsedPct: Double? = null,
    val latestTps: Double? = null,
    val latestTtftSec: Double? = null,
    val runningCount: Int = 0,
)

data class UsageActiveConversation(
    val cascadeId: String,
    val title: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val model: String = "",
    val isRunning: Boolean,
    val stepCount: Int,
    val usedPct: Double?,
    val contextTokens: Long? = null,
    val limitTokens: Long? = null,
    val latestTps: Double?,
    val avgTps: Double?,
    val latestTtftSec: Double?,
)

data class UsageLiveSnapshot(
    val installed: Boolean = false,
    val updatedAtMs: Long = 0L,
    val runningCount: Int = 0,
    val runningSubCount: Int = 0,
    val hasWaiting: Boolean = false,
    val quotas: UsageQuotas? = null,
    val activeConversation: UsageActiveConversation? = null,
    val activeSessions: List<UsageActiveConversation> = emptyList(),
    val health: UsageHealthSummary = UsageHealthSummary(),
)

data class UsageWindowBucket(
    val calls: Int = 0,
    val sessions: Int = 0,
    val inputTokens: Long = 0L,
    val cacheReadTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val thinkingTokens: Long = 0L,
    val responseTokens: Long = 0L,
    val totalTokens: Long = 0L,
    val cacheHitPct: Double? = null,
    val costUsd: Double = 0.0,
    val savedCostUsd: Double = 0.0,
)

data class UsageContextSegment(
    val key: String,
    val label: String,
    val tokens: Long,
    val pct: Double,
)

data class UsageRecentStep(
    val index: Int,
    val model: String,
    val inputTokens: Long = 0L,
    val cacheReadTokens: Long = 0L,
    val outputTokens: Long = 0L,
    val thinkingTokens: Long = 0L,
    val tps: Double?,
    val ttftSec: Double?,
    val cacheHitPct: Double?,
    val costUsd: Double?,
    val isSubagent: Boolean = false,
    val isCompaction: Boolean = false,
    val createdAtMs: Long = 0L,
    val anomalyKind: String? = null,
) {
    val contextTokens: Long
        get() = inputTokens + cacheReadTokens

    val responseTokens: Long
        get() = (outputTokens - thinkingTokens).coerceAtLeast(0L)
}

data class UsageSessionStats(
    val cascadeId: String,
    val title: String,
    val projectId: String = "",
    val projectName: String = "",
    val workspaceName: String,
    val model: String,
    val isRunning: Boolean = false,
    val stepCount: Int,
    val subagentCount: Int,
    val totalTokens: Long,
    val cacheHitPct: Double?,
    val latestTps: Double?,
    val avgTps: Double?,
    val latestTtftSec: Double?,
    val avgTtftSec: Double?,
    val costUsd: Double,
    val savedCostUsd: Double,
    val usedPct: Double?,
    val contextTokens: Long?,
    val limitTokens: Long?,
    val recentSteps: List<UsageRecentStep>,
    val contextComposition: List<UsageContextSegment> = emptyList(),
)

data class UsageDailyPoint(
    val date: String,
    val calls: Int,
    val totalTokens: Long,
    val costUsd: Double,
    val level: Int = 0,
)

data class UsageModelRank(
    val label: String,
    val shortName: String,
    val calls: Int,
    val totalTokens: Long,
    val costUsd: Double,
    val tokenSharePct: Double,
    val cacheHitPct: Double?,
    val avgTps: Double?,
)

data class UsageWorkspaceRank(
    val workspaceName: String,
    val workspacePath: String,
    val calls: Int,
    val sessions: Int,
    val totalTokens: Long,
    val costUsd: Double,
)

data class UsageOverviewResponse(
    val installed: Boolean = false,
    val source: String = "fallback",
    val reason: String = "",
    val range: String = "7d",
    val hasData: Boolean = false,
    val updatedAtMs: Long = 0L,
    val runningCount: Int = 0,
    val runningSubCount: Int = 0,
    val health: UsageHealthSummary = UsageHealthSummary(),
    val quotas: UsageQuotas? = null,
    val session: UsageSessionStats? = null,
    val activeSessions: List<UsageSessionStats> = emptyList(),
    val contextComposition: List<UsageContextSegment> = emptyList(),
    val windows: Map<String, UsageWindowBucket> = emptyMap(),
    val daily14: List<UsageDailyPoint> = emptyList(),
    val heatmapDays: List<UsageDailyPoint> = emptyList(),
    val models: List<UsageModelRank> = emptyList(),
    val workspaces: List<UsageWorkspaceRank> = emptyList(),
)

data class HealthInfo(
    val ok: Boolean,
    val name: String,
    val version: String,
    val requiresAuth: Boolean,
)

data class MediaAttachment(
    val id: String,
    val url: String,
    val filename: String,
    val mimeType: String,
    val size: Long = 0L,
    val source: String = "local_image",
    val label: String = "",
) {
    fun fullUrl(baseUrl: String): String {
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            return url
        }
        return "${baseUrl.trimEnd('/')}/${url.trimStart('/')}"
    }

    val sourceBadge: String
        get() = when (source) {
            "mobile_upload" -> "手机上传"
            "user_upload" -> "电脑端上传"
            "assistant_markdown" -> "AI 回复"
            "tool_read" -> "AI 查看"
            "generated" -> "AI 生成"
            else -> label.ifBlank { "图片" }
        }
}

data class VoiceAdapterInfo(
    val id: String,
    val displayName: String,
    val status: String,
    val description: String,
    val supportedModes: List<String>,
    val supportsDuplexAudio: Boolean,
    val supportsStt: Boolean,
    val supportsTts: Boolean,
    val supportsBargeIn: Boolean,
    val supportsComputerControlIntent: Boolean,
)

data class VoiceCapabilities(
    val protocolVersion: String,
    val defaultAdapterId: String,
    val activeSessions: Int,
    val providers: List<VoiceAdapterInfo>,
)

data class BridgeStatus(
    val version: String = "0.1.0",
    val port: Int = 18765,
    val preferredIp: String = "",
    val baseUrl: String = "",
    val panelConnected: Boolean = false,
    val panelCanSendMessage: Boolean = false,
    val allowMobileSend: Boolean = true,
    val autoInjectOnPanel: Boolean = true,
    val waitUntilDesktopIdle: Boolean = true,
    val desktopBusy: Boolean = false,
    val hasConversationService: Boolean = false,
    val activeConversationId: String = "",
    val pendingCount: Int = 0,
    val queuedCount: Int = 0,
    val usageMonitorInstalled: Boolean = false,
    val voiceCapabilities: VoiceCapabilities? = null,
    val voiceConfig: VoiceConfig? = null,
)

data class ProjectItem(
    val id: String,
    val name: String,
    val workspacePaths: List<String>,
    val count: Int,
    val lastUpdateTime: String,
)

data class ConversationItem(
    val id: String,
    val title: String,
    val summary: String,
    val projectId: String,
    val projectName: String,
    val workspacePaths: List<String>,
    val runState: String,
    val createTime: String,
    val updateTime: String,
    val pinned: Boolean,
    val starred: Boolean,
    val hasTranscript: Boolean,
    val isActive: Boolean,
)

data class DirectoryResponse(
    val conversations: List<ConversationItem>,
    val projects: List<ProjectItem>,
    val activeConversationId: String,
    val hasConversationService: Boolean,
)

data class ToolCallItem(
    val name: String,
    val summary: String,
)

data class TranscriptMessage(
    val id: String,
    val stepIndex: Int?,
    val role: String,
    val kind: String,
    val text: String,
    val thinking: String,
    val toolCalls: List<ToolCallItem>,
    val attachments: List<MediaAttachment> = emptyList(),
    val model: String,
    val createdAt: String,
    val status: String,
)

data class TranscriptResponse(
    val conversationId: String,
    val exists: Boolean,
    val runState: String,
    val projectName: String,
    val workspacePaths: List<String>,
    val messages: List<TranscriptMessage>,
    val totalParsed: Int,
    val hasMore: Boolean,
)

data class DeliveryItem(
    val id: String,
    val text: String,
    val displayText: String = "",
    val target: String,
    val continuationMode: String = "direct",
    val continuedFromId: String = "",
    val conversationId: String,
    val status: String,
    val waitReason: String = "",
    val queuePosition: Int = 0,
    val error: String,
    val createdAt: String,
    val deliveredAt: String,
    val createdConversationId: String,
    val attachments: List<MediaAttachment> = emptyList(),
)

object ProtocolParsers {
    private fun JSONObject.optStringList(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i, "")
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    fun parseHealth(json: JSONObject): HealthInfo = HealthInfo(
        ok = json.optBoolean("ok", false),
        name = json.optString("name", "AgyPocket"),
        version = json.optString("version", "0.1.0"),
        requiresAuth = json.optBoolean("requiresAuth", true),
    )

    fun parseMediaAttachment(json: JSONObject?): MediaAttachment? {
        if (json == null) return null
        val id = json.optString("id", "")
        val url = json.optString("url", "")
        if (id.isEmpty() || url.isEmpty()) return null
        return MediaAttachment(
            id = id,
            url = url,
            filename = json.optString("filename", "$id.jpg"),
            mimeType = json.optString("mimeType", "image/jpeg"),
            size = json.optLong("size", 0L),
            source = json.optString("source", "local_image"),
            label = json.optString("label", ""),
        )
    }

    fun parseAttachmentList(arr: JSONArray?): List<MediaAttachment> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                parseMediaAttachment(arr.optJSONObject(i))?.let { add(it) }
            }
        }
    }

    fun parseVoiceCapabilities(json: JSONObject?): VoiceCapabilities? {
        if (json == null) return null
        val providersArr = json.optJSONArray("providers")
        val providers = buildList {
            if (providersArr != null) {
                for (i in 0 until providersArr.length()) {
                    val p = providersArr.optJSONObject(i) ?: continue
                    add(
                        VoiceAdapterInfo(
                            id = p.optString("id", ""),
                            displayName = p.optString("displayName", p.optString("id", "")),
                            status = p.optString("status", "reserved"),
                            description = p.optString("description", ""),
                            supportedModes = p.optStringList("supportedModes"),
                            supportsDuplexAudio = p.optBoolean("supportsDuplexAudio", false),
                            supportsStt = p.optBoolean("supportsStt", false),
                            supportsTts = p.optBoolean("supportsTts", false),
                            supportsBargeIn = p.optBoolean("supportsBargeIn", false),
                            supportsComputerControlIntent = p.optBoolean("supportsComputerControlIntent", false),
                        ),
                    )
                }
            }
        }
        return VoiceCapabilities(
            protocolVersion = json.optString("protocolVersion", "agypocket.voice.v1"),
            defaultAdapterId = json.optString("defaultAdapterId", "ime-dictation"),
            activeSessions = json.optInt("activeSessions", 0),
            providers = providers,
        )
    }

    fun parseBridgeStatus(json: JSONObject): BridgeStatus = BridgeStatus(
        version = json.optString("version", "0.1.0"),
        port = json.optInt("port", 18765),
        preferredIp = json.optString("preferredIp", ""),
        baseUrl = json.optString("baseUrl", ""),
        panelConnected = json.optBoolean("panelConnected", false),
        panelCanSendMessage = json.optBoolean("panelCanSendMessage", false),
        allowMobileSend = json.optBoolean("allowMobileSend", true),
        autoInjectOnPanel = json.optBoolean("autoInjectOnPanel", true),
        waitUntilDesktopIdle = json.optBoolean("waitUntilDesktopIdle", true),
        desktopBusy = json.optBoolean("desktopBusy", false),
        hasConversationService = json.optBoolean("hasConversationService", false),
        activeConversationId = json.optString("activeConversationId", ""),
        pendingCount = json.optInt("pendingCount", 0),
        queuedCount = json.optInt("queuedCount", 0),
        usageMonitorInstalled = json.optBoolean("usageMonitorInstalled", false),
        voiceCapabilities = parseVoiceCapabilities(json.optJSONObject("voiceCapabilities")),
        voiceConfig = parseVoiceConfig(json.optJSONObject("voiceConfig")),
    )

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val d = optDouble(key, Double.NaN)
        return if (d.isNaN()) null else d
    }

    fun parseVoiceConfig(json: JSONObject?): VoiceConfig? {
        if (json == null) return null
        val provider = json.optString("provider", "ime_dictation")
        val endpoint = json.optString("endpoint", "")
        val hasApiKey = json.optBoolean("hasApiKey", false)
        val computerControlEnabled = json.optBoolean("computerControlEnabled", false)
        val computedCallReady = computerControlEnabled || (
            provider != "ime_dictation" &&
                endpoint.isNotBlank() &&
                (hasApiKey || provider == "custom")
            )
        return VoiceConfig(
            provider = provider,
            mode = json.optString("mode", "ime_dictation"),
            endpoint = endpoint,
            model = json.optString("model", ""),
            hasApiKey = hasApiKey,
            apiKeyMasked = json.optString("apiKeyMasked", ""),
            autoTts = json.optBoolean("autoTts", false),
            bargeInEnabled = json.optBoolean("bargeInEnabled", true),
            computerControlEnabled = computerControlEnabled,
            callReady = json.optBoolean("callReady", computedCallReady),
            sampleRate = json.optInt("sampleRate", 16000),
            storageLocation = json.optString("storageLocation", "desktop_plugin"),
            updatedAt = json.optString("updatedAt", ""),
        )
    }

    fun parseVoiceConfigTestResult(json: JSONObject): VoiceConfigTestResult = VoiceConfigTestResult(
        ok = json.optBoolean("ok", false),
        ready = json.optBoolean("ready", false),
        provider = json.optString("provider", ""),
        summary = json.optString("summary", ""),
        checks = json.optStringList("checks"),
        warnings = json.optStringList("warnings"),
    )

    private fun parseUsageQuotas(json: JSONObject?): UsageQuotas? {
        if (json == null) return null
        val arr = json.optJSONArray("pools")
        val pools = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        UsageQuotaPool(
                            poolKey = o.optString("poolKey", "Pool"),
                            poolName = o.optString("poolName", o.optString("poolKey", "Pool")),
                            family = o.optString("family", o.optString("poolKey", "Pool")),
                            remaining5hPct = o.optNullableInt("remaining5hPct"),
                            remainingWeeklyPct = o.optNullableInt("remainingWeeklyPct"),
                            reset5hMs = o.optNullableLong("reset5hMs"),
                            resetWeeklyMs = o.optNullableLong("resetWeeklyMs"),
                            cycle5hTokens = o.optLong("cycle5hTokens", 0L),
                            cycle5hCostUsd = o.optDouble("cycle5hCostUsd", 0.0),
                            cycleWeeklyTokens = o.optLong("cycleWeeklyTokens", 0L),
                            cycleWeeklyCostUsd = o.optDouble("cycleWeeklyCostUsd", 0.0),
                        ),
                    )
                }
            }
        }
        return UsageQuotas(
            updatedAtMs = json.optLong("updatedAtMs", 0L),
            ageMs = json.optLong("ageMs", 0L),
            isStale = json.optBoolean("isStale", false),
            pools = pools,
        )
    }

    private fun parseUsageHealth(json: JSONObject?): UsageHealthSummary {
        if (json == null) return UsageHealthSummary()
        return UsageHealthSummary(
            tone = json.optString("tone", "ok"),
            statusText = json.optString("statusText", "状态健康"),
            tightestPoolName = json.optString("tightestPoolName", "配额池"),
            tightestPoolPct = json.optNullableInt("tightestPoolPct"),
            contextUsedPct = json.optNullableDouble("contextUsedPct"),
            latestTps = json.optNullableDouble("latestTps"),
            latestTtftSec = json.optNullableDouble("latestTtftSec"),
            runningCount = json.optInt("runningCount", 0),
        )
    }

    private fun parseUsageActiveConversation(it: JSONObject): UsageActiveConversation =
        UsageActiveConversation(
            cascadeId = it.optString("cascadeId", ""),
            title = it.optString("title", ""),
            projectId = it.optString("projectId", ""),
            projectName = it.optString("projectName", ""),
            model = it.optString("model", ""),
            isRunning = it.optBoolean("isRunning", false),
            stepCount = it.optInt("stepCount", 0),
            usedPct = it.optNullableDouble("usedPct"),
            contextTokens = it.optNullableLong("contextTokens"),
            limitTokens = it.optNullableLong("limitTokens"),
            latestTps = it.optNullableDouble("latestTps"),
            avgTps = it.optNullableDouble("avgTps"),
            latestTtftSec = it.optNullableDouble("latestTtftSec"),
        )

    fun parseUsageLiveSnapshot(json: JSONObject?): UsageLiveSnapshot? {
        if (json == null) return null
        val acObj = json.optJSONObject("activeConversation")
        val activeConv = acObj?.let { parseUsageActiveConversation(it) }
        val activeArr = json.optJSONArray("activeSessions")
        val activeSessions = buildList {
            if (activeArr != null) {
                for (i in 0 until activeArr.length()) {
                    val o = activeArr.optJSONObject(i) ?: continue
                    val item = parseUsageActiveConversation(o)
                    if (item.cascadeId.isNotBlank()) add(item)
                }
            }
        }
        return UsageLiveSnapshot(
            installed = json.optBoolean("installed", false),
            updatedAtMs = json.optLong("updatedAtMs", 0L),
            runningCount = json.optInt("runningCount", 0),
            runningSubCount = json.optInt("runningSubCount", 0),
            hasWaiting = json.optBoolean("hasWaiting", false),
            quotas = parseUsageQuotas(json.optJSONObject("quotas")),
            activeConversation = activeConv,
            activeSessions = activeSessions,
            health = parseUsageHealth(json.optJSONObject("health")),
        )
    }

    private fun parseWindowBucket(json: JSONObject?): UsageWindowBucket? {
        if (json == null) return null
        return UsageWindowBucket(
            calls = json.optInt("calls", 0),
            sessions = json.optInt("sessions", 0),
            inputTokens = json.optLong("inputTokens", 0L),
            cacheReadTokens = json.optLong("cacheReadTokens", 0L),
            outputTokens = json.optLong("outputTokens", 0L),
            thinkingTokens = json.optLong("thinkingTokens", 0L),
            responseTokens = json.optLong("responseTokens", 0L),
            totalTokens = json.optLong("totalTokens", 0L),
            cacheHitPct = json.optNullableDouble("cacheHitPct"),
            costUsd = json.optDouble("costUsd", 0.0),
            savedCostUsd = json.optDouble("savedCostUsd", 0.0),
        )
    }

    private fun parseDailyPoints(arr: JSONArray?): List<UsageDailyPoint> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    UsageDailyPoint(
                        date = o.optString("date", ""),
                        calls = o.optInt("calls", 0),
                        totalTokens = o.optLong("totalTokens", 0L),
                        costUsd = o.optDouble("costUsd", 0.0),
                        level = o.optInt("level", 0),
                    ),
                )
            }
        }
    }

    private fun parseContextSegments(compArr: JSONArray?): List<UsageContextSegment> = buildList {
        if (compArr != null) {
            for (i in 0 until compArr.length()) {
                val o = compArr.optJSONObject(i) ?: continue
                add(
                    UsageContextSegment(
                        key = o.optString("key", ""),
                        label = o.optString("label", ""),
                        tokens = o.optLong("tokens", 0L),
                        pct = o.optDouble("pct", 0.0),
                    ),
                )
            }
        }
    }

    private fun parseUsageSessionStats(s: JSONObject): UsageSessionStats {
        val stepsArr = s.optJSONArray("recentSteps")
        val steps = buildList {
            if (stepsArr != null) {
                for (i in 0 until stepsArr.length()) {
                    val st = stepsArr.optJSONObject(i) ?: continue
                    add(
                        UsageRecentStep(
                            index = st.optInt("index", i + 1),
                            model = st.optString("model", ""),
                            inputTokens = st.optLong("inputTokens", 0L),
                            cacheReadTokens = st.optLong("cacheReadTokens", 0L),
                            outputTokens = st.optLong("outputTokens", 0L),
                            thinkingTokens = st.optLong("thinkingTokens", 0L),
                            tps = st.optNullableDouble("tps"),
                            ttftSec = st.optNullableDouble("ttftSec"),
                            cacheHitPct = st.optNullableDouble("cacheHitPct"),
                            costUsd = st.optNullableDouble("costUsd"),
                            isSubagent = st.optBoolean("isSubagent", false),
                            isCompaction = st.optBoolean("isCompaction", false),
                            createdAtMs = st.optLong("createdAtMs", 0L),
                            anomalyKind = if (st.has("anomalyKind") && !st.isNull("anomalyKind")) {
                                st.optString("anomalyKind", "").takeIf { it.isNotBlank() }
                            } else null,
                        ),
                    )
                }
            }
        }
        return UsageSessionStats(
            cascadeId = s.optString("cascadeId", ""),
            title = s.optString("title", ""),
            projectId = s.optString("projectId", ""),
            projectName = s.optString("projectName", ""),
            workspaceName = s.optString("workspaceName", ""),
            model = s.optString("model", "--"),
            isRunning = s.optBoolean("isRunning", false),
            stepCount = s.optInt("stepCount", 0),
            subagentCount = s.optInt("subagentCount", 0),
            totalTokens = s.optLong("totalTokens", 0L),
            cacheHitPct = s.optNullableDouble("cacheHitPct"),
            latestTps = s.optNullableDouble("latestTps"),
            avgTps = s.optNullableDouble("avgTps"),
            latestTtftSec = s.optNullableDouble("latestTtftSec"),
            avgTtftSec = s.optNullableDouble("avgTtftSec"),
            costUsd = s.optDouble("costUsd", 0.0),
            savedCostUsd = s.optDouble("savedCostUsd", 0.0),
            usedPct = s.optNullableDouble("usedPct"),
            contextTokens = s.optNullableLong("contextTokens"),
            limitTokens = s.optNullableLong("limitTokens"),
            recentSteps = steps,
            contextComposition = parseContextSegments(s.optJSONArray("contextComposition")),
        )
    }

    fun parseUsageOverview(json: JSONObject): UsageOverviewResponse {
        val sessObj = json.optJSONObject("session")
        val session = sessObj?.let { parseUsageSessionStats(it) }
        val activeArr = json.optJSONArray("activeSessions")
        val activeSessions = buildList {
            if (activeArr != null) {
                for (i in 0 until activeArr.length()) {
                    val o = activeArr.optJSONObject(i) ?: continue
                    val parsed = parseUsageSessionStats(o)
                    if (parsed.cascadeId.isNotBlank()) add(parsed)
                }
            }
        }
        val composition = parseContextSegments(json.optJSONArray("contextComposition"))

        val winObj = json.optJSONObject("windows")
        val windows = buildMap {
            if (winObj != null) {
                for (k in listOf("today", "7d", "30d", "all", "selected")) {
                    parseWindowBucket(winObj.optJSONObject(k))?.let { put(k, it) }
                }
            }
        }

        val modelsArr = json.optJSONArray("models")
        val models = buildList {
            if (modelsArr != null) {
                for (i in 0 until modelsArr.length()) {
                    val m = modelsArr.optJSONObject(i) ?: continue
                    add(
                        UsageModelRank(
                            label = m.optString("label", m.optString("shortName", "Unknown")),
                            shortName = m.optString("shortName", ""),
                            calls = m.optInt("calls", 0),
                            totalTokens = m.optLong("totalTokens", 0L),
                            costUsd = m.optDouble("costUsd", 0.0),
                            tokenSharePct = m.optDouble("tokenSharePct", 0.0),
                            cacheHitPct = m.optNullableDouble("cacheHitPct"),
                            avgTps = m.optNullableDouble("avgTps"),
                        ),
                    )
                }
            }
        }

        val wsArr = json.optJSONArray("workspaces")
        val workspaces = buildList {
            if (wsArr != null) {
                for (i in 0 until wsArr.length()) {
                    val w = wsArr.optJSONObject(i) ?: continue
                    add(
                        UsageWorkspaceRank(
                            workspaceName = w.optString("workspaceName", "未命名工作区"),
                            workspacePath = w.optString("workspacePath", ""),
                            calls = w.optInt("calls", 0),
                            sessions = w.optInt("sessions", 0),
                            totalTokens = w.optLong("totalTokens", 0L),
                            costUsd = w.optDouble("costUsd", 0.0),
                        ),
                    )
                }
            }
        }

        return UsageOverviewResponse(
            installed = json.optBoolean("installed", false),
            source = json.optString("source", "fallback"),
            reason = json.optString("reason", ""),
            range = json.optString("range", "7d"),
            hasData = json.optBoolean("hasData", false),
            updatedAtMs = json.optLong("updatedAtMs", 0L),
            runningCount = json.optInt("runningCount", 0),
            runningSubCount = json.optInt("runningSubCount", 0),
            health = parseUsageHealth(json.optJSONObject("health")),
            quotas = parseUsageQuotas(json.optJSONObject("quotas")),
            session = session,
            activeSessions = activeSessions,
            contextComposition = composition,
            windows = windows,
            daily14 = parseDailyPoints(json.optJSONArray("daily14")),
            heatmapDays = parseDailyPoints(json.optJSONArray("heatmapDays")),
            models = models,
            workspaces = workspaces,
        )
    }

    fun parseDirectory(json: JSONObject): DirectoryResponse {
        val convArr = json.optJSONArray("conversations") ?: JSONArray()
        val conversations = buildList(convArr.length()) {
            for (i in 0 until convArr.length()) {
                val c = convArr.optJSONObject(i) ?: continue
                add(
                    ConversationItem(
                        id = c.optString("id", ""),
                        title = c.optString("title", ""),
                        summary = c.optString("summary", ""),
                        projectId = c.optString("projectId", "outside-of-project"),
                        projectName = c.optString("projectName", "未归属项目"),
                        workspacePaths = c.optStringList("workspacePaths"),
                        runState = c.optString("runState", "RUN_STATE_IDLE"),
                        createTime = c.optString("createTime", ""),
                        updateTime = c.optString("updateTime", ""),
                        pinned = c.optBoolean("pinned", false),
                        starred = c.optBoolean("starred", false),
                        hasTranscript = c.optBoolean("hasTranscript", true),
                        isActive = c.optBoolean("isActive", false),
                    ),
                )
            }
        }

        val projArr = json.optJSONArray("projects") ?: JSONArray()
        val projects = buildList(projArr.length()) {
            for (i in 0 until projArr.length()) {
                val p = projArr.optJSONObject(i) ?: continue
                add(
                    ProjectItem(
                        id = p.optString("id", ""),
                        name = p.optString("name", "本地项目"),
                        workspacePaths = p.optStringList("workspacePaths"),
                        count = p.optInt("count", 0),
                        lastUpdateTime = p.optString("lastUpdateTime", ""),
                    ),
                )
            }
        }

        return DirectoryResponse(
            conversations = conversations,
            projects = projects,
            activeConversationId = json.optString("activeConversationId", ""),
            hasConversationService = json.optBoolean("hasConversationService", false),
        )
    }

    fun parseTranscriptMessage(m: JSONObject): TranscriptMessage {
        val toolArr = m.optJSONArray("toolCalls")
        val tools = buildList {
            if (toolArr != null) {
                for (i in 0 until toolArr.length()) {
                    val t = toolArr.optJSONObject(i) ?: continue
                    val name = t.optString("name", "")
                    if (name.isNotEmpty()) {
                        add(ToolCallItem(name = name, summary = t.optString("summary", "")))
                    }
                }
            }
        }
        val stepIndex = if (m.has("stepIndex") && !m.isNull("stepIndex")) m.optInt("stepIndex") else null
        return TranscriptMessage(
            id = m.optString("id", "step-${stepIndex ?: System.nanoTime()}"),
            stepIndex = stepIndex,
            role = m.optString("role", "assistant"),
            kind = m.optString("kind", "message"),
            text = m.optString("text", ""),
            thinking = m.optString("thinking", ""),
            toolCalls = tools,
            attachments = parseAttachmentList(m.optJSONArray("attachments")),
            model = m.optString("model", ""),
            createdAt = m.optString("createdAt", ""),
            status = m.optString("status", "DONE"),
        )
    }

    fun parseTranscriptList(arr: JSONArray?): List<TranscriptMessage> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(parseTranscriptMessage(obj))
            }
        }
    }

    fun parseTranscriptResponse(json: JSONObject): TranscriptResponse = TranscriptResponse(
        conversationId = json.optString("conversationId", ""),
        exists = json.optBoolean("exists", false),
        runState = json.optString("runState", "RUN_STATE_IDLE"),
        projectName = json.optString("projectName", ""),
        workspacePaths = json.optStringList("workspacePaths"),
        messages = parseTranscriptList(json.optJSONArray("messages")),
        totalParsed = json.optInt("totalParsed", 0),
        hasMore = json.optBoolean("hasMore", false),
    )

    fun parseDeliveryItem(json: JSONObject?): DeliveryItem? {
        if (json == null) return null
        val id = json.optString("id", "")
        if (id.isEmpty()) return null
        return DeliveryItem(
            id = id,
            text = json.optString("text", ""),
            displayText = json.optString("displayText", ""),
            target = json.optString("target", "current"),
            continuationMode = json.optString("continuationMode", "direct"),
            continuedFromId = json.optString("continuedFromId", ""),
            conversationId = json.optString("conversationId", ""),
            status = json.optString("status", "queued"),
            waitReason = json.optString("waitReason", ""),
            queuePosition = json.optInt("queuePosition", 0),
            error = json.optString("error", ""),
            createdAt = json.optString("createdAt", ""),
            deliveredAt = json.optString("deliveredAt", ""),
            createdConversationId = json.optString("createdConversationId", ""),
            attachments = parseAttachmentList(json.optJSONArray("attachments")),
        )
    }
}
