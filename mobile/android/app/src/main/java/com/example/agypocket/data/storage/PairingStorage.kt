package com.example.agypocket.data.storage

import android.content.Context
import android.content.SharedPreferences
import com.example.agypocket.data.model.ChatFontSize
import com.example.agypocket.data.model.ChatNotchSide
import com.example.agypocket.data.model.ChatNotchVertical
import com.example.agypocket.data.model.HomeNavigationMode
import com.example.agypocket.data.model.MonitorModule
import com.example.agypocket.data.model.PlanBadgeStyle
import com.example.agypocket.data.model.TargetMode
import com.example.agypocket.data.model.ThemeMode

data class SavedPairing(
    val baseUrl: String,
    val accessToken: String,
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val homeNavigationMode: HomeNavigationMode = HomeNavigationMode.DRAWER,
    val chatFontSize: ChatFontSize = ChatFontSize.MEDIUM,
    val planBadgeStyle: PlanBadgeStyle = PlanBadgeStyle.PRISM,
    val collapseThinkingByDefault: Boolean = true,
    val collapseToolsByDefault: Boolean = true,
    val defaultTargetMode: TargetMode = TargetMode.CONTINUE,
    val hapticFeedbackEnabled: Boolean = true,
    val keepScreenAwakeInChat: Boolean = false,
    val autoReconnectEnabled: Boolean = true,
    val usageAutoRefreshSec: Int = 15,
    val visibleMonitorModules: Set<MonitorModule> = MonitorModule.defaultVisible,
    val chatNotchEnabled: Boolean = true,
    val chatNotchAlwaysVisible: Boolean = true,
    val chatNotchAutoHide: Boolean = true,
    val chatNotchIdleSec: Int = 5,
    val chatNotchSide: ChatNotchSide = ChatNotchSide.RIGHT,
    val chatNotchVertical: ChatNotchVertical = ChatNotchVertical.CENTER,
    val taskCompleteNotifyEnabled: Boolean = true,
    val enterToSend: Boolean = false,
)

class PairingStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadPairing(): SavedPairing? {
        val baseUrl = prefs.getString(KEY_BASE_URL, "")?.trim().orEmpty()
        val token = prefs.getString(KEY_ACCESS_TOKEN, "")?.trim().orEmpty()
        if (baseUrl.isEmpty() || token.isEmpty()) return null
        return SavedPairing(baseUrl = baseUrl, accessToken = token)
    }

    fun loadLastServerInput(): String {
        return prefs.getString(KEY_LAST_SERVER, "")?.trim().orEmpty()
    }

    fun loadDarkTheme(): Boolean {
        return prefs.getBoolean(KEY_DARK_THEME, false)
    }

    fun saveDarkTheme(isDark: Boolean) {
        prefs.edit()
            .putBoolean(KEY_DARK_THEME, isDark)
            .putString(KEY_THEME_MODE, if (isDark) ThemeMode.DARK.wireValue else ThemeMode.LIGHT.wireValue)
            .apply()
    }

    fun loadPreferences(): AppPreferences {
        val savedModeStr = prefs.getString(KEY_THEME_MODE, null)
        val themeMode = if (savedModeStr != null) {
            ThemeMode.fromWire(savedModeStr)
        } else if (prefs.getBoolean(KEY_DARK_THEME, false)) {
            ThemeMode.DARK
        } else {
            ThemeMode.LIGHT
        }

        val homeNavigationMode = HomeNavigationMode.fromWire(
            prefs.getString(KEY_HOME_NAV_MODE, HomeNavigationMode.DRAWER.wireValue),
        )
        val fontSize = ChatFontSize.fromWire(prefs.getString(KEY_CHAT_FONT_SIZE, ChatFontSize.MEDIUM.wireValue))
        val planBadgeStyle = PlanBadgeStyle.fromWire(prefs.getString(KEY_PLAN_BADGE_STYLE, PlanBadgeStyle.PRISM.wireValue))
        val targetMode = when (prefs.getString(KEY_DEFAULT_TARGET, TargetMode.CONTINUE.wireValue)) {
            TargetMode.CURRENT.wireValue -> TargetMode.CURRENT
            TargetMode.NEW.wireValue -> TargetMode.NEW
            else -> TargetMode.CONTINUE
        }
        val rawModules = prefs.getStringSet(KEY_MONITOR_MODULES, null)
        val visibleModules = if (rawModules == null) {
            MonitorModule.defaultVisible
        } else {
            rawModules.mapNotNull { key -> MonitorModule.entries.find { it.key == key } }.toSet()
        }

        return AppPreferences(
            themeMode = themeMode,
            homeNavigationMode = homeNavigationMode,
            chatFontSize = fontSize,
            planBadgeStyle = planBadgeStyle,
            collapseThinkingByDefault = prefs.getBoolean(KEY_COLLAPSE_THINKING, true),
            collapseToolsByDefault = prefs.getBoolean(KEY_COLLAPSE_TOOLS, true),
            defaultTargetMode = targetMode,
            hapticFeedbackEnabled = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true),
            keepScreenAwakeInChat = prefs.getBoolean(KEY_KEEP_AWAKE, false),
            autoReconnectEnabled = prefs.getBoolean(KEY_AUTO_RECONNECT, true),
            usageAutoRefreshSec = prefs.getInt(KEY_USAGE_REFRESH_SEC, 15),
            visibleMonitorModules = visibleModules,
            chatNotchEnabled = prefs.getBoolean(KEY_CHAT_NOTCH_ENABLED, true),
            chatNotchAlwaysVisible = prefs.getBoolean(KEY_CHAT_NOTCH_ALWAYS_VISIBLE, true),
            chatNotchAutoHide = prefs.getBoolean(KEY_CHAT_NOTCH_AUTO_HIDE, true),
            chatNotchIdleSec = prefs.getInt(KEY_CHAT_NOTCH_IDLE_SEC, 5),
            chatNotchSide = ChatNotchSide.fromWire(prefs.getString(KEY_CHAT_NOTCH_SIDE, ChatNotchSide.RIGHT.wireValue)),
            chatNotchVertical = ChatNotchVertical.fromWire(prefs.getString(KEY_CHAT_NOTCH_VERTICAL, ChatNotchVertical.CENTER.wireValue)),
            taskCompleteNotifyEnabled = prefs.getBoolean(KEY_TASK_NOTIFY_ENABLED, true),
            enterToSend = prefs.getBoolean(KEY_ENTER_TO_SEND, false),
        )
    }

    fun savePreferences(appPrefs: AppPreferences) {
        prefs.edit()
            .putString(KEY_THEME_MODE, appPrefs.themeMode.wireValue)
            .putBoolean(KEY_DARK_THEME, appPrefs.themeMode == ThemeMode.DARK)
            .putString(KEY_HOME_NAV_MODE, appPrefs.homeNavigationMode.wireValue)
            .putString(KEY_CHAT_FONT_SIZE, appPrefs.chatFontSize.wireValue)
            .putString(KEY_PLAN_BADGE_STYLE, appPrefs.planBadgeStyle.wireValue)
            .putBoolean(KEY_COLLAPSE_THINKING, appPrefs.collapseThinkingByDefault)
            .putBoolean(KEY_COLLAPSE_TOOLS, appPrefs.collapseToolsByDefault)
            .putString(KEY_DEFAULT_TARGET, appPrefs.defaultTargetMode.wireValue)
            .putBoolean(KEY_HAPTIC_FEEDBACK, appPrefs.hapticFeedbackEnabled)
            .putBoolean(KEY_KEEP_AWAKE, appPrefs.keepScreenAwakeInChat)
            .putBoolean(KEY_AUTO_RECONNECT, appPrefs.autoReconnectEnabled)
            .putInt(KEY_USAGE_REFRESH_SEC, appPrefs.usageAutoRefreshSec)
            .putStringSet(KEY_MONITOR_MODULES, appPrefs.visibleMonitorModules.map { it.key }.toSet())
            .putBoolean(KEY_CHAT_NOTCH_ENABLED, appPrefs.chatNotchEnabled)
            .putBoolean(KEY_CHAT_NOTCH_ALWAYS_VISIBLE, appPrefs.chatNotchAlwaysVisible)
            .putBoolean(KEY_CHAT_NOTCH_AUTO_HIDE, appPrefs.chatNotchAutoHide)
            .putInt(KEY_CHAT_NOTCH_IDLE_SEC, appPrefs.chatNotchIdleSec)
            .putString(KEY_CHAT_NOTCH_SIDE, appPrefs.chatNotchSide.wireValue)
            .putString(KEY_CHAT_NOTCH_VERTICAL, appPrefs.chatNotchVertical.wireValue)
            .putBoolean(KEY_TASK_NOTIFY_ENABLED, appPrefs.taskCompleteNotifyEnabled)
            .putBoolean(KEY_ENTER_TO_SEND, appPrefs.enterToSend)
            .apply()
    }

    fun savePairing(baseUrl: String, accessToken: String) {
        prefs.edit()
            .putString(KEY_BASE_URL, baseUrl.trimEnd('/'))
            .putString(KEY_ACCESS_TOKEN, accessToken.trim())
            .putString(KEY_LAST_SERVER, baseUrl.removePrefix("http://").removePrefix("https://").trimEnd('/'))
            .apply()
    }

    fun saveLastServerInput(serverInput: String) {
        prefs.edit()
            .putString(KEY_LAST_SERVER, serverInput.trim())
            .apply()
    }

    fun clearToken() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "agypocket_pairing_v1"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_LAST_SERVER = "last_server"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_HOME_NAV_MODE = "home_navigation_mode"
        private const val KEY_CHAT_FONT_SIZE = "chat_font_size"
        private const val KEY_PLAN_BADGE_STYLE = "plan_badge_style"
        private const val KEY_COLLAPSE_THINKING = "collapse_thinking"
        private const val KEY_COLLAPSE_TOOLS = "collapse_tools"
        private const val KEY_DEFAULT_TARGET = "default_target_mode"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_KEEP_AWAKE = "keep_screen_awake"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_USAGE_REFRESH_SEC = "usage_refresh_sec"
        private const val KEY_MONITOR_MODULES = "monitor_modules"
        private const val KEY_CHAT_NOTCH_ENABLED = "chat_notch_enabled"
        private const val KEY_CHAT_NOTCH_ALWAYS_VISIBLE = "chat_notch_always_visible"
        private const val KEY_CHAT_NOTCH_AUTO_HIDE = "chat_notch_auto_hide"
        private const val KEY_CHAT_NOTCH_IDLE_SEC = "chat_notch_idle_sec"
        private const val KEY_CHAT_NOTCH_SIDE = "chat_notch_side"
        private const val KEY_CHAT_NOTCH_VERTICAL = "chat_notch_vertical"
        private const val KEY_TASK_NOTIFY_ENABLED = "task_notify_enabled"
        private const val KEY_ENTER_TO_SEND = "enter_to_send"
    }
}
