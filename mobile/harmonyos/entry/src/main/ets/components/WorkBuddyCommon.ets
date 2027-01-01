import {
  ConnectedClientInfo,
  DeliveryItem,
  HomeNavigationMode,
  MainTab,
  TaskCompletedBanner,
  formatRelativeTime,
  homeNavTabLabel,
} from '../model/Models';
import { AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

export class SegmentOption {
  value: string = '';
  label: string = '';

  constructor(value: string, label: string) {
    this.value = value;
    this.label = label;
  }
}

/**
 * Pulsing emerald status dot (or neutral idle dot), strictly reserved for live/online states.
 */
@Component
export struct WorkBuddyEmeraldDot {
  @ObjectLink colors: WorkBuddyColors;
  @Prop active: boolean = true;
  @Prop pulse: boolean = true;
  @Prop dotSize: number = 7.5;
  @Prop ringBorderColor: string = '';
  @Prop ringBorderWidth: number = 0;

  @State private haloExpanded: boolean = false;

  aboutToAppear(): void {
    if (this.active && this.pulse) {
      this.startPulse();
    }
  }

  private startPulse(): void {
    setTimeout(() => {
      try {
        this.getUIContext().animateTo(
          {
            duration: WorkBuddyMotion.PULSE_MS,
            curve: Curve.EaseInOut,
            iterations: -1,
            playMode: PlayMode.Alternate,
          },
          () => {
            this.haloExpanded = true;
          },
        );
      } catch (_err) {
        // ignore if detached before timer fires
      }
    }, 30);
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.active && this.pulse) {
        Column()
          .width(this.dotSize)
          .height(this.dotSize)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(this.colors.emerald)
          .opacity(this.haloExpanded ? 0.08 : 0.42)
          .scale({
            x: this.haloExpanded ? 1.95 : 0.95,
            y: this.haloExpanded ? 1.95 : 0.95,
          })
      }
      Column()
        .width(this.dotSize)
        .height(this.dotSize)
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.active ? this.colors.emerald : this.colors.inkTertiary)
        .border(
          this.ringBorderWidth > 0 && this.ringBorderColor.length > 0
            ? { width: this.ringBorderWidth, color: this.ringBorderColor }
            : { width: 0, color: Color.Transparent },
        )
    }
    .width(this.dotSize)
    .height(this.dotSize)
  }
}

/**
 * WorkBuddy iconic asymmetric dual-bar drawer icon (long top bar, short bottom bar).
 */
@Component
export struct WorkBuddyDrawerIcon {
  @Prop iconSize: number = 20;
  @Prop iconColor: string = '#1E1E1E';

  build() {
    Column({ space: 5 }) {
      Row()
        .width(this.iconSize * 0.82)
        .height(2)
        .borderRadius(2)
        .backgroundColor(this.iconColor)
      Row()
        .width(this.iconSize * 0.54)
        .height(2)
        .borderRadius(2)
        .backgroundColor(this.iconColor)
    }
    .width(this.iconSize)
    .height(this.iconSize)
    .justifyContent(FlexAlign.Center)
    .alignItems(HorizontalAlign.Start)
    .padding({ left: this.iconSize * 0.09 })
  }
}

/**
 * 44vp ceramic floating circle button with gentle press scale and optional WorkBuddy drawer icon.
 */
@Component
export struct WorkBuddyCircleButton {
  @ObjectLink colors: WorkBuddyColors;
  @Prop isDrawerMenu: boolean = false;
  @Prop symbolRes: Resource | null = null;
  @Prop btnSize: number = 44;
  @Prop iconSize: number = 20;
  @Prop iconColor: string = '';
  @Prop isEnabled: boolean = true;
  onAction: () => void = () => {};

  @State private pressed: boolean = false;

  private resolveFgColor(): string {
    if (!this.isEnabled) {
      return this.colors.inkTertiary;
    }
    return this.iconColor.length > 0 ? this.iconColor : this.colors.inkPrimary;
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      if (this.isDrawerMenu) {
        WorkBuddyDrawerIcon({
          iconSize: this.iconSize,
          iconColor: this.resolveFgColor(),
        })
      } else if (this.symbolRes !== null) {
        SymbolGlyph(this.symbolRes)
          .fontSize(this.iconSize)
          .fontColor([this.resolveFgColor()])
          .fontWeight(FontWeight.Medium)
      }
    }
    .width(this.btnSize)
    .height(this.btnSize)
    .borderRadius(WorkBuddyRadii.PILL)
    .backgroundColor(this.colors.surface)
    .border({
      width: this.colors.isDark ? 1 : 0.5,
      color: this.colors.floatingControlBorder,
    })
    .shadow({
      radius: this.colors.isDark ? 12 : 14,
      color: this.colors.shadowControl,
      offsetX: 0,
      offsetY: 4,
    })
    .scale({
      x: this.pressed && this.isEnabled ? 0.93 : 1,
      y: this.pressed && this.isEnabled ? 0.93 : 1,
    })
    .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
    .opacity(this.isEnabled ? 1 : 0.55)
    .onTouch((ev: TouchEvent) => {
      if (!this.isEnabled) {
        return;
      }
      if (ev.type === TouchType.Down) {
        this.pressed = true;
      } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
        this.pressed = false;
      }
    })
    .onClick(() => {
      if (this.isEnabled) {
        this.onAction();
      }
    })
  }
}

/**
 * 88x44vp merged ceramic dual-action pill (e.g. New Chat + More, Refresh + Scan).
 */
@Component
export struct WorkBuddyDoublePillButton {
  @ObjectLink colors: WorkBuddyColors;
  @Prop leftSymbol: Resource = $r('sys.symbol.square_and_pencil');
  @Prop rightSymbol: Resource = $r('sys.symbol.dot_grid_1x2');
  @Prop leftEnabled: boolean = true;
  @Prop rightEnabled: boolean = true;
  @Prop pillWidth: number = 88;
  @Prop pillHeight: number = 44;
  onLeftClick: () => void = () => {};
  onRightClick: () => void = () => {};

  build() {
    Row() {
      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph(this.leftSymbol)
          .fontSize(18)
          .fontColor([this.leftEnabled ? this.colors.inkPrimary : this.colors.inkTertiary])
          .fontWeight(FontWeight.Medium)
      }
      .layoutWeight(1)
      .height('100%')
      .opacity(this.leftEnabled ? 1 : 0.5)
      .onClick(() => {
        if (this.leftEnabled) {
          this.onLeftClick();
        }
      })

      Column()
        .width(1)
        .height(Math.max(12, this.pillHeight - 24))
        .backgroundColor(this.colors.hairline)

      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph(this.rightSymbol)
          .fontSize(19)
          .fontColor([this.rightEnabled ? this.colors.inkPrimary : this.colors.inkTertiary])
          .fontWeight(FontWeight.Medium)
      }
      .layoutWeight(1)
      .height('100%')
      .opacity(this.rightEnabled ? 1 : 0.5)
      .onClick(() => {
        if (this.rightEnabled) {
          this.onRightClick();
        }
      })
    }
    .width(this.pillWidth)
    .height(this.pillHeight)
    .borderRadius(WorkBuddyRadii.PILL)
    .backgroundColor(this.colors.surface)
    .border({
      width: this.colors.isDark ? 1 : 0.5,
      color: this.colors.floatingControlBorder,
    })
    .shadow({
      radius: this.colors.isDark ? 12 : 14,
      color: this.colors.shadowControl,
      offsetX: 0,
      offsetY: 4,
    })
  }
}

/**
 * De-rainbowed 44vp neutral ceramic project avatar tile with optional emerald running dot.
 */
@Component
export struct WorkBuddyProjectAvatar {
  @ObjectLink colors: WorkBuddyColors;
  @Prop avatarSize: number = 44;
  @Prop symbolRes: Resource = $r('sys.symbol.folder');
  @Prop isRunning: boolean = false;
  @Prop dotAtTopRight: boolean = true;
  @Prop dotBorderColor: string = '';

  private computeRadius(): number {
    const scaled = this.avatarSize * (WorkBuddyRadii.AVATAR / 44);
    return Math.max(8, Math.min(16, scaled));
  }

  build() {
    Stack({ alignContent: this.dotAtTopRight ? Alignment.TopEnd : Alignment.BottomEnd }) {
      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph(this.symbolRes)
          .fontSize(this.avatarSize * 0.46)
          .fontColor([this.colors.inkPrimary])
          .fontWeight(FontWeight.Medium)
      }
      .width(this.avatarSize)
      .height(this.avatarSize)
      .borderRadius(this.computeRadius())
      .backgroundColor(this.colors.muted)

      if (this.isRunning) {
        WorkBuddyEmeraldDot({
          colors: this.colors,
          active: true,
          pulse: true,
          dotSize: this.avatarSize >= 40 ? 10 : 9,
          ringBorderColor: this.dotBorderColor.length > 0 ? this.dotBorderColor : this.colors.surface,
          ringBorderWidth: 2,
        })
          .offset({
            x: 2,
            y: this.dotAtTopRight ? -2 : 2,
          })
      }
    }
    .width(this.avatarSize)
    .height(this.avatarSize)
  }
}

/**
 * Sliding ceramic segmented control reusable across Monitor, Workspace & Settings.
 */
@Component
export struct WorkBuddySegmentedControl {
  @ObjectLink colors: WorkBuddyColors;
  @Prop options: SegmentOption[] = [];
  @Prop selectedValue: string = '';
  @Prop compact: boolean = false;
  onSelect: (val: string) => void = () => {};

  @State private trackWidth: number = 0;

  private getSelectedIndex(): number {
    for (let i = 0; i < this.options.length; i++) {
      if (this.options[i].value === this.selectedValue) {
        return i;
      }
    }
    return 0;
  }

  private getThumbWidth(): number {
    if (this.options.length === 0 || this.trackWidth <= 0) {
      return 0;
    }
    return this.trackWidth / this.options.length;
  }

  build() {
    Stack({ alignContent: Alignment.Start }) {
      if (this.options.length > 0 && this.trackWidth > 0) {
        Column()
          .width(this.getThumbWidth())
          .height('100%')
          .borderRadius(this.compact ? 8 : WorkBuddyRadii.SEGMENTED_ITEM)
          .backgroundColor(this.colors.surface)
          .shadow(
            this.colors.isDark
              ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
              : { radius: 6, color: 'rgba(0, 0, 0, 0.07)', offsetX: 0, offsetY: 1 },
          )
          .translate({ x: this.getThumbWidth() * this.getSelectedIndex(), y: 0 })
          .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
      }

      Row() {
        ForEach(
          this.options,
          (opt: SegmentOption) => {
            Row() {
              Text(opt.label)
                .fontSize(this.compact ? 11.5 : 12.5)
                .fontWeight(opt.value === this.selectedValue ? 600 : FontWeight.Medium)
                .fontColor(opt.value === this.selectedValue ? this.colors.inkPrimary : this.colors.inkSecondary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
            }
            .layoutWeight(1)
            .height('100%')
            .justifyContent(FlexAlign.Center)
            .alignItems(VerticalAlign.Center)
            .padding({ left: 6, right: 6 })
            .onClick(() => {
              this.onSelect(opt.value);
            })
          },
          (opt: SegmentOption) => opt.value,
        )
      }
      .width('100%')
      .height('100%')
    }
    .width('100%')
    .height(this.compact ? 30 : 36)
    .padding(3)
    .borderRadius(this.compact ? 10 : WorkBuddyRadii.SEGMENTED)
    .backgroundColor(this.colors.muted)
    .onAreaChange((_oldArea: Area, newArea: Area) => {
      const w = Number(newArea.width);
      if (!isNaN(w) && w > 6) {
        this.trackWidth = w - 6;
      }
    })
  }
}

/**
 * Near-full-width floating ceramic pill bottom navigation bar:
 * - Left/right 16vp margin aligned to page cards, height 54vp, full capsule radius (999)
 * - 3 equal horizontal "icon + text" items
 * - Solid ink-black (light) / ceramic-white (dark) smooth sliding active capsule
 * - Pulsing emerald running badge dot on Tab 0 when any conversation is running
 * - Soft transparent bottom fade veil preventing harsh clipping underneath the pill
 */
@Component
export struct WorkBuddyFloatingNavBar {
  @ObjectLink colors: WorkBuddyColors;
  @Prop activeTab: MainTab = MainTab.MESSAGES;
  @Prop navigationMode: HomeNavigationMode = HomeNavigationMode.DRAWER;
  @Prop hasRunningConversation: boolean = false;
  @Prop bottomOffsetVp: number = WorkBuddyRadii.NAV_BAR_MIN_BOTTOM;
  @Prop includeBottomVeil: boolean = true;
  onSelectTab: (tab: MainTab) => void = () => {};

  @State private innerTrackWidth: number = 0;

  private getActiveIndex(): number {
    if (this.activeTab === MainTab.MONITOR) {
      return 1;
    }
    if (this.activeTab === MainTab.SETTINGS) {
      return 2;
    }
    return 0;
  }

  private getPrimaryIcon(): Resource {
    return this.navigationMode === HomeNavigationMode.WORKSPACE
      ? $r('sys.symbol.square_grid_2x2')
      : $r('sys.symbol.message');
  }

  @Builder
  private NavItem(
    tab: MainTab,
    label: string,
    symbolRes: Resource,
    showEmeraldDot: boolean,
  ) {
    Row({ space: 6 }) {
      Stack({ alignContent: Alignment.TopEnd }) {
        SymbolGlyph(symbolRes)
          .fontSize(17)
          .fontColor([this.activeTab === tab ? this.colors.btnPrimaryInk : this.colors.inkSecondary])
          .fontWeight(this.activeTab === tab ? FontWeight.Medium : FontWeight.Regular)

        if (showEmeraldDot) {
          Column()
            .width(7)
            .height(7)
            .borderRadius(WorkBuddyRadii.PILL)
            .backgroundColor(this.colors.emerald)
            .border({
              width: 1.5,
              color: this.activeTab === tab ? this.colors.btnPrimaryBg : this.colors.surface,
            })
            .offset({ x: 3, y: -2 })
        }
      }

      Text(label)
        .fontSize(13)
        .fontWeight(this.activeTab === tab ? 600 : FontWeight.Medium)
        .fontColor(this.activeTab === tab ? this.colors.btnPrimaryInk : this.colors.inkSecondary)
        .maxLines(1)
    }
    .layoutWeight(1)
    .height('100%')
    .justifyContent(FlexAlign.Center)
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      this.onSelectTab(tab);
    })
  }

  build() {
    Stack({ alignContent: Alignment.Bottom }) {
      if (this.includeBottomVeil) {
        Column()
          .width('100%')
          .height(this.bottomOffsetVp + WorkBuddyRadii.NAV_BAR_HEIGHT + 24)
          .linearGradient({
            direction: GradientDirection.Bottom,
            colors: [
              [this.colors.canvasTransparent, 0.0],
              [this.colors.canvasVeilMid, 0.48],
              [this.colors.canvas, 0.84],
              [this.colors.canvas, 1.0],
            ],
          })
          .hitTestBehavior(HitTestMode.None)
      }

      Stack({ alignContent: Alignment.Start }) {
        if (this.innerTrackWidth > 0) {
          Column()
            .width(this.innerTrackWidth / 3)
            .height('100%')
            .borderRadius(WorkBuddyRadii.PILL)
            .backgroundColor(this.colors.btnPrimaryBg)
            .shadow({
              radius: 8,
              color: 'rgba(0, 0, 0, 0.16)',
              offsetX: 0,
              offsetY: 2,
            })
            .translate({ x: (this.innerTrackWidth / 3) * this.getActiveIndex(), y: 0 })
            .animation({ duration: WorkBuddyMotion.SLIDER_MS, curve: Curve.FastOutSlowIn })
        }

        Row() {
          this.NavItem(
            MainTab.MESSAGES,
            homeNavTabLabel(this.navigationMode),
            this.getPrimaryIcon(),
            this.hasRunningConversation,
          )
          this.NavItem(MainTab.MONITOR, '监控', $r('sys.symbol.clock'), false)
          this.NavItem(MainTab.SETTINGS, '伴侣', $r('sys.symbol.computer'), false)
        }
        .width('100%')
        .height('100%')
      }
      .width('100%')
      .height(WorkBuddyRadii.NAV_BAR_HEIGHT)
      .padding(5)
      .borderRadius(WorkBuddyRadii.PILL)
      .backgroundColor(this.colors.surfaceNav)
      .border({
        width: 1,
        color: this.colors.floatingControlBorder,
      })
      .shadow({
        radius: this.colors.isDark ? 24 : 20,
        color: this.colors.shadowNav,
        offsetX: 0,
        offsetY: 8,
      })
      .onAreaChange((_oldArea: Area, newArea: Area) => {
        const w = Number(newArea.width);
        if (!isNaN(w) && w > 10) {
          this.innerTrackWidth = w - 10;
        }
      })
      .margin({
        left: WorkBuddyRadii.NAV_BAR_HORIZONTAL_MARGIN,
        right: WorkBuddyRadii.NAV_BAR_HORIZONTAL_MARGIN,
        bottom: this.bottomOffsetVp,
      })
    }
    .width('100%')
    .hitTestBehavior(HitTestMode.Transparent)
  }
}

/**
 * Light/Dark adaptive ceramic top floating banner when a desktop AI task finishes.
 */
@Component
export struct WorkBuddyTaskCompletedBanner {
  @ObjectLink colors: WorkBuddyColors;
  @Prop banner: TaskCompletedBanner = new TaskCompletedBanner();
  onOpen: () => void = () => {};
  onDismiss: () => void = () => {};

  private getTitleLine(): string {
    const title = this.banner.title.trim();
    return `任务已完成 · ${title.length > 0 ? title : '电脑端任务'}`;
  }

  private getSubtitleLine(): string {
    const proj = this.banner.projectName.trim();
    const preview = this.banner.preview.trim().length > 0
      ? this.banner.preview.trim()
      : '点击直达对应会话查看结果';
    return proj.length > 0 ? `${proj} · ${preview}` : preview;
  }

  build() {
    Row({ space: 10 }) {
      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph($r('sys.symbol.checkmark'))
          .fontSize(16)
          .fontColor([this.colors.emerald])
          .fontWeight(FontWeight.Bold)
      }
      .width(34)
      .height(34)
      .borderRadius(11)
      .backgroundColor(this.colors.emeraldSoft)

      Column({ space: 2 }) {
        Text(this.getTitleLine())
          .fontSize(13.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(this.getSubtitleLine())
          .fontSize(11.5)
          .lineHeight(15.5)
          .fontColor(this.colors.inkSecondary)
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)

      Text('查看')
        .fontSize(11.5)
        .fontWeight(600)
        .fontColor(this.colors.btnPrimaryInk)
        .backgroundColor(this.colors.btnPrimaryBg)
        .borderRadius(10)
        .padding({ left: 11, right: 11, top: 6, bottom: 6 })
        .onClick(() => {
          this.onOpen();
        })

      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph($r('sys.symbol.xmark'))
          .fontSize(12)
          .fontColor([this.colors.inkSecondary])
          .fontWeight(FontWeight.Medium)
      }
      .width(26)
      .height(26)
      .borderRadius(WorkBuddyRadii.PILL)
      .backgroundColor(this.colors.muted)
      .onClick(() => {
        this.onDismiss();
      })
    }
    .width('100%')
    .padding({ left: 13, right: 13, top: 12, bottom: 12 })
    .borderRadius(WorkBuddyRadii.CARD)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.sheetBorder })
    .shadow({
      radius: this.colors.isDark ? 22 : 18,
      color: this.colors.shadowNav,
      offsetX: 0,
      offsetY: 6,
    })
    .onClick(() => {
      this.onOpen();
    })
  }
}

/**
 * Ceramic bottom sheet showing read-only `/api/queue` records, connected clients, and
 * desktop anti-misinjection safety switches.
 */
@Component
export struct WorkBuddyQueueSheet {
  @ObjectLink colors: WorkBuddyColors;
  @ObjectLink uiState: AppUiState;
  onRefresh: () => void = () => {};
  onDismiss: () => void = () => {};

  @Builder
  private SafetyTile(label: string, enabled: boolean, enabledText: string) {
    Column({ space: 3 }) {
      Text(label)
        .fontSize(10.5)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(enabled ? enabledText : '已关闭')
        .fontSize(11.5)
        .fontWeight(600)
        .fontColor(enabled ? this.colors.emerald : this.colors.inkTertiary)
        .maxLines(1)
    }
    .layoutWeight(1)
    .padding({ left: 8, right: 8, top: 9, bottom: 9 })
    .borderRadius(12)
    .backgroundColor(this.colors.canvas)
    .border({ width: 1, color: this.colors.subtleBorder })
    .alignItems(HorizontalAlign.Center)
  }

  private getStateLabel(item: DeliveryItem): string {
    if (item.status === 'delivered') {
      return '已送达';
    }
    if (item.status === 'queued') {
      return item.queuePosition > 0 ? `排队 #${item.queuePosition}` : '排队中';
    }
    if (item.status === 'dispatching') {
      return '注入中';
    }
    if (item.status === 'failed') {
      return '失败';
    }
    if (item.status === 'cancelled') {
      return '已取消';
    }
    return item.status;
  }

  private getStateBg(status: string): string {
    if (status === 'delivered') {
      return this.colors.emeraldSoft;
    }
    if (status === 'failed' || status === 'cancelled') {
      return this.colors.dangerRedSoft;
    }
    return this.colors.warnAmberSoft;
  }

  private getStateFg(status: string): string {
    if (status === 'delivered') {
      return this.colors.emerald;
    }
    if (status === 'failed' || status === 'cancelled') {
      return this.colors.dangerRed;
    }
    return this.colors.warnAmber;
  }

  private formatMeta(item: DeliveryItem): string {
    const parts: string[] = [];
    if (item.conversationTitle.trim().length > 0) {
      parts.push(item.conversationTitle.trim());
    }
    if (item.clientName.trim().length > 0) {
      parts.push(item.clientName.trim());
    }
    const rel = formatRelativeTime(item.createdAt);
    if (rel.length > 0) {
      parts.push(rel);
    }
    return parts.join(' · ');
  }

  build() {
    Stack({ alignContent: Alignment.Bottom }) {
      Column()
        .width('100%')
        .height('100%')
        .backgroundColor(this.colors.scrimModal)
        .onClick(() => {
          this.onDismiss();
        })

      Column({ space: 12 }) {
        // Drag handle
        Row() {
          Column()
            .width(38)
            .height(4)
            .borderRadius(WorkBuddyRadii.PILL)
            .backgroundColor(this.colors.mutedStrong)
        }
        .width('100%')
        .justifyContent(FlexAlign.Center)
        .padding({ top: 4, bottom: 2 })

        // Header
        Row({ space: 8 }) {
          Column({ space: 2 }) {
            Text('送达队列与安全态（只读）')
              .fontSize(16)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
            Text(`${this.uiState.getConnectedClientsCount()} 台在线 · 最近 ${this.uiState.queueItems.length} 条记录`)
              .fontSize(11.5)
              .fontColor(this.colors.inkSecondary)
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)

          Text(this.uiState.isLoadingQueue ? '刷新中…' : '刷新')
            .fontSize(12)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .backgroundColor(this.colors.muted)
            .borderRadius(10)
            .padding({ left: 10, right: 10, top: 6, bottom: 6 })
            .opacity(this.uiState.isLoadingQueue ? 0.6 : 1)
            .onClick(() => {
              if (!this.uiState.isLoadingQueue) {
                this.onRefresh();
              }
            })

          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph($r('sys.symbol.xmark'))
              .fontSize(12)
              .fontColor([this.colors.inkSecondary])
          }
          .width(28)
          .height(28)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(this.colors.muted)
          .onClick(() => {
            this.onDismiss();
          })
        }
        .width('100%')
        .alignItems(VerticalAlign.Center)

        // 3 Desktop Anti-misinjection Safety Switches (Read-only)
        Row({ space: 7 }) {
          this.SafetyTile('允许手机发送', this.uiState.getAllowMobileSend(), '已开启')
          this.SafetyTile('面板自动注入', this.uiState.getAutoInjectOnPanel(), '已开启')
          this.SafetyTile('等待桌面空闲', this.uiState.getWaitUntilDesktopIdle(), '防误注开启')
        }
        .width('100%')

        // Connected Clients
        if (this.uiState.getConnectedClients().length > 0) {
          Column({ space: 6 }) {
            Text('在线客户端')
              .fontSize(12)
              .fontWeight(600)
              .fontColor(this.colors.inkSecondary)
            Flex({ wrap: FlexWrap.Wrap }) {
              ForEach(
                this.uiState.getConnectedClients(),
                (cl: ConnectedClientInfo) => {
                  Row({ space: 6 }) {
                    WorkBuddyEmeraldDot({
                      colors: this.colors,
                      active: true,
                      pulse: false,
                      dotSize: 6,
                    })
                    Text(`${cl.clientName} (${cl.deviceType})`)
                      .fontSize(11.5)
                      .fontWeight(FontWeight.Medium)
                      .fontColor(this.colors.inkPrimary)
                      .maxLines(1)
                  }
                  .padding({ left: 9, right: 9, top: 5, bottom: 5 })
                  .margin({ right: 6, bottom: 6 })
                  .borderRadius(10)
                  .backgroundColor(this.colors.canvas)
                  .border({ width: 1, color: this.colors.subtleBorder })
                },
                (cl: ConnectedClientInfo) => cl.id.length > 0 ? cl.id : cl.clientName,
              )
            }
            .width('100%')
          }
          .width('100%')
          .alignItems(HorizontalAlign.Start)
        }

        Text('最近送达记录 (/api/queue)')
          .fontSize(12)
          .fontWeight(600)
          .fontColor(this.colors.inkSecondary)
          .width('100%')

        if (this.uiState.queueItems.length === 0) {
          Column() {
            Text('当前暂无排队或近期送达记录')
              .fontSize(12.5)
              .fontColor(this.colors.inkSecondary)
          }
          .width('100%')
          .padding({ top: 22, bottom: 22, left: 14, right: 14 })
          .borderRadius(14)
          .backgroundColor(this.colors.canvas)
          .border({ width: 1, color: this.colors.subtleBorder })
          .alignItems(HorizontalAlign.Center)
        } else {
          Scroll() {
            Column({ space: 8 }) {
              ForEach(
                this.uiState.queueItems,
                (item: DeliveryItem) => {
                  Column({ space: 4 }) {
                    Row({ space: 8 }) {
                      Text(item.getPreviewText().length > 0 ? item.getPreviewText() : '(图片消息)')
                        .fontSize(12.5)
                        .fontWeight(600)
                        .fontColor(this.colors.inkPrimary)
                        .maxLines(1)
                        .textOverflow({ overflow: TextOverflow.Ellipsis })
                        .layoutWeight(1)

                      Text(this.getStateLabel(item))
                        .fontSize(10.5)
                        .fontWeight(600)
                        .fontColor(this.getStateFg(item.status))
                        .backgroundColor(this.getStateBg(item.status))
                        .borderRadius(WorkBuddyRadii.PILL)
                        .padding({ left: 7, right: 7, top: 2, bottom: 2 })
                    }
                    .width('100%')
                    .alignItems(VerticalAlign.Center)

                    if (this.formatMeta(item).length > 0) {
                      Text(this.formatMeta(item))
                        .fontSize(11)
                        .fontColor(this.colors.inkSecondary)
                        .maxLines(1)
                        .textOverflow({ overflow: TextOverflow.Ellipsis })
                        .width('100%')
                    }
                  }
                  .width('100%')
                  .padding(11)
                  .borderRadius(14)
                  .backgroundColor(this.colors.canvas)
                  .border({ width: 1, color: this.colors.subtleBorder })
                  .alignItems(HorizontalAlign.Start)
                },
                (item: DeliveryItem) => item.id,
              )
            }
            .width('100%')
          }
          .constraintSize({ maxHeight: 300 })
          .scrollBar(BarState.Off)
        }
      }
      .width('100%')
      .padding({
        left: 18,
        right: 18,
        top: 8,
        bottom: Math.max(20, this.uiState.navIndicatorHeightVp + 14),
      })
      .borderRadius({
        topLeft: WorkBuddyRadii.SHEET,
        topRight: WorkBuddyRadii.SHEET,
        bottomLeft: 0,
        bottomRight: 0,
      })
      .backgroundColor(this.colors.surface)
      .border({
        width: { top: 1, left: 0, right: 0, bottom: 0 },
        color: this.colors.sheetBorder,
      })
      .onClick(() => {
        // absorb clicks inside sheet
      })
    }
    .width('100%')
    .height('100%')
  }
}

/**
 * Top soft-fade curtain helper (80% solid canvas fading cleanly into transparent).
 */
@Component
export struct WorkBuddyTopFadeBackdrop {
  @ObjectLink colors: WorkBuddyColors;
  @Prop curtainHeight: number = 96;

  build() {
    Column()
      .width('100%')
      .height(this.curtainHeight)
      .linearGradient({
        direction: GradientDirection.Bottom,
        colors: [
          [this.colors.canvas, 0.0],
          [this.colors.canvas, 0.78],
          [this.colors.canvasVeilMid, 0.90],
          [this.colors.canvasTransparent, 1.0],
        ],
      })
      .hitTestBehavior(HitTestMode.None)
  }
}
