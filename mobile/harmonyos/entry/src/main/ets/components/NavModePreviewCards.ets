import { HomeNavigationMode, homeNavModeLabel } from '../model/Models';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

const ANIM_PERIOD_MS: number = 4800;
const ANIM_TICK_MS: number = 16;

class RgbaColor {
  r: number = 0;
  g: number = 0;
  b: number = 0;
  a: number = 1;

  constructor(r: number, g: number, b: number, a: number) {
    this.r = r;
    this.g = g;
    this.b = b;
    this.a = a;
  }
}

function clamp01(v: number): number {
  if (v < 0) {
    return 0;
  }
  if (v > 1) {
    return 1;
  }
  return v;
}

function lerpNum(a: number, b: number, u: number): number {
  return a + (b - a) * u;
}

function parseCssColor(raw: string): RgbaColor {
  const s = raw.trim();
  if (s.startsWith('#')) {
    const hex = s.slice(1);
    if (hex.length === 6) {
      const r = parseInt(hex.slice(0, 2), 16);
      const g = parseInt(hex.slice(2, 4), 16);
      const b = parseInt(hex.slice(4, 6), 16);
      return new RgbaColor(isNaN(r) ? 0 : r, isNaN(g) ? 0 : g, isNaN(b) ? 0 : b, 1);
    }
    if (hex.length === 8) {
      const a = parseInt(hex.slice(0, 2), 16) / 255;
      const r = parseInt(hex.slice(2, 4), 16);
      const g = parseInt(hex.slice(4, 6), 16);
      const b = parseInt(hex.slice(6, 8), 16);
      return new RgbaColor(
        isNaN(r) ? 0 : r,
        isNaN(g) ? 0 : g,
        isNaN(b) ? 0 : b,
        isNaN(a) ? 1 : clamp01(a),
      );
    }
  }
  const low = s.toLowerCase();
  if (low.startsWith('rgba(') || low.startsWith('rgb(')) {
    const openIdx = s.indexOf('(');
    const closeIdx = s.lastIndexOf(')');
    if (openIdx >= 0 && closeIdx > openIdx) {
      const parts = s.slice(openIdx + 1, closeIdx).split(',');
      if (parts.length >= 3) {
        const r = Number(parts[0].trim());
        const g = Number(parts[1].trim());
        const b = Number(parts[2].trim());
        const a = parts.length >= 4 ? Number(parts[3].trim()) : 1;
        return new RgbaColor(
          isNaN(r) ? 0 : r,
          isNaN(g) ? 0 : g,
          isNaN(b) ? 0 : b,
          isNaN(a) ? 1 : clamp01(a),
        );
      }
    }
  }
  return new RgbaColor(0, 0, 0, 0);
}

function toRgbaString(c: RgbaColor): string {
  const r = Math.max(0, Math.min(255, Math.round(c.r)));
  const g = Math.max(0, Math.min(255, Math.round(c.g)));
  const b = Math.max(0, Math.min(255, Math.round(c.b)));
  const a = clamp01(c.a).toFixed(3);
  return `rgba(${r}, ${g}, ${b}, ${a})`;
}

function withAlpha(raw: string, alpha: number): string {
  const parsed = parseCssColor(raw);
  return toRgbaString(new RgbaColor(parsed.r, parsed.g, parsed.b, clamp01(alpha)));
}

function lerpColor(rawA: string, rawB: string, u: number): string {
  const f = clamp01(u);
  const a = parseCssColor(rawA);
  const b = parseCssColor(rawB);
  return toRgbaString(
    new RgbaColor(
      lerpNum(a.r, b.r, f),
      lerpNum(a.g, b.g, f),
      lerpNum(a.b, b.b, f),
      lerpNum(a.a, b.a, f),
    ),
  );
}

function seg(t: number, start: number, end: number): number {
  if (end <= start) {
    return t >= end ? 1 : 0;
  }
  return clamp01((t - start) / (end - start));
}

function easeOutQuad(u: number): number {
  const inv = 1 - clamp01(u);
  return 1 - inv * inv;
}

/**
 * Matches cubic-bezier(0.22, 1, 0.36, 1) used by WorkBuddyMotion.SpringEasing.
 */
function springEase(x: number): number {
  const cx = clamp01(x);
  if (cx <= 0) {
    return 0;
  }
  if (cx >= 1) {
    return 1;
  }
  const p1x = 0.22;
  const p1y = 1.0;
  const p2x = 0.36;
  const p2y = 1.0;
  let u = cx;
  for (let i = 0; i < 5; i++) {
    const inv = 1 - u;
    const bx = 3 * inv * inv * u * p1x + 3 * inv * u * u * p2x + u * u * u;
    const dbx = 3 * inv * inv * p1x + 6 * inv * u * (p2x - p1x) + 3 * u * u * (1 - p2x);
    if (Math.abs(dbx) < 1e-5) {
      break;
    }
    u = clamp01(u - (bx - cx) / dbx);
  }
  const inv = 1 - u;
  return 3 * inv * inv * u * p1y + 3 * inv * u * u * p2y + u * u * u;
}

function springSeg(t: number, start: number, end: number): number {
  return springEase(seg(t, start, end));
}

function pathRoundRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  radius: number,
): void {
  const maxR = Math.min(w, h) / 2;
  const r = Math.max(0, Math.min(radius, maxR));
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r);
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
}

function fillRoundRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  radius: number,
  fillColor: string,
): void {
  pathRoundRect(ctx, x, y, w, h, radius);
  ctx.fillStyle = fillColor;
  ctx.fill();
}

function strokeRoundRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  radius: number,
  strokeColor: string,
  lineWidth: number,
): void {
  pathRoundRect(ctx, x, y, w, h, radius);
  ctx.strokeStyle = strokeColor;
  ctx.lineWidth = lineWidth;
  ctx.stroke();
}

function fillCircle(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  r: number,
  fillColor: string,
): void {
  ctx.beginPath();
  ctx.arc(cx, cy, r, 0, Math.PI * 2);
  ctx.closePath();
  ctx.fillStyle = fillColor;
  ctx.fill();
}

function drawMiniStatusBar(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  c: WorkBuddyColors,
): void {
  const tint = withAlpha(c.inkPrimary, 0.36);
  // Time pill on left
  fillRoundRect(ctx, x, y + 2.6, 14, 2.5, 1.25, tint);
  // Signal pill & battery on right
  const battX = x + w - 8;
  fillRoundRect(ctx, battX - 6.5, y + 2.6, 4.5, 2.5, 1.25, tint);
  strokeRoundRect(ctx, battX, y + 2.0, 8, 3.8, 1.2, tint, 0.7);
  fillRoundRect(ctx, battX + 1.0, y + 2.9, 5.2, 2.0, 0.6, tint);
}

function drawMiniFloatingNavPill(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  c: WorkBuddyColors,
): void {
  const h = 14;
  const r = h / 2;
  ctx.save();
  if (!c.isDark) {
    ctx.shadowBlur = 4;
    ctx.shadowColor = 'rgba(0, 0, 0, 0.12)';
    ctx.shadowOffsetX = 0;
    ctx.shadowOffsetY = 1.5;
  }
  fillRoundRect(ctx, x, y, w, h, r, c.surface);
  ctx.restore();
  strokeRoundRect(ctx, x, y, w, h, r, c.subtleBorder, 0.8);

  const pad = 2;
  const gap = 2;
  const segW = (w - pad * 2 - gap * 2) / 3;
  const segH = h - pad * 2;
  const segY = y + pad;

  // Segment 0: solid ink-black (dark: ceramic-white) active capsule + emerald micro-dot
  const s0X = x + pad;
  fillRoundRect(ctx, s0X, segY, segW, segH, segH / 2, c.btnPrimaryBg);
  const bar0W = Math.min(12, Math.max(6, segW * 0.44));
  fillRoundRect(
    ctx,
    s0X + (segW - bar0W) / 2,
    segY + (segH - 2.5) / 2,
    bar0W,
    2.5,
    1.25,
    withAlpha(c.btnPrimaryInk, 0.92),
  );
  fillCircle(ctx, s0X + segW - 4.2, segY + 2.8, 1.45, c.emerald);

  // Segments 1 & 2: muted neutral bars
  const idleBarColor = withAlpha(c.inkTertiary, 0.48);
  const idleW = Math.min(11, Math.max(6, segW * 0.40));
  const s1X = s0X + segW + gap;
  fillRoundRect(ctx, s1X + (segW - idleW) / 2, segY + (segH - 2.5) / 2, idleW, 2.5, 1.25, idleBarColor);
  const s2X = s1X + segW + gap;
  fillRoundRect(ctx, s2X + (segW - idleW) / 2, segY + (segH - 2.5) / 2, idleW, 2.5, 1.25, idleBarColor);
}

function drawMiniComposer(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  c: WorkBuddyColors,
): void {
  const h = 14;
  fillRoundRect(ctx, x, y, w, h, h / 2, c.surface);
  strokeRoundRect(ctx, x, y, w, h, h / 2, c.subtleBorder, 0.8);
  // Left send-mode capsule
  fillRoundRect(ctx, x + 3.5, y + 3, 16, 8, 4, c.muted);
  // Right solid ink-black send button
  fillCircle(ctx, x + w - 7.2, y + h / 2, 4.75, c.btnPrimaryBg);
}

function drawMiniHomeIndicator(
  ctx: CanvasRenderingContext2D,
  w: number,
  h: number,
  c: WorkBuddyColors,
): void {
  const indW = 28;
  const indH = 2.5;
  fillRoundRect(ctx, (w - indW) / 2, h - 5.5, indW, indH, 1.25, withAlpha(c.inkPrimary, 0.18));
}

function drawMiniTapRipple(
  ctx: CanvasRenderingContext2D,
  t: number,
  start: number,
  peak: number,
  end: number,
  cx: number,
  cy: number,
  emeraldHex: string,
): void {
  if (t < start || t > end) {
    return;
  }
  let opacity = 0;
  let coreScale = 1;
  let ringProg = 0;
  if (t <= peak) {
    const u = easeOutQuad(seg(t, start, peak));
    opacity = lerpNum(0, 0.95, u);
    coreScale = lerpNum(0.45, 1.0, u);
    ringProg = u * 0.55;
  } else {
    const u = easeOutQuad(seg(t, peak, end));
    opacity = lerpNum(0.95, 0, u);
    coreScale = lerpNum(1.0, 1.18, u);
    ringProg = 0.55 + u * 0.45;
  }

  const coreR = 5.5 * coreScale;
  const ringR = 5.5 + 6.5 * ringProg;
  const ringAlpha = clamp01((1 - ringProg) * 0.52 * opacity);

  // Expanding translucent ring
  ctx.beginPath();
  ctx.arc(cx, cy, ringR, 0, Math.PI * 2);
  ctx.closePath();
  ctx.fillStyle = withAlpha(emeraldHex, ringAlpha * 0.35);
  ctx.fill();
  ctx.strokeStyle = withAlpha(emeraldHex, ringAlpha);
  ctx.lineWidth = 1.6;
  ctx.stroke();

  // Solid emerald ripple core
  fillCircle(ctx, cx, cy, coreR, withAlpha(emeraldHex, clamp01(opacity)));
}

function drawMiniDrawerRow(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  bgColor: string,
  dotColor: string,
  lineFactor: number,
  c: WorkBuddyColors,
): void {
  const rowH = 16;
  if (parseCssColor(bgColor).a > 0.005) {
    fillRoundRect(ctx, x, y, w, rowH, 5, bgColor);
  }
  fillCircle(ctx, x + 7, y + rowH / 2, 2.0, dotColor);
  const availW = Math.max(8, w - 18);
  fillRoundRect(
    ctx,
    x + 13,
    y + (rowH - 3.2) / 2,
    availW * lineFactor,
    3.2,
    1.6,
    withAlpha(c.inkPrimary, 0.45),
  );
}

/**
 * Left Card 60fps Canvas Choreography: Drawer Direct (4800ms loop).
 * Chat -> Top-left dual-bar tap ripple -> Right-push rounded scaled canvas revealing drawer ->
 * Tap 2nd session row lighting emerald -> Snap back with updated thread.
 */
function drawDrawerStage(
  ctx: CanvasRenderingContext2D,
  w: number,
  h: number,
  t: number,
  c: WorkBuddyColors,
): void {
  ctx.clearRect(0, 0, w, h);
  ctx.fillStyle = c.canvas;
  ctx.fillRect(0, 0, w, h);

  let push = 0;
  if (t >= 0.22 && t < 0.34) {
    push = springSeg(t, 0.22, 0.34);
  } else if (t >= 0.34 && t < 0.64) {
    push = 1;
  } else if (t >= 0.64 && t < 0.76) {
    push = 1 - springSeg(t, 0.64, 0.76);
  }

  let conv2Highlight = 0;
  if (t >= 0.53 && t < 0.58) {
    conv2Highlight = seg(t, 0.53, 0.58);
  } else if (t >= 0.58 && t < 0.77) {
    conv2Highlight = 1;
  } else if (t >= 0.77 && t < 0.84) {
    conv2Highlight = 1 - seg(t, 0.77, 0.84);
  }

  let chatAlpha = 1;
  let chatDy = 0;
  if (t >= 0.68 && t <= 0.73) {
    const u = seg(t, 0.68, 0.73);
    chatAlpha = lerpNum(1, 0.25, u);
    chatDy = lerpNum(0, 3, u);
  } else if (t > 0.73 && t < 0.81) {
    const u = seg(t, 0.73, 0.81);
    chatAlpha = lerpNum(0.25, 1, u);
    chatDy = lerpNum(3, 0, u);
  }
  const swappedThread = t >= 0.73 && t < 0.98;

  // 1. Underlying miniature side drawer (78% width)
  const drawerW = w * 0.78;
  const dx = 7;
  const innerDw = drawerW - 13;

  // Mini host card
  fillRoundRect(ctx, dx, 13, innerDw, 14, 5, c.surface);
  strokeRoundRect(ctx, dx, 13, innerDw, 14, 5, c.subtleBorder, 0.7);
  fillCircle(ctx, dx + 7.2, 20, 2.25, c.emerald);
  fillRoundRect(ctx, dx + 13.5, 18.4, Math.min(34, innerDw - 20), 3.2, 1.6, withAlpha(c.inkPrimary, 0.55));

  // Mini ceramic "新建对话" pill
  fillRoundRect(ctx, dx, 32, innerDw, 12, 4, c.surface);
  strokeRoundRect(ctx, dx, 32, innerDw, 12, 4, c.subtleBorder, 0.6);

  // Drawer conversation rows 1..3
  const row1Bg = lerpColor(c.muted, 'rgba(0, 0, 0, 0)', conv2Highlight * 0.7);
  const row1Dot = lerpColor(c.emerald, c.inkTertiary, conv2Highlight * 0.7);
  drawMiniDrawerRow(ctx, dx, 50, innerDw, row1Bg, row1Dot, 0.85, c);

  const row2Bg = lerpColor('rgba(0, 0, 0, 0)', c.emeraldSoft, conv2Highlight);
  const row2Dot = lerpColor(c.inkTertiary, c.emerald, conv2Highlight);
  drawMiniDrawerRow(ctx, dx, 70, innerDw, row2Bg, row2Dot, 0.72, c);

  drawMiniDrawerRow(ctx, dx, 90, innerDw, 'rgba(0, 0, 0, 0)', c.inkTertiary, 0.60, c);

  // 2. Right-pushed, scaled, rounded miniature main chat canvas
  const tx = w * 0.74 * push;
  const sc = lerpNum(1.0, 0.92, push);
  const cornerR = 12 * push;

  ctx.save();
  ctx.translate(tx, h * 0.5);
  ctx.scale(sc, sc);
  ctx.translate(0, -h * 0.5);

  if (push > 0.02) {
    ctx.save();
    ctx.shadowBlur = 12 * push;
    ctx.shadowColor = c.isDark ? 'rgba(0, 0, 0, 0.55)' : 'rgba(0, 0, 0, 0.16)';
    ctx.shadowOffsetX = -3.5 * push;
    ctx.shadowOffsetY = 2 * push;
    fillRoundRect(ctx, 0, 0, w, h, cornerR, c.canvas);
    ctx.restore();
  }

  pathRoundRect(ctx, 0, 0, w, h, cornerR);
  ctx.clip();
  ctx.fillStyle = c.canvas;
  ctx.fillRect(0, 0, w, h);

  const padX = 7;
  const innerW = w - padX * 2;
  drawMiniStatusBar(ctx, padX, 4, innerW, c);

  // Top bar: WorkBuddy asymmetric dual-bar drawer circle button + telemetry pill
  const topY = 15;
  fillCircle(ctx, padX + 7.5, topY + 7.5, 7.5, c.surface);
  ctx.beginPath();
  ctx.arc(padX + 7.5, topY + 7.5, 7.5, 0, Math.PI * 2);
  ctx.closePath();
  ctx.strokeStyle = c.subtleBorder;
  ctx.lineWidth = 0.6;
  ctx.stroke();
  fillRoundRect(ctx, padX + 3.5, topY + 5.2, 8.0, 1.4, 0.7, c.inkPrimary);
  fillRoundRect(ctx, padX + 3.5, topY + 8.5, 5.0, 1.4, 0.7, c.inkPrimary);

  // Centered telemetry capsule
  const pillW = Math.min(54, innerW - 34);
  const pillX = (w - pillW) / 2;
  fillRoundRect(ctx, pillX, topY + 3, pillW, 9, 4.5, c.surface);
  strokeRoundRect(ctx, pillX, topY + 3, pillW, 9, 4.5, c.subtleBorder, 0.7);
  fillCircle(ctx, pillX + 6.5, topY + 7.5, 1.75, c.emerald);
  fillRoundRect(
    ctx,
    pillX + 11.5,
    topY + 6.2,
    Math.max(12, pillW - 18),
    2.6,
    1.3,
    withAlpha(c.inkPrimary, 0.45),
  );

  // Miniature chat stream
  const streamTop = 43 + chatDy;
  ctx.save();
  ctx.globalAlpha = clamp01(chatAlpha);
  const userW = innerW * (swappedThread ? 0.54 : 0.62);
  fillRoundRect(ctx, padX + innerW - userW, streamTop, userW, 11, 5.5, c.bubbleUser);
  fillRoundRect(
    ctx,
    padX,
    streamTop + 16,
    innerW * (swappedThread ? 0.80 : 0.88),
    3.4,
    1.7,
    withAlpha(c.inkPrimary, 0.22),
  );
  fillRoundRect(
    ctx,
    padX,
    streamTop + 23.5,
    innerW * (swappedThread ? 0.90 : 0.70),
    3.4,
    1.7,
    withAlpha(c.inkPrimary, 0.22),
  );
  fillRoundRect(
    ctx,
    padX,
    streamTop + 31,
    innerW * (swappedThread ? 0.62 : 0.52),
    3.4,
    1.7,
    withAlpha(c.emerald, 0.58),
  );
  ctx.restore();

  // Mini composer + mini near-full-width floating pill nav bar
  const navY = h - 9 - 14;
  const composerY = navY - 3.5 - 14;
  drawMiniComposer(ctx, padX, composerY, innerW, c);
  drawMiniFloatingNavPill(ctx, padX, navY, innerW, c);

  if (c.isDark && push > 0.02) {
    strokeRoundRect(ctx, 0.4, 0.4, w - 0.8, h - 0.8, cornerR, withAlpha('#FFFFFF', 0.09 * push), 0.8);
  }
  ctx.restore();

  // 3. Emerald tap ripples
  drawMiniTapRipple(ctx, t, 0.14, 0.20, 0.26, 14.5, 22.5, c.emerald);
  drawMiniTapRipple(ctx, t, 0.50, 0.56, 0.63, w * 0.34, 78, c.emerald);

  // 4. Bottom home indicator
  drawMiniHomeIndicator(ctx, w, h, c);
}

function drawMiniProjectCard(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  highlight: number,
  hasRunningDot: boolean,
  c: WorkBuddyColors,
): void {
  const h = 19;
  const f = clamp01(highlight);
  const bg = lerpColor(c.surface, c.emeraldSoft, f);
  const border = lerpColor(c.subtleBorder, c.emerald, f);
  fillRoundRect(ctx, x, y, w, h, 6, bg);
  strokeRoundRect(ctx, x, y, w, h, 6, border, 0.8);

  fillRoundRect(ctx, x + 5, y + 3.5, 12, 12, 3.5, c.muted);
  if (hasRunningDot) {
    fillCircle(ctx, x + 16.5, y + 4.0, 1.9, c.emerald);
  }
  const textX = x + 22;
  const availW = Math.max(12, w - 28);
  fillRoundRect(ctx, textX, y + 5.2, availW * 0.72, 2.8, 1.4, withAlpha(c.inkPrimary, 0.44));
  fillRoundRect(ctx, textX, y + 11.0, availW * 0.44, 2.6, 1.3, withAlpha(c.inkPrimary, 0.20));
}

/**
 * Right Card 60fps Canvas Choreography: Workspace First (4800ms loop).
 * Workspace (emerald status strip + 2 project cards) -> Tap project card -> Slide left to
 * Project Detail (white header + underline tabs + session rows) -> Tap session -> Slide left to Chat -> Loop.
 */
function drawWorkspaceStage(
  ctx: CanvasRenderingContext2D,
  w: number,
  h: number,
  t: number,
  c: WorkBuddyColors,
): void {
  ctx.clearRect(0, 0, w, h);
  ctx.fillStyle = c.canvas;
  ctx.fillRect(0, 0, w, h);

  // Frame 1 (Workspace) slide/fade
  let s1Dx = 0;
  let s1Alpha = 1;
  if (t < 0.24) {
    s1Dx = 0;
    s1Alpha = 1;
  } else if (t < 0.34) {
    const u = springSeg(t, 0.24, 0.34);
    s1Dx = lerpNum(0, -0.24, u);
    s1Alpha = lerpNum(1, 0.30, u);
  } else if (t < 0.88) {
    s1Dx = -0.24;
    s1Alpha = 0.30;
  } else if (t < 0.96) {
    const u = springSeg(t, 0.88, 0.96);
    s1Dx = lerpNum(-0.24, 0, u);
    s1Alpha = lerpNum(0.30, 1, u);
  }

  // Frame 2 (Project Detail) slide/fade
  let s2Dx = 1.04;
  let s2Alpha = 0;
  if (t >= 0.24 && t < 0.34) {
    const u = springSeg(t, 0.24, 0.34);
    s2Dx = lerpNum(1.04, 0, u);
    s2Alpha = 1;
  } else if (t >= 0.34 && t < 0.56) {
    s2Dx = 0;
    s2Alpha = 1;
  } else if (t >= 0.56 && t < 0.66) {
    const u = springSeg(t, 0.56, 0.66);
    s2Dx = lerpNum(0, -0.24, u);
    s2Alpha = lerpNum(1, 0.30, u);
  } else if (t >= 0.66 && t < 0.88) {
    s2Dx = -0.24;
    s2Alpha = 0.30;
  } else if (t >= 0.88) {
    const u = seg(t, 0.88, 0.94);
    s2Dx = -0.24;
    s2Alpha = lerpNum(0.30, 0, u);
  }

  // Frame 3 (Chat) slide/fade
  let s3Dx = 1.04;
  let s3Alpha = 0;
  if (t >= 0.56 && t < 0.66) {
    const u = springSeg(t, 0.56, 0.66);
    s3Dx = lerpNum(1.04, 0, u);
    s3Alpha = 1;
  } else if (t >= 0.66 && t < 0.88) {
    s3Dx = 0;
    s3Alpha = 1;
  } else if (t >= 0.88 && t < 0.96) {
    const u = springSeg(t, 0.88, 0.96);
    s3Dx = lerpNum(0, 1.04, u);
    s3Alpha = lerpNum(1, 0, u);
  }

  let proj1Highlight = 0;
  if (t >= 0.17 && t <= 0.34) {
    if (t < 0.22) {
      proj1Highlight = seg(t, 0.17, 0.22);
    } else if (t > 0.28) {
      proj1Highlight = 1 - seg(t, 0.28, 0.34);
    } else {
      proj1Highlight = 1;
    }
  }

  let row1Highlight = 0;
  if (t >= 0.48 && t <= 0.66) {
    if (t < 0.53) {
      row1Highlight = seg(t, 0.48, 0.53);
    } else if (t > 0.60) {
      row1Highlight = 1 - seg(t, 0.60, 0.66);
    } else {
      row1Highlight = 1;
    }
  }

  const padX = 7;
  const innerW = w - padX * 2;
  const navY = h - 9 - 14;

  // Frame 1: Workspace
  ctx.save();
  ctx.globalAlpha = clamp01(s1Alpha);
  ctx.translate(w * s1Dx, 0);
  ctx.fillStyle = c.canvas;
  ctx.fillRect(0, 0, w, h);
  drawMiniStatusBar(ctx, padX, 4, innerW, c);

  // Top host capsule
  const hostW = innerW * 0.64;
  fillRoundRect(ctx, padX, 15, hostW, 11, 5.5, c.surface);
  strokeRoundRect(ctx, padX, 15, hostW, 11, 5.5, c.subtleBorder, 0.7);
  fillCircle(ctx, padX + 7, 20.5, 2.0, c.emerald);
  fillRoundRect(ctx, padX + 12.5, 19.1, Math.max(12, hostW - 18), 2.8, 1.4, withAlpha(c.inkPrimary, 0.50));

  // Live emerald status strip
  fillRoundRect(ctx, padX, 30.5, innerW, 19, 6, c.surface);
  strokeRoundRect(ctx, padX, 30.5, innerW, 19, 6, c.subtleBorder, 0.7);
  fillRoundRect(ctx, padX + 6, 34.5, 30, 2.8, 1.4, withAlpha(c.inkPrimary, 0.50));
  fillRoundRect(ctx, padX + innerW - 20, 34.5, 14, 2.8, 1.4, c.emerald);
  fillRoundRect(ctx, padX + 6, 42.5, (innerW - 12) * 0.58, 2.8, 1.4, c.emerald);

  // 2 ceramic project cards
  drawMiniProjectCard(ctx, padX, 54, innerW, proj1Highlight, true, c);
  drawMiniProjectCard(ctx, padX, 77.5, innerW, 0, false, c);

  drawMiniFloatingNavPill(ctx, padX, navY, innerW, c);
  ctx.restore();

  // Frame 2: Project Detail
  if (s2Alpha > 0.01) {
    ctx.save();
    ctx.globalAlpha = clamp01(s2Alpha);
    ctx.translate(w * s2Dx, 0);
    ctx.fillStyle = c.canvas;
    ctx.fillRect(0, 0, w, h);
    drawMiniStatusBar(ctx, padX, 4, innerW, c);

    // White project header card
    fillRoundRect(ctx, padX, 15, innerW, 23, 7, c.surface);
    strokeRoundRect(ctx, padX, 15, innerW, 23, 7, c.subtleBorder, 0.7);
    fillRoundRect(ctx, padX + 6, 20.5, 12, 12, 4, c.muted);
    fillRoundRect(ctx, padX + 23, 24.8, Math.min(36, innerW - 56), 3.3, 1.65, withAlpha(c.inkPrimary, 0.65));
    fillRoundRect(ctx, padX + innerW - 26, 21.5, 20, 10, 5, c.btnPrimaryBg);

    // Underline tabs
    fillRoundRect(ctx, padX + 3, 44, 24, 3.0, 1.5, withAlpha(c.inkPrimary, 0.72));
    fillRoundRect(ctx, padX + 37, 44, 24, 3.0, 1.5, withAlpha(c.inkPrimary, 0.22));
    ctx.fillStyle = c.hairline;
    ctx.fillRect(padX, 50.5, innerW, 0.9);
    fillRoundRect(ctx, padX + 3, 49.7, 24, 1.6, 0.8, c.inkPrimary);

    // Session row 1 (highlighted on tap)
    const r1Bg = lerpColor(c.surface, c.emeraldSoft, row1Highlight);
    const r1Border = lerpColor(c.subtleBorder, c.emerald, row1Highlight);
    fillRoundRect(ctx, padX, 56, innerW, 19, 6, r1Bg);
    strokeRoundRect(ctx, padX, 56, innerW, 19, 6, r1Border, 0.8);
    fillCircle(ctx, padX + 8.5, 65.5, 2.25, c.emerald);
    fillRoundRect(ctx, padX + 15.5, 63.8, innerW - 23, 3.3, 1.65, withAlpha(c.inkPrimary, 0.55));

    // Session row 2
    fillRoundRect(ctx, padX, 79.5, innerW, 19, 6, c.surface);
    strokeRoundRect(ctx, padX, 79.5, innerW, 19, 6, c.subtleBorder, 0.8);
    fillCircle(ctx, padX + 8.5, 89, 2.25, c.inkTertiary);
    fillRoundRect(ctx, padX + 15.5, 87.3, (innerW - 23) * 0.72, 3.3, 1.65, withAlpha(c.inkPrimary, 0.35));

    drawMiniFloatingNavPill(ctx, padX, navY, innerW, c);
    ctx.restore();
  }

  // Frame 3: Chat screen
  if (s3Alpha > 0.01) {
    ctx.save();
    ctx.globalAlpha = clamp01(s3Alpha);
    ctx.translate(w * s3Dx, 0);
    ctx.fillStyle = c.canvas;
    ctx.fillRect(0, 0, w, h);
    drawMiniStatusBar(ctx, padX, 4, innerW, c);

    // Back chevron '<' + telemetry capsule
    const topY = 15;
    ctx.beginPath();
    ctx.moveTo(padX + 7.5, topY + 3.2);
    ctx.lineTo(padX + 3.8, topY + 7.0);
    ctx.lineTo(padX + 7.5, topY + 10.8);
    ctx.strokeStyle = c.inkPrimary;
    ctx.lineWidth = 1.5;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.stroke();

    const pillW = Math.min(54, innerW - 30);
    const pillX = (w - pillW) / 2;
    fillRoundRect(ctx, pillX, topY + 2.5, pillW, 9, 4.5, c.surface);
    strokeRoundRect(ctx, pillX, topY + 2.5, pillW, 9, 4.5, c.subtleBorder, 0.7);
    fillCircle(ctx, pillX + 6.5, topY + 7.0, 1.75, c.emerald);
    fillRoundRect(
      ctx,
      pillX + 11.5,
      topY + 5.7,
      Math.max(12, pillW - 18),
      2.6,
      1.3,
      withAlpha(c.inkPrimary, 0.45),
    );

    // Chat bubbles
    const streamTop = 44;
    const userW = innerW * 0.60;
    fillRoundRect(ctx, padX + innerW - userW, streamTop, userW, 11, 5.5, c.bubbleUser);
    fillRoundRect(ctx, padX, streamTop + 16, innerW * 0.86, 3.4, 1.7, withAlpha(c.inkPrimary, 0.22));
    fillRoundRect(ctx, padX, streamTop + 23.5, innerW * 0.66, 3.4, 1.7, withAlpha(c.inkPrimary, 0.22));

    const composerY = navY - 3.5 - 14;
    drawMiniComposer(ctx, padX, composerY, innerW, c);
    drawMiniFloatingNavPill(ctx, padX, navY, innerW, c);
    ctx.restore();
  }

  // Emerald tap ripples
  drawMiniTapRipple(ctx, t, 0.14, 0.20, 0.26, w * 0.52, 64, c.emerald);
  drawMiniTapRipple(ctx, t, 0.46, 0.52, 0.58, w * 0.52, 65.5, c.emerald);

  // Bottom home indicator
  drawMiniHomeIndicator(ctx, w, h, c);
}

/**
 * Crisp vector Play / Pause micro icon rendered via Canvas (0 unverified sys.symbol risk).
 */
@Component
struct MiniPlayPauseIcon {
  @Prop @Watch('redraw') isPaused: boolean = false;
  @Prop @Watch('redraw') iconColor: string = '#7A7A7A';

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private ctx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private ready: boolean = false;

  redraw(): void {
    if (!this.ready) {
      return;
    }
    const w = this.ctx.width;
    const h = this.ctx.height;
    if (w <= 0 || h <= 0) {
      return;
    }
    this.ctx.clearRect(0, 0, w, h);
    this.ctx.fillStyle = this.iconColor;
    if (this.isPaused) {
      this.ctx.beginPath();
      this.ctx.moveTo(w * 0.24, h * 0.16);
      this.ctx.lineTo(w * 0.86, h * 0.50);
      this.ctx.lineTo(w * 0.24, h * 0.84);
      this.ctx.closePath();
      this.ctx.fill();
    } else {
      fillRoundRect(this.ctx, w * 0.20, h * 0.18, w * 0.22, h * 0.64, 1.0, this.iconColor);
      fillRoundRect(this.ctx, w * 0.58, h * 0.18, w * 0.22, h * 0.64, 1.0, this.iconColor);
    }
  }

  build() {
    Canvas(this.ctx)
      .width(11)
      .height(11)
      .onReady(() => {
        this.ready = true;
        this.redraw();
      })
  }
}

/**
 * Interactive 60fps dual-mode navigation visual preview picker for the Companion / Settings page.
 * Side-by-side ceramic cards ("抽屉直达" vs "工作台优先") with 136vp live Canvas stages,
 * pause/resume freeze control, miniature floating pill nav bar, and instant mode switching.
 */
@Component
export struct NavModePreviewCards {
  @ObjectLink @Watch('onColorsChanged') colors: WorkBuddyColors;
  @Prop currentMode: HomeNavigationMode = HomeNavigationMode.DRAWER;
  onSelectMode: (mode: HomeNavigationMode) => void = () => {};
  onTryNow: (() => void) | null = null;

  @State private isPaused: boolean = false;
  @State private togglePressed: boolean = false;
  @State private tryPressed: boolean = false;
  @State private leftPressed: boolean = false;
  @State private rightPressed: boolean = false;

  private phase: number = 0;
  private timerId: number = -1;
  private lastTickMs: number = 0;

  private drawerSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private drawerCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.drawerSettings);
  private drawerReady: boolean = false;

  private workspaceSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private workspaceCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.workspaceSettings);
  private workspaceReady: boolean = false;

  aboutToAppear(): void {
    this.startTimer();
  }

  aboutToDisappear(): void {
    this.stopTimer();
  }

  onColorsChanged(): void {
    this.renderStages();
  }

  private startTimer(): void {
    this.stopTimer();
    if (this.isPaused) {
      return;
    }
    this.lastTickMs = Date.now();
    this.timerId = setInterval(() => {
      if (this.isPaused) {
        return;
      }
      const now = Date.now();
      const rawDt = now - this.lastTickMs;
      const dt = rawDt < 0 ? 0 : (rawDt > 100 ? 100 : rawDt);
      this.lastTickMs = now;
      this.phase = (this.phase + dt / ANIM_PERIOD_MS) % 1;
      this.renderStages();
    }, ANIM_TICK_MS);
  }

  private stopTimer(): void {
    if (this.timerId >= 0) {
      clearInterval(this.timerId);
      this.timerId = -1;
    }
  }

  private togglePause(): void {
    this.isPaused = !this.isPaused;
    if (this.isPaused) {
      this.stopTimer();
      this.renderStages();
    } else {
      this.startTimer();
    }
  }

  private renderStages(): void {
    if (this.drawerReady) {
      const dw = this.drawerCtx.width;
      const dh = this.drawerCtx.height;
      if (dw > 1 && dh > 1) {
        drawDrawerStage(this.drawerCtx, dw, dh, this.phase, this.colors);
      }
    }
    if (this.workspaceReady) {
      const ww = this.workspaceCtx.width;
      const wh = this.workspaceCtx.height;
      if (ww > 1 && wh > 1) {
        drawWorkspaceStage(this.workspaceCtx, ww, wh, this.phase, this.colors);
      }
    }
  }

  private isCardSelected(isLeft: boolean): boolean {
    const drawerMode = this.currentMode === HomeNavigationMode.DRAWER;
    return isLeft ? drawerMode : !drawerMode;
  }

  private isCardPressed(isLeft: boolean): boolean {
    return isLeft ? this.leftPressed : this.rightPressed;
  }

  /**
   * Notice all builder args are static constants; dynamic state (currentMode, leftPressed,
   * rightPressed, colors) is read directly off `this` so ArkUI V1 partial update refreshes immediately.
   */
  @Builder
  private OptionCardShell(
    isLeft: boolean,
    title: string,
    isDefault: boolean,
    description: string,
  ) {
    Stack({ alignContent: Alignment.TopEnd }) {
      Column({ space: 8 }) {
        // 136vp miniature phone stage shell
        Stack({ alignContent: Alignment.Center }) {
          if (isLeft) {
            Canvas(this.drawerCtx)
              .width('100%')
              .height('100%')
              .onReady(() => {
                this.drawerReady = true;
                this.renderStages();
              })
              .onAreaChange((_oldArea: Area, _newArea: Area) => {
                this.renderStages();
              })
          } else {
            Canvas(this.workspaceCtx)
              .width('100%')
              .height('100%')
              .onReady(() => {
                this.workspaceReady = true;
                this.renderStages();
              })
              .onAreaChange((_oldArea: Area, _newArea: Area) => {
                this.renderStages();
              })
          }
        }
        .width('100%')
        .height(136)
        .borderRadius(13)
        .clip(true)
        .backgroundColor(this.colors.canvas)
        .border({ width: 1, color: this.colors.subtleBorder })

        // Card title + optional "默认" badge + 2-line description
        Column({ space: 3 }) {
          Row({ space: 5 }) {
            Text(title)
              .fontSize(13.5)
              .fontWeight(600)
              .fontColor(this.colors.inkPrimary)
              .maxLines(1)
              .textOverflow({ overflow: TextOverflow.Ellipsis })
              .constraintSize({ maxWidth: isDefault ? '72%' : '100%' })

            if (isDefault) {
              Text('默认')
                .fontSize(9.5)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.colors.btnPrimaryInk)
                .backgroundColor(this.colors.btnPrimaryBg)
                .borderRadius(WorkBuddyRadii.PILL)
                .padding({ left: 6, right: 6, top: 1.5, bottom: 1.5 })
                .maxLines(1)
            }
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)

          Text(description)
            .fontSize(11)
            .lineHeight(15)
            .fontColor(this.colors.inkSecondary)
            .maxLines(2)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
            .height(31)
            .width('100%')
        }
        .width('100%')
        .padding({ left: 2, right: 2 })
        .alignItems(HorizontalAlign.Start)
      }
      .width('100%')
      .padding({ left: 9, right: 9, top: 9, bottom: 11 })

      // Top-right emerald check circle badge (reactive to this.currentMode)
      Stack({ alignContent: Alignment.Center }) {
        SymbolGlyph($r('sys.symbol.checkmark'))
          .fontSize(11.5)
          .fontColor(['#FFFFFF'])
          .fontWeight(FontWeight.Bold)
      }
      .width(20)
      .height(20)
      .borderRadius(WorkBuddyRadii.PILL)
      .backgroundColor(this.colors.emerald)
      .shadow({
        radius: 6,
        color: withAlpha(this.colors.emerald, 0.42),
        offsetX: 0,
        offsetY: 2,
      })
      .opacity(this.isCardSelected(isLeft) ? 1 : 0)
      .scale({
        x: this.isCardSelected(isLeft) ? 1 : 0.55,
        y: this.isCardSelected(isLeft) ? 1 : 0.55,
      })
      .animation({ duration: 200, curve: Curve.FastOutSlowIn })
      .margin({ top: 6, right: 6 })
      .hitTestBehavior(HitTestMode.None)
    }
    .layoutWeight(1)
    .borderRadius(18)
    .backgroundColor(this.isCardSelected(isLeft) ? this.colors.surface : this.colors.canvas)
    .border({
      width: this.isCardSelected(isLeft) ? 2 : 1.5,
      color: this.isCardSelected(isLeft) ? this.colors.inkPrimary : this.colors.hairline,
    })
    .shadow(
      this.isCardSelected(isLeft)
        ? {
          radius: this.colors.isDark ? 12 : 10,
          color: this.colors.shadowCard,
          offsetX: 0,
          offsetY: 4,
        }
        : { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 },
    )
    .scale({
      x: this.isCardPressed(isLeft) ? 0.985 : 1,
      y: this.isCardPressed(isLeft) ? 0.985 : 1,
    })
    .animation({ duration: 180, curve: Curve.FastOutSlowIn })
    .onTouch((ev: TouchEvent) => {
      if (ev.type === TouchType.Down) {
        if (isLeft) {
          this.leftPressed = true;
        } else {
          this.rightPressed = true;
        }
      } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
        if (isLeft) {
          this.leftPressed = false;
        } else {
          this.rightPressed = false;
        }
      }
    })
    .onClick(() => {
      this.onSelectMode(isLeft ? HomeNavigationMode.DRAWER : HomeNavigationMode.WORKSPACE);
    })
  }

  build() {
    Column({ space: 0 }) {
      // Header row: title + subtitle + play/pause micro-capsule
      Row({ space: 8 }) {
        Column({ space: 2 }) {
          Text('首页与导航方式')
            .fontSize(15)
            .fontWeight(600)
            .fontColor(this.colors.inkPrimary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
          Text('默认抽屉直达 · 随时切换')
            .fontSize(11.5)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        .layoutWeight(1)
        .alignItems(HorizontalAlign.Start)

        Row({ space: 4 }) {
          MiniPlayPauseIcon({
            isPaused: this.isPaused,
            iconColor: this.colors.inkSecondary,
          })
          Text(this.isPaused ? '播放演示' : '暂停演示')
            .fontSize(11)
            .fontWeight(600)
            .fontColor(this.colors.inkSecondary)
            .maxLines(1)
        }
        .padding({ left: 9, right: 9, top: 5.5, bottom: 5.5 })
        .borderRadius(WorkBuddyRadii.PILL)
        .backgroundColor(this.colors.muted)
        .alignItems(VerticalAlign.Center)
        .scale({ x: this.togglePressed ? 0.94 : 1, y: this.togglePressed ? 0.94 : 1 })
        .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
        .onTouch((ev: TouchEvent) => {
          if (ev.type === TouchType.Down) {
            this.togglePressed = true;
          } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
            this.togglePressed = false;
          }
        })
        .onClick(() => {
          this.togglePause();
        })
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      // Side-by-side animated ceramic option cards
      Row({ space: 10 }) {
        this.OptionCardShell(
          true,
          '抽屉直达',
          true,
          '打开即聊天，左滑抽屉秒切项目与会话',
        )
        this.OptionCardShell(
          false,
          '工作台优先',
          false,
          '全局项目态势，逐级进项目详情与对话',
        )
      }
      .width('100%')
      .alignItems(VerticalAlign.Top)
      .margin({ top: 12 })

      // Hairline divider
      Column()
        .width('100%')
        .height(1)
        .backgroundColor(this.colors.hairline)
        .margin({ top: 11, bottom: 10 })

      // Footer status + instant try CTA
      Row({ space: 8 }) {
        Text() {
          Span('当前：')
            .fontColor(this.colors.inkSecondary)
          Span(homeNavModeLabel(this.currentMode))
            .fontColor(this.colors.inkPrimary)
            .fontWeight(600)
          Span(this.currentMode === HomeNavigationMode.DRAWER ? ' · 底栏「对话」直入' : ' · 底栏「工作台」进项目')
            .fontColor(this.colors.inkSecondary)
        }
        .fontSize(11.5)
        .maxLines(1)
        .textOverflow({ overflow: TextOverflow.Ellipsis })
        .layoutWeight(1)

        if (this.onTryNow !== null) {
          Text('立即去首页体验 ›')
            .fontSize(11.5)
            .fontWeight(600)
            .fontColor(this.colors.btnPrimaryInk)
            .backgroundColor(this.colors.btnPrimaryBg)
            .borderRadius(WorkBuddyRadii.PILL)
            .padding({ left: 11, right: 11, top: 6, bottom: 6 })
            .maxLines(1)
            .scale({ x: this.tryPressed ? 0.95 : 1, y: this.tryPressed ? 0.95 : 1 })
            .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
            .onTouch((ev: TouchEvent) => {
              if (ev.type === TouchType.Down) {
                this.tryPressed = true;
              } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
                this.tryPressed = false;
              }
            })
            .onClick(() => {
              if (this.onTryNow !== null) {
                this.onTryNow();
              }
            })
        }
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
    }
    .width('100%')
    .padding({ left: 14, right: 14, top: 15, bottom: 14 })
    .borderRadius(WorkBuddyRadii.CARD_LARGE)
    .backgroundColor(this.colors.surface)
    .border({ width: 1, color: this.colors.cardBorder })
    .shadow(
      this.colors.isDark
        ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
        : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
    )
  }
}
