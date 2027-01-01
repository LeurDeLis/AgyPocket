import {
  WorkBuddyEmeraldDot,
  WorkBuddyProjectAvatar,
} from '../components/WorkBuddyCommon';
import {
  ConversationItem,
  MainTab,
  ProjectItem,
  formatRelativeTime,
  formatShortWorkspacePath,
} from '../model/Models';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

class DrawerLiveMetrics {
  tps: number | null = null;
  usedPct: number | null = null;

  constructor(tps: number | null = null, usedPct: number | null = null) {
    this.tps = tps;
    this.usedPct = usedPct;
  }
}

class DrawerProjectGroup {
  project: ProjectItem = new ProjectItem();
  conversations: ConversationItem[] = [];
  hasRunning: boolean = false;
  contentKey: string = '';

  constructor(
    project: ProjectItem,
    conversations: ConversationItem[],
    hasRunning: boolean,
    contentKey: string,
  ) {
    this.project = project;
    this.conversations = conversations;
    this.hasRunning = hasRunning;
    this.contentKey = contentKey;
  }
}

/**
 * 82%-width WorkBuddy Right-Push Card Side Drawer View.
 * Stable Phase 2 props signature: { uiState, colors, store }.
 */
@Component
export struct WorkBuddyDrawerView {
  @ObjectLink @Watch('onUiStateUpdated') uiState: AppUiState;
  @ObjectLink colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();

  @State private filteredGroups: DrawerProjectGroup[] = [];
  @State private collapsedProjectIds: string[] = [];
  @State private searchFocused: boolean = false;
  @State private isPullRefreshing: boolean = false;
  @State private hostPressed: boolean = false;
  @State private newChatPressed: boolean = false;
  @State private footerPressed: boolean = false;

  private listScroller: Scroller = new Scroller();
  private lastScrolledHighlightId: string = '';

  aboutToAppear(): void {
    this.rebuildAndSync();
  }

  onUiStateUpdated(): void {
    this.rebuildAndSync();
  }

  private rebuildAndSync(): void {
    const groups = this.computeFilteredGroups();
    this.filteredGroups = groups;

    const highlighted = this.uiState.drawerHighlightedProjectId.trim();
    if (!this.uiState.isDrawerOpen || highlighted.length === 0) {
      this.lastScrolledHighlightId = '';
      return;
    }

    // Auto-expand highlighted project if previously collapsed
    if (this.isProjectCollapsedRaw(highlighted)) {
      const next: string[] = [];
      for (let i = 0; i < this.collapsedProjectIds.length; i++) {
        if (this.collapsedProjectIds[i] !== highlighted) {
          next.push(this.collapsedProjectIds[i]);
        }
      }
      this.collapsedProjectIds = next;
    }

    // Smooth-scroll to highlighted project once per highlight transition
    if (this.lastScrolledHighlightId !== highlighted) {
      this.lastScrolledHighlightId = highlighted;
      for (let i = 0; i < groups.length; i++) {
        if (groups[i].project.id === highlighted) {
          try {
            this.listScroller.scrollToIndex(i, true);
          } catch (_err) {
            // ignore if list not yet attached
          }
          break;
        }
      }
    }
  }

  private isProjectCollapsedRaw(projectId: string): boolean {
    return this.collapsedProjectIds.indexOf(projectId) >= 0;
  }

  private isProjectCollapsed(projectId: string, highlighted: boolean): boolean {
    const q = this.uiState.drawerSearchQuery.trim();
    if (q.length > 0 || highlighted) {
      return false;
    }
    return this.isProjectCollapsedRaw(projectId);
  }

  private toggleProjectCollapse(projectId: string): void {
    const idx = this.collapsedProjectIds.indexOf(projectId);
    const next = this.collapsedProjectIds.slice();
    if (idx >= 0) {
      next.splice(idx, 1);
    } else {
      next.push(projectId);
    }
    try {
      this.getUIContext().animateTo(
        {
          duration: 200,
          curve: Curve.FastOutSlowIn,
        },
        () => {
          this.collapsedProjectIds = next;
        },
      );
    } catch (_err) {
      this.collapsedProjectIds = next;
    }
  }

  private getPluginVersion(): string {
    if (this.uiState.bridgeStatus !== null && this.uiState.bridgeStatus.version.trim().length > 0) {
      return this.uiState.bridgeStatus.version.trim();
    }
    return '1.2.0';
  }

  private getProjectSymbol(proj: ProjectItem): Resource {
    const lower = `${proj.name} ${proj.workspacePaths.join(' ')}`.toLowerCase();
    if (lower.indexOf('plugin') >= 0 || lower.indexOf('extension') >= 0 || lower.indexOf('bridge') >= 0) {
      return $r('sys.symbol.link');
    }
    if (
      lower.indexOf('pocket') >= 0 ||
      lower.indexOf('harmony') >= 0 ||
      lower.indexOf('android') >= 0 ||
      lower.indexOf('mobile') >= 0
    ) {
      return $r('sys.symbol.display');
    }
    if (lower.indexOf('dotfile') >= 0 || lower.indexOf('shell') >= 0 || lower.indexOf('cli') >= 0) {
      return $r('sys.symbol.pc');
    }
    return $r('sys.symbol.folder');
  }

  private getLiveMetrics(convId: string): DrawerLiveMetrics {
    const target = convId.trim().toLowerCase();
    if (target.length === 0) {
      return new DrawerLiveMetrics();
    }
    const snap = this.uiState.usageSnapshot;
    if (snap !== null) {
      for (let i = 0; i < snap.activeSessions.length; i++) {
        const s = snap.activeSessions[i];
        if (s.cascadeId.toLowerCase() === target) {
          return new DrawerLiveMetrics(s.latestTps !== null ? s.latestTps : s.avgTps, s.usedPct);
        }
      }
      if (snap.activeConversation !== null && snap.activeConversation.cascadeId.toLowerCase() === target) {
        const ac = snap.activeConversation;
        return new DrawerLiveMetrics(ac.latestTps !== null ? ac.latestTps : ac.avgTps, ac.usedPct);
      }
    }
    const ov = this.uiState.usageOverview;
    if (ov !== null) {
      for (let i = 0; i < ov.activeSessions.length; i++) {
        const s = ov.activeSessions[i];
        if (s.cascadeId.toLowerCase() === target) {
          return new DrawerLiveMetrics(s.latestTps !== null ? s.latestTps : s.avgTps, s.usedPct);
        }
      }
      if (ov.session !== null && ov.session.cascadeId.toLowerCase() === target) {
        const sess = ov.session;
        return new DrawerLiveMetrics(sess.latestTps !== null ? sess.latestTps : sess.avgTps, sess.usedPct);
      }
    }
    return new DrawerLiveMetrics();
  }

  private formatConvRateLine(conv: ConversationItem): string {
    const isRunning = conv.runState === 'RUN_STATE_RUNNING';
    const metrics = this.getLiveMetrics(conv.id);
    const parts: string[] = [];
    if (isRunning && metrics.tps !== null && metrics.tps > 0) {
      parts.push(`${metrics.tps.toFixed(1)} t/s`);
    }
    if (metrics.usedPct !== null) {
      parts.push(`上下文 ${Math.round(metrics.usedPct)}%`);
    }
    return parts.join(' · ');
  }

  private computeFilteredGroups(): DrawerProjectGroup[] {
    const query = this.uiState.drawerSearchQuery.trim().toLowerCase();
    const convsByProject: Map<string, ConversationItem[]> = new Map<string, ConversationItem[]>();

    for (let i = 0; i < this.uiState.conversations.length; i++) {
      const c = this.uiState.conversations[i];
      const pid = c.projectId.trim().length > 0 ? c.projectId : 'outside-of-project';
      const existing = convsByProject.get(pid);
      if (existing !== undefined) {
        existing.push(c);
      } else {
        convsByProject.set(pid, [c]);
      }
    }

    const allProjects: ProjectItem[] = this.uiState.projects.slice();
    const knownIds: Set<string> = new Set<string>();
    for (let i = 0; i < allProjects.length; i++) {
      knownIds.add(allProjects[i].id);
    }

    convsByProject.forEach((convs: ConversationItem[], pid: string) => {
      if (!knownIds.has(pid) && convs.length > 0) {
        const first = convs[0];
        const synth = new ProjectItem();
        synth.id = pid;
        synth.name = first.projectName.trim().length > 0 ? first.projectName : '未归属项目';
        synth.workspacePaths = first.workspacePaths.slice();
        synth.count = convs.length;
        synth.lastUpdateTime = first.updateTime;
        allProjects.push(synth);
      }
    });

    const out: DrawerProjectGroup[] = [];
    for (let i = 0; i < allProjects.length; i++) {
      const proj = allProjects[i];
      const rawConvs = convsByProject.get(proj.id);
      const allConvs: ConversationItem[] = rawConvs !== undefined ? rawConvs : [];
      const projNameMatches = query.length > 0 && proj.name.toLowerCase().indexOf(query) >= 0;

      let matchedConvs: ConversationItem[] = allConvs;
      if (query.length > 0 && !projNameMatches) {
        const sub: ConversationItem[] = [];
        for (let j = 0; j < allConvs.length; j++) {
          const c = allConvs[j];
          if (
            c.title.toLowerCase().indexOf(query) >= 0 ||
            c.summary.toLowerCase().indexOf(query) >= 0
          ) {
            sub.push(c);
          }
        }
        matchedConvs = sub;
      }

      if (query.length > 0 && !projNameMatches && matchedConvs.length === 0) {
        continue;
      }

      let hasRunning = false;
      for (let j = 0; j < allConvs.length; j++) {
        if (allConvs[j].runState === 'RUN_STATE_RUNNING') {
          hasRunning = true;
          break;
        }
      }

      // Build deterministic content key so ArkUI V1 ForEach refreshes whenever any child conversation mutates
      const keyParts: string[] = [proj.id, proj.name, hasRunning ? '1' : '0', String(matchedConvs.length)];
      for (let j = 0; j < matchedConvs.length; j++) {
        const c = matchedConvs[j];
        keyParts.push(
          `${c.id}:${c.runState}:${c.title}:${c.updateTime}:${c.pinned ? 1 : 0}:${c.starred ? 1 : 0}`,
        );
      }
      out.push(new DrawerProjectGroup(proj, matchedConvs, hasRunning, keyParts.join('|')));
    }
    return out;
  }

  private async handlePullRefresh(): Promise<void> {
    try {
      await this.store.refreshHome();
    } finally {
      this.isPullRefreshing = false;
    }
  }

  private getConvKey(conv: ConversationItem): string {
    return `${conv.id}|${conv.runState}|${conv.title}|${conv.updateTime}|${conv.pinned ? 1 : 0}|${conv.starred ? 1 : 0}`;
  }

  @Builder
  private TopHostCard() {
    Row({ space: 10 }) {
      // Host avatar + wrapped host/planTier + status (clicking navigates to Companion tab)
      Row({ space: 10 }) {
        WorkBuddyProjectAvatar({
          colors: this.colors,
          avatarSize: 40,
          symbolRes: $r('sys.symbol.computer'),
          isRunning: this.uiState.wsConnected,
          dotAtTopRight: false,
          dotBorderColor: this.colors.surface,
        })

        Column({ space: 2 }) {
          // Flex wrap prevents overflow in 82%-width narrow side drawer
          Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
            Text(this.uiState.getDisplayServerHost())
              .fontSize(14.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .margin({ right: 6, bottom: 2 })

            if (this.uiState.getPlanTierLabel().length > 0) {
              Text(this.uiState.getPlanTierLabel())
                .fontSize(10)
                .fontWeight(600)
                .fontColor(this.colors.inkSecondary)
                .backgroundColor(this.colors.muted)
                .borderRadius(WorkBuddyRadii.PILL)
                .padding({ left: 6, right: 6, top: 1.5, bottom: 1.5 })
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
              dotSize: 6,
            })
            Text(`${this.uiState.getStatusLabel()} · 插件 v${this.getPluginVersion()}`)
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
      }
      .layoutWeight(1)
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        this.store.closeDrawer();
        this.store.selectTab(MainTab.SETTINGS);
      })

      // Quick rescan QR icon button
      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph($r('sys.symbol.qrcode'))
          .fontSize(16)
          .fontColor([this.colors.inkPrimary])
          .fontWeight(FontWeight.Medium)
      }
      .width(32)
      .height(32)
      .borderRadius(10)
      .backgroundColor(this.colors.muted)
      .onClick(() => {
        this.store.connectWithQr();
      })
    }
    .width('100%')
    .padding({ left: 13, right: 12, top: 12, bottom: 12 })
    .borderRadius(18)
    .backgroundColor(this.colors.surface)
    .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 8, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
    )
    .alignItems(VerticalAlign.Center)
    .scale({ x: this.hostPressed ? 0.985 : 1, y: this.hostPressed ? 0.985 : 1 })
    .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
    .onTouch((ev: TouchEvent) => {
      if (ev.type === TouchType.Down) {
        this.hostPressed = true;
      } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
        this.hostPressed = false;
      }
    })
  }

  @Builder
  private ConversationRow(conv: ConversationItem, projectId: string) {
    Column({ space: 5 }) {
      Row({ space: 7 }) {
        if (conv.runState === 'RUN_STATE_RUNNING') {
          Column() {
            WorkBuddyEmeraldDot({
              colors: this.colors,
              active: true,
              pulse: true,
              dotSize: 7,
            })
          }
          .padding({ top: 5 })
        }

        Text(conv.title.trim().length > 0 ? conv.title.trim() : '未命名对话')
          .fontSize(13.5)
          .lineHeight(18.5)
          .fontWeight(conv.id === this.uiState.currentConvId ? 600 : FontWeight.Medium)
          .fontColor(this.colors.inkPrimary)
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        // Read-only desktop pinned & starred indicators
        if (conv.pinned || conv.starred) {
          Row({ space: 4 }) {
            if (conv.pinned) {
              SymbolGlyph($r('sys.symbol.pin'))
                .fontSize(11.5)
                .fontColor([this.colors.inkSecondary])
            }
            if (conv.starred) {
              SymbolGlyph($r('sys.symbol.star'))
                .fontSize(12)
                .fontColor([this.colors.inkSecondary])
            }
          }
          .padding({ top: 3 })
          .alignItems(VerticalAlign.Center)
        }
      }
      .width('100%')
      .alignItems(VerticalAlign.Top)

      if (
        conv.id === this.uiState.activeDesktopConvId ||
        this.formatConvRateLine(conv).length > 0 ||
        formatRelativeTime(conv.updateTime).length > 0
      ) {
        Flex({ wrap: FlexWrap.Wrap, alignItems: ItemAlign.Center }) {
          if (conv.id === this.uiState.activeDesktopConvId) {
            Text('桌面当前')
              .fontSize(10)
              .fontWeight(600)
              .fontColor(this.colors.emerald)
              .backgroundColor(this.colors.emeraldSoft)
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 6, right: 6, top: 1.5, bottom: 1.5 })
              .maxLines(1)
              .margin({ right: 6, bottom: 2 })
          }

          if (this.formatConvRateLine(conv).length > 0) {
            Text(this.formatConvRateLine(conv))
              .fontSize(10.5)
              .fontWeight(conv.runState === 'RUN_STATE_RUNNING' ? FontWeight.Medium : FontWeight.Regular)
              .fontColor(
                conv.runState === 'RUN_STATE_RUNNING'
                  ? this.colors.inkPrimary
                  : this.colors.inkSecondary,
              )
              .opacity(conv.runState === 'RUN_STATE_RUNNING' ? 0.80 : 1)
              .maxLines(1)
              .margin({ right: 6, bottom: 2 })
          }

          if (formatRelativeTime(conv.updateTime).length > 0) {
            Text(formatRelativeTime(conv.updateTime))
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .margin({ bottom: 2 })
          }
        }
        .width('100%')
      }
    }
    .width('100%')
    .padding({ left: 10, right: 10, top: 9, bottom: 9 })
    .margin({ bottom: 3 })
    .borderRadius(13)
    .backgroundColor(
      conv.id === this.uiState.currentConvId
        ? this.colors.drawerSelected
        : Color.Transparent,
    )
    .alignItems(HorizontalAlign.Start)
    .onClick(() => {
      this.store.selectConversation(conv.id, projectId, false);
    })
  }

  @Builder
  private ProjectGroupCard(group: DrawerProjectGroup) {
    Column({ space: 2 }) {
      // Collapsible project header row
      Row({ space: 10 }) {
        WorkBuddyProjectAvatar({
          colors: this.colors,
          avatarSize: 34,
          symbolRes: this.getProjectSymbol(group.project),
          isRunning: group.hasRunning,
          dotAtTopRight: false,
          dotBorderColor:
            this.uiState.drawerHighlightedProjectId === group.project.id
              ? this.colors.surface
              : this.colors.canvas,
        })

        Column({ space: 2 }) {
          Row({ space: 6 }) {
            Text(group.project.name)
              .fontSize(13.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)

            Text(`${group.conversations.length}`)
              .fontSize(11)
              .fontWeight(600)
              .fontColor(
                this.uiState.drawerHighlightedProjectId === group.project.id
                  ? this.colors.emerald
                  : this.colors.inkSecondary,
              )
              .backgroundColor(
                this.uiState.drawerHighlightedProjectId === group.project.id
                  ? this.colors.emeraldSoft
                  : this.colors.muted,
              )
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 6, right: 6, top: 1, bottom: 1 })
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)

          if (this.uiState.drawerHighlightedProjectId === group.project.id) {
            Text(formatShortWorkspacePath(group.project.workspacePaths))
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .width('100%')
          }
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)

        SymbolGlyph($r('sys.symbol.chevron_down'))
          .fontSize(13.5)
          .fontColor([this.colors.inkSecondary])
          .fontWeight(FontWeight.Medium)
          .rotate({
            angle: this.isProjectCollapsed(
              group.project.id,
              this.uiState.drawerHighlightedProjectId === group.project.id,
            )
              ? -90
              : 0,
          })
          .animation({ duration: 180, curve: Curve.FastOutSlowIn })
      }
      .width('100%')
      .padding({ left: 6, right: 6, top: 6, bottom: 6 })
      .borderRadius(12)
      .alignItems(VerticalAlign.Center)
      .onClick(() => {
        this.toggleProjectCollapse(group.project.id);
      })

      // Conversations inside this project
      if (
        !this.isProjectCollapsed(
          group.project.id,
          this.uiState.drawerHighlightedProjectId === group.project.id,
        )
      ) {
        Column({ space: 0 }) {
          ForEach(
            group.conversations,
            (conv: ConversationItem) => {
              this.ConversationRow(conv, group.project.id)
            },
            (conv: ConversationItem) => this.getConvKey(conv),
          )
        }
        .width('100%')
        .padding({ top: 2 })
      }
    }
    .width('100%')
    .padding(6)
    .borderRadius(18)
    .backgroundColor(
      this.uiState.drawerHighlightedProjectId === group.project.id
        ? this.colors.surface
        : Color.Transparent,
    )
    .border(
      this.uiState.drawerHighlightedProjectId === group.project.id
        ? { width: 1.5, color: this.colors.emerald }
        : { width: 0, color: Color.Transparent },
    )
    .shadow(
      this.uiState.drawerHighlightedProjectId === group.project.id
        ? {
          radius: 14,
          color: this.colors.emeraldSoft,
          offsetX: 0,
          offsetY: 3,
        }
        : { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 },
    )
    .animation({ duration: 220, curve: Curve.FastOutSlowIn })
  }

  build() {
    Column({ space: 11 }) {
      // 1. Top Desktop Companion Host Card
      this.TopHostCard()

      // 2. Full-width Ceramic Floating "新建对话" Large Capsule
      Row({ space: 7 }) {
        SymbolGlyph($r('sys.symbol.plus'))
          .fontSize(17)
          .fontColor([this.colors.inkPrimary])
          .fontWeight(FontWeight.Medium)
        Text('新建对话')
          .fontSize(14.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
      }
      .width('100%')
      .height(44)
      .borderRadius(16)
      .backgroundColor(this.colors.surface)
      .border({
        width: this.colors.isDark ? 1 : 0.5,
        color: this.colors.floatingControlBorder,
      })
      .shadow({
        radius: this.colors.isDark ? 10 : 12,
        color: this.colors.shadowControl,
        offsetX: 0,
        offsetY: 4,
      })
      .justifyContent(FlexAlign.Center)
      .alignItems(VerticalAlign.Center)
      .scale({ x: this.newChatPressed ? 0.98 : 1, y: this.newChatPressed ? 0.98 : 1 })
      .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
      .onTouch((ev: TouchEvent) => {
        if (ev.type === TouchType.Down) {
          this.newChatPressed = true;
        } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
          this.newChatPressed = false;
        }
      })
      .onClick(() => {
        this.store.startNewChat(this.uiState.currentConvProjectId, false);
      })

      // 3. Real-time Search Filter Input
      Row({ space: 6 }) {
        SymbolGlyph($r('sys.symbol.magnifyingglass'))
          .fontSize(15)
          .fontColor([this.colors.inkSecondary])
          .fontWeight(FontWeight.Medium)

        TextInput({ text: this.uiState.drawerSearchQuery, placeholder: '搜索项目或会话…' })
          .layoutWeight(1)
          .height(36)
          .padding(0)
          .backgroundColor(Color.Transparent)
          .fontSize(13.5)
          .fontColor(this.colors.inkPrimary)
          .placeholderColor(this.colors.inkSecondary)
          .caretColor(this.colors.emerald)
          .onFocus(() => {
            this.searchFocused = true;
          })
          .onBlur(() => {
            this.searchFocused = false;
          })
          .onChange((val: string) => {
            if (val !== this.uiState.drawerSearchQuery) {
              this.store.setDrawerSearchQuery(val);
            }
          })

        if (this.uiState.drawerSearchQuery.length > 0) {
          Stack({ alignContent: Alignment.Center }) {
            SymbolGlyph($r('sys.symbol.xmark'))
              .fontSize(12)
              .fontColor([this.colors.inkSecondary])
              .fontWeight(FontWeight.Medium)
          }
          .width(24)
          .height(24)
          .borderRadius(WorkBuddyRadii.PILL)
          .onClick(() => {
            this.store.setDrawerSearchQuery('');
          })
        }
      }
      .width('100%')
      .height(38)
      .padding({ left: 10, right: 8 })
      .borderRadius(WorkBuddyRadii.INPUT)
      .backgroundColor(this.searchFocused ? this.colors.surface : this.colors.muted)
      .border({
        width: 1,
        color: this.searchFocused ? this.colors.hairline : this.colors.subtleBorder,
      })
      .alignItems(VerticalAlign.Center)
      .animation({ duration: 160, curve: Curve.EaseOut })

      // 4. Project-Grouped Conversation List with Pull-to-Refresh
      Refresh({ refreshing: $$this.isPullRefreshing }) {
        if (this.filteredGroups.length === 0) {
          List() {
            ListItem() {
              Column({ space: 8 }) {
                SymbolGlyph(
                  this.uiState.drawerSearchQuery.trim().length > 0
                    ? $r('sys.symbol.magnifyingglass')
                    : $r('sys.symbol.folder'),
                )
                  .fontSize(26)
                  .fontColor([this.colors.inkTertiary])
                Text(
                  this.uiState.drawerSearchQuery.trim().length > 0
                    ? '未找到匹配的项目或会话'
                    : '暂无项目记录，下拉刷新同步桌面',
                )
                  .fontSize(13)
                  .fontColor(this.colors.inkSecondary)
                  .textAlign(TextAlign.Center)
              }
              .width('100%')
              .padding({ top: 48, bottom: 48, left: 14, right: 14 })
              .alignItems(HorizontalAlign.Center)
            }
          }
          .width('100%')
          .height('100%')
          .scrollBar(BarState.Off)
        } else {
          List({ space: 8, scroller: this.listScroller }) {
            ForEach(
              this.filteredGroups,
              (group: DrawerProjectGroup) => {
                ListItem() {
                  this.ProjectGroupCard(group)
                }
              },
              (group: DrawerProjectGroup) => group.contentKey,
            )
          }
          .width('100%')
          .height('100%')
          .padding({ bottom: 10 })
          .scrollBar(BarState.Off)
          .edgeEffect(EdgeEffect.Spring)
        }
      }
      .layoutWeight(1)
      .width('100%')
      .onRefreshing(() => {
        this.handlePullRefresh();
      })

      // 5. Pinned Bottom Read-Only Delivery Queue & Companion Status Entry
      Row({ space: 7 }) {
        WorkBuddyEmeraldDot({
          colors: this.colors,
          active: this.uiState.wsConnected,
          pulse: false,
          dotSize: 6.5,
        })
        Text(
          `${this.uiState.getConnectedClientsCount()} 台在线 · 队列 ${this.uiState.getPendingQueueCount()} · ${this.uiState.getWaitUntilDesktopIdle() ? '防误注已开' : '自由注入'}`,
        )
          .fontSize(11.5)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
        SymbolGlyph($r('sys.symbol.chevron_right'))
          .fontSize(14)
          .fontColor([this.colors.inkSecondary])
          .fontWeight(FontWeight.Medium)
      }
      .width('100%')
      .padding({ left: 12, right: 12, top: 10, bottom: 10 })
      .borderRadius(14)
      .backgroundColor(this.colors.surface)
      .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
      .shadow(
        this.colors.isDark
          ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
          : { radius: 6, color: this.colors.shadowCard, offsetX: 0, offsetY: 1.5 },
      )
      .alignItems(VerticalAlign.Center)
      .scale({ x: this.footerPressed ? 0.985 : 1, y: this.footerPressed ? 0.985 : 1 })
      .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
      .onTouch((ev: TouchEvent) => {
        if (ev.type === TouchType.Down) {
          this.footerPressed = true;
        } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
          this.footerPressed = false;
        }
      })
      .onClick(() => {
        this.store.closeDrawer();
        this.store.openQueueSheet();
      })
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
    .padding({
      left: 16,
      right: 14,
      top: this.uiState.statusBarHeightVp + 10,
      bottom: Math.max(14, this.uiState.navIndicatorHeightVp + 10),
    })
  }
}
