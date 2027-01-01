import {
  WorkBuddyFloatingNavBar,
  WorkBuddyQueueSheet,
  WorkBuddyTaskCompletedBanner,
} from '../components/WorkBuddyCommon';
import { AppDestination, MainTab, MediaAttachment } from '../model/Models';
import { AppStore, AppUiState } from '../state/AppStore';
import { WorkBuddyColors, WorkBuddyMotion, WorkBuddyRadii, getWorkBuddyColors } from '../theme/WorkBuddyTheme';
import { ChatView } from '../views/ChatView';
import { HomeWorkspaceView } from '../views/HomeWorkspaceView';
import { PairingView } from '../views/PairingView';
import { ProjectDetailView } from '../views/ProjectDetailView';
import { SettingsView } from '../views/SettingsView';
import { UsageMonitorView } from '../views/UsageMonitorView';
import { WorkBuddyDrawerView } from '../views/WorkBuddyDrawerView';

@Entry
@Component
struct Index {
  private store: AppStore = AppStore.getInstance();
  private unsubscribe: (() => void) | null = null;

  @State uiState: AppUiState = AppStore.getInstance().getState();
  @State colors: WorkBuddyColors = getWorkBuddyColors(AppStore.getInstance().getState().isDarkTheme());

  // 82%-width WorkBuddy right-push card side drawer geometry & drag gesture state
  @State private viewportWidth: number = 390;
  @State private drawerProgress: number = 0;
  @State private isDraggingDrawer: boolean = false;
  private dragStartProgress: number = 0;
  private lastDragOffsetX: number = 0;

  aboutToAppear(): void {
    this.applyState(this.store.getState());
    this.unsubscribe = this.store.subscribe((next: AppUiState) => {
      this.applyState(next);
    });
  }

  aboutToDisappear(): void {
    if (this.unsubscribe !== null) {
      this.unsubscribe();
      this.unsubscribe = null;
    }
  }

  onBackPress(): boolean {
    return this.store.handleBackPress();
  }

  private applyState(next: AppUiState): void {
    const prevDrawerOpen = this.uiState.isDrawerOpen;
    const prevDark = this.colors.isDark;
    const nextDark = next.isDarkTheme();
    this.uiState = next;
    if (prevDark !== nextDark) {
      this.colors = getWorkBuddyColors(nextDark);
    }

    const shouldBeOpen =
      next.destination === AppDestination.HOME && next.isDrawerMode() && next.isDrawerOpen;
    if (!this.isDraggingDrawer && (shouldBeOpen !== prevDrawerOpen || (!shouldBeOpen && this.drawerProgress > 0))) {
      this.animateDrawerTo(shouldBeOpen ? 1 : 0);
    }
  }

  private animateDrawerTo(target: number): void {
    try {
      this.getUIContext().animateTo(
        {
          duration: target > 0.5 ? WorkBuddyMotion.DRAWER_OPEN_MS : WorkBuddyMotion.DRAWER_CLOSE_MS,
          curve: Curve.FastOutSlowIn,
        },
        () => {
          this.drawerProgress = target;
        },
      );
    } catch (_err) {
      this.drawerProgress = target;
    }
  }

  private getDrawerWidthVp(): number {
    return Math.max(260, Math.min(360, this.viewportWidth * 0.82));
  }

  private isDrawerHostVisible(): boolean {
    return this.drawerProgress > 0.01 || this.uiState.isDrawerOpen || this.isDraggingDrawer;
  }

  @Builder
  private MainTabsContent() {
    Stack({ alignContent: Alignment.Bottom }) {
      Column() {
        if (this.uiState.activeTab === MainTab.MESSAGES) {
          if (this.uiState.isDrawerMode()) {
            ChatView({
              uiState: this.uiState,
              colors: this.colors,
              store: this.store,
              isEmbeddedInHomeTab: true,
            })
          } else {
            HomeWorkspaceView({
              uiState: this.uiState,
              colors: this.colors,
              store: this.store,
            })
          }
        } else if (this.uiState.activeTab === MainTab.MONITOR) {
          UsageMonitorView({
            uiState: this.uiState,
            colors: this.colors,
            store: this.store,
          })
        } else {
          SettingsView({
            uiState: this.uiState,
            colors: this.colors,
            store: this.store,
          })
        }
      }
      .width('100%')
      .height('100%')

      if (this.uiState.shouldShowFloatingNavBar()) {
        WorkBuddyFloatingNavBar({
          colors: this.colors,
          activeTab: this.uiState.activeTab,
          navigationMode: this.uiState.getHomeNavigationMode(),
          hasRunningConversation: this.uiState.hasRunningConversation(),
          bottomOffsetVp: this.uiState.getFloatingNavBottomOffsetVp(),
          includeBottomVeil: true,
          onSelectTab: (tab: MainTab) => {
            this.store.selectTab(tab);
          },
        })
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
  }

  @Builder
  private DrawerHostContent() {
    Stack({ alignContent: Alignment.Start }) {
      // Underlying 82%-width WorkBuddy card drawer layer
      if (this.uiState.isDrawerMode() && this.isDrawerHostVisible()) {
        Column() {
          WorkBuddyDrawerView({
            uiState: this.uiState,
            colors: this.colors,
            store: this.store,
          })
        }
        .width(this.getDrawerWidthVp())
        .height('100%')
        .translate({ x: -18 * (1 - this.drawerProgress), y: 0 })
        .opacity(0.35 + 0.65 * this.drawerProgress)
      }

      // Main right-pushed, scaled (0.96), rounded (28vp) card canvas
      Stack({ alignContent: Alignment.TopStart }) {
        this.MainTabsContent()

        // Light mist scrim over pushed main canvas: tap or swipe left to close
        if (this.uiState.isDrawerMode() && this.drawerProgress > 0.01) {
          Column()
            .width('100%')
            .height('100%')
            .backgroundColor(this.colors.scrim)
            .opacity(this.drawerProgress)
            .onClick(() => {
              this.store.closeDrawer();
            })
            .gesture(
              PanGesture({ direction: PanDirection.Horizontal, distance: 6 })
                .onActionStart(() => {
                  this.isDraggingDrawer = true;
                  this.dragStartProgress = this.drawerProgress;
                  this.lastDragOffsetX = 0;
                })
                .onActionUpdate((ev: GestureEvent) => {
                  const dw = this.getDrawerWidthVp();
                  this.lastDragOffsetX = ev.offsetX;
                  const nextP = this.dragStartProgress + ev.offsetX / dw;
                  this.drawerProgress = Math.max(0, Math.min(1, nextP));
                })
                .onActionEnd(() => {
                  const shouldOpen = this.lastDragOffsetX > 24 ||
                    (this.lastDragOffsetX >= -24 && this.drawerProgress >= 0.36);
                  this.isDraggingDrawer = false;
                  this.animateDrawerTo(shouldOpen ? 1 : 0);
                  if (shouldOpen) {
                    this.store.openDrawer();
                  } else {
                    this.store.closeDrawer();
                  }
                })
                .onActionCancel(() => {
                  this.isDraggingDrawer = false;
                  this.animateDrawerTo(this.uiState.isDrawerOpen ? 1 : 0);
                }),
            )
        }

        // Left-edge drag strip to smoothly pull open the side drawer on Tab 0 in drawer mode
        if (
          this.uiState.isDrawerMode() &&
          this.uiState.activeTab === MainTab.MESSAGES &&
          this.drawerProgress <= 0.01
        ) {
          Column()
            .width(22)
            .height('65%')
            .margin({ top: this.uiState.statusBarHeightVp + 72 })
            .backgroundColor(Color.Transparent)
            .gesture(
              PanGesture({ direction: PanDirection.Right, distance: 8 })
                .onActionStart(() => {
                  this.isDraggingDrawer = true;
                  this.dragStartProgress = 0;
                  this.lastDragOffsetX = 0;
                })
                .onActionUpdate((ev: GestureEvent) => {
                  const dw = this.getDrawerWidthVp();
                  this.lastDragOffsetX = ev.offsetX;
                  const nextP = ev.offsetX / dw;
                  this.drawerProgress = Math.max(0, Math.min(1, nextP));
                })
                .onActionEnd(() => {
                  const shouldOpen = this.lastDragOffsetX > 36 || this.drawerProgress >= 0.28;
                  this.isDraggingDrawer = false;
                  this.animateDrawerTo(shouldOpen ? 1 : 0);
                  if (shouldOpen) {
                    this.store.openDrawer();
                  } else {
                    this.store.closeDrawer();
                  }
                })
                .onActionCancel(() => {
                  this.isDraggingDrawer = false;
                  this.animateDrawerTo(0);
                }),
            )
        }
      }
      .width('100%')
      .height('100%')
      .borderRadius(WorkBuddyRadii.DRAWER_CANVAS * this.drawerProgress)
      .clip(this.drawerProgress > 0.01)
      .translate({ x: this.getDrawerWidthVp() * this.drawerProgress, y: 0 })
      .scale({
        x: 1 - 0.04 * this.drawerProgress,
        y: 1 - 0.04 * this.drawerProgress,
        centerX: 0,
        centerY: '50%',
      })
      .shadow(
        this.drawerProgress > 0.01
          ? {
            radius: 30 * this.drawerProgress,
            color: this.colors.shadowDrawer,
            offsetX: -10 * this.drawerProgress,
            offsetY: 0,
          }
          : { radius: 0, color: Color.Transparent, offsetX: 0, offsetY: 0 },
      )
      .border(
        this.colors.isDark && this.drawerProgress > 0.01
          ? { width: 1, color: 'rgba(255, 255, 255, 0.08)' }
          : { width: 0, color: Color.Transparent },
      )
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
  }

  @Builder
  private ImageViewerOverlay() {
    if (this.uiState.imageViewer !== null && this.uiState.imageViewer.images.length > 0) {
      Stack({ alignContent: Alignment.Top }) {
        Column()
          .width('100%')
          .height('100%')
          .backgroundColor('#F2090A0D')
          .onClick(() => {
            this.store.closeImageViewer();
          })

        Column() {
          // Top controls
          Row({ space: 10 }) {
            Text(
              `${this.uiState.imageViewer.initialIndex + 1} / ${this.uiState.imageViewer.images.length}`,
            )
              .fontSize(13)
              .fontWeight(FontWeight.Medium)
              .fontColor('#F2F3F5')
              .layoutWeight(1)

            Text(this.uiState.isSavingImage ? '保存中…' : '保存到图库')
              .fontSize(12.5)
              .fontWeight(600)
              .fontColor('#141518')
              .backgroundColor('#F2F3F5')
              .borderRadius(WorkBuddyRadii.PILL)
              .padding({ left: 12, right: 12, top: 6, bottom: 6 })
              .onClick(() => {
                if (this.uiState.imageViewer !== null) {
                  const idx = this.uiState.imageViewer.initialIndex;
                  const target: MediaAttachment = this.uiState.imageViewer.images[idx];
                  this.store.saveAttachmentToGallery(target);
                }
              })

            Stack({ alignContent: Alignment.Center }) {
              SymbolGlyph($r('sys.symbol.xmark'))
                .fontSize(15)
                .fontColor(['#F2F3F5'])
            }
            .width(34)
            .height(34)
            .borderRadius(WorkBuddyRadii.PILL)
            .backgroundColor('rgba(255, 255, 255, 0.16)')
            .onClick(() => {
              this.store.closeImageViewer();
            })
          }
          .width('100%')
          .padding({
            left: 16,
            right: 16,
            top: this.uiState.statusBarHeightVp + 10,
            bottom: 10,
          })

          // Center image preview
          Stack({ alignContent: Alignment.Center }) {
            if (
              this.store.getCachedMediaUri(
                this.uiState.imageViewer.images[this.uiState.imageViewer.initialIndex].id,
              ).length > 0
            ) {
              Image(
                this.store.getCachedMediaUri(
                  this.uiState.imageViewer.images[this.uiState.imageViewer.initialIndex].id,
                ),
              )
                .width('100%')
                .height('100%')
                .objectFit(ImageFit.Contain)
            } else {
              Text('图片加载中…')
                .fontSize(13)
                .fontColor('#9196A1')
            }
          }
          .layoutWeight(1)
          .width('100%')
          .padding(16)
        }
        .width('100%')
        .height('100%')
      }
      .width('100%')
      .height('100%')
    }
  }

  build() {
    Stack({ alignContent: Alignment.Top }) {
      // Main destination router
      if (this.uiState.destination === AppDestination.PAIRING) {
        PairingView({
          uiState: this.uiState,
          colors: this.colors,
          store: this.store,
        })
      } else if (this.uiState.destination === AppDestination.PROJECT_DETAIL) {
        ProjectDetailView({
          uiState: this.uiState,
          colors: this.colors,
          store: this.store,
        })
      } else if (this.uiState.destination === AppDestination.CHAT) {
        ChatView({
          uiState: this.uiState,
          colors: this.colors,
          store: this.store,
          isEmbeddedInHomeTab: false,
        })
      } else {
        this.DrawerHostContent()
      }

      // Global read-only Delivery Queue & Safety Bottom Sheet
      if (this.uiState.showQueueSheet) {
        WorkBuddyQueueSheet({
          colors: this.colors,
          uiState: this.uiState,
          onRefresh: () => {
            this.store.fetchQueue(false);
          },
          onDismiss: () => {
            this.store.closeQueueSheet();
          },
        })
      }

      // Global Full-screen Authenticated Image Viewer Overlay
      this.ImageViewerOverlay()

      // Top Floating Light/Dark Adaptive Task-Completed Notification Banner
      if (this.uiState.activeTaskBanner !== null) {
        Column() {
          WorkBuddyTaskCompletedBanner({
            colors: this.colors,
            banner: this.uiState.activeTaskBanner,
            onOpen: () => {
              this.store.openTaskBannerConversation();
            },
            onDismiss: () => {
              this.store.dismissTaskBanner();
            },
          })
        }
        .width('100%')
        .padding({
          left: 12,
          right: 12,
          top: this.uiState.statusBarHeightVp + 8,
        })
      }

      // Bottom Ceramic Toast Snackbar
      if (this.uiState.toastMessage.length > 0) {
        Column() {
          Text(this.uiState.toastMessage)
            .fontSize(13)
            .fontWeight(FontWeight.Medium)
            .fontColor(this.colors.btnPrimaryInk)
            .backgroundColor(this.colors.btnPrimaryBg)
            .borderRadius(16)
            .padding({ left: 16, right: 16, top: 10, bottom: 10 })
            .shadow({
              radius: 14,
              color: this.colors.shadowNav,
              offsetX: 0,
              offsetY: 4,
            })
            .onClick(() => {
              this.store.clearToast();
            })
        }
        .width('100%')
        .height('100%')
        .justifyContent(FlexAlign.End)
        .alignItems(HorizontalAlign.Center)
        .padding({
          left: 20,
          right: 20,
          bottom: this.uiState.shouldShowFloatingNavBar()
            ? this.uiState.getNavBarClearanceVp() + 8
            : Math.max(24, this.uiState.navIndicatorHeightVp + 16),
        })
        .hitTestBehavior(HitTestMode.Transparent)
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.colors.canvas)
    .onAreaChange((_oldArea: Area, newArea: Area) => {
      const w = Number(newArea.width);
      if (!isNaN(w) && w > 0) {
        this.viewportWidth = w;
      }
    })
  }
}
