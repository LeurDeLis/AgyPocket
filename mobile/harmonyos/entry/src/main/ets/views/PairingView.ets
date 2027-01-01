import { WorkBuddyCircleButton } from '../components/WorkBuddyCommon';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii } from '../theme/WorkBuddyTheme';

const PIN_SLOT_INDICES: number[] = [0, 1, 2, 3, 4, 5];

function drawCanvasRoundRectPath(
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

/**
 * Pure WorkBuddy Ceramic LAN Pairing View (ScanKit QR + Manual LAN IP & 6-slot Ceramic PIN).
 * Stable Phase 2 props signature: { uiState, colors, store }.
 */
@Component
export struct PairingView {
  @ObjectLink uiState: AppUiState;
  @ObjectLink @Watch('onColorsChanged') colors: WorkBuddyColors;
  store: AppStore = AppStore.getInstance();

  @State private serverFocused: boolean = false;
  @State private pinFocused: boolean = false;
  @State private scanPressed: boolean = false;
  @State private connectPressed: boolean = false;

  private emblemSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private emblemCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.emblemSettings);
  private emblemReady: boolean = false;

  private lockSettings: RenderingContextSettings = new RenderingContextSettings(true);
  private lockCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.lockSettings);
  private lockReady: boolean = false;

  onColorsChanged(): void {
    this.drawCompanionEmblem();
    this.drawPadlockIcon();
  }

  /**
   * Minimalist dual-device companion line-art emblem:
   * Desktop monitor outline + overlapping phone body + live emerald connection dot.
   */
  private drawCompanionEmblem(): void {
    if (!this.emblemReady) {
      return;
    }
    const w = this.emblemCtx.width;
    const h = this.emblemCtx.height;
    if (w <= 1 || h <= 1) {
      return;
    }
    const ctx = this.emblemCtx;
    const sx = w / 36;
    const sy = h / 36;

    ctx.clearRect(0, 0, w, h);
    ctx.lineWidth = 2.0 * sx;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.strokeStyle = this.colors.inkPrimary;

    // Desktop display outline
    drawCanvasRoundRectPath(ctx, 5 * sx, 7 * sy, 18 * sx, 14 * sy, 4 * sx);
    ctx.stroke();

    // Overlapping phone body (opaque surface fill cleanly masks back edge)
    drawCanvasRoundRectPath(ctx, 17 * sx, 14 * sy, 14 * sx, 16 * sy, 4 * sx);
    ctx.fillStyle = this.colors.surface;
    ctx.fill();
    ctx.strokeStyle = this.colors.inkPrimary;
    ctx.stroke();

    // Live emerald pulse dot inside phone
    ctx.beginPath();
    ctx.arc(24 * sx, 22 * sy, 2.6 * sx, 0, Math.PI * 2);
    ctx.closePath();
    ctx.fillStyle = this.colors.emerald;
    ctx.fill();
  }

  /**
   * Crisp vector padlock icon for private-LAN security footnote.
   */
  private drawPadlockIcon(): void {
    if (!this.lockReady) {
      return;
    }
    const w = this.lockCtx.width;
    const h = this.lockCtx.height;
    if (w <= 1 || h <= 1) {
      return;
    }
    const ctx = this.lockCtx;
    const s = w / 14;
    ctx.clearRect(0, 0, w, h);
    ctx.strokeStyle = this.colors.inkTertiary;
    ctx.lineWidth = 1.25 * s;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';

    // Shackle arch
    ctx.beginPath();
    ctx.arc(7 * s, 5.2 * s, 2.5 * s, Math.PI, 0, false);
    ctx.stroke();

    // Lock body
    drawCanvasRoundRectPath(ctx, 3.0 * s, 5.8 * s, 8.0 * s, 6.2 * s, 1.8 * s);
    ctx.stroke();
  }

  private getCleanPinDigits(): string {
    return this.uiState.pinInput.replace(/[^0-9]/g, '').slice(0, 6);
  }

  private getSlotDigit(index: number): string {
    const digits = this.getCleanPinDigits();
    return index < digits.length ? digits.charAt(index) : '';
  }

  private isSlotActive(index: number): boolean {
    if (!this.pinFocused) {
      return false;
    }
    const len = this.getCleanPinDigits().length;
    const activeIdx = len >= 6 ? 5 : len;
    return index === activeIdx;
  }

  private getSlotBorderColor(index: number): string {
    if (this.isSlotActive(index)) {
      return this.colors.emerald;
    }
    if (this.getSlotDigit(index).length > 0) {
      return this.colors.isDark ? 'rgba(242, 243, 245, 0.35)' : 'rgba(30, 30, 30, 0.35)';
    }
    return this.colors.hairline;
  }

  private focusPinInput(): void {
    try {
      this.getUIContext().getFocusController().requestFocus('pairing_pin_input');
    } catch (_err) {
      // ignore if focus controller unavailable
    }
  }

  build() {
    Stack({ alignContent: Alignment.TopEnd }) {
      // Centered scrollable pairing column
      Scroll() {
        Column() {
          Column({ space: 0 }) {
            // 1. Minimalist Canvas Dual-Device Companion Line-Art Emblem
            Stack({ alignContent: Alignment.Center }) {
              Canvas(this.emblemCtx)
                .width(36)
                .height(36)
                .onReady(() => {
                  this.emblemReady = true;
                  this.drawCompanionEmblem();
                })
            }
            .width(68)
            .height(68)
            .borderRadius(22)
            .backgroundColor(this.colors.surface)
            .border({
              width: this.colors.isDark ? 1 : 0.5,
              color: this.colors.subtleBorder,
            })
            .shadow({
              radius: this.colors.isDark ? 18 : 16,
              color: this.colors.shadowControl,
              offsetX: 0,
              offsetY: 6,
            })

            // Brand tag pill
            Text('AgyPocket')
              .fontSize(11)
              .fontWeight(600)
              .fontColor(this.colors.inkSecondary)
              .backgroundColor(this.colors.muted)
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 9, right: 9, top: 2.5, bottom: 2.5 })
              .margin({ top: 14 })

            // Main Title & Subtitle
            Text('掌上反重力')
              .fontSize(23)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.colors.inkPrimary)
              .margin({ top: 8 })

            Text('桌面 Antigravity 局域网伴侣 · 扫码或输入 6 位配对码直连')
              .fontSize(13)
              .lineHeight(19)
              .fontColor(this.colors.inkSecondary)
              .textAlign(TextAlign.Center)
              .margin({ top: 6 })

            // 2. Primary Pure Ink-Black Large Pill: "扫码一键配对" (Huawei ScanKit)
            Row({ space: 9 }) {
              SymbolGlyph($r('sys.symbol.qrcode'))
                .fontSize(20)
                .fontColor([this.colors.btnPrimaryInk])
                .fontWeight(FontWeight.Medium)
              Text('扫码一键配对')
                .fontSize(15.5)
                .fontWeight(600)
                .fontColor(this.colors.btnPrimaryInk)
            }
            .width('100%')
            .height(52)
            .margin({ top: 24 })
            .borderRadius(WorkBuddyRadii.PILL)
            .backgroundColor(this.colors.btnPrimaryBg)
            .justifyContent(FlexAlign.Center)
            .alignItems(VerticalAlign.Center)
            .shadow({
              radius: this.colors.isDark ? 18 : 14,
              color: this.colors.shadowControl,
              offsetX: 0,
              offsetY: 5,
            })
            .opacity(this.uiState.isPairing ? 0.55 : 1)
            .scale({
              x: this.scanPressed && !this.uiState.isPairing ? 0.975 : 1,
              y: this.scanPressed && !this.uiState.isPairing ? 0.975 : 1,
            })
            .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
            .onTouch((ev: TouchEvent) => {
              if (this.uiState.isPairing) {
                return;
              }
              if (ev.type === TouchType.Down) {
                this.scanPressed = true;
              } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
                this.scanPressed = false;
              }
            })
            .onClick(() => {
              if (!this.uiState.isPairing) {
                this.store.connectWithQr();
              }
            })

            // 3. Ceramic White Manual LAN Pairing Card
            Column({ space: 0 }) {
              // Subtle divider heading
              Row({ space: 10 }) {
                Column()
                  .layoutWeight(1)
                  .height(1)
                  .backgroundColor(this.colors.hairline)
                Text('或手动局域网配对')
                  .fontSize(11.5)
                  .fontWeight(FontWeight.Medium)
                  .fontColor(this.colors.inkTertiary)
                Column()
                  .layoutWeight(1)
                  .height(1)
                  .backgroundColor(this.colors.hairline)
              }
              .width('100%')
              .alignItems(VerticalAlign.Center)

              // LAN Bridge Address Input (default hint 192.168.x.x:18766)
              Text('局域网桥接地址（仅私网段）')
                .fontSize(12)
                .fontWeight(600)
                .fontColor(this.colors.inkSecondary)
                .width('100%')
                .margin({ top: 14, bottom: 6 })

              Row({ space: 9 }) {
                SymbolGlyph($r('sys.symbol.wifi'))
                  .fontSize(17)
                  .fontColor([this.colors.inkTertiary])
                  .fontWeight(FontWeight.Medium)

                TextInput({ text: this.uiState.serverInput, placeholder: '192.168.x.x:18766' })
                  .layoutWeight(1)
                  .height(44)
                  .padding(0)
                  .backgroundColor(Color.Transparent)
                  .fontSize(14)
                  .fontColor(this.colors.inkPrimary)
                  .placeholderColor(this.colors.inkTertiary)
                  .caretColor(this.colors.emerald)
                  .enabled(!this.uiState.isPairing)
                  .enterKeyType(EnterKeyType.Next)
                  .onFocus(() => {
                    this.serverFocused = true;
                  })
                  .onBlur(() => {
                    this.serverFocused = false;
                  })
                  .onChange((val: string) => {
                    if (val !== this.uiState.serverInput) {
                      this.store.setServerInput(val);
                    }
                  })
                  .onSubmit(() => {
                    this.focusPinInput();
                  })
              }
              .width('100%')
              .height(46)
              .padding({ left: 13, right: 13 })
              .borderRadius(WorkBuddyRadii.INPUT)
              .backgroundColor(this.colors.canvas)
              .border({
                width: this.serverFocused ? 1.3 : 1,
                color: this.serverFocused ? this.colors.inkPrimary : this.colors.hairline,
              })
              .alignItems(VerticalAlign.Center)
              .animation({ duration: 160, curve: Curve.EaseOut })

              // 6-Slot Ceramic PIN Input
              Text('6 位配对码')
                .fontSize(12)
                .fontWeight(600)
                .fontColor(this.colors.inkSecondary)
                .width('100%')
                .margin({ top: 14, bottom: 6 })

              Stack({ alignContent: Alignment.Center }) {
                // Visual 6 ceramic digit slots
                Row({ space: 7 }) {
                  ForEach(
                    PIN_SLOT_INDICES,
                    (slotIdx: number) => {
                      Stack({ alignContent: Alignment.Center }) {
                        if (this.getSlotDigit(slotIdx).length > 0) {
                          Text(this.getSlotDigit(slotIdx))
                            .fontSize(19)
                            .fontWeight(FontWeight.Bold)
                            .fontColor(this.colors.inkPrimary)
                        } else {
                          Column()
                            .width(5)
                            .height(5)
                            .borderRadius(WorkBuddyRadii.PILL)
                            .backgroundColor(
                              this.isSlotActive(slotIdx)
                                ? this.colors.emerald
                                : this.colors.inkTertiary,
                            )
                            .opacity(this.isSlotActive(slotIdx) ? 0.78 : 0.35)
                        }
                      }
                      .layoutWeight(1)
                      .height(46)
                      .borderRadius(12)
                      .backgroundColor(this.colors.canvas)
                      .border({
                        width: this.isSlotActive(slotIdx) ? 1.6 : 1,
                        color: this.getSlotBorderColor(slotIdx),
                      })
                      .animation({ duration: 160, curve: Curve.EaseOut })
                    },
                    (slotIdx: number) => `pin-slot-${slotIdx}`,
                  )
                }
                .width('100%')
                .height(48)
                .alignItems(VerticalAlign.Center)

                // Transparent native TextInput covering all 6 slots for seamless IME, paste & backspace
                TextInput({ text: this.getCleanPinDigits(), placeholder: '' })
                  .id('pairing_pin_input')
                  .width('100%')
                  .height(48)
                  .type(InputType.Number)
                  .maxLength(6)
                  .enterKeyType(EnterKeyType.Done)
                  .enabled(!this.uiState.isPairing)
                  .backgroundColor(Color.Transparent)
                  .fontColor(Color.Transparent)
                  .caretColor(Color.Transparent)
                  .opacity(0.01)
                  .onFocus(() => {
                    this.pinFocused = true;
                  })
                  .onBlur(() => {
                    this.pinFocused = false;
                  })
                  .onChange((val: string) => {
                    const cleaned = val.replace(/[^0-9]/g, '').slice(0, 6);
                    if (cleaned !== this.uiState.pinInput) {
                      this.store.setPinInput(cleaned);
                    }
                  })
                  .onSubmit(() => {
                    this.store.submitPairing();
                  })
              }
              .width('100%')
              .height(48)

              // Error banner
              if (this.uiState.pairingError.trim().length > 0) {
                Row({ space: 7 }) {
                  Stack({ alignContent: Alignment.Center }) {
                    Text('!')
                      .fontSize(10.5)
                      .fontWeight(FontWeight.Bold)
                      .fontColor('#FFFFFF')
                  }
                  .width(15)
                  .height(15)
                  .borderRadius(WorkBuddyRadii.PILL)
                  .backgroundColor(this.colors.dangerRed)
                  .margin({ top: 1 })

                  Text(this.uiState.pairingError)
                    .fontSize(12)
                    .lineHeight(17)
                    .fontColor(this.colors.dangerRed)
                    .layoutWeight(1)
                }
                .width('100%')
                .margin({ top: 12 })
                .padding({ left: 11, right: 11, top: 8, bottom: 8 })
                .borderRadius(11)
                .backgroundColor(this.colors.dangerRedSoft)
                .alignItems(VerticalAlign.Top)
              }

              // Manual Connect Button with loading state
              Row({ space: 8 }) {
                if (this.uiState.isPairing) {
                  LoadingProgress()
                    .width(17)
                    .height(17)
                    .color(this.colors.inkPrimary)
                  Text('正在连接电脑端…')
                    .fontSize(14)
                    .fontWeight(600)
                    .fontColor(this.colors.inkPrimary)
                } else {
                  Text('使用配对码连接')
                    .fontSize(14)
                    .fontWeight(600)
                    .fontColor(this.colors.inkPrimary)
                }
              }
              .width('100%')
              .height(45)
              .margin({ top: 15 })
              .borderRadius(WorkBuddyRadii.INPUT)
              .backgroundColor(this.colors.muted)
              .justifyContent(FlexAlign.Center)
              .alignItems(VerticalAlign.Center)
              .opacity(this.uiState.isPairing ? 0.72 : 1)
              .scale({
                x: this.connectPressed && !this.uiState.isPairing ? 0.98 : 1,
                y: this.connectPressed && !this.uiState.isPairing ? 0.98 : 1,
              })
              .animation({ duration: WorkBuddyMotion.FAST_MS, curve: Curve.EaseOut })
              .onTouch((ev: TouchEvent) => {
                if (this.uiState.isPairing) {
                  return;
                }
                if (ev.type === TouchType.Down) {
                  this.connectPressed = true;
                } else if (ev.type === TouchType.Up || ev.type === TouchType.Cancel) {
                  this.connectPressed = false;
                }
              })
              .onClick(() => {
                if (!this.uiState.isPairing) {
                  this.store.submitPairing();
                }
              })
            }
            .width('100%')
            .margin({ top: 18 })
            .padding({ left: 18, right: 18, top: 18, bottom: 16 })
            .borderRadius(WorkBuddyRadii.CARD_LARGE)
            .backgroundColor(this.colors.surface)
            .border({ width: this.colors.isDark ? 1 : 0.5, color: this.colors.cardBorder })
            .shadow(
              this.colors.isDark
                ? { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 }
                : { radius: 10, color: this.colors.shadowCard, offsetX: 0, offsetY: 2 },
            )

            // 4. Private-LAN Isolation Security Footnote
            Row({ space: 5 }) {
              Canvas(this.lockCtx)
                .width(13)
                .height(13)
                .onReady(() => {
                  this.lockReady = true;
                  this.drawPadlockIcon();
                })
              Text('私网段严格隔离 · 零云端中转 · 单 IP 8 次/分限流')
                .fontSize(11.5)
                .fontColor(this.colors.inkTertiary)
                .textAlign(TextAlign.Center)
            }
            .width('100%')
            .margin({ top: 22 })
            .justifyContent(FlexAlign.Center)
            .alignItems(VerticalAlign.Center)
          }
          .width('100%')
          .constraintSize({ maxWidth: 380 })
          .alignItems(HorizontalAlign.Center)
        }
        .width('100%')
        .constraintSize({ minHeight: '100%' })
        .justifyContent(FlexAlign.Center)
        .alignItems(HorizontalAlign.Center)
        .padding({
          left: 20,
          right: 20,
          top: this.uiState.statusBarHeightVp + 56,
          bottom: Math.max(24, this.uiState.navIndicatorHeightVp + 18) + this.uiState.keyboardHeightVp,
        })
      }
      .width('100%')
      .height('100%')
      .scrollBar(BarState.Off)
      .edgeEffect(EdgeEffect.Spring)

      // Top-right floating ceramic light/dark theme toggle circle button
      Column() {
        WorkBuddyCircleButton({
          colors: this.colors,
          symbolRes: this.colors.isDark ? $r('sys.symbol.sun_max') : $r('sys.symbol.moon'),
          btnSize: 40,
          iconSize: 18,
          onAction: () => {
            this.store.toggleTheme();
          },
        })
      }
      .padding({
        top: this.uiState.statusBarHeightVp + 10,
        right: 16,
      })
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
  }
}
