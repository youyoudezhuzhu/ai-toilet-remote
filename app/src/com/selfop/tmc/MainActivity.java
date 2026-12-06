package com.selfop.tmc;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity implements BleController.Listener {

    private static final int REQ_PERM = 10;
    private static final long UPDATE_INTERVAL_MS = 6L * 60 * 60 * 1000;

    // ---------------------------------------------------------------- palette
    private static final int BG = 0xFFF4F7F8;
    private static final int SURFACE = 0xFFFFFFFF;
    private static final int INK = 0xFF14272E;
    private static final int INK_SOFT = 0xFF40565F;
    private static final int MUTED = 0xFF74858D;
    private static final int LINE = 0xFFE6EDEF;
    private static final int NEUTRAL = 0xFFF7FAFB;
    private static final int ACCENT = 0xFF0E8C8C;
    private static final int ACCENT_DARK = 0xFF0A6E70;
    private static final int ACCENT_SOFT = 0xFFE4F3F2;
    private static final int ACCENT_SOFT2 = 0xFFCDE9E6;
    private static final int DANGER = 0xFFD9534F;
    private static final int DANGER_SOFT = 0xFFFBE9E8;
    private static final int GREEN = 0xFF2F9E6E;
    private static final int GREEN_SOFT = 0xFFE5F4EC;
    private static final int WARM = 0xFFC98528;
    private static final int WARM_SOFT = 0xFFFBF1E1;
    private static final int WHITE = 0xFFFFFFFF;

    private static final String[] DP_NAMES = {
            "", "电源", "模式", "水量", "水路", "水温设置", "水档", "水温", "水温读取", "音量", "故障码",
            "加热", "保温", "制冷", "左水路", "右水路", "清洗次数", "升降次数", "右水路次数", "沸点温度", "加热次数",
            "加热档", "振动档", "加热百分比", "水温", "座温", "风温档", "智能温度", "功能模式", "清洗水压", "清洗位置",
            "移动清洗", "坐浴模式", "冷热按摩", "强弱按摩", "自动连接", "模拟人体", "入座泡泡", "UV杀菌", "语音系统", "冲水方式",
            "雷达距离", "自动闭盖", "水箱冲水", "单次清洗", "恢复默认", "自动冲水", "入座润壁", "智能翻盖", "脚部感应"
    };

    private static final String[] FUNC_NAMES = {
            "翻盖", "冲水", "翻圈", "泡泡卫", "烘干", "自洁", "臀洗", "童洗", "妇洗", "节能", "夜间", "照明"
    };

    private static final int[] FUNC_ICONS = {
            IconView.LID, IconView.FLUSH, IconView.RING, IconView.BUBBLE, IconView.DRY, IconView.CLEAN,
            IconView.BIDET, IconView.CHILD, IconView.LADY, IconView.LEAF, IconView.MOON, IconView.LIGHT
    };

    private BleController ble;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Locale.CHINA);
    private final SimpleDateFormat clockSec = new SimpleDateFormat("HH:mm:ss", Locale.US);

    // pages
    private FrameLayout pageHost;
    private ScrollView controlScroll, settingsScroll, logScroll;
    private LinearLayout controlContent, settingsContent, logContent;
    private final TextView[] tabs = new TextView[3];
    private int currentTab;

    // header
    private TextView headerSub, statusPillText;
    private View statusDot;
    private LinearLayout statusPill;

    // device card (connection + status merged into one card)
    private LinearLayout connectedBox, scanBox, deviceBox, showAllRow, scanHintRow;
    private TextView connName, connSub, syncChip, scanBtn, scanHint;
    private Switch showAllSwitch;
    private View deviceLed;
    private ToiletView toiletView;

    // live status + readouts
    private TextView heroMode, heroChip, heroWater, heroSeat, heroWind, heroPressure, lastSyncText;

    // local visual state driven by DP28
    private boolean lidOpen, seatUp, ecoOn, nightOn, lightOn;
    private long lastLocal28At;
    private int lastMode28 = -1;

    // controls
    private final List<View> controlViews = new ArrayList<>();
    private final Map<Integer, List<TextView>> optionButtons = new HashMap<>();
    private final Map<Integer, int[]> optionValues = new HashMap<>();
    private final Map<Integer, Switch> switches = new HashMap<>();
    private final Map<Integer, ToggleTile> toggleTiles = new HashMap<>();
    private final Map<Integer, SeekBar> sliders = new HashMap<>();
    private final Map<Integer, TextView> sliderBadges = new HashMap<>();
    private final Map<Integer, List<TextView>> sliderMarks = new HashMap<>();
    private Switch autoSwitch;
    private TextView settingsName;

    // diagnostics
    private TextView diagnosticsText, diagValue;
    private boolean diagOpen;

    // updates
    private LinearLayout updateBanner;
    private TextView updateBannerText, updateValue;
    private UpdateChecker.Info latestUpdate;
    private File pendingInstall;
    private boolean updateCheckRunning;
    private int localVersionCode;
    private String localVersionName = "";

    // log
    private TextView logText, logCount, logHint;
    private final StringBuilder log = new StringBuilder();
    private int logLines;

    // devices
    private final Map<String, BleController.DeviceItem> devices = new LinkedHashMap<>();
    private final Map<String, TextView> rowNameViews = new HashMap<>();
    private final Map<String, TextView> rowSubViews = new HashMap<>();
    private final Map<String, SignalView> rowSignalViews = new HashMap<>();

    // state
    private final Map<Integer, Long> dp = new HashMap<>();
    private final Map<Integer, String> dpText = new HashMap<>();
    private boolean connected, scanning, updatingUi;
    private String connectedName = "", connectedAddr = "";
    private String autoConnectAddr;
    private Runnable poller;
    private long lastSyncAt;

    // ---------------------------------------------------------------- lifecycle

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("tmc", MODE_PRIVATE);
        localVersionCode = UpdateChecker.localVersionCode(this);
        localVersionName = UpdateChecker.localVersionName(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ble = new BleController(this, this);
        buildUi();
        if (Build.VERSION.SDK_INT >= 31) {
            requestPermissions(new String[]{
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
            }, REQ_PERM);
        } else {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_PERM);
        }
    }

    @Override protected void onDestroy() {
        if (poller != null) ui.removeCallbacks(poller);
        ble.release();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (currentTab != 0) selectTab(0);
        else super.onBackPressed();
    }

    // ---------------------------------------------------------------- ui helpers

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String s, float sp, int color, boolean medium) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable bg(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private GradientDrawable bgStroke(int color, float radius, int strokeColor, float width) {
        GradientDrawable g = bg(color, radius);
        g.setStroke(dp(width), strokeColor);
        return g;
    }

    /** Momentary press feedback: a ripple inside the rounded card, no persistent selection. */
    private RippleDrawable pressable(int color, float radius) {
        return pressable(color, radius, 0x260E8C8C);
    }

    private RippleDrawable pressable(int color, float radius, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                bg(color, radius), bg(SURFACE, radius));
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    private LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private StateListDrawable pillBg(boolean selected, boolean danger) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable pressed = bg(selected ? (danger ? 0xFFC0463F : ACCENT_DARK) : 0xFFE4EDEE, 12);
        GradientDrawable normal = selected ? bg(danger ? DANGER : ACCENT, 12) : bg(0xFFF2F6F7, 12);
        if (!selected) normal.setStroke(dp(1), LINE);
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{}, normal);
        return s;
    }

    private TextView pill(String label, boolean selected, boolean danger, float sp) {
        TextView t = text(label, sp, selected ? WHITE : (danger ? DANGER : INK_SOFT),
                selected || danger);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(3), 0, dp(3), 0);
        t.setBackground(pillBg(selected, danger));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private void stylePill(TextView t, boolean selected, boolean danger) {
        t.setBackground(pillBg(selected, danger));
        t.setTextColor(selected ? WHITE : (danger ? DANGER : INK_SOFT));
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = column();
        c.setBackground(bg(SURFACE, 20));
        c.setElevation(dp(1.2f));
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        parent.addView(c, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        return c;
    }

    private void section(LinearLayout parent, int iconType, String title, String hint) {
        LinearLayout r = row();
        parent.addView(r, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 2, 16, 2, 8));
        IconView ic = new IconView(this);
        ic.setIcon(iconType);
        ic.setTint(ACCENT);
        r.addView(ic, lp(dp(17), dp(17)));
        TextView t = text(title, 12.5f, INK, true);
        t.setLetterSpacing(0.03f);
        t.setPadding(dp(7), 0, 0, 0);
        r.addView(t, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (hint != null) r.addView(text(hint, 10.5f, MUTED, false));
    }

    private void divider(LinearLayout card) {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        card.addView(v, margins(ViewGroup.LayoutParams.MATCH_PARENT, dp(1), 0, 10, 0, 10));
    }

    private ScrollView makePage() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = column();
        content.setPadding(dp(18), dp(2), dp(18), dp(30));
        sv.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return sv;
    }

    private LinearLayout pageContent(ScrollView sv) {
        return (LinearLayout) sv.getChildAt(0);
    }

    private void tintSwitch(Switch s) {
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{-android.R.attr.state_checked}
        };
        s.setThumbTintList(new ColorStateList(states, new int[]{ACCENT, WHITE}));
        s.setTrackTintList(new ColorStateList(states, new int[]{0x660E8C8C, 0xFFC7D4D8}));
    }

    // ---------------------------------------------------------------- build

    private void buildUi() {
        LinearLayout root = column();
        root.setBackgroundColor(BG);
        root.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(buildTabs(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        pageHost = new FrameLayout(this);
        root.addView(pageHost, lp(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        controlScroll = makePage();
        controlContent = pageContent(controlScroll);
        settingsScroll = makePage();
        settingsContent = pageContent(settingsScroll);
        logScroll = makePage();
        logContent = pageContent(logScroll);

        pageHost.addView(controlScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageHost.addView(settingsScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageHost.addView(logScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildControlPage(controlContent);
        buildSettingsPage(settingsContent);
        buildLogPage(logContent);

        setContentView(root);
        selectTab(0);
        updateConnectionUi();
        refreshAllControls();
        setControlsEnabled(false);
        updateHero();
        updateStatusBox();
        ui.postDelayed(this::autoCheckUpdates, 1500);
    }

    private View buildHeader() {
        LinearLayout header = row();
        header.setPadding(dp(20), dp(12), dp(18), dp(6));

        FrameLayout mark = new FrameLayout(this);
        mark.setBackground(bg(ACCENT, 12));
        IconView markIcon = new IconView(this);
        markIcon.setIcon(IconView.TOILET);
        markIcon.setTint(WHITE);
        mark.addView(markIcon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        header.addView(mark, lp(dp(38), dp(38)));

        LinearLayout titles = column();
        titles.setPadding(dp(11), 0, 0, 0);
        TextView title = text("AI马桶智联", 19, INK, true);
        title.setLetterSpacing(-0.01f);
        headerSub = text("智能卫浴 · 本地直连", 10.5f, MUTED, false);
        headerSub.setPadding(0, dp(2), 0, 0);
        titles.addView(title);
        titles.addView(headerSub);
        header.addView(titles, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusPill = row();
        statusPill.setPadding(dp(10), dp(6), dp(10), dp(6));
        statusDot = new View(this);
        statusPill.addView(statusDot, lp(dp(7), dp(7)));
        statusPillText = text("未连接", 11, MUTED, true);
        statusPillText.setPadding(dp(5), 0, 0, 0);
        statusPill.addView(statusPillText);
        statusPill.setOnClickListener(v -> {
            selectTab(0);
            controlScroll.smoothScrollTo(0, 0);
        });
        header.addView(statusPill);
        return header;
    }

    private View buildTabs() {
        LinearLayout holder = column();
        holder.setPadding(dp(18), dp(2), dp(18), dp(10));
        LinearLayout bar = row();
        bar.setBackground(bg(0xFFE9EFF1, 14));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] labels = {"控制", "设置", "日志"};
        for (int i = 0; i < 3; i++) {
            final int index = i;
            TextView t = text(labels[i], 13, MUTED, true);
            t.setGravity(Gravity.CENTER);
            t.setClickable(true);
            t.setFocusable(true);
            t.setOnClickListener(v -> selectTab(index));
            bar.addView(t, lp(0, dp(36), 1f));
            tabs[i] = t;
        }
        holder.addView(bar, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return holder;
    }

    private void selectTab(int index) {
        currentTab = index;
        for (int i = 0; i < tabs.length; i++) {
            boolean sel = i == index;
            tabs[i].setBackground(sel ? bg(SURFACE, 11) : null);
            tabs[i].setElevation(sel ? dp(1.2f) : 0);
            tabs[i].setTextColor(sel ? INK : MUTED);
        }
        controlScroll.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        settingsScroll.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        logScroll.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        if (index == 2) {
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    // ---------------------------------------------------------------- control page

    private void buildControlPage(LinearLayout content) {
        buildUpdateBanner(content);
        buildDeviceCard(content);

        section(content, IconView.TUNE, "功能", "12 项");
        buildFunctionCard(content);

        section(content, IconView.THERMO, "温度调节", "4 项");
        LinearLayout temp = card(content);
        addOptionRow(temp, 24, "水温", new String[]{"关", "35°", "37°", "40°"}, new int[]{0, 350, 370, 400});
        addOptionRow(temp, 25, "座温", new String[]{"关", "35°", "37°", "39°"}, new int[]{0, 350, 370, 390});
        addOptionRow(temp, 26, "风温", new String[]{"1档", "2档", "3档", "4档"}, new int[]{1, 2, 3, 4});
        addOptionRow(temp, 27, "智能温度", new String[]{"关闭", "春秋", "夏", "冬"}, new int[]{0, 1, 2, 4});

        section(content, IconView.DROP, "清洗", "水压、位置与按摩");
        LinearLayout clean = card(content);
        addSliderRow(clean, 29, "清洗水压", IconView.PRESSURE);
        addSliderRow(clean, 30, "清洗位置", IconView.POSITION);
        divider(clean);
        TextView massage = text("按摩模式", 11.5f, MUTED, true);
        massage.setLetterSpacing(0.04f);
        clean.addView(massage, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        LinearLayout mg = column();
        clean.addView(mg);
        addToggleGrid(mg, new int[]{31, 32, 33, 34},
                new int[]{IconView.BIDET, IconView.BUBBLE, IconView.THERMO, IconView.PRESSURE},
                new String[]{"移动清洗", "坐浴模式", "冷热按摩", "强弱按摩"});

        section(content, IconView.SENSOR, "智能感应", null);
        LinearLayout sense = card(content);
        LinearLayout sg = column();
        sense.addView(sg);
        addToggleGrid(sg, new int[]{46, 47, 48, 49},
                new int[]{IconView.FLUSH, IconView.DROP, IconView.LID, IconView.SENSOR},
                new String[]{"自动冲水", "入座润壁", "智能翻盖", "脚部感应"});
    }

    private void buildDeviceCard(LinearLayout parent) {
        LinearLayout c = card(parent);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));

        // ---- device identity + sync state
        LinearLayout head = row();
        deviceLed = new View(this);
        deviceLed.setBackground(bg(0xFFB8C4C8, 8));
        head.addView(deviceLed, lp(dp(8), dp(8)));

        LinearLayout info = column();
        info.setPadding(dp(10), 0, dp(8), 0);
        LinearLayout nameRow = row();
        connName = text("智能马桶", 15.5f, INK, true);
        connName.setOnLongClickListener(v -> {
            if (connected) renameDevice(connectedAddr, connectedName);
            return true;
        });
        nameRow.addView(connName);
        syncChip = text("未连接", 9.5f, MUTED, true);
        syncChip.setPadding(dp(8), dp(3), dp(8), dp(3));
        syncChip.setBackground(bg(0xFFEEF2F3, 8));
        nameRow.addView(syncChip, margins(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 8, 0, 0, 0));
        info.addView(nameRow);
        connSub = text("扫描附近设备，选择 TT 开头的马桶", 10.5f, MUTED, false);
        connSub.setPadding(0, dp(3), 0, 0);
        info.addView(connSub);
        head.addView(info, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(head);

        // ---- live toilet portrait
        FrameLayout stage = new FrameLayout(this);
        stage.setBackground(bg(0xFFE3F1EF, 20));
        c.addView(stage, margins(ViewGroup.LayoutParams.MATCH_PARENT, dp(218), 0, 12, 0, 0));
        toiletView = new ToiletView(this);
        toiletView.setMode(ToiletView.OFF);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(dp(204), dp(204), Gravity.CENTER);
        stage.addView(toiletView, tlp);

        // ---- current function nameplate
        LinearLayout plate = row();
        plate.setPadding(dp(4), dp(10), 0, dp(2));
        LinearLayout plateTexts = column();
        TextView modeLabel = text("当前功能", 9.5f, MUTED, true);
        modeLabel.setLetterSpacing(0.06f);
        plateTexts.addView(modeLabel);
        heroMode = text("未连接", 26, INK, true);
        heroMode.setLetterSpacing(-0.02f);
        plateTexts.addView(heroMode);
        plate.addView(plateTexts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroChip = text("离线", 10, MUTED, true);
        heroChip.setPadding(dp(10), dp(4), dp(10), dp(4));
        heroChip.setBackground(bg(0xFFEEF2F3, 9));
        plate.addView(heroChip);
        c.addView(plate);

        // ---- live readouts
        LinearLayout strip = row();
        strip.setBackground(bg(0xFFF6FAFB, 14));
        strip.setPadding(dp(6), dp(10), dp(6), dp(9));
        heroWater = addReadout(strip, "水温");
        addReadoutSep(strip);
        heroSeat = addReadout(strip, "座温");
        addReadoutSep(strip);
        heroWind = addReadout(strip, "风温");
        addReadoutSep(strip);
        heroPressure = addReadout(strip, "水压");
        c.addView(strip, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));

        lastSyncText = text("最后同步 —", 9.5f, MUTED, false);
        lastSyncText.setPadding(dp(4), dp(7), 0, 0);
        c.addView(lastSyncText);

        // ---- offline: scanning lives in the same card
        scanBox = column();
        c.addView(scanBox);

        scanBtn = pill("开始扫描", true, false, 13.5f);
        scanBtn.setOnClickListener(v -> toggleScan());
        scanBox.addView(scanBtn, margins(ViewGroup.LayoutParams.MATCH_PARENT, dp(46), 0, 10, 0, 0));

        scanHintRow = row();
        scanHintRow.setPadding(dp(4), 0, 0, 0);
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminate(true);
        pb.getIndeterminateDrawable().setTint(ACCENT);
        scanHintRow.addView(pb, lp(dp(14), dp(14)));
        scanHint = text("正在搜索附近设备…", 10.5f, MUTED, false);
        scanHint.setPadding(dp(7), 0, 0, 0);
        scanHintRow.addView(scanHint);
        scanBox.addView(scanHintRow, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 0));

        deviceBox = column();
        scanBox.addView(deviceBox, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));

        showAllRow = row();
        showAllRow.setPadding(dp(4), dp(6), 0, 0);
        showAllSwitch = new Switch(this);
        showAllSwitch.setText("显示全部蓝牙设备");
        showAllSwitch.setTextSize(11);
        showAllSwitch.setTextColor(MUTED);
        tintSwitch(showAllSwitch);
        showAllSwitch.setOnCheckedChangeListener((b, checked) -> rebuildDeviceList());
        showAllRow.addView(showAllSwitch);
        scanBox.addView(showAllRow);

        // ---- connected: maintenance actions in the same card
        connectedBox = column();
        c.addView(connectedBox);

        LinearLayout actions = row();
        actions.setPadding(0, dp(2), 0, 0);
        TextView refresh = pill("刷新状态", false, false, 11.5f);
        refresh.setOnClickListener(v -> ble.sendQuery());
        TextView resync = pill("重新同步", false, false, 11.5f);
        resync.setOnClickListener(v -> ble.resync());
        TextView disc = pill("断开", false, true, 11.5f);
        disc.setOnClickListener(v -> ble.disconnect());
        actions.addView(refresh, margins(0, dp(38), 0, 0, 4, 0));
        ((LinearLayout.LayoutParams) refresh.getLayoutParams()).weight = 1f;
        actions.addView(resync, margins(0, dp(38), 2, 0, 2, 0));
        ((LinearLayout.LayoutParams) resync.getLayoutParams()).weight = 1f;
        actions.addView(disc, margins(0, dp(38), 4, 0, 0, 0));
        ((LinearLayout.LayoutParams) disc.getLayoutParams()).weight = 1f;
        controlViews.add(refresh);
        controlViews.add(resync);
        controlViews.add(disc);
        connectedBox.addView(actions, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 0));
    }

    private TextView addReadout(LinearLayout strip, String label) {
        LinearLayout col = column();
        col.setGravity(Gravity.CENTER);
        TextView v = text("—", 16, INK, true);
        v.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        v.setGravity(Gravity.CENTER);
        TextView l = text(label, 8.5f, MUTED, false);
        l.setGravity(Gravity.CENTER);
        l.setLetterSpacing(0.06f);
        l.setPadding(0, dp(2), 0, 0);
        col.addView(v);
        col.addView(l);
        strip.addView(col, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return v;
    }

    private void addReadoutSep(LinearLayout strip) {
        View v = new View(this);
        v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(1), dp(24));
        p.topMargin = dp(3);
        strip.addView(v, p);
    }

    private void buildFunctionCard(LinearLayout parent) {
        LinearLayout c = card(parent);
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout grid = column();
        c.addView(grid);
        for (int r = 0; r < 4; r++) {
            LinearLayout line = row();
            grid.addView(line, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 0));
            for (int col = 0; col < 3; col++) {
                int index = r * 3 + col;
                LinearLayout tile = column();
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(4), dp(10), dp(4), dp(9));
                tile.setBackground(pressable(NEUTRAL, 16));
                tile.setClickable(true);
                tile.setFocusable(true);
                final int mode = index + 1;
                final String funcName = FUNC_NAMES[index];
                tile.setOnClickListener(v -> {
                    if (send(28, mode)) toast("已发送 · " + funcName);
                });

                FrameLayout iconBox = new FrameLayout(this);
                iconBox.setBackground(bg(SURFACE, 20));
                IconView icon = new IconView(this);
                icon.setIcon(FUNC_ICONS[index]);
                icon.setTint(INK_SOFT);
                iconBox.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
                tile.addView(iconBox, lp(dp(40), dp(40)));

                TextView label = text(FUNC_NAMES[index], 10.5f, INK, false);
                label.setPadding(0, dp(6), 0, 0);
                tile.addView(label);
                line.addView(tile, margins(0, ViewGroup.LayoutParams.WRAP_CONTENT, 4, 4, 4, 4));
                ((LinearLayout.LayoutParams) tile.getLayoutParams()).weight = 1f;

                controlViews.add(tile);
            }
        }

        LinearLayout stop = row();
        stop.setPadding(dp(14), dp(11), dp(14), dp(11));
        stop.setBackground(pressable(DANGER_SOFT, 13, 0x26D9534F));
        stop.setClickable(true);
        stop.setFocusable(true);

        FrameLayout stopIconBox = new FrameLayout(this);
        stopIconBox.setBackground(bg(0x14D9534F, 20));
        IconView stopIcon = new IconView(this);
        stopIcon.setIcon(IconView.STOP);
        stopIcon.setTint(DANGER);
        stopIconBox.addView(stopIcon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        stop.addView(stopIconBox, lp(dp(38), dp(38)));

        LinearLayout stopTexts = column();
        stopTexts.setPadding(dp(12), 0, 0, 0);
        TextView stopTitle = text("停止当前动作", 12.5f, DANGER, true);
        TextView stopHint = text("结束清洗、烘干等动作，不会关机", 9.5f, MUTED, false);
        stopHint.setPadding(0, dp(3), 0, 0);
        stopTexts.addView(stopTitle);
        stopTexts.addView(stopHint);
        stop.addView(stopTexts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        stop.setOnClickListener(v -> {
            if (send(28, 0)) toast("已发送停止指令");
        });
        c.addView(stop, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));
        controlViews.add(stop);
    }

    private void addOptionRow(LinearLayout card, int dpId, String title, String[] labels, int[] values) {
        LinearLayout row = row();
        row.setPadding(0, dp(4), 0, dp(4));
        TextView label = text(title, 12.5f, INK, false);
        row.addView(label, lp(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout opts = row();
        row.addView(opts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        List<TextView> list = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            final int value = values[i];
            TextView p = pill(labels[i], false, false, labels.length > 4 ? 10.5f : 11.5f);
            p.setOnClickListener(v -> send(dpId, value));
            opts.addView(p, margins(0, dp(34), 3, 0, 3, 0));
            ((LinearLayout.LayoutParams) p.getLayoutParams()).weight = 1f;
            list.add(p);
            controlViews.add(p);
        }
        card.addView(row);
        optionButtons.put(dpId, list);
        optionValues.put(dpId, values);
        refreshOption(dpId);
    }

    private void addSliderRow(LinearLayout card, int dpId, String title, int iconType) {
        LinearLayout head = row();
        head.setPadding(0, dp(4), 0, dp(2));
        IconView ic = new IconView(this);
        ic.setIcon(iconType);
        ic.setTint(ACCENT);
        head.addView(ic, lp(dp(15), dp(15)));
        TextView t = text(title, 12.5f, INK, false);
        t.setPadding(dp(6), 0, 0, 0);
        head.addView(t, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = text("2 档", 10.5f, ACCENT, true);
        badge.setBackground(bg(ACCENT_SOFT, 8));
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        head.addView(badge);
        card.addView(head);
        sliderBadges.put(dpId, badge);

        SeekBar sb = new SeekBar(this);
        sb.setMax(3);
        sb.setProgress(1);
        sb.setSplitTrack(false);
        sb.setPadding(dp(10), 0, dp(10), 0);
        sb.setProgressDrawable(seekTrack());
        sb.setThumb(seekThumb());
        sb.setThumbOffset(0);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) return;
                updateSliderVisual(dpId, progress + 1);
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                if (!updatingUi) send(dpId, seekBar.getProgress() + 1);
            }
        });
        card.addView(sb, margins(ViewGroup.LayoutParams.MATCH_PARENT, dp(34), 0, 2, 0, 0));
        sliders.put(dpId, sb);
        controlViews.add(sb);

        LinearLayout marks = row();
        List<TextView> markList = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            TextView m = text(i + "档", 9, MUTED, false);
            m.setGravity(Gravity.CENTER);
            marks.addView(m, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            markList.add(m);
        }
        card.addView(marks, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 2));
        sliderMarks.put(dpId, markList);
        refreshSlider(dpId);
    }

    private void updateSliderVisual(int dpId, int value) {
        value = Math.max(1, Math.min(4, value));
        TextView badge = sliderBadges.get(dpId);
        if (badge != null) badge.setText(value + " 档");
        List<TextView> marks = sliderMarks.get(dpId);
        if (marks != null) {
            for (int i = 0; i < marks.size(); i++) {
                boolean on = i + 1 == value;
                marks.get(i).setTextColor(on ? ACCENT : MUTED);
                marks.get(i).setTypeface(Typeface.create(
                        on ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            }
        }
    }

    private void refreshSlider(int dpId) {
        SeekBar sb = sliders.get(dpId);
        if (sb == null) return;
        Long v = dp.get(dpId);
        int value = v == null ? sb.getProgress() + 1 : (int) (long) v;
        updatingUi = true;
        sb.setProgress(Math.max(0, Math.min(3, value - 1)));
        updatingUi = false;
        updateSliderVisual(dpId, value);
    }

    private android.graphics.drawable.Drawable seekTrack() {
        GradientDrawable back = new GradientDrawable();
        back.setColor(0xFFE1E9EB);
        back.setCornerRadius(dp(4));
        back.setSize(0, dp(7));
        GradientDrawable prog = new GradientDrawable();
        prog.setColor(ACCENT);
        prog.setCornerRadius(dp(4));
        prog.setSize(0, dp(7));
        android.graphics.drawable.ClipDrawable clip = new android.graphics.drawable.ClipDrawable(
                prog, Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL);
        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{back, clip});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        return layers;
    }

    private android.graphics.drawable.Drawable seekThumb() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(WHITE);
        g.setStroke(dp(2), ACCENT);
        g.setSize(dp(20), dp(20));
        return g;
    }

    private void addToggleGrid(LinearLayout parent, int[] ids, int[] icons, String[] labels) {
        for (int r = 0; r < 2; r++) {
            LinearLayout line = row();
            parent.addView(line);
            for (int c = 0; c < 2; c++) {
                int i = r * 2 + c;
                ToggleTile tile = makeToggleTile(ids[i], icons[i], labels[i]);
                line.addView(tile.root, margins(0, ViewGroup.LayoutParams.WRAP_CONTENT,
                        c == 0 ? 0 : 4, 4, c == 0 ? 4 : 0, 4));
                ((LinearLayout.LayoutParams) tile.root.getLayoutParams()).weight = 1f;
                toggleTiles.put(ids[i], tile);
                controlViews.add(tile.root);
            }
        }
    }

    private ToggleTile makeToggleTile(int dpId, int iconType, String label) {
        LinearLayout root = column();
        root.setBackground(bg(NEUTRAL, 16));
        root.setPadding(dp(11), dp(10), dp(11), dp(10));
        root.setClickable(true);
        root.setFocusable(true);
        root.setOnClickListener(v -> toggleDp(dpId));

        LinearLayout top = row();
        FrameLayout iconBox = new FrameLayout(this);
        iconBox.setBackground(bg(SURFACE, 17));
        IconView icon = new IconView(this);
        icon.setIcon(iconType);
        icon.setTint(INK_SOFT);
        iconBox.addView(icon, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        top.addView(iconBox, lp(dp(34), dp(34)));
        top.addView(new View(this), lp(0, 1, 1f));
        TextView state = text("关", 9.5f, MUTED, true);
        state.setPadding(dp(7), dp(2), dp(7), dp(2));
        state.setBackground(bg(0xFFEEF3F4, 8));
        top.addView(state);
        root.addView(top);

        TextView name = text(label, 11.5f, INK, true);
        name.setPadding(0, dp(8), 0, 0);
        root.addView(name);
        return new ToggleTile(root, iconBox, icon, name, state, dpId);
    }

    // ---------------------------------------------------------------- settings page

    private void buildSettingsPage(LinearLayout content) {
        section(content, IconView.TUNE, "设备", null);
        LinearLayout deviceCard = card(content);

        LinearLayout nameRow = row();
        nameRow.setPadding(0, dp(8), 0, dp(8));
        TextView nameTitle = text("设备名称", 13, INK, false);
        nameRow.addView(nameTitle, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        settingsName = text("—", 11.5f, MUTED, false);
        nameRow.addView(settingsName);
        IconView chev = new IconView(this);
        chev.setIcon(IconView.RENAME);
        chev.setTint(MUTED);
        nameRow.addView(chev, margins(dp(15), dp(15), 8, 0, 0, 0));
        nameRow.setClickable(true);
        nameRow.setFocusable(true);
        nameRow.setOnClickListener(v -> {
            if (connected) renameDevice(connectedAddr, connectedName);
            else toast("请先连接设备");
        });
        deviceCard.addView(nameRow);
        controlViews.add(nameRow);

        addLocalAutoRow(deviceCard);
        addSwitchRow(deviceCard, 35, "设备自动连接附近设备", "由马桶固件执行");
        addSwitchRow(deviceCard, 1, "电源", "整机开关");

        LinearLayout addrRow = row();
        addrRow.setPadding(0, dp(8), 0, dp(8));
        addrRow.addView(text("设备地址", 13, INK, false),
                lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView addrValue = text("—", 11, MUTED, false);
        addrRow.addView(addrValue);
        deviceCard.addView(addrRow);

        section(content, IconView.DROP, "功能设置", null);
        LinearLayout funcCard = card(content);
        addSwitchRow(funcCard, 36, "模拟人体入座", "用于测试感应功能");
        addSwitchRow(funcCard, 37, "入座启动泡泡", null);
        addSwitchRow(funcCard, 38, "UV 紫外线杀菌", null);
        addSwitchRow(funcCard, 39, "语音系统", null);
        divider(funcCard);
        addOptionRow(funcCard, 40, "冲水方式", new String[]{"烘干前", "离座后"}, new int[]{0, 1});
        addOptionRow(funcCard, 41, "雷达感应", new String[]{"1档", "2档", "3档", "4档", "5档"}, new int[]{1, 2, 3, 4, 5});
        addOptionRow(funcCard, 42, "自动闭盖", new String[]{"0分", "1分", "2分", "5分"}, new int[]{0, 60, 120, 300});
        addOptionRow(funcCard, 43, "水箱冲水", new String[]{"1分", "2分", "3分", "4分"}, new int[]{60, 120, 180, 240});
        addOptionRow(funcCard, 44, "单次清洗", new String[]{"60s", "90s", "120s", "240s"}, new int[]{60, 90, 120, 240});

        section(content, IconView.RESET, "维护", null);
        LinearLayout maint = card(content);
        TextView resetTitle = text("恢复默认设置", 13, DANGER, true);
        maint.addView(resetTitle, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 4));
        TextView resetSub = text("将马桶恢复到出厂默认参数", 10.5f, MUTED, false);
        maint.addView(resetSub);
        maint.setOnClickListener(v -> confirmReset());
        maint.setClickable(true);
        maint.setFocusable(true);
        controlViews.add(maint);

        section(content, IconView.DOWNLOAD, "更新", null);
        LinearLayout updateCard = card(content);
        LinearLayout checkRow = row();
        checkRow.setPadding(0, dp(8), 0, dp(8));
        LinearLayout checkTexts = column();
        checkTexts.addView(text("检查更新", 13, INK, false));
        checkTexts.addView(text("从 GitHub Releases 获取最新版本", 10.5f, MUTED, false));
        checkRow.addView(checkTexts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        updateValue = text("—", 11, MUTED, false);
        checkRow.addView(updateValue);
        IconView updChev = new IconView(this);
        updChev.setIcon(IconView.CHEVRON);
        updChev.setTint(MUTED);
        checkRow.addView(updChev, margins(dp(14), dp(14), 8, 0, 0, 0));
        checkRow.setClickable(true);
        checkRow.setFocusable(true);
        checkRow.setOnClickListener(v -> checkUpdates(true));
        updateCard.addView(checkRow);
        addInfoRow(updateCard, "当前版本", localVersionName + " (" + localVersionCode + ")");
        addInfoRow(updateCard, "更新来源", "GitHub · 公开仓库");

        section(content, IconView.INFO, "诊断", null);
        LinearLayout diagCard = card(content);
        LinearLayout diagRow = row();
        diagRow.setPadding(0, dp(6), 0, dp(6));
        diagRow.addView(text("全部状态", 13, INK, false),
                lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        diagValue = text("展开", 11, MUTED, false);
        diagRow.addView(diagValue);
        IconView chev2 = new IconView(this);
        chev2.setIcon(IconView.CHEVRON);
        chev2.setTint(MUTED);
        diagRow.addView(chev2, margins(dp(14), dp(14), 8, 0, 0, 0));
        diagCard.addView(diagRow);
        diagnosticsText = text("连接后显示全部数据点", 10.5f, MUTED, false);
        diagnosticsText.setTypeface(Typeface.MONOSPACE);
        diagnosticsText.setLineSpacing(dp(2), 1f);
        diagnosticsText.setBackground(bg(NEUTRAL, 12));
        diagnosticsText.setPadding(dp(12), dp(10), dp(12), dp(10));
        diagnosticsText.setVisibility(View.GONE);
        diagCard.addView(diagnosticsText, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));
        diagRow.setClickable(true);
        diagRow.setFocusable(true);
        diagRow.setOnClickListener(v -> {
            diagOpen = !diagOpen;
            diagnosticsText.setVisibility(diagOpen ? View.VISIBLE : View.GONE);
            diagValue.setText(diagOpen ? "收起" : "展开");
        });
        divider(diagCard);
        addInfoRow(diagCard, "通信协议", "BLE · 1910 / 2B10 / 2B11");
        addInfoRow(diagCard, "产品 PID", "q3s6ps");
        addInfoRow(diagCard, "应用版本", localVersionName + " (" + localVersionCode + ")");

        TextView footer = text("本地直连 · 无云端 · 仅供本人设备使用", 10, MUTED, false);
        footer.setGravity(Gravity.CENTER);
        content.addView(footer, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 20, 0, 8));

        this.addrValue = addrValue;
    }

    private TextView addrValue;

    private void addLocalAutoRow(LinearLayout card) {
        LinearLayout row = row();
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout texts = column();
        texts.addView(text("启动时自动连接", 13, INK, false));
        texts.addView(text("打开 APP 后自动查找上次的设备", 10.5f, MUTED, false));
        row.addView(texts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        autoSwitch = new Switch(this);
        tintSwitch(autoSwitch);
        autoSwitch.setChecked(prefs.getBoolean("auto", false));
        autoSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (!updatingUi) prefs.edit().putBoolean("auto", checked).apply();
        });
        row.addView(autoSwitch);
        card.addView(row);
    }

    private void addSwitchRow(LinearLayout card, int dpId, String title, String subtitle) {
        LinearLayout row = row();
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout texts = column();
        texts.addView(text(title, 13, INK, false));
        if (subtitle != null) {
            TextView sub = text(subtitle, 10.5f, MUTED, false);
            sub.setPadding(0, dp(2), 0, 0);
            texts.addView(sub);
        }
        row.addView(texts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch s = new Switch(this);
        tintSwitch(s);
        s.setOnCheckedChangeListener((b, checked) -> {
            if (!updatingUi) send(dpId, checked ? 1 : 0);
        });
        row.addView(s);
        card.addView(row);
        switches.put(dpId, s);
        controlViews.add(s);
        refreshSwitch(dpId);
    }

    private void addInfoRow(LinearLayout card, String title, String value) {
        LinearLayout row = row();
        row.setPadding(0, dp(6), 0, dp(6));
        row.addView(text(title, 12.5f, INK, false),
                lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(value, 10.5f, MUTED, false));
        card.addView(row);
    }

    // ---------------------------------------------------------------- log page

    private void buildLogPage(LinearLayout content) {
        LinearLayout top = row();
        top.setPadding(0, dp(8), 0, dp(10));
        IconView ic = new IconView(this);
        ic.setIcon(IconView.LOG);
        ic.setTint(ACCENT);
        top.addView(ic, lp(dp(18), dp(18)));
        TextView title = text("通信日志", 13.5f, INK, true);
        title.setPadding(dp(7), 0, 0, 0);
        top.addView(title);
        logCount = text("0 条", 10.5f, MUTED, false);
        logCount.setPadding(dp(8), dp(2), 0, 0);
        top.addView(logCount, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView copy = pill("复制", false, false, 11);
        copy.setPadding(dp(12), 0, dp(12), 0);
        copy.setOnClickListener(v -> copyLog());
        top.addView(copy, lp(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32)));
        TextView clear = pill("清空", false, true, 11);
        clear.setPadding(dp(12), 0, dp(12), 0);
        clear.setOnClickListener(v -> clearLog());
        top.addView(clear, margins(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32), 6, 0, 0, 0));
        content.addView(top);

        LinearLayout logCard = card(content);
        logText = text("", 9.5f, INK_SOFT, false);
        logText.setTypeface(Typeface.MONOSPACE);
        logText.setLineSpacing(dp(2), 1f);
        logText.setTextIsSelectable(true);
        logText.setBackground(bg(NEUTRAL, 12));
        logText.setPadding(dp(12), dp(10), dp(12), dp(10));
        logText.setMinHeight(dp(380));
        logCard.addView(logText, lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        logHint = text("→ 发送报文　　← 接收报文　　其余为连接状态", 10, MUTED, false);
        logHint.setPadding(dp(2), dp(10), 0, 0);
        content.addView(logHint);
    }

    private void appendLog(String prefix, String line) {
        String entry = clockSec.format(new Date()) + "  " + prefix + line;
        log.append(entry).append('\n');
        logLines++;
        if (log.length() > 16000) {
            log.delete(0, log.length() - 16000);
            logLines = 0;
            for (int i = 0; i < log.length(); i++) if (log.charAt(i) == '\n') logLines++;
        }
        if (logText != null) logText.setText(log.toString());
        if (logCount != null) logCount.setText(logLines + " 条");
        if (currentTab == 2 && logScroll != null) {
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    private void clearLog() {
        log.setLength(0);
        logLines = 0;
        if (logText != null) logText.setText("");
        if (logCount != null) logCount.setText("0 条");
    }

    private void copyLog() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("log", log.toString()));
            toast("日志已复制");
        }
    }

    // ---------------------------------------------------------------- connection ui

    private void toggleScan() {
        if (ble.isScanning()) ble.stopScan();
        else {
            devices.clear();
            rebuildDeviceList();
            ble.startScan();
        }
    }

    private void updateConnectionUi() {
        if (connectedBox == null) return;
        connectedBox.setVisibility(connected ? View.VISIBLE : View.GONE);
        scanBox.setVisibility(connected ? View.GONE : View.VISIBLE);
        scanBtn.setText(scanning ? "停止扫描" : "开始扫描");
        scanHintRow.setVisibility(scanning ? View.VISIBLE : View.GONE);
        showAllRow.setVisibility(scanning || !devices.isEmpty() ? View.VISIBLE : View.GONE);
        headerSub.setText(connected && !connectedName.isEmpty()
                ? connectedName : "智能卫浴 · 本地直连");
        if (connected) {
            connName.setText(connectedName.isEmpty() ? "已连接" : connectedName);
            connSub.setText(connectedAddr + " · 长按名称可改名");
            if (settingsName != null) settingsName.setText(connectedName);
            if (addrValue != null) addrValue.setText(connectedAddr);
        } else {
            connName.setText("智能马桶");
            connSub.setText("扫描附近设备，选择 TT 开头的马桶");
            if (settingsName != null) settingsName.setText("—");
            if (addrValue != null) addrValue.setText("—");
        }
        if (deviceLed != null) {
            deviceLed.setBackground(bg(connected ? GREEN : scanning ? ACCENT : 0xFFB8C4C8, 8));
        }
        if (toiletView != null) {
            toiletView.setMode(connected ? ToiletView.CONNECTED
                    : scanning ? ToiletView.SCAN : ToiletView.OFF);
        }
        if (connected) setHeaderPill("已连接", GREEN_SOFT, GREEN, GREEN);
        else if (scanning) setHeaderPill("扫描中", ACCENT_SOFT, ACCENT, ACCENT);
        else setHeaderPill("未连接", 0xFFEEF2F3, MUTED, 0xFFB8C4C8);
    }

    private void setHeaderPill(String label, int bgColor, int fgColor, int dotColor) {
        statusPill.setBackground(bg(bgColor, 20));
        statusPillText.setText(label);
        statusPillText.setTextColor(fgColor);
        statusDot.setBackground(bg(dotColor, 10));
    }

    private void setSyncChip(String label, int bgColor, int fgColor) {
        syncChip.setText(label);
        syncChip.setTextColor(fgColor);
        syncChip.setBackground(bg(bgColor, 8));
    }

    private void rebuildDeviceList() {
        if (deviceBox == null) return;
        deviceBox.removeAllViews();
        rowNameViews.clear();
        rowSubViews.clear();
        rowSignalViews.clear();
        boolean all = showAllSwitch != null && showAllSwitch.isChecked();
        List<BleController.DeviceItem> list = new ArrayList<>(devices.values());
        list.sort((a, b) -> {
            if (a.toilet != b.toilet) return a.toilet ? -1 : 1;
            return Integer.compare(b.rssi, a.rssi);
        });
        int shown = 0;
        for (BleController.DeviceItem it : list) {
            if (!all && !it.toilet) continue;
            if (shown++ >= 40) break;
            deviceBox.addView(deviceRow(it));
        }
        if (shown == 0) {
            TextView t = text(scanning ? "正在搜索附近设备…" : "未发现适配设备，点击上方按钮重新扫描",
                    11, MUTED, false);
            t.setPadding(dp(4), dp(10), 0, dp(4));
            deviceBox.addView(t);
        }
        if (showAllRow != null) {
            showAllRow.setVisibility(scanning || shown > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private View deviceRow(BleController.DeviceItem it) {
        LinearLayout box = row();
        box.setBackground(bg(NEUTRAL, 14));
        box.setPadding(dp(10), dp(9), dp(10), dp(9));
        box.setLayoutParams(margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));

        FrameLayout av = new FrameLayout(this);
        av.setBackground(bg(it.toilet ? ACCENT_SOFT : 0xFFEDF2F3, 18));
        if (it.toilet) {
            TextView tt = text("TT", 10.5f, ACCENT, true);
            tt.setGravity(Gravity.CENTER);
            av.addView(tt, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            IconView bt = new IconView(this);
            bt.setIcon(IconView.BLUETOOTH);
            bt.setTint(MUTED);
            av.addView(bt, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        }
        box.addView(av, lp(dp(36), dp(36)));

        LinearLayout texts = column();
        texts.setPadding(dp(10), 0, dp(6), 0);
        String custom = prefs.getString("name:" + it.address, "");
        String name = custom.isEmpty()
                ? (it.name == null || it.name.isEmpty() ? "未知设备" : it.name) : custom;
        TextView nameView = text("", 13.5f, it.toilet ? INK : INK_SOFT, true);
        nameView.setText(deviceTitle(name, it.toilet));
        TextView subView = text(it.address + "   " + it.rssi + " dBm", 9.5f, MUTED, false);
        subView.setPadding(0, dp(2), 0, 0);
        texts.addView(nameView);
        texts.addView(subView);
        box.addView(texts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        SignalView signal = new SignalView(this);
        signal.setRssi(it.rssi);
        signal.setColors(it.toilet ? ACCENT : MUTED, LINE);
        box.addView(signal, margins(dp(18), dp(14), 4, 0, 8, 0));

        TextView conn = text("连接", 10.5f, it.toilet ? ACCENT : MUTED, true);
        conn.setPadding(dp(10), dp(4), dp(10), dp(4));
        conn.setBackground(bg(it.toilet ? ACCENT_SOFT : 0xFFEEF2F3, 9));
        box.addView(conn);

        rowNameViews.put(it.address, nameView);
        rowSubViews.put(it.address, subView);
        rowSignalViews.put(it.address, signal);

        box.setOnClickListener(v -> {
            if (connected) return;
            toast("正在连接 " + name);
            ble.connect(it.device);
        });
        box.setOnLongClickListener(v -> {
            renameDevice(it.address, name);
            return true;
        });
        return box;
    }

    private CharSequence deviceTitle(String name, boolean toilet) {
        if (!toilet) return name;
        SpannableStringBuilder sb = new SpannableStringBuilder(name);
        int start = sb.length();
        sb.append("   适配");
        sb.setSpan(new ForegroundColorSpan(ACCENT), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(0.78f), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    private void renameDevice(String addr, String current) {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setText(current);
        et.setSelection(et.getText().length());
        et.setPadding(dp(18), dp(10), dp(18), dp(10));
        new AlertDialog.Builder(this)
                .setTitle("修改设备名称")
                .setView(et)
                .setPositiveButton("保存", (d, w) -> {
                    String n = et.getText().toString().trim();
                    prefs.edit().putString("name:" + addr, n).apply();
                    if (addr.equals(connectedAddr)) {
                        connectedName = n;
                        updateConnectionUi();
                    }
                    rebuildDeviceList();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------------------------------------------------------- commands / state

    private boolean send(int dpId, int value) {
        if (!connected) {
            toast("请先连接设备");
            return false;
        }
        dp.put(dpId, (long) value);
        dpText.remove(dpId);
        if (dpId == 28) {
            lastLocal28At = System.currentTimeMillis();
            toiletAction(value);
        }
        applyDp(dpId, (long) value);
        ble.sendDp(dpId, value);
        if (dpId == 27) {
            if (value == 1) { ble.sendDp(24, 370); ble.sendDp(25, 370); ble.sendDp(26, 3); }
            else if (value == 2) { ble.sendDp(24, 0); ble.sendDp(25, 0); ble.sendDp(26, 1); }
            else if (value == 4) { ble.sendDp(24, 400); ble.sendDp(25, 390); ble.sendDp(26, 4); }
            if (value == 1 || value == 2 || value == 4) {
                dp.put(24, (long) (value == 1 ? 370 : value == 2 ? 0 : 400));
                dp.put(25, (long) (value == 1 ? 370 : value == 2 ? 0 : 390));
                dp.put(26, (long) (value == 1 ? 3 : value == 2 ? 1 : 4));
                refreshOption(24);
                refreshOption(25);
                refreshOption(26);
            }
        }
        updateStatusBox();
        updateHero();
        return true;
    }

    private void toggleDp(int dpId) {
        long cur = dp.containsKey(dpId) ? dp.get(dpId) : 0;
        send(dpId, cur == 1 ? 0 : 1);
    }

    /** Every function tile drives the portrait: 12 tiles, 12 visual reactions. */
    private void toiletAction(int mode) {
        lastMode28 = mode;
        if (toiletView == null) return;
        if (mode != 0) toiletView.stopEffects();
        // bowl actions play with the lid open so the effect is visible
        if ((mode == 2 || mode == 4 || (mode >= 5 && mode <= 9)) && !lidOpen) {
            lidOpen = true;
            toiletView.setLidOpen(true);
        }
        switch (mode) {
            case 0:
                toiletView.stopEffects();
                break;
            case 1: // 翻盖
                lidOpen = !lidOpen;
                toiletView.setLidOpen(lidOpen);
                break;
            case 2: // 冲水
                toiletView.playFlush();
                break;
            case 3: // 翻圈
                seatUp = !seatUp;
                toiletView.setSeatUp(seatUp);
                break;
            case 4: // 泡泡卫
                toiletView.playBubbles();
                break;
            case 5: // 烘干
                toiletView.playDry();
                break;
            case 6: // 自洁
                toiletView.playWash(0);
                toiletView.playBubbles();
                break;
            case 7: // 臀洗
                toiletView.playWash(0);
                break;
            case 8: // 童洗
                toiletView.playWash(1);
                break;
            case 9: // 妇洗
                toiletView.playWash(2);
                break;
            case 10: // 节能
                ecoOn = !ecoOn;
                toiletView.setEco(ecoOn);
                break;
            case 11: // 夜间
                nightOn = !nightOn;
                toiletView.setNight(nightOn);
                break;
            case 12: // 照明
                lightOn = !lightOn;
                toiletView.setLight(lightOn);
                break;
        }
    }

    private void applyDp(int id, Object v) {
        if (v instanceof Long) dp.put(id, (Long) v);
        else dpText.put(id, String.valueOf(v));
        switch (id) {
            case 1: case 35: case 36: case 37: case 38: case 39:
                refreshSwitch(id);
                break;
            case 31: case 32: case 33: case 34:
            case 46: case 47: case 48: case 49:
                refreshToggle(id);
                break;
            case 24: case 25: case 26: case 27:
            case 40: case 41: case 42: case 43: case 44:
                refreshOption(id);
                break;
            case 28: {
                // Function tiles are momentary buttons. The device echo only
                // drives the portrait for functions we did not just trigger.
                int m = (int) (long) (Long) v;
                long now = System.currentTimeMillis();
                if (m != lastMode28 && now - lastLocal28At > 1200) {
                    if (m == 0) {
                        if (toiletView != null) toiletView.stopEffects();
                    } else if (m >= 2 && m <= 9) {
                        toiletAction(m);
                    }
                    lastMode28 = m;
                }
                break;
            }
            case 29: case 30:
                refreshSlider(id);
                break;
        }
        updateStatusBox();
        updateHero();
    }

    private void refreshOption(int id) {
        List<TextView> list = optionButtons.get(id);
        int[] vals = optionValues.get(id);
        if (list == null || vals == null) return;
        Long cur = dp.get(id);
        for (int i = 0; i < list.size(); i++) {
            stylePill(list.get(i), cur != null && cur == vals[i], false);
        }
    }

    private void refreshToggle(int id) {
        ToggleTile t = toggleTiles.get(id);
        if (t == null) return;
        boolean on = dp.containsKey(id) && dp.get(id) == 1L;
        t.root.setBackground(bg(on ? ACCENT_SOFT : NEUTRAL, 16));
        t.icon.setTint(on ? ACCENT : INK_SOFT);
        t.label.setTextColor(on ? ACCENT : INK);
        t.state.setText(on ? "开" : "关");
        t.state.setTextColor(on ? ACCENT : MUTED);
        t.state.setBackground(bg(on ? ACCENT_SOFT2 : 0xFFEEF3F4, 8));
    }

    private void refreshSwitch(int id) {
        Switch s = switches.get(id);
        if (s == null) return;
        updatingUi = true;
        s.setChecked(dp.containsKey(id) && dp.get(id) == 1L);
        updatingUi = false;
    }

    private void refreshAllControls() {
        for (int id : optionButtons.keySet()) refreshOption(id);
        for (int id : switches.keySet()) refreshSwitch(id);
        for (int id : toggleTiles.keySet()) refreshToggle(id);
        for (int id : sliders.keySet()) refreshSlider(id);
        updateHero();
    }

    private void setControlsEnabled(boolean enabled) {
        for (View v : controlViews) {
            v.setEnabled(enabled);
            v.setAlpha(enabled ? 1f : 0.5f);
        }
        for (Switch s : switches.values()) {
            s.setEnabled(enabled);
            s.setAlpha(enabled ? 1f : 0.5f);
        }
    }

    private void updateHero() {
        if (heroMode == null) return;
        if (!connected) {
            heroMode.setText("未连接");
            setHeroChip("离线", 0xFFEEF2F3, MUTED);
            heroWater.setText("—");
            heroSeat.setText("—");
            heroWind.setText("—");
            heroPressure.setText("—");
            lastSyncText.setText("最后同步 —");
            return;
        }
        Long mode = dp.get(28);
        if (mode == null) {
            heroMode.setText("同步中…");
            setHeroChip("等待数据", WARM_SOFT, WARM);
        } else if (mode == 0) {
            heroMode.setText("待机");
            setHeroChip("待机", 0xFFEEF2F3, INK_SOFT);
        } else {
            heroMode.setText(friendly(28, mode));
            setHeroChip("运行中", ACCENT, WHITE);
        }
        heroWater.setText(dpValue(24, 0));
        heroSeat.setText(dpValue(25, 0));
        heroWind.setText(dpValue(26, 1));
        heroPressure.setText(dpValue(29, 1));
        lastSyncText.setText(lastSyncAt == 0 ? "最后同步 —"
                : "最后同步 " + clock.format(new Date(lastSyncAt)));
    }

    private void setHeroChip(String label, int bgColor, int fgColor) {
        heroChip.setText(label);
        heroChip.setTextColor(fgColor);
        heroChip.setBackground(bg(bgColor, 9));
    }

    private String dpValue(int id, int def) {
        Long v = dp.get(id);
        if (v == null) return "—";
        return friendly(id, v);
    }

    private void updateStatusBox() {
        if (diagnosticsText == null) return;
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (int id = 1; id <= 49; id++) {
            boolean hasNum = dp.containsKey(id);
            boolean hasText = dpText.containsKey(id);
            if (!hasNum && !hasText) continue;
            if (shown++ > 0) sb.append('\n');
            String name = id < DP_NAMES.length && !DP_NAMES[id].isEmpty()
                    ? DP_NAMES[id] : ("DP" + id);
            sb.append(String.format(Locale.US, "%02d", id)).append("  ")
                    .append(name).append("：");
            sb.append(hasText ? dpText.get(id) : friendly(id, dp.get(id)));
        }
        if (shown == 0) {
            diagnosticsText.setText(connected ? "已连接，等待设备状态…" : "连接后显示全部数据点");
            diagnosticsText.setTextColor(MUTED);
        } else {
            diagnosticsText.setText(sb.toString().trim());
            diagnosticsText.setTextColor(INK_SOFT);
        }
    }

    private String friendly(int id, Long v) {
        if (v == null) return "—";
        int x = (int) (long) v;
        switch (id) {
            case 1: case 31: case 32: case 33: case 34:
            case 35: case 36: case 37: case 38: case 39:
            case 46: case 47: case 48: case 49:
                return x == 1 ? "开" : "关";
            case 24: case 25:
                return x == 0 ? "关" : (x / 10) + "°";
            case 26: case 29: case 30: case 41:
                return x + "档";
            case 27:
                return x == 0 ? "关闭" : x == 1 ? "春秋" : x == 2 ? "夏" : "冬";
            case 28:
                return x == 0 ? "停止" : (x >= 1 && x <= FUNC_NAMES.length ? FUNC_NAMES[x - 1] : String.valueOf(x));
            case 40:
                return x == 0 ? "烘干前冲水" : "离座后冲水";
            case 42: case 43:
                return (x / 60) + "min";
            case 44:
                return x + "s";
            default:
                return String.valueOf(x);
        }
    }

    private void confirmReset() {
        new AlertDialog.Builder(this)
                .setTitle("恢复默认设置")
                .setMessage("确定要让马桶恢复出厂默认设置吗？")
                .setPositiveButton("恢复", (d, w) -> send(45, 1))
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------------------------------------------------------- updates

    private void buildUpdateBanner(LinearLayout parent) {
        updateBanner = row();
        updateBanner.setBackground(bg(ACCENT_SOFT, 16));
        updateBanner.setPadding(dp(14), dp(12), dp(14), dp(12));
        IconView ic = new IconView(this);
        ic.setIcon(IconView.DOWNLOAD);
        ic.setTint(ACCENT);
        updateBanner.addView(ic, lp(dp(18), dp(18)));
        updateBannerText = text("发现新版本", 12, ACCENT, true);
        updateBannerText.setPadding(dp(8), 0, 0, 0);
        updateBanner.addView(updateBannerText, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        IconView chev = new IconView(this);
        chev.setIcon(IconView.CHEVRON);
        chev.setTint(ACCENT);
        updateBanner.addView(chev, lp(dp(15), dp(15)));
        updateBanner.setOnClickListener(v -> {
            if (latestUpdate != null) showUpdateDialog(latestUpdate);
            else checkUpdates(true);
        });
        updateBanner.setVisibility(View.GONE);
        parent.addView(updateBanner, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
    }

    private void autoCheckUpdates() {
        long last = prefs.getLong("lastUpdateCheck", 0);
        if (System.currentTimeMillis() - last < UPDATE_INTERVAL_MS) return;
        checkUpdates(false);
    }

    private void checkUpdates(boolean manual) {
        if (updateCheckRunning) {
            if (manual) toast("正在检查更新…");
            return;
        }
        updateCheckRunning = true;
        if (manual && updateValue != null) {
            updateValue.setText("检查中…");
            updateValue.setTextColor(MUTED);
        }
        UpdateChecker.check(new UpdateChecker.CheckCallback() {
            @Override public void done(UpdateChecker.Info info) {
                updateCheckRunning = false;
                prefs.edit().putLong("lastUpdateCheck", System.currentTimeMillis()).apply();
                runOnUiThread(() -> handleUpdateInfo(info, manual));
            }

            @Override public void error(String message) {
                updateCheckRunning = false;
                runOnUiThread(() -> {
                    if (updateValue != null) {
                        updateValue.setText(manual ? "检查失败" : "—");
                        updateValue.setTextColor(MUTED);
                    }
                    if (manual) toast("检查更新失败：" + message);
                });
            }
        });
    }

    private void handleUpdateInfo(UpdateChecker.Info info, boolean manual) {
        if (info.versionCode > localVersionCode) {
            latestUpdate = info;
            if (updateBanner != null) {
                updateBanner.setVisibility(View.VISIBLE);
                updateBannerText.setText("发现新版本 " + info.versionName + " · 点击查看");
            }
            if (updateValue != null) {
                updateValue.setText("可更新至 " + info.versionName);
                updateValue.setTextColor(ACCENT);
            }
            if (manual) showUpdateDialog(info);
        } else {
            latestUpdate = null;
            if (updateBanner != null) updateBanner.setVisibility(View.GONE);
            if (updateValue != null) {
                updateValue.setText("已是最新");
                updateValue.setTextColor(MUTED);
            }
            if (manual) toast("已是最新版本");
        }
    }

    private void showUpdateDialog(UpdateChecker.Info info) {
        if (isFinishing() || isDestroyed()) return;
        String notes = info.notes == null ? "" : info.notes.trim();
        if (notes.length() > 700) notes = notes.substring(0, 700) + "…";
        String msg = (notes.isEmpty() ? "" : notes + "\n\n")
                + "当前版本 " + localVersionName + " → 新版本 " + info.versionName;
        new AlertDialog.Builder(this)
                .setTitle("发现新版本 " + info.versionName)
                .setMessage(msg)
                .setPositiveButton("下载更新", (d, w) -> startUpdateDownload(info))
                .setNegativeButton("稍后", null)
                .show();
    }

    private void startUpdateDownload(UpdateChecker.Info info) {
        LinearLayout box = column();
        box.setPadding(dp(24), dp(8), dp(24), dp(4));
        TextView msg = text("准备下载…", 12.5f, INK_SOFT, false);
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(0);
        pb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(LINE));
        box.addView(msg);
        box.addView(pb, margins(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 12, 0, 4));
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("下载更新")
                .setView(box)
                .setCancelable(false)
                .create();
        dlg.show();
        File target = UpdateProvider.apkFile(this);
        UpdateChecker.download(info, target, new UpdateChecker.DownloadCallback() {
            @Override public void progress(int percent) {
                runOnUiThread(() -> {
                    pb.setProgress(percent);
                    msg.setText("正在下载… " + percent + "%");
                });
            }

            @Override public void done(File file) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    installApk(file);
                });
            }

            @Override public void error(String message) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    toast("下载失败：" + message);
                });
            }
        });
    }

    private void installApk(File apk) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            pendingInstall = apk;
            new AlertDialog.Builder(this)
                    .setTitle("允许安装更新")
                    .setMessage("请在系统设置中允许「AI马桶智联」安装应用，然后返回继续。")
                    .setPositiveButton("去设置", (d, w) -> {
                        try {
                            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName())));
                        } catch (Exception e) {
                            try {
                                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES));
                            } catch (Exception ignored) {}
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        pendingInstall = null;
        Uri uri = UpdateProvider.uri();
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(uri, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        i.setClipData(ClipData.newRawUri("apk", uri));
        try {
            startActivity(i);
        } catch (Exception e) {
            toast("无法启动安装器：" + e.getMessage());
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (pendingInstall != null && Build.VERSION.SDK_INT >= 26
                && getPackageManager().canRequestPackageInstalls()) {
            File f = pendingInstall;
            pendingInstall = null;
            installApk(f);
        }
    }

    // ---------------------------------------------------------------- ble callbacks

    @Override public void onLog(String line) {
        Log.i("TMC", line);
        runOnUiThread(() -> appendLog("", line));
    }

    @Override public void onRaw(boolean outbound, byte[] packet) {
        Log.i("TMC", (outbound ? "TX " : "RX ") + Protocol.hex(packet));
        runOnUiThread(() -> appendLog(outbound ? "→ " : "← ", Protocol.hex(packet)));
    }

    @Override public void onScanning(boolean s) {
        runOnUiThread(() -> {
            scanning = s;
            updateConnectionUi();
            rebuildDeviceList();
        });
    }

    @Override public void onDevice(BleController.DeviceItem item) {
        runOnUiThread(() -> {
            BleController.DeviceItem old = devices.get(item.address);
            boolean isNew = old == null;
            if (old != null) {
                old.rssi = item.rssi;
                if (item.name != null && !item.name.isEmpty()) old.name = item.name;
                old.toilet = old.toilet || item.toilet;
            } else {
                devices.put(item.address, item);
            }
            BleController.DeviceItem cur = devices.get(item.address);
            boolean all = showAllSwitch != null && showAllSwitch.isChecked();
            if (all || cur.toilet) {
                TextView nv = rowNameViews.get(item.address);
                TextView sv = rowSubViews.get(item.address);
                SignalView sig = rowSignalViews.get(item.address);
                if (nv != null && sv != null) {
                    String custom = prefs.getString("name:" + cur.address, "");
                    String name = custom.isEmpty()
                            ? (cur.name == null || cur.name.isEmpty() ? "未知设备" : cur.name) : custom;
                    nv.setText(deviceTitle(name, cur.toilet));
                    sv.setText(cur.address + "   " + cur.rssi + " dBm");
                    if (sig != null) sig.setRssi(cur.rssi);
                } else if (isNew || cur.toilet) {
                    rebuildDeviceList();
                }
            }
            if (autoConnectAddr != null && autoConnectAddr.equalsIgnoreCase(item.address)
                    && item.toilet && !connected) {
                autoConnectAddr = null;
                ble.connect(item.device);
            }
        });
    }

    @Override public void onConnected(String name, String address) {
        runOnUiThread(() -> {
            connected = true;
            String custom = prefs.getString("name:" + address, "");
            connectedName = custom.isEmpty() ? name : custom;
            connectedAddr = address;
            prefs.edit().putString("lastAddr", address).apply();
            setSyncChip("同步中", WARM_SOFT, WARM);
            selectTab(0);
            setControlsEnabled(true);
            updateConnectionUi();
            updateHero();
            updateStatusBox();
        });
    }

    @Override public void onDisconnected() {
        runOnUiThread(() -> {
            connected = false;
            connectedName = "";
            connectedAddr = "";
            dp.clear();
            dpText.clear();
            lastSyncAt = 0;
            lastMode28 = -1;
            lidOpen = seatUp = ecoOn = nightOn = lightOn = false;
            if (toiletView != null) {
                toiletView.stopEffects();
                toiletView.setLidOpen(false);
                toiletView.setSeatUp(false);
                toiletView.setEco(false);
                toiletView.setNight(false);
                toiletView.setLight(false);
            }
            if (poller != null) {
                ui.removeCallbacks(poller);
                poller = null;
            }
            setSyncChip("未连接", 0xFFEEF2F3, MUTED);
            setControlsEnabled(false);
            updateConnectionUi();
            refreshAllControls();
            updateStatusBox();
        });
    }

    @Override public void onHandshake(boolean ok) {
        runOnUiThread(() -> {
            setSyncChip(ok ? "已同步" : "同步失败",
                    ok ? GREEN_SOFT : DANGER_SOFT, ok ? GREEN : DANGER);
            if (ok) {
                lastSyncAt = System.currentTimeMillis();
                startPolling();
                updateHero();
            }
        });
    }

    private void startPolling() {
        if (poller != null) ui.removeCallbacks(poller);
        poller = new Runnable() {
            @Override public void run() {
                if (connected) {
                    ble.sendQuery();
                    ui.postDelayed(this, 10_000);
                }
            }
        };
        ui.postDelayed(poller, 10_000);
    }

    @Override public void onDp(int dpId, Object value) {
        Log.i("TMC", "DP " + dpId + " = " + value);
        runOnUiThread(() -> {
            lastSyncAt = System.currentTimeMillis();
            applyDp(dpId, value);
        });
    }

    // ---------------------------------------------------------------- permissions

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_PERM) return;
        boolean granted = true;
        for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) granted = false;
        if (!granted) {
            setHeaderPill("缺少权限", DANGER_SOFT, DANGER, DANGER);
            toast("请授予蓝牙权限");
            return;
        }
        if (!ble.isBluetoothOn()) {
            setHeaderPill("蓝牙未开启", DANGER_SOFT, DANGER, DANGER);
            try {
                startActivityForResult(new android.content.Intent(
                        android.bluetooth.BluetoothAdapter.ACTION_REQUEST_ENABLE), 11);
            } catch (Exception ignored) {}
            return;
        }
        autoScanOnStart();
    }

    private void autoScanOnStart() {
        String last = prefs.getString("lastAddr", "");
        if (prefs.getBoolean("auto", false) && !last.isEmpty()) {
            autoConnectAddr = last;
            scanHint.setText("正在查找上次的设备…");
            ble.startScan();
        } else {
            scanHint.setText("正在搜索附近设备…");
            ble.startScan();
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override protected void onActivityResult(int req, int result, android.content.Intent data) {
        super.onActivityResult(req, result, data);
        if (req == 11 && ble.isBluetoothOn()) autoScanOnStart();
    }

    // ---------------------------------------------------------------- small holder types

    private static class ToggleTile {
        final LinearLayout root;
        final FrameLayout iconBox;
        final IconView icon;
        final TextView label;
        final TextView state;
        final int dpId;

        ToggleTile(LinearLayout root, FrameLayout iconBox, IconView icon,
                   TextView label, TextView state, int dpId) {
            this.root = root;
            this.iconBox = iconBox;
            this.icon = icon;
            this.label = label;
            this.state = state;
            this.dpId = dpId;
        }
    }
}
