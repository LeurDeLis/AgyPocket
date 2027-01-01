/**
 * WorkBuddy Ceramic (Light) & Inkstone (Dark) Design System Tokens
 * Pure native HarmonyOS NEXT (ArkTS / ArkUI)
 */

export class WorkBuddyRadii {
  static readonly PAGE_PADDING: number = 16;
  static readonly CARD: number = 20;
  static readonly CARD_LARGE: number = 22;
  static readonly DRAWER_CANVAS: number = 28;
  static readonly COMPOSER: number = 28;
  static readonly COMPOSER_EXPANDED: number = 24;
  static readonly USER_BUBBLE: number = 20;
  static readonly AVATAR: number = 12;
  static readonly SEGMENTED: number = 12;
  static readonly SEGMENTED_ITEM: number = 9;
  static readonly FOLD_BLOCK: number = 14;
  static readonly CODE_BLOCK: number = 16;
  static readonly INPUT: number = 13;
  static readonly SHEET: number = 26;
  static readonly PILL: number = 999;

  // Near-full-width floating ceramic pill nav bar geometry
  static readonly NAV_BAR_HEIGHT: number = 54;
  static readonly NAV_BAR_HORIZONTAL_MARGIN: number = 16;
  static readonly NAV_BAR_BREATHING_GAP: number = 10;
  static readonly NAV_BAR_MIN_BOTTOM: number = 16;
}

export class WorkBuddyMotion {
  static readonly FAST_MS: number = 150;
  static readonly NORMAL_MS: number = 240;
  static readonly SLIDER_MS: number = 260;
  static readonly DRAWER_OPEN_MS: number = 340;
  static readonly DRAWER_CLOSE_MS: number = 280;
  static readonly PULSE_MS: number = 1800;
}

@Observed
export class WorkBuddyColors {
  isDark: boolean = false;

  // Core ceramic / inkstone surfaces
  canvas: string = '#F8F8F8';
  surface: string = '#FFFFFF';
  surfaceNav: string = 'rgba(255, 255, 255, 0.97)';
  bubbleUser: string = '#EAEAEA';
  muted: string = '#F0F0F0';
  mutedStrong: string = '#E5E5E5';
  drawerSelected: string = '#ECECEC';

  // Code block surfaces
  codeBg: string = '#17191E';
  codeHeaderBg: string = '#1F2229';
  codeText: string = '#E5E9F0';

  // Typography & primary ink button
  inkPrimary: string = '#1E1E1E';
  inkSecondary: string = '#7A7A7A';
  inkTertiary: string = '#9B9B9B';
  inkInverse: string = '#FFFFFF';
  btnPrimaryBg: string = '#1E1E1E';
  btnPrimaryInk: string = '#FFFFFF';

  // Hairlines & ceramic borders
  hairline: string = '#EDEDED';
  subtleBorder: string = 'rgba(0, 0, 0, 0.065)';
  cardBorder: string = 'rgba(0, 0, 0, 0.055)';
  floatingControlBorder: string = 'rgba(0, 0, 0, 0.045)';
  composerBorder: string = 'rgba(0, 0, 0, 0.05)';
  sheetBorder: string = 'rgba(0, 0, 0, 0.07)';

  // Accents: Emerald is strictly reserved for live/online/running states
  emerald: string = '#00A885';
  emeraldBright: string = '#03BF98';
  emeraldSoft: string = 'rgba(0, 168, 133, 0.11)';
  linkBlue: string = '#4468B9';
  linkBlueSoft: string = 'rgba(68, 104, 185, 0.11)';
  warnAmber: string = '#D97706';
  warnAmberSoft: string = 'rgba(217, 119, 6, 0.12)';
  dangerRed: string = '#E6595A';
  dangerRedSoft: string = 'rgba(230, 89, 90, 0.12)';
  subagentSlate: string = '#5B708B';
  subagentSlateSoft: string = 'rgba(91, 112, 139, 0.14)';

  // Scrims, shadows & soft-fade curtains
  scrim: string = 'rgba(15, 16, 18, 0.16)';
  scrimModal: string = 'rgba(15, 16, 18, 0.34)';
  shadowControl: string = 'rgba(0, 0, 0, 0.065)';
  shadowCard: string = 'rgba(0, 0, 0, 0.045)';
  shadowNav: string = 'rgba(0, 0, 0, 0.095)';
  shadowDrawer: string = 'rgba(0, 0, 0, 0.09)';
  canvasTransparent: string = 'rgba(248, 248, 248, 0.0)';
  canvasVeilMid: string = 'rgba(248, 248, 248, 0.84)';

  static createLight(): WorkBuddyColors {
    return new WorkBuddyColors();
  }

  static createDark(): WorkBuddyColors {
    const c = new WorkBuddyColors();
    c.isDark = true;

    c.canvas = '#0F1012';
    c.surface = '#1A1B1E';
    c.surfaceNav = 'rgba(26, 27, 30, 0.95)';
    c.bubbleUser = '#26282E';
    c.muted = '#222429';
    c.mutedStrong = '#2C2F36';
    c.drawerSelected = '#222429';

    c.codeBg = '#121418';
    c.codeHeaderBg = '#1A1D23';
    c.codeText = '#E5E9F0';

    c.inkPrimary = '#F2F3F5';
    c.inkSecondary = '#9196A1';
    c.inkTertiary = '#6C717D';
    c.inkInverse = '#141518';
    c.btnPrimaryBg = '#F2F3F5';
    c.btnPrimaryInk = '#141518';

    c.hairline = 'rgba(255, 255, 255, 0.08)';
    c.subtleBorder = 'rgba(255, 255, 255, 0.08)';
    c.cardBorder = 'rgba(255, 255, 255, 0.07)';
    c.floatingControlBorder = 'rgba(255, 255, 255, 0.09)';
    c.composerBorder = 'rgba(255, 255, 255, 0.09)';
    c.sheetBorder = 'rgba(255, 255, 255, 0.10)';

    c.emerald = '#10C89E';
    c.emeraldBright = '#1AD9AD';
    c.emeraldSoft = 'rgba(16, 200, 158, 0.15)';
    c.linkBlue = '#6E95EB';
    c.linkBlueSoft = 'rgba(110, 149, 235, 0.15)';
    c.warnAmber = '#F59E0B';
    c.warnAmberSoft = 'rgba(245, 158, 11, 0.16)';
    c.dangerRed = '#F87171';
    c.dangerRedSoft = 'rgba(248, 113, 113, 0.16)';
    c.subagentSlate = '#8DA2BC';
    c.subagentSlateSoft = 'rgba(141, 162, 188, 0.16)';

    c.scrim = 'rgba(0, 0, 0, 0.38)';
    c.scrimModal = 'rgba(0, 0, 0, 0.56)';
    c.shadowControl = 'rgba(0, 0, 0, 0.42)';
    c.shadowCard = 'rgba(0, 0, 0, 0.34)';
    c.shadowNav = 'rgba(0, 0, 0, 0.52)';
    c.shadowDrawer = 'rgba(0, 0, 0, 0.48)';
    c.canvasTransparent = 'rgba(15, 16, 18, 0.0)';
    c.canvasVeilMid = 'rgba(15, 16, 18, 0.84)';
    return c;
  }
}

export function getWorkBuddyColors(isDark: boolean): WorkBuddyColors {
  return isDark ? WorkBuddyColors.createDark() : WorkBuddyColors.createLight();
}
