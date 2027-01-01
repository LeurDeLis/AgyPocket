import { common } from '@kit.AbilityKit';
import { preferences } from '@kit.ArkData';
import {
  AppPreferences,
  ChatFontSize,
  ChatNotchSide,
  ChatNotchVertical,
  HomeNavigationMode,
  MonitorModule,
  PlanBadgeStyle,
  SavedPairing,
  TargetMode,
  ThemeMode,
  chatFontSizeFromWire,
  chatNotchSideFromWire,
  chatNotchVerticalFromWire,
  defaultMonitorModules,
  homeNavModeFromWire,
  monitorModuleFromWire,
  planBadgeStyleFromWire,
  targetModeFromWire,
  themeModeFromWire,
} from '../model/Models';
import { PairingUrlParser } from './PairingUrlParser';

const PREFS_NAME = 'agypocket_native_hm_prefs_v1';
const KEY_BASE_URL = 'base_url';
const KEY_ACCESS_TOKEN = 'access_token';
const KEY_LAST_SERVER = 'last_server';
const KEY_HOME_NAV_MODE = 'home_navigation_mode';
const KEY_THEME_MODE = 'theme_mode';
const KEY_CHAT_FONT_SIZE = 'chat_font_size';
const KEY_PLAN_BADGE_STYLE = 'plan_badge_style';
const KEY_COLLAPSE_THINKING = 'collapse_thinking';
const KEY_COLLAPSE_TOOLS = 'collapse_tools';
const KEY_DEFAULT_TARGET = 'default_target_mode';
const KEY_HAPTIC_FEEDBACK = 'haptic_feedback';
const KEY_KEEP_AWAKE = 'keep_screen_awake';
const KEY_AUTO_RECONNECT = 'auto_reconnect';
const KEY_USAGE_REFRESH_SEC = 'usage_refresh_sec';
const KEY_MONITOR_MODULES = 'monitor_modules';
const KEY_CHAT_NOTCH_ENABLED = 'chat_notch_enabled';
const KEY_CHAT_NOTCH_ALWAYS_VISIBLE = 'chat_notch_always_visible';
const KEY_CHAT_NOTCH_AUTO_HIDE = 'chat_notch_auto_hide';
const KEY_CHAT_NOTCH_IDLE_SEC = 'chat_notch_idle_sec';
const KEY_CHAT_NOTCH_SIDE = 'chat_notch_side';
const KEY_CHAT_NOTCH_VERTICAL = 'chat_notch_vertical';
const KEY_TASK_NOTIFY_ENABLED = 'task_notify_enabled';
const KEY_ENTER_TO_SEND = 'enter_to_send';

export class StorageService {
  private prefStore: preferences.Preferences | null = null;

  async init(context: common.UIAbilityContext): Promise<void> {
    if (this.prefStore === null) {
      try {
        this.prefStore = await preferences.getPreferences(context, PREFS_NAME);
      } catch (_err) {
        this.prefStore = null;
      }
    }
  }

  private async getString(key: string, fallback: string): Promise<string> {
    if (this.prefStore === null) {
      return fallback;
    }
    try {
      const val = await this.prefStore.get(key, fallback);
      return typeof val === 'string' ? val : String(val);
    } catch (_err) {
      return fallback;
    }
  }

  private async getBoolean(key: string, fallback: boolean): Promise<boolean> {
    if (this.prefStore === null) {
      return fallback;
    }
    try {
      const val = await this.prefStore.get(key, fallback);
      return typeof val === 'boolean' ? val : fallback;
    } catch (_err) {
      return fallback;
    }
  }

  private async getNumber(key: string, fallback: number): Promise<number> {
    if (this.prefStore === null) {
      return fallback;
    }
    try {
      const val = await this.prefStore.get(key, fallback);
      if (typeof val === 'number' && !isNaN(val)) {
        return val;
      }
      return fallback;
    } catch (_err) {
      return fallback;
    }
  }

  async loadPairing(): Promise<SavedPairing | null> {
    const baseUrl = (await this.getString(KEY_BASE_URL, '')).trim();
    const token = (await this.getString(KEY_ACCESS_TOKEN, '')).trim();
    if (baseUrl.length === 0 || token.length === 0) {
      return null;
    }
    return new SavedPairing(baseUrl, token);
  }

  async savePairing(baseUrl: string, accessToken: string): Promise<void> {
    if (this.prefStore === null) {
      return;
    }
    try {
      const cleanUrl = baseUrl.endsWith('/') ? baseUrl.slice(0, baseUrl.length - 1) : baseUrl;
      await this.prefStore.put(KEY_BASE_URL, cleanUrl);
      await this.prefStore.put(KEY_ACCESS_TOKEN, accessToken.trim());
      await this.prefStore.put(KEY_LAST_SERVER, PairingUrlParser.displayHost(cleanUrl));
      await this.prefStore.flush();
    } catch (_err) {
      // ignore storage write failure
    }
  }

  async clearToken(): Promise<void> {
    if (this.prefStore === null) {
      return;
    }
    try {
      await this.prefStore.delete(KEY_ACCESS_TOKEN);
      await this.prefStore.flush();
    } catch (_err) {
      // ignore if key absent
    }
  }

  async loadLastServerInput(): Promise<string> {
    return (await this.getString(KEY_LAST_SERVER, '')).trim();
  }

  async saveLastServerInput(serverInput: string): Promise<void> {
    if (this.prefStore === null) {
      return;
    }
    try {
      await this.prefStore.put(KEY_LAST_SERVER, serverInput.trim());
      await this.prefStore.flush();
    } catch (_err) {
      // ignore
    }
  }

  async loadPreferences(): Promise<AppPreferences> {
    const p = new AppPreferences();
    if (this.prefStore === null) {
      return p;
    }
    p.homeNavigationMode = homeNavModeFromWire(
      await this.getString(KEY_HOME_NAV_MODE, HomeNavigationMode.DRAWER),
    );
    p.themeMode = themeModeFromWire(
      await this.getString(KEY_THEME_MODE, ThemeMode.LIGHT),
    );
    p.chatFontSize = chatFontSizeFromWire(
      await this.getString(KEY_CHAT_FONT_SIZE, ChatFontSize.MEDIUM),
    );
    p.planBadgeStyle = planBadgeStyleFromWire(
      await this.getString(KEY_PLAN_BADGE_STYLE, PlanBadgeStyle.PRISM),
    );
    p.collapseThinkingByDefault = await this.getBoolean(KEY_COLLAPSE_THINKING, true);
    p.collapseToolsByDefault = await this.getBoolean(KEY_COLLAPSE_TOOLS, true);
    p.defaultTargetMode = targetModeFromWire(
      await this.getString(KEY_DEFAULT_TARGET, TargetMode.CONTINUE),
    );
    p.hapticFeedbackEnabled = await this.getBoolean(KEY_HAPTIC_FEEDBACK, true);
    p.keepScreenAwakeInChat = await this.getBoolean(KEY_KEEP_AWAKE, false);
    p.autoReconnectEnabled = await this.getBoolean(KEY_AUTO_RECONNECT, true);
    p.usageAutoRefreshSec = await this.getNumber(KEY_USAGE_REFRESH_SEC, 15);

    const rawMods = await this.getString(KEY_MONITOR_MODULES, '');
    if (rawMods.trim().length > 0) {
      const tokens = rawMods.split(',');
      const parsed: MonitorModule[] = [];
      for (let i = 0; i < tokens.length; i++) {
        const mod = monitorModuleFromWire(tokens[i]);
        if (mod !== null && parsed.indexOf(mod) < 0) {
          parsed.push(mod);
        }
      }
      p.enabledMonitorModules = parsed.length > 0 ? parsed : defaultMonitorModules();
    } else {
      p.enabledMonitorModules = defaultMonitorModules();
    }

    p.chatNotchEnabled = await this.getBoolean(KEY_CHAT_NOTCH_ENABLED, true);
    p.chatNotchAlwaysVisible = await this.getBoolean(KEY_CHAT_NOTCH_ALWAYS_VISIBLE, true);
    p.chatNotchAutoHide = await this.getBoolean(KEY_CHAT_NOTCH_AUTO_HIDE, true);
    p.chatNotchIdleSec = await this.getNumber(KEY_CHAT_NOTCH_IDLE_SEC, 5);
    p.chatNotchSide = chatNotchSideFromWire(
      await this.getString(KEY_CHAT_NOTCH_SIDE, ChatNotchSide.RIGHT),
    );
    p.chatNotchVertical = chatNotchVerticalFromWire(
      await this.getString(KEY_CHAT_NOTCH_VERTICAL, ChatNotchVertical.CENTER),
    );
    p.taskCompleteNotifyEnabled = await this.getBoolean(KEY_TASK_NOTIFY_ENABLED, true);
    p.enterToSend = await this.getBoolean(KEY_ENTER_TO_SEND, false);
    return p;
  }

  async savePreferences(p: AppPreferences): Promise<void> {
    if (this.prefStore === null) {
      return;
    }
    try {
      const modWireParts: string[] = [];
      for (let i = 0; i < p.enabledMonitorModules.length; i++) {
        modWireParts.push(String(p.enabledMonitorModules[i]));
      }
      await this.prefStore.put(KEY_HOME_NAV_MODE, String(p.homeNavigationMode));
      await this.prefStore.put(KEY_THEME_MODE, String(p.themeMode));
      await this.prefStore.put(KEY_CHAT_FONT_SIZE, String(p.chatFontSize));
      await this.prefStore.put(KEY_PLAN_BADGE_STYLE, String(p.planBadgeStyle));
      await this.prefStore.put(KEY_COLLAPSE_THINKING, p.collapseThinkingByDefault);
      await this.prefStore.put(KEY_COLLAPSE_TOOLS, p.collapseToolsByDefault);
      await this.prefStore.put(KEY_DEFAULT_TARGET, String(p.defaultTargetMode));
      await this.prefStore.put(KEY_HAPTIC_FEEDBACK, p.hapticFeedbackEnabled);
      await this.prefStore.put(KEY_KEEP_AWAKE, p.keepScreenAwakeInChat);
      await this.prefStore.put(KEY_AUTO_RECONNECT, p.autoReconnectEnabled);
      await this.prefStore.put(KEY_USAGE_REFRESH_SEC, p.usageAutoRefreshSec);
      await this.prefStore.put(KEY_MONITOR_MODULES, modWireParts.join(','));
      await this.prefStore.put(KEY_CHAT_NOTCH_ENABLED, p.chatNotchEnabled);
      await this.prefStore.put(KEY_CHAT_NOTCH_ALWAYS_VISIBLE, p.chatNotchAlwaysVisible);
      await this.prefStore.put(KEY_CHAT_NOTCH_AUTO_HIDE, p.chatNotchAutoHide);
      await this.prefStore.put(KEY_CHAT_NOTCH_IDLE_SEC, p.chatNotchIdleSec);
      await this.prefStore.put(KEY_CHAT_NOTCH_SIDE, String(p.chatNotchSide));
      await this.prefStore.put(KEY_CHAT_NOTCH_VERTICAL, String(p.chatNotchVertical));
      await this.prefStore.put(KEY_TASK_NOTIFY_ENABLED, p.taskCompleteNotifyEnabled);
      await this.prefStore.put(KEY_ENTER_TO_SEND, p.enterToSend);
      await this.prefStore.flush();
    } catch (_err) {
      // ignore storage write failure
    }
  }
}
