import {
  SegmentOption,
  WorkBuddyCircleButton,
  WorkBuddyEmeraldDot,
  WorkBuddySegmentedControl,
  WorkBuddyTopFadeBackdrop,
} from '../components/WorkBuddyCommon';
import {
  MonitorModule,
  PlanBadgeStyle,
  QuotaPool,
  UsageContextSegment,
  UsageDailyPoint,
  UsageHealthSummary,
  UsageModelRank,
  UsagePlanTier,
  UsageSessionStats,
  UsageWindowBucket,
  UsageWorkspaceRank,
  formatCompactTokens,
  monitorModuleLabel,
} from '../model/Models';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

class ContextSegmentPair {
  id: string = '';
  left: UsageContextSegment;
  leftColor: string;
  right: UsageContextSegment | null = null;
  rightColor: string = '';

  constructor(
    id: string,
    left: UsageContextSegment,
    leftColor: string,
    right: UsageContextSegment | null,
    rightColor: string,
  ) {
    this.id = id;
    this.left = left;
    this.leftColor = leftColor;
    this.right = right;
    this.rightColor = rightColor;
  }
}

class HeatmapWeekRow {
  id: string = '';
  days: UsageDailyPoint[] = [];

  constructor(id: string, days: UsageDailyPoint[]) {
    this.id = id;
    this.days = days;
  }
}

class QuotaPoolPairRow {
  id: string = '';
  pools: QuotaPool[] = [];

  constructor(id: string, pools: QuotaPool[]) {
    this.id = id;
    this.pools = pools;
  }
}

function formatUsdValue(cost: number): string {
  if (cost <= 0) {
    return '$0.00';
  }
  if (cost < 0.01) {
    return `$${cost.toFixed(4)}`;
  }
  return `$${cost.toFixed(2)}`;
}

function formatCountdownMs(targetMs: number | null): string {
  if (targetMs === null || targetMs <= 0) {
    return '';
  }
  const diffMs = targetMs - Date.now();
  if (diffMs <= 0) {
    return '即将重置';
  }
  const totalMin = Math.floor(diffMs / 60000);
  const days = Math.floor(totalMin / (24 * 60));
  const hours = Math.floor((totalMin % (24 * 60)) / 60);
  const mins = totalMin % 60;
  if (days > 0) {
    return `${days}d ${hours}h`;
  }
  if (hours > 0) {
    return `${hours}h ${mins}m`;
  }
  return `${mins}m`;
}

function tailDateShort(d: string): string {
  if (d.trim().length === 0) {
    return '';
  }
  return d.length > 5 ? d.slice(d.length - 5) : d;
}

function tailDayNum(d: string): string {
  if (d.trim().length === 0) {
    return '';
  }
  const parts = d.replace(/\//g, '-').split('-');
  return parts.length > 0 ? parts[parts.length - 1] : '';
}

function clampPct(v: number): number {
  return Math.max(0, Math.min(100, v));
}

function getPoolShortTitle(pool: QuotaPool): string {
  const cleaned = pool.poolName.replace('模型池', '').trim();
  return cleaned.length > 0 ? cleaned : pool.poolKey;
}

const WEEKDAY_LABELS: string[] = ['一', '二', '三', '四', '五', '六', '日'];

/**
 * Pure ArkUI Canvas concentric dual-ring gauge (Outer: 5h remaining %, Inner: Weekly remaining %).
 */
@Component
struct ConcentricQuotaRingCanvas {
  @Prop @Watch('onDrawPropChange') ringSize: number = 76;
  @Prop @Watch('onDrawPropChange') pct5h: number = -1;
  @Prop @Watch('onDrawPropChange') pctWeekly: number = -1;
  @Prop @Watch('onDrawPropChange') outerColor: string = '#00A885';
  @Prop @Watch('onDrawPropChange') innerColor: string = '#4468B9';
  @Prop @Watch('onDrawPropChange') trackColor: string = '#F0F0F0';

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private isReady: boolean = false;

  onDrawPropChange(): void {
    this.draw();
  }

  private draw(): void {
    if (!this.isReady) {
      return;
    }
    const w = this.ctx.width > 0 ? this.ctx.width : this.ringSize;
    const h = this.ctx.height > 0 ? this.ctx.height : this.ringSize;
    const dim = Math.min(w, h);
    if (dim <= 10) {
      return;
    }

    const cx = w / 2;
    const cy = h / 2;
    const outerStroke = 6.0;
    const ringGap = 3.2;
    const innerStroke = 5.0;
    const outerRadius = Math.max(6, dim / 2 - outerStroke / 2 - 1);
    const innerRadius = Math.max(4, outerRadius - outerStroke / 2 - ringGap - innerStroke / 2);
    const startAngle = -Math.PI / 2;
    const fullCircle = Math.PI * 2;

    this.ctx.clearRect(0, 0, w, h);
    this.ctx.save();
    this.ctx.lineCap = 'round';

    // Outer track (5h)
    this.ctx.strokeStyle = this.trackColor;
    this.ctx.lineWidth = outerStroke;
    this.ctx.beginPath();
    this.ctx.arc(cx, cy, outerRadius, startAngle, startAngle + fullCircle);
    this.ctx.stroke();

    // Outer value arc (5h)
    if (this.pct5h > 0) {
      const frac5 = clampPct(this.pct5h) / 100;
      this.ctx.strokeStyle = this.outerColor;
      this.ctx.lineWidth = outerStroke;
      this.ctx.beginPath();
      this.ctx.arc(cx, cy, outerRadius, startAngle, startAngle + fullCircle * frac5);
      this.ctx.stroke();
    }

    // Inner track (Weekly)
    this.ctx.strokeStyle = this.trackColor;
    this.ctx.lineWidth = innerStroke;
    this.ctx.beginPath();
    this.ctx.arc(cx, cy, innerRadius, startAngle, startAngle + fullCircle);
    this.ctx.stroke();

    // Inner value arc (Weekly)
    if (this.pctWeekly > 0) {
      const fracWk = clampPct(this.pctWeekly) / 100;
      this.ctx.strokeStyle = this.innerColor;
      this.ctx.lineWidth = innerStroke;
      this.ctx.beginPath();
      this.ctx.arc(cx, cy, innerRadius, startAngle, startAngle + fullCircle * fracWk);
      this.ctx.stroke();
    }

    this.ctx.restore();
  }

  build() {
    Canvas(this.ctx)
      .width(this.ringSize)
      .height(this.ringSize)
      .onReady(() => {
        this.isReady = true;
        this.draw();
      })
  }
}

/**
 * Pure ArkUI Canvas single ring gauge for compact active context or tightest-pool fallback.
 */
@Component
struct SingleRingGaugeCanvas {
  @Prop @Watch('onDrawPropChange') ringSize: number = 62;
  @Prop @Watch('onDrawPropChange') strokeWidth: number = 6;
  @Prop @Watch('onDrawPropChange') fraction: number = 0;
  @Prop @Watch('onDrawPropChange') activeColor: string = '#00A885';
  @Prop @Watch('onDrawPropChange') trackColor: string = '#F0F0F0';

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private isReady: boolean = false;

  onDrawPropChange(): void {
    this.draw();
  }

  private draw(): void {
    if (!this.isReady) {
      return;
    }
    const w = this.ctx.width > 0 ? this.ctx.width : this.ringSize;
    const h = this.ctx.height > 0 ? this.ctx.height : this.ringSize;
    const dim = Math.min(w, h);
    if (dim <= 10) {
      return;
    }

    const cx = w / 2;
    const cy = h / 2;
    const radius = Math.max(4, dim / 2 - this.strokeWidth / 2 - 1);
    const startAngle = -Math.PI / 2;
    const fullCircle = Math.PI * 2;
    const clamped = Math.max(0, Math.min(1, this.fraction));

    this.ctx.clearRect(0, 0, w, h);
    this.ctx.save();
    this.ctx.lineCap = 'round';
    this.ctx.lineWidth = this.strokeWidth;

    this.ctx.strokeStyle = this.trackColor;
    this.ctx.beginPath();
    this.ctx.arc(cx, cy, radius, startAngle, startAngle + fullCircle);
    this.ctx.stroke();

    if (clamped > 0) {
      this.ctx.strokeStyle = this.activeColor;
      this.ctx.beginPath();
      this.ctx.arc(cx, cy, radius, startAngle, startAngle + fullCircle * clamped);
      this.ctx.stroke();
    }

    this.ctx.restore();
  }

  build() {
    Canvas(this.ctx)
      .width(this.ringSize)
      .height(this.ringSize)
      .onReady(() => {
        this.isReady = true;
        this.draw();
      })
  }
}

/**
 * 4-point star emblem drawn with Canvas for read-only PlanTier Crest Badge.
 */
@Component
struct PlanTierStarCanvas {
  @Prop @Watch('onDrawPropChange') starColor: string = '#7C3AED';
  @Prop @Watch('onDrawPropChange') starSize: number = 12;

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private isReady: boolean = false;

  onDrawPropChange(): void {
    this.draw();
  }

  private draw(): void {
    if (!this.isReady) {
      return;
    }
    const w = this.ctx.width > 0 ? this.ctx.width : this.starSize;
    const h = this.ctx.height > 0 ? this.ctx.height : this.starSize;
    const cx = w / 2;
    const cy = h / 2;
    const r = Math.min(w, h) / 2;
    const inner = r * 0.30;

    this.ctx.clearRect(0, 0, w, h);
    this.ctx.save();
    this.ctx.fillStyle = this.starColor;
    this.ctx.beginPath();
    this.ctx.moveTo(cx, cy - r);
    this.ctx.quadraticCurveTo(cx + inner * 0.35, cy - inner * 0.35, cx + r, cy);
    this.ctx.quadraticCurveTo(cx + inner * 0.35, cy + inner * 0.35, cx, cy + r);
    this.ctx.quadraticCurveTo(cx - inner * 0.35, cy + inner * 0.35, cx - r, cy);
    this.ctx.quadraticCurveTo(cx - inner * 0.35, cy - inner * 0.35, cx, cy - r);
    this.ctx.closePath();
    this.ctx.fill();
    this.ctx.restore();
  }

  build() {
    Canvas(this.ctx)
      .width(this.starSize)
      .height(this.starSize)
      .onReady(() => {
        this.isReady = true;
        this.draw();
      })
  }
}

/**
 * WorkBuddy Emerald sliding switch for Monitor module customization sheet.
 */
@Component
struct WorkBuddyEmeraldSwitch {
  @ObjectLink colors: WorkBuddyColors;
  @Prop checked: boolean = true;
  @Prop isEnabled: boolean = true;
  onToggle: () => void = () => {};

  build() {
    Stack({ alignContent: Alignment.Start }) {
      Column()
        .width(21)
        .height(21)
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor('#FFFFFF')
        .shadow({
          radius: 4,
          color: 'rgba(0, 0, 0, 0.18)',
          offsetX: 0,
          offsetY: 1,
        })
        .translate({ x: this.checked ? 18 : 0, y: 0 })
        .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
    }
    .width(44)
    .height(26)
    .padding(2.5)
    .borderRadius(WorkBuddyRadii.PILL)
    .backgroundColor(this.checked ? this.colors.emerald : this.colors.mutedStrong)
    .opacity(this.isEnabled ? 1 : 0.52)
    .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
    .onClick(() => {
      if (this.isEnabled) {
        this.onToggle();
      }
    })
  }
}

/**
 * Plan B Dual-Perspective Usage Monitor View (Tab 1: 配额与实时 | 历史与排行).
 * Stable Phase 2 props signature: { uiState, colors, store }.
 */
@Component
export struct UsageMonitorView {
  @ObjectLink uiState: AppUiState;
  @ObjectLink colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();

  @State private activePane: string = 'quota';
  @State private showCustomizerSheet: boolean = false;
  @State private selectedPoolKey: string = '';
  @State private selectedSessionId: string = '';
  @State private contextExpanded: boolean = true;
  @State private chartMode: string = 'trend';
  @State private selectedDate: string = '';
  @State private rankMode: string = 'models';
  @State private pullRefreshing: boolean = false;

  private getPaneOptions(): SegmentOption[] {
    return [
      new SegmentOption('quota', '配额与实时'),
      new SegmentOption('history', '历史与排行'),
    ];
  }

  private getRangeOptions(): SegmentOption[] {
    return [
      new SegmentOption('today', '今天'),
      new SegmentOption('7d', '7天'),
      new SegmentOption('30d', '30天'),
      new SegmentOption('all', '全部'),
    ];
  }

  private getChartModeOptions(): SegmentOption[] {
    return [
      new SegmentOption('trend', '14天柱状'),
      new SegmentOption('heatmap', '42天热力'),
    ];
  }

  private getRankModeOptions(): SegmentOption[] {
    return [
      new SegmentOption('models', '按模型'),
      new SegmentOption('projects', '按项目'),
    ];
  }

  private getSourceHint(): string {
    const ov = this.uiState.usageOverview;
    if (ov === null && this.uiState.isLoadingUsage) {
      return '正在读取电脑端用量账本…';
    }
    if (ov !== null && ov.source === 'native') {
      return '数据源 · AgyPocket 内置监控';
    }
    if (ov !== null && ov.source === 'usage-monitor') {
      return '数据源 · usage-monitor 本地账本';
    }
    if (ov !== null && ov.installed) {
      return '数据源 · 本地用量账本';
    }
    return '电脑端实时配额与遥测（只读）';
  }

  private getEffectiveHealth(): UsageHealthSummary {
    if (this.uiState.usageOverview !== null) {
      return this.uiState.usageOverview.health;
    }
    if (this.uiState.usageSnapshot !== null) {
      return this.uiState.usageSnapshot.health;
    }
    return new UsageHealthSummary();
  }

  private getPlanTier(): UsagePlanTier | null {
    if (this.uiState.usageOverview !== null && this.uiState.usageOverview.planTier !== null) {
      return this.uiState.usageOverview.planTier;
    }
    if (this.uiState.usageSnapshot !== null) {
      return this.uiState.usageSnapshot.planTier;
    }
    return null;
  }

  private getPools(): QuotaPool[] {
    if (
      this.uiState.usageOverview !== null &&
      this.uiState.usageOverview.quotas !== null &&
      this.uiState.usageOverview.quotas.pools.length > 0
    ) {
      return this.uiState.usageOverview.quotas.pools;
    }
    if (
      this.uiState.usageSnapshot !== null &&
      this.uiState.usageSnapshot.quotas !== null
    ) {
      return this.uiState.usageSnapshot.quotas.pools;
    }
    return [];
  }

  private getPoolRows(pools: QuotaPool[]): QuotaPoolPairRow[] {
    const out: QuotaPoolPairRow[] = [];
    for (let i = 0; i < pools.length; i += 2) {
      const slice: QuotaPool[] = [pools[i]];
      if (i + 1 < pools.length) {
        slice.push(pools[i + 1]);
      }
      out.push(new QuotaPoolPairRow(`pr_${i}`, slice));
    }
    return out;
  }

  private isQuotaStale(): boolean {
    if (this.uiState.usageOverview !== null && this.uiState.usageOverview.quotas !== null) {
      return this.uiState.usageOverview.quotas.isStale;
    }
    if (this.uiState.usageSnapshot !== null && this.uiState.usageSnapshot.quotas !== null) {
      return this.uiState.usageSnapshot.quotas.isStale;
    }
    return false;
  }

  private getSelectedPool(pools: QuotaPool[]): QuotaPool | null {
    if (this.selectedPoolKey.length === 0) {
      return null;
    }
    for (let i = 0; i < pools.length; i++) {
      if (pools[i].poolKey === this.selectedPoolKey) {
        return pools[i];
      }
    }
    return null;
  }

  private getActiveSessions(): UsageSessionStats[] {
    const ov = this.uiState.usageOverview;
    if (ov === null) {
      return [];
    }
    if (ov.activeSessions.length > 0) {
      return ov.activeSessions;
    }
    if (ov.session !== null) {
      return [ov.session];
    }
    return [];
  }

  private getDisplayedSession(sessions: UsageSessionStats[]): UsageSessionStats | null {
    if (this.selectedSessionId.length > 0) {
      const targetLow = this.selectedSessionId.toLowerCase();
      for (let i = 0; i < sessions.length; i++) {
        if (sessions[i].cascadeId.toLowerCase() === targetLow) {
          return sessions[i];
        }
      }
    }
    if (sessions.length > 0) {
      return sessions[0];
    }
    return this.uiState.usageOverview !== null ? this.uiState.usageOverview.session : null;
  }

  private getContextSegments(session: UsageSessionStats | null): UsageContextSegment[] {
    if (session !== null && session.contextComposition.length > 0) {
      return session.contextComposition;
    }
    if (
      this.uiState.usageOverview !== null &&
      this.uiState.usageOverview.contextComposition.length > 0
    ) {
      return this.uiState.usageOverview.contextComposition;
    }
    return [];
  }

  private getContextSegmentColors(): string[] {
    return [
      this.colors.emerald,
      this.colors.linkBlue,
      this.colors.isDark ? 'rgba(242, 243, 245, 0.80)' : 'rgba(30, 30, 30, 0.78)',
      this.colors.warnAmber,
      this.colors.subagentSlate,
    ];
  }

  private buildContextLegendPairs(comp: UsageContextSegment[]): ContextSegmentPair[] {
    const palette = this.getContextSegmentColors();
    const out: ContextSegmentPair[] = [];
    for (let i = 0; i < comp.length; i += 2) {
      const left = comp[i];
      const leftCol = palette[i % palette.length];
      const right = i + 1 < comp.length ? comp[i + 1] : null;
      const rightCol = right !== null ? palette[(i + 1) % palette.length] : '';
      out.push(new ContextSegmentPair(`pair_${i}_${left.key}`, left, leftCol, right, rightCol));
    }
    return out;
  }

  private getPlanBadgeBorderColor(style: PlanBadgeStyle): string {
    if (style === PlanBadgeStyle.PRISM) {
      return this.colors.isDark ? 'rgba(167, 139, 250, 0.42)' : 'rgba(139, 92, 246, 0.32)';
    }
    if (style === PlanBadgeStyle.AURORA) {
      return this.colors.isDark ? 'rgba(45, 212, 191, 0.42)' : 'rgba(0, 168, 133, 0.34)';
    }
    if (style === PlanBadgeStyle.GOLD) {
      return this.colors.isDark ? 'rgba(251, 191, 36, 0.42)' : 'rgba(217, 119, 6, 0.34)';
    }
    return this.colors.subtleBorder;
  }

  private getPlanBadgeAccent(style: PlanBadgeStyle): string {
    if (style === PlanBadgeStyle.PRISM) {
      return this.colors.isDark ? '#A78BFA' : '#7C3AED';
    }
    if (style === PlanBadgeStyle.AURORA) {
      return this.colors.isDark ? '#2DD4BF' : '#00A885';
    }
    if (style === PlanBadgeStyle.GOLD) {
      return this.colors.isDark ? '#FBBF24' : '#D97706';
    }
    return this.colors.isDark ? '#C084FC' : '#7C3AED';
  }

  private getPlanBadgeChipBg(style: PlanBadgeStyle): string {
    if (style === PlanBadgeStyle.AURORA) {
      return this.colors.isDark ? 'rgba(56, 189, 248, 0.16)' : 'rgba(14, 165, 233, 0.11)';
    }
    if (style === PlanBadgeStyle.GOLD) {
      return this.colors.isDark ? 'rgba(251, 191, 36, 0.16)' : 'rgba(234, 88, 12, 0.11)';
    }
    return this.colors.isDark ? 'rgba(167, 139, 250, 0.16)' : 'rgba(124, 58, 237, 0.10)';
  }

  private getOuterPoolColor(pct5h: number | null): string {
    if (pct5h === null) {
      return this.colors.inkTertiary;
    }
    if (pct5h <= 15) {
      return this.colors.dangerRed;
    }
    if (pct5h <= 35) {
      return this.colors.warnAmber;
    }
    return this.colors.emerald;
  }

  private getInnerPoolColor(pctWk: number | null): string {
    if (pctWk === null) {
      return this.colors.inkTertiary;
    }
    if (pctWk <= 15) {
      return this.colors.dangerRed;
    }
    if (pctWk <= 35) {
      return this.colors.warnAmber;
    }
    return this.colors.linkBlue;
  }

  private getPoolResetHint(pool: QuotaPool): string {
    const r5 = formatCountdownMs(pool.reset5hMs);
    if (r5.length > 0) {
      return `5h ${r5}`;
    }
    const rw = formatCountdownMs(pool.resetWeeklyMs);
    if (rw.length > 0) {
      return `周 ${rw}`;
    }
    if (pool.remaining5hPct === 100 && (pool.remainingWeeklyPct === null || pool.remainingWeeklyPct === 100)) {
      return '满额';
    }
    return '配额池';
  }

  private isPoolWarn(pool: QuotaPool): boolean {
    const p5 = pool.remaining5hPct !== null && pool.remaining5hPct <= 35;
    const pw = pool.remainingWeeklyPct !== null && pool.remainingWeeklyPct <= 35;
    return p5 || pw;
  }

  private getSelectedBucket(): UsageWindowBucket | null {
    const ov = this.uiState.usageOverview;
    if (ov === null) {
      return null;
    }
    const direct = ov.getWindowBucket(this.uiState.usageRange);
    if (direct !== null) {
      return direct;
    }
    return ov.getWindowBucket('7d');
  }

  private getRangeTitlePrefix(): string {
    if (this.uiState.usageRange === 'today') {
      return '今日';
    }
    if (this.uiState.usageRange === '7d') {
      return '近 7 天';
    }
    if (this.uiState.usageRange === '30d') {
      return '近 30 天';
    }
    return '累计';
  }

  private getSelectedDailyPoint(daily14: UsageDailyPoint[], heatmapDays: UsageDailyPoint[]): UsageDailyPoint | null {
    const activeList = this.chartMode === 'heatmap' && heatmapDays.length > 0 ? heatmapDays : daily14;
    if (activeList.length === 0) {
      return null;
    }
    if (this.selectedDate.length > 0) {
      for (let i = 0; i < activeList.length; i++) {
        if (activeList[i].date === this.selectedDate) {
          return activeList[i];
        }
      }
    }
    for (let i = activeList.length - 1; i >= 0; i--) {
      if (activeList[i].totalTokens > 0) {
        return activeList[i];
      }
    }
    return activeList[activeList.length - 1];
  }

  private getMaxDailyTokens(list: UsageDailyPoint[]): number {
    let maxVal = 1;
    for (let i = 0; i < list.length; i++) {
      if (list[i].totalTokens > maxVal) {
        maxVal = list[i].totalTokens;
      }
    }
    return maxVal;
  }

  private getHeatmapWeeks(days: UsageDailyPoint[]): HeatmapWeekRow[] {
    const out: HeatmapWeekRow[] = [];
    for (let i = 0; i < days.length; i += 7) {
      const end = Math.min(days.length, i + 7);
      out.push(new HeatmapWeekRow(`wk_${i}`, days.slice(i, end)));
    }
    return out;
  }

  private getHeatmapCellColor(level: number): string {
    if (level >= 4) {
      return this.colors.emerald;
    }
    if (level === 3) {
      return this.colors.isDark ? 'rgba(16, 200, 158, 0.72)' : 'rgba(0, 168, 133, 0.72)';
    }
    if (level === 2) {
      return this.colors.isDark ? 'rgba(16, 200, 158, 0.44)' : 'rgba(0, 168, 133, 0.44)';
    }
    if (level === 1) {
      return this.colors.isDark ? 'rgba(16, 200, 158, 0.22)' : 'rgba(0, 168, 133, 0.20)';
    }
    return this.colors.muted;
  }

  private getTopModels(models: UsageModelRank[]): UsageModelRank[] {
    return models.length > 6 ? models.slice(0, 6) : models;
  }

  private getTopWorkspaces(workspaces: UsageWorkspaceRank[]): UsageWorkspaceRank[] {
    return workspaces.length > 6 ? workspaces.slice(0, 6) : workspaces;
  }

  private getMaxModelTokens(list: UsageModelRank[]): number {
    let maxVal = 1;
    for (let i = 0; i < list.length; i++) {
      if (list[i].totalTokens > maxVal) {
        maxVal = list[i].totalTokens;
      }
    }
    return maxVal;
  }

  private getMaxWorkspaceTokens(list: UsageWorkspaceRank[]): number {
    let maxVal = 1;
    for (let i = 0; i < list.length; i++) {
      if (list[i].totalTokens > maxVal) {
        maxVal = list[i].totalTokens;
      }
    }
    return maxVal;
  }

  private getAllMonitorModules(): MonitorModule[] {
    return [
      MonitorModule.QUOTA,
      MonitorModule.CONTEXT,
      MonitorModule.KPI,
      MonitorModule.CHART,
      MonitorModule.RANK,
    ];
  }

  private getMonitorModuleSubtitle(m: MonitorModule): string {
    if (m === MonitorModule.QUOTA) {
      return '「配额与实时」3 池同心双环与只读套餐徽章';
    }
    if (m === MonitorModule.CONTEXT) {
      return '「配额与实时」当前上下文环与 4 色构成条';
    }
    if (m === MonitorModule.KPI) {
      return '「历史与排行」4 时域 2×2 指标汇总';
    }
    if (m === MonitorModule.CHART) {
      return '「历史与排行」14 天柱状图与 42 天热力图';
    }
    return '「历史与排行」模型与项目 Top 6 排行';
  }

  @Builder
  private LegendDotChip(dotColor: string, label: string) {
    Row({ space: 4 }) {
      Column()
        .width(7.5)
        .height(7.5)
        .borderRadius(2.5)
        .backgroundColor(dotColor)
      Text(label)
        .fontSize(10.5)
        .fontWeight(FontWeight.Medium)
        .fontColor(this.colors.inkTertiary)
        .maxLines(1)
    }
    .margin({ right: 12, bottom: 4 })
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private PlanTierCrestBadge(planTier: UsagePlanTier) {
    Row({ space: 5 }) {
      if (
        planTier.tierKey === 'ultra' ||
        planTier.tierKey === 'pro' ||
        planTier.tierKey === 'team'
      ) {
        PlanTierStarCanvas({
          starColor: this.getPlanBadgeAccent(this.uiState.preferences.planBadgeStyle),
          starSize: 12,
        })
      }

      Text(planTier.tierName.trim().length > 0 ? planTier.tierName.trim() : planTier.displayLabel)
        .fontSize(this.uiState.preferences.planBadgeStyle === PlanBadgeStyle.CUTOUT ? 12.5 : 12)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.getPlanBadgeAccent(this.uiState.preferences.planBadgeStyle))
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .constraintSize({ maxWidth: 130 })

      if (
        planTier.tierMultiplier.trim().length > 0 &&
        planTier.tierName.toLowerCase().indexOf(planTier.tierMultiplier.toLowerCase()) < 0
      ) {
        Text('·')
          .fontSize(12)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.getPlanBadgeAccent(this.uiState.preferences.planBadgeStyle))
          .opacity(0.65)

        Text(planTier.tierMultiplier.trim())
          .fontFamily('monospace')
          .fontSize(10.5)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.getPlanBadgeAccent(this.uiState.preferences.planBadgeStyle))
          .backgroundColor(this.getPlanBadgeChipBg(this.uiState.preferences.planBadgeStyle))
          .borderRadius(WorkBuddyRadii.PILL)
          .padding({ left: 6, right: 6, top: 1.5, bottom: 1.5 })
          .maxLines(1)
      }

      Text('桌面账号只读')
        .fontSize(9.5)
        .fontWeight(600)
        .fontColor(this.colors.inkSecondary)
        .backgroundColor(this.colors.muted)
        .borderRadius(WorkBuddyRadii.PILL)
        .padding({ left: 5.5, right: 5.5, top: 1.5, bottom: 1.5 })
        .maxLines(1)
    }
    .padding({
      left: 11,
      right: 11,
      top: this.uiState.preferences.planBadgeStyle === PlanBadgeStyle.CUTOUT ? 3.5 : 4.5,
      bottom: this.uiState.preferences.planBadgeStyle === PlanBadgeStyle.CUTOUT ? 3.5 : 4.5,
    })
    .borderRadius(WorkBuddyRadii.PILL)
    .backgroundColor(
      this.uiState.preferences.planBadgeStyle === PlanBadgeStyle.CUTOUT
        ? this.colors.canvas
        : this.colors.surface,
    )
    .border(
      this.uiState.preferences.planBadgeStyle === PlanBadgeStyle.CUTOUT
        ? { width: 0, color: Color.Transparent }
        : {
          width: 1.2,
          color: this.getPlanBadgeBorderColor(this.uiState.preferences.planBadgeStyle),
        },
    )
    .shadow(
      this.uiState.preferences.planBadgeStyle === PlanBadgeStyle.CUTOUT
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 10, color: this.colors.shadowControl, offsetX: 0, offsetY: 3 },
    )
    .alignItems(VerticalAlign.Center)
  }

  @Builder
  private ConcentricPoolTile(pool: QuotaPool) {
    Column({ space: 5 }) {
      Stack({ alignContent: Alignment.Center }) {
        ConcentricQuotaRingCanvas({
          ringSize: 74,
          pct5h: pool.remaining5hPct !== null ? pool.remaining5hPct : -1,
          pctWeekly: pool.remainingWeeklyPct !== null ? pool.remainingWeeklyPct : -1,
          outerColor: this.getOuterPoolColor(pool.remaining5hPct),
          innerColor: this.getInnerPoolColor(pool.remainingWeeklyPct),
          trackColor: this.colors.muted,
        })

        Column({ space: 0.5 }) {
          Text(pool.remaining5hPct !== null ? `${Math.round(pool.remaining5hPct)}%` : '--')
            .fontSize(13)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.colors.inkPrimary)
            .maxLines(1)
          Text(pool.remainingWeeklyPct !== null ? `周${Math.round(pool.remainingWeeklyPct)}%` : '--')
            .fontSize(9)
            .fontWeight(600)
            .fontColor(this.getInnerPoolColor(pool.remainingWeeklyPct))
            .maxLines(1)
        }
        .alignItems(HorizontalAlign.Center)
      }
      .width(74)
      .height(74)

      Column({ space: 1.5 }) {
        Text(getPoolShortTitle(pool))
          .fontSize(12)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(this.getPoolResetHint(pool))
          .fontSize(10.5)
          .fontWeight(this.isPoolWarn(pool) ? 600 : FontWeight.Regular)
          .fontColor(this.isPoolWarn(pool) ? this.colors.warnAmber : this.colors.inkSecondary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
      }
      .alignItems(HorizontalAlign.Center)
    }
    .layoutWeight(1)
    .padding({ top: 6, bottom: 6, left: 4, right: 4 })
    .borderRadius(16)
    .backgroundColor(
      this.selectedPoolKey === pool.poolKey ? this.colors.muted : Color.Transparent,
    )
    .alignItems(HorizontalAlign.Center)
    .onClick(() => {
      try {
        this.getUIContext().animateTo(
          { duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn },
          () => {
            this.selectedPoolKey = this.selectedPoolKey === pool.poolKey ? '' : pool.poolKey;
          },
        );
      } catch (_err) {
        this.selectedPoolKey = this.selectedPoolKey === pool.poolKey ? '' : pool.poolKey;
      }
    })
  }

  @Builder
  private PoolMetricInset(label: string, val: string, sub: string) {
    Column({ space: 1.5 }) {
      Text(label)
        .fontSize(10)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(val)
        .fontSize(13.5)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.colors.inkPrimary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(sub)
        .fontSize(9.5)
        .fontColor(this.colors.inkTertiary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .layoutWeight(1)
    .padding({ left: 8, right: 8, top: 7, bottom: 7 })
    .borderRadius(10)
    .backgroundColor(this.colors.surface)
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  private PoolDetailDrawer(pool: QuotaPool) {
    Column({ space: 8 }) {
      Row({ space: 8 }) {
        Text(`${pool.poolName} 明细`)
          .fontSize(12.5)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

        Text(
          formatCountdownMs(pool.reset5hMs).length > 0
            ? `5h 重置 ${formatCountdownMs(pool.reset5hMs)}`
            : formatCountdownMs(pool.resetWeeklyMs).length > 0
              ? `周重置 ${formatCountdownMs(pool.resetWeeklyMs)}`
              : '点击圆环收起',
        )
          .fontSize(11)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      Row({ space: 7 }) {
        this.PoolMetricInset(
          '5h 剩余',
          pool.remaining5hPct !== null ? `${Math.round(pool.remaining5hPct)}%` : '--',
          pool.cycle5hTokens > 0
            ? formatCompactTokens(pool.cycle5hTokens)
            : (formatCountdownMs(pool.reset5hMs).length > 0 ? formatCountdownMs(pool.reset5hMs) : '5h 周期'),
        )
        this.PoolMetricInset(
          '本周剩余',
          pool.remainingWeeklyPct !== null ? `${Math.round(pool.remainingWeeklyPct)}%` : '--',
          formatCountdownMs(pool.resetWeeklyMs).length > 0
            ? `重置 ${formatCountdownMs(pool.resetWeeklyMs)}`
            : (pool.cycleWeeklyTokens > 0 ? formatCompactTokens(pool.cycleWeeklyTokens) : '周周期'),
        )
        this.PoolMetricInset(
          pool.cycleWeeklyCostUsd > 0 ? '本周估算' : '5h 估算',
          pool.cycleWeeklyCostUsd > 0
            ? formatUsdValue(pool.cycleWeeklyCostUsd)
            : formatUsdValue(pool.cycle5hCostUsd),
          pool.cycle5hCostUsd > 0 && pool.cycleWeeklyCostUsd > 0
            ? `5h ${formatUsdValue(pool.cycle5hCostUsd)}`
            : '周期估算',
        )
      }
      .width('100%')
    }
    .width('100%')
    .padding(11)
    .borderRadius(14)
    .backgroundColor(this.colors.muted)
  }

  @Builder
  private HeroQuotaPoolsCard(
    health: UsageHealthSummary,
    planTier: UsagePlanTier | null,
    pools: QuotaPool[],
  ) {
    Stack({ alignContent: Alignment.Top }) {
      Column({ space: 11 }) {
        Text(
          planTier !== null && planTier.displayLabel.trim().length > 0
            ? 'Antigravity 桌面账号只读同步 · 点环查看周期明细'
            : '点按配额池圆环查看 5h / 周剩余与周期费用',
        )
          .fontSize(11)
          .fontColor(this.colors.inkTertiary)
          .textAlign(TextAlign.Center)
          .width('100%')

        if (pools.length > 0) {
          if (pools.length <= 3) {
            Row({ space: 4 }) {
              ForEach(
                pools,
                (pool: QuotaPool) => {
                  this.ConcentricPoolTile(pool)
                },
                (pool: QuotaPool) => pool.poolKey,
              )
            }
            .width('100%')
            .alignItems(VerticalAlign.Top)
          } else {
            Column({ space: 10 }) {
              ForEach(
                this.getPoolRows(pools),
                (row: QuotaPoolPairRow) => {
                  Row({ space: 6 }) {
                    ForEach(
                      row.pools,
                      (pool: QuotaPool) => {
                        this.ConcentricPoolTile(pool)
                      },
                      (pool: QuotaPool) => pool.poolKey,
                    )
                    if (row.pools.length === 1) {
                      Blank().layoutWeight(1)
                    }
                  }
                  .width('100%')
                  .alignItems(VerticalAlign.Top)
                },
                (row: QuotaPoolPairRow) => row.id,
              )
            }
            .width('100%')
          }

          if (this.getSelectedPool(pools) !== null) {
            this.PoolDetailDrawer(this.getSelectedPool(pools)!)
          }

          Flex({ wrap: FlexWrap.Wrap, justifyContent: FlexAlign.Center }) {
            this.LegendDotChip(this.colors.emerald, '外环 5h 剩余')
            this.LegendDotChip(this.colors.linkBlue, '内环 周剩余')
            this.LegendDotChip(this.colors.warnAmber, '<35% 警戒')
            if (this.isQuotaStale()) {
              Text('· 缓存快照')
                .fontSize(10.5)
                .fontWeight(600)
                .fontColor(this.colors.warnAmber)
                .margin({ bottom: 4 })
            }
          }
          .width('100%')
        } else {
          // Single tightest-pool ring fallback
          Column({ space: 5 }) {
            Stack({ alignContent: Alignment.Center }) {
              SingleRingGaugeCanvas({
                ringSize: 80,
                strokeWidth: 7,
                fraction: health.tightestPoolPct !== null ? clampPct(health.tightestPoolPct) / 100 : 0,
                activeColor: this.getOuterPoolColor(health.tightestPoolPct),
                trackColor: this.colors.muted,
              })
              Text(health.tightestPoolPct !== null ? `${Math.round(health.tightestPoolPct)}%` : '--')
                .fontSize(15.5)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.colors.inkPrimary)
            }
            .width(80)
            .height(80)

            Text(`${health.tightestPoolName.slice(0, 12)}余量`)
              .fontSize(12)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
            Text('配额池')
              .fontSize(10.5)
              .fontColor(this.colors.inkSecondary)
          }
          .width('100%')
          .alignItems(HorizontalAlign.Center)
          .padding({ top: 4, bottom: 4 })
        }
      }
      .width('100%')
      .padding({
        left: 14,
        right: 14,
        top: planTier !== null && planTier.displayLabel.trim().length > 0 ? 24 : 16,
        bottom: 15,
      })
      .margin({
        top: planTier !== null && planTier.displayLabel.trim().length > 0 ? 13 : 0,
      })
      .borderRadius(WorkBuddyRadii.CARD)
      .backgroundColor(this.colors.surface)
      .border({
        width: 1,
        color: planTier !== null && planTier.displayLabel.trim().length > 0
          ? this.getPlanBadgeBorderColor(this.uiState.preferences.planBadgeStyle)
          : this.colors.cardBorder,
      })
      .shadow(
        this.colors.isDark
          ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
          : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
      )

      if (planTier !== null && planTier.displayLabel.trim().length > 0) {
        this.PlanTierCrestBadge(planTier)
      }
    }
    .width('100%')
  }

  @Builder
  private ContextLegendTile(seg: UsageContextSegment, dotColor: string) {
    Column({ space: 3.5 }) {
      // Line 1: Color dot + Chinese label
      Row({ space: 6 }) {
        Column()
          .width(7)
          .height(7)
          .borderRadius(2.5)
          .backgroundColor(dotColor)
        Text(seg.label)
          .fontSize(11)
          .fontColor(this.colors.inkSecondary)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      // Line 2: Share % + Compact Token count (360vp safe, never clips)
      Text(`${Math.round(seg.pct)}% · ${formatCompactTokens(seg.tokens)}`)
        .fontSize(12)
        .fontWeight(600)
        .fontColor(this.colors.inkPrimary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .width('100%')
    }
    .layoutWeight(1)
    .padding({ left: 10, right: 10, top: 8, bottom: 8 })
    .borderRadius(11)
    .backgroundColor(this.colors.canvas)
    .border({ width: 0.8, color: this.colors.subtleBorder })
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  private LiveMetricPill(text: string, bg: string, fg: string) {
    Text(text)
      .fontFamily('monospace')
      .fontSize(11)
      .fontWeight(600)
      .fontColor(fg)
      .backgroundColor(bg)
      .borderRadius(WorkBuddyRadii.PILL)
      .padding({ left: 8.5, right: 8.5, top: 3, bottom: 3 })
      .margin({ right: 6, bottom: 5 })
      .maxLines(1)
  }

  private getSessionSubLine(session: UsageSessionStats | null): string {
    const parts: string[] = [];
    if (
      session !== null &&
      session.contextTokens !== null &&
      session.limitTokens !== null &&
      session.limitTokens > 0
    ) {
      parts.push(`${formatCompactTokens(session.contextTokens)} / ${formatCompactTokens(session.limitTokens)}`);
    } else if (session !== null && session.totalTokens > 0) {
      parts.push(`累计 ${formatCompactTokens(session.totalTokens)}`);
    } else {
      parts.push('等待桌面会话遥测');
    }
    if (session !== null) {
      const proj = session.projectName.trim().length > 0 ? session.projectName.trim() : session.workspaceName.trim();
      if (proj.length > 0) {
        parts.push(proj);
      }
    }
    return parts.join(' · ');
  }

  private getSessionCtxPct(session: UsageSessionStats | null, health: UsageHealthSummary): number | null {
    if (session !== null && session.usedPct !== null) {
      return clampPct(session.usedPct);
    }
    if (health.contextUsedPct !== null) {
      return clampPct(health.contextUsedPct);
    }
    return null;
  }

  private getSessionCtxColor(ctxPct: number | null): string {
    if (ctxPct === null) {
      return this.colors.inkTertiary;
    }
    if (ctxPct >= 82) {
      return this.colors.dangerRed;
    }
    if (ctxPct >= 65) {
      return this.colors.warnAmber;
    }
    return this.colors.emerald;
  }

  private getSessionTps(session: UsageSessionStats | null, health: UsageHealthSummary): number | null {
    if (session !== null && session.latestTps !== null) {
      return session.latestTps;
    }
    if (session !== null && session.avgTps !== null) {
      return session.avgTps;
    }
    return health.latestTps;
  }

  private getSessionTtft(session: UsageSessionStats | null, health: UsageHealthSummary): number | null {
    if (session !== null && session.latestTtftSec !== null) {
      return session.latestTtftSec;
    }
    if (session !== null && session.avgTtftSec !== null) {
      return session.avgTtftSec;
    }
    return health.latestTtftSec;
  }

  @Builder
  private LiveContextCard(
    health: UsageHealthSummary,
    session: UsageSessionStats | null,
    activeSessions: UsageSessionStats[],
    comp: UsageContextSegment[],
  ) {
    Column({ space: 12 }) {
      // Optional multi-session switcher chips
      if (activeSessions.length >= 2) {
        Scroll() {
          Row({ space: 6 }) {
            ForEach(
              activeSessions,
              (s: UsageSessionStats, idx: number) => {
                Row({ space: 5 }) {
                  if (s.isRunning) {
                    WorkBuddyEmeraldDot({
                      colors: this.colors,
                      active: true,
                      pulse: false,
                      dotSize: 5.5,
                    })
                  }
                  Text(
                    s.projectName.trim().length > 0
                      ? s.projectName.trim()
                      : (s.workspaceName.trim().length > 0 ? s.workspaceName.trim() : `会话 ${idx + 1}`),
                  )
                    .fontSize(11)
                    .fontWeight(
                      session !== null && session.cascadeId.toLowerCase() === s.cascadeId.toLowerCase()
                        ? 600
                        : FontWeight.Medium,
                    )
                    .fontColor(
                      session !== null && session.cascadeId.toLowerCase() === s.cascadeId.toLowerCase()
                        ? this.colors.btnPrimaryInk
                        : this.colors.inkSecondary,
                    )
                    .maxLines(1)
                }
                .padding({ left: 10, right: 10, top: 4.5, bottom: 4.5 })
                .borderRadius(WorkBuddyRadii.PILL)
                .backgroundColor(
                  session !== null && session.cascadeId.toLowerCase() === s.cascadeId.toLowerCase()
                    ? this.colors.btnPrimaryBg
                    : this.colors.muted,
                )
                .alignItems(VerticalAlign.Center)
                .onClick(() => {
                  this.selectedSessionId = s.cascadeId;
                })
              },
              (s: UsageSessionStats) => s.cascadeId,
            )
          }
        }
        .width('100%')
        .scrollable(ScrollDirection.Horizontal)
        .scrollBar(BarState.Off)
      }

      // Compact single context ring + active session details
      Row({ space: 13 }) {
        Stack({ alignContent: Alignment.Center }) {
          SingleRingGaugeCanvas({
            ringSize: 62,
            strokeWidth: 6,
            fraction: this.getSessionCtxPct(session, health) !== null
              ? this.getSessionCtxPct(session, health)! / 100
              : 0,
            activeColor: this.getSessionCtxColor(this.getSessionCtxPct(session, health)),
            trackColor: this.colors.muted,
          })

          Column({ space: 0.5 }) {
            Text(
              this.getSessionCtxPct(session, health) !== null
                ? `${Math.round(this.getSessionCtxPct(session, health)!)}%`
                : '--',
            )
              .fontSize(13.5)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
            Text('上下文')
              .fontSize(9)
              .fontColor(this.colors.inkTertiary)
              .maxLines(1)
          }
          .alignItems(HorizontalAlign.Center)
        }
        .width(62)
        .height(62)

        Column({ space: 3 }) {
          Row({ space: 8 }) {
            Row({ space: 6 }) {
              WorkBuddyEmeraldDot({
                colors: this.colors,
                active: (session !== null && session.isRunning) || health.runningCount > 0,
                pulse: (session !== null && session.isRunning) || health.runningCount > 0,
                dotSize: 6.5,
              })
              Text('当前活跃会话')
                .fontSize(11)
                .fontWeight(600)
                .fontColor(this.colors.inkSecondary)
                .maxLines(1)
            }
            .alignItems(VerticalAlign.Center)

            if (session !== null && session.model.trim().length > 0 && session.model !== '--') {
              Text(session.model)
                .fontFamily('monospace')
                .fontSize(10.5)
                .fontColor(this.colors.inkSecondary)
                .textAlign(TextAlign.End)
                .maxLines(1)
                .textOverflow({ overflow: TextOverflow.Ellipsis })
                .layoutWeight(1)
            }
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)

          Row({ space: 4 }) {
            Text(
              session === null
                ? '暂无近期活跃会话'
                : (session.title.trim().length > 0 ? session.title.trim() : `最近会话 (${session.cascadeId.slice(0, 8)})`),
            )
              .fontSize(14)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .layoutWeight(1)

            if (session !== null && session.cascadeId.trim().length > 0) {
              SymbolGlyph($r('sys.symbol.chevron_right'))
                .fontSize(14)
                .fontColor([this.colors.inkTertiary])
            }
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)
          .onClick(() => {
            if (session !== null && session.cascadeId.trim().length > 0) {
              this.store.selectConversation(session.cascadeId, session.projectId, false);
            }
          })

          Text(this.getSessionSubLine(session))
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .width('100%')

          if (
            this.getSessionTps(session, health) !== null ||
            this.getSessionTtft(session, health) !== null ||
            (session !== null && session.cacheHitPct !== null)
          ) {
            Flex({ wrap: FlexWrap.Wrap }) {
              if (this.getSessionTps(session, health) !== null) {
                this.LiveMetricPill(
                  `${this.getSessionTps(session, health)!.toFixed(1)} tok/s`,
                  this.colors.emeraldSoft,
                  this.colors.emerald,
                )
              }
              if (this.getSessionTtft(session, health) !== null) {
                this.LiveMetricPill(
                  `TTFT ${this.getSessionTtft(session, health)!.toFixed(2)}s`,
                  this.colors.muted,
                  this.colors.inkPrimary,
                )
              }
              if (session !== null && session.cacheHitPct !== null) {
                this.LiveMetricPill(
                  `缓存 ${Math.round(session.cacheHitPct)}%`,
                  this.colors.muted,
                  this.colors.inkSecondary,
                )
              }
            }
            .width('100%')
            .padding({ top: 3 })
          }
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      // Collapsible 4-Color Context Composition Bar + 2-Column 2-Line Legend Tiles
      if (session !== null || comp.length > 0) {
        Column()
          .width('100%')
          .height(0.8)
          .backgroundColor(this.colors.hairline)

        Column({ space: 8 }) {
          Row({ space: 8 }) {
            Text('4 色上下文构成')
              .fontSize(12)
              .fontWeight(FontWeight.Medium)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)

            Blank()

            if (comp.length > 0) {
              Row({ space: 3 }) {
                Text(
                  `${comp[0].label} ${Math.round(comp[0].pct)}% · ${this.contextExpanded ? '收起明细' : '展开明细'}`,
                )
                  .fontSize(11.5)
                  .fontWeight(FontWeight.Medium)
                  .fontColor(this.colors.linkBlue)
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
                  .constraintSize({ maxWidth: 168 })

                SymbolGlyph($r('sys.symbol.chevron_down'))
                  .fontSize(13)
                  .fontColor([this.colors.linkBlue])
                  .rotate({ angle: this.contextExpanded ? 180 : 0 })
                  .animation({ duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn })
              }
              .alignItems(VerticalAlign.Center)
            } else {
              Text(
                this.getSessionCtxPct(session, health) !== null
                  ? `已占 ${this.getSessionCtxPct(session, health)!.toFixed(1)}%`
                  : '等待构成明细',
              )
                .fontSize(11.5)
                .fontColor(this.colors.inkTertiary)
            }
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)

          // 4-color segmented bar
          Stack({ alignContent: Alignment.Start }) {
            Column()
              .width('100%')
              .height(9)
              .borderRadius(WorkBuddyRadii.PILL)
              .backgroundColor(this.colors.muted)

            if (comp.length === 0) {
              Column()
                .width(
                  `${Math.max(5, Math.min(100, Math.round(this.getSessionCtxPct(session, health) !== null ? this.getSessionCtxPct(session, health)! : 100)))}%`,
                )
                .height(9)
                .borderRadius(WorkBuddyRadii.PILL)
                .backgroundColor(this.colors.emerald)
            } else {
              Row({ space: 2 }) {
                ForEach(
                  comp,
                  (seg: UsageContextSegment, idx: number) => {
                    Column()
                      .layoutWeight(Math.max(2, Math.round(seg.pct)))
                      .height(9)
                      .borderRadius(3)
                      .backgroundColor(
                        this.getContextSegmentColors()[idx % this.getContextSegmentColors().length],
                      )
                  },
                  (seg: UsageContextSegment, idx: number) => `bar_${idx}_${seg.key}`,
                )
              }
              .width(
                `${Math.max(8, Math.min(100, Math.round(this.getSessionCtxPct(session, health) !== null ? this.getSessionCtxPct(session, health)! : 100)))}%`,
              )
              .height(9)
            }
          }
          .width('100%')
          .height(9)
          .borderRadius(WorkBuddyRadii.PILL)
          .clip(true)
        }
        .width('100%')
        .onClick(() => {
          if (comp.length > 0) {
            try {
              this.getUIContext().animateTo(
                { duration: WorkBuddyMotion.NORMAL_MS, curve: Curve.FastOutSlowIn },
                () => {
                  this.contextExpanded = !this.contextExpanded;
                },
              );
            } catch (_err) {
              this.contextExpanded = !this.contextExpanded;
            }
          }
        })

        // 2-column 2-line-per-tile legend grid (prevents 360vp overflow)
        if (this.contextExpanded && comp.length > 0) {
          Column({ space: 7 }) {
            ForEach(
              this.buildContextLegendPairs(comp),
              (pair: ContextSegmentPair) => {
                Row({ space: 8 }) {
                  this.ContextLegendTile(pair.left, pair.leftColor)
                  if (pair.right !== null) {
                    this.ContextLegendTile(pair.right, pair.rightColor)
                  } else {
                    Blank().layoutWeight(1)
                  }
                }
                .width('100%')
              },
              (pair: ContextSegmentPair) => pair.id,
            )
          }
          .width('100%')
        }
      }
    }
    .width('100%')
    .padding(16)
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
  }

  @Builder
  private KpiInsetTile(label: string, val: string, sub: string, valColor: string) {
    Column({ space: 3.5 }) {
      Text(label)
        .fontSize(11.5)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(val)
        .fontSize(19.5)
        .fontWeight(FontWeight.Bold)
        .fontColor(valColor)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
      Text(sub)
        .fontSize(11)
        .fontColor(this.colors.inkSecondary)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
    }
    .layoutWeight(1)
    .padding({ left: 13, right: 13, top: 12, bottom: 12 })
    .borderRadius(15)
    .backgroundColor(this.colors.canvas)
    .border({ width: 1, color: this.colors.subtleBorder })
    .alignItems(HorizontalAlign.Start)
  }

  @Builder
  private KpiSummaryCard(bucket: UsageWindowBucket | null) {
    Column({ space: 11 }) {
      Row() {
        Text('指标汇总')
          .fontSize(15)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
        Blank()
        Text('本地估算账本')
          .fontSize(11.5)
          .fontColor(this.colors.inkSecondary)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      WorkBuddySegmentedControl({
        colors: this.colors,
        options: this.getRangeOptions(),
        selectedValue: this.uiState.usageRange,
        onSelect: (val: string) => {
          this.store.setUsageRange(val);
        },
      })

      Column({ space: 9 }) {
        Row({ space: 9 }) {
          this.KpiInsetTile(
            `${this.getRangeTitlePrefix()}总 Token`,
            bucket !== null ? formatCompactTokens(bucket.totalTokens) : '--',
            bucket !== null ? `${bucket.calls} 次调用 · ${bucket.sessions} 会话` : '等待同步',
            this.colors.inkPrimary,
          )
          this.KpiInsetTile(
            `${this.getRangeTitlePrefix()}估算费用`,
            bucket !== null ? formatUsdValue(bucket.costUsd) : '--',
            bucket !== null ? `输入 ${formatCompactTokens(bucket.inputTokens)}` : '等待同步',
            this.colors.inkPrimary,
          )
        }
        .width('100%')

        Row({ space: 9 }) {
          this.KpiInsetTile(
            '缓存命中率',
            bucket !== null && bucket.cacheHitPct !== null
              ? `${bucket.cacheHitPct.toFixed(1)}%`
              : '--',
            bucket !== null ? `读取 ${formatCompactTokens(bucket.cacheReadTokens)}` : '等待同步',
            this.colors.emerald,
          )
          this.KpiInsetTile(
            '缓存节省金额',
            bucket !== null ? formatUsdValue(bucket.savedCostUsd) : '--',
            '相对无缓存费用',
            this.colors.emerald,
          )
        }
        .width('100%')
      }
      .width('100%')
    }
    .width('100%')
    .padding(16)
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
  }

  @Builder
  private TrendAndHeatmapCard(
    daily14: UsageDailyPoint[],
    heatmapDays: UsageDailyPoint[],
    selectedPt: UsageDailyPoint | null,
  ) {
    Column({ space: 12 }) {
      Row({ space: 10 }) {
        Text('消耗走势')
          .fontSize(15)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .layoutWeight(1)

        Column() {
          WorkBuddySegmentedControl({
            colors: this.colors,
            options: this.getChartModeOptions(),
            selectedValue: this.chartMode,
            compact: true,
            onSelect: (val: string) => {
              this.chartMode = val;
            },
          })
        }
        .width(152)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      if (selectedPt !== null) {
        Row({ space: 8 }) {
          Text() {
            Span(selectedPt.date)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
            Span(` · ${selectedPt.calls} 次调用`)
              .fontColor(this.colors.inkSecondary)
          }
          .fontSize(11.5)
          .maxLines(1)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .layoutWeight(1)

          Text(`${formatCompactTokens(selectedPt.totalTokens)} · ${formatUsdValue(selectedPt.costUsd)}`)
            .fontFamily('monospace')
            .fontSize(11.5)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .maxLines(1)
        }
        .width('100%')
        .padding({ left: 12, right: 12, top: 8, bottom: 8 })
        .borderRadius(12)
        .backgroundColor(this.colors.muted)
        .alignItems(VerticalAlign.Center)
      }

      if (this.chartMode === 'trend') {
        // 14-Day Bar Chart (tappable per day)
        Row({ space: 3 }) {
          ForEach(
            daily14,
            (pt: UsageDailyPoint, idx: number) => {
              Column({ space: 6 }) {
                Column() {
                  Column()
                    .width('84%')
                    .height(
                      Math.max(
                        7,
                        Math.round(
                          (pt.totalTokens / this.getMaxDailyTokens(daily14)) * 90,
                        ),
                      ),
                    )
                    .borderRadius({
                      topLeft: 5,
                      topRight: 5,
                      bottomLeft: 2,
                      bottomRight: 2,
                    })
                    .backgroundColor(
                      selectedPt !== null && pt.date === selectedPt.date
                        ? (idx === daily14.length - 1 ? this.colors.emerald : this.colors.inkPrimary)
                        : (idx === daily14.length - 1 && pt.totalTokens > 0
                          ? (this.colors.isDark ? 'rgba(16, 200, 158, 0.72)' : 'rgba(0, 168, 133, 0.72)')
                          : (pt.totalTokens > 0 ? this.colors.mutedStrong : this.colors.muted)),
                    )
                }
                .width('100%')
                .height(92)
                .justifyContent(FlexAlign.End)
                .alignItems(HorizontalAlign.Center)

                Text(idx === daily14.length - 1 ? '今' : tailDayNum(pt.date))
                  .fontSize(9.5)
                  .fontWeight(selectedPt !== null && pt.date === selectedPt.date ? 600 : FontWeight.Regular)
                  .fontColor(
                    selectedPt !== null && pt.date === selectedPt.date
                      ? this.colors.inkPrimary
                      : this.colors.inkTertiary,
                  )
                  .maxLines(1)
              }
              .layoutWeight(1)
              .alignItems(HorizontalAlign.Center)
              .onClick(() => {
                this.selectedDate = pt.date;
              })
            },
            (pt: UsageDailyPoint) => `d14_${pt.date}`,
          )
        }
        .width('100%')
        .height(114)
        .alignItems(VerticalAlign.Bottom)

        Row() {
          Text(daily14.length > 0 ? tailDateShort(daily14[0].date) : '')
            .fontSize(10.5)
            .fontColor(this.colors.inkTertiary)
          Blank()
          Text('点击柱条查看单日明细')
            .fontSize(10.5)
            .fontColor(this.colors.inkTertiary)
          Blank()
          Text(daily14.length > 0 ? tailDateShort(daily14[daily14.length - 1].date) : '')
            .fontSize(10.5)
            .fontColor(this.colors.inkTertiary)
        }
        .width('100%')
      } else {
        // 42-Day Emerald Heatmap (6 rows x 7 cols)
        Column({ space: 5 }) {
          Row({ space: 5 }) {
            ForEach(
              WEEKDAY_LABELS,
              (w: string) => {
                Text(w)
                  .fontSize(10)
                  .fontColor(this.colors.inkTertiary)
                  .textAlign(TextAlign.Center)
                  .layoutWeight(1)
              },
              (w: string) => `wd_${w}`,
            )
          }
          .width('100%')

          ForEach(
            this.getHeatmapWeeks(heatmapDays),
            (wk: HeatmapWeekRow) => {
              Row({ space: 5 }) {
                ForEach(
                  wk.days,
                  (day: UsageDailyPoint) => {
                    Column()
                      .layoutWeight(1)
                      .aspectRatio(1.32)
                      .borderRadius(6)
                      .backgroundColor(this.getHeatmapCellColor(day.level))
                      .border(
                        selectedPt !== null && day.date === selectedPt.date
                          ? { width: 1.5, color: this.colors.inkPrimary }
                          : { width: 0, color: Color.Transparent },
                      )
                      .onClick(() => {
                        this.selectedDate = day.date;
                      })
                  },
                  (day: UsageDailyPoint) => `hm_${day.date}`,
                )
                if (wk.days.length < 7) {
                  ForEach(
                    this.getPadSlots(7 - wk.days.length),
                    (slot: number) => {
                      Blank().layoutWeight(1)
                    },
                    (slot: number) => `pad_${wk.id}_${slot}`,
                  )
                }
              }
              .width('100%')
            },
            (wk: HeatmapWeekRow) => wk.id,
          )
        }
        .width('100%')

        Row() {
          Text('近 6 周每日消耗热度')
            .fontSize(10.5)
            .fontColor(this.colors.inkTertiary)
          Blank()
          Text('点击色块查明细')
            .fontSize(10.5)
            .fontColor(this.colors.inkTertiary)
        }
        .width('100%')
      }
    }
    .width('100%')
    .padding(16)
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
  }

  private getPadSlots(count: number): number[] {
    const out: number[] = [];
    for (let i = 0; i < count; i++) {
      out.push(i);
    }
    return out;
  }

  @Builder
  private RankBarItem(
    label: string,
    sessionHint: string,
    trailingTokens: string,
    trailingCost: string,
    pctWidth: number,
    isTopOne: boolean,
    showArrow: boolean,
  ) {
    Column({ space: 6 }) {
      Row({ space: 8 }) {
        Row({ space: 5 }) {
          Text(label)
            .fontSize(13)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .constraintSize({ maxWidth: 136 })

          if (sessionHint.length > 0) {
            Text(sessionHint)
              .fontSize(11)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
          }

          if (showArrow) {
            SymbolGlyph($r('sys.symbol.chevron_right'))
              .fontSize(13)
              .fontColor([this.colors.inkTertiary])
          }
        }
        .layoutWeight(1)
        .alignItems(VerticalAlign.Center)

        Text() {
          Span(trailingTokens)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
          Span(` · ${trailingCost}`)
            .fontColor(this.colors.inkSecondary)
        }
        .fontFamily('monospace')
        .fontSize(11.5)
        .maxLines(1)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      Stack({ alignContent: Alignment.Start }) {
        Column()
          .width('100%')
          .height(6)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(this.colors.muted)

        Column()
          .width(`${Math.max(5, Math.min(100, Math.round(pctWidth)))}%`)
          .height(6)
          .borderRadius(WorkBuddyRadii.PILL)
          .backgroundColor(
            isTopOne
              ? this.colors.emerald
              : (this.colors.isDark ? 'rgba(242, 243, 245, 0.72)' : 'rgba(30, 30, 30, 0.78)'),
          )
      }
      .width('100%')
      .height(6)
    }
    .width('100%')
  }

  @Builder
  private RankingCard(models: UsageModelRank[], workspaces: UsageWorkspaceRank[]) {
    Column({ space: 12 }) {
      Row({ space: 10 }) {
        Text('消耗排行')
          .fontSize(15)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
          .layoutWeight(1)

        Column() {
          WorkBuddySegmentedControl({
            colors: this.colors,
            options: this.getRankModeOptions(),
            selectedValue: this.rankMode,
            compact: true,
            onSelect: (val: string) => {
              this.rankMode = val;
            },
          })
        }
        .width(136)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      if (this.rankMode === 'models') {
        if (this.getTopModels(models).length === 0) {
          Text('暂无模型消耗记录')
            .fontSize(12.5)
            .fontColor(this.colors.inkSecondary)
            .padding({ top: 10, bottom: 10 })
            .width('100%')
        } else {
          Column({ space: 12 }) {
            ForEach(
              this.getTopModels(models),
              (m: UsageModelRank, idx: number) => {
                this.RankBarItem(
                  m.label,
                  '',
                  formatCompactTokens(m.totalTokens),
                  formatUsdValue(m.costUsd),
                  (m.totalTokens / this.getMaxModelTokens(this.getTopModels(models))) * 100,
                  idx === 0,
                  false,
                )
              },
              (m: UsageModelRank, idx: number) => `mr_${idx}_${m.label}`,
            )
          }
          .width('100%')
        }
      } else {
        if (this.getTopWorkspaces(workspaces).length === 0) {
          Text('暂无项目消耗记录')
            .fontSize(12.5)
            .fontColor(this.colors.inkSecondary)
            .padding({ top: 10, bottom: 10 })
            .width('100%')
        } else {
          Column({ space: 10 }) {
            ForEach(
              this.getTopWorkspaces(workspaces),
              (ws: UsageWorkspaceRank, idx: number) => {
                Column() {
                  this.RankBarItem(
                    ws.workspaceName,
                    ws.sessions > 0 ? `${ws.sessions} 会话` : '',
                    formatCompactTokens(ws.totalTokens),
                    formatUsdValue(ws.costUsd),
                    (ws.totalTokens / this.getMaxWorkspaceTokens(this.getTopWorkspaces(workspaces))) * 100,
                    idx === 0,
                    true,
                  )
                }
                .width('100%')
                .padding({ left: 4, right: 4, top: 4, bottom: 4 })
                .borderRadius(12)
                .onClick(() => {
                  this.store.openProjectFromUsageRank(ws.workspaceName, ws.workspacePath);
                })
              },
              (ws: UsageWorkspaceRank, idx: number) => `ws_${idx}_${ws.workspaceName}`,
            )
          }
          .width('100%')
        }
      }
    }
    .width('100%')
    .padding(16)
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
  }

  @Builder
  private HiddenModulesCard(message: string) {
    Column({ space: 10 }) {
      SymbolGlyph($r('sys.symbol.dot_grid_2x2'))
        .fontSize(22)
        .fontColor([this.colors.inkTertiary])

      Text(message)
        .fontSize(13)
        .fontColor(this.colors.inkSecondary)
        .textAlign(TextAlign.Center)

      Text('定制显示模块')
        .fontSize(12)
        .fontWeight(600)
        .fontColor(this.colors.btnPrimaryInk)
        .backgroundColor(this.colors.btnPrimaryBg)
        .borderRadius(WorkBuddyRadii.PILL)
        .padding({ left: 14, right: 14, top: 7, bottom: 7 })
        .onClick(() => {
          this.showCustomizerSheet = true;
        })
    }
    .width('100%')
    .padding({ top: 34, bottom: 34, left: 20, right: 20 })
    .borderRadius(WorkBuddyRadii.CARD)
    .backgroundColor(this.colors.surface)
    .border({ width: this.colors.isDark ? 1 : 0.6, color: this.colors.cardBorder })
    .alignItems(HorizontalAlign.Center)
  }

  @Builder
  private FallbackMonitorCard(reason: string) {
    Column({ space: 12 }) {
      Row({ space: 8 }) {
        WorkBuddyEmeraldDot({
          colors: this.colors,
          active: this.uiState.wsConnected,
          pulse: false,
          dotSize: 8,
        })
        Text('未检测到桌面用量账本')
          .fontSize(15)
          .fontWeight(600)
          .fontColor(this.colors.inkPrimary)
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      Text(
        reason.trim().length > 0
          ? reason.trim()
          : '请在电脑端升级 AgyPocket 插件或开启 usage-monitor，手机端即可自动零配额同步配额池、Token 费用、趋势热力图与上下文构成。',
      )
        .fontSize(13)
        .lineHeight(19)
        .fontColor(this.colors.inkSecondary)
        .width('100%')

      Column()
        .width('100%')
        .height(0.8)
        .backgroundColor(this.colors.hairline)

      Row() {
        Column({ space: 2 }) {
          Text(`${this.uiState.projects.length}`)
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.colors.inkPrimary)
          Text('已同步项目')
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Center)

        Column({ space: 2 }) {
          Text(`${this.uiState.conversations.length}`)
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.colors.inkPrimary)
          Text('会话总数')
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Center)

        Column({ space: 2 }) {
          Text(this.uiState.wsConnected ? '在线' : '断开')
            .fontSize(18)
            .fontWeight(FontWeight.Bold)
            .fontColor(this.uiState.wsConnected ? this.colors.emerald : this.colors.dangerRed)
          Text('局域网桥接')
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Center)
      }
      .width('100%')

      Text('重新检测电脑端监控数据')
        .fontSize(13.5)
        .fontWeight(600)
        .fontColor(this.colors.btnPrimaryInk)
        .textAlign(TextAlign.Center)
        .width('100%')
        .padding({ top: 10, bottom: 10 })
        .borderRadius(12)
        .backgroundColor(this.colors.btnPrimaryBg)
        .onClick(() => {
          this.store.refreshUsage(true, true);
        })
    }
    .width('100%')
    .padding(18)
    .borderRadius(WorkBuddyRadii.CARD)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.cardBorder })
  }

  @Builder
  private CustomizerBottomSheet() {
    Stack({ alignContent: Alignment.Bottom }) {
      Column()
        .width('100%')
        .height('100%')
        .backgroundColor(this.colors.scrimModal)
        .onClick(() => {
          this.showCustomizerSheet = false;
        })

      Column({ space: 4 }) {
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
        .padding({ top: 4, bottom: 6 })

        // Header
        Row({ space: 10 }) {
          Column({ space: 2 }) {
            Text('定制监控模块')
              .fontSize(16.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
            Text('开关立即生效并持久化，至少保留 1 项显示')
              .fontSize(11.5)
              .fontColor(this.colors.inkSecondary)
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)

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
            this.showCustomizerSheet = false;
          })
        }
        .width('100%')
        .padding({ bottom: 8 })
        .alignItems(VerticalAlign.Center)

        // 5 Emerald Module Toggle Switches
        ForEach(
          this.getAllMonitorModules(),
          (mod: MonitorModule, idx: number) => {
            Column() {
              if (idx > 0) {
                Column()
                  .width('100%')
                  .height(0.7)
                  .backgroundColor(this.colors.hairline)
              }

              Row({ space: 12 }) {
                Column({ space: 2 }) {
                  Text(monitorModuleLabel(mod))
                    .fontSize(14)
                    .fontWeight(600)
                    .fontColor(this.colors.inkPrimary)
                  Text(this.getMonitorModuleSubtitle(mod))
                    .fontSize(11.5)
                    .fontColor(this.colors.inkSecondary)
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })
                }
                .layoutWeight(1)
                .alignItems(HorizontalAlign.Start)

                WorkBuddyEmeraldSwitch({
                  colors: this.colors,
                  checked: this.uiState.preferences.hasMonitorModule(mod),
                  isEnabled: !(
                    this.uiState.preferences.hasMonitorModule(mod) &&
                    this.uiState.preferences.enabledMonitorModules.length <= 1
                  ),
                  onToggle: () => {
                    this.store.toggleMonitorModule(mod);
                  },
                })
              }
              .width('100%')
              .padding({ top: 12, bottom: 12 })
              .alignItems(VerticalAlign.Center)
              .onClick(() => {
                const locked =
                  this.uiState.preferences.hasMonitorModule(mod) &&
                  this.uiState.preferences.enabledMonitorModules.length <= 1;
                if (!locked) {
                  this.store.toggleMonitorModule(mod);
                }
              })
            }
            .width('100%')
          },
          (mod: MonitorModule) => String(mod),
        )
      }
      .width('100%')
      .padding({
        left: 20,
        right: 20,
        top: 8,
        bottom: Math.max(24, this.uiState.navIndicatorHeightVp + 18),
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

  build() {
    Stack({ alignContent: Alignment.Top }) {
      Refresh({ refreshing: $$this.pullRefreshing }) {
        Scroll() {
          Column({ space: 14 }) {
            // Plan B Dual-Perspective Segmented Controller: 配额与实时 | 历史与排行
            WorkBuddySegmentedControl({
              colors: this.colors,
              options: this.getPaneOptions(),
              selectedValue: this.activePane,
              onSelect: (val: string) => {
                this.activePane = val;
              },
            })

            // Error banner
            if (this.uiState.usageError.trim().length > 0) {
              Text(`同步用量失败：${this.uiState.usageError}`)
                .fontSize(13)
                .lineHeight(18.5)
                .fontColor(this.colors.dangerRed)
                .width('100%')
                .padding(14)
                .borderRadius(16)
                .backgroundColor(this.colors.dangerRedSoft)
                .border({ width: 1, color: 'rgba(230, 89, 90, 0.30)' })
            }

            // Fallback when desktop usage ledger is not installed
            if (this.uiState.usageOverview !== null && !this.uiState.usageOverview.installed) {
              this.FallbackMonitorCard(this.uiState.usageOverview.reason)
            } else if (this.activePane === 'quota') {
              // ===== Perspective 1: 配额与实时 =====
              if (this.uiState.preferences.hasMonitorModule(MonitorModule.QUOTA)) {
                this.HeroQuotaPoolsCard(
                  this.getEffectiveHealth(),
                  this.getPlanTier(),
                  this.getPools(),
                )
              }

              if (this.uiState.preferences.hasMonitorModule(MonitorModule.CONTEXT)) {
                this.LiveContextCard(
                  this.getEffectiveHealth(),
                  this.getDisplayedSession(this.getActiveSessions()),
                  this.getActiveSessions(),
                  this.getContextSegments(this.getDisplayedSession(this.getActiveSessions())),
                )
              }

              if (
                !this.uiState.preferences.hasMonitorModule(MonitorModule.QUOTA) &&
                !this.uiState.preferences.hasMonitorModule(MonitorModule.CONTEXT)
              ) {
                this.HiddenModulesCard('当前「配额与实时」视角下的模块已隐藏')
              }
            } else {
              // ===== Perspective 2: 历史与排行 =====
              if (this.uiState.preferences.hasMonitorModule(MonitorModule.KPI)) {
                this.KpiSummaryCard(this.getSelectedBucket())
              }

              if (
                this.uiState.preferences.hasMonitorModule(MonitorModule.CHART) &&
                this.uiState.usageOverview !== null &&
                (this.uiState.usageOverview.daily14.length > 0 ||
                  this.uiState.usageOverview.heatmapDays.length > 0)
              ) {
                this.TrendAndHeatmapCard(
                  this.uiState.usageOverview.daily14,
                  this.uiState.usageOverview.heatmapDays,
                  this.getSelectedDailyPoint(
                    this.uiState.usageOverview.daily14,
                    this.uiState.usageOverview.heatmapDays,
                  ),
                )
              }

              if (
                this.uiState.preferences.hasMonitorModule(MonitorModule.RANK) &&
                this.uiState.usageOverview !== null &&
                (this.uiState.usageOverview.models.length > 0 ||
                  this.uiState.usageOverview.workspaces.length > 0)
              ) {
                this.RankingCard(
                  this.uiState.usageOverview.models,
                  this.uiState.usageOverview.workspaces,
                )
              }

              if (
                !this.uiState.preferences.hasMonitorModule(MonitorModule.KPI) &&
                !this.uiState.preferences.hasMonitorModule(MonitorModule.CHART) &&
                !this.uiState.preferences.hasMonitorModule(MonitorModule.RANK)
              ) {
                this.HiddenModulesCard('当前「历史与排行」视角下的模块已隐藏')
              }
            }
          }
          .width('100%')
          .padding({
            left: WorkBuddyRadii.PAGE_PADDING,
            right: WorkBuddyRadii.PAGE_PADDING,
            top: this.uiState.statusBarHeightVp + 72,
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
        this.store.refreshUsage(true, true).then(() => {
          this.pullRefreshing = false;
        });
      })

      // Borderless Soft-Fade Top Header: '用量监控' + '模块' Customizer Pill + Refresh Circle Button
      Stack({ alignContent: Alignment.Top }) {
        WorkBuddyTopFadeBackdrop({
          colors: this.colors,
          curtainHeight: this.uiState.statusBarHeightVp + 78,
        })

        Row({ space: 8 }) {
          Column({ space: 2 }) {
            Text('用量监控')
              .fontSize(20)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
            Text(this.getSourceHint())
              .fontSize(11.5)
              .fontColor(this.colors.inkSecondary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
          }
          .layoutWeight(1)
          .alignItems(HorizontalAlign.Start)

          // Ceramic '模块' customizer pill button
          Row({ space: 5 }) {
            SymbolGlyph($r('sys.symbol.dot_grid_2x2'))
              .fontSize(15)
              .fontColor([this.colors.inkPrimary])
              .fontWeight(FontWeight.Medium)
            Text('模块')
              .fontSize(12.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
          }
          .height(40)
          .padding({ left: 12, right: 12 })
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
            this.showCustomizerSheet = true;
          })

          WorkBuddyCircleButton({
            colors: this.colors,
            symbolRes: $r('sys.symbol.arrow_clockwise'),
            btnSize: 40,
            iconSize: 18,
            onAction: () => {
              this.store.refreshUsage(true, true);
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

      // Ceramic White Bottom Sheet for 5 Monitor Module Switches
      if (this.showCustomizerSheet) {
        this.CustomizerBottomSheet()
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
  }
}
