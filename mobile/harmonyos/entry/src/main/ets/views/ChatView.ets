import { MarkdownBlockView, WorkBuddyCopyGlyph } from '../components/MarkdownBlockView';
import {
  WorkBuddyCircleButton,
  WorkBuddyDoublePillButton,
  WorkBuddyEmeraldDot,
  WorkBuddyTopFadeBackdrop,
} from '../components/WorkBuddyCommon';
import {
  ChatSessionTelemetry,
  ConversationItem,
  DeliveryItem,
  MainTab,
  MediaAttachment,
  PendingImageItem,
  StepTelemetry,
  TargetMode,
  ToolCallItem,
  TranscriptMessage,
  chatFontBodyFp,
  chatFontLineHeightFp,
  formatCompactTokens,
  formatRelativeTime,
} from '../model/Models';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

const MAX_PENDING_IMAGES_LIMIT: number = 6;
const WAVE_DOT_INDICES: number[] = [0, 1, 2];

function resolveEffectiveTelemetry(uiState: AppUiState): ChatSessionTelemetry | null {
  const curId = uiState.currentConvId.trim();
  if (curId.length === 0) {
    return null;
  }
  const curLow = curId.toLowerCase();
  const direct = uiState.currentChatTelemetry;
  if (
    direct !== null &&
    (direct.conversationId.trim().length === 0 ||
      direct.conversationId.trim().toLowerCase() === curLow)
  ) {
    return direct;
  }
  const snap = uiState.usageSnapshot;
  if (snap === null) {
    return null;
  }
  for (let i = 0; i < snap.activeSessions.length; i++) {
    const s = snap.activeSessions[i];
    if (s.cascadeId.trim().toLowerCase() === curLow) {
      const t = new ChatSessionTelemetry();
      t.conversationId = curId;
      t.title = s.title;
      t.model = s.model;
      t.stepCount = s.stepCount;
      t.usedPct = s.usedPct;
      t.ttftSec = s.latestTtftSec;
      t.tps = s.latestTps !== null ? s.latestTps : s.avgTps;
      t.avgTps = s.avgTps;
      t.contextTokens = s.contextTokens;
      t.limitTokens = s.limitTokens;
      return t;
    }
  }
  if (
    snap.activeConversation !== null &&
    snap.activeConversation.cascadeId.trim().toLowerCase() === curLow
  ) {
    const a = snap.activeConversation;
    const t = new ChatSessionTelemetry();
    t.conversationId = curId;
    t.title = a.title;
    t.model = a.model;
    t.stepCount = a.stepCount;
    t.usedPct = a.usedPct;
    t.ttftSec = a.latestTtftSec;
    t.tps = a.latestTps !== null ? a.latestTps : a.avgTps;
    t.avgTps = a.avgTps;
    t.contextTokens = a.contextTokens;
    t.limitTokens = a.limitTokens;
    return t;
  }
  return null;
}

function countNewlines(text: string): number {
  let count = 0;
  for (let i = 0; i < text.length; i++) {
    if (text.charAt(i) === '\n') {
      count += 1;
    }
  }
  return count;
}

function formatStepTokensShort(tokens: number): string {
  if (tokens <= 0) {
    return '0';
  }
  if (tokens >= 1000000) {
    return `${(tokens / 1000000).toFixed(2)}M`;
  }
  if (tokens >= 1000) {
    return `${(tokens / 1000).toFixed(1)}k`;
  }
  return `${Math.round(tokens)}`;
}

/**
 * Authenticated media thumbnail card that triggers cached Bearer download via AppStore.
 */
@Component
struct AuthenticatedMediaThumb {
  @ObjectLink colors: WorkBuddyColors;
  @Prop attachment: MediaAttachment = new MediaAttachment();
  @Prop cacheVersion: number = 0;
  @Prop thumbWidth: number = 112;
  @Prop thumbHeight: number = 112;
  store: AppStore = AppStore.getInstance();
  onTap: () => void = () => {};

  aboutToAppear(): void {
    if (this.attachment.id.length > 0 && this.store.getCachedMediaUri(this.attachment.id).length === 0) {
      this.store.resolveMediaImageUri(this.attachment);
    }
  }

  private resolveLocalUri(): string {
    // Reference cacheVersion so ArkUI re-evaluates once image finishes downloading
    const _v = this.cacheVersion;
    if (_v < 0 || this.attachment.id.length === 0) {
      return '';
    }
    return this.store.getCachedMediaUri(this.attachment.id);
  }

  build() {
    Stack({ alignContent: Alignment.BottomStart }) {
      if (this.resolveLocalUri().length > 0) {
        Image(this.resolveLocalUri())
          .width('100%')
          .height('100%')
          .objectFit(ImageFit.Cover)
      } else {
        Column({ space: 4 }) {
          SymbolGlyph($r('sys.symbol.picture'))
            .fontSize(20)
            .fontColor([this.colors.inkTertiary])
          Text('加载图片…')
            .fontSize(10)
            .fontColor(this.colors.inkTertiary)
        }
        .width('100%')
        .height('100%')
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .backgroundColor(this.colors.muted)
      }

      if (this.attachment.getSourceBadge().length > 0) {
        Text(this.attachment.getSourceBadge())
          .fontSize(9.5)
          .fontWeight(600)
          .fontColor('#FFFFFF')
          .backgroundColor('rgba(15, 16, 18, 0.56)')
          .borderRadius(6)
          .padding({ left: 5, right: 5, top: 2, bottom: 2 })
          .margin({ left: 6, bottom: 6 })
          .maxLines(1)
      }
    }
    .width(this.thumbWidth)
    .height(this.thumbHeight)
    .borderRadius(14)
    .border({ width: 1, color: this.colors.subtleBorder })
    .clip(true)
    .onClick(() => {
      this.onTap();
    })
  }
}

/**
 * Quiet 3-dot emerald wave running indicator (replaces spinning loader rings).
 */
@Component
struct QuietRunningIndicator {
  @ObjectLink colors: WorkBuddyColors;

  @State private activeStep: number = 0;
  private timerId: number = -1;

  aboutToAppear(): void {
    this.timerId = setInterval(() => {
      try {
        this.getUIContext().animateTo(
          { duration: 320, curve: Curve.EaseInOut },
          () => {
            this.activeStep = (this.activeStep + 1) % 3;
          },
        );
      } catch (_err) {
        this.activeStep = (this.activeStep + 1) % 3;
      }
    }, 380);
  }

  aboutToDisappear(): void {
    if (this.timerId >= 0) {
      clearInterval(this.timerId);
      this.timerId = -1;
    }
  }

  build() {
    Row({ space: 7 }) {
      Text('电脑端 AI 执行中')
        .fontSize(12.5)
        .fontWeight(FontWeight.Medium)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)

      Row({ space: 3.5 }) {
        ForEach(
          WAVE_DOT_INDICES,
          (dotIdx: number) => {
            Column()
              .width(4.5)
              .height(4.5)
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.colors.emerald)
              .opacity(this.activeStep === dotIdx ? 1.0 : 0.28)
              .translate({ x: 0, y: this.activeStep === dotIdx ? -2.2 : 0 })
          },
          (dotIdx: number) => `wave_${dotIdx}`,
        )
      }
      .alignItems(VerticalAlign.Center)

      Blank()

      Text('续发将安全排队')
        .fontSize(11)
        .fontColor(this.colors.inkTertiary)
        .maxLines(1)
    }
    .width('100%')
    .padding({ left: 18, right: 18, top: 4, bottom: 6 })
    .alignItems(VerticalAlign.Center)
  }
}

/**
 * Collapsible User Bubble supporting long-text '收起 ^ / 展开 v' toggle in linkBlue.
 */
@Component
struct UserBubbleCard {
  @ObjectLink colors: WorkBuddyColors;
  @Prop text: string = '';
  @Prop bodyFontFp: number = 15.5;
  @Prop lineHeightFp: number = 25;

  @State private collapsed: boolean = false;
  @State private initialized: boolean = false;

  aboutToAppear(): void {
    if (!this.initialized) {
      this.initialized = true;
      this.collapsed = this.text.length > 260 || countNewlines(this.text) >= 7;
    }
  }

  private isLongText(): boolean {
    return this.text.length > 110 || countNewlines(this.text) >= 3;
  }

  build() {
    Column({ space: 6 }) {
      if (this.isLongText() && this.collapsed) {
        Text(this.text)
          .fontSize(this.bodyFontFp)
          .lineHeight(this.lineHeightFp - 1)
          .fontColor(this.colors.inkPrimary)
          .maxLines(4)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      } else {
        Text(this.text)
          .fontSize(this.bodyFontFp)
          .lineHeight(this.lineHeightFp - 1)
          .fontColor(this.colors.inkPrimary)
          .copyOption(CopyOptions.LocalDevice)
      }

      if (this.isLongText()) {
        Row({ space: 2 }) {
          Text(this.collapsed ? '展开' : '收起')
            .fontSize(13)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.colors.linkBlue)
          SymbolGlyph($r('sys.symbol.chevron_down'))
            .fontSize(13)
            .fontColor([this.colors.linkBlue])
            .rotate({ angle: this.collapsed ? 0 : 180 })
            .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.FastOutSlowIn })
        }
        .alignItems(VerticalAlign.Center)
        .padding({ top: 2, bottom: 2 })
        .onClick(() => {
          try {
            this.getUIContext().animateTo(
              { duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn },
              () => {
                this.collapsed = !this.collapsed;
              },
            );
          } catch (_err) {
            this.collapsed = !this.collapsed;
          }
        })
      }
    }
    .padding({ left: 16, right: 16, top: 12, bottom: 12 })
    .borderRadius(WorkBuddyRadii.USER_BUBBLE)
    .backgroundColor(this.colors.bubbleUser)
    .constraintSize({ maxWidth: '82%' })
    .alignItems(HorizontalAlign.Start)
  }
}

/**
 * Collapsible ceramic muted block for AI Thinking Process or Execution Tool Steps.
 */
@Component
struct ChatFoldBlock {
  @ObjectLink colors: WorkBuddyColors;
  @Prop symbolRes: Resource = $r('sys.symbol.clock');
  @Prop iconColor: string = '';
  @Prop title: string = '';
  @Prop trailingMeta: string = '';
  @Prop defaultExpanded: boolean = false;
  @Prop thinkingText: string = '';
  @Prop toolCalls: ToolCallItem[] = [];

  @State private expanded: boolean = false;

  aboutToAppear(): void {
    this.expanded = this.defaultExpanded;
  }

  private resolveIconColor(): string {
    return this.iconColor.length > 0 ? this.iconColor : this.colors.inkSecondary;
  }

  build() {
    Column() {
      Row({ space: 7 }) {
        SymbolGlyph(this.symbolRes)
          .fontSize(14)
          .fontColor([this.resolveIconColor()])
          .fontWeight(FontWeight.Medium)

        Text(this.title)
          .fontSize(12.5)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        if (this.trailingMeta.length > 0) {
          Text(this.trailingMeta)
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
        }

        SymbolGlyph($r('sys.symbol.chevron_down'))
          .fontSize(14)
          .fontColor([this.colors.inkSecondary])
          .rotate({ angle: this.expanded ? 180 : 0 })
          .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
      }
      .width('100%')
      .padding({ left: 12, right: 12, top: 10, bottom: 10 })
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        try {
          this.getUIContext().animateTo(
            { duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn },
            () => {
              this.expanded = !this.expanded;
            },
          );
        } catch (_err) {
          this.expanded = !this.expanded;
        }
      })

      if (this.expanded) {
        Column()
          .width('100%')
          .height(0.8)
          .backgroundColor(this.colors.hairline)

        if (this.thinkingText.length > 0) {
          Text(this.thinkingText)
            .fontSize(12.5)
            .lineHeight(19.5)
            .fontColor(this.colors.inkSecondary)
            .width('100%')
            .padding({ left: 12, right: 12, top: 10, bottom: 10 })
            .copyOption(CopyOptions.LocalDevice)
        } else if (this.toolCalls.length > 0) {
          Column({ space: 6 }) {
            ForEach(
              this.toolCalls,
              (tool: ToolCallItem, idx: number) => {
                Row({ space: 8 }) {
                  Text(tool.name)
                    .fontFamily('monospace')
                    .fontSize(11)
                    .fontWeight(FontWeight.Medium)
                    .fontColor(this.colors.inkPrimary)
                    .backgroundColor(this.colors.surface)
                    .border({ width: 1, color: this.colors.subtleBorder })
                    .borderRadius(6)
                    .padding({ left: 6, right: 6, top: 2, bottom: 2 })
                    .maxLines(1)

                  if (tool.summary.trim().length > 0) {
                    Text(tool.summary)
                      .fontFamily('monospace')
                      .fontSize(11.5)
                      .fontColor(this.colors.inkSecondary)
                      .maxLines(1)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                      .layoutWeight(1)
                  }
                }
                .width('100%')
                .alignItems(VerticalAlign.Center)
              },
              (tool: ToolCallItem, idx: number) => `tc_${idx}_${tool.name}`,
            )
          }
          .width('100%')
          .padding({ left: 12, right: 12, top: 9, bottom: 9 })
        }
      }
    }
    .width('100%')
    .borderRadius(WorkBuddyRadii.FOLD_BLOCK)
    .backgroundColor(this.colors.muted)
    .border({ width: 1, color: this.colors.subtleBorder })
    .clip(true)
  }
}

/**
 * Open-Canvas Assistant Reply Node: zero bubble box, folding thinking/tools,
 * MarkdownBlockView, copy button & clickable read-only telemetry footer pill.
 */
@Component
struct AssistantReplyNode {
  @ObjectLink colors: WorkBuddyColors;
  @Prop message: TranscriptMessage = new TranscriptMessage();
  @Prop bodyFontFp: number = 15.5;
  @Prop lineHeightFp: number = 25;
  @Prop collapseThinkingByDefault: boolean = true;
  @Prop collapseToolsByDefault: boolean = true;
  @Prop isLatestAssistant: boolean = false;
  @Prop telemetryModel: string = '';
  @Prop telemetryTps: number = -1;
  @Prop telemetryCostUsd: number = -1;
  @Prop canOpenTelemetry: boolean = false;
  @Prop cacheVersion: number = 0;
  store: AppStore = AppStore.getInstance();
  onOpenTelemetry: () => void = () => {};

  @State private copied: boolean = false;
  private copiedTimerId: number = -1;

  aboutToDisappear(): void {
    if (this.copiedTimerId >= 0) {
      clearTimeout(this.copiedTimerId);
      this.copiedTimerId = -1;
    }
  }

  private getVisibleTools(): ToolCallItem[] {
    const out: ToolCallItem[] = [];
    for (let i = 0; i < this.message.toolCalls.length; i++) {
      const t = this.message.toolCalls[i];
      if (t.name !== 'update_focus' && t.name !== 'update_steps') {
        out.push(t);
      }
    }
    return out.length > 0 ? out : this.message.toolCalls;
  }

  private getFocusSummary(): string {
    for (let i = 0; i < this.message.toolCalls.length; i++) {
      const t = this.message.toolCalls[i];
      if (t.name === 'update_focus' && t.summary.trim().length > 0) {
        return t.summary.trim();
      }
    }
    return '执行步骤';
  }

  private getFooterMetaText(): string {
    const parts: string[] = [];
    if (this.message.model.trim().length > 0) {
      parts.push(this.message.model.trim());
    } else if (this.isLatestAssistant && this.telemetryModel.trim().length > 0) {
      parts.push(this.telemetryModel.trim());
    }
    if (this.isLatestAssistant && this.telemetryTps > 0) {
      parts.push(`${this.telemetryTps.toFixed(1)} t/s`);
    }
    if (this.isLatestAssistant && this.telemetryCostUsd > 0) {
      parts.push(`$${this.telemetryCostUsd.toFixed(3)}`);
    }
    if (!this.isLatestAssistant) {
      const rel = formatRelativeTime(this.message.createdAt);
      if (rel.length > 0) {
        parts.push(rel);
      }
    }
    return parts.join(' · ');
  }

  private handleCopyReply(): void {
    const txt = this.message.text.trim();
    if (txt.length === 0) {
      return;
    }
    this.store.copyText(txt, '已复制回复');
    this.copied = true;
    if (this.copiedTimerId >= 0) {
      clearTimeout(this.copiedTimerId);
    }
    this.copiedTimerId = setTimeout(() => {
      this.copiedTimerId = -1;
      this.copied = false;
    }, 1500);
  }

  build() {
    Column({ space: 10 }) {
      // Thinking Fold Block
      if (this.message.thinking.trim().length > 0) {
        ChatFoldBlock({
          colors: this.colors,
          symbolRes: $r('sys.symbol.clock'),
          iconColor: this.colors.inkSecondary,
          title: '思考过程',
          trailingMeta: `${this.message.thinking.length} 字`,
          defaultExpanded: !this.collapseThinkingByDefault,
          thinkingText: this.message.thinking,
          toolCalls: [],
        })
      }

      // Tool Execution Steps Fold Block
      if (this.message.toolCalls.length > 0) {
        ChatFoldBlock({
          colors: this.colors,
          symbolRes: $r('sys.symbol.checkmark'),
          iconColor: this.colors.emerald,
          title: this.getFocusSummary(),
          trailingMeta: `${this.getVisibleTools().length} 步`,
          defaultExpanded: !this.collapseToolsByDefault,
          thinkingText: '',
          toolCalls: this.getVisibleTools(),
        })
      }

      // Full-Width Open-Canvas Markdown Body
      if (this.message.text.trim().length > 0) {
        MarkdownBlockView({
          colors: this.colors,
          markdown: this.message.text,
          bodyFontSizeFp: this.bodyFontFp,
          lineHeightFp: this.lineHeightFp,
          onCopyCode: (code: string) => {
            this.store.copyText(code, '已复制代码');
          },
        })
      }

      // Assistant Attachments Grid
      if (this.message.attachments.length > 0) {
        Flex({ wrap: FlexWrap.Wrap }) {
          ForEach(
            this.message.attachments,
            (att: MediaAttachment, idx: number) => {
              Column() {
                AuthenticatedMediaThumb({
                  colors: this.colors,
                  attachment: att,
                  cacheVersion: this.cacheVersion,
                  thumbWidth: this.message.attachments.length === 1 ? 220 : 122,
                  thumbHeight: this.message.attachments.length === 1 ? 160 : 112,
                  store: this.store,
                  onTap: () => {
                    this.store.openImageViewer(this.message.attachments, idx);
                  },
                })
              }
              .margin({ right: 8, bottom: 8 })
            },
            (att: MediaAttachment) => att.id,
          )
        }
        .width('100%')
      }

      // Footer Row: Copy Button + Read-Only Model/Telemetry Stats Pill (0 fake write buttons)
      if (this.message.text.trim().length > 0 || this.getFooterMetaText().length > 0) {
        Row({ space: 10 }) {
          if (this.message.text.trim().length > 0) {
            Row({ space: 5 }) {
              if (this.copied) {
                SymbolGlyph($r('sys.symbol.checkmark'))
                  .fontSize(13)
                  .fontColor([this.colors.emerald])
                  .fontWeight(FontWeight.Bold)
              } else {
                WorkBuddyCopyGlyph({
                  glyphSize: 13,
                  glyphColor: this.colors.inkSecondary,
                })
              }
              Text(this.copied ? '已复制' : '复制')
                .fontSize(12)
                .fontWeight(FontWeight.Medium)
                .fontColor(this.copied ? this.colors.emerald : this.colors.inkSecondary)
                .maxLines(1)
            }
            .padding({ left: 4, right: 6, top: 4, bottom: 4 })
            .borderRadius(8)
            .alignItems(VerticalAlign.Center)
            .onClick(() => {
              this.handleCopyReply();
            })
          }

          Blank()

          if (this.getFooterMetaText().length > 0) {
            Row({ space: 3 }) {
              Text(this.getFooterMetaText())
                .fontSize(11.5)
                .fontWeight(FontWeight.Medium)
                .fontColor(this.colors.inkSecondary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .constraintSize({ maxWidth: 224 })

              if (this.canOpenTelemetry) {
                SymbolGlyph($r('sys.symbol.chevron_right'))
                  .fontSize(12)
                  .fontColor([this.colors.inkTertiary])
              }
            }
            .padding({ left: 10, right: 9, top: 4.5, bottom: 4.5 })
            .borderRadius(WorkBuddyRadii.PILL)
            .backgroundColor(this.colors.surface)
            .border({ width: 1, color: this.colors.subtleBorder })
            .alignItems(VerticalAlign.Center)
            .onClick(() => {
              if (this.canOpenTelemetry) {
                this.onOpenTelemetry();
              }
            })
          }
        }
        .width('100%')
        .alignItems(VerticalAlign.Center)
      }
    }
    .width('100%')
    .padding({ left: 18, right: 18 })
    .alignItems(HorizontalAlign.Start)
  }
}

/**
 * Main Chat View (Plan A Architecture):
 * Used both as Tab 0 in Drawer mode (`isEmbeddedInHomeTab == true`) and as secondary full-screen
 * Chat in Workspace mode (`isEmbeddedInHomeTab == false`).
 * Stable Phase 2 props signature: { uiState, colors, store, isEmbeddedInHomeTab }.
 */
@Component
export struct ChatView {
  @ObjectLink @Watch('onUiStateChange') uiState: AppUiState;
  @ObjectLink colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();
  @Prop isEmbeddedInHomeTab: boolean = false;

  @State private showAttachTray: boolean = false;
  @State private showSendModePopover: boolean = false;
  @State private showMoreMenu: boolean = false;
  @State private showQuickSwitcher: boolean = false;
  @State private showStepsOverlay: boolean = false;
  @State private composerDockHeightVp: number = 84;

  private listScroller: Scroller = new Scroller();
  private lastConvId: string = '';
  private lastFeedCount: number = 0;

  aboutToAppear(): void {
    this.lastConvId = this.uiState.currentConvId;
    this.lastFeedCount = this.uiState.messages.length + this.uiState.deliveryItems.length;
    if (this.lastFeedCount > 0) {
      this.scheduleScrollToBottom(80);
    }
  }

  onUiStateChange(): void {
    const curId = this.uiState.currentConvId;
    const totalCount = this.uiState.messages.length + this.uiState.deliveryItems.length;
    if (curId !== this.lastConvId) {
      this.lastConvId = curId;
      this.lastFeedCount = 0;
      this.clearPopovers();
      if (curId.trim().length === 0) {
        this.showStepsOverlay = false;
      }
    }
    if (totalCount > this.lastFeedCount && totalCount > 0) {
      this.lastFeedCount = totalCount;
      this.scheduleScrollToBottom(70);
    } else if (totalCount < this.lastFeedCount) {
      this.lastFeedCount = totalCount;
    }
  }

  private scheduleScrollToBottom(delayMs: number): void {
    setTimeout(() => {
      try {
        this.listScroller.scrollEdge(Edge.Bottom);
      } catch (_err) {
        // ignore if list is unmounted
      }
    }, delayMs);
  }

  private isDrawerRoot(): boolean {
    return this.isEmbeddedInHomeTab && this.uiState.isDrawerMode();
  }

  private hasAnyPopover(): boolean {
    return this.showAttachTray || this.showSendModePopover || this.showMoreMenu || this.showQuickSwitcher;
  }

  private clearPopovers(): void {
    this.showAttachTray = false;
    this.showSendModePopover = false;
    this.showMoreMenu = false;
    this.showQuickSwitcher = false;
  }

  private openTelemetryOverlay(): void {
    if (this.uiState.currentConvId.trim().length === 0) {
      return;
    }
    this.store.refreshCurrentChatTelemetry();
    this.clearPopovers();
    this.showStepsOverlay = true;
  }

  private toggleTelemetryOverlay(): void {
    if (this.showStepsOverlay) {
      this.showStepsOverlay = false;
      return;
    }
    this.openTelemetryOverlay();
  }

  private getEffectiveTargetMode(): TargetMode {
    if (this.uiState.currentConvId.trim().length === 0) {
      return TargetMode.NEW;
    }
    if (
      this.uiState.isCurrentConversationActiveOnDesktop() &&
      this.uiState.targetMode === TargetMode.CURRENT
    ) {
      return TargetMode.CONTINUE;
    }
    return this.uiState.targetMode;
  }

  private getModeShortText(): string {
    const mode = this.getEffectiveTargetMode();
    if (mode === TargetMode.CONTINUE) {
      return this.uiState.isCurrentConversationActiveOnDesktop() ? '续发' : '接力';
    }
    if (mode === TargetMode.CURRENT) {
      return '当前';
    }
    return '新建';
  }

  private getModeSymbol(): Resource {
    const mode = this.getEffectiveTargetMode();
    if (mode === TargetMode.CURRENT) {
      return $r('sys.symbol.display');
    }
    if (mode === TargetMode.NEW) {
      return $r('sys.symbol.plus');
    }
    return $r('sys.symbol.arrow_clockwise');
  }

  private canSendNow(): boolean {
    return (
      !this.uiState.isSending &&
      (this.uiState.composerText.trim().length > 0 || this.uiState.pendingImages.length > 0)
    );
  }

  private isDesktopBusy(): boolean {
    if (this.uiState.isCurrentConversationRunning()) {
      return true;
    }
    return this.uiState.bridgeStatus !== null && this.uiState.bridgeStatus.desktopBusy;
  }

  private getComposerBottomOffsetVp(): number {
    if (this.uiState.keyboardHeightVp > 60) {
      return this.uiState.keyboardHeightVp + 8;
    }
    if (this.isEmbeddedInHomeTab && this.uiState.shouldShowFloatingNavBar()) {
      // Exact 10vp breathing gap above near-full-width floating pill nav bar
      return this.uiState.getNavBarClearanceVp();
    }
    return Math.max(14, this.uiState.navIndicatorHeightVp + 8);
  }

  private getPopoverBottomOffsetVp(): number {
    const base = Math.max(this.getComposerBottomOffsetVp() + 64, this.composerDockHeightVp - 18);
    return base + 8;
  }

  private getListBottomPaddingVp(): number {
    const base = Math.max(this.getComposerBottomOffsetVp() + 82, this.composerDockHeightVp + 14);
    const trayExtra = this.showAttachTray ? 150 : 0;
    return base + trayExtra;
  }

  private getLatestAssistantId(): string {
    for (let i = this.uiState.messages.length - 1; i >= 0; i--) {
      if (this.uiState.messages[i].role === 'assistant') {
        return this.uiState.messages[i].id;
      }
    }
    return '';
  }

  private handleSend(): void {
    if (!this.canSendNow()) {
      return;
    }
    this.clearPopovers();
    this.store.sendMessage();
  }

  private getQuickSwitchRunning(): ConversationItem[] {
    const out: ConversationItem[] = [];
    for (let i = 0; i < this.uiState.conversations.length; i++) {
      if (this.uiState.conversations[i].runState === 'RUN_STATE_RUNNING') {
        out.push(this.uiState.conversations[i]);
      }
    }
    return out;
  }

  private getQuickSwitchSameProject(): ConversationItem[] {
    const pid = this.uiState.currentConvProjectId.trim();
    if (pid.length === 0) {
      return [];
    }
    const out: ConversationItem[] = [];
    for (let i = 0; i < this.uiState.conversations.length && out.length < 8; i++) {
      const c = this.uiState.conversations[i];
      if (c.projectId === pid && c.runState !== 'RUN_STATE_RUNNING') {
        out.push(c);
      }
    }
    return out;
  }

  private getQuickSwitchOthers(
    running: ConversationItem[],
    sameProject: ConversationItem[],
  ): ConversationItem[] {
    const shown: Set<string> = new Set<string>();
    for (let i = 0; i < running.length; i++) {
      shown.add(running[i].id);
    }
    for (let i = 0; i < sameProject.length; i++) {
      shown.add(sameProject[i].id);
    }
    const out: ConversationItem[] = [];
    for (let i = 0; i < this.uiState.conversations.length && out.length < 8; i++) {
      const c = this.uiState.conversations[i];
      if (!shown.has(c.id)) {
        out.push(c);
      }
    }
    return out;
  }

  private getReversedSteps(telemetry: ChatSessionTelemetry | null): StepTelemetry[] {
    if (telemetry === null || telemetry.recentSteps.length === 0) {
      return [];
    }
    const out: StepTelemetry[] = [];
    for (let i = telemetry.recentSteps.length - 1; i >= 0; i--) {
      out.push(telemetry.recentSteps[i]);
    }
    return out;
  }

  private getDeliveryChipColor(status: string): string {
    if (status === 'delivered') {
      return this.colors.emerald;
    }
    if (status === 'failed' || status === 'cancelled') {
      return this.colors.dangerRed;
    }
    return this.colors.warnAmber;
  }

  private getDeliveryChipBg(status: string): string {
    if (status === 'delivered') {
      return this.colors.emeraldSoft;
    }
    if (status === 'failed' || status === 'cancelled') {
      return this.colors.dangerRedSoft;
    }
    return this.colors.warnAmberSoft;
  }

  private getDeliveryChipLabel(item: DeliveryItem): string {
    const pos = item.queuePosition > 0 ? `（第 ${item.queuePosition} 位）` : '';
    if (item.status === 'queued') {
      if (item.waitReason === 'desktop_busy') {
        return `当前会话执行中，已排队${pos}，完成后自动原位发送`;
      }
      if (item.waitReason === 'target_panel_offline') {
        return '目标会话空闲，请在电脑切换到该窗口并打开 AgyPocket 面板即可秒发（严禁误注其他窗口）';
      }
      if (item.waitReason === 'manual_approval') {
        return `已入队${pos}，等待电脑端确认注入`;
      }
      return item.continuationMode === 'relay'
        ? `已入队${pos}，等待开启接力续写`
        : `已入队${pos}，等待电脑侧边栏发送`;
    }
    if (item.status === 'dispatching') {
      return '正在送入电脑对话';
    }
    if (item.status === 'delivered') {
      return item.continuationMode === 'relay' ? '已送达（接力续写会话）' : '已送达电脑对话';
    }
    if (item.status === 'failed') {
      return `送达失败：${item.error.trim().length > 0 ? item.error.trim() : '未知错误'}`;
    }
    if (item.status === 'cancelled') {
      return '已在电脑端取消';
    }
    return item.status;
  }

  private getStepRailColor(step: StepTelemetry): string {
    if (step.isCompaction) {
      return this.colors.warnAmber;
    }
    if (step.isSubagent) {
      return this.colors.subagentSlate;
    }
    return this.colors.emerald;
  }

  private getStepSpeedText(step: StepTelemetry): string {
    const parts: string[] = [];
    if (step.tps !== null) {
      parts.push(`${step.tps.toFixed(1)} t/s`);
    }
    if (step.ttftSec !== null) {
      parts.push(`${step.ttftSec.toFixed(1)}s`);
    }
    return parts.length > 0 ? parts.join(' · ') : '--';
  }

  @Builder
  private HeaderTelemetryPill(telemetry: ChatSessionTelemetry | null, projectName: string) {
    Row({ space: 3.5 }) {
      SymbolGlyph($r('sys.symbol.display'))
        .fontSize(10.5)
        .fontColor([this.showStepsOverlay ? this.colors.inkPrimary : this.colors.inkSecondary])

      if (this.uiState.wsConnected && this.uiState.isCurrentConversationRunning()) {
        WorkBuddyEmeraldDot({
          colors: this.colors,
          active: true,
          pulse: true,
          dotSize: 6,
        })
      } else {
        Column()
          .width(6)
          .height(6)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(
            !this.uiState.wsConnected
              ? this.colors.dangerRed
              : (this.uiState.currentConvId.trim().length === 0
                ? this.colors.inkTertiary
                : this.colors.emerald),
          )
      }

      // Narrow 360vp guard: projectName truncates gracefully so metrics never clip or wrap
      Text(projectName)
        .fontSize(11)
        .fontWeight(FontWeight.Medium)
        .fontColor(this.showStepsOverlay ? this.colors.inkPrimary : this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .constraintSize({ maxWidth: 86 })

      if (
        this.uiState.currentConvId.trim().length > 0 &&
        telemetry !== null &&
        (telemetry.usedPct !== null || telemetry.tps !== null || telemetry.avgTps !== null)
      ) {
        if (telemetry.usedPct !== null) {
          Text('·')
            .fontSize(11)
            .fontColor(this.colors.inkTertiary)
          Text(`${Math.round(Math.max(0, Math.min(100, telemetry.usedPct)))}%`)
            .fontSize(11)
            .fontWeight(600)
            .fontColor(
              telemetry.usedPct >= 82
                ? this.colors.dangerRed
                : (telemetry.usedPct >= 65 ? this.colors.warnAmber : this.colors.inkPrimary),
            )
            .maxLines(1)
        }
        if ((telemetry.tps !== null ? telemetry.tps : telemetry.avgTps) !== null) {
          Text('·')
            .fontSize(11)
            .fontColor(this.colors.inkTertiary)
          Text(`${(telemetry.tps !== null ? telemetry.tps : telemetry.avgTps)!.toFixed(1)}t/s`)
            .fontSize(11)
            .fontWeight(this.uiState.isCurrentConversationRunning() ? 600 : FontWeight.Medium)
            .fontColor(
              this.uiState.isCurrentConversationRunning()
                ? this.colors.emerald
                : this.colors.inkSecondary,
            )
            .maxLines(1)
        }
      } else {
        Text('·')
          .fontSize(11)
          .fontColor(this.colors.inkTertiary)
        Text(
          this.uiState.currentConvId.trim().length === 0
            ? '就绪'
            : this.uiState.isCurrentConversationRunning()
              ? '执行中'
              : this.uiState.getStatusLabel(),
        )
          .fontSize(11)
          .fontWeight(this.uiState.isCurrentConversationRunning() ? 600 : FontWeight.Medium)
          .fontColor(
            !this.uiState.wsConnected
              ? this.colors.dangerRed
              : (this.uiState.isCurrentConversationRunning()
                ? this.colors.emerald
                : this.colors.inkSecondary),
          )
          .maxLines(1)
      }

      if (this.uiState.currentConvId.trim().length > 0) {
        SymbolGlyph($r('sys.symbol.chevron_right'))
          .fontSize(10.5)
          .fontColor([this.showStepsOverlay ? this.colors.emerald : this.colors.inkTertiary])
      }
    }
    .padding({
      left: 7,
      right: this.uiState.currentConvId.trim().length > 0 ? 5 : 8,
      top: 3,
      bottom: 3,
    })
    .borderRadius(WorkBuddyRadii.PILL)
    .backgroundColor(this.colors.surface)
    .border({
      width: this.showStepsOverlay ? 1.2 : 1,
      color: this.showStepsOverlay ? this.colors.emerald : this.colors.subtleBorder,
    })
    .shadow(
      this.showStepsOverlay
        ? { radius: 14, color: 'rgba(0, 168, 133, 0.34)', offsetX: 0, offsetY: 2 }
        : (this.colors.isDark
          ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
          : { radius: 6, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 }),
    )
    .scale({
      x: this.showStepsOverlay ? 1.03 : 1,
      y: this.showStepsOverlay ? 1.03 : 1,
    })
    .opacity(
      !this.showStepsOverlay &&
        !this.uiState.isCurrentConversationRunning() &&
        this.uiState.preferences.chatNotchAutoHide
        ? 0.78
        : 1,
    )
    .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.FastOutSlowIn })
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      if (this.uiState.currentConvId.trim().length > 0) {
        this.toggleTelemetryOverlay();
      }
    })
  }

  @Builder
  private SendModeOptionRow(
    symbolRes: Resource,
    title: string,
    desc: string,
    selected: boolean,
    isEnabled: boolean,
    onSelect: () => void,
  ) {
    Row({ space: 10 }) {
      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph(symbolRes)
          .fontSize(15)
          .fontColor([this.colors.inkPrimary])
          .fontWeight(FontWeight.Medium)
      }
      .width(30)
      .height(30)
      .borderRadius(9)
      .backgroundColor(this.colors.surface)
      .border({ width: 1, color: this.colors.subtleBorder })

      Column({ space: 2 }) {
        Text(title)
          .fontSize(14)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
        Text(desc)
          .fontSize(12)
          .lineHeight(16.5)
          .fontColor(this.colors.inkSecondary)
      }
      .layoutWeight(1)
      .alignItems(HorizontalAlign.Start)

      if (selected) {
        SymbolGlyph($r('sys.symbol.checkmark'))
          .fontSize(15)
          .fontColor([this.colors.emerald])
          .fontWeight(FontWeight.Bold)
      }
    }
    .width('100%')
    .padding({ left: 11, right: 11, top: 10, bottom: 10 })
    .borderRadius(14)
    .backgroundColor(selected ? this.colors.muted : Color.Transparent)
    .opacity(isEnabled ? 1 : 0.42)
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      if (isEnabled) {
        onSelect();
      }
    })
  }

  @Builder
  private SendModePopoverCard(projectName: string) {
    Column({ space: 4 }) {
      Row() {
        Text('发送目标模式')
          .fontSize(12)
          .fontWeight(600)
          .fontColor(this.colors.inkSecondary)

        Blank()

        Text(this.uiState.getWaitUntilDesktopIdle() ? '防误注保护已开启' : '即时注入')
          .fontSize(10.5)
          .fontWeight(600)
          .fontColor(
            this.uiState.getWaitUntilDesktopIdle() ? this.colors.emerald : this.colors.inkSecondary,
          )
          .backgroundColor(
            this.uiState.getWaitUntilDesktopIdle() ? this.colors.emeraldSoft : this.colors.muted,
          )
          .borderRadius(WorkBuddyRadii.PILL)
          .padding({ left: 8, right: 8, top: 2.5, bottom: 2.5 })
      }
      .width('100%')
      .padding({ left: 6, right: 6, top: 2, bottom: 6 })
      .alignItems(VerticalAlign.Center)

      if (this.uiState.currentConvId.trim().length > 0) {
        this.SendModeOptionRow(
          $r('sys.symbol.arrow_clockwise'),
          this.uiState.isCurrentConversationActiveOnDesktop() ? '直接续发' : '接力续写',
          this.uiState.isCurrentConversationActiveOnDesktop()
            ? '已对齐电脑当前打开会话，直接续接发送'
            : '自动定位本会话或带入上下文续聊，绝不静默误注其他窗口',
          this.getEffectiveTargetMode() === TargetMode.CONTINUE,
          true,
          () => {
            this.store.setTargetMode(TargetMode.CONTINUE);
            this.showSendModePopover = false;
          },
        )

        this.SendModeOptionRow(
          $r('sys.symbol.display'),
          '电脑当前',
          this.uiState.isCurrentConversationActiveOnDesktop()
            ? '当前会话已在电脑端打开，使用「直接续发」即可'
            : '直接送达电脑端 Antigravity 当前激活会话',
          this.getEffectiveTargetMode() === TargetMode.CURRENT,
          !this.uiState.isCurrentConversationActiveOnDesktop(),
          () => {
            this.store.setTargetMode(TargetMode.CURRENT);
            this.showSendModePopover = false;
          },
        )
      }

      this.SendModeOptionRow(
        $r('sys.symbol.plus'),
        '新建对话',
        `在「${projectName}」工作区下开启全新独立会话`,
        this.getEffectiveTargetMode() === TargetMode.NEW,
        true,
        () => {
          this.store.setTargetMode(TargetMode.NEW);
          this.showSendModePopover = false;
        },
      )
    }
    .width('100%')
    .padding(12)
    .borderRadius(WorkBuddyRadii.CARD_LARGE)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.sheetBorder })
    .shadow({
      radius: this.colors.isDark ? 20 : 18,
      color: this.colors.shadowNav,
      offsetX: 0,
      offsetY: 6,
    })
  }

  @Builder
  private ImageAttachTrayCard() {
    Column({ space: 10 }) {
      Row() {
        Text('添加图片附件')
          .fontSize(12)
          .fontWeight(600)
          .fontColor(this.colors.inkSecondary)
        Blank()
        Text(`已选 ${this.uiState.pendingImages.length} / ${MAX_PENDING_IMAGES_LIMIT} 张`)
          .fontSize(11.5)
          .fontWeight(FontWeight.Medium)
          .fontColor(this.colors.inkSecondary)
      }
      .width('100%')
      .padding({ left: 2, right: 2 })

      Row({ space: 10 }) {
        // Camera tile
        Row({ space: 10 }) {
          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph($r('sys.symbol.camera'))
              .fontSize(18)
              .fontColor([this.colors.inkPrimary])
          }
          .width(36)
          .height(36)
          .borderRadius(11)
          .backgroundColor(this.colors.surface)

          Column({ space: 2 }) {
            Text('拍照')
              .fontSize(13.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
            Text('拍摄屏幕或笔记')
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)
        }
        .layoutWeight(1)
        .padding({ left: 11, right: 11, top: 12, bottom: 12 })
        .borderRadius(16)
        .backgroundColor(this.colors.muted)
        .border({ width: 1, color: this.colors.subtleBorder })
        .alignItems(VerticalAlign.Center)
        .onClick(() => {
          this.showAttachTray = false;
          this.store.takePendingPhoto();
        })

        // Gallery tile
        Row({ space: 10 }) {
          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph($r('sys.symbol.picture'))
              .fontSize(18)
              .fontColor([this.colors.inkPrimary])
          }
          .width(36)
          .height(36)
          .borderRadius(11)
          .backgroundColor(this.colors.surface)

          Column({ space: 2 }) {
            Text('相册')
              .fontSize(13.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
            Text('最多选 6 张截图')
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)
        }
        .layoutWeight(1)
        .padding({ left: 11, right: 11, top: 12, bottom: 12 })
        .borderRadius(16)
        .backgroundColor(this.colors.muted)
        .border({ width: 1, color: this.colors.subtleBorder })
        .alignItems(VerticalAlign.Center)
        .onClick(() => {
          this.showAttachTray = false;
          this.store.pickPendingImages();
        })
      }
      .width('100%')

      Text('仅支持图片 · 自动压缩长边至 1600px JPEG (≤16MB)')
        .fontSize(11)
        .fontColor(this.colors.inkTertiary)
        .padding({ left: 2, right: 2 })
        .width('100%')
    }
    .width('100%')
    .padding(12)
    .borderRadius(WorkBuddyRadii.CARD_LARGE)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.sheetBorder })
    .shadow({
      radius: this.colors.isDark ? 20 : 18,
      color: this.colors.shadowNav,
      offsetX: 0,
      offsetY: 6,
    })
  }

  @Builder
  private MoreMenuRow(
    symbolRes: Resource,
    label: string,
    badge: string,
    isEnabled: boolean,
    onAction: () => void,
  ) {
    Row({ space: 10 }) {
      SymbolGlyph(symbolRes)
        .fontSize(16)
        .fontColor([this.colors.inkPrimary])
        .fontWeight(FontWeight.Medium)

      Text(label)
        .fontSize(13.5)
        .fontWeight(FontWeight.Medium)
        .fontColor(this.colors.inkPrimary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .layoutWeight(1)

      if (badge.length > 0) {
        Text(badge)
          .fontSize(10.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.colors.warnAmber)
          .backgroundColor(this.colors.warnAmberSoft)
          .borderRadius(WorkBuddyRadii.PILL)
          .padding({ left: 6, right: 6, top: 1.5, bottom: 1.5 })
      }
    }
    .width('100%')
    .padding({ left: 11, right: 11, top: 10, bottom: 10 })
    .borderRadius(12)
    .opacity(isEnabled ? 1 : 0.42)
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      if (isEnabled) {
        onAction();
      }
    })
  }

  @Builder
  private MoreMenuPopoverCard() {
    Column({ space: 2 }) {
      this.MoreMenuRow(
        $r('sys.symbol.arrow_clockwise'),
        '刷新当前会话',
        '',
        this.uiState.currentConvId.trim().length > 0,
        () => {
          this.clearPopovers();
          this.store.refreshCurrentConversation();
        },
      )

      this.MoreMenuRow(
        $r('sys.symbol.clock'),
        '按步遥测明细',
        '',
        this.uiState.currentConvId.trim().length > 0,
        () => {
          this.openTelemetryOverlay();
        },
      )

      this.MoreMenuRow(
        $r('sys.symbol.paperplane'),
        '送达队列（只读）',
        this.uiState.getPendingQueueCount() > 0 ? `${this.uiState.getPendingQueueCount()}` : '',
        true,
        () => {
          this.clearPopovers();
          this.store.openQueueSheet();
        },
      )

      Row() {
        Column()
          .width('100%')
          .height(0.8)
          .backgroundColor(this.colors.hairline)
      }
      .width('100%')
      .padding({ left: 10, right: 10, top: 4, bottom: 4 })

      this.MoreMenuRow(
        $r('sys.symbol.gearshape'),
        '伴侣与导航设置',
        '',
        true,
        () => {
          this.clearPopovers();
          if (!this.isEmbeddedInHomeTab) {
            this.store.navigateBackToHome();
          }
          this.store.selectTab(MainTab.SETTINGS);
        },
      )
    }
    .width(220)
    .padding(6)
    .borderRadius(18)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.sheetBorder })
    .shadow({
      radius: this.colors.isDark ? 20 : 18,
      color: this.colors.shadowNav,
      offsetX: 0,
      offsetY: 6,
    })
  }

  @Builder
  private QuickSwitchRow(conv: ConversationItem) {
    Row({ space: 8 }) {
      Column({ space: 2 }) {
        Row({ space: 4 }) {
          Text(conv.title.trim().length > 0 ? conv.title : '未命名会话')
            .fontSize(13.5)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)

          if (conv.pinned) {
            SymbolGlyph($r('sys.symbol.pin'))
              .fontSize(11.5)
              .fontColor([this.colors.inkTertiary])
          }
          if (conv.starred) {
            SymbolGlyph($r('sys.symbol.star'))
              .fontSize(12)
              .fontColor([this.colors.inkTertiary])
          }
        }
        .width('100%')
        .alignItems(VerticalAlign.Center)

        Row({ space: 6 }) {
          if (
            this.uiState.activeDesktopConvId.trim().length > 0 &&
            conv.id === this.uiState.activeDesktopConvId
          ) {
            Text('桌面当前')
              .fontSize(9.5)
              .fontWeight(600)
              .fontColor(this.colors.emerald)
              .backgroundColor(this.colors.emeraldSoft)
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 5.5, right: 5.5, top: 1, bottom: 1 })
              .maxLines(1)
          }

          Text(
            `${conv.projectName.trim().length > 0 ? conv.projectName : '本地项目'} · ${conv.runState === 'RUN_STATE_RUNNING' ? '运行中' : (formatRelativeTime(conv.updateTime).length > 0 ? formatRelativeTime(conv.updateTime) : '空闲')}`,
          )
            .fontSize(11.5)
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

      if (conv.runState === 'RUN_STATE_RUNNING') {
        WorkBuddyEmeraldDot({
          colors: this.colors,
          active: true,
          pulse: true,
          dotSize: 7.5,
        })
      } else if (conv.id === this.uiState.currentConvId) {
        SymbolGlyph($r('sys.symbol.checkmark'))
          .fontSize(14)
          .fontColor([this.colors.emerald])
          .fontWeight(FontWeight.Bold)
      }
    }
    .width('100%')
    .padding({ left: 10, right: 10, top: 9, bottom: 9 })
    .borderRadius(13)
    .backgroundColor(conv.id === this.uiState.currentConvId ? this.colors.muted : Color.Transparent)
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      this.clearPopovers();
      if (conv.id !== this.uiState.currentConvId) {
        this.store.selectConversation(
          conv.id,
          conv.projectId,
          this.uiState.activeProjectId.trim().length > 0,
        );
      }
    })
  }

  @Builder
  private QuickSwitcherPopoverCard() {
    Column({ space: 6 }) {
      Row() {
        Text('速切项目与会话')
          .fontSize(12)
          .fontWeight(600)
          .fontColor(this.colors.inkSecondary)

        Blank()

        Row({ space: 3 }) {
          SymbolGlyph($r('sys.symbol.plus'))
            .fontSize(11.5)
            .fontColor([this.colors.inkPrimary])
          Text('新建')
            .fontSize(11)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
        }
        .padding({ left: 9, right: 9, top: 4, bottom: 4 })
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.colors.muted)
        .alignItems(VerticalAlign.Center)
        .onClick(() => {
          this.clearPopovers();
          this.store.startNewChat(this.uiState.currentConvProjectId, !this.isEmbeddedInHomeTab);
        })
      }
      .width('100%')
      .padding({ left: 8, right: 6, top: 2, bottom: 2 })
      .alignItems(VerticalAlign.Center)

      Scroll() {
        Column({ space: 2 }) {
          if (this.getQuickSwitchRunning().length > 0) {
            Text(`运行中 (${this.getQuickSwitchRunning().length})`)
              .fontSize(11)
              .fontWeight(600)
              .fontColor(this.colors.inkTertiary)
              .width('100%')
              .padding({ left: 8, right: 8, top: 6, bottom: 3 })

            ForEach(
              this.getQuickSwitchRunning(),
              (conv: ConversationItem) => {
                this.QuickSwitchRow(conv)
              },
              (conv: ConversationItem) => `qs_run_${conv.id}`,
            )
          }

          if (this.getQuickSwitchSameProject().length > 0) {
            Text(
              this.uiState.currentConvProjectName.trim().length > 0
                ? this.uiState.currentConvProjectName
                : '当前项目',
            )
              .fontSize(11)
              .fontWeight(600)
              .fontColor(this.colors.inkTertiary)
              .width('100%')
              .padding({ left: 8, right: 8, top: 8, bottom: 3 })

            ForEach(
              this.getQuickSwitchSameProject(),
              (conv: ConversationItem) => {
                this.QuickSwitchRow(conv)
              },
              (conv: ConversationItem) => `qs_proj_${conv.id}`,
            )
          }

          if (
            this.getQuickSwitchOthers(
              this.getQuickSwitchRunning(),
              this.getQuickSwitchSameProject(),
            ).length > 0
          ) {
            Text('最近其他会话')
              .fontSize(11)
              .fontWeight(600)
              .fontColor(this.colors.inkTertiary)
              .width('100%')
              .padding({ left: 8, right: 8, top: 8, bottom: 3 })

            ForEach(
              this.getQuickSwitchOthers(
                this.getQuickSwitchRunning(),
                this.getQuickSwitchSameProject(),
              ),
              (conv: ConversationItem) => {
                this.QuickSwitchRow(conv)
              },
              (conv: ConversationItem) => `qs_other_${conv.id}`,
            )
          }
        }
        .width('100%')
      }
      .constraintSize({ maxHeight: 340 })
      .scrollBar(BarState.Off)
    }
    .width('100%')
    .padding(10)
    .borderRadius(WorkBuddyRadii.CARD_LARGE)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.sheetBorder })
    .shadow({
      radius: this.colors.isDark ? 20 : 18,
      color: this.colors.shadowNav,
      offsetX: 0,
      offsetY: 6,
    })
  }

  @Builder
  private TelemetryKpiTile(label: string, val: string, valColor: string, sub: string) {
    Column({ space: 2 }) {
      Text(label)
        .fontSize(11)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(val)
        .fontSize(16.5)
        .fontWeight(FontWeight.Bold)
        .fontColor(valColor)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(sub)
        .fontSize(10.5)
        .fontColor(this.colors.inkTertiary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .layoutWeight(1)
    .padding({ left: 11, right: 11, top: 10, bottom: 10 })
    .borderRadius(14)
    .backgroundColor(this.colors.canvas)
    .border({ width: 1, color: this.colors.subtleBorder })
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  private TelemetryStepRow(step: StepTelemetry) {
    Column({ space: 4 }) {
      // Row 1: #index + model | speed · ttft
      Row({ space: 6 }) {
        Text(`#${step.index}`)
          .fontFamily('monospace')
          .fontSize(11)
          .fontWeight(600)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)

        Text(step.model.trim().length > 0 ? step.model : '--')
          .fontSize(12.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        Text(this.getStepSpeedText(step))
          .fontSize(11.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      // Row 2: context / thinking / response tokens
      Text(
        `上下文 ${formatStepTokensShort(step.getContextTokens())} · 思考 ${formatStepTokensShort(step.thinkingTokens)} · 回复 ${formatStepTokensShort(step.getResponseTokens())}`,
      )
        .fontSize(11)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .width('100%')

      // Row 3: optional kind badge + cache hit + cost
      Row({ space: 6 }) {
        if (step.isCompaction) {
          Text('Compaction')
            .fontSize(10)
            .fontWeight(600)
            .fontColor(this.colors.warnAmber)
            .backgroundColor(this.colors.warnAmberSoft)
            .borderRadius(6)
            .padding({ left: 6.5, right: 6.5, top: 2, bottom: 2 })
            .maxLines(1)
        } else if (step.isSubagent) {
          Text('Subagent')
            .fontSize(10)
            .fontWeight(600)
            .fontColor(this.colors.subagentSlate)
            .backgroundColor(this.colors.subagentSlateSoft)
            .borderRadius(6)
            .padding({ left: 6.5, right: 6.5, top: 2, bottom: 2 })
            .maxLines(1)
        } else if (step.anomalyKind !== null && step.anomalyKind.length > 0) {
          Text(step.anomalyKind)
            .fontSize(10)
            .fontWeight(600)
            .fontColor(this.colors.dangerRed)
            .backgroundColor(this.colors.dangerRedSoft)
            .borderRadius(6)
            .padding({ left: 6.5, right: 6.5, top: 2, bottom: 2 })
            .maxLines(1)
        }

        Text(
          step.cacheHitPct !== null
            ? `缓存命中 ${step.cacheHitPct.toFixed(1)}%`
            : '缓存命中 --',
        )
          .fontSize(11)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        Text(step.costUsd !== null ? `$${step.costUsd.toFixed(3)}` : '--')
          .fontSize(11.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
    }
    .width('100%')
    .padding({ left: 11, right: 12, top: 9, bottom: 9 })
    .borderRadius(14)
    .backgroundColor(this.colors.canvas)
    .border({
      width: { left: 3.5, top: 1, right: 1, bottom: 1 },
      color: {
        left: this.getStepRailColor(step),
        top: this.colors.subtleBorder,
        right: this.colors.subtleBorder,
        bottom: this.colors.subtleBorder,
      },
    })
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  private LegendItem(dotColor: string, label: string) {
    Row({ space: 5 }) {
      Column()
        .width(7.5)
        .height(7.5)
        .borderRadius(2.5)
        .backgroundColor(dotColor)
      Text(label)
        .fontSize(11)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
    }
    .margin({ right: 12, bottom: 4 })
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private CenteredStepsTelemetryOverlay(telemetry: ChatSessionTelemetry | null) {
    Stack({ alignContent: Alignment.Center }) {
      // Frosted dark modal scrim
      Column()
        .width('100%')
        .height('100%')
        .backgroundColor(this.colors.scrimModal)
        .onClick(() => {
          this.showStepsOverlay = false;
        })

      // Centered Ceramic Telemetry Card
      Column() {
        // Card Header
        Row({ space: 6 }) {
          Column({ space: 2 }) {
            Text(
              this.uiState.currentConvTitle.trim().length > 0
                ? this.uiState.currentConvTitle
                : (telemetry !== null && telemetry.title.trim().length > 0
                  ? telemetry.title
                  : '当前会话调用明细'),
            )
              .fontSize(15.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })

            Text(
              `${this.uiState.currentConvProjectName.trim().length > 0 ? `${this.uiState.currentConvProjectName} · ` : ''}${telemetry !== null ? telemetry.stepCount : 0} 步 · ${telemetry !== null && telemetry.model.trim().length > 0 ? telemetry.model : '--'}`,
            )
              .fontSize(11.5)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)

          Text(this.uiState.isCurrentConversationRunning() ? '生成中' : '已就绪')
            .fontSize(11)
            .fontWeight(600)
            .fontColor(
              this.uiState.isCurrentConversationRunning()
                ? this.colors.warnAmber
                : this.colors.emerald,
            )
            .backgroundColor(
              this.uiState.isCurrentConversationRunning()
                ? this.colors.warnAmberSoft
                : this.colors.emeraldSoft,
            )
            .borderRadius(WorkBuddyRadii.PILL)
            .padding({ left: 8.5, right: 8.5, top: 3.5, bottom: 3.5 })
            .maxLines(1)

          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph($r('sys.symbol.arrow_clockwise'))
              .fontSize(13)
              .fontColor([this.colors.inkSecondary])
          }
          .width(28)
          .height(28)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(this.colors.muted)
          .onClick(() => {
            this.store.refreshCurrentChatTelemetry();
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
            this.showStepsOverlay = false;
          })
        }
        .width('100%')
        .padding({ left: 16, right: 12, top: 15, bottom: 12 })
        .alignItems(VerticalAlign.Center)

        Column()
          .width('100%')
          .height(1)
          .backgroundColor(this.colors.hairline)

        // Card Body: 2x2 KPI + Reversed Steps + Flex Wrap Legend
        Column({ space: 10 }) {
          Column({ space: 8 }) {
            Row({ space: 8 }) {
              this.TelemetryKpiTile(
                '上下文窗口',
                telemetry !== null && telemetry.usedPct !== null
                  ? `${Math.round(Math.max(0, Math.min(100, telemetry.usedPct)))}%`
                  : '--',
                telemetry !== null && telemetry.usedPct !== null && telemetry.usedPct >= 82
                  ? this.colors.dangerRed
                  : (telemetry !== null && telemetry.usedPct !== null && telemetry.usedPct >= 65
                    ? this.colors.warnAmber
                    : this.colors.inkPrimary),
                telemetry !== null &&
                  telemetry.contextTokens !== null &&
                  telemetry.limitTokens !== null
                  ? `${formatStepTokensShort(telemetry.contextTokens)} / ${formatStepTokensShort(telemetry.limitTokens)} tokens`
                  : '当前会话窗口占比',
              )

              this.TelemetryKpiTile(
                '平均输出速率',
                telemetry !== null &&
                  (telemetry.avgTps !== null || telemetry.tps !== null)
                  ? `${(telemetry.avgTps !== null ? telemetry.avgTps : telemetry.tps)!.toFixed(1)} t/s`
                  : '--',
                telemetry !== null && (telemetry.avgTps !== null || telemetry.tps !== null)
                  ? this.colors.emerald
                  : this.colors.inkPrimary,
                telemetry !== null &&
                  (telemetry.avgTtftSec !== null || telemetry.ttftSec !== null)
                  ? `平均 TTFT ${(telemetry.avgTtftSec !== null ? telemetry.avgTtftSec : telemetry.ttftSec)!.toFixed(1)}s`
                  : '输出吞吐速率',
              )
            }
            .width('100%')

            Row({ space: 8 }) {
              this.TelemetryKpiTile(
                '缓存命中率',
                telemetry !== null && telemetry.cacheHitPct !== null
                  ? `${telemetry.cacheHitPct.toFixed(1)}%`
                  : '--',
                this.colors.inkPrimary,
                telemetry !== null && telemetry.savedCostUsd > 0
                  ? `已节省 $${telemetry.savedCostUsd.toFixed(3)}`
                  : (telemetry !== null && telemetry.totalTokens > 0
                    ? `累计 ${formatCompactTokens(telemetry.totalTokens)} tokens`
                    : '提示词缓存命中'),
              )

              this.TelemetryKpiTile(
                '会话累计估算',
                telemetry !== null ? `$${telemetry.costUsd.toFixed(3)}` : '--',
                this.colors.inkPrimary,
                telemetry !== null && telemetry.stepCount > 0
                  ? `共 ${telemetry.stepCount} 次模型调用`
                  : '等待调用账本同步',
              )
            }
            .width('100%')
          }
          .width('100%')

          if (this.getReversedSteps(telemetry).length === 0) {
            Column() {
              Text('暂无当前会话的调用步骤记录')
                .fontSize(13)
                .fontColor(this.colors.inkSecondary)
            }
            .width('100%')
            .padding({ top: 26, bottom: 26, left: 16, right: 16 })
            .borderRadius(14)
            .backgroundColor(this.colors.canvas)
            .border({ width: 1, color: this.colors.subtleBorder })
            .alignItems(HorizontalAlign.Center)
          } else {
            Scroll() {
              Column({ space: 8 }) {
                ForEach(
                  this.getReversedSteps(telemetry),
                  (step: StepTelemetry) => {
                    this.TelemetryStepRow(step)
                  },
                  (step: StepTelemetry) => `st_${step.index}_${step.createdAtMs}`,
                )
              }
              .width('100%')
            }
            .width('100%')
            .constraintSize({ maxHeight: 240 })
            .scrollBar(BarState.Off)
          }

          // Flex Wrap Color Legend (360vp safe)
          Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.Center }) {
            this.LegendItem(this.colors.emerald, '常规调用')
            this.LegendItem(this.colors.subagentSlate, 'Subagent')
            this.LegendItem(this.colors.warnAmber, 'Compaction')
          }
          .width('100%')
        }
        .width('100%')
        .padding({ left: 16, right: 16, top: 13, bottom: 14 })
      }
      .width('92%')
      .constraintSize({ maxWidth: 450 })
      .borderRadius(WorkBuddyRadii.SHEET)
      .backgroundColor(this.colors.surface)
      .border({ width: 1, color: this.colors.sheetBorder })
      .shadow({
        radius: this.colors.isDark ? 24 : 20,
        color: this.colors.shadowNav,
        offsetX: 0,
        offsetY: 8,
      })
      .margin({
        top: this.uiState.statusBarHeightVp + 68,
        bottom: Math.max(20, this.uiState.navIndicatorHeightVp + 16),
      })
      .onClick(() => {
        // absorb clicks inside telemetry modal card
      })
    }
    .width('100%')
    .height('100%')
  }

  build() {
    Stack({ alignContent: Alignment.Top }) {
      // 1. Open-Canvas Message Stream / Loading / Empty State
      if (this.uiState.isLoadingMessages && this.uiState.messages.length === 0) {
        Column({ space: 12 }) {
          LoadingProgress()
            .width(26)
            .height(26)
            .color(this.colors.emerald)
          Text('正在同步对话记录')
            .fontSize(13.5)
            .fontColor(this.colors.inkSecondary)
        }
        .width('100%')
        .height('100%')
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .padding({ bottom: 60 })
      } else if (
        this.uiState.messages.length === 0 &&
        this.uiState.deliveryItems.length === 0 &&
        !this.uiState.isCurrentConversationRunning()
      ) {
        Column({ space: 10 }) {
          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph(
              this.uiState.currentConvId.trim().length === 0
                ? $r('sys.symbol.plus')
                : $r('sys.symbol.message'),
            )
              .fontSize(24)
              .fontColor([this.colors.inkPrimary])
          }
          .width(56)
          .height(56)
          .borderRadius(18)
          .backgroundColor(this.colors.surface)
          .border({
            width: this.colors.isDark ? 1 : 0.6,
            color: this.colors.floatingControlBorder,
          })
          .shadow({
            radius: 14,
            color: this.colors.shadowControl,
            offsetX: 0,
            offsetY: 4,
          })

          Text(
            this.uiState.currentConvId.trim().length === 0
              ? `在 ${this.uiState.currentConvProjectName.trim().length > 0 ? this.uiState.currentConvProjectName : '当前项目'} 开启新对话`
              : '暂无对话内容',
          )
            .fontSize(17)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .textAlign(TextAlign.Center)
            .margin({ top: 4 })

          Text(
            this.uiState.currentConvId.trim().length === 0
              ? '发送文本或最多 6 张截图，桌面端 Antigravity 将自动创建新会话并同步实时遥测'
              : '在下方输入问题或发送图片，即可续接当前对话',
          )
            .fontSize(13)
            .lineHeight(20)
            .fontColor(this.colors.inkSecondary)
            .textAlign(TextAlign.Center)
        }
        .width('100%')
        .height('100%')
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .padding({ left: 32, right: 32, bottom: 72 })
      } else {
        List({ space: 18, scroller: this.listScroller }) {
          // Top breathing spacer under floating soft-fade header
          ListItem() {
            Column()
              .width('100%')
              .height(this.uiState.statusBarHeightVp + 82)
          }

          // Messages (natural chronological order, scrolled to bottom)
          ForEach(
            this.uiState.messages,
            (msg: TranscriptMessage) => {
              ListItem() {
                if (msg.role === 'user') {
                  Column({ space: 6 }) {
                    if (msg.attachments.length > 0) {
                      Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.End }) {
                        ForEach(
                          msg.attachments,
                          (att: MediaAttachment, idx: number) => {
                            Column() {
                              AuthenticatedMediaThumb({
                                colors: this.colors,
                                attachment: att,
                                cacheVersion: this.uiState.mediaCacheVersion,
                                thumbWidth: msg.attachments.length === 1 ? 200 : 112,
                                thumbHeight: msg.attachments.length === 1 ? 148 : 104,
                                store: this.store,
                                onTap: () => {
                                  this.store.openImageViewer(msg.attachments, idx);
                                },
                              })
                            }
                            .margin({ left: 6, bottom: 6 })
                          },
                          (att: MediaAttachment) => att.id,
                        )
                      }
                      .width('100%')
                    }

                    if (msg.text.trim().length > 0) {
                      UserBubbleCard({
                        colors: this.colors,
                        text: msg.text,
                        bodyFontFp: chatFontBodyFp(this.uiState.preferences.chatFontSize),
                        lineHeightFp: chatFontLineHeightFp(this.uiState.preferences.chatFontSize),
                      })
                    }

                    if (formatRelativeTime(msg.createdAt).length > 0) {
                      Text(formatRelativeTime(msg.createdAt))
                        .fontSize(11)
                        .fontColor(this.colors.inkTertiary)
                        .padding({ right: 4 })
                    }
                  }
                  .width('100%')
                  .padding({ left: 16, right: 16 })
                  .alignItems(HorizontalAlign.End)
                } else if (msg.role === 'system') {
                  Column({ space: 4 }) {
                    Text(msg.text)
                      .fontSize(13.5)
                      .lineHeight(19.5)
                      .fontColor(this.colors.dangerRed)
                      .width('100%')
                      .padding({ left: 13, right: 13, top: 10, bottom: 10 })
                      .borderRadius(14)
                      .backgroundColor(this.colors.dangerRedSoft)
                      .border({ width: 1, color: 'rgba(230, 89, 90, 0.22)' })

                    if (formatRelativeTime(msg.createdAt).length > 0) {
                      Text(formatRelativeTime(msg.createdAt))
                        .fontSize(11)
                        .fontColor(this.colors.inkTertiary)
                    }
                  }
                  .width('100%')
                  .padding({ left: 18, right: 18 })
                  .alignItems(HorizontalAlign.Start)
                } else {
                  AssistantReplyNode({
                    colors: this.colors,
                    message: msg,
                    bodyFontFp: chatFontBodyFp(this.uiState.preferences.chatFontSize),
                    lineHeightFp: chatFontLineHeightFp(this.uiState.preferences.chatFontSize),
                    collapseThinkingByDefault: this.uiState.preferences.collapseThinkingByDefault,
                    collapseToolsByDefault: this.uiState.preferences.collapseToolsByDefault,
                    isLatestAssistant: msg.id === this.getLatestAssistantId(),
                    telemetryModel: resolveEffectiveTelemetry(this.uiState) !== null
                      ? resolveEffectiveTelemetry(this.uiState)!.model
                      : '',
                    telemetryTps: resolveEffectiveTelemetry(this.uiState) !== null &&
                      resolveEffectiveTelemetry(this.uiState)!.tps !== null
                      ? resolveEffectiveTelemetry(this.uiState)!.tps!
                      : -1,
                    telemetryCostUsd: resolveEffectiveTelemetry(this.uiState) !== null
                      ? resolveEffectiveTelemetry(this.uiState)!.costUsd
                      : -1,
                    canOpenTelemetry: this.uiState.currentConvId.trim().length > 0,
                    cacheVersion: this.uiState.mediaCacheVersion,
                    store: this.store,
                    onOpenTelemetry: () => {
                      this.openTelemetryOverlay();
                    },
                  })
                }
              }
            },
            (msg: TranscriptMessage) => `${msg.id}_${msg.stepIndex !== null ? msg.stepIndex : 0}`,
          )

          // Active Delivery Status Chips
          ForEach(
            this.uiState.deliveryItems,
            (delivery: DeliveryItem) => {
              ListItem() {
                Column({ space: 6 }) {
                  if (delivery.attachments.length > 0 && delivery.status !== 'delivered') {
                    Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.End }) {
                      ForEach(
                        delivery.attachments,
                        (att: MediaAttachment, idx: number) => {
                          Column() {
                            AuthenticatedMediaThumb({
                              colors: this.colors,
                              attachment: att,
                              cacheVersion: this.uiState.mediaCacheVersion,
                              thumbWidth: 96,
                              thumbHeight: 96,
                              store: this.store,
                              onTap: () => {
                                this.store.openImageViewer(delivery.attachments, idx);
                              },
                            })
                          }
                          .margin({ left: 6, bottom: 4 })
                        },
                        (att: MediaAttachment) => att.id,
                      )
                    }
                    .width('100%')
                  }

                  Row({ space: 5 }) {
                    SymbolGlyph(
                      delivery.status === 'delivered'
                        ? $r('sys.symbol.checkmark')
                        : $r('sys.symbol.clock'),
                    )
                      .fontSize(12.5)
                      .fontColor([this.getDeliveryChipColor(delivery.status)])

                    Text(this.getDeliveryChipLabel(delivery))
                      .fontSize(11.5)
                      .fontWeight(FontWeight.Medium)
                      .fontColor(this.getDeliveryChipColor(delivery.status))
                      .maxLines(2)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                      .constraintSize({ maxWidth: 270 })
                  }
                  .padding({ left: 10, right: 10, top: 5.5, bottom: 5.5 })
                  .borderRadius(WorkBuddyRadii.PILL)
                  .backgroundColor(this.getDeliveryChipBg(delivery.status))
                  .alignItems(VerticalAlign.Center)
                  .onClick(() => {
                    if (delivery.status === 'queued' || delivery.status === 'dispatching') {
                      this.store.openQueueSheet();
                    }
                  })
                }
                .width('100%')
                .padding({ left: 16, right: 16 })
                .alignItems(HorizontalAlign.End)
              }
            },
            (delivery: DeliveryItem) => `del_${delivery.id}`,
          )

          // Quiet 3-Dot Running Indicator when desktop AI is actively streaming
          if (this.uiState.isCurrentConversationRunning()) {
            ListItem() {
              QuietRunningIndicator({ colors: this.colors })
            }
          }

          // Bottom clearance spacer so last message & running indicator sit cleanly above composer
          ListItem() {
            Column()
              .width('100%')
              .height(this.getListBottomPaddingVp())
          }
        }
        .width('100%')
        .height('100%')
        .scrollBar(BarState.Off)
      }

      // 2. Tap-to-Dismiss Barrier when any local popover is open
      if (this.hasAnyPopover()) {
        Column()
          .width('100%')
          .height('100%')
          .backgroundColor(Color.Transparent)
          .onClick(() => {
            this.clearPopovers();
          })
      }

      // 3. Bottom Anti-Bleed Soft Fade Curtain + Pure-White Floating Capsule Composer + Upward Popovers
      Stack({ alignContent: Alignment.Bottom }) {
        // 3a. Anti-bleed soft bottom curtain eliminating fragment text in the 10vp gap above nav bar
        Column()
          .width('100%')
          .height(this.composerDockHeightVp + 18)
          .linearGradient({
            direction: GradientDirection.Bottom,
            colors: [
              [this.colors.canvasTransparent, 0.0],
              [this.colors.canvasVeilMid, 0.34],
              [this.colors.canvas, 0.62],
              [this.colors.canvas, 1.0],
            ],
          })
          .hitTestBehavior(HitTestMode.None)

        // 3b. Pure-White Ceramic Floating Composer Capsule (NO mic, NO stop square button!)
        Column() {
          Column({ space: 8 }) {
            // Pending image thumbnails strip + upload status (images <= 6)
            if (
              this.uiState.pendingImages.length > 0 ||
              this.uiState.uploadProgressText.trim().length > 0
            ) {
              Column({ space: 6 }) {
                if (this.uiState.pendingImages.length > 0) {
                  Scroll() {
                    Row({ space: 8 }) {
                      ForEach(
                        this.uiState.pendingImages,
                        (img: PendingImageItem) => {
                          Stack({ alignContent: Alignment.TopEnd }) {
                            Image(img.previewUri.length > 0 ? img.previewUri : img.uri)
                              .width(56)
                              .height(56)
                              .borderRadius(12)
                              .objectFit(ImageFit.Cover)
                              .border({ width: 1, color: this.colors.subtleBorder })

                            Stack({ alignContent: Alignment.Center }) {
                              SymbolGlyph($r('sys.symbol.xmark'))
                                .fontSize(9.5)
                                .fontColor(['#FFFFFF'])
                                .fontWeight(FontWeight.Bold)
                            }
                            .width(19)
                            .height(19)
                            .borderRadius(WorkBuddyRadii.PILL)
                            .backgroundColor('rgba(15, 16, 18, 0.72)')
                            .offset({ x: -3, y: 3 })
                            .onClick(() => {
                              this.store.removePendingImage(img.id);
                            })
                          }
                          .width(56)
                          .height(56)
                        },
                        (img: PendingImageItem) => img.id,
                      )
                    }
                  }
                  .width('100%')
                  .scrollable(ScrollDirection.Horizontal)
                  .scrollBar(BarState.Off)
                }

                if (this.uiState.uploadProgressText.trim().length > 0) {
                  Text(this.uiState.uploadProgressText)
                    .fontSize(11.5)
                    .fontWeight(FontWeight.Medium)
                    .fontColor(this.colors.emerald)
                    .width('100%')
                }
              }
              .width('100%')
              .padding({ left: 4, right: 4 })
            }

            // Main Composer Row: [Send Mode Pill] [Multi-line TextArea] [+ Image] [↑ Send]
            Row({ space: 7 }) {
              // Left Inner Send-Mode Capsule ([↻ 接力 ▾])
              Row({ space: 3 }) {
                SymbolGlyph(this.getModeSymbol())
                  .fontSize(12.5)
                  .fontColor([this.colors.inkPrimary])
                  .fontWeight(FontWeight.Medium)

                Text(this.getModeShortText())
                  .fontSize(12.5)
                  .fontWeight(600)
                  .fontColor(this.colors.inkPrimary)
                  .maxLines(1)

                if (this.uiState.currentConvId.trim().length > 0) {
                  SymbolGlyph($r('sys.symbol.chevron_down'))
                    .fontSize(11.5)
                    .fontColor([this.colors.inkSecondary])
                    .rotate({ angle: this.showSendModePopover ? 180 : 0 })
                    .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.FastOutSlowIn })
                }
              }
              .height(36)
              .padding({
                left: 9,
                right: this.uiState.currentConvId.trim().length > 0 ? 7 : 10,
              })
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.showSendModePopover ? this.colors.surface : this.colors.muted)
              .border({
                width: 1,
                color: this.showSendModePopover
                  ? this.colors.inkPrimary
                  : this.colors.subtleBorder,
              })
              .alignItems(VerticalAlign.Center)
              .onClick(() => {
                if (!this.uiState.isSending) {
                  const next = !this.showSendModePopover;
                  this.clearPopovers();
                  this.showSendModePopover = next;
                }
              })

              // Center Frameless Multi-Line Input
              TextArea({
                text: this.uiState.composerText,
                placeholder: this.uiState.pendingImages.length > 0
                  ? '补充说明（可选），或直接发送'
                  : '发往桌面 Antigravity...',
              })
                .layoutWeight(1)
                .constraintSize({ minHeight: 36, maxHeight: 112 })
                .backgroundColor(Color.Transparent)
                .fontColor(this.colors.inkPrimary)
                .placeholderColor(this.colors.inkTertiary)
                .caretColor(this.colors.emerald)
                .fontSize(15)
                .padding({ left: 2, right: 2, top: 8, bottom: 8 })
                .enterKeyType(
                  this.uiState.preferences.enterToSend ? EnterKeyType.Send : EnterKeyType.NEW_LINE,
                )
                .onChange((val: string) => {
                  if (
                    this.uiState.preferences.enterToSend &&
                    val.length === this.uiState.composerText.length + 1 &&
                    val.endsWith('\n') &&
                    val.slice(0, val.length - 1) === this.uiState.composerText
                  ) {
                    if (this.canSendNow()) {
                      this.handleSend();
                    }
                  } else {
                    this.store.setComposerText(val);
                  }
                })
                .onSubmit((_enterKey: EnterKeyType) => {
                  if (this.uiState.preferences.enterToSend && this.canSendNow()) {
                    this.handleSend();
                  }
                })

              // Right '+' Image-Only Attachment Trigger (<= 6 images)
              Stack({ alignContent: Alignment.Center }) {
                SymbolGlyph($r('sys.symbol.plus'))
                  .fontSize(18)
                  .fontColor([this.colors.inkPrimary])
                  .fontWeight(FontWeight.Medium)
                  .rotate({ angle: this.showAttachTray ? 45 : 0 })
                  .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
              }
              .width(36)
              .height(36)
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.showAttachTray ? this.colors.mutedStrong : this.colors.muted)
              .onClick(() => {
                if (!this.uiState.isSending) {
                  const next = !this.showAttachTray;
                  this.clearPopovers();
                  this.showAttachTray = next;
                }
              })

              // Rightmost Pure Ink-Black Up-Arrow Send Button (NO mic, NO stop square; amber '队' badge when busy)
              Stack({ alignContent: Alignment.TopEnd }) {
                Stack({ alignContent: Alignment.Center }) {
                  if (this.uiState.isSending) {
                    LoadingProgress()
                      .width(18)
                      .height(18)
                      .color(this.canSendNow() ? this.colors.btnPrimaryInk : this.colors.inkSecondary)
                  } else {
                    SymbolGlyph($r('sys.symbol.arrow_up'))
                      .fontSize(17)
                      .fontColor([this.canSendNow() ? this.colors.btnPrimaryInk : this.colors.inkTertiary])
                      .fontWeight(FontWeight.Bold)
                  }
                }
                .width(38)
                .height(38)
                .borderRadius(WorkBuddyRadii.PILL)
                .backgroundColor(this.canSendNow() ? this.colors.btnPrimaryBg : this.colors.muted)
                .onClick(() => {
                  this.handleSend();
                })

                if (this.isDesktopBusy() && !this.uiState.isSending) {
                  Text('队')
                    .fontSize(8.5)
                    .fontWeight(FontWeight.Bold)
                    .fontColor('#FFFFFF')
                    .backgroundColor(this.colors.warnAmber)
                    .borderRadius(WorkBuddyRadii.PILL)
                    .border({ width: 1.5, color: this.colors.surface })
                    .padding({ left: 4, right: 4, top: 1, bottom: 1 })
                    .offset({ x: 2, y: -2 })
                    .hitTestBehavior(HitTestMode.None)
                }
              }
              .width(38)
              .height(38)
            }
            .width('100%')
            .alignItems(VerticalAlign.Bottom)
          }
          .width('100%')
          .padding({ left: 9, right: 8, top: 8, bottom: 8 })
          .borderRadius(
            this.uiState.pendingImages.length > 0 ||
              this.uiState.composerText.indexOf('\n') >= 0
              ? WorkBuddyRadii.COMPOSER_EXPANDED
              : WorkBuddyRadii.COMPOSER,
          )
          .backgroundColor(this.colors.surface)
          .border({ width: 1, color: this.colors.composerBorder })
          .shadow({
            radius: this.colors.isDark ? 20 : 18,
            color: this.colors.shadowNav,
            offsetX: 0,
            offsetY: 5,
          })
        }
        .width('100%')
        .padding({
          left: WorkBuddyRadii.PAGE_PADDING,
          right: WorkBuddyRadii.PAGE_PADDING,
          top: 18,
          bottom: this.getComposerBottomOffsetVp(),
        })
        .onAreaChange((_oldArea: Area, newArea: Area) => {
          const h = Number(newArea.height);
          if (!isNaN(h) && h > 40) {
            this.composerDockHeightVp = h;
          }
        })

        // 3c. Upward 3-Mode Anti-Misinjection Send-Mode Popover
        if (this.showSendModePopover) {
          Column() {
            this.SendModePopoverCard(
              this.uiState.currentConvProjectName.trim().length > 0
                ? this.uiState.currentConvProjectName
                : '当前项目',
            )
          }
          .width('100%')
          .padding({
            left: WorkBuddyRadii.PAGE_PADDING,
            right: WorkBuddyRadii.PAGE_PADDING,
            bottom: this.getPopoverBottomOffsetVp(),
          })
        }

        // 3d. Upward Image-Only Attachment Tray (<= 6 images)
        if (this.showAttachTray) {
          Column() {
            this.ImageAttachTrayCard()
          }
          .width('100%')
          .padding({
            left: WorkBuddyRadii.PAGE_PADDING,
            right: WorkBuddyRadii.PAGE_PADDING,
            bottom: this.getPopoverBottomOffsetVp(),
          })
        }
      }
      .width('100%')
      .height('100%')
      .hitTestBehavior(HitTestMode.Transparent)

      // 4. Centered Steps Telemetry Overlay (sits under Top Header so Telemetry Pill highlights brightly)
      if (this.showStepsOverlay) {
        this.CenteredStepsTelemetryOverlay(resolveEffectiveTelemetry(this.uiState))
      }

      // 5. Borderless Soft-Fade Top Header + Zero-Occlusion Integrated Telemetry Pill
      Stack({ alignContent: Alignment.Top }) {
        if (!this.showStepsOverlay) {
          WorkBuddyTopFadeBackdrop({
            colors: this.colors,
            curtainHeight: this.uiState.statusBarHeightVp + 90,
          })
        }

        Row({ space: 8 }) {
          // Adaptive Left Button: Drawer Menu (Tab 0 in Drawer Mode) vs Back Chevron (Secondary Chat)
          Column() {
            WorkBuddyCircleButton({
              colors: this.colors,
              isDrawerMenu: this.isDrawerRoot(),
              symbolRes: this.isDrawerRoot() ? null : $r('sys.symbol.chevron_left'),
              onAction: () => {
                if (this.showStepsOverlay) {
                  this.showStepsOverlay = false;
                } else if (this.isDrawerRoot()) {
                  this.clearPopovers();
                  this.store.openDrawer();
                } else {
                  this.clearPopovers();
                  this.store.navigateBackFromChat();
                }
              },
            })
          }
          .opacity(this.showStepsOverlay ? 0.28 : 1)
          .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })

          // Center Title (tap to Quick Switch in secondary chat) + Integrated Telemetry Pill
          Column({ space: 3 }) {
            Row({ space: 3 }) {
              Text(
                this.uiState.currentConvTitle.trim().length > 0
                  ? this.uiState.currentConvTitle
                  : (this.uiState.currentConvId.trim().length === 0 ? '新建对话' : '对话详情'),
              )
                .fontSize(15.5)
                .fontWeight(600)
                .fontColor(this.colors.inkPrimary)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .constraintSize({ maxWidth: 168 })

              if (!this.isDrawerRoot() && this.uiState.conversations.length > 0) {
                SymbolGlyph($r('sys.symbol.chevron_down'))
                  .fontSize(13)
                  .fontColor([this.colors.inkSecondary])
                  .rotate({ angle: this.showQuickSwitcher ? 180 : 0 })
                  .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.FastOutSlowIn })
              }
            }
            .opacity(this.showStepsOverlay ? 0.45 : 1)
            .alignItems(VerticalAlign.Center)
            .padding({ left: 4, right: 4, top: 1, bottom: 1 })
            .onClick(() => {
              if (this.showStepsOverlay) {
                this.showStepsOverlay = false;
              } else if (!this.isDrawerRoot() && this.uiState.conversations.length > 0) {
                const next = !this.showQuickSwitcher;
                this.clearPopovers();
                this.showQuickSwitcher = next;
              }
            })

            if (this.uiState.preferences.chatNotchEnabled) {
              this.HeaderTelemetryPill(
                resolveEffectiveTelemetry(this.uiState),
                this.uiState.currentConvProjectName.trim().length > 0
                  ? this.uiState.currentConvProjectName
                  : '当前项目',
              )
            } else {
              Row({ space: 5 }) {
                WorkBuddyEmeraldDot({
                  colors: this.colors,
                  active: this.uiState.wsConnected,
                  pulse: this.uiState.isCurrentConversationRunning(),
                  dotSize: 6,
                })
                Text(
                  `${this.uiState.currentConvProjectName.trim().length > 0 ? this.uiState.currentConvProjectName : '当前项目'} · ${this.uiState.currentConvId.trim().length === 0 ? '新建会话' : (this.uiState.isCurrentConversationRunning() ? '执行中' : this.uiState.getStatusLabel())}`,
                )
                  .fontSize(11.5)
                  .fontColor(this.colors.inkSecondary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
              }
              .alignItems(VerticalAlign.Center)
            }
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Center)

          // Right Double Pill: New Chat + More Menu (strictly 0 fake write actions)
          Column() {
            WorkBuddyDoublePillButton({
              colors: this.colors,
              leftSymbol: $r('sys.symbol.square_and_pencil'),
              rightSymbol: $r('sys.symbol.dot_grid_1x2'),
              onLeftClick: () => {
                if (this.showStepsOverlay) {
                  this.showStepsOverlay = false;
                } else {
                  this.clearPopovers();
                  this.store.startNewChat(this.uiState.currentConvProjectId, !this.isEmbeddedInHomeTab);
                }
              },
              onRightClick: () => {
                if (this.showStepsOverlay) {
                  this.showStepsOverlay = false;
                } else {
                  const next = !this.showMoreMenu;
                  this.clearPopovers();
                  this.showMoreMenu = next;
                }
              },
            })
          }
          .opacity(this.showStepsOverlay ? 0.28 : 1)
          .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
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

      // 6. Top-Right More Menu Popover
      if (this.showMoreMenu) {
        Row() {
          Blank()
          this.MoreMenuPopoverCard()
        }
        .width('100%')
        .padding({
          right: WorkBuddyRadii.PAGE_PADDING,
          top: this.uiState.statusBarHeightVp + 60,
        })
        .hitTestBehavior(HitTestMode.Transparent)
      }

      // 7. Workspace-Mode Quick Switcher Popover (tap title in secondary chat)
      if (this.showQuickSwitcher && !this.isDrawerRoot()) {
        Column() {
          this.QuickSwitcherPopoverCard()
        }
        .width('100%')
        .padding({
          left: WorkBuddyRadii.PAGE_PADDING,
          right: WorkBuddyRadii.PAGE_PADDING,
          top: this.uiState.statusBarHeightVp + 60,
        })
        .hitTestBehavior(HitTestMode.Transparent)
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
  }
}
