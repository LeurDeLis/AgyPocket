import { AbilityConstant, Configuration, ConfigurationConstant, UIAbility, Want } from '@kit.AbilityKit';
import { window } from '@kit.ArkUI';
import { BusinessError } from '@kit.BasicServicesKit';
import { AppStore } from '../state/AppStore';

export default class EntryAbility extends UIAbility {
  private mainWindow: window.Window | null = null;

  onCreate(_want: Want, _launchParam: AbilityConstant.LaunchParam): void {
    const store = AppStore.getInstance();
    const isDark =
      this.context.config.colorMode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK;
    store.setSystemDark(isDark);
    store.init(this.context).catch((_err: BusinessError) => {
      // initialization failures are handled gracefully inside AppStore
    });
  }

  onConfigurationUpdate(newConfig: Configuration): void {
    const isDark = newConfig.colorMode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK;
    AppStore.getInstance().setSystemDark(isDark);
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    const store = AppStore.getInstance();
    store.init(this.context).catch((_err: BusinessError) => {
      // ignore
    });

    windowStage.loadContent('pages/Index', (loadErr: BusinessError) => {
      if (loadErr && loadErr.code !== 0) {
        return;
      }
      windowStage.getMainWindow().then((win: window.Window) => {
        this.mainWindow = win;
        win.setWindowLayoutFullScreen(true).catch((_e: BusinessError) => {});
        this.syncSafeArea(win);
        this.syncSystemBarStyle(win, store.getState().isDarkTheme());

        win.on('avoidAreaChange', (_data: window.AvoidAreaOptions) => {
          this.syncSafeArea(win);
        });
        win.on('keyboardHeightChange', (heightPx: number) => {
          store.setKeyboardHeight(this.toVp(win, heightPx));
        });
      }).catch((_err: BusinessError) => {});
    });
  }

  onWindowStageDestroy(): void {
    if (this.mainWindow !== null) {
      try {
        this.mainWindow.off('avoidAreaChange');
        this.mainWindow.off('keyboardHeightChange');
      } catch (_err) {
        // ignore
      }
      this.mainWindow = null;
    }
  }

  onDestroy(): void {
    AppStore.getInstance().dispose();
  }

  private toVp(win: window.Window, valuePx: number): number {
    try {
      return win.getUIContext().px2vp(valuePx);
    } catch (_err) {
      return Math.round(valuePx / 3);
    }
  }

  private syncSafeArea(win: window.Window): void {
    try {
      const sysArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_SYSTEM);
      const navArea = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_NAVIGATION_INDICATOR);
      const topVp = this.toVp(win, sysArea.topRect.height);
      const bottomVp = this.toVp(win, navArea.bottomRect.height);
      AppStore.getInstance().setSafeAreaInsets(topVp, bottomVp);
    } catch (_err) {
      // keep fallback safe area insets
    }
  }

  private syncSystemBarStyle(win: window.Window, isDark: boolean): void {
    const props: window.SystemBarProperties = {
      statusBarColor: '#00000000',
      navigationBarColor: '#00000000',
      statusBarContentColor: isDark ? '#F2F3F5' : '#1E1E1E',
      navigationBarContentColor: isDark ? '#F2F3F5' : '#1E1E1E',
    };
    win.setWindowSystemBarProperties(props).catch((_e: BusinessError) => {});
  }
}
