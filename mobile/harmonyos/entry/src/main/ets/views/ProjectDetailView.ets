import {
  WorkBuddyCircleButton,
  WorkBuddyEmeraldDot,
  WorkBuddyProjectAvatar,
  WorkBuddyTopFadeBackdrop,
} from '../components/WorkBuddyCommon';
import {
  ConversationItem,
  DeliveryItem,
  ProjectItem,
  formatRelativeTime,
  formatShortWorkspacePath,
} from '../model/Models';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

class ConvTelemetryLite {
  isRunning: boolean = false;
  tps: number | null = null;
  usedPct: number | null = null;

  constructor(isRunning: boolean = false, tps: number | null = null, usedPct: number | null = null) {
    this.isRunning = isRunning;
    this.tps = tps;
    this.usedPct = usedPct;
  }
}

function resolveDetailProjectSymbol(project: ProjectItem | null): Resource {
  if (project === null) {
    return $r('sys.symbol.folder');
  }
  const joined = `${project.name} ${project.workspacePaths.join(' ')}`.toLowerCase();
  if (
    joined.indexOf('plugin') >= 0 ||
    joined.indexOf('extension') >= 0 ||
    joined.indexOf('mcp') >= 0 ||
    joined.indexOf('bridge') >= 0
  ) {
    return $r('sys.symbol.link');
  }
  if (
    joined.indexOf('android') >= 0 ||
    joined.indexOf('harmony') >= 0 ||
    joined.indexOf('flutter') >= 0 ||
    joined.indexOf('mobile') >= 0 ||
    joined.indexOf('pocket') >= 0 ||
    joined.indexOf('app') >= 0
  ) {
    return $r('sys.symbol.square_grid_2x2');
  }
  if (
    joined.indexOf('dotfile') >= 0 ||
    joined.indexOf('shell') >= 0 ||
    joined.indexOf('cli') >= 0 ||
    joined.indexOf('server') >= 0 ||
    joined.indexOf('api') >= 0
  ) {
    return $r('sys.symbol.display');
  }
  return $r('sys.symbol.folder');
}

/**
 * WorkBuddy Project Detail View (Level 2 page under Workspace mode).
 * Stable Phase 2 props signature: { uiState, colors, store }.
 */
@Component
export struct ProjectDetailView {
  @ObjectLink uiState: AppUiState;
  @ObjectLink colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();

  @State private activeTab: string = 'sessions';
  @State private sessionFilter: string = 'all';
  @State private queueScope: string = 'project';
  @State private pullRefreshing: boolean = false;
  @State private searchFocused: boolean = false;

  private handleRefresh(): void {
    this.store.refreshHome();
    this.store.fetchQueue(false);
  }

  private getProjectAllConversations(): ConversationItem[] {
    const out: ConversationItem[] = [];
    for (let i = 0; i < this.uiState.conversations.length; i++) {
      const c = this.uiState.conversations[i];
      if (c.projectId === this.uiState.activeProjectId) {
        out.push(c);
      }
    }
    return out;
  }

  private getRunningCount(list: ConversationItem[]): number {
    let count = 0;
    for (let i = 0; i < list.length; i++) {
      if (list[i].runState === 'RUN_STATE_RUNNING') {
        count += 1;
      }
    }
    return count;
  }

  private getFilteredConversations(allConvs: ConversationItem[]): ConversationItem[] {
    const q = this.uiState.projectConvSearchQuery.trim().toLowerCase();
    const out: ConversationItem[] = [];
    for (let i = 0; i < allConvs.length; i++) {
      const c = allConvs[i];
      if (this.sessionFilter === 'running' && c.runState !== 'RUN_STATE_RUNNING') {
        continue;
      }
      if (q.length > 0) {
        const hit = c.title.toLowerCase().indexOf(q) >= 0 || c.summary.toLowerCase().indexOf(q) >= 0;
        if (!hit) {
          continue;
        }
      }
      out.push(c);
    }
    return out;
  }

  private buildTelemetryMap(): Map<string, ConvTelemetryLite> {
    const map: Map<string, ConvTelemetryLite> = new Map<string, ConvTelemetryLite>();
    const put = (id: string, tps: number | null, usedPct: number | null, running: boolean): void => {
      const k = id.trim().toLowerCase();
      if (k.length === 0) {
        return;
      }
      const prev = map.get(k);
      map.set(
        k,
        new ConvTelemetryLite(
          running || (prev !== undefined && prev.isRunning),
          tps !== null ? tps : (prev !== undefined ? prev.tps : null),
          usedPct !== null ? usedPct : (prev !== undefined ? prev.usedPct : null),
        ),
      );
    };

    const ov = this.uiState.usageOverview;
    if (ov !== null) {
      for (let i = 0; i < ov.activeSessions.length; i++) {
        const s = ov.activeSessions[i];
        put(s.cascadeId, s.latestTps !== null ? s.latestTps : s.avgTps, s.usedPct, s.isRunning);
      }
      if (ov.session !== null) {
        put(
          ov.session.cascadeId,
          ov.session.latestTps !== null ? ov.session.latestTps : ov.session.avgTps,
          ov.session.usedPct,
          ov.session.isRunning,
        );
      }
    }

    const snap = this.uiState.usageSnapshot;
    if (snap !== null) {
      for (let i = 0; i < snap.activeSessions.length; i++) {
        const a = snap.activeSessions[i];
        put(a.cascadeId, a.latestTps !== null ? a.latestTps : a.avgTps, a.usedPct, a.isRunning);
      }
      if (snap.activeConversation !== null) {
        const a = snap.activeConversation;
        put(a.cascadeId, a.latestTps !== null ? a.latestTps : a.avgTps, a.usedPct, a.isRunning);
      }
    }
    return map;
  }

  private getProjectQueueItems(projectConvs: ConversationItem[]): DeliveryItem[] {
    const convIds: Set<string> = new Set<string>();
    for (let i = 0; i < projectConvs.length; i++) {
      convIds.add(projectConvs[i].id);
    }
    const out: DeliveryItem[] = [];
    for (let i = 0; i < this.uiState.queueItems.length; i++) {
      const item = this.uiState.queueItems[i];
      const matchProj =
        item.projectId.trim().length > 0 && item.projectId === this.uiState.activeProjectId;
      const matchConv = item.conversationId.trim().length > 0 && convIds.has(item.conversationId);
      if (matchProj || matchConv) {
        out.push(item);
      }
    }
    return out;
  }

  private getEffectiveQueueItems(projectQueue: DeliveryItem[]): DeliveryItem[] {
    if (projectQueue.length === 0) {
      return this.uiState.queueItems;
    }
    return this.queueScope === 'project' ? projectQueue : this.uiState.queueItems;
  }

  private countPendingQueue(items: DeliveryItem[]): number {
    let count = 0;
    for (let i = 0; i < items.length; i++) {
      const st = items[i].status;
      if (st === 'queued' || st === 'dispatching') {
        count += 1;
      }
    }
    return count;
  }

  private getQueueStateLabel(item: DeliveryItem): string {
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

  private getQueueDetailReason(item: DeliveryItem): string {
    if (item.status === 'delivered') {
      return item.continuationMode === 'relay' ? '已接力续写并注入桌面' : '已自动注入桌面会话';
    }
    if (item.status === 'queued') {
      if (item.waitReason === 'desktop_busy') {
        return '桌面 AI 执行中，防误注排队中';
      }
      if (item.waitReason === 'target_panel_offline') {
        return '等待电脑端切回目标会话面板';
      }
      if (item.waitReason === 'manual_approval') {
        return '等待桌面端人工确认注入';
      }
      return item.continuationMode === 'relay' ? '等待接力续写就绪' : '排队等待送达桌面';
    }
    if (item.status === 'dispatching') {
      return '正在向桌面侧边栏注入';
    }
    if (item.status === 'failed') {
      return item.error.trim().length > 0 ? item.error.trim() : '送达桌面失败';
    }
    if (item.status === 'cancelled') {
      return '已在电脑端取消';
    }
    return item.status;
  }

  private getQueueBadgeBg(status: string): string {
    if (status === 'delivered') {
      return this.colors.emeraldSoft;
    }
    if (status === 'failed' || status === 'cancelled') {
      return this.colors.dangerRedSoft;
    }
    return this.colors.warnAmberSoft;
  }

  private getQueueBadgeFg(status: string): string {
    if (status === 'delivered') {
      return this.colors.emerald;
    }
    if (status === 'failed' || status === 'cancelled') {
      return this.colors.dangerRed;
    }
    return this.colors.warnAmber;
  }

  private getQueueFooterMeta(item: DeliveryItem): string {
    const parts: string[] = [this.getQueueDetailReason(item)];
    if (item.clientName.trim().length > 0) {
      parts.push(item.clientName.trim());
    }
    return parts.join(' · ');
  }

  @Builder
  private MiniBadge(label: string, bg: string, fg: string) {
    Text(label)
      .fontSize(10.5)
      .fontWeight(600)
      .fontColor(fg)
      .backgroundColor(bg)
      .borderRadius(WorkBuddyRadii.PILL)
      .padding({ left: 7.5, right: 7.5, top: 2.5, bottom: 2.5 })
      .margin({ right: 6, bottom: 4 })
      .maxLines(1)
  }

  @Builder
  private CapsuleFilterPill(
    label: string,
    selected: boolean,
    showDot: boolean,
    onAction: () => void,
  ) {
    Row({ space: 5 }) {
      if (showDot) {
        WorkBuddyEmeraldDot({
          colors: this.colors,
          active: true,
          pulse: false,
          dotSize: 6,
        })
      }
      Text(label)
        .fontSize(12)
        .fontWeight(selected ? 600 : FontWeight.Medium)
        .fontColor(selected ? this.colors.btnPrimaryInk : this.colors.inkSecondary)
        .maxLines(1)
    }
    .padding({ left: 13, right: 13, top: 6.5, bottom: 6.5 })
    .borderRadius(WorkBuddyRadii.PILL)
    .backgroundColor(selected ? this.colors.btnPrimaryBg : this.colors.muted)
    .alignItems(VerticalAlign.Center)
    .onClick(() => {
      onAction();
    })
  }

  @Builder
  private SafetyBadgeCard(
    title: string,
    value: string,
    positive: boolean,
    dangerWhenFalse: boolean,
  ) {
    Column({ space: 4 }) {
      Text(title)
        .fontSize(10.5)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(value)
        .fontSize(11.5)
        .fontWeight(600)
        .fontColor(
          positive
            ? this.colors.emerald
            : (dangerWhenFalse ? this.colors.dangerRed : this.colors.warnAmber),
        )
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .layoutWeight(1)
    .padding({ left: 8, right: 8, top: 10, bottom: 10 })
    .borderRadius(14)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.cardBorder })
    .alignItems(HorizontalAlign.Center)
  }

  @Builder
  private ConversationRowItem(
    conv: ConversationItem,
    isDesktopActive: boolean,
    tel: ConvTelemetryLite | undefined,
    showDivider: boolean,
  ) {
    Column() {
      Column({ space: 7 }) {
        // Row 1: Running dot + Title + Read-only Pin/Star icons
        Row({ space: 8 }) {
          if (conv.runState === 'RUN_STATE_RUNNING' || (tel !== undefined && tel.isRunning)) {
            Column() {
              WorkBuddyEmeraldDot({
                colors: this.colors,
                active: true,
                pulse: true,
                dotSize: 7,
              })
            }
            .padding({ top: 6 })
          }

          Text(conv.title.trim().length > 0 ? conv.title : '未命名对话')
            .fontSize(14.5)
            .fontWeight(600)
            .lineHeight(20)
            .fontColor(this.colors.inkPrimary)
            .maxLines(2)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)

          if (conv.pinned || conv.starred) {
            Row({ space: 5 }) {
              if (conv.pinned) {
                SymbolGlyph($r('sys.symbol.pin'))
                  .fontSize(13)
                  .fontColor([this.colors.inkSecondary])
              }
              if (conv.starred) {
                SymbolGlyph($r('sys.symbol.star'))
                  .fontSize(13.5)
                  .fontColor([this.colors.inkSecondary])
              }
            }
            .padding({ top: 2 })
            .alignItems(VerticalAlign.Center)
          }
        }
        .width('100%')
        .alignItems(VerticalAlign.Top)

        // Row 2: Wrap badges (Desktop current / Running · tok/s / Idle / Context %)
        Flex({ wrap: FlexWrap.Wrap }) {
          if (isDesktopActive) {
            this.MiniBadge('桌面当前', this.colors.emeraldSoft, this.colors.emerald)
          }
          if (conv.runState === 'RUN_STATE_RUNNING' || (tel !== undefined && tel.isRunning)) {
            this.MiniBadge(
              tel !== undefined && tel.tps !== null && tel.tps > 0
                ? `运行中 · ${tel.tps.toFixed(1)} tok/s`
                : '运行中',
              this.colors.emeraldSoft,
              this.colors.emerald,
            )
          } else {
            this.MiniBadge('空闲', this.colors.muted, this.colors.inkSecondary)
          }
          if (tel !== undefined && tel.usedPct !== null) {
            this.MiniBadge(
              `上下文 ${Math.round(Math.max(0, Math.min(100, tel.usedPct)))}%`,
              this.colors.muted,
              this.colors.inkSecondary,
            )
          }
        }
        .width('100%')

        // Row 3: Optional Summary
        if (conv.summary.trim().length > 0 && conv.summary.trim() !== conv.title.trim()) {
          Text(conv.summary)
            .fontSize(12.5)
            .lineHeight(18)
            .fontColor(this.colors.inkSecondary)
            .maxLines(2)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .width('100%')
        }

        // Row 4: Relative time + Enter Chat hint
        Row() {
          Text(
            formatRelativeTime(conv.updateTime).length > 0
              ? `最近更新 ${formatRelativeTime(conv.updateTime)}`
              : '会话就绪',
          )
            .fontSize(11.5)
            .fontColor(this.colors.inkTertiary)

          Blank()

          Row({ space: 2 }) {
            Text('进入对话')
              .fontSize(11.5)
              .fontColor(this.colors.inkSecondary)
            SymbolGlyph($r('sys.symbol.chevron_right'))
              .fontSize(13)
              .fontColor([this.colors.inkTertiary])
          }
          .alignItems(VerticalAlign.Center)
        }
        .width('100%')
        .alignItems(VerticalAlign.Center)
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 14, bottom: 14 })
      .alignItems(HorizontalAlign.Start)
      .onClick(() => {
        this.store.selectConversation(conv.id, this.uiState.activeProjectId, true);
      })

      if (showDivider) {
        Row() {
          Column()
            .width('100%')
            .height(0.8)
            .backgroundColor(this.colors.hairline)
        }
        .width('100%')
        .padding({ left: 16, right: 16 })
      }
    }
    .width('100%')
  }

  @Builder
  private QueueCard(item: DeliveryItem) {
    Column({ space: 6 }) {
      Row({ space: 8 }) {
        Text(
          item.conversationTitle.trim().length > 0
            ? item.conversationTitle.trim()
            : (item.target === 'new' ? '新建对话任务' : '桌面当前会话'),
        )
          .fontSize(13)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        Text(this.getQueueStateLabel(item))
          .fontSize(10.5)
          .fontWeight(600)
          .fontColor(this.getQueueBadgeFg(item.status))
          .backgroundColor(this.getQueueBadgeBg(item.status))
          .borderRadius(WorkBuddyRadii.PILL)
          .padding({ left: 7.5, right: 7.5, top: 2.5, bottom: 2.5 })
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      Text(
        item.getPreviewText().length > 0
          ? item.getPreviewText()
          : (item.attachments.length > 0 ? `[${item.attachments.length} 张图片消息]` : '(空消息)'),
      )
        .fontSize(12.5)
        .lineHeight(17.5)
        .fontColor(this.colors.inkSecondary)
        .maxLines(2)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .width('100%')

      Row({ space: 8 }) {
        Text(this.getQueueFooterMeta(item))
          .fontSize(11)
          .fontColor(this.colors.inkTertiary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        if (formatRelativeTime(item.createdAt).length > 0) {
          Text(formatRelativeTime(item.createdAt))
            .fontSize(11)
            .fontColor(this.colors.inkTertiary)
            .maxLines(1)
        }
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
    }
    .width('100%')
    .padding(13)
    .borderRadius(16)
    .backgroundColor(this.colors.surface)
    .border({
      width: this.colors.isDark ? 1 : 0.6,
      color: this.colors.cardBorder,
    })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
    )
    .alignItems(HorizontalAlign.Start)
  }

  build() {
    Stack({ alignContent: Alignment.Top }) {
      Refresh({ refreshing: $$this.pullRefreshing }) {
        Scroll() {
          Column({ space: 12 }) {
            // 1. Ceramic White Project Header Card + Pure Ink-Black '+ 新建' Pill
            Row({ space: 12 }) {
              WorkBuddyProjectAvatar({
                colors: this.colors,
                avatarSize: 46,
                symbolRes: resolveDetailProjectSymbol(this.uiState.getActiveProject()),
                isRunning: this.getRunningCount(this.getProjectAllConversations()) > 0,
                dotAtTopRight: true,
                dotBorderColor: this.colors.surface,
              })

              Column({ space: 2.5 }) {
                Text(
                  this.uiState.getActiveProject() !== null
                    ? this.uiState.getActiveProject()!.name
                    : '项目对话',
                )
                  .fontSize(16.5)
                  .fontWeight(600)
                  .fontColor(this.colors.inkPrimary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })

                Text(
                  formatShortWorkspacePath(
                    this.uiState.getActiveProject() !== null
                      ? this.uiState.getActiveProject()!.workspacePaths
                      : [],
                  ),
                )
                  .fontFamily('monospace')
                  .fontSize(11.5)
                  .fontColor(this.colors.inkSecondary)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })

                Text(
                  this.getRunningCount(this.getProjectAllConversations()) > 0
                    ? `${this.getProjectAllConversations().length} 条会话 · ${this.getRunningCount(this.getProjectAllConversations())} 运行中`
                    : `${this.getProjectAllConversations().length} 条会话`,
                )
                  .fontSize(11.5)
                  .fontColor(this.colors.inkTertiary)
                  .maxLines(1)
              }
              .layoutWeight(1)
              .alignItems(HorizontalAlign.Start)

              // Pure Ink-Black (Dark: Ceramic White) '+ 新建' pill CTA
              Row({ space: 4 }) {
                SymbolGlyph($r('sys.symbol.plus'))
                  .fontSize(14)
                  .fontColor([this.colors.btnPrimaryInk])
                  .fontWeight(FontWeight.Bold)
                Text('新建')
                  .fontSize(13)
                  .fontWeight(600)
                  .fontColor(this.colors.btnPrimaryInk)
                  .maxLines(1)
              }
              .height(36)
              .padding({ left: 13, right: 14 })
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.colors.btnPrimaryBg)
              .alignItems(VerticalAlign.Center)
              .onClick(() => {
                this.store.startNewChat(this.uiState.activeProjectId, true);
              })
            }
            .width('100%')
            .padding(15)
            .borderRadius(WorkBuddyRadii.CARD)
            .backgroundColor(this.colors.surface)
            .border({
              width: this.colors.isDark ? 1 : 0.6,
              color: this.colors.cardBorder,
            })
            .shadow(
              this.colors.isDark
                ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
                : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
            )
            .alignItems(VerticalAlign.Center)

            // 2. WorkBuddy Classic Underline Dual Tabs: 会话列表 | 送达队列（只读）
            Column() {
              Row({ space: 24 }) {
                // Tab 1: 会话列表
                Column() {
                  Row() {
                    Text('会话列表')
                      .fontSize(14)
                      .fontWeight(this.activeTab === 'sessions' ? 600 : FontWeight.Medium)
                      .fontColor(
                        this.activeTab === 'sessions'
                          ? this.colors.inkPrimary
                          : this.colors.inkSecondary,
                      )
                      .maxLines(1)
                  }
                  .padding({ top: 9, bottom: 9, left: 2, right: 2 })

                  Column()
                    .width(56)
                    .height(2.5)
                    .borderRadius(WorkBuddyRadii.PILL)
                    .backgroundColor(
                      this.activeTab === 'sessions' ? this.colors.inkPrimary : Color.Transparent,
                    )
                    .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
                }
                .alignItems(HorizontalAlign.Center)
                .onClick(() => {
                  this.activeTab = 'sessions';
                })

                // Tab 2: 送达队列（只读）
                Column() {
                  Row({ space: 6 }) {
                    Text('送达队列')
                      .fontSize(14)
                      .fontWeight(this.activeTab === 'queue' ? 600 : FontWeight.Medium)
                      .fontColor(
                        this.activeTab === 'queue'
                          ? this.colors.inkPrimary
                          : this.colors.inkSecondary,
                      )
                      .maxLines(1)

                    Text(
                      this.countPendingQueue(
                        this.getEffectiveQueueItems(
                          this.getProjectQueueItems(this.getProjectAllConversations()),
                        ),
                      ) > 0
                        ? `排队 ${this.countPendingQueue(
                          this.getEffectiveQueueItems(
                            this.getProjectQueueItems(this.getProjectAllConversations()),
                          ),
                        )}`
                        : '只读',
                    )
                      .fontSize(10)
                      .fontWeight(600)
                      .fontColor(
                        this.countPendingQueue(
                          this.getEffectiveQueueItems(
                            this.getProjectQueueItems(this.getProjectAllConversations()),
                          ),
                        ) > 0
                          ? this.colors.warnAmber
                          : this.colors.inkSecondary,
                      )
                      .backgroundColor(
                        this.countPendingQueue(
                          this.getEffectiveQueueItems(
                            this.getProjectQueueItems(this.getProjectAllConversations()),
                          ),
                        ) > 0
                          ? this.colors.warnAmberSoft
                          : this.colors.muted,
                      )
                      .borderRadius(WorkBuddyRadii.PILL)
                      .padding({ left: 6.5, right: 6.5, top: 1.5, bottom: 1.5 })
                      .maxLines(1)
                  }
                  .padding({ top: 9, bottom: 9, left: 2, right: 2 })
                  .alignItems(VerticalAlign.Center)

                  Column()
                    .width(88)
                    .height(2.5)
                    .borderRadius(WorkBuddyRadii.PILL)
                    .backgroundColor(
                      this.activeTab === 'queue' ? this.colors.inkPrimary : Color.Transparent,
                    )
                    .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
                }
                .alignItems(HorizontalAlign.Center)
                .onClick(() => {
                  if (this.activeTab !== 'queue') {
                    this.activeTab = 'queue';
                    this.store.fetchQueue(false);
                  }
                })
              }
              .width('100%')
              .padding({ left: 4, right: 4 })

              Column()
                .width('100%')
                .height(1)
                .backgroundColor(this.colors.hairline)
            }
            .width('100%')

            if (this.activeTab === 'sessions') {
              // Secondary search inside project
              Row({ space: 8 }) {
                SymbolGlyph($r('sys.symbol.magnifyingglass'))
                  .fontSize(16)
                  .fontColor([this.colors.inkSecondary])

                TextInput({
                  text: this.uiState.projectConvSearchQuery,
                  placeholder: '在当前项目内搜索会话…',
                })
                  .layoutWeight(1)
                  .height(38)
                  .backgroundColor(Color.Transparent)
                  .fontColor(this.colors.inkPrimary)
                  .placeholderColor(this.colors.inkTertiary)
                  .caretColor(this.colors.emerald)
                  .fontSize(13.5)
                  .padding({ left: 0, right: 0 })
                  .onFocus(() => {
                    this.searchFocused = true;
                  })
                  .onBlur(() => {
                    this.searchFocused = false;
                  })
                  .onChange((val: string) => {
                    this.store.setProjectConvSearchQuery(val);
                  })

                if (this.uiState.projectConvSearchQuery.length > 0) {
                  Stack({ alignContent: Alignment.Center }) {
                    SymbolGlyph($r('sys.symbol.xmark'))
                      .fontSize(12)
                      .fontColor([this.colors.inkSecondary])
                  }
                  .width(24)
                  .height(24)
                  .borderRadius(WorkBuddyRadii.PILL)
                  .backgroundColor(this.colors.muted)
                  .onClick(() => {
                    this.store.setProjectConvSearchQuery('');
                  })
                }
              }
              .width('100%')
              .height(42)
              .padding({ left: 13, right: 10 })
              .borderRadius(WorkBuddyRadii.INPUT)
              .backgroundColor(this.colors.surface)
              .border({
                width: 1,
                color: this.searchFocused
                  ? (this.colors.isDark ? 'rgba(242, 243, 245, 0.34)' : 'rgba(30, 30, 30, 0.24)')
                  : this.colors.subtleBorder,
              })
              .alignItems(VerticalAlign.Center)

              // All / Running Capsule Filter Pills
              Row({ space: 8 }) {
                this.CapsuleFilterPill(
                  `全部 (${this.getProjectAllConversations().length})`,
                  this.sessionFilter === 'all',
                  false,
                  () => {
                    this.sessionFilter = 'all';
                  },
                )
                this.CapsuleFilterPill(
                  `运行中 (${this.getRunningCount(this.getProjectAllConversations())})`,
                  this.sessionFilter === 'running',
                  this.getRunningCount(this.getProjectAllConversations()) > 0,
                  () => {
                    this.sessionFilter = 'running';
                  },
                )
              }
              .width('100%')

              // Ceramic White Conversations List Card
              Column() {
                if (this.getFilteredConversations(this.getProjectAllConversations()).length === 0) {
                  Column({ space: 8 }) {
                    SymbolGlyph($r('sys.symbol.message'))
                      .fontSize(24)
                      .fontColor([this.colors.inkTertiary])

                    Text(
                      this.sessionFilter === 'running' &&
                        this.uiState.projectConvSearchQuery.trim().length === 0
                        ? '该项目当前没有运行中的会话'
                        : this.uiState.projectConvSearchQuery.trim().length === 0
                          ? '该项目下暂无会话记录，点击上方「新建」即可开始'
                          : '未找到匹配的会话记录',
                    )
                      .fontSize(13.5)
                      .fontColor(this.colors.inkSecondary)
                      .textAlign(TextAlign.Center)
                  }
                  .width('100%')
                  .padding({ top: 40, bottom: 40, left: 20, right: 20 })
                  .alignItems(HorizontalAlign.Center)
                } else {
                  ForEach(
                    this.getFilteredConversations(this.getProjectAllConversations()),
                    (conv: ConversationItem, idx: number) => {
                      this.ConversationRowItem(
                        conv,
                        conv.id === this.uiState.activeDesktopConvId,
                        this.buildTelemetryMap().get(conv.id.trim().toLowerCase()),
                        idx <
                          this.getFilteredConversations(this.getProjectAllConversations()).length -
                          1,
                      )
                    },
                    (conv: ConversationItem) => conv.id,
                  )
                }
              }
              .width('100%')
              .borderRadius(WorkBuddyRadii.CARD)
              .backgroundColor(this.colors.surface)
              .border({
                width: this.colors.isDark ? 1 : 0.6,
                color: this.colors.cardBorder,
              })
              .shadow(
                this.colors.isDark
                  ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
                  : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
              )
            } else {
              // ===== Read-Only Delivery Queue Tab (STRICTLY 0 write buttons) =====
              // 3 Anti-Misinjection Read-Only Safety Badges
              Row({ space: 8 }) {
                this.SafetyBadgeCard(
                  '允许手机发送',
                  this.uiState.getAllowMobileSend() ? '已开启' : '已禁用',
                  this.uiState.getAllowMobileSend(),
                  true,
                )
                this.SafetyBadgeCard(
                  '面板自动注入',
                  this.uiState.getAutoInjectOnPanel() ? '已开启' : '手动确认',
                  this.uiState.getAutoInjectOnPanel(),
                  false,
                )
                this.SafetyBadgeCard(
                  '等待桌面空闲',
                  this.uiState.getWaitUntilDesktopIdle() ? '防误注开启' : '直接注入',
                  this.uiState.getWaitUntilDesktopIdle(),
                  false,
                )
              }
              .width('100%')

              // Queue Section Header & Scope Toggle
              Column({ space: 8 }) {
                Row({ space: 8 }) {
                  Text(
                    this.getProjectQueueItems(this.getProjectAllConversations()).length > 0 &&
                      this.queueScope === 'project'
                      ? '本项目送达记录 (/api/queue · 只读)'
                      : '全局近期送达队列 (/api/queue · 只读)',
                  )
                    .fontSize(12)
                    .fontWeight(600)
                    .fontColor(this.colors.inkSecondary)
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })
                    .layoutWeight(1)

                  if (this.uiState.isLoadingQueue) {
                    Text('同步中…')
                      .fontSize(11.5)
                      .fontWeight(FontWeight.Medium)
                      .fontColor(this.colors.emerald)
                  } else {
                    Text(
                      `${this.getEffectiveQueueItems(
                        this.getProjectQueueItems(this.getProjectAllConversations()),
                      ).length} 条`,
                    )
                      .fontSize(11.5)
                      .fontColor(this.colors.inkTertiary)
                  }
                }
                .width('100%')
                .alignItems(VerticalAlign.Center)

                if (
                  this.getProjectQueueItems(this.getProjectAllConversations()).length > 0 &&
                  this.uiState.queueItems.length >
                    this.getProjectQueueItems(this.getProjectAllConversations()).length
                ) {
                  Row({ space: 8 }) {
                    this.CapsuleFilterPill(
                      `仅本项目 (${this.getProjectQueueItems(this.getProjectAllConversations()).length})`,
                      this.queueScope === 'project',
                      false,
                      () => {
                        this.queueScope = 'project';
                      },
                    )
                    this.CapsuleFilterPill(
                      `全部队列 (${this.uiState.queueItems.length})`,
                      this.queueScope === 'global',
                      false,
                      () => {
                        this.queueScope = 'global';
                      },
                    )
                  }
                  .width('100%')
                } else if (
                  this.getProjectQueueItems(this.getProjectAllConversations()).length === 0 &&
                  this.uiState.queueItems.length > 0
                ) {
                  Text('当前项目暂无专属排队记录，以下展示电脑端最近全局送达记录（只读）')
                    .fontSize(11.5)
                    .fontColor(this.colors.inkTertiary)
                    .width('100%')
                }
              }
              .width('100%')

              // Queue Cards or Empty State
              if (
                this.getEffectiveQueueItems(
                  this.getProjectQueueItems(this.getProjectAllConversations()),
                ).length === 0
              ) {
                Column({ space: 6 }) {
                  SymbolGlyph($r('sys.symbol.paperplane'))
                    .fontSize(24)
                    .fontColor([this.colors.inkTertiary])

                  Text('当前暂无排队或近期送达记录')
                    .fontSize(13.5)
                    .fontWeight(600)
                    .fontColor(this.colors.inkPrimary)

                  Text('手机端发往桌面 Antigravity 的排队与防误注状态将在此只读同步')
                    .fontSize(12)
                    .lineHeight(17.5)
                    .fontColor(this.colors.inkSecondary)
                    .textAlign(TextAlign.Center)
                }
                .width('100%')
                .padding({ top: 36, bottom: 36, left: 20, right: 20 })
                .borderRadius(WorkBuddyRadii.CARD)
                .backgroundColor(this.colors.surface)
                .border({
                  width: this.colors.isDark ? 1 : 0.6,
                  color: this.colors.cardBorder,
                })
                .alignItems(HorizontalAlign.Center)
              } else {
                Column({ space: 10 }) {
                  ForEach(
                    this.getEffectiveQueueItems(
                      this.getProjectQueueItems(this.getProjectAllConversations()),
                    ),
                    (item: DeliveryItem) => {
                      this.QueueCard(item)
                    },
                    (item: DeliveryItem) => item.id,
                  )
                }
                .width('100%')
              }
            }
          }
          .width('100%')
          .padding({
            left: WorkBuddyRadii.PAGE_PADDING,
            right: WorkBuddyRadii.PAGE_PADDING,
            top: this.uiState.statusBarHeightVp + 66,
            bottom: Math.max(28, this.uiState.navIndicatorHeightVp + 20),
          })
        }
        .width('100%')
        .height('100%')
        .scrollBar(BarState.Off)
      }
      .width('100%')
      .height('100%')
      .onRefreshing(() => {
        this.store.refreshHome().then(() => {
          this.store.fetchQueue(false).then(() => {
            this.pullRefreshing = false;
          });
        });
      })

      // Floating Top-Fade Header: '<' Back + Centered '项目详情' + Refresh Circle Button
      Stack({ alignContent: Alignment.Top }) {
        WorkBuddyTopFadeBackdrop({
          colors: this.colors,
          curtainHeight: this.uiState.statusBarHeightVp + 74,
        })

        Row({ space: 10 }) {
          WorkBuddyCircleButton({
            colors: this.colors,
            symbolRes: $r('sys.symbol.chevron_left'),
            onAction: () => {
              this.store.navigateBackToHome();
            },
          })

          Text('项目详情')
            .fontSize(17)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .textAlign(TextAlign.Center)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)

          WorkBuddyCircleButton({
            colors: this.colors,
            symbolRes: $r('sys.symbol.arrow_clockwise'),
            iconSize: 18,
            onAction: () => {
              this.handleRefresh();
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
