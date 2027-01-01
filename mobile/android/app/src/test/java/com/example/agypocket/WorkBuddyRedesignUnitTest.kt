package com.example.agypocket

import com.example.agypocket.data.model.BridgeStatus
import com.example.agypocket.data.model.ConnectedClientInfo
import com.example.agypocket.data.model.ConversationItem
import com.example.agypocket.data.model.DeliveryItem
import com.example.agypocket.data.model.HomeNavigationMode
import com.example.agypocket.data.model.MainTab
import com.example.agypocket.data.model.ProtocolParsers
import com.example.agypocket.data.network.AgyPocketApiClient
import com.example.agypocket.data.network.ApiResult
import com.example.agypocket.data.storage.AppPreferences
import com.example.agypocket.data.update.AppBuildInfo
import com.example.agypocket.data.update.AppUpdateUiState
import com.example.agypocket.data.update.UpdateChannel
import com.example.agypocket.ui.state.AgyPocketUiState
import com.example.agypocket.ui.state.AppDestination
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkBuddyRedesignUnitTest {

    @Test
    fun homeNavigationModeDefaultsToDrawerAndParsesWireValues() {
        val defaultPrefs = AppPreferences()
        assertEquals(HomeNavigationMode.DRAWER, defaultPrefs.homeNavigationMode)
        assertEquals("drawer", HomeNavigationMode.DRAWER.wireValue)
        assertEquals("抽屉直达", HomeNavigationMode.DRAWER.label)
        assertEquals("对话", HomeNavigationMode.DRAWER.homeTabLabel)

        assertEquals("workspace", HomeNavigationMode.WORKSPACE.wireValue)
        assertEquals("工作台优先", HomeNavigationMode.WORKSPACE.label)
        assertEquals("工作台", HomeNavigationMode.WORKSPACE.homeTabLabel)

        assertEquals(HomeNavigationMode.DRAWER, HomeNavigationMode.fromWire(null))
        assertEquals(HomeNavigationMode.DRAWER, HomeNavigationMode.fromWire(""))
        assertEquals(HomeNavigationMode.DRAWER, HomeNavigationMode.fromWire("drawer"))
        assertEquals(HomeNavigationMode.DRAWER, HomeNavigationMode.fromWire("  DRAWER  "))
        assertEquals(HomeNavigationMode.DRAWER, HomeNavigationMode.fromWire("unknown_mode"))
        assertEquals(HomeNavigationMode.WORKSPACE, HomeNavigationMode.fromWire("workspace"))
        assertEquals(HomeNavigationMode.WORKSPACE, HomeNavigationMode.fromWire("  WORKSPACE "))
    }

    @Test
    fun parsesBridgeStatusConnectedClientsAndSafetySwitches() {
        val defaults = ProtocolParsers.parseBridgeStatus(JSONObject("{}"))
        assertTrue(defaults.allowMobileSend)
        assertTrue(defaults.autoInjectOnPanel)
        assertTrue(defaults.waitUntilDesktopIdle)
        assertTrue(defaults.connectedClients.isEmpty())
        assertEquals(0, defaults.connectedClientsCount)
        assertEquals(0, defaults.pendingCount)
        assertEquals(0, defaults.queuedCount)

        val statusJson = JSONObject(
            """
            {
              "version": "1.2.4",
              "port": 18766,
              "preferredIp": "10.87.157.130",
              "baseUrl": "http://10.87.157.130:18766",
              "panelConnected": true,
              "panelCanSendMessage": true,
              "allowMobileSend": false,
              "autoInjectOnPanel": false,
              "waitUntilDesktopIdle": true,
              "desktopBusy": true,
              "runningConversationId": "conv-run-1",
              "hasConversationService": true,
              "backgroundSendReady": true,
              "activeConversationId": "conv-run-1",
              "pendingCount": 2,
              "queuedCount": 3,
              "usageMonitorInstalled": true,
              "serverTime": "2026-12-31T06:20:00Z",
              "connectedClients": [
                {
                  "id": "cli-android-1",
                  "clientName": "Android (Pixel 9 Pro)",
                  "deviceType": "android",
                  "connectedAt": "2026-12-31T06:10:00Z",
                  "subscribedConvId": "conv-run-1"
                },
                {
                  "id": "cli-ohos-2",
                  "clientName": "HarmonyOS (Mate 70)",
                  "deviceType": "ohos",
                  "connectedAt": "2026-12-31T06:15:00Z",
                  "subscribedConvId": ""
                }
              ]
            }
            """.trimIndent(),
        )

        val parsed = ProtocolParsers.parseBridgeStatus(statusJson)
        assertEquals("1.2.4", parsed.version)
        assertEquals(18766, parsed.port)
        assertFalse(parsed.allowMobileSend)
        assertFalse(parsed.autoInjectOnPanel)
        assertTrue(parsed.waitUntilDesktopIdle)
        assertTrue(parsed.desktopBusy)
        assertEquals("conv-run-1", parsed.runningConversationId)
        assertEquals(2, parsed.pendingCount)
        assertEquals(3, parsed.queuedCount)
        assertTrue(parsed.usageMonitorInstalled)
        assertEquals(2, parsed.connectedClientsCount)
        assertEquals("cli-android-1", parsed.connectedClients[0].id)
        assertEquals("Android (Pixel 9 Pro)", parsed.connectedClients[0].clientName)
        assertEquals("android", parsed.connectedClients[0].deviceType)
        assertEquals("conv-run-1", parsed.connectedClients[0].subscribedConvId)
        assertEquals("HarmonyOS (Mate 70)", parsed.connectedClients[1].clientName)
    }

    @Test
    fun parsesDeliveryQueueFromQueueOrItemsKeyAndSkipsInvalidEntries() {
        val queuePayload = JSONObject(
            """
            {
              "ok": true,
              "queue": [
                {
                  "id": "q-1",
                  "text": "raw prompt body",
                  "displayText": "请检查 360dp 屏幕溢位",
                  "target": "continue",
                  "requestedTarget": "continue",
                  "continuationMode": "relay",
                  "continuedFromId": "conv-0",
                  "conversationId": "conv-1",
                  "conversationTitle": "WorkBuddy 改版",
                  "projectId": "proj-agy",
                  "status": "queued",
                  "waitReason": "等待桌面空闲",
                  "queuePosition": 1,
                  "createdAt": "2026-12-31T06:18:00Z",
                  "clientName": "Pixel 9",
                  "source": "android_app_ime",
                  "deliveryChannel": "panel",
                  "attachments": [
                    {
                      "id": "med_1",
                      "url": "/api/media/med_1",
                      "filename": "shot.jpg",
                      "mimeType": "image/jpeg",
                      "source": "mobile_upload"
                    }
                  ]
                },
                {
                  "text": "missing id should be ignored",
                  "status": "queued"
                },
                {
                  "id": "q-2",
                  "text": "   fallback raw text   ",
                  "displayText": "   ",
                  "target": "new",
                  "conversationId": "conv-2",
                  "status": "delivered",
                  "deliveredAt": "2026-12-31T06:19:00Z"
                }
              ]
            }
            """.trimIndent(),
        )

        val queue = ProtocolParsers.parseDeliveryQueue(queuePayload)
        assertEquals(2, queue.size)
        val first = queue[0]
        assertEquals("q-1", first.id)
        assertEquals("请检查 360dp 屏幕溢位", first.previewText)
        assertEquals("等待桌面空闲", first.waitReason)
        assertEquals(1, first.queuePosition)
        assertEquals("proj-agy", first.projectId)
        assertEquals("WorkBuddy 改版", first.conversationTitle)
        assertEquals("Pixel 9", first.clientName)
        assertEquals(1, first.attachments.size)
        assertEquals("手机上传", first.attachments[0].sourceBadge)

        val second = queue[1]
        assertEquals("q-2", second.id)
        assertEquals("fallback raw text", second.previewText)
        assertEquals("delivered", second.status)

        val itemsFallbackPayload = JSONObject(
            """
            {
              "ok": true,
              "items": [
                {"id": "q-legacy", "text": "legacy items key", "status": "dispatching"}
              ]
            }
            """.trimIndent(),
        )
        val fallbackList = ProtocolParsers.parseDeliveryQueue(itemsFallbackPayload)
        assertEquals(1, fallbackList.size)
        assertEquals("q-legacy", fallbackList[0].id)
        assertEquals("dispatching", fallbackList[0].status)

        assertTrue(ProtocolParsers.parseDeliveryQueue(JSONObject("""{"ok":true}""")).isEmpty())
    }

    @Test
    fun apiClientFetchQueueParsesSuccessAndSilentlyFallsBackOn404() = runTest {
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
                          "queue": [
                            {"id": "q-live", "text": "hello queue", "status": "queued", "queuePosition": 1}
                          ]
                        }
                        """.trimIndent(),
                    ),
            )
            val okRes = api.fetchQueue(baseUrl, "tok_q")
            assertTrue(okRes is ApiResult.Success)
            val items = (okRes as ApiResult.Success).data
            assertEquals(1, items.size)
            assertEquals("q-live", items[0].id)
            val req1 = server.takeRequest()
            assertEquals("/api/queue", req1.path)
            assertEquals("Bearer tok_q", req1.getHeader("Authorization"))

            // Legacy server returning 404 silently degrades to empty list
            server.enqueue(
                MockResponse()
                    .setResponseCode(404)
                    .setBody("""{"ok":false,"error":"API route not found"}"""),
            )
            val legacyRes = api.fetchQueue(baseUrl, "tok_q")
            assertTrue(legacyRes is ApiResult.Success)
            assertTrue((legacyRes as ApiResult.Success).data.isEmpty())

            // Unauthorized still surfaces as ApiResult.Unauthorized
            server.enqueue(
                MockResponse()
                    .setResponseCode(401)
                    .setBody("""{"ok":false,"error":"Unauthorized"}"""),
            )
            val unauthRes = api.fetchQueue(baseUrl, "expired")
            assertTrue(unauthRes is ApiResult.Unauthorized)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun uiStateNavigationModesAndIsViewingChatLogic() {
        val defaultState = AgyPocketUiState()
        assertEquals(HomeNavigationMode.DRAWER, defaultState.homeNavigationMode)
        assertTrue(defaultState.isDrawerMode)
        assertFalse(defaultState.isWorkspaceMode)
        assertFalse(defaultState.isViewingChat) // PAIRING is not viewing chat

        val drawerHomeChat = defaultState.copy(
            destination = AppDestination.HOME,
            activeTab = MainTab.MESSAGES,
        )
        assertTrue(drawerHomeChat.isDrawerMode)
        assertFalse(drawerHomeChat.isWorkspaceMode)
        assertTrue(drawerHomeChat.isViewingChat)

        val drawerMonitor = drawerHomeChat.copy(activeTab = MainTab.MONITOR)
        assertFalse(drawerMonitor.isViewingChat)

        val drawerSettings = drawerHomeChat.copy(activeTab = MainTab.SETTINGS)
        assertFalse(drawerSettings.isViewingChat)

        val drawerProjectDetail = drawerHomeChat.copy(destination = AppDestination.PROJECT_DETAIL)
        assertFalse(drawerProjectDetail.isViewingChat)

        val workspacePrefs = AppPreferences(homeNavigationMode = HomeNavigationMode.WORKSPACE)
        val workspaceHome = AgyPocketUiState(
            preferences = workspacePrefs,
            destination = AppDestination.HOME,
            activeTab = MainTab.MESSAGES,
        )
        assertFalse(workspaceHome.isDrawerMode)
        assertTrue(workspaceHome.isWorkspaceMode)
        assertFalse(workspaceHome.isViewingChat)

        val workspaceSecondaryChat = workspaceHome.copy(destination = AppDestination.CHAT)
        assertTrue(workspaceSecondaryChat.isWorkspaceMode)
        assertTrue(workspaceSecondaryChat.isViewingChat)
    }

    @Test
    fun uiStatePendingQueueClientsSafetyFlagsAndStoreCompliance() {
        val queuedItem = DeliveryItem(
            id = "d-1",
            text = "msg 1",
            target = "continue",
            conversationId = "c-1",
            status = "queued",
            error = "",
            createdAt = "",
            deliveredAt = "",
            createdConversationId = "",
        )
        val dispatchingItem = queuedItem.copy(id = "d-2", status = "dispatching")
        val deliveredItem = queuedItem.copy(id = "d-3", status = "delivered")
        val failedItem = queuedItem.copy(id = "d-4", status = "failed")

        // Fallback count from queueItems when bridgeStatus is absent or queuedCount == 0
        val fallbackState = AgyPocketUiState(
            wsConnected = true,
            queueItems = listOf(queuedItem, dispatchingItem, deliveredItem, failedItem),
        )
        assertEquals(2, fallbackState.pendingQueueCount)
        assertEquals(1, fallbackState.connectedClientsCount) // wsConnected fallback
        assertTrue(fallbackState.allowMobileSend)
        assertTrue(fallbackState.autoInjectOnPanel)
        assertTrue(fallbackState.waitUntilDesktopIdle)

        // Offline with empty bridgeStatus reports 0 clients
        assertEquals(0, AgyPocketUiState(wsConnected = false).connectedClientsCount)

        // BridgeStatus queuedCount & connectedClients take precedence
        val statusState = AgyPocketUiState(
            wsConnected = true,
            queueItems = listOf(queuedItem),
            bridgeStatus = BridgeStatus(
                allowMobileSend = false,
                autoInjectOnPanel = false,
                waitUntilDesktopIdle = false,
                queuedCount = 5,
                connectedClients = listOf(
                    ConnectedClientInfo(id = "c1", clientName = "Phone A", deviceType = "android"),
                    ConnectedClientInfo(id = "c2", clientName = "Tablet B", deviceType = "ohos"),
                ),
            ),
            conversations = listOf(
                ConversationItem(
                    id = "conv-1",
                    title = "Running Task",
                    summary = "",
                    projectId = "p-1",
                    projectName = "AgyPocket",
                    workspacePaths = emptyList(),
                    runState = "RUN_STATE_RUNNING",
                    createTime = "",
                    updateTime = "",
                    pinned = true,
                    starred = false,
                    hasTranscript = true,
                    isActive = true,
                ),
            ),
        )
        assertEquals(5, statusState.pendingQueueCount)
        assertEquals(2, statusState.connectedClientsCount)
        assertFalse(statusState.allowMobileSend)
        assertFalse(statusState.autoInjectOnPanel)
        assertFalse(statusState.waitUntilDesktopIdle)
        assertTrue(statusState.hasRunningConversation)

        // Store non-sideload compliance: updateChannel == "store" locks effectiveChannel to STORE
        val storeUpdateState = AppUpdateUiState(
            buildInfo = AppBuildInfo(updateChannel = "store"),
            selectedChannel = UpdateChannel.LAN,
        )
        assertTrue(storeUpdateState.isStoreLocked)
        assertEquals(UpdateChannel.STORE, storeUpdateState.effectiveChannel)
    }
}
