package com.bramsgboard.mod;

import android.animation.TimeInterpolator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsSeekBar;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Unified Apple Human Interface Guidelines (iOS 17/18 Settings) Hub for GBrams.
 * Full Android 15/16 edge-to-edge WindowInsets safe-area support, cached 4-tab view deck,
 * 120Hz spring/cubic-bezier transitions, interactive horizontal tab swipe, and Sticky Top Live 3D Dock.
 */
public class BramsSettingsActivity extends Activity {
    private static final int MATCH = -1;
    private static final int WRAP = -2;
    private static final int DOCK_MARGIN_DP = 6;
    /** Room under the last card so it can scroll clear of the dock. */
    private static final int DOCK_SPACE_DP = 82;
    private static final int TAB_COUNT = AppleHigUi.TAB_LABELS.length;
    public static final int REQ_EXPORT_BACKUP = 9401;
    public static final int REQ_IMPORT_BACKUP = 9402;
    public static final int REQ_PICK_MINE_PHOTO = 9403;

    private static TimeInterpolator sHigCurve;

    public interface SubPageBuilder {
        void populate(BramsSettingsActivity act, LinearLayout host);
    }

    public AppleHigUi.HigPalette hig;
    public boolean dark;
    public float dp;
    public int bg;
    public int fg;
    public int sub;
    public int fill;
    public int cardFill;
    public int accent;
    public SharedPreferences sp;

    private LinearLayout screenRoot;
    private LinearLayout headerSafeWrap;
    private LinearLayout rootNavHeader;
    private LinearLayout subNavHeader;
    private TextView subPageTitle;

    private LinearLayout testBarWrap;
    private EditText testEdit;
    private TextView testToggleBtn;
    private boolean testBarOpen = false;

    private EditText appSearchEdit;
    private TextView appSearchClearBtn;
    private TextView appSearchCancelBtn;
    private boolean searchActive = false;
    private boolean suppressSearchWatcher = false;

    private Object mBackCallbackObj;
    private boolean mBackCallbackRegistered = false;

    // Sub-page left-edge interactive pop gesture state
    private int edgeSwipePtrId = -1;
    private float edgeDownX;
    private float edgeDownY;
    private boolean edgeSwipeDragging = false;
    private boolean edgeSwipeTriggered = false;

    // Main-tab horizontal swipe gesture state
    private int touchSlopPx = 24;
    private int tabSwipePtrId = -1;
    private float tabSwipeDownX;
    private float tabSwipeDownY;
    private boolean tabSwipeBlocked = false;
    private boolean tabSwipeDragging = false;
    private VelocityTracker velocityTracker;
    private final Rect hitRect = new Rect();
    private final int[] tabBarPos = new int[2];

    /** Sticky dock above ScrollView so Live 3D Keyboard Preview stays pinned while scrolling 236 themes. */
    public LinearLayout stickyTopHost;
    private final LinearLayout[] tabStickyPanels = new LinearLayout[TAB_COUNT];
    private LinearLayout subPageStickyPanel;
    private LinearLayout activeStickyTarget;

    private FrameLayout scrollBackdropFrame;
    private LiquidThemesUi.LiquidBlobBackdrop liquidBackdrop;
    private boolean liquidBackdropWanted = false;
    private ScrollView mainScroll;
    private LinearLayout scrollInner;
    private LinearLayout setupBannerHost;
    public LinearLayout contentHost;

    private final LinearLayout[] tabPanels = new LinearLayout[TAB_COUNT];
    private final Runnable[] tabRefreshers = new Runnable[TAB_COUNT];
    private final boolean[] tabBuilt = new boolean[TAB_COUNT];
    private final int[] tabScrollY = new int[TAB_COUNT];
    private LinearLayout subPageHost;
    private LinearLayout searchHost;

    private AppleHigUi.GlassDock tabBarWrap;

    private static final class SubPageSnapshot {
        final String backTitle;
        final String title;
        final SubPageBuilder builder;
        final int scrollY;

        SubPageSnapshot(String backTitle, String title, SubPageBuilder builder, int scrollY) {
            this.backTitle = backTitle;
            this.title = title;
            this.builder = builder;
            this.scrollY = scrollY;
        }
    }

    private final java.util.ArrayDeque<SubPageSnapshot> subPageStack =
            new java.util.ArrayDeque<SubPageSnapshot>(4);
    private String currentSubBackTitle;
    private String currentSubTitle;
    private SubPageBuilder currentSubBuilder;

    private int currentTab = 0;
    private boolean inSubPage = false;
    private int savedMainScrollY = 0;
    private boolean imeVisible = false;
    private int fallbackStatusBarPx = 0;
    private long lastBannerSyncUptimeMs = 0L;

    private static TimeInterpolator higCurve() {
        if (sHigCurve == null) {
            if (Build.VERSION.SDK_INT >= 21) {
                sHigCurve = new PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f);
            } else {
                sHigCurve = new DecelerateInterpolator(1.8f);
            }
        }
        return sHigCurve;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        BramsThemes.deferThumbWorker(280L);
        BramsThemes.ensurePrefs(this);
        BramsThemes.onSystemConfigChanged(this, getResources() != null ? getResources().getConfiguration() : null);
        BramsEffects.ensurePrefs(this);

        hig = AppleHigUi.HigPalette.fromContext(this);
        dp = hig.dp;
        dark = hig.dark;
        sp = BramsPrefs.get(this);
        fallbackStatusBarPx = AppleHigUi.resolveResourceStatusBarHeightPx(this);
        ViewConfiguration vc = ViewConfiguration.get(this);
        touchSlopPx = vc != null ? Math.max(12, vc.getScaledTouchSlop()) : Math.max(12, Math.round(8f * dp));

        bg = hig.bg;
        fg = hig.label;
        sub = hig.secondaryLabel;
        fill = hig.tertiary;
        cardFill = hig.card;
        accent = hig.blue;

        configureSystemBars();

        screenRoot = new LinearLayout(this);
        screenRoot.setOrientation(LinearLayout.VERTICAL);
        screenRoot.setPadding(0, 0, 0, px(DOCK_SPACE_DP));
        // The backdrop belongs to the window, so it also runs behind the system bars.
        getWindow().setBackgroundDrawable(new GBramsGlass.Backdrop(hig));

        // 1. Safe-area Header Wrapper (protects Large Title & Back bar from status bar + camera cutout)
        headerSafeWrap = new LinearLayout(this);
        headerSafeWrap.setOrientation(LinearLayout.VERTICAL);
        int initTopInset = AppleHigUi.computeHeaderTopInsetPx(
                0, 0, fallbackStatusBarPx, isActivityInMultiWindow(), dp);
        headerSafeWrap.setPadding(0, initTopInset, 0, 0);

        rootNavHeader = buildRootHeader();
        headerSafeWrap.addView(rootNavHeader, new LinearLayout.LayoutParams(MATCH, WRAP));

        subNavHeader = buildSubPageHeader();
        subNavHeader.setVisibility(View.GONE);
        headerSafeWrap.addView(subNavHeader, new LinearLayout.LayoutParams(MATCH, WRAP));

        screenRoot.addView(headerSafeWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        // 2. Collapsible iOS Spotlight-style Live Keyboard Test Input
        testBarWrap = buildTestInputDrawer();
        testBarWrap.setVisibility(View.GONE);
        screenRoot.addView(testBarWrap, new LinearLayout.LayoutParams(MATCH, WRAP));

        // 3. Pinned Top Dock (outside ScrollView — per-tab & subpage slots avoid teardown/re-inflate!)
        stickyTopHost = new LinearLayout(this);
        stickyTopHost.setOrientation(LinearLayout.VERTICAL);
        stickyTopHost.setVisibility(View.GONE);
        for (int i = 0; i < TAB_COUNT; i++) {
            LinearLayout slot = new LinearLayout(this);
            slot.setOrientation(LinearLayout.VERTICAL);
            slot.setVisibility(View.GONE);
            tabStickyPanels[i] = slot;
            stickyTopHost.addView(slot, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        subPageStickyPanel = new LinearLayout(this);
        subPageStickyPanel.setOrientation(LinearLayout.VERTICAL);
        subPageStickyPanel.setVisibility(View.GONE);
        stickyTopHost.addView(subPageStickyPanel, new LinearLayout.LayoutParams(MATCH, WRAP));
        screenRoot.addView(stickyTopHost, new LinearLayout.LayoutParams(MATCH, WRAP));

        // 4. Main Inset Grouped Scroll Area (LiquidBlobBackdrop is lazily created only when needed)
        scrollBackdropFrame = new FrameLayout(this);

        mainScroll = new ScrollView(this);
        mainScroll.setFillViewport(true);
        mainScroll.setVerticalScrollBarEnabled(false);
        mainScroll.setVerticalFadingEdgeEnabled(true);
        mainScroll.setFadingEdgeLength(px(26));

        scrollInner = new LinearLayout(this);
        scrollInner.setOrientation(LinearLayout.VERTICAL);
        scrollInner.setFocusable(true);
        scrollInner.setFocusableInTouchMode(true);
        scrollInner.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        int side = px(16);
        scrollInner.setPadding(side, px(4), side, px(28));

        setupBannerHost = new LinearLayout(this);
        setupBannerHost.setOrientation(LinearLayout.VERTICAL);
        scrollInner.addView(setupBannerHost, new LinearLayout.LayoutParams(MATCH, WRAP));

        contentHost = new LinearLayout(this);
        contentHost.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < TAB_COUNT; i++) {
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setVisibility(View.GONE);
            tabPanels[i] = panel;
            contentHost.addView(panel, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        subPageHost = new LinearLayout(this);
        subPageHost.setOrientation(LinearLayout.VERTICAL);
        subPageHost.setVisibility(View.GONE);
        contentHost.addView(subPageHost, new LinearLayout.LayoutParams(MATCH, WRAP));

        searchHost = new LinearLayout(this);
        searchHost.setOrientation(LinearLayout.VERTICAL);
        searchHost.setVisibility(View.GONE);
        contentHost.addView(searchHost, new LinearLayout.LayoutParams(MATCH, WRAP));

        scrollInner.addView(contentHost, new LinearLayout.LayoutParams(MATCH, WRAP));
        mainScroll.addView(scrollInner, new FrameLayout.LayoutParams(MATCH, WRAP));
        scrollBackdropFrame.addView(mainScroll, new FrameLayout.LayoutParams(MATCH, MATCH));
        screenRoot.addView(scrollBackdropFrame, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        // 5. Floating dock above everything, so a tall preview on a short screen cannot push it out (margins follow the gesture pill / 3-button nav bar)
        tabBarWrap = buildBottomTabBar();
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM);
        dockLp.setMargins(px(DOCK_MARGIN_DP), 0, px(DOCK_MARGIN_DP), px(DOCK_MARGIN_DP));
        FrameLayout window = new FrameLayout(this);
        window.addView(screenRoot, new FrameLayout.LayoutParams(MATCH, MATCH));
        window.addView(tabBarWrap, dockLp);

        installWindowInsetsHandling(screenRoot);
        setContentView(window);
        window.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                GBramsGlass.sync();
                return true;
            }
        });

        int startTab = resolveTabFromIntent(getIntent());
        switchToTabInternal(startTab, false, 0);
        applyOpenRouteFromIntent(getIntent());

        // Defer SmartEngine warmup, SoundPool warmup & GitHub OTA check past the first rendered frame
        final Intent launchIntent = getIntent();
        if (!GBramsUpdater.handleInstallStatusIntent(this, launchIntent)) {
            screenRoot.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        GBramsSmartEngine.ensureInitializedAsync(BramsSettingsActivity.this);
                        BramsSound.warmUp(BramsSettingsActivity.this);
                        GBramsUpdater.prepareFromIntent(launchIntent);
                        GBramsUpdater.checkOnAppOpen(BramsSettingsActivity.this);
                        GBramsUpdater.askNotificationsOnce(BramsSettingsActivity.this);
                    }
                }
            }, 220L);
        } else {
            screenRoot.post(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        GBramsSmartEngine.ensureInitializedAsync(BramsSettingsActivity.this);
                        BramsSound.warmUp(BramsSettingsActivity.this);
                    }
                }
            });
        }
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (screenRoot != null) {
            screenRoot.requestApplyInsets();
        }
    }

    private boolean isActivityInMultiWindow() {
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                return isInMultiWindowMode();
            } catch (Throwable ignore) {}
        }
        return false;
    }

    private void configureSystemBars() {
        Window win = getWindow();
        if (win == null) return;
        win.setStatusBarColor(0);
        win.setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                WindowInsetsController wic = win.getInsetsController();
                if (wic != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    wic.setSystemBarsAppearance(dark ? 0 : mask, mask);
                }
            } catch (Throwable ignore) {}
        }
        View decor = win.getDecorView();
        if (decor != null && Build.VERSION.SDK_INT >= 23) {
            int vis = decor.getSystemUiVisibility();
            if (!dark) {
                vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) vis |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            } else {
                vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) vis &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(vis);
        }
    }

    private int activeStickyChildCount() {
        if (inSubPage) {
            return subPageStickyPanel != null ? subPageStickyPanel.getChildCount() : 0;
        }
        if (searchActive) {
            return 0;
        }
        LinearLayout slot = tabStickyPanels[currentTab];
        return slot != null ? slot.getChildCount() : 0;
    }

    private void syncStickyVisibility() {
        if (stickyTopHost == null) return;
        for (int i = 0; i < TAB_COUNT; i++) {
            LinearLayout slot = tabStickyPanels[i];
            if (slot != null) {
                boolean showSlot = !inSubPage && !searchActive && i == currentTab && slot.getChildCount() > 0;
                slot.setVisibility(showSlot ? View.VISIBLE : View.GONE);
                toggleCanvasInTree(slot, showSlot);
            }
        }
        if (subPageStickyPanel != null) {
            boolean showSub = inSubPage && !searchActive && subPageStickyPanel.getChildCount() > 0;
            subPageStickyPanel.setVisibility(showSub ? View.VISIBLE : View.GONE);
            toggleCanvasInTree(subPageStickyPanel, showSub);
        }
        boolean showDock = !searchActive && AppleHigUi.shouldShowStickyTop(activeStickyChildCount(), imeVisible);
        stickyTopHost.setVisibility(showDock ? View.VISIBLE : View.GONE);
    }

    private void installWindowInsetsHandling(final View root) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                if (insets == null) return insets;
                int sysTop = 0;
                int cutoutTop = 0;
                int navBottom = 0;
                int imeBottom = 0;
                int sideLeft = 0;
                int sideRight = 0;

                if (Build.VERSION.SDK_INT >= 30) {
                    Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                    Insets cut = insets.getInsets(WindowInsets.Type.displayCutout());
                    Insets ime = insets.getInsets(WindowInsets.Type.ime());
                    sysTop = sys.top;
                    cutoutTop = cut.top;
                    navBottom = sys.bottom;
                    imeBottom = ime.bottom;
                    sideLeft = Math.max(sys.left, cut.left);
                    sideRight = Math.max(sys.right, cut.right);
                } else {
                    sysTop = insets.getSystemWindowInsetTop();
                    navBottom = insets.getSystemWindowInsetBottom();
                    sideLeft = insets.getSystemWindowInsetLeft();
                    sideRight = insets.getSystemWindowInsetRight();
                    if (Build.VERSION.SDK_INT >= 28) {
                        DisplayCutout dc = insets.getDisplayCutout();
                        if (dc != null) {
                            cutoutTop = dc.getSafeInsetTop();
                            sideLeft = Math.max(sideLeft, dc.getSafeInsetLeft());
                            sideRight = Math.max(sideRight, dc.getSafeInsetRight());
                        }
                    }
                    if (navBottom > Math.round(96f * dp)) {
                        imeBottom = navBottom;
                        navBottom = 0;
                    }
                }

                int topSafe = AppleHigUi.computeHeaderTopInsetPx(
                        sysTop, cutoutTop, fallbackStatusBarPx, isActivityInMultiWindow(), dp);
                int effectiveImeBottom = imeBottom;
                if (Build.VERSION.SDK_INT >= 30 && effectiveImeBottom == 0) {
                    try {
                        WindowInsets rootWi = v.getRootWindowInsets();
                        if (rootWi != null) {
                            effectiveImeBottom = rootWi.getInsets(WindowInsets.Type.ime()).bottom;
                        }
                    } catch (Throwable ignore) {}
                }
                boolean nowIme = AppleHigUi.isImeInsetOpen(effectiveImeBottom, navBottom, dp);
                boolean keepBackdrop = AppleHigUi.shouldKeepBackdropBehindIme(
                        nowIme, liquidBackdrop != null && liquidBackdrop.getVisibility() == View.VISIBLE);
                imeVisible = nowIme;

                headerSafeWrap.setPadding(sideLeft, topSafe, sideRight, 0);
                testBarWrap.setPadding(px(16) + sideLeft, px(2), px(16) + sideRight, px(10));
                stickyTopHost.setPadding(sideLeft, 0, sideRight, 0);
                scrollInner.setPadding(
                        px(16) + sideLeft,
                        px(4),
                        px(16) + sideRight,
                        px(28)
                                + (keepBackdrop ? Math.max(0, imeBottom) : 0));

                if (nowIme) {
                    tabBarWrap.setVisibility(View.GONE);
                    screenRoot.setPadding(0, 0, 0, keepBackdrop ? 0 : Math.max(0, imeBottom));
                } else {
                    tabBarWrap.setVisibility(View.VISIBLE);
                    // The list ends above the dock, which stands on the bare backdrop.
                    screenRoot.setPadding(0, 0, 0, px(DOCK_SPACE_DP) + navBottom);
                    FrameLayout.LayoutParams dock = (FrameLayout.LayoutParams) tabBarWrap.getLayoutParams();
                    int dockBottom = AppleHigUi.computeBottomBarPaddingPx(px(navBottom > 0 ? 0 : DOCK_MARGIN_DP), navBottom);
                    if (dock.bottomMargin != dockBottom || dock.leftMargin != px(DOCK_MARGIN_DP) + sideLeft
                            || dock.rightMargin != px(DOCK_MARGIN_DP) + sideRight) {
                        dock.setMargins(px(DOCK_MARGIN_DP) + sideLeft, 0, px(DOCK_MARGIN_DP) + sideRight, dockBottom);
                        tabBarWrap.setLayoutParams(dock);
                    }
                }

                syncStickyVisibility();
                return insets;
            }
        });
        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(
                    View v, int left, int top, int right, int bottom,
                    int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int newH = bottom - top;
                int oldH = oldBottom - oldTop;
                if (newH <= 0 || newH == oldH) return;
                boolean layoutIme = false;
                if (Build.VERSION.SDK_INT >= 30) {
                    try {
                        WindowInsets rootWi = v.getRootWindowInsets();
                        if (rootWi != null) {
                            int rIme = rootWi.getInsets(WindowInsets.Type.ime()).bottom;
                            int rNav = rootWi.getInsets(WindowInsets.Type.systemBars()).bottom;
                            layoutIme = rootWi.isVisible(WindowInsets.Type.ime())
                                    || AppleHigUi.isImeInsetOpen(rIme, rNav, dp);
                        }
                    } catch (Throwable ignore) {}
                } else {
                    int screenH = v.getResources() != null
                            ? v.getResources().getDisplayMetrics().heightPixels
                            : 0;
                    layoutIme = !isActivityInMultiWindow()
                            && screenH > 0
                            && (screenH - newH) > Math.round(140f * dp);
                }
                if (layoutIme != imeVisible) {
                    imeVisible = layoutIme;
                    v.post(new Runnable() {
                        @Override
                        public void run() {
                            if (tabBarWrap != null) {
                                tabBarWrap.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
                            }
                            syncStickyVisibility();
                        }
                    });
                }
            }
        });
    }

    public LinearLayout prepareStickyTop() {
        LinearLayout target = (activeStickyTarget != null)
                ? activeStickyTarget
                : (inSubPage ? subPageStickyPanel : tabStickyPanels[currentTab]);
        if (target == null) {
            return stickyTopHost;
        }
        target.removeAllViews();
        target.setVisibility(View.VISIBLE);
        stickyTopHost.setVisibility((!searchActive && AppleHigUi.shouldShowStickyTop(1, imeVisible)) ? View.VISIBLE : View.GONE);
        return target;
    }

    public void clearStickyTop() {
        LinearLayout target = (activeStickyTarget != null)
                ? activeStickyTarget
                : (inSubPage ? subPageStickyPanel : tabStickyPanels[currentTab]);
        if (target != null) {
            toggleCanvasInTree(target, false);
            target.removeAllViews();
            target.setVisibility(View.GONE);
        }
        syncStickyVisibility();
    }

    public void setLiquidBackdropActive(boolean active) {
        liquidBackdropWanted = active;
        if (active && liquidBackdrop == null && scrollBackdropFrame != null) {
            liquidBackdrop = LiquidThemesUi.createBlobBackdrop(this, dark);
            scrollBackdropFrame.addView(liquidBackdrop, 0, new FrameLayout.LayoutParams(MATCH, MATCH));
        }
        if (liquidBackdrop != null) {
            liquidBackdrop.setVisibility(active ? View.VISIBLE : View.GONE);
            liquidBackdrop.setRunning(active);
        }
        if (screenRoot != null) {
            screenRoot.requestApplyInsets();
        }
    }

    private void invalidateAllCachedTabs() {
        for (int i = 0; i < TAB_COUNT; i++) {
            tabBuilt[i] = false;
            tabRefreshers[i] = null;
            tabScrollY[i] = 0;
            if (tabPanels[i] != null) {
                tabPanels[i].removeAllViews();
                tabPanels[i].setVisibility(View.GONE);
            }
            if (tabStickyPanels[i] != null) {
                toggleCanvasInTree(tabStickyPanels[i], false);
                tabStickyPanels[i].removeAllViews();
                tabStickyPanels[i].setVisibility(View.GONE);
            }
        }
    }

    /**
     * Pure safety guard for cross-tab cache invalidation:
     * - NEVER tears down the tab panel currently visible on screen (!inSubPage && !searchActive && tabIdx == currentTab),
     *   preventing in-place toggle switches (such as "Phím trống" or "Phông chữ hệ thống") from blanking the screen.
     * - NEVER tears down Brams Tab 0's heavy 236-theme grid (refreshed in-place via tabRefreshers[0]).
     */
    public static boolean shouldInvalidateCachedTabPanel(
            int tabIdx, int currentTab, boolean inSubPage, boolean searchActive, boolean isBramsTab0) {
        if (tabIdx == 0 && isBramsTab0) {
            return false;
        }
        if (!inSubPage && !searchActive && tabIdx == currentTab) {
            return false;
        }
        return true;
    }

    private void invalidateOffscreenCachedTabs() {
        boolean isBramsTab0 = BramsThemes.shouldRunBramsRenderer(BramsThemes.getAppearanceEngine(this));
        for (int i = 0; i < TAB_COUNT; i++) {
            if (!shouldInvalidateCachedTabPanel(i, currentTab, inSubPage, searchActive, isBramsTab0)) {
                continue;
            }
            tabBuilt[i] = false;
            tabRefreshers[i] = null;
            if (tabPanels[i] != null) {
                tabPanels[i].removeAllViews();
            }
            if (tabStickyPanels[i] != null) {
                toggleCanvasInTree(tabStickyPanels[i], false);
                tabStickyPanels[i].removeAllViews();
            }
        }
        if (isBramsTab0 && currentTab != 0 && tabRefreshers[0] != null) {
            tabRefreshers[0].run();
        }
    }

    public void onSearchToggleMutated() {
        invalidateOffscreenCachedTabs();
    }

    public void onCrossTabAppearanceMutated() {
        invalidateOffscreenCachedTabs();
    }

    public void refreshCurrentTab() {
        invalidateAllCachedTabs();
        ensureAndShowCurrentTab();
        if (mainScroll != null) {
            mainScroll.scrollTo(0, 0);
            animateSurfaceIn(mainScroll, 0f, 0.45f, 180L);
        }
    }

    private LinearLayout buildRootHeader() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setFocusable(true);
        outer.setFocusableInTouchMode(true);
        outer.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(px(20), px(8), px(16), px(6));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.BOTTOM);

        TextView largeTitle = AppleHigUi.label(this, "GBrams", 30f, hig.label, 2);
        titleRow.addView(largeTitle, new LinearLayout.LayoutParams(WRAP, WRAP));

        TextView verPill = AppleHigUi.label(this, GBramsUpdater.currentVersion(this), 11.5f, hig.secondaryLabel, 1);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(WRAP, WRAP);
        vlp.leftMargin = px(8);
        vlp.bottomMargin = px(5);
        titleRow.addView(verPill, vlp);

        box.addView(titleRow, new LinearLayout.LayoutParams(0, WRAP, 1f));

        // Subtle HIG Coffee / Donate quick-action pill (accessible in 1 tap across all 4 tabs)
        FrameLayout coffeePill = new FrameLayout(this);
        coffeePill.setBackground(new GBramsGlass.Pane(hig, 99f, hig.cardGlass));
        AppleHigUi.VectorGlyphView cfIc = new AppleHigUi.VectorGlyphView(
                this, AppleHigUi.ICON_COFFEE, hig.label);
        coffeePill.addView(cfIc, new FrameLayout.LayoutParams(px(17), px(17), Gravity.CENTER));
        coffeePill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsSound.playFx(BramsSettingsActivity.this, BramsSound.FX_SWITCH);
                openDonateSubPage();
            }
        });
        LinearLayout.LayoutParams cflp = new LinearLayout.LayoutParams(px(38), px(38));
        cflp.rightMargin = px(8);
        box.addView(coffeePill, cflp);

        // Right action pill: "Gõ thử"
        LinearLayout testPill = new LinearLayout(this);
        testPill.setOrientation(LinearLayout.HORIZONTAL);
        testPill.setGravity(Gravity.CENTER_VERTICAL);
        testPill.setPadding(px(14), px(9), px(15), px(9));
        testPill.setBackground(new GBramsGlass.Pane(hig, 99f, hig.cardGlass));

        AppleHigUi.VectorGlyphView kbIc = new AppleHigUi.VectorGlyphView(this, AppleHigUi.ICON_KEYBOARD, hig.label);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(px(16), px(16));
        ilp.rightMargin = px(6);
        testPill.addView(kbIc, ilp);

        testToggleBtn = AppleHigUi.label(this, "Gõ thử", 13.5f, hig.label, 1);
        testPill.addView(testToggleBtn);

        testPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTestDrawerOpen(!testBarOpen);
            }
        });
        box.addView(testPill, new LinearLayout.LayoutParams(WRAP, WRAP));
        outer.addView(box, new LinearLayout.LayoutParams(MATCH, WRAP));

        // Apple HIG Spotlight Function Search Bar (searches all 40+ features across all 4 tabs & subpages)
        LinearLayout searchWrap = new LinearLayout(this);
        searchWrap.setOrientation(LinearLayout.HORIZONTAL);
        searchWrap.setGravity(Gravity.CENTER_VERTICAL);
        searchWrap.setPadding(px(16), px(10), px(16), px(12));

        LinearLayout searchPill = new LinearLayout(this);
        searchPill.setOrientation(LinearLayout.HORIZONTAL);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        searchPill.setBackground(new GBramsGlass.Pane(hig, 99f, hig.cardGlass));
        searchPill.setPadding(px(15), px(5), px(10), px(5));

        AppleHigUi.VectorGlyphView magIcon = new AppleHigUi.VectorGlyphView(this, AppleHigUi.ICON_SEARCH, hig.secondaryLabel);
        LinearLayout.LayoutParams milp = new LinearLayout.LayoutParams(px(16), px(16));
        milp.rightMargin = px(8);
        searchPill.addView(magIcon, milp);

        appSearchEdit = new EditText(this);
        appSearchEdit.setHint("Tìm chức năng, cài đặt trong GBrams…");
        appSearchEdit.setTextColor(hig.label);
        appSearchEdit.setHintTextColor(hig.secondaryLabel);
        appSearchEdit.setTextSize(14.5f);
        appSearchEdit.setTypeface(AppleHigUi.cachedTypeface(0));
        appSearchEdit.setSingleLine(true);
        appSearchEdit.setBackground(null);
        appSearchEdit.setPadding(0, px(6), 0, px(6));
        searchPill.addView(appSearchEdit, new LinearLayout.LayoutParams(0, WRAP, 1f));

        appSearchClearBtn = AppleHigUi.label(this, "×", 18f, hig.secondaryLabel, 1);
        appSearchClearBtn.setPadding(px(8), 0, px(4), 0);
        appSearchClearBtn.setVisibility(View.GONE);
        appSearchClearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (appSearchEdit != null) appSearchEdit.setText("");
            }
        });
        searchPill.addView(appSearchClearBtn, new LinearLayout.LayoutParams(WRAP, WRAP));
        searchWrap.addView(searchPill, new LinearLayout.LayoutParams(0, WRAP, 1f));

        appSearchCancelBtn = AppleHigUi.label(this, "Huỷ", 14.5f, hig.blue, 1);
        appSearchCancelBtn.setPadding(px(10), px(6), px(2), px(6));
        appSearchCancelBtn.setVisibility(View.GONE);
        appSearchCancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exitSearchMode();
            }
        });
        searchWrap.addView(appSearchCancelBtn, new LinearLayout.LayoutParams(WRAP, WRAP));

        appSearchEdit.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                boolean hasText = appSearchEdit.getText() != null && appSearchEdit.getText().length() > 0;
                appSearchCancelBtn.setVisibility((hasFocus || hasText) ? View.VISIBLE : View.GONE);
            }
        });

        appSearchEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (suppressSearchWatcher) return;
                String q = s != null ? s.toString() : "";
                boolean nonEmpty = !q.trim().isEmpty();
                appSearchClearBtn.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                appSearchCancelBtn.setVisibility((nonEmpty || appSearchEdit.hasFocus()) ? View.VISIBLE : View.GONE);
                onAppSearchQueryChanged(q);
            }
        });

        outer.addView(searchWrap, new LinearLayout.LayoutParams(MATCH, WRAP));
        return outer;
    }

    private LinearLayout buildSubPageHeader() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(px(46));
        bar.setPadding(px(16), px(8), px(16), px(10));

        FrameLayout back = new FrameLayout(this);
        back.setBackground(new GBramsGlass.Pane(hig, 99f, hig.cardGlass));
        AppleHigUi.VectorGlyphView chev = new AppleHigUi.VectorGlyphView(this, AppleHigUi.ICON_CHEVRON_LEFT, hig.label);
        back.addView(chev, new FrameLayout.LayoutParams(px(18), px(18), Gravity.CENTER));
        back.setContentDescription("Quay lại");
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                BramsSound.playFx(BramsSettingsActivity.this, BramsSound.FX_SWITCH);
                closeSubPage();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(px(42), px(42)));

        subPageTitle = AppleHigUi.label(this, "", 22f, hig.label, 2);
        subPageTitle.setSingleLine(true);
        subPageTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        subPageTitle.setPadding(px(14), 0, px(4), 0);
        bar.addView(subPageTitle, new LinearLayout.LayoutParams(0, WRAP, 1f));

        outer.addView(bar, new LinearLayout.LayoutParams(MATCH, WRAP));

        return outer;
    }

    private LinearLayout buildTestInputDrawer() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(px(16), px(2), px(16), px(10));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(new GBramsGlass.Pane(hig, 99f, hig.cardGlass));
        row.setPadding(px(12), px(6), px(8), px(6));

        testEdit = new EditText(this);
        testEdit.setHint("Gõ thử Tiếng Việt Telex, cảm nhận âm phím & độ nảy…");
        testEdit.setTextColor(hig.label);
        testEdit.setHintTextColor(hig.secondaryLabel);
        testEdit.setTextSize(15f);
        testEdit.setBackground(null);
        testEdit.setInputType(131073);
        testEdit.setMinLines(1);
        testEdit.setMaxLines(2);
        testEdit.setPadding(px(2), px(6), px(6), px(6));
        row.addView(testEdit, new LinearLayout.LayoutParams(0, WRAP, 1f));

        TextView doneBtn = AppleHigUi.label(this, "Xong", 14.5f, hig.blue, 1);
        doneBtn.setPadding(px(10), px(8), px(8), px(8));
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setTestDrawerOpen(false);
            }
        });
        row.addView(doneBtn, new LinearLayout.LayoutParams(WRAP, WRAP));

        wrap.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
        return wrap;
    }

    public void openTestDrawerForPreview() {
        setTestDrawerOpen(true);
    }

    public void refreshLiveTestImeIfOpen() {
        if (!testBarOpen || testEdit == null) return;
        try {
            final InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(testEdit.getWindowToken(), 0);
            }
            testEdit.postDelayed(new Runnable() {
                @Override
                public void run() {
                    GBramsEnginePrefs.requestResetInputView();
                }
            }, 90L);
            testEdit.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (testBarOpen && testEdit != null) {
                        setTestDrawerOpen(true);
                    }
                }
            }, 220L);
        } catch (Throwable ignore) {}
    }

    private void setTestDrawerOpen(boolean open) {
        testBarOpen = open;
        if (open) {
            testBarWrap.setVisibility(View.VISIBLE);
            testBarWrap.setAlpha(0f);
            testBarWrap.setTranslationY(-px(6));
            testBarWrap.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(170L)
                    .setInterpolator(higCurve())
                    .start();
        } else {
            testBarWrap.animate().cancel();
            testBarWrap.setVisibility(View.GONE);
        }
        if (testToggleBtn != null) {
            testToggleBtn.setText(open ? "Đóng thử" : "Gõ thử");
        }
        syncBackCallbackRegistration();
        try {
            final InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (open) {
                testEdit.clearFocus();
                testEdit.setFocusable(true);
                testEdit.setFocusableInTouchMode(true);
                final Runnable showImeTask = new Runnable() {
                    @Override
                    public void run() {
                        if (!testBarOpen || testEdit == null) return;
                        try {
                            testEdit.requestFocus();
                            long now = SystemClock.uptimeMillis();
                            MotionEvent dn = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 16f, 16f, 0);
                            MotionEvent up = MotionEvent.obtain(now, now + 10L, MotionEvent.ACTION_UP, 16f, 16f, 0);
                            try {
                                testEdit.dispatchTouchEvent(dn);
                                testEdit.dispatchTouchEvent(up);
                            } finally {
                                dn.recycle();
                                up.recycle();
                            }
                            if (imm != null) {
                                imm.showSoftInput(testEdit, InputMethodManager.SHOW_IMPLICIT);
                                imm.showSoftInput(testEdit, 0);
                            }
                            if (Build.VERSION.SDK_INT >= 30) {
                                android.view.WindowInsetsController wic = testEdit.getWindowInsetsController();
                                if (wic != null) {
                                    wic.show(android.view.WindowInsets.Type.ime());
                                }
                            }
                        } catch (Throwable ignore) {}
                    }
                };
                testEdit.postDelayed(showImeTask, 50L);
                testEdit.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (testBarOpen && !imeVisible) {
                            showImeTask.run();
                        }
                    }
                }, 240L);
            } else {
                testEdit.clearFocus();
                if (Build.VERSION.SDK_INT >= 30) {
                    try {
                        android.view.WindowInsetsController wic = testEdit.getWindowInsetsController();
                        if (wic != null) wic.hide(android.view.WindowInsets.Type.ime());
                    } catch (Throwable ignore) {}
                }
                if (imm != null) imm.hideSoftInputFromWindow(testEdit.getWindowToken(), 0);
            }
        } catch (Throwable ignore) {}
    }

    private void hideKeyboardFromFocus() {
        try {
            View foc = getCurrentFocus();
            if (foc != null) {
                foc.clearFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(foc.getWindowToken(), 0);
            }
            if (scrollInner != null) {
                scrollInner.requestFocus();
            }
        } catch (Throwable ignore) {}
    }

    private void onAppSearchQueryChanged(String query) {
        String trimmed = query != null ? query.trim() : "";
        if (trimmed.isEmpty()) {
            if (searchActive) {
                searchActive = false;
                searchHost.removeAllViews();
                searchHost.setVisibility(View.GONE);
                syncBackCallbackRegistration();
                ensureAndShowCurrentTab();
                if (mainScroll != null) {
                    mainScroll.scrollTo(0, tabScrollY[currentTab]);
                    animateSurfaceIn(mainScroll, 0f, 0.5f, 160L);
                }
            }
            return;
        }
        boolean enteringSearch = !searchActive;
        if (enteringSearch && !inSubPage && mainScroll != null) {
            tabScrollY[currentTab] = mainScroll.getScrollY();
        }
        searchActive = true;
        inSubPage = false;
        subNavHeader.setVisibility(View.GONE);
        rootNavHeader.setVisibility(View.VISIBLE);
        for (int i = 0; i < TAB_COUNT; i++) {
            if (tabPanels[i] != null) tabPanels[i].setVisibility(View.GONE);
        }
        if (subPageHost != null) {
            subPageHost.removeAllViews();
            subPageHost.setVisibility(View.GONE);
        }
        if (subPageStickyPanel != null) {
            toggleCanvasInTree(subPageStickyPanel, false);
            subPageStickyPanel.removeAllViews();
        }
        setLiquidBackdropActive(false);
        setupBannerHost.removeAllViews();
        syncStickyVisibility();
        syncBackCallbackRegistration();
        searchHost.setVisibility(View.VISIBLE);
        GBramsSearch.populateSearchResults(this, searchHost, trimmed);
        if (mainScroll != null) {
            mainScroll.scrollTo(0, 0);
            if (enteringSearch) {
                animateSurfaceIn(searchHost, 0f, 0.4f, 160L);
            }
        }
    }

    public void exitSearchMode() {
        boolean wasSearching = searchActive;
        searchActive = false;
        if (appSearchEdit != null) {
            suppressSearchWatcher = true;
            appSearchEdit.setText("");
            suppressSearchWatcher = false;
            appSearchEdit.clearFocus();
        }
        if (appSearchClearBtn != null) appSearchClearBtn.setVisibility(View.GONE);
        if (appSearchCancelBtn != null) appSearchCancelBtn.setVisibility(View.GONE);
        if (searchHost != null) {
            searchHost.removeAllViews();
            searchHost.setVisibility(View.GONE);
        }
        hideKeyboardFromFocus();
        syncBackCallbackRegistration();
        if (wasSearching) {
            ensureAndShowCurrentTab();
            if (mainScroll != null) {
                mainScroll.scrollTo(0, tabScrollY[currentTab]);
                animateSurfaceIn(mainScroll, 0f, 0.45f, 170L);
            }
        }
    }

    public void exitSearchAndSwitchTab(int tabIdx) {
        searchActive = false;
        if (appSearchEdit != null) {
            suppressSearchWatcher = true;
            appSearchEdit.setText("");
            suppressSearchWatcher = false;
            appSearchEdit.clearFocus();
        }
        if (appSearchClearBtn != null) appSearchClearBtn.setVisibility(View.GONE);
        if (appSearchCancelBtn != null) appSearchCancelBtn.setVisibility(View.GONE);
        if (searchHost != null) {
            searchHost.removeAllViews();
            searchHost.setVisibility(View.GONE);
        }
        hideKeyboardFromFocus();
        switchToTab(tabIdx);
    }

    public void exitSearchAndOpenCustomKeys() {
        exitSearchAndSwitchTab(0);
        openSubPage("Giao diện", "Nắp phím tuỳ chỉnh", new SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity act, LinearLayout subHost) {
                BramsCustomKeysUi.populateCustomKeysPage(act, subHost);
            }
        });
    }

    public void exitSearchAndOpenFrameTypography() {
        exitSearchAndSwitchTab(0);
        openSubPage("Giao diện", "Khung & Ký tự", new SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity act, LinearLayout subHost) {
                BramsThemesUi.populateFrameTypographySubPage(act, act.hig, act.sp, subHost);
            }
        });
    }

    public void openLanguageSettingsSubPage() {
        openSubPage("Bàn phím", "Ngôn ngữ & Kiểu gõ", new SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity act, LinearLayout subHost) {
                GBramsLanguageUi.populateLanguagePage(act, subHost);
            }
        });
    }

    public void exitSearchAndOpenLanguageSettings() {
        exitSearchAndSwitchTab(3);
        openLanguageSettingsSubPage();
    }

    public void openDonateSubPage() {
        String backLbl = (currentTab >= 0 && currentTab < AppleHigUi.TAB_LABELS.length)
                ? AppleHigUi.TAB_LABELS[currentTab]
                : "Bàn phím";
        openSubPage(backLbl, "Ủng hộ tác giả", new SubPageBuilder() {
            @Override
            public void populate(BramsSettingsActivity act, LinearLayout subHost) {
                GBramsDonateUi.populateDonatePage(act, subHost);
            }
        });
    }

    public void exitSearchAndOpenDonate() {
        exitSearchAndSwitchTab(3);
        openDonateSubPage();
    }

    public void startBackupExport() {
        try {
            Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("application/json");
            it.putExtra(Intent.EXTRA_TITLE, GBramsBackupManager.suggestBackupFileName());
            startActivityForResult(it, REQ_EXPORT_BACKUP);
        } catch (Throwable err) {
            android.widget.Toast.makeText(
                    this, "Không thể mở trình lưu tệp trên thiết bị này", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    public void startBackupImport() {
        try {
            Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            it.addCategory(Intent.CATEGORY_OPENABLE);
            it.setType("*/*");
            it.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/json", "text/json", "text/plain", "application/octet-stream"
            });
            startActivityForResult(it, REQ_IMPORT_BACKUP);
        } catch (Throwable err) {
            android.widget.Toast.makeText(
                    this, "Không thể mở trình chọn tệp trên thiết bị này", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    public void startMinePhotoPicker() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                Intent pick = new Intent("android.provider.action.PICK_IMAGES");
                pick.setType("image/*");
                startActivityForResult(pick, REQ_PICK_MINE_PHOTO);
                return;
            } catch (Throwable ignore) {}
        }
        try {
            Intent openDoc = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            openDoc.addCategory(Intent.CATEGORY_OPENABLE);
            openDoc.setType("image/*");
            startActivityForResult(openDoc, REQ_PICK_MINE_PHOTO);
            return;
        } catch (Throwable ignore) {}
        try {
            Intent getCnt = new Intent(Intent.ACTION_GET_CONTENT);
            getCnt.addCategory(Intent.CATEGORY_OPENABLE);
            getCnt.setType("image/*");
            startActivityForResult(getCnt, REQ_PICK_MINE_PHOTO);
        } catch (Throwable err) {
            android.widget.Toast.makeText(
                    this, "Không thể mở thư viện ảnh trên thiết bị này", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT_BACKUP || requestCode == REQ_IMPORT_BACKUP) {
            GBramsTypingUi.handleBackupActivityResult(this, requestCode, resultCode, data);
        } else if (requestCode == REQ_PICK_MINE_PHOTO) {
            GBramsMineTheme.handlePhotoPickResult(this, resultCode, data);
        }
    }

    private AppleHigUi.GlassDock buildBottomTabBar() {
        return new AppleHigUi.GlassDock(hig, AppleHigUi.TAB_LABELS, AppleHigUi.TAB_ICONS, new AppleHigUi.SegmentListener() {
            @Override
            public void onSelect(int idx) {
                if (inSubPage || currentTab != idx) {
                    BramsSound.playFx(BramsSettingsActivity.this, BramsSound.FX_SWITCH);
                    switchToTab(idx);
                }
            }
        });
    }

    public static boolean shouldInterceptBackNavigation(boolean inSubPage, boolean searchActive, boolean testBarOpen) {
        return inSubPage || searchActive || testBarOpen;
    }

    public static boolean shouldTriggerEdgeSwipeBack(
            boolean inSubPage, float downX, float curX, float downY, float curY, float dp) {
        if (!inSubPage) return false;
        float effDp = dp > 0.25f ? dp : 3.0f;
        if (downX < 0f || downX > 32f * effDp) return false;
        float dx = curX - downX;
        float dy = Math.abs(curY - downY);
        return dx >= 64f * effDp && dx > dy * 1.6f;
    }

    /** Pure state eligibility check for horizontal swipe between the 4 main tabs. */
    public static boolean canSwipeBetweenTabs(boolean inSubPage, boolean searchActive, boolean imeOpen) {
        return !inSubPage && !searchActive && !imeOpen;
    }

    /**
     * Pure target-tab resolver for horizontal swipe across tabs:
     * - Dragging finger left (dxPx < 0) advances to currentTab + 1 (clamped to tabCount - 1)
     * - Dragging finger right (dxPx > 0) returns to currentTab - 1 (clamped to 0)
     * - Triggers on either distance (>= min(22% width, 76dp)) or aligned fling (>= 28dp & >= 520dp/s)
     * - Cancels if release velocity strongly opposes drag direction
     */
    public static int resolveTabSwipeTarget(
            int currentTab, int tabCount, float dxPx, float vxPxPerSec, float widthPx, float dp) {
        if (tabCount <= 1) return 0;
        float effDp = dp > 0.25f ? dp : 3.0f;
        float absDx = Math.abs(dxPx);
        if (absDx < 24f * effDp) {
            return Math.max(0, Math.min(tabCount - 1, currentTab));
        }
        // Reject when user reverses direction sharply on release
        if ((dxPx < 0f && vxPxPerSec > 320f * effDp) || (dxPx > 0f && vxPxPerSec < -320f * effDp)) {
            return Math.max(0, Math.min(tabCount - 1, currentTab));
        }
        float effWidth = widthPx > 100f ? widthPx : (360f * effDp);
        float distThreshold = Math.min(effWidth * 0.22f, 76f * effDp);
        boolean byDistance = absDx >= distThreshold;
        boolean byFling = absDx >= 28f * effDp
                && Math.abs(vxPxPerSec) >= 520f * effDp
                && (dxPx * vxPxPerSec) > 0f;
        if (!byDistance && !byFling) {
            return Math.max(0, Math.min(tabCount - 1, currentTab));
        }
        int next = dxPx < 0f ? (currentTab + 1) : (currentTab - 1);
        return Math.max(0, Math.min(tabCount - 1, next));
    }

    private static final class Api33BackHelper {
        static Object createCallback(final BramsSettingsActivity act) {
            return new android.window.OnBackInvokedCallback() {
                @Override
                public void onBackInvoked() {
                    act.handleBackNavigation();
                }
            };
        }

        static void setRegistered(Activity act, Object cbObj, boolean register) {
            if (!(cbObj instanceof android.window.OnBackInvokedCallback)) return;
            android.window.OnBackInvokedDispatcher disp = act.getOnBackInvokedDispatcher();
            if (disp == null) return;
            android.window.OnBackInvokedCallback cb = (android.window.OnBackInvokedCallback) cbObj;
            if (register) {
                disp.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb);
            } else {
                disp.unregisterOnBackInvokedCallback(cb);
            }
        }
    }

    private void syncBackCallbackRegistration() {
        if (Build.VERSION.SDK_INT < 33) return;
        boolean want = shouldInterceptBackNavigation(inSubPage, searchActive, testBarOpen);
        if (want == mBackCallbackRegistered) return;
        try {
            if (mBackCallbackObj == null) {
                mBackCallbackObj = Api33BackHelper.createCallback(this);
            }
            Api33BackHelper.setRegistered(this, mBackCallbackObj, want);
            mBackCallbackRegistered = want;
        } catch (Throwable ignore) {}
    }

    boolean handleBackNavigation() {
        if (inSubPage) {
            closeSubPage();
            return true;
        }
        if (searchActive) {
            exitSearchMode();
            return true;
        }
        if (testBarOpen) {
            setTestDrawerOpen(false);
            return true;
        }
        return false;
    }

    private void animateSurfaceIn(View target, float fromTx, float fromAlpha, long durationMs) {
        if (target == null) return;
        target.animate().cancel();
        target.setTranslationX(fromTx);
        target.setAlpha(fromAlpha);
        target.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(durationMs)
                .setInterpolator(higCurve())
                .start();
    }

    private void resetScrollSurfaceTransform(boolean animate) {
        if (mainScroll == null) return;
        mainScroll.animate().cancel();
        if (!animate) {
            mainScroll.setTranslationX(0f);
            mainScroll.setAlpha(1f);
            return;
        }
        mainScroll.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(180L)
                .setInterpolator(higCurve())
                .start();
    }

    public void openSubPage(String backTitle, String title, SubPageBuilder builder) {
        BramsThemes.deferThumbWorker(260L);
        if (!inSubPage) {
            subPageStack.clear();
            savedMainScrollY = mainScroll != null ? mainScroll.getScrollY() : 0;
            tabScrollY[currentTab] = savedMainScrollY;
        } else if (currentSubBuilder != null && currentSubBuilder != builder) {
            int curSubY = mainScroll != null ? mainScroll.getScrollY() : 0;
            subPageStack.push(new SubPageSnapshot(currentSubBackTitle, currentSubTitle, currentSubBuilder, curSubY));
        }
        currentSubBackTitle = backTitle;
        currentSubTitle = title;
        currentSubBuilder = builder;
        hideKeyboardFromFocus();
        inSubPage = true;
        syncBackCallbackRegistration();

        rootNavHeader.setVisibility(View.GONE);
        subNavHeader.setVisibility(View.VISIBLE);
        subPageTitle.setText(title != null ? title : "");

        for (int i = 0; i < TAB_COUNT; i++) {
            if (tabPanels[i] != null) tabPanels[i].setVisibility(View.GONE);
        }
        if (searchHost != null) searchHost.setVisibility(View.GONE);

        if (subPageStickyPanel != null) {
            toggleCanvasInTree(subPageStickyPanel, false);
            subPageStickyPanel.removeAllViews();
            subPageStickyPanel.setVisibility(View.GONE);
        }
        setLiquidBackdropActive(false);
        setupBannerHost.removeAllViews();

        subPageHost.removeAllViews();
        subPageHost.setVisibility(View.VISIBLE);
        activeStickyTarget = subPageStickyPanel;
        populateSubPage(builder);
        syncStickyVisibility();

        if (scrollInner != null) {
            scrollInner.requestFocus();
        }
        if (mainScroll != null) {
            mainScroll.scrollTo(0, 0);
            animateSurfaceIn(mainScroll, px(38), 0.3f, 220L);
        }
        animateSurfaceIn(subNavHeader, px(20), 0.35f, 200L);
        if (stickyTopHost != null && stickyTopHost.getVisibility() == View.VISIBLE) {
            animateSurfaceIn(stickyTopHost, px(28), 0.45f, 210L);
        }
    }

    /** A page that cannot be built is logged and says so; the app stays open. */
    private void populateSubPage(SubPageBuilder builder) {
        try {
            if (builder != null) builder.populate(this, subPageHost);
        } catch (RuntimeException e) {
            GBramsCrashLog.note("settings page", e);
            AppleHigUi.addSectionFooter(hig, subPageHost,
                    "Trang này gặp lỗi khi mở. Vào Bàn phím › Nhật ký lỗi để gửi cho người phát triển.");
        } finally {
            activeStickyTarget = null;
        }
    }

    public String getCurrentTabLabel() {
        int idx = currentTab >= 0 && currentTab < AppleHigUi.TAB_LABELS.length ? currentTab : 0;
        return AppleHigUi.TAB_LABELS[idx];
    }

    public boolean hasNestedSubPage() {
        return inSubPage && !subPageStack.isEmpty();
    }

    public void closeSubPage() {
        if (!inSubPage) return;
        BramsThemes.deferThumbWorker(240L);
        hideKeyboardFromFocus();

        if (!subPageStack.isEmpty()) {
            final SubPageSnapshot parent = subPageStack.pop();
            currentSubBackTitle = parent.backTitle;
            currentSubTitle = parent.title;
            currentSubBuilder = parent.builder;
            subPageTitle.setText(parent.title != null ? parent.title : "");
            if (subPageStickyPanel != null) {
                toggleCanvasInTree(subPageStickyPanel, false);
                subPageStickyPanel.removeAllViews();
                subPageStickyPanel.setVisibility(View.GONE);
            }
            subPageHost.removeAllViews();
            subPageHost.setVisibility(View.VISIBLE);
            activeStickyTarget = subPageStickyPanel;
            populateSubPage(parent.builder);
            syncStickyVisibility();
            if (mainScroll != null) {
                mainScroll.scrollTo(0, parent.scrollY);
                mainScroll.post(new Runnable() {
                    @Override
                    public void run() {
                        if (inSubPage && mainScroll != null) {
                            mainScroll.scrollTo(0, parent.scrollY);
                        }
                    }
                });
                animateSurfaceIn(mainScroll, -px(26), 0.42f, 200L);
            }
            animateSurfaceIn(subNavHeader, -px(14), 0.5f, 180L);
            return;
        }

        currentSubBackTitle = null;
        currentSubTitle = null;
        currentSubBuilder = null;
        inSubPage = false;
        syncBackCallbackRegistration();

        if (subPageStickyPanel != null) {
            toggleCanvasInTree(subPageStickyPanel, false);
            subPageStickyPanel.removeAllViews();
            subPageStickyPanel.setVisibility(View.GONE);
        }
        if (subPageHost != null) {
            subPageHost.removeAllViews();
            subPageHost.setVisibility(View.GONE);
        }

        subNavHeader.setVisibility(View.GONE);
        rootNavHeader.setVisibility(View.VISIBLE);

        ensureAndShowCurrentTab();
        final int targetY = savedMainScrollY;
        if (mainScroll != null) {
            mainScroll.scrollTo(0, targetY);
            mainScroll.post(new Runnable() {
                @Override
                public void run() {
                    if (!inSubPage && mainScroll != null) {
                        mainScroll.scrollTo(0, targetY);
                    }
                }
            });
            animateSurfaceIn(mainScroll, -px(26), 0.42f, 200L);
        }
        animateSurfaceIn(rootNavHeader, -px(14), 0.5f, 180L);
        if (stickyTopHost != null && stickyTopHost.getVisibility() == View.VISIBLE) {
            animateSurfaceIn(stickyTopHost, -px(18), 0.55f, 190L);
        }
    }

    @Override
    public void onBackPressed() {
        if (handleBackNavigation()) {
            return;
        }
        super.onBackPressed();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK
                && event != null
                && event.getRepeatCount() == 0
                && shouldInterceptBackNavigation(inSubPage, searchActive, testBarOpen)) {
            if (handleBackNavigation()) {
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    public void refreshActiveSubPageIfOpen() {
        if (!inSubPage || currentSubBuilder == null || subPageHost == null) return;
        final int curY = mainScroll != null ? mainScroll.getScrollY() : 0;
        if (subPageStickyPanel != null) {
            toggleCanvasInTree(subPageStickyPanel, false);
            subPageStickyPanel.removeAllViews();
            subPageStickyPanel.setVisibility(View.GONE);
        }
        subPageHost.removeAllViews();
        activeStickyTarget = subPageStickyPanel;
        try {
            currentSubBuilder.populate(this, subPageHost);
        } finally {
            activeStickyTarget = null;
        }
        syncStickyVisibility();
        if (mainScroll != null) {
            mainScroll.scrollTo(0, curY);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 7101) {
            refreshActiveSubPageIfOpen();
            if (GBramsToolsUi.hasRecordAudioPermission(this)) {
                android.widget.Toast.makeText(this, "Đã cấp quyền Micro — sẵn sàng nhập giọng nói trực tiếp", android.widget.Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void applyOpenRouteFromIntent(Intent intent) {
        if (intent == null) return;
        String route = intent.getStringExtra("gbrams_open_route");
        boolean autoReqMic = intent.getBooleanExtra("gbrams_auto_request_mic", false);
        if (autoReqMic) {
            intent.removeExtra("gbrams_auto_request_mic");
        }
        if (route != null && !route.trim().isEmpty()) {
            intent.removeExtra("gbrams_open_route");
            GBramsToolsUi.openUnifiedSubPageByRoute(this, route.trim());
        }
        if (autoReqMic && Build.VERSION.SDK_INT >= 23 && !GBramsToolsUi.hasRecordAudioPermission(this)) {
            try {
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 7101);
            } catch (Throwable ignore) {}
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (GBramsUpdater.handleInstallStatusIntent(this, intent)) {
            return;
        }
        setIntent(intent);
        switchToTab(resolveTabFromIntent(intent));
        applyOpenRouteFromIntent(intent);
        GBramsUpdater.prepareFromIntent(intent);
        GBramsUpdater.checkOnAppOpen(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BramsThemes.onSystemConfigChanged(this, getResources() != null ? getResources().getConfiguration() : null);
        if (hig != null && hig.dark != BramsPrefs.isSystemDark(this)) {
            recreate();
            return;
        }
        GBramsUpdater.onActivityResume(this);
        if (liquidBackdrop != null && liquidBackdropWanted) {
            liquidBackdrop.setRunning(true);
        }
        syncStickyVisibility();
        if (!inSubPage && !searchActive && setupBannerHost != null) {
            syncSetupBannerThrottled(false);
        }
        BramsSoundUi.onActivityResume();
        GBramsTypingUi.onActivityResume();
        GBramsLanguageUi.onActivityResume();
    }

    @Override
    protected void onPause() {
        GBramsSmartEngine.flushPendingHistoryAsync();
        GBramsUpdater.onActivityPause(this);
        if (liquidBackdrop != null) {
            liquidBackdrop.setRunning(false);
        }
        setStickyPreviewRunning(false);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        recycleVelocityTracker();
        if (Build.VERSION.SDK_INT >= 33 && mBackCallbackRegistered && mBackCallbackObj != null) {
            try {
                Api33BackHelper.setRegistered(this, mBackCallbackObj, false);
            } catch (Throwable ignore) {}
            mBackCallbackRegistered = false;
        }
        super.onDestroy();
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            try {
                velocityTracker.recycle();
            } catch (Throwable ignore) {}
            velocityTracker = null;
        }
    }

    private void dispatchSyntheticCancelToSuper() {
        long now = SystemClock.uptimeMillis();
        MotionEvent cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0);
        try {
            super.dispatchTouchEvent(cancel);
        } finally {
            cancel.recycle();
        }
    }

    private boolean isTouchBlockedByInteractiveChild(View view, int rawX, int rawY) {
        if (view == null || view.getVisibility() != View.VISIBLE) {
            return false;
        }
        view.getGlobalVisibleRect(hitRect);
        if (!hitRect.contains(rawX, rawY)) {
            return false;
        }
        if (view instanceof AbsSeekBar
                || view instanceof HorizontalScrollView
                || view instanceof BramsCanvasView
                || view instanceof AppleHigUi.HigSwitchView
                || view instanceof AppleHigUi.GlassDock
                || view instanceof CompoundButton
                || view instanceof EditText
                || "gbrams_no_tab_swipe".equals(view.getTag())) {
            return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = vg.getChildCount() - 1; i >= 0; i--) {
                if (isTouchBlockedByInteractiveChild(vg.getChildAt(i), rawX, rawY)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isTouchOnTabBar(int rawX, int rawY) {
        if (tabBarWrap == null || tabBarWrap.getVisibility() != View.VISIBLE) return false;
        tabBarWrap.getLocationOnScreen(tabBarPos);
        return tabBarWrap.owns(rawX - tabBarPos[0], rawY - tabBarPos[1]);
    }

    private boolean isPointInsideMainScroll(int rawX, int rawY) {
        if (mainScroll == null || mainScroll.getVisibility() != View.VISIBLE) return false;
        mainScroll.getGlobalVisibleRect(hitRect);
        return hitRect.contains(rawX, rawY);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (liquidBackdrop != null && liquidBackdropWanted) {
            liquidBackdrop.notifyActivityTouch();
        }
        if (ev == null) {
            return super.dispatchTouchEvent(null);
        }
        int act = ev.getActionMasked();
        // The page changed under a drag (back key, search, keyboard): put the surface back before going on.
        if ((tabSwipeDragging && !canSwipeBetweenTabs(inSubPage, searchActive, imeVisible))
                || (edgeSwipeDragging && !inSubPage)) {
            tabSwipePtrId = -1;
            tabSwipeDragging = false;
            edgeSwipePtrId = -1;
            edgeSwipeDragging = false;
            recycleVelocityTracker();
            resetScrollSurfaceTransform(true);
        }

        // 1. Sub-page interactive left-edge swipe back
        if (inSubPage) {
            if (act == MotionEvent.ACTION_DOWN) {
                edgeSwipePtrId = ev.getPointerId(0);
                edgeDownX = ev.getX(0);
                edgeDownY = ev.getY(0);
                edgeSwipeDragging = false;
                edgeSwipeTriggered = false;
                recycleVelocityTracker();
                if (edgeDownX >= 0f && edgeDownX <= 32f * dp) {
                    velocityTracker = VelocityTracker.obtain();
                    velocityTracker.addMovement(ev);
                }
            } else if (act == MotionEvent.ACTION_MOVE && edgeSwipePtrId != -1) {
                if (edgeSwipeTriggered) {
                    return true;
                }
                int idx = ev.findPointerIndex(edgeSwipePtrId);
                if (idx >= 0 && ev.getPointerCount() == 1 && edgeDownX >= 0f && edgeDownX <= 32f * dp) {
                    if (velocityTracker != null) velocityTracker.addMovement(ev);
                    float curX = ev.getX(idx);
                    float curY = ev.getY(idx);
                    float dx = curX - edgeDownX;
                    float dy = Math.abs(curY - edgeDownY);
                    if (!edgeSwipeDragging && dx > touchSlopPx && dx > dy * 1.35f) {
                        edgeSwipeDragging = true;
                        BramsThemes.deferThumbWorker(280L);
                        dispatchSyntheticCancelToSuper();
                    }
                    if (edgeSwipeDragging) {
                        float tx = Math.max(0f, dx * 0.72f);
                        if (mainScroll != null) {
                            int w = Math.max(1, mainScroll.getWidth());
                            mainScroll.setTranslationX(tx);
                            mainScroll.setAlpha(1f - Math.min(0.3f, (tx / w) * 0.4f));
                        }
                        return true;
                    }
                    if (shouldTriggerEdgeSwipeBack(inSubPage, edgeDownX, curX, edgeDownY, curY, dp)) {
                        edgeSwipeTriggered = true;
                        recycleVelocityTracker();
                        dispatchSyntheticCancelToSuper();
                        BramsSound.playFx(this, BramsSound.FX_SWITCH);
                        closeSubPage();
                        return true;
                    }
                }
            } else if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) && edgeSwipePtrId != -1) {
                int idx = ev.findPointerIndex(edgeSwipePtrId);
                float curX = idx >= 0 ? ev.getX(idx) : edgeDownX;
                float curY = idx >= 0 ? ev.getY(idx) : edgeDownY;
                float vx = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    vx = velocityTracker.getXVelocity(edgeSwipePtrId);
                    recycleVelocityTracker();
                }
                boolean wasDragging = edgeSwipeDragging;
                boolean wasTriggered = edgeSwipeTriggered;
                edgeSwipePtrId = -1;
                edgeSwipeDragging = false;
                edgeSwipeTriggered = false;
                if (wasTriggered) {
                    return true;
                }
                if (wasDragging) {
                    float dx = curX - edgeDownX;
                    if (act == MotionEvent.ACTION_UP
                            && (shouldTriggerEdgeSwipeBack(true, edgeDownX, curX, edgeDownY, curY, dp)
                            || (dx >= 36f * dp && vx >= 520f * dp))) {
                        BramsSound.playFx(this, BramsSound.FX_SWITCH);
                        closeSubPage();
                    } else {
                        resetScrollSurfaceTransform(true);
                    }
                    return true;
                }
            }
            return super.dispatchTouchEvent(ev);
        }

        // 2. Main 4-tab interactive horizontal swipe
        if (canSwipeBetweenTabs(inSubPage, searchActive, imeVisible)) {
            if (act == MotionEvent.ACTION_DOWN) {
                recycleVelocityTracker();
                tabSwipeDragging = false;
                int rx = Math.round(ev.getRawX());
                int ry = Math.round(ev.getRawY());
                if (ev.getPointerCount() == 1
                        && isPointInsideMainScroll(rx, ry)
                        && !isTouchOnTabBar(rx, ry)
                        && !isTouchBlockedByInteractiveChild(mainScroll, rx, ry)) {
                    tabSwipePtrId = ev.getPointerId(0);
                    tabSwipeDownX = ev.getX(0);
                    tabSwipeDownY = ev.getY(0);
                    tabSwipeBlocked = false;
                    velocityTracker = VelocityTracker.obtain();
                    velocityTracker.addMovement(ev);
                } else {
                    tabSwipePtrId = -1;
                    tabSwipeBlocked = true;
                }
            } else if (act == MotionEvent.ACTION_POINTER_DOWN && !tabSwipeDragging) {
                tabSwipeBlocked = true;
                tabSwipePtrId = -1;
                recycleVelocityTracker();
            } else if (act == MotionEvent.ACTION_MOVE && tabSwipePtrId != -1 && !tabSwipeBlocked) {
                int idx = ev.findPointerIndex(tabSwipePtrId);
                if (idx >= 0) {
                    if (velocityTracker != null) velocityTracker.addMovement(ev);
                    float dx = ev.getX(idx) - tabSwipeDownX;
                    float dy = ev.getY(idx) - tabSwipeDownY;
                    float absDx = Math.abs(dx);
                    float absDy = Math.abs(dy);
                    if (!tabSwipeDragging) {
                        if (absDy > touchSlopPx && absDy >= absDx * 0.9f) {
                            tabSwipeBlocked = true;
                            recycleVelocityTracker();
                        } else if (absDx > touchSlopPx * 1.15f && absDx > absDy * 1.35f) {
                            tabSwipeDragging = true;
                            BramsThemes.deferThumbWorker(320L);
                            dispatchSyntheticCancelToSuper();
                            if (mainScroll != null) mainScroll.animate().cancel();
                        }
                    }
                    if (tabSwipeDragging) {
                        if (mainScroll != null) {
                            int w = Math.max(1, mainScroll.getWidth());
                            boolean atEdge = (currentTab == 0 && dx > 0f)
                                    || (currentTab >= TAB_COUNT - 1 && dx < 0f);
                            float tx = atEdge
                                    ? (dx * 0.18f)
                                    : Math.max(-w * 0.42f, Math.min(w * 0.42f, dx * 0.48f));
                            mainScroll.setTranslationX(tx);
                            mainScroll.setAlpha(1f - Math.min(0.22f, (Math.abs(tx) / w) * 0.45f));
                        }
                        return true;
                    }
                }
            } else if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) && tabSwipePtrId != -1) {
                int idx = ev.findPointerIndex(tabSwipePtrId);
                float dx = idx >= 0 ? (ev.getX(idx) - tabSwipeDownX) : 0f;
                float vx = 0f;
                if (velocityTracker != null) {
                    velocityTracker.addMovement(ev);
                    velocityTracker.computeCurrentVelocity(1000);
                    vx = velocityTracker.getXVelocity(tabSwipePtrId);
                    recycleVelocityTracker();
                }
                boolean wasDragging = tabSwipeDragging;
                tabSwipePtrId = -1;
                tabSwipeDragging = false;
                tabSwipeBlocked = false;
                if (wasDragging) {
                    int w = mainScroll != null ? mainScroll.getWidth() : 0;
                    int nextTab = (act == MotionEvent.ACTION_UP)
                            ? resolveTabSwipeTarget(currentTab, TAB_COUNT, dx, vx, w, dp)
                            : currentTab;
                    if (nextTab != currentTab) {
                        BramsSound.playFx(this, BramsSound.FX_SWITCH);
                        switchToTabInternal(nextTab, true, nextTab > currentTab ? 1 : -1);
                    } else {
                        resetScrollSurfaceTransform(true);
                    }
                    return true;
                }
            }
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            edgeSwipePtrId = -1;
            edgeSwipeDragging = false;
            edgeSwipeTriggered = false;
            tabSwipePtrId = -1;
            tabSwipeDragging = false;
            tabSwipeBlocked = false;
            recycleVelocityTracker();
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            BramsThemes.trimUiThumbCache();
            GBramsMineTheme.releaseTransientBitmaps();
        }
    }

    private void setStickyPreviewRunning(boolean running) {
        if (stickyTopHost == null) return;
        toggleCanvasInTree(stickyTopHost, running);
    }

    private static void toggleCanvasInTree(View v, boolean running) {
        if (v instanceof BramsCanvasView) {
            if (running) ((BramsCanvasView) v).wakeUp();
            else ((BramsCanvasView) v).pauseAndReleaseTransient();
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) v;
            for (int i = 0, n = vg.getChildCount(); i < n; i++) {
                toggleCanvasInTree(vg.getChildAt(i), running);
            }
        }
    }

    private int resolveTabFromIntent(Intent intent) {
        if (intent == null) return 0;
        return AppleHigUi.resolveTabIndex(intent.getStringExtra("section"));
    }

    private void syncSetupBannerThrottled(boolean force) {
        if (setupBannerHost == null) return;
        if (currentTab == 3) {
            setupBannerHost.removeAllViews();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (!force && lastBannerSyncUptimeMs > 0L && (now - lastBannerSyncUptimeMs) < 500L) {
            return;
        }
        lastBannerSyncUptimeMs = now;
        GBramsTypingUi.populateSetupBannerIfNeeded(hig, setupBannerHost);
    }

    public void switchToTab(int idx) {
        int clamped = Math.max(0, Math.min(TAB_COUNT - 1, idx));
        int dir = inSubPage ? -1 : (clamped > currentTab ? 1 : (clamped < currentTab ? -1 : 0));
        switchToTabInternal(clamped, dir != 0, dir);
    }

    private void switchToTabInternal(int idx, boolean animate, int dirHint) {
        int nextTab = Math.max(0, Math.min(TAB_COUNT - 1, idx));
        if (!inSubPage && !searchActive && mainScroll != null && tabBuilt[currentTab]) {
            tabScrollY[currentTab] = mainScroll.getScrollY();
        }
        if (animate) {
            BramsThemes.deferThumbWorker(260L);
        }

        if (inSubPage) {
            inSubPage = false;
            if (subPageStickyPanel != null) {
                toggleCanvasInTree(subPageStickyPanel, false);
                subPageStickyPanel.removeAllViews();
                subPageStickyPanel.setVisibility(View.GONE);
            }
            if (subPageHost != null) {
                subPageHost.removeAllViews();
                subPageHost.setVisibility(View.GONE);
            }
        }

        if (searchActive) {
            searchActive = false;
            if (appSearchEdit != null) {
                suppressSearchWatcher = true;
                appSearchEdit.setText("");
                suppressSearchWatcher = false;
                appSearchEdit.clearFocus();
            }
            if (appSearchClearBtn != null) appSearchClearBtn.setVisibility(View.GONE);
            if (appSearchCancelBtn != null) appSearchCancelBtn.setVisibility(View.GONE);
            if (searchHost != null) {
                searchHost.removeAllViews();
                searchHost.setVisibility(View.GONE);
            }
        }

        syncBackCallbackRegistration();
        savedMainScrollY = 0;
        subNavHeader.setVisibility(View.GONE);
        rootNavHeader.setVisibility(View.VISIBLE);
        currentTab = nextTab;

        tabBarWrap.select(currentTab, animate);

        ensureAndShowCurrentTab();
        if (mainScroll != null) {
            mainScroll.scrollTo(0, tabScrollY[currentTab]);
            if (animate) {
                int dir = dirHint != 0 ? dirHint : 1;
                animateSurfaceIn(mainScroll, dir * px(34), 0.38f, 210L);
            } else {
                resetScrollSurfaceTransform(false);
            }
        }
        if (animate && stickyTopHost != null && stickyTopHost.getVisibility() == View.VISIBLE) {
            int dir = dirHint != 0 ? dirHint : 1;
            animateSurfaceIn(stickyTopHost, dir * px(20), 0.55f, 195L);
        }
    }

    private void ensureAndShowCurrentTab() {
        for (int i = 0; i < TAB_COUNT; i++) {
            LinearLayout panel = tabPanels[i];
            if (panel != null && i != currentTab) {
                panel.setVisibility(View.GONE);
            }
        }
        if (subPageHost != null) subPageHost.setVisibility(View.GONE);
        if (searchHost != null) searchHost.setVisibility(View.GONE);

        syncSetupBannerThrottled(currentTab != 3 && setupBannerHost.getChildCount() == 0);

        LinearLayout activePanel = tabPanels[currentTab];
        activePanel.setVisibility(View.VISIBLE);

        if (!tabBuilt[currentTab]) {
            activePanel.removeAllViews();
            LinearLayout stickySlot = tabStickyPanels[currentTab];
            if (stickySlot != null) {
                toggleCanvasInTree(stickySlot, false);
                stickySlot.removeAllViews();
            }
            activeStickyTarget = stickySlot;
            try {
                if (currentTab == 0) {
                    tabRefreshers[0] = BramsThemesUi.populateThemesTab(this, activePanel);
                } else if (currentTab == 1) {
                    setLiquidBackdropActive(false);
                    BramsSoundUi.populateSoundTab(this, activePanel);
                    tabRefreshers[1] = new Runnable() {
                        @Override
                        public void run() {
                            setLiquidBackdropActive(false);
                            BramsSoundUi.onActivityResume();
                        }
                    };
                } else if (currentTab == 2) {
                    setLiquidBackdropActive(false);
                    final Runnable lightsSync = BramsLightsUi.populateLightsTab(this, activePanel);
                    tabRefreshers[2] = new Runnable() {
                        @Override
                        public void run() {
                            setLiquidBackdropActive(false);
                            if (lightsSync != null) lightsSync.run();
                        }
                    };
                } else {
                    setLiquidBackdropActive(false);
                    GBramsTypingUi.populateTypingTab(this, activePanel);
                    tabRefreshers[3] = new Runnable() {
                        @Override
                        public void run() {
                            setLiquidBackdropActive(false);
                            GBramsTypingUi.onActivityResume();
                        }
                    };
                }
            } finally {
                activeStickyTarget = null;
            }
            tabBuilt[currentTab] = true;
        } else {
            Runnable refresher = tabRefreshers[currentTab];
            if (refresher != null) {
                refresher.run();
            } else {
                setLiquidBackdropActive(currentTab == 0 && BramsThemes.isLiquidEngine(this));
            }
        }
        syncStickyVisibility();
    }

    public int px(float v) {
        return Math.round(dp * v);
    }
}
