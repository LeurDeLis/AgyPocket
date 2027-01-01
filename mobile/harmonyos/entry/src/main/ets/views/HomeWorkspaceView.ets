import {
  SegmentOption,
  WorkBuddyDoublePillButton,
  WorkBuddyEmeraldDot,
  WorkBuddyProjectAvatar,
  WorkBuddySegmentedControl,
  WorkBuddyTopFadeBackdrop,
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

class LiveBannerTelemetry {
  isRunning: boolean = false;
  latestTps: number | null = null;
  usedPct: number | null = null;
  contextTokens: number | null = null;
  limitTokens: number | null = null;

  constructor(
    isRunning: boolean = false,
    latestTps: number | null = null,
    usedPct: number | null = null,
    contextTokens: number | null = null,
    limitTokens: number | null = null,
  ) {
    this.isRunning = isRunning;
    this.latestTps = latestTps;
    this.usedPct = usedPct;
    this.contextTokens = contextTokens;
    this.limitTokens = limitTokens;
  }
}

function drawRoundedRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number,
): void {
  const rr = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + rr, y);
  ctx.lineTo(x + w - rr, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + rr);
  ctx.lineTo(x + w, y + h - rr);
  ctx.quadraticCurveTo(x + w, y + h, x + w - rr, y + h);
  ctx.lineTo(x + rr, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - rr);
  ctx.lineTo(x, y + rr);
  ctx.quadraticCurveTo(x, y, x + rr, y);
  ctx.closePath();
}

function resolveProjectSymbol(project: ProjectItem): Resource {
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
 * Pure ArkUI Canvas minimalist monochrome line-art desktop companion illustration with emerald eyes.
 */
@Component
struct WorkBuddyMascotCanvas {
  @Prop @Watch('onVisualChange') strokeColor: string = '#1E1E1E';
  @Prop @Watch('onVisualChange') eyeColor: string = '#00A885';
  @Prop @Watch('onVisualChange') awake: boolean = true;
  @Prop @Watch('onVisualChange') happy: boolean = false;
  @Prop @Watch('onVisualChange') canvasSize: number = 30;

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private isReady: boolean = false;

  onVisualChange(): void {
    this.draw();
  }

  private draw(): void {
    if (!this.isReady) {
      return;
    }
    const w = this.ctx.width > 0 ? this.ctx.width : this.canvasSize;
    const h = this.ctx.height > 0 ? this.ctx.height : this.canvasSize;
    const s = Math.min(w, h) / 36;
    if (s <= 0) {
      return;
    }

    this.ctx.clearRect(0, 0, w, h);
    this.ctx.save();
    this.ctx.strokeStyle = this.strokeColor;
    this.ctx.lineWidth = 1.75 * s;
    this.ctx.lineCap = 'round';
    this.ctx.lineJoin = 'round';

    // Monitor outer shell
    drawRoundedRectPath(this.ctx, 4 * s, 6 * s, 28 * s, 19 * s, 5.5 * s);
    this.ctx.stroke();

    // Stand neck and base
    this.ctx.beginPath();
    this.ctx.moveTo(18 * s, 25 * s);
    this.ctx.lineTo(18 * s, 29.5 * s);
    this.ctx.moveTo(13 * s, 29.5 * s);
    this.ctx.lineTo(23 * s, 29.5 * s);
    this.ctx.stroke();

    // Emerald companion eyes or sleeping dashes
    if (this.awake) {
      this.ctx.fillStyle = this.eyeColor;
      this.ctx.beginPath();
      this.ctx.arc(13.5 * s, 14.8 * s, 2.15 * s, 0, Math.PI * 2);
      this.ctx.fill();

      this.ctx.beginPath();
      this.ctx.arc(22.5 * s, 14.8 * s, 2.15 * s, 0, Math.PI * 2);
      this.ctx.fill();

      // Ceramic specular catch-lights
      this.ctx.fillStyle = 'rgba(255, 255, 255, 0.78)';
      this.ctx.beginPath();
      this.ctx.arc(14.1 * s, 14.1 * s, 0.65 * s, 0, Math.PI * 2);
      this.ctx.fill();

      this.ctx.beginPath();
      this.ctx.arc(23.1 * s, 14.1 * s, 0.65 * s, 0, Math.PI * 2);
      this.ctx.fill();
    } else {
      this.ctx.strokeStyle = this.eyeColor;
      this.ctx.lineWidth = 1.6 * s;
      this.ctx.beginPath();
      this.ctx.moveTo(11.6 * s, 15 * s);
      this.ctx.lineTo(15.2 * s, 15 * s);
      this.ctx.moveTo(20.8 * s, 15 * s);
      this.ctx.lineTo(24.4 * s, 15 * s);
      this.ctx.stroke();
    }

    // Subtle smile curve
    this.ctx.strokeStyle = this.strokeColor;
    this.ctx.lineWidth = 1.45 * s;
    this.ctx.beginPath();
    if (this.happy) {
      this.ctx.moveTo(15.2 * s, 19.3 * s);
      this.ctx.quadraticCurveTo(18 * s, 21.6 * s, 20.8 * s, 19.3 * s);
    } else {
      this.ctx.moveTo(15.6 * s, 19.6 * s);
      this.ctx.quadraticCurveTo(18 * s, 20.6 * s, 20.4 * s, 19.6 * s);
    }
    this.ctx.stroke();
    this.ctx.restore();
  }

  build() {
    Canvas(this.ctx)
      .width(this.canvasSize)
      .height(this.canvasSize)
      .onReady(() => {
        this.isReady = true;
        this.draw();
      })
  }
}

/**
 * Home Workspace View (Tab 0 in Workspace-First navigation mode).
 * Stable Phase 2 props signature: { uiState, colors, store }.
 */
@Component
export struct HomeWorkspaceView {
  @ObjectLink uiState: AppUiState;
  @ObjectLink colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();

  @State private heroCollapsed: boolean = false;
  @State private filterMode: string = 'all';
  @State private pullRefreshing: boolean = false;
  @State private searchFocused: boolean = false;

  private getRunningConversations(): ConversationItem[] {
    const out: ConversationItem[] = [];
    for (let i = 0; i < this.uiState.conversations.length; i++) {
      const c = this.uiState.conversations[i];
      if (c.runState === 'RUN_STATE_RUNNING') {
        out.push(c);
      }
    }
    const activeId = this.uiState.activeDesktopConvId;
    out.sort((a: ConversationItem, b: ConversationItem): number => {
      const aAct = a.id === activeId ? 1 : 0;
      const bAct = b.id === activeId ? 1 : 0;
      if (aAct !== bAct) {
        return bAct - aAct;
      }
      if (a.updateTime === b.updateTime) {
        return 0;
      }
      return a.updateTime > b.updateTime ? -1 : 1;
    });
    return out;
  }

  private getActiveBannerConversations(runningConvs: ConversationItem[]): ConversationItem[] {
    if (runningConvs.length > 0) {
      return runningConvs.length > 6 ? runningConvs.slice(0, 6) : runningConvs;
    }
    const activeId = this.uiState.activeDesktopConvId;
    if (activeId.trim().length > 0) {
      for (let i = 0; i < this.uiState.conversations.length; i++) {
        if (this.uiState.conversations[i].id === activeId) {
          return [this.uiState.conversations[i]];
        }
      }
    }
    return [];
  }

  private buildTelemetryMap(): Map<string, LiveBannerTelemetry> {
    const map: Map<string, LiveBannerTelemetry> = new Map<string, LiveBannerTelemetry>();

    const mergeEntry = (
      cascadeId: string,
      isRunning: boolean,
      latestTps: number | null,
      usedPct: number | null,
      contextTokens: number | null,
      limitTokens: number | null,
    ): void => {
      const key = cascadeId.trim().toLowerCase();
      if (key.length === 0) {
        return;
      }
      const prev = map.get(key);
      const nextPct = usedPct !== null ? usedPct : (prev !== undefined ? prev.usedPct : null);
      let nextCtx = contextTokens !== null ? contextTokens : (prev !== undefined ? prev.contextTokens : null);
      let nextLim = limitTokens !== null ? limitTokens : (prev !== undefined ? prev.limitTokens : null);
      if (nextPct !== null && nextCtx !== null && nextLim !== null && nextLim > 0) {
        const implied = (nextCtx / nextLim) * 100;
        if (Math.abs(implied - nextPct) > 18) {
          nextCtx = null;
          nextLim = null;
        }
      }
      const nextTps = latestTps !== null ? latestTps : (prev !== undefined ? prev.latestTps : null);
      const nextRun = isRunning || (prev !== undefined && prev.isRunning);
      map.set(key, new LiveBannerTelemetry(nextRun, nextTps, nextPct, nextCtx, nextLim));
    };

    const ov = this.uiState.usageOverview;
    if (ov !== null) {
      for (let i = 0; i < ov.activeSessions.length; i++) {
        const s = ov.activeSessions[i];
        mergeEntry(
          s.cascadeId,
          s.isRunning,
          s.latestTps !== null ? s.latestTps : s.avgTps,
          s.usedPct,
          s.contextTokens,
          s.limitTokens,
        );
      }
      if (ov.session !== null) {
        const key = ov.session.cascadeId.trim().toLowerCase();
        if (key.length > 0 && !map.has(key)) {
          mergeEntry(
            ov.session.cascadeId,
            ov.session.isRunning,
            ov.session.latestTps !== null ? ov.session.latestTps : ov.session.avgTps,
            ov.session.usedPct,
            ov.session.contextTokens,
            ov.session.limitTokens,
          );
        }
      }
    }

    const snap = this.uiState.usageSnapshot;
    if (snap !== null) {
      for (let i = 0; i < snap.activeSessions.length; i++) {
        const a = snap.activeSessions[i];
        mergeEntry(
          a.cascadeId,
          a.isRunning,
          a.latestTps !== null ? a.latestTps : a.avgTps,
          a.usedPct,
          a.contextTokens,
          a.limitTokens,
        );
      }
      if (snap.activeConversation !== null) {
        const a = snap.activeConversation;
        mergeEntry(
          a.cascadeId,
          a.isRunning,
          a.latestTps !== null ? a.latestTps : a.avgTps,
          a.usedPct,
          a.contextTokens,
          a.limitTokens,
        );
      }
    }
    return map;
  }

  private getRunningProjectSet(): Set<string> {
    const set: Set<string> = new Set<string>();
    for (let i = 0; i < this.uiState.conversations.length; i++) {
      const c = this.uiState.conversations[i];
      if (c.runState === 'RUN_STATE_RUNNING') {
        set.add(c.projectId);
      }
    }
    return set;
  }

  private getLatestConvByProject(): Map<string, ConversationItem> {
    const map: Map<string, ConversationItem> = new Map<string, ConversationItem>();
    for (let i = 0; i < this.uiState.conversations.length; i++) {
      const c = this.uiState.conversations[i];
      if (!map.has(c.projectId)) {
        map.set(c.projectId, c);
      }
    }
    return map;
  }

  private getFilteredProjects(runningSet: Set<string>): ProjectItem[] {
    const q = this.uiState.projectSearchQuery.trim().toLowerCase();
    const matched: ProjectItem[] = [];

    for (let i = 0; i < this.uiState.projects.length; i++) {
      const proj = this.uiState.projects[i];
      if (q.length > 0) {
        let hit = proj.name.toLowerCase().indexOf(q) >= 0;
        if (!hit) {
          for (let j = 0; j < proj.workspacePaths.length; j++) {
            if (proj.workspacePaths[j].toLowerCase().indexOf(q) >= 0) {
              hit = true;
              break;
            }
          }
        }
        if (!hit) {
          for (let k = 0; k < this.uiState.conversations.length; k++) {
            const c = this.uiState.conversations[k];
            if (
              c.projectId === proj.id &&
              (c.title.toLowerCase().indexOf(q) >= 0 || c.summary.toLowerCase().indexOf(q) >= 0)
            ) {
              hit = true;
              break;
            }
          }
        }
        if (!hit) {
          continue;
        }
      }
      matched.push(proj);
    }

    if (this.filterMode === 'running') {
      const onlyRunning: ProjectItem[] = [];
      for (let i = 0; i < matched.length; i++) {
        if (runningSet.has(matched[i].id)) {
          onlyRunning.push(matched[i]);
        }
      }
      return onlyRunning;
    }

    const runningList: ProjectItem[] = [];
    const idleList: ProjectItem[] = [];
    for (let i = 0; i < matched.length; i++) {
      if (runningSet.has(matched[i].id)) {
        runningList.push(matched[i]);
      } else {
        idleList.push(matched[i]);
      }
    }
    return runningList.concat(idleList);
  }

  private getTotalRunningProjectCount(runningSet: Set<string>): number {
    let count = 0;
    for (let i = 0; i < this.uiState.projects.length; i++) {
      if (runningSet.has(this.uiState.projects[i].id)) {
        count += 1;
      }
    }
    return count;
  }

  private getStatusBadgeText(): string {
    if (this.uiState.wsConnected) {
      const ver = this.uiState.bridgeStatus !== null ? this.uiState.bridgeStatus.version.trim() : '';
      return ver.length > 0 ? `v${ver}` : this.uiState.getStatusLabel();
    }
    return this.uiState.getStatusLabel();
  }

  private getFilterOptions(runningProjCount: number): SegmentOption[] {
    return [
      new SegmentOption('all', `全部项目 (${this.uiState.projects.length})`),
      new SegmentOption('running', `运行中 (${runningProjCount})`),
    ];
  }

  private getCompanionBannerTitle(runningCount: number): string {
    if (!this.uiState.wsConnected) {
      return '桌面桥接等待重连';
    }
    if (runningCount > 0) {
      return `桌面 ${runningCount} 线程运行中`;
    }
    return '桌面在线待命中';
  }

  private getCompanionBannerSubtitle(): string {
    const clients = this.uiState.getConnectedClientsCount();
    const pending = this.uiState.getPendingQueueCount();
    const guard = this.uiState.getWaitUntilDesktopIdle() ? '防误注已开启' : '即时注入';
    return `${clients} 台客户端在线 · 队列 ${pending} · ${guard}`;
  }

  private toggleHeroCollapse(): void {
    try {
      this.getUIContext().animateTo(
        { duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn },
        () => {
          this.heroCollapsed = !this.heroCollapsed;
        },
      );
    } catch (_err) {
      this.heroCollapsed = !this.heroCollapsed;
    }
  }

  @Builder
  private LiveTelemetryCard(
    conv: ConversationItem,
    telemetry: LiveBannerTelemetry | undefined,
    fixedWidth: number,
  ) {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Row({ space: 6 }) {
          WorkBuddyEmeraldDot({
            colors: this.colors,
            active: conv.runState === 'RUN_STATE_RUNNING' || (telemetry !== undefined && telemetry.isRunning),
            pulse: conv.runState === 'RUN_STATE_RUNNING' || (telemetry !== undefined && telemetry.isRunning),
            dotSize: 6.5,
          })
          Text(conv.projectName.trim().length > 0 ? conv.projectName : '本地项目')
            .fontSize(12)
            .fontWeight(600)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)
        }
        .layoutWeight(1)
        .alignItems(VerticalAlign.Center)

        if (telemetry !== undefined && telemetry.latestTps !== null && telemetry.latestTps > 0) {
          Text(`${telemetry.latestTps.toFixed(1)} tok/s`)
            .fontFamily('monospace')
            .fontSize(11)
            .fontWeight(600)
            .fontColor(this.colors.emerald)
            .backgroundColor(this.colors.emeraldSoft)
            .borderRadius(WorkBuddyRadii.PILL)
            .padding({ left: 8, right: 8, top: 2.5, bottom: 2.5 })
            .maxLines(1)
        } else {
          Text(conv.runState === 'RUN_STATE_RUNNING' ? '运行中' : '桌面当前')
            .fontSize(10.5)
            .fontWeight(600)
            .fontColor(conv.runState === 'RUN_STATE_RUNNING' ? this.colors.emerald : this.colors.inkSecondary)
            .backgroundColor(conv.runState === 'RUN_STATE_RUNNING' ? this.colors.emeraldSoft : this.colors.muted)
            .borderRadius(WorkBuddyRadii.PILL)
            .padding({ left: 8, right: 8, top: 2.5, bottom: 2.5 })
            .maxLines(1)
        }
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      Row({ space: 6 }) {
        Text(conv.title.trim().length > 0 ? conv.title : '未命名对话')
          .fontSize(14.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        SymbolGlyph($r('sys.symbol.chevron_right'))
          .fontSize(14)
          .fontColor([this.colors.inkTertiary])
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      if (this.resolveTelemetryPct(telemetry) !== null) {
        Column({ space: 5 }) {
          Row({ space: 8 }) {
            Text(this.resolveTelemetryCtxLabel(telemetry))
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)

            Text(`${Math.round(this.resolveTelemetryPct(telemetry)!)}%`)
              .fontFamily('monospace')
              .fontSize(11)
              .fontWeight(600)
              .fontColor(this.resolvePctBarColor(this.resolveTelemetryPct(telemetry)!))
              .maxLines(1)
          }
          .width('100%')

          Stack({ alignContent: Alignment.Start }) {
            Column()
              .width('100%')
              .height(4.5)
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.colors.muted)

            Column()
              .width(`${Math.max(3, Math.min(100, Math.round(this.resolveTelemetryPct(telemetry)!)))}%`)
              .height(4.5)
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.resolvePctBarColor(this.resolveTelemetryPct(telemetry)!))
          }
          .width('100%')
          .height(4.5)
        }
        .width('100%')
      }
    }
    .width(fixedWidth > 0 ? fixedWidth : '100%')
    .padding({ left: 14, right: 14, top: 13, bottom: 13 })
    .borderRadius(18)
    .backgroundColor(this.colors.surface)
    .border({
      width: 1,
      color: conv.runState === 'RUN_STATE_RUNNING'
        ? (this.colors.isDark ? 'rgba(16, 200, 158, 0.36)' : 'rgba(0, 168, 133, 0.28)')
        : this.colors.cardBorder,
    })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
    )
    .onClick(() => {
      this.store.selectConversation(conv.id, conv.projectId, false);
    })
  }

  private resolveTelemetryPct(telemetry: LiveBannerTelemetry | undefined): number | null {
    if (telemetry === undefined) {
      return null;
    }
    if (telemetry.usedPct !== null) {
      return Math.max(0, Math.min(100, telemetry.usedPct));
    }
    if (telemetry.contextTokens !== null && telemetry.limitTokens !== null && telemetry.limitTokens > 0) {
      return Math.max(0, Math.min(100, (telemetry.contextTokens / telemetry.limitTokens) * 100));
    }
    return null;
  }

  private resolveTelemetryCtxLabel(telemetry: LiveBannerTelemetry | undefined): string {
    if (
      telemetry !== undefined &&
      telemetry.contextTokens !== null &&
      telemetry.limitTokens !== null &&
      telemetry.limitTokens > 0
    ) {
      return `上下文窗口 ${Math.round(telemetry.contextTokens / 1000)}k / ${Math.round(telemetry.limitTokens / 1000)}k`;
    }
    return '当前会话上下文占用';
  }

  private resolvePctBarColor(pct: number): string {
    if (pct >= 82) {
      return this.colors.dangerRed;
    }
    if (pct >= 65) {
      return this.colors.warnAmber;
    }
    return this.colors.emerald;
  }

  @Builder
  private ProjectCard(
    proj: ProjectItem,
    latestConv: ConversationItem | undefined,
    hasRunning: boolean,
  ) {
    Column({ space: 10 }) {
      Row({ space: 12 }) {
        WorkBuddyProjectAvatar({
          colors: this.colors,
          avatarSize: 44,
          symbolRes: resolveProjectSymbol(proj),
          isRunning: hasRunning,
          dotAtTopRight: true,
          dotBorderColor: this.colors.surface,
        })

        Column({ space: 4 }) {
          Row({ space: 8 }) {
            Text(proj.name)
              .fontSize(15.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)

            if (this.resolveProjectRelTime(proj, latestConv).length > 0) {
              Text(this.resolveProjectRelTime(proj, latestConv))
                .fontSize(11.5)
                .fontColor(this.colors.inkTertiary)
                .maxLines(1)
            }
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)

          Row({ space: 8 }) {
            Text(formatShortWorkspacePath(proj.workspacePaths))
              .fontFamily('monospace')
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)

            Text(`${proj.count} 会话`)
              .fontSize(10.5)
              .fontWeight(600)
              .fontColor(this.colors.inkSecondary)
              .backgroundColor(this.colors.muted)
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 7, right: 7, top: 2, bottom: 2 })
              .maxLines(1)
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      if (latestConv !== undefined) {
        Column()
          .width('100%')
          .height(0.8)
          .backgroundColor(this.colors.hairline)

        Row({ space: 8 }) {
          Text(this.resolveProjectPreview(proj, latestConv))
            .fontSize(12)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .layoutWeight(1)

          Row({ space: 4 }) {
            if (hasRunning) {
              WorkBuddyEmeraldDot({
                colors: this.colors,
                active: true,
                pulse: false,
                dotSize: 5.5,
              })
            }
            Text(hasRunning ? '运行中' : '待机')
              .fontSize(10.5)
              .fontWeight(600)
              .fontColor(hasRunning ? this.colors.emerald : this.colors.inkSecondary)
              .maxLines(1)
          }
          .padding({ left: 7.5, right: 7.5, top: 2.5, bottom: 2.5 })
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(hasRunning ? this.colors.emeraldSoft : this.colors.muted)
          .alignItems(VerticalAlign.Center)
        }
        .width('100%')
        .alignItems(VerticalAlign.Center)
      }
    }
    .width('100%')
    .padding(14)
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
    .onClick(() => {
      this.store.openProjectDetail(proj.id);
    })
  }

  private resolveProjectRelTime(proj: ProjectItem, latestConv: ConversationItem | undefined): string {
    const iso =
      latestConv !== undefined && latestConv.updateTime.trim().length > 0
        ? latestConv.updateTime
        : proj.lastUpdateTime;
    return formatRelativeTime(iso);
  }

  private resolveProjectPreview(proj: ProjectItem, latestConv: ConversationItem): string {
    if (latestConv.title.trim().length > 0) {
      return latestConv.title.trim();
    }
    if (latestConv.summary.trim().length > 0) {
      return latestConv.summary.trim();
    }
    return formatShortWorkspacePath(proj.workspacePaths);
  }

  build() {
    Stack({ alignContent: Alignment.Top }) {
      // Main pull-to-refresh scrollable workspace feed
      Refresh({ refreshing: $$this.pullRefreshing }) {
        Scroll() {
          Column({ space: 12 }) {
            // 1. Minimalist Canvas Line-Art + Emerald Eyes Companion Welcome Banner (collapsible)
            Row({ space: 8 }) {
              Row({ space: 12 }) {
                Stack({ alignContent: Alignment.Center }) {
                  WorkBuddyMascotCanvas({
                    strokeColor: this.colors.inkPrimary,
                    eyeColor: this.uiState.wsConnected ? this.colors.emerald : this.colors.inkTertiary,
                    awake: this.uiState.wsConnected,
                    happy: this.getRunningConversations().length > 0,
                    canvasSize: this.heroCollapsed ? 22 : 30,
                  })
                }
                .width(this.heroCollapsed ? 32 : 44)
                .height(this.heroCollapsed ? 32 : 44)
                .borderRadius(this.heroCollapsed ? 10 : 14)
                .backgroundColor(this.colors.muted)
                .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })

                Column({ space: 3 }) {
                  Text(this.getCompanionBannerTitle(this.getRunningConversations().length))
                    .fontSize(this.heroCollapsed ? 13.5 : 14.5)
                    .fontWeight(600)
                    .fontColor(this.colors.inkPrimary)
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })

                  if (!this.heroCollapsed) {
                    Text(this.getCompanionBannerSubtitle())
                      .fontSize(11.5)
                      .fontColor(this.colors.inkSecondary)
                      .maxLines(1)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                  }
                }
                .layoutWeight(1)
                .alignItems(HorizontalAlign.Start)
              }
              .layoutWeight(1)
              .alignItems(VerticalAlign.Center)
              .onClick(() => {
                this.store.openQueueSheet();
              })

              Stack({ alignContent: Alignment.Center }) {
                SymbolGlyph($r('sys.symbol.chevron_down'))
                  .fontSize(14)
                  .fontColor([this.colors.inkSecondary])
                  .rotate({ angle: this.heroCollapsed ? 0 : 180 })
                  .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
              }
              .width(28)
              .height(28)
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.colors.muted)
              .onClick(() => {
                this.toggleHeroCollapse();
              })
            }
            .width('100%')
            .padding({
              left: 14,
              right: 14,
              top: this.heroCollapsed ? 10 : 14,
              bottom: this.heroCollapsed ? 10 : 14,
            })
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

            // 2. Horizontal Live Desktop Running Telemetry Strip (or idle active fallback)
            if (this.getActiveBannerConversations(this.getRunningConversations()).length > 0) {
              Column({ space: 9 }) {
                Row() {
                  Row({ space: 7 }) {
                    WorkBuddyEmeraldDot({
                      colors: this.colors,
                      active: this.getRunningConversations().length > 0,
                      pulse: this.getRunningConversations().length > 0,
                      dotSize: 7,
                    })
                    Text(
                      this.getRunningConversations().length > 0
                        ? '桌面实时运行态势'
                        : '桌面当前活跃会话',
                    )
                      .fontSize(12.5)
                      .fontWeight(600)
                      .fontColor(this.colors.inkSecondary)
                  }
                  .alignItems(VerticalAlign.Center)

                  Blank()

                  Text(
                    this.getRunningConversations().length > 0
                      ? `${this.getActiveBannerConversations(this.getRunningConversations()).length} 个活跃`
                      : '待机直达',
                  )
                    .fontSize(11.5)
                    .fontColor(this.colors.inkTertiary)
                }
                .width('100%')
                .padding({ left: 2, right: 2 })

                if (this.getActiveBannerConversations(this.getRunningConversations()).length === 1) {
                  this.LiveTelemetryCard(
                    this.getActiveBannerConversations(this.getRunningConversations())[0],
                    this.buildTelemetryMap().get(
                      this.getActiveBannerConversations(this.getRunningConversations())[0].id
                        .trim()
                        .toLowerCase(),
                    ),
                    0,
                  )
                } else {
                  Scroll() {
                    Row({ space: 10 }) {
                      ForEach(
                        this.getActiveBannerConversations(this.getRunningConversations()),
                        (conv: ConversationItem) => {
                          this.LiveTelemetryCard(
                            conv,
                            this.buildTelemetryMap().get(conv.id.trim().toLowerCase()),
                            276,
                          )
                        },
                        (conv: ConversationItem) => `live_${conv.id}`,
                      )
                    }
                  }
                  .width('100%')
                  .scrollable(ScrollDirection.Horizontal)
                  .scrollBar(BarState.Off)
                }
              }
              .width('100%')
              .padding({ top: 2 })
            }

            // 3. Ceramic White Search Box
            Row({ space: 8 }) {
              SymbolGlyph($r('sys.symbol.magnifyingglass'))
                .fontSize(16)
                .fontColor([this.colors.inkSecondary])

              TextInput({
                text: this.uiState.projectSearchQuery,
                placeholder: '搜索项目、工作区路径或会话标题',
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
                  this.store.setProjectSearchQuery(val);
                })

              if (this.uiState.projectSearchQuery.length > 0) {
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
                  this.store.setProjectSearchQuery('');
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
            .shadow(
              this.colors.isDark
                ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
                : { radius: 8, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
            )
            .alignItems(VerticalAlign.Center)

            // 4. WorkBuddy Segmented Control: 全部项目 / 运行中
            WorkBuddySegmentedControl({
              colors: this.colors,
              options: this.getFilterOptions(this.getTotalRunningProjectCount(this.getRunningProjectSet())),
              selectedValue: this.filterMode,
              onSelect: (val: string) => {
                this.filterMode = val;
              },
            })

            // 5. De-rainbowed Ceramic White Project Cards or Empty State
            if (this.getFilteredProjects(this.getRunningProjectSet()).length === 0) {
              Column({ space: 10 }) {
                Stack({ alignContent: Alignment.Center }) {
                  SymbolGlyph(
                    this.filterMode === 'running' && this.uiState.projectSearchQuery.trim().length === 0
                      ? $r('sys.symbol.checkmark')
                      : $r('sys.symbol.folder'),
                  )
                    .fontSize(20)
                    .fontColor([this.colors.inkSecondary])
                }
                .width(42)
                .height(42)
                .borderRadius(13)
                .backgroundColor(this.colors.muted)

                Text(
                  this.uiState.projects.length === 0
                    ? '正在同步电脑端项目列表…'
                    : this.filterMode === 'running' && this.uiState.projectSearchQuery.trim().length === 0
                      ? '当前没有运行中的项目'
                      : '未找到匹配的项目或子聊天',
                )
                  .fontSize(13.5)
                  .fontColor(this.colors.inkSecondary)
                  .textAlign(TextAlign.Center)

                if (this.filterMode === 'running' && this.uiState.projectSearchQuery.trim().length === 0) {
                  Text('查看全部项目')
                    .fontSize(12)
                    .fontWeight(600)
                    .fontColor(this.colors.inkPrimary)
                    .backgroundColor(this.colors.muted)
                    .borderRadius(WorkBuddyRadii.PILL)
                    .padding({ left: 13, right: 13, top: 7, bottom: 7 })
                    .onClick(() => {
                      this.filterMode = 'all';
                    })
                }
              }
              .width('100%')
              .padding({ top: 38, bottom: 38, left: 20, right: 20 })
              .borderRadius(WorkBuddyRadii.CARD)
              .backgroundColor(this.colors.surface)
              .border({ width: this.colors.isDark ? 1 : 0.6, color: this.colors.cardBorder })
              .alignItems(HorizontalAlign.Center)
            } else {
              Column({ space: 10 }) {
                ForEach(
                  this.getFilteredProjects(this.getRunningProjectSet()),
                  (proj: ProjectItem) => {
                    this.ProjectCard(
                      proj,
                      this.getLatestConvByProject().get(proj.id),
                      this.getRunningProjectSet().has(proj.id),
                    )
                  },
                  (proj: ProjectItem) => proj.id,
                )
              }
              .width('100%')
            }
          }
          .width('100%')
          .padding({
            left: WorkBuddyRadii.PAGE_PADDING,
            right: WorkBuddyRadii.PAGE_PADDING,
            top: this.uiState.statusBarHeightVp + 66,
            bottom: Math.max(112, this.uiState.getNavBarClearanceVp() + 26),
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
          this.pullRefreshing = false;
        });
      })

      // Borderless Top Soft-Fade Header: Host Online Capsule + Refresh / Read-Only Queue Dual Pill
      Stack({ alignContent: Alignment.Top }) {
        WorkBuddyTopFadeBackdrop({
          colors: this.colors,
          curtainHeight: this.uiState.statusBarHeightVp + 74,
        })

        Row({ space: 10 }) {
          // Host Online Capsule (tap switches to Companion tab)
          Row({ space: 7 }) {
            WorkBuddyEmeraldDot({
              colors: this.colors,
              active: this.uiState.wsConnected,
              pulse: this.uiState.wsConnected,
              dotSize: 7.5,
            })

            Text(this.uiState.getDisplayServerHost())
              .fontSize(13.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .constraintSize({ maxWidth: 122 })

            Text(this.getStatusBadgeText())
              .fontSize(10.5)
              .fontWeight(600)
              .fontColor(this.uiState.wsConnected ? this.colors.inkSecondary : this.colors.dangerRed)
              .backgroundColor(this.uiState.wsConnected ? this.colors.muted : this.colors.dangerRedSoft)
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 7, right: 7, top: 2.5, bottom: 2.5 })
              .maxLines(1)
          }
          .height(44)
          .padding({ left: 12, right: 10 })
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
          .alignItems(VerticalAlign.Center)
          .onClick(() => {
            this.store.selectTab(MainTab.SETTINGS);
          })

          Blank()

          // Refresh + Read-Only Queue Dual Pill with optional amber pending badge
          Stack({ alignContent: Alignment.TopEnd }) {
            WorkBuddyDoublePillButton({
              colors: this.colors,
              leftSymbol: $r('sys.symbol.arrow_clockwise'),
              rightSymbol: $r('sys.symbol.paperplane'),
              onLeftClick: () => {
                this.store.refreshHome();
              },
              onRightClick: () => {
                this.store.openQueueSheet();
              },
            })

            if (this.uiState.getPendingQueueCount() > 0) {
              Column()
                .width(8.5)
                .height(8.5)
                .borderRadius(WorkBuddyRadii.PILL)
                .backgroundColor(this.colors.warnAmber)
                .border({ width: 1.5, color: this.colors.surface })
                .offset({ x: -11, y: 9 })
                .hitTestBehavior(HitTestMode.None)
            }
          }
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
