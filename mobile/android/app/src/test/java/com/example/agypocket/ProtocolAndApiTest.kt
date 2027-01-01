package com.example.agypocket

import com.example.agypocket.data.model.ProtocolParsers
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.network.AgyPocketApiClient
import com.example.agypocket.data.network.ApiResult
import com.example.agypocket.data.update.AppBuildInfo
import com.example.agypocket.data.update.AppUpdateManager
import com.example.agypocket.data.update.AppUpdateRelease
import com.example.agypocket.data.update.UpdateChannel
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolAndApiTest {
    @Test
    fun parsesDirectoryAndTranscriptPayloadsFromLanBridge() {
        val dirJson = JSONObject(
            """
            {
              "ok": true,
              "activeConversationId": "conv-1",
              "hasConversationService": true,
              "projects": [
                {
                  "id": "proj-1",
                  "name": "agy-pocket",
                  "workspacePaths": ["f:\\10_AI_App\\agy-pocket"],
                  "count": 2,
                  "lastUpdateTime": "2026-12-26T15:00:00Z"
                }
              ],
              "conversations": [
                {
                  "id": "conv-1",
                  "title": "开发 Android 客户端",
                  "summary": "开始开发手机 APP",
                  "projectId": "proj-1",
                  "projectName": "agy-pocket",
                  "workspacePaths": ["f:\\10_AI_App\\agy-pocket"],
                  "runState": "RUN_STATE_RUNNING",
                  "updateTime": "2026-12-26T15:00:00Z",
                  "isActive": true
                }
              ]
            }
            """.trimIndent(),
        )
        val dir = ProtocolParsers.parseDirectory(dirJson)
        assertEquals("conv-1", dir.activeConversationId)
        assertEquals(1, dir.projects.size)
        assertEquals("agy-pocket", dir.projects[0].name)
        assertEquals(1, dir.conversations.size)
        assertEquals("RUN_STATE_RUNNING", dir.conversations[0].runState)

        val msgJson = JSONObject(
            """
            {
              "ok": true,
              "conversationId": "conv-1",
              "exists": true,
              "messages": [
                {
                  "id": "step-1",
                  "stepIndex": 1,
                  "role": "assistant",
                  "kind": "message",
                  "text": "你好，已完成检查。",
                  "thinking": "Analyzing layout",
                  "toolCalls": [{"name": "read_file", "summary": "src/main.kt"}],
                  "model": "gemini-neon",
                  "createdAt": "2026-12-26T15:01:00Z"
                }
              ],
              "totalParsed": 1,
              "hasMore": false
            }
            """.trimIndent(),
        )
        val transcript = ProtocolParsers.parseTranscriptResponse(msgJson)
        assertEquals(1, transcript.messages.size)
        assertEquals("read_file", transcript.messages[0].toolCalls[0].name)
        assertEquals("Analyzing layout", transcript.messages[0].thinking)
    }

    @Test
    fun apiClientPairsAndSendsAuthorizedRequests() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val api = AgyPocketApiClient()

            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody("""{"ok":true,"token":"tok_secret_1234567890","serverName":"AgyPocket"}"""),
            )
            val pairRes = api.pairWithPin(baseUrl, "123456")
            assertTrue(pairRes is ApiResult.Success)
            assertEquals("tok_secret_1234567890", (pairRes as ApiResult.Success).data)

            val pairReq = server.takeRequest()
            assertEquals("/api/pair", pairReq.path)
            assertEquals("123456", JSONObject(pairReq.body.readUtf8()).getString("pin"))

            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "ok": true,
                          "item": {
                            "id": "msg_01",
                            "text": "hello",
                            "target": "current",
                            "conversationId": "conv-1",
                            "status": "queued"
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val sendRes = api.sendMessage(
                baseUrl = baseUrl,
                token = "tok_secret_1234567890",
                text = "hello",
                target = TargetMode.CURRENT,
                conversationId = "conv-1",
                clientName = "Android Test",
            )
            assertTrue(sendRes is ApiResult.Success)
            assertEquals("queued", (sendRes as ApiResult.Success).data?.status)

            val sendReq = server.takeRequest()
            assertEquals("Bearer tok_secret_1234567890", sendReq.getHeader("Authorization"))

            server.enqueue(
                MockResponse()
                    .setResponseCode(401)
                    .setBody("""{"ok":false,"error":"Unauthorized"}"""),
            )
            val unauth = api.getStatus(baseUrl, "expired_token")
            assertTrue(unauth is ApiResult.Unauthorized)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun parsesMultimodalAttachmentsAndUploadsDownloadsImages() = runTest {
        val msgJson = JSONObject(
            """
            {
              "ok": true,
              "conversationId": "conv-2",
              "exists": true,
              "messages": [
                {
                  "id": "step-10",
                  "stepIndex": 10,
                  "role": "user",
                  "kind": "message",
                  "text": "请看看这两张截图",
                  "attachments": [
                    {
                      "id": "med_1234",
                      "url": "/api/media/med_1234",
                      "filename": "shot.png",
                      "mimeType": "image/png",
                      "size": 4096,
                      "source": "user_upload",
                      "label": "电脑端上传图片"
                    }
                  ],
                  "createdAt": "2026-12-26T16:00:00Z"
                }
              ],
              "totalParsed": 1,
              "hasMore": false
            }
            """.trimIndent(),
        )
        val parsed = ProtocolParsers.parseTranscriptResponse(msgJson)
        assertEquals(1, parsed.messages[0].attachments.size)
        val att = parsed.messages[0].attachments[0]
        assertEquals("电脑端上传", att.sourceBadge)
        assertEquals("http://192.168.1.5:18765/api/media/med_1234", att.fullUrl("http://192.168.1.5:18765"))

        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val api = AgyPocketApiClient()

            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "ok": true,
                          "media": {
                            "id": "med_u_abc",
                            "url": "/api/media/med_u_abc",
                            "filename": "capture.jpg",
                            "mimeType": "image/jpeg",
                            "size": 4,
                            "source": "mobile_upload"
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val upRes = api.uploadImage(
                baseUrl = baseUrl,
                token = "tok_123",
                bytes = byteArrayOf(1, 2, 3, 4),
                mimeType = "image/jpeg",
                filename = "capture.jpg",
            )
            assertTrue(upRes is ApiResult.Success)
            assertEquals("med_u_abc", (upRes as ApiResult.Success).data.id)
            val upReq = server.takeRequest()
            assertEquals("/api/media/upload", upReq.path)
            assertEquals("Bearer tok_123", upReq.getHeader("Authorization"))

            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "ok": true,
                          "item": {
                            "id": "msg_relay",
                            "text": "full relay prompt",
                            "displayText": "继续改一下按钮",
                            "target": "new",
                            "continuationMode": "relay",
                            "continuedFromId": "conv-old",
                            "conversationId": "conv-old",
                            "createdConversationId": "conv-new",
                            "status": "delivered",
                            "attachments": [
                              {
                                "id": "med_u_abc",
                                "url": "/api/media/med_u_abc",
                                "filename": "capture.jpg",
                                "mimeType": "image/jpeg",
                                "source": "mobile_upload"
                              }
                            ]
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val sendRes = api.sendMessage(
                baseUrl = baseUrl,
                token = "tok_123",
                text = "继续改一下按钮",
                target = TargetMode.CONTINUE,
                conversationId = "conv-old",
                projectId = "proj-1",
                mediaIds = listOf("med_u_abc"),
                clientName = "Android Test",
            )
            assertTrue(sendRes is ApiResult.Success)
            val item = (sendRes as ApiResult.Success).data
            assertEquals("relay", item?.continuationMode)
            assertEquals("conv-new", item?.createdConversationId)
            assertEquals(1, item?.attachments?.size)

            val sendBody = JSONObject(server.takeRequest().body.readUtf8())
            assertEquals("continue", sendBody.getString("target"))
            assertEquals("proj-1", sendBody.getString("projectId"))
            assertEquals("med_u_abc", sendBody.getJSONArray("mediaIds").getString(0))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun parsesUsageOverviewEndpoint() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            val api = AgyPocketApiClient()

            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "ok": true,
                          "installed": true,
                          "source": "usage-monitor",
                          "range": "7d",
                          "hasData": true,
                          "runningCount": 1,
                          "health": {
                            "tone": "ok",
                            "statusText": "状态健康",
                            "tightestPoolName": "Gemini 模型池",
                            "tightestPoolPct": 76,
                            "contextUsedPct": 34.5,
                            "latestTps": 61.2,
                            "latestTtftSec": 1.35,
                            "runningCount": 1
                          },
                          "quotas": {
                            "updatedAtMs": 1798337651342,
                            "ageMs": 2000,
                            "isStale": false,
                            "pools": [
                              {
                                "poolKey": "Gemini",
                                "poolName": "Gemini 模型池",
                                "family": "Gemini",
                                "remaining5hPct": 94,
                                "remainingWeeklyPct": 76
                              }
                            ]
                          },
                          "session": {
                            "cascadeId": "conv-1",
                            "title": "三 Tab 方案实现",
                            "workspaceName": "AgyPocket",
                            "model": "neon-4-xhigh",
                            "stepCount": 12,
                            "subagentCount": 0,
                            "totalTokens": 320000,
                            "cacheHitPct": 88.4,
                            "latestTps": 61.2,
                            "usedPct": 34.5,
                            "contextTokens": 69000,
                            "limitTokens": 200000,
                            "costUsd": 0.48,
                            "savedCostUsd": 1.32,
                            "recentSteps": [
                              {"index": 12, "model": "neon-4-xhigh", "tps": 61.2, "ttftSec": 1.35, "cacheHitPct": 91.0, "costUsd": 0.04}
                            ]
                          },
                          "contextComposition": [
                            {"key": "cache_read", "label": "缓存命中上下文", "tokens": 240000, "pct": 75.0}
                          ],
                          "windows": {
                            "7d": {"calls": 120, "sessions": 6, "totalTokens": 2400000, "cacheHitPct": 87.2, "costUsd": 4.2, "savedCostUsd": 11.5}
                          },
                          "daily14": [{"date": "2026-12-27", "calls": 12, "totalTokens": 320000, "costUsd": 0.48}],
                          "heatmapDays": [{"date": "2026-12-27", "calls": 12, "totalTokens": 320000, "costUsd": 0.48, "level": 4}],
                          "models": [{"label": "Gemini Neon", "shortName": "neon-4-xhigh", "calls": 100, "totalTokens": 2100000, "costUsd": 3.8, "tokenSharePct": 87.5}],
                          "workspaces": [{"workspaceName": "AgyPocket", "workspacePath": "f:/11_AndroidStudioProject/AgyPocket", "calls": 60, "sessions": 3, "totalTokens": 1200000, "costUsd": 2.1}]
                        }
                        """.trimIndent(),
                    ),
            )

            val overviewRes = api.getUsageOverview(baseUrl, "tok_abc", range = "7d")
            assertTrue(overviewRes is ApiResult.Success)
            val ov = (overviewRes as ApiResult.Success).data
            assertEquals(true, ov.installed)
            assertEquals(76, ov.health.tightestPoolPct)
            assertEquals(94, ov.quotas?.pools?.firstOrNull()?.remaining5hPct)
            assertEquals("AgyPocket", ov.workspaces.firstOrNull()?.workspaceName)
            assertEquals(1, ov.heatmapDays.size)
            val overviewReq = server.takeRequest()
            assertEquals("/api/usage/overview?range=7d", overviewReq.path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun parsesMultiActiveSessionsInOverviewAndLiveSnapshot() {
        val ovJson = JSONObject(
            """
            {
              "ok": true,
              "installed": true,
              "runningCount": 2,
              "activeSessions": [
                {
                  "cascadeId": "conv-a",
                  "title": "App UI Design",
                  "projectId": "p1",
                  "projectName": "反重力伴侣",
                  "workspaceName": "AgyPocket",
                  "model": "neon-4-xhigh",
                  "isRunning": true,
                  "stepCount": 42,
                  "totalTokens": 250000,
                  "usedPct": 46.5,
                  "contextTokens": 238000,
                  "limitTokens": 512000,
                  "contextComposition": [
                    {"key": "cache_read", "label": "缓存命中上下文", "tokens": 200000, "pct": 80.0},
                    {"key": "input", "label": "新增输入 Token", "tokens": 50000, "pct": 20.0}
                  ],
                  "recentSteps": [{"index": 42, "model": "neon-4-xhigh", "tps": 85.2, "ttftSec": 7.1, "cacheHitPct": 98.1}]
                },
                {
                  "cascadeId": "conv-b",
                  "title": "JLCEDA Pro AI LED Circuit Design",
                  "projectId": "p2",
                  "projectName": "OLED_PRO",
                  "workspaceName": "OLED_PRO",
                  "model": "neon-4-high",
                  "isRunning": true,
                  "stepCount": 7,
                  "totalTokens": 54000,
                  "usedPct": 7.4,
                  "contextTokens": 37900,
                  "limitTokens": 512000,
                  "contextComposition": [
                    {"key": "cache_read", "label": "缓存命中上下文", "tokens": 33000, "pct": 61.1}
                  ],
                  "recentSteps": [{"index": 7, "model": "neon-4-high", "tps": 98.9, "ttftSec": 4.7, "cacheHitPct": 93.0}]
                }
              ]
            }
            """.trimIndent(),
        )
        val ov = ProtocolParsers.parseUsageOverview(ovJson)
        assertEquals(2, ov.runningCount)
        assertEquals(2, ov.activeSessions.size)
        assertEquals("反重力伴侣", ov.activeSessions[0].projectName)
        assertEquals(46.5, ov.activeSessions[0].usedPct ?: 0.0, 0.01)
        assertEquals(2, ov.activeSessions[0].contextComposition.size)
        assertEquals("OLED_PRO", ov.activeSessions[1].projectName)
        assertEquals(7.4, ov.activeSessions[1].usedPct ?: 0.0, 0.01)
        assertEquals(37900L, ov.activeSessions[1].contextTokens)

        val snapJson = JSONObject(
            """
            {
              "ok": true,
              "installed": true,
              "runningCount": 2,
              "activeSessions": [
                {"cascadeId": "conv-a", "projectName": "反重力伴侣", "isRunning": true, "stepCount": 42, "usedPct": 46.5, "contextTokens": 238000, "limitTokens": 512000, "latestTps": 85.2},
                {"cascadeId": "conv-b", "projectName": "OLED_PRO", "isRunning": true, "stepCount": 7, "usedPct": 7.4, "contextTokens": 37900, "limitTokens": 512000, "latestTps": 98.9}
              ]
            }
            """.trimIndent(),
        )
        val snap = ProtocolParsers.parseUsageLiveSnapshot(snapJson)
        assertNotNull(snap)
        assertEquals(2, snap!!.activeSessions.size)
        assertEquals("OLED_PRO", snap.activeSessions[1].projectName)
        assertEquals(98.9, snap.activeSessions[1].latestTps ?: 0.0, 0.01)
    }

    @Test
    fun appUpdateManagerChecksLanEndpointAndMatchesAbiAndSemver() = runTest {
        assertTrue(AppUpdateManager.compareVersionNames("1.2.1", "1.2.0-beta") > 0)
        assertTrue(AppUpdateManager.compareVersionNames("1.2.0", "1.2.0-beta") > 0)
        assertEquals(0, AppUpdateManager.compareVersionNames("1.2.0-beta", "1.2.0-beta"))

        val local = AppBuildInfo(
            appId = "com.example.agypocket",
            versionName = "1.2.0",
            versionCode = 120,
            buildId = "old_build",
            primaryAbi = "arm64-v8a",
            supportedAbis = listOf("arm64-v8a"),
        )
        val armRel = AppUpdateRelease(
            releaseId = "rel_arm",
            channel = UpdateChannel.LAN,
            platform = "android",
            appId = "com.example.agypocket",
            abi = "arm64-v8a",
            versionName = "1.2.0",
            versionCode = 120,
            buildId = "new_build",
            sha256 = "",
            sizeBytes = 10485760L,
            filename = "app.apk",
            releaseNotes = "测试局域网更新",
            publishedAt = "",
            downloadUrl = "/api/app/update/download/rel_arm",
        )
        assertTrue(AppUpdateManager.isReleaseApplicable(armRel, local))
        assertTrue(!AppUpdateManager.isReleaseApplicable(armRel, local.copy(isEmulator = true)))
        assertTrue(!AppUpdateManager.isReleaseApplicable(armRel.copy(abi = "x86_64"), local))

        val server = MockWebServer()
        server.start()
        try {
            val baseUrl = server.url("").toString().trimEnd('/')
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody(
                        """
                        {
                          "ok": true,
                          "hasUpdate": true,
                          "channel": "lan",
                          "reason": "newer_build_id",
                          "release": {
                            "releaseId": "rel_lan_1",
                            "channel": "lan",
                            "platform": "android",
                            "appId": "com.example.agypocket",
                            "abi": "universal",
                            "versionName": "1.2.0",
                            "versionCode": 120,
                            "buildId": "20261227_new",
                            "sha256": "abcd",
                            "sizeBytes": 20971520,
                            "filename": "app-debug.apk",
                            "releaseNotes": "局域网新包",
                            "publishedAt": "2026-12-27T14:00:00Z",
                            "downloadUrl": "/api/app/update/download/rel_lan_1"
                          }
                        }
                        """.trimIndent(),
                    ),
            )
            val manager = AppUpdateManager(AgyPocketApiClient.defaultClient())
            val res = manager.checkForUpdate(
                channel = UpdateChannel.LAN,
                buildInfo = local,
                lanBaseUrl = baseUrl,
                lanToken = "tok_ota",
            )
            assertTrue(res.ok)
            assertTrue(res.hasUpdate)
            assertEquals("rel_lan_1", res.release?.releaseId)
            assertEquals("20.0 MB", res.release?.sizeLabel)
            val req = server.takeRequest()
            assertEquals("Bearer tok_ota", req.getHeader("Authorization"))
            assertTrue(req.path?.startsWith("/api/app/update/check?") == true)
        } finally {
            server.shutdown()
        }
    }
}
