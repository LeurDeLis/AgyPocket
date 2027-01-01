import { NavModePreviewCards } from '../components/NavModePreviewCards';
import {
  SegmentOption,
  WorkBuddyCircleButton,
  WorkBuddyEmeraldDot,
  WorkBuddyProjectAvatar,
  WorkBuddySegmentedControl,
  WorkBuddyTopFadeBackdrop,
} from '../components/WorkBuddyCommon';
import {
  AppBuildMeta,
  AppPreferences,
  ChatFontSize,
  ChatNotchSide,
  ChatNotchVertical,
  HomeNavigationMode,
  PlanBadgeStyle,
  TargetMode,
  ThemeMode,
  chatFontBodyFp,
  chatFontSizeLabel,
  planBadgeStyleLabel,
  themeModeLabel,
} from '../model/Models';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

class BadgeStyleCardSpec {
  style: PlanBadgeStyle = PlanBadgeStyle.PRISM;
  label: string = '';
  subtitle: string = '';
  c0: string = '#2563EB';
  c1: string = '#7C3AED';
  c2: string = '#EC4899';
  c3: string = '#F59E0B';

  constructor(
    style: PlanBadgeStyle,
    label: string,
    subtitle: string,
    c0: string,
    c1: string,
    c2: string,
    c3: string,
  ) {
    this.style = style;
    this.label = label;
    this.subtitle = subtitle;
    this.c0 = c0;
    this.c1 = c1;
    this.c2 = c2;
    this.c3 = c3;
  }
}

const THEME_OPTIONS: SegmentOption[] = [
  new SegmentOption(ThemeMode.LIGHT, themeModeLabel(ThemeMode.LIGHT)),
  new SegmentOption(ThemeMode.DARK, themeModeLabel(ThemeMode.DARK)),
  new SegmentOption(ThemeMode.SYSTEM, themeModeLabel(ThemeMode.SYSTEM)),
];

const FONT_SIZE_OPTIONS: SegmentOption[] = [
  new SegmentOption(ChatFontSize.SMALL, chatFontSizeLabel(ChatFontSize.SMALL)),
  new SegmentOption(ChatFontSize.MEDIUM, chatFontSizeLabel(ChatFontSize.MEDIUM)),
  new SegmentOption(ChatFontSize.LARGE, chatFontSizeLabel(ChatFontSize.LARGE)),
];

const TARGET_MODE_OPTIONS: SegmentOption[] = [
  new SegmentOption(TargetMode.CONTINUE, '接力续写'),
  new SegmentOption(TargetMode.CURRENT, '电脑当前'),
  new SegmentOption(TargetMode.NEW, '新建'),
];

const NOTCH_IDLE_OPTIONS: SegmentOption[] = [
  new SegmentOption('5', '5秒'),
  new SegmentOption('10', '10秒'),
  new SegmentOption('20', '20秒'),
];

const NOTCH_SIDE_OPTIONS: SegmentOption[] = [
  new SegmentOption(ChatNotchSide.LEFT, '左侧'),
  new SegmentOption(ChatNotchSide.RIGHT, '右侧'),
];

const NOTCH_VERTICAL_OPTIONS: SegmentOption[] = [
  new SegmentOption(ChatNotchVertical.TOP, '偏上'),
  new SegmentOption(ChatNotchVertical.CENTER, '居中'),
  new SegmentOption(ChatNotchVertical.BOTTOM, '偏下'),
];

const USAGE_REFRESH_OPTIONS: SegmentOption[] = [
  new SegmentOption('0', '手动'),
  new SegmentOption('15', '15秒'),
  new SegmentOption('30', '30秒'),
];

const BADGE_SPECS_ROW1: BadgeStyleCardSpec[] = [
  new BadgeStyleCardSpec(
    PlanBadgeStyle.PRISM,
    planBadgeStyleLabel(PlanBadgeStyle.PRISM),
    '白底虹彩流光',
    '#2563EB',
    '#7C3AED',
    '#EC4899',
    '#F59E0B',
  ),
  new BadgeStyleCardSpec(
    PlanBadgeStyle.AURORA,
    planBadgeStyleLabel(PlanBadgeStyle.AURORA),
    '青紫极光微晕',
    '#0D9488',
    '#0EA5E9',
    '#3B82F6',
    '#8B5CF6',
  ),
];

const BADGE_SPECS_ROW2: BadgeStyleCardSpec[] = [
  new BadgeStyleCardSpec(
    PlanBadgeStyle.GOLD,
    planBadgeStyleLabel(PlanBadgeStyle.GOLD),
    '珍珠暖金光泽',
    '#B45309',
    '#EA580C',
    '#DB2777',
    '#D97706',
  ),
  new BadgeStyleCardSpec(
    PlanBadgeStyle.CUTOUT,
    planBadgeStyleLabel(PlanBadgeStyle.CUTOUT),
    '无框悬浮彩字',
    '#2563EB',
    '#9333EA',
    '#EC4899',
    '#F59E0B',
  ),
];

/**
 * Reactive ArkUI V1 segmented setting row (uses @Prop so dynamic hint/selectedValue always refresh).
 */
@Component
struct SettingsSegmentedRow {
  @ObjectLink colors: WorkBuddyColors;
  @Prop title: string = '';
  @Prop hint: string = '';
  @Prop selectedValue: string = '';
  options: SegmentOption[] = [];
  onSelect: (val: string) => void = () => {};

  build() {
    Column({ space: 9 }) {
      Row({ space: 8 }) {
        Text(this.title)
          .fontSize(14.5)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        Text(this.hint)
          .fontSize(11.5)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      WorkBuddySegmentedControl({
        colors: this.colors,
        options: this.options,
        selectedValue: this.selectedValue,
        onSelect: (val: string) => {
          this.onSelect(val);
        },
      })
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 13, bottom: 14 })
  }
}

/**
 * Reactive ArkUI V1 WorkBuddy Emerald Switch row (uses @Prop checked so Toggle always refreshes).
 */
@Component
struct SettingsSwitchRow {
  @ObjectLink colors: WorkBuddyColors;
  @Prop title: string = '';
  @Prop subtitle: string = '';
  @Prop checked: boolean = false;
  onChange: (nextVal: boolean) => void = () => {};

  build() {
    Row({ space: 12 }) {
      Column({ space: 2 }) {
        Text(this.title)
          .fontSize(14)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.colors.inkPrimary)
          .width('100%')
        Text(this.subtitle)
          .fontSize(11.5)
          .lineHeight(16)
          .fontColor(this.colors.inkSecondary)
          .width('100%')
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)
      .onClick(() => {
        this.onChange(!this.checked);
      })

      Toggle({ type: ToggleType.Switch, isOn: this.checked })
        .selectedColor(this.colors.emerald)
        .switchPointColor('#FFFFFF')
        .onChange((isOn: boolean) => {
          if (isOn !== this.checked) {
            this.onChange(isOn);
          }
        })
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 11, bottom: 11 })
    .alignItems(VerticalAlign.Center)
  }
}

/**
 * WorkBuddy Plan-A Companion & Settings View (Tab 2) — HarmonyOS NEXT Compliant.
 * Stable Phase 2 props signature: { uiState, colors, store }.
 */
@Component
export struct SettingsView {
  @ObjectLink uiState: AppUiState;
  @ObjectLink colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();

  @State private advancedExpanded: boolean = false;
  @State private rescanPressed: boolean = false;
  @State private disconnectPressed: boolean = false;
  @State private queueStripPressed: boolean = false;
  @State private updateBtnPressed: boolean = false;

  private getPluginVersion(): string {
    if (this.uiState.bridgeStatus !== null && this.uiState.bridgeStatus.version.trim().length > 0) {
      return this.uiState.bridgeStatus.version.trim();
    }
    return '1.2.0';
  }

  private getThemeHint(): string {
    const m = this.uiState.preferences.themeMode;
    if (m === ThemeMode.DARK) {
      return '墨石深色';
    }
    if (m === ThemeMode.SYSTEM) {
      return '跟随系统';
    }
    return '浅色陶瓷';
  }

  private getBottomClearanceVp(): number {
    const dynamicClearance = this.uiState.getNavBarClearanceVp() + 26;
    return dynamicClearance > 108 ? dynamicClearance : 108;
  }

  private toggleAdvancedSection(): void {
    try {
      this.getUIContext().animateTo(
        {
          duration: WorkBuddyMotion.NORMAL_MS,
          curve: Curve.FastOutSlowIn,
        },
        () => {
          this.advancedExpanded = !this.advancedExpanded;
        },
      );
    } catch (_err) {
      this.advancedExpanded = !this.advancedExpanded;
    }
  }

  @Builder
  private SectionHeading(title: string) {
    Text(title)
      .fontSize(12)
      .fontWeight(600)
      .fontColor(this.colors.inkSecondary)
      .width('100%')
      .padding({ left: 6, right: 6 })
  }

  @Builder
  private AdvSubhead(title: string) {
    Text(title)
      .fontSize(11)
      .fontWeight(600)
      .fontColor(this.colors.inkTertiary)
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 4 })
  }

  @Builder
  private InnerDivider() {
    Row() {
      Column()
        .width('100%')
        .height(1)
        .backgroundColor(this.colors.hairline)
    }
    .width('100%')
    .padding({ left: 16, right: 16 })
  }

  @Builder
  private PlanBadgeStyleTile(spec: BadgeStyleCardSpec) {
    Row({ space: 8 }) {
      if (spec.style === PlanBadgeStyle.CUTOUT) {
        Stack({ alignContent: Alignment.Center }) {
          Column()
            .width(12)
            .height(6)
            .borderRadius(WorkBuddyRadii.PILL)
            .linearGradient({
              direction: GradientDirection.Right,
              colors: [
                [spec.c0, 0.0],
                [spec.c1, 0.35],
                [spec.c2, 0.68],
                [spec.c3, 1.0],
              ],
            })
        }
        .width(24)
        .height(16)
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.colors.muted)
      } else {
        Stack({ alignContent: Alignment.Center }) {
          Column()
            .width('100%')
            .height('100%')
            .borderRadius(WorkBuddyRadii.PILL)
            .linearGradient({
              direction: GradientDirection.Right,
              colors: [
                [spec.c0, 0.0],
                [spec.c1, 0.35],
                [spec.c2, 0.68],
                [spec.c3, 1.0],
              ],
            })
          Stack({ alignContent: Alignment.Center }) {
            Column()
              .width(12)
              .height(4)
              .borderRadius(WorkBuddyRadii.PILL)
              .linearGradient({
                direction: GradientDirection.Right,
                colors: [
                  [spec.c0, 0.0],
                  [spec.c1, 0.35],
                  [spec.c2, 0.68],
                  [spec.c3, 1.0],
                ],
              })
          }
          .width(21)
          .height(13)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(this.colors.surface)
        }
        .width(24)
        .height(16)
      }

      Column({ space: 1 }) {
        Text(spec.label)
          .fontSize(12.5)
          .fontWeight(this.uiState.preferences.planBadgeStyle === spec.style ? 600 : FontWeight.Medium)
          .fontColor(
            this.uiState.preferences.planBadgeStyle === spec.style
              ? this.colors.inkPrimary
              : this.colors.inkSecondary,
          )
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(spec.subtitle)
          .fontSize(10.5)
          .fontColor(this.colors.inkTertiary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)

      if (this.uiState.preferences.planBadgeStyle === spec.style) {
        Stack({ alignContent: Alignment.Center }) {
          SymbolGlyph($r('sys.symbol.checkmark'))
            .fontSize(9)
            .fontColor(['#FFFFFF'])
            .fontWeight(FontWeight.Bold)
        }
        .width(16)
        .height(16)
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.colors.emerald)
      }
    }
    .layoutWeight(1)
    .padding({ left: 10, right: 10, top: 9, bottom: 9 })
    .borderRadius(13)
    .backgroundColor(
      this.uiState.preferences.planBadgeStyle === spec.style
        ? this.colors.surface
        : this.colors.canvas,
    )
    .border({
      width: this.uiState.preferences.planBadgeStyle === spec.style ? 1.6 : 1,
      color:
        this.uiState.preferences.planBadgeStyle === spec.style
          ? this.colors.inkPrimary
          : this.colors.subtleBorder,
    })
    .alignItems(VerticalAlign.Center)
    .animation({ duration: 180, curve: Curve.EaseOut })
    .onClick(() => {
      this.store.setPlanBadgeStyle(spec.style);
    })
  }

  @Builder
  private CompanionHeroCard() {
    Column({ space: 0 }) {
      Row({ space: 13 }) {
        WorkBuddyProjectAvatar({
          colors: this.colors,
          avatarSize: 50,
          symbolRes: $r('sys.symbol.computer'),
          isRunning: this.uiState.wsConnected,
          dotAtTopRight: false,
          dotBorderColor: this.colors.surface,
        })

        Column({ space: 4 }) {
          // Flex wrap prevents narrow-screen overflow when host + planTier badge coexist
          Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
            Text(this.uiState.getDisplayServerHost())
              .fontSize(16.5)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .margin({ right: 7, bottom: 2 })

            if (this.uiState.getPlanTierLabel().length > 0) {
              Text(`${this.uiState.getPlanTierLabel()} 只读`)
                .fontSize(10.5)
                .fontWeight(600)
                .fontColor(this.colors.inkSecondary)
                .backgroundColor(this.colors.muted)
                .borderRadius(WorkBuddyRadii.PILL)
                .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                .maxLines(1)
                .margin({ bottom: 2 })
            }
          }
          .width('100%')

          Row({ space: 5 }) {
            WorkBuddyEmeraldDot({
              colors: this.colors,
              active: this.uiState.wsConnected,
              pulse: false,
              dotSize: 6.5,
            })
            Text(
              `${this.uiState.getStatusLabel()} · 插件 v${this.getPluginVersion()} · 客户端 v${AppBuildMeta.VERSION_NAME}`,
            )
              .fontSize(12)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      Column()
        .width('100%')
        .height(1)
        .backgroundColor(this.colors.hairline)
        .margin({ top: 13, bottom: 12 })

      Row({ space: 9 }) {
        // Pure ink-black "重扫配对" pill
        Row({ space: 6 }) {
          SymbolGlyph($r('sys.symbol.qrcode'))
            .fontSize(15.5)
            .fontColor([this.colors.btnPrimaryInk])
            .fontWeight(FontWeight.Medium)
          Text('重扫配对')
            .fontSize(13)
            .fontWeight(600)
            .fontColor(this.colors.btnPrimaryInk)
            .maxLines(1)
        }
        .layoutWeight(12)
        .height(38)
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.colors.btnPrimaryBg)
        .justifyContent(FlexAlign.Center)
        .alignItems(VerticalAlign.Center)
        .scale({ x: this.rescanPressed ? 0.96 : 1, y: this.rescanPressed ? 0.96 : 1 })
        .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
        .onTouch((ev: TouchEvent) => {
          if (ev.type === TouchType.Down) {
            this.rescanPressed = true;
          } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
            this.rescanPressed = false;
          }
        })
        .onClick(() => {
          this.store.connectWithQr();
        })

        // Soft danger "断开" pill
        Row({ space: 5 }) {
          SymbolGlyph($r('sys.symbol.xmark'))
            .fontSize(13.5)
            .fontColor([this.colors.dangerRed])
            .fontWeight(FontWeight.Bold)
          Text('断开')
            .fontSize(13)
            .fontWeight(600)
            .fontColor(this.colors.dangerRed)
            .maxLines(1)
        }
        .layoutWeight(9)
        .height(38)
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.colors.dangerRedSoft)
        .justifyContent(FlexAlign.Center)
        .alignItems(VerticalAlign.Center)
        .scale({ x: this.disconnectPressed ? 0.96 : 1, y: this.disconnectPressed ? 0.96 : 1 })
        .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
        .onTouch((ev: TouchEvent) => {
          if (ev.type === TouchType.Down) {
            this.disconnectPressed = true;
          } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
            this.disconnectPressed = false;
          }
        })
        .onClick(() => {
          this.store.disconnectPairing();
        })
      }
      .width('100%')
    }
    .width('100%')
    .padding({ left: 16, right: 16, top: 16, bottom: 14 })
    .borderRadius(WorkBuddyRadii.CARD_LARGE)
    .backgroundColor(this.colors.surface)
    .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
    )
  }

  @Builder
  private QueueStatusStripCard() {
    Row({ space: 9 }) {
      WorkBuddyEmeraldDot({
        colors: this.colors,
        active: this.uiState.wsConnected,
        pulse: false,
        dotSize: 7,
      })

      Column({ space: 2 }) {
        Text('连接与送达队列（只读）')
          .fontSize(13.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(
          `${this.uiState.getConnectedClientsCount()} 台客户端在线 · 送达队列 ${this.uiState.getPendingQueueCount()} · ${this.uiState.getWaitUntilDesktopIdle() ? '自动防误注开启' : '自由注入'}`,
        )
          .fontSize(11.5)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)

      SymbolGlyph($r('sys.symbol.chevron_right'))
        .fontSize(15)
        .fontColor([this.colors.inkSecondary])
        .fontWeight(FontWeight.Medium)
    }
    .width('100%')
    .padding({ left: 14, right: 14, top: 12, bottom: 12 })
    .borderRadius(16)
    .backgroundColor(this.colors.surface)
    .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 8, color: this.colors.shadowCard, offsetX: 0, offsetY: 1.5 },
    )
    .alignItems(VerticalAlign.Center)
    .scale({ x: this.queueStripPressed ? 0.985 : 1, y: this.queueStripPressed ? 0.985 : 1 })
    .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
    .onTouch((ev: TouchEvent) => {
      if (ev.type === TouchType.Down) {
        this.queueStripPressed = true;
      } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
        this.queueStripPressed = false;
      }
    })
    .onClick(() => {
      this.store.openQueueSheet();
    })
  }

  @Builder
  private HarmonyComplianceUpdateCard() {
    Column({ space: 0 }) {
      Row({ space: 11 }) {
        Stack({ alignContent: Alignment.Center }) {
          SymbolGlyph($r('sys.symbol.arrow_up'))
            .fontSize(16)
            .fontColor([this.colors.emerald])
            .fontWeight(FontWeight.Bold)
        }
        .width(34)
        .height(34)
        .borderRadius(10)
        .backgroundColor(this.colors.emeraldSoft)

        Column({ space: 2 }) {
          Text(`AgyPocket v${AppBuildMeta.VERSION_NAME} (HarmonyOS NEXT)`)
            .fontSize(14.5)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
          Text(`${AppBuildMeta.PLATFORM_LABEL} · #${AppBuildMeta.VERSION_CODE} · ${this.uiState.deviceModel}`)
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 14, bottom: 13 })
      .alignItems(VerticalAlign.Center)

      this.InnerDivider()

      Column({ space: 10 }) {
        // AppGallery compliant update check action button (strictly NO APK/HAP sideloading)
        Row({ space: 8 }) {
          if (this.uiState.isCheckingAppUpdate) {
            LoadingProgress()
              .width(16)
              .height(16)
              .color(this.colors.inkPrimary)
            Text('正在连接华为应用市场检查版本…')
              .fontSize(13)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
          } else {
            SymbolGlyph($r('sys.symbol.arrow_clockwise'))
              .fontSize(14.5)
              .fontColor([this.colors.inkPrimary])
              .fontWeight(FontWeight.Medium)
            Text('前往应用市场检查更新')
              .fontSize(13)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
          }
        }
        .width('100%')
        .height(40)
        .borderRadius(12)
        .backgroundColor(this.colors.muted)
        .justifyContent(FlexAlign.Center)
        .alignItems(VerticalAlign.Center)
        .opacity(this.uiState.isCheckingAppUpdate ? 0.72 : 1)
        .scale({ x: this.updateBtnPressed ? 0.98 : 1, y: this.updateBtnPressed ? 0.98 : 1 })
        .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
        .onTouch((ev: TouchEvent) => {
          if (this.uiState.isCheckingAppUpdate) {
            return;
          }
          if (ev.type === TouchType.Down) {
            this.updateBtnPressed = true;
          } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
            this.updateBtnPressed = false;
          }
        })
        .onClick(() => {
          if (!this.uiState.isCheckingAppUpdate) {
            this.store.checkAppGalleryUpdate();
          }
        })

        if (this.uiState.appUpdateStatusMessage.length > 0) {
          Text(this.uiState.appUpdateStatusMessage)
            .fontSize(11.5)
            .lineHeight(16)
            .fontColor(this.colors.inkSecondary)
            .width('100%')
        }

        // HarmonyOS NEXT Store-only compliance footnote
        Row({ space: 7 }) {
          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph($r('sys.symbol.checkmark'))
              .fontSize(10)
              .fontColor([this.colors.emerald])
              .fontWeight(FontWeight.Bold)
          }
          .width(18)
          .height(18)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(this.colors.emeraldSoft)
          .margin({ top: 1 })

          Text(AppBuildMeta.STORE_COMPLIANCE_NOTE)
            .fontSize(11.5)
            .lineHeight(16)
            .fontColor(this.colors.inkSecondary)
            .layoutWeight(1)
        }
        .width('100%')
        .padding({ left: 10, right: 10, top: 8, bottom: 8 })
        .borderRadius(11)
        .backgroundColor(this.colors.canvas)
        .border({ width: 1, color: this.colors.subtleBorder })
        .alignItems(VerticalAlign.Top)
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 14 })
    }
    .width('100%')
    .borderRadius(WorkBuddyRadii.CARD)
    .backgroundColor(this.colors.surface)
    .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 8, color: this.colors.shadowCard, offsetX: 0, offsetY: 1.5 },
    )
  }

  @Builder
  private AdvancedParametersCard() {
    Column({ space: 0 }) {
      // Accordion header
      Row({ space: 12 }) {
        Stack({ alignContent: Alignment.Center }) {
          SymbolGlyph($r('sys.symbol.gearshape'))
            .fontSize(16.5)
            .fontColor([this.colors.inkPrimary])
            .fontWeight(FontWeight.Medium)
        }
        .width(32)
        .height(32)
        .borderRadius(10)
        .backgroundColor(this.colors.muted)

        Column({ space: 2 }) {
          Text('进阶参数')
            .fontSize(15)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
          Text('态势胶囊/刘海 · 折叠偏好 · 交互通知 · 重连与缓存')
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)

        SymbolGlyph($r('sys.symbol.chevron_down'))
          .fontSize(15)
          .fontColor([this.colors.inkSecondary])
          .fontWeight(FontWeight.Medium)
          .rotate({ angle: this.advancedExpanded ? 180 : 0 })
          .animation({ duration: 220, curve: Curve.FastOutSlowIn })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 15, bottom: 15 })
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        this.toggleAdvancedSection();
      })

      if (this.advancedExpanded) {
        Column({ space: 0 }) {
          Column()
            .width('100%')
            .height(1)
            .backgroundColor(this.colors.hairline)

          // Group A: Chat Telemetry Capsule / Side Notch
          this.AdvSubhead('聊天顶栏态势胶囊与侧边刘海')
          SettingsSwitchRow({
            colors: this.colors,
            title: '显示聊天态势胶囊 / 侧边刘海',
            subtitle: '实时显示当前会话上下文占用、首字延迟、生成速率与缓存命中率',
            checked: this.uiState.preferences.chatNotchEnabled,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.chatNotchEnabled = nextVal;
              });
            },
          })

          if (this.uiState.preferences.chatNotchEnabled) {
            this.InnerDivider()
            SettingsSwitchRow({
              colors: this.colors,
              title: '默认常驻展开',
              subtitle: '开启时进入会话即完整显示速率与上下文 %；关闭后默认收起为极窄态',
              checked: this.uiState.preferences.chatNotchAlwaysVisible,
              onChange: (nextVal: boolean) => {
                this.store.updatePrefs((p: AppPreferences) => {
                  p.chatNotchAlwaysVisible = nextVal;
                });
              },
            })
            this.InnerDivider()
            SettingsSwitchRow({
              colors: this.colors,
              title: '闲置自动淡化收起',
              subtitle: '无新输出一段时间后降低透明度或贴边收起，减少阅读干扰',
              checked: this.uiState.preferences.chatNotchAutoHide,
              onChange: (nextVal: boolean) => {
                this.store.updatePrefs((p: AppPreferences) => {
                  p.chatNotchAutoHide = nextVal;
                });
              },
            })

            if (this.uiState.preferences.chatNotchAutoHide) {
              this.InnerDivider()
              SettingsSegmentedRow({
                colors: this.colors,
                title: '闲置收起时长',
                hint: '无操作后',
                options: NOTCH_IDLE_OPTIONS,
                selectedValue: String(this.uiState.preferences.chatNotchIdleSec),
                onSelect: (val: string) => {
                  const sec = Number(val);
                  if (!isNaN(sec)) {
                    this.store.updatePrefs((p: AppPreferences) => {
                      p.chatNotchIdleSec = sec;
                    });
                  }
                },
              })
            }

            this.InnerDivider()
            Column({ space: 9 }) {
              Row({ space: 8 }) {
                Text('停靠侧边 / 上下位置')
                  .fontSize(14)
                  .fontWeight(FontWeight.Medium)
                  .fontColor(this.colors.inkPrimary)
                  .layoutWeight(1)
                Text('兼容侧边刘海偏好')
                  .fontSize(11.5)
                  .fontColor(this.colors.inkSecondary)
              }
              .width('100%')

              Row({ space: 8 }) {
                Column() {
                  WorkBuddySegmentedControl({
                    colors: this.colors,
                    options: NOTCH_SIDE_OPTIONS,
                    selectedValue: String(this.uiState.preferences.chatNotchSide),
                    onSelect: (val: string) => {
                      const side = val === ChatNotchSide.LEFT ? ChatNotchSide.LEFT : ChatNotchSide.RIGHT;
                      this.store.updatePrefs((p: AppPreferences) => {
                        p.chatNotchSide = side;
                      });
                    },
                  })
                }
                .layoutWeight(10)

                Column() {
                  WorkBuddySegmentedControl({
                    colors: this.colors,
                    options: NOTCH_VERTICAL_OPTIONS,
                    selectedValue: String(this.uiState.preferences.chatNotchVertical),
                    onSelect: (val: string) => {
                      let vert = ChatNotchVertical.CENTER;
                      if (val === ChatNotchVertical.TOP) {
                        vert = ChatNotchVertical.TOP;
                      } else if (val === ChatNotchVertical.BOTTOM) {
                        vert = ChatNotchVertical.BOTTOM;
                      }
                      this.store.updatePrefs((p: AppPreferences) => {
                        p.chatNotchVertical = vert;
                      });
                    },
                  })
                }
                .layoutWeight(13)
              }
              .width('100%')
            }
            .width('100%')
            .padding({ left: 16, right: 16, top: 12, bottom: 13 })
          }

          // Group B: Reading & Folding
          this.InnerDivider()
          this.AdvSubhead('阅读折叠偏好')
          SettingsSwitchRow({
            colors: this.colors,
            title: '默认折叠 AI 思考过程',
            subtitle: '保持对话界面整洁，需要时手动展开查看推理过程',
            checked: this.uiState.preferences.collapseThinkingByDefault,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.collapseThinkingByDefault = nextVal;
              });
            },
          })
          this.InnerDivider()
          SettingsSwitchRow({
            colors: this.colors,
            title: '默认折叠工具调用明细',
            subtitle: '折叠文件读取、命令执行等步骤列表，优先显示阶段摘要',
            checked: this.uiState.preferences.collapseToolsByDefault,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.collapseToolsByDefault = nextVal;
              });
            },
          })

          // Group C: Sending, Notification & Interaction
          this.InnerDivider()
          this.AdvSubhead('发送、通知与交互')
          SettingsSwitchRow({
            colors: this.colors,
            title: '回车键发送消息',
            subtitle: '开启后按输入法回车直接发送；关闭时回车仅换行，需点击发送按钮',
            checked: this.uiState.preferences.enterToSend,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.enterToSend = nextVal;
              });
            },
          })
          this.InnerDivider()
          SettingsSwitchRow({
            colors: this.colors,
            title: '任务完成通知弹窗',
            subtitle: '电脑端任务执行完成后触发鸿蒙系统通知与应用内顶部浮窗',
            checked: this.uiState.preferences.taskCompleteNotifyEnabled,
            onChange: (nextVal: boolean) => {
              this.store.setTaskCompleteNotifyEnabled(nextVal);
            },
          })
          this.InnerDivider()
          SettingsSwitchRow({
            colors: this.colors,
            title: '消息发送震动反馈',
            subtitle: '发送送达或切换关键状态时给予轻触觉反馈',
            checked: this.uiState.preferences.hapticFeedbackEnabled,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.hapticFeedbackEnabled = nextVal;
              });
            },
          })
          this.InnerDivider()
          SettingsSwitchRow({
            colors: this.colors,
            title: '聊天页保持屏幕常亮',
            subtitle: '盯看长任务输出时不自动息屏',
            checked: this.uiState.preferences.keepScreenAwakeInChat,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.keepScreenAwakeInChat = nextVal;
              });
            },
          })

          // Group D: Connection & Maintenance
          this.InnerDivider()
          this.AdvSubhead('连接与维护')
          SettingsSwitchRow({
            colors: this.colors,
            title: '局域网断线自动重连',
            subtitle: '切回前台或 Wi-Fi 抖动时自动指数退避恢复 WebSocket',
            checked: this.uiState.preferences.autoReconnectEnabled,
            onChange: (nextVal: boolean) => {
              this.store.updatePrefs((p: AppPreferences) => {
                p.autoReconnectEnabled = nextVal;
              });
            },
          })
          this.InnerDivider()
          SettingsSegmentedRow({
            colors: this.colors,
            title: '监控自动刷新频率',
            hint: 'WebSocket 补充轮询',
            options: USAGE_REFRESH_OPTIONS,
            selectedValue: String(this.uiState.preferences.usageAutoRefreshSec),
            onSelect: (val: string) => {
              const sec = Number(val);
              if (!isNaN(sec)) {
                this.store.updatePrefs((p: AppPreferences) => {
                  p.usageAutoRefreshSec = sec;
                });
              }
            },
          })
          this.InnerDivider()
          Row({ space: 10 }) {
            Column({ space: 2 }) {
              Text('清理本地图片缓存')
                .fontSize(14)
                .fontWeight(FontWeight.Medium)
                .fontColor(this.colors.inkPrimary)
              Text(`当前已缓存 ${this.uiState.imageCacheSizeLabel}`)
                .fontSize(11.5)
                .fontColor(this.colors.inkSecondary)
            }
            .layoutWeight(1)
            .alignItems(HorizontalAlign.Start)

            Row({ space: 5 }) {
              SymbolGlyph($r('sys.symbol.trash'))
                .fontSize(13)
                .fontColor([this.colors.inkPrimary])
                .fontWeight(FontWeight.Medium)
              Text('清理')
                .fontSize(12)
                .fontWeight(600)
                .fontColor(this.colors.inkPrimary)
                .maxLines(1)
            }
            .padding({ left: 12, right: 12, top: 7, bottom: 7 })
            .borderRadius(10)
            .backgroundColor(this.colors.muted)
            .alignItems(VerticalAlign.Center)
            .onClick(() => {
              this.store.clearImageCache();
            })
          }
          .width('100%')
          .padding({ left: 16, right: 16, top: 13, bottom: 14 })
          .alignItems(VerticalAlign.Center)
        }
        .width('100%')
      }
    }
    .width('100%')
    .borderRadius(WorkBuddyRadii.CARD)
    .backgroundColor(this.colors.surface)
    .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 8, color: this.colors.shadowCard, offsetX: 0, offsetY: 1.5 },
    )
  }

  build() {
    Stack({ alignContent: Alignment.Top }) {
      // Main scrollable Companion & Settings body
      Scroll() {
        Column({ space: 14 }) {
          // 1. Desktop Companion Hero Card
          this.CompanionHeroCard()

          // 2. Single-row Read-only Delivery Queue & Safety Strip
          this.QueueStatusStripCard()

          // 3. Prominent 60fps Dual-Mode Navigation Visual Preview Picker
          NavModePreviewCards({
            colors: this.colors,
            currentMode: this.uiState.preferences.homeNavigationMode,
            onSelectMode: (mode: HomeNavigationMode) => {
              this.store.setHomeNavigationMode(mode);
            },
            onTryNow: () => {
              this.store.goToHomeTab();
            },
          })

          // 4. High-Frequency Settings Ceramic White Card
          Column({ space: 8 }) {
            this.SectionHeading('外观与常用偏好')
            Column({ space: 0 }) {
              SettingsSegmentedRow({
                colors: this.colors,
                title: '外观主题',
                hint: this.getThemeHint(),
                options: THEME_OPTIONS,
                selectedValue: String(this.uiState.preferences.themeMode),
                onSelect: (val: string) => {
                  if (val === ThemeMode.DARK) {
                    this.store.setThemeMode(ThemeMode.DARK);
                  } else if (val === ThemeMode.SYSTEM) {
                    this.store.setThemeMode(ThemeMode.SYSTEM);
                  } else {
                    this.store.setThemeMode(ThemeMode.LIGHT);
                  }
                },
              })

              this.InnerDivider()

              SettingsSegmentedRow({
                colors: this.colors,
                title: '聊天字号',
                hint: `${chatFontSizeLabel(this.uiState.preferences.chatFontSize)} · ${chatFontBodyFp(this.uiState.preferences.chatFontSize).toFixed(1)}fp`,
                options: FONT_SIZE_OPTIONS,
                selectedValue: String(this.uiState.preferences.chatFontSize),
                onSelect: (val: string) => {
                  if (val === ChatFontSize.SMALL) {
                    this.store.setChatFontSize(ChatFontSize.SMALL);
                  } else if (val === ChatFontSize.LARGE) {
                    this.store.setChatFontSize(ChatFontSize.LARGE);
                  } else {
                    this.store.setChatFontSize(ChatFontSize.MEDIUM);
                  }
                },
              })

              this.InnerDivider()

              // 4-Style Plan Badge Selector (read-only desktop sync)
              Column({ space: 10 }) {
                Row({ space: 8 }) {
                  Text('套餐徽章样式（只读）')
                    .fontSize(14.5)
                    .fontWeight(FontWeight.Medium)
                    .fontColor(this.colors.inkPrimary)
                    .layoutWeight(1)
                  Text('监控页顶部 · 桌面同步')
                    .fontSize(11.5)
                    .fontColor(this.colors.inkSecondary)
                }
                .width('100%')

                Column({ space: 8 }) {
                  Row({ space: 8 }) {
                    ForEach(
                      BADGE_SPECS_ROW1,
                      (spec: BadgeStyleCardSpec) => {
                        this.PlanBadgeStyleTile(spec)
                      },
                      (spec: BadgeStyleCardSpec) => String(spec.style),
                    )
                  }
                  .width('100%')

                  Row({ space: 8 }) {
                    ForEach(
                      BADGE_SPECS_ROW2,
                      (spec: BadgeStyleCardSpec) => {
                        this.PlanBadgeStyleTile(spec)
                      },
                      (spec: BadgeStyleCardSpec) => String(spec.style),
                    )
                  }
                  .width('100%')
                }
                .width('100%')
              }
              .width('100%')
              .padding({ left: 16, right: 16, top: 13, bottom: 14 })

              this.InnerDivider()

              SettingsSegmentedRow({
                colors: this.colors,
                title: '默认发送模式',
                hint: '历史会话默认目标',
                options: TARGET_MODE_OPTIONS,
                selectedValue: String(this.uiState.preferences.defaultTargetMode),
                onSelect: (val: string) => {
                  if (val === TargetMode.CURRENT) {
                    this.store.setDefaultTargetMode(TargetMode.CURRENT);
                  } else if (val === TargetMode.NEW) {
                    this.store.setDefaultTargetMode(TargetMode.NEW);
                  } else {
                    this.store.setDefaultTargetMode(TargetMode.CONTINUE);
                  }
                },
              })
            }
            .width('100%')
            .borderRadius(WorkBuddyRadii.CARD)
            .backgroundColor(this.colors.surface)
            .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
            .shadow(
              this.colors.isDark
                ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
                : { radius: 8, color: this.colors.shadowCard, offsetX: 0, offsetY: 1.5 },
            )
          }
          .width('100%')

          // 5. HarmonyOS NEXT Compliant Version & AppGallery Update Card
          Column({ space: 8 }) {
            this.SectionHeading('应用版本与合规更新')
            this.HarmonyComplianceUpdateCard()
          }
          .width('100%')

          // 6. Smoothly Expandable Advanced Parameters Card
          this.AdvancedParametersCard()
        }
        .width('100%')
        .padding({
          left: WorkBuddyRadii.PAGE_PADDING,
          right: WorkBuddyRadii.PAGE_PADDING,
          top: this.uiState.statusBarHeightVp + 66,
          bottom: this.getBottomClearanceVp(),
        })
      }
      .width('100%')
      .height('100%')
      .scrollBar(BarState.Off)
      .edgeEffect(EdgeEffect.Spring)

      // Borderless WorkBuddy soft-fade centered "伴侣" top header + quick theme switch
      Stack({ alignContent: Alignment.Top }) {
        WorkBuddyTopFadeBackdrop({
          colors: this.colors,
          curtainHeight: this.uiState.statusBarHeightVp + 64,
        })

        Row() {
          Blank()
            .width(40)

          Text('伴侣')
            .fontSize(17)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .layoutWeight(1)
            .textAlign(TextAlign.Center)

          WorkBuddyCircleButton({
            colors: this.colors,
            symbolRes: this.colors.isDark ? $r('sys.symbol.sun_max') : $r('sys.symbol.moon'),
            btnSize: 40,
            iconSize: 18.5,
            onAction: () => {
              this.store.toggleTheme();
            },
          })
        }
        .width('100%')
        .padding({
          left: WorkBuddyRadii.PAGE_PADDING,
          right: WorkBuddyRadii.PAGE_PADDING,
          top: this.uiState.statusBarHeightVp + 8,
        })
        .alignItems(VerticalAlign.Center)
      }
      .width('100%')
      .hitTestBehavior(HitTestMode.Transparent)
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
  }
}
