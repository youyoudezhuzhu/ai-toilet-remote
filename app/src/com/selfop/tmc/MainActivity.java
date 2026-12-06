package com.selfop.tmc;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity implements BleController.Listener {

    private static final int REQ_PERM = 10;

    private static final int BG = 0xFF0B0F14;
    private static final int CARD = 0xFF161D25;
    private static final int CARD2 = 0xFF1E2731;
    private static final int ACCENT = 0xFF2F80ED;
    private static final int ACCENT2 = 0xFF1B5FBF;
    private static final int TEXT = 0xFFE6EDF3;
    private static final int MUTED = 0xFF8B98A5;
    private static final int RED = 0xFFE5484D;
    private static final int GREEN = 0xFF2EA043;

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

    private BleController ble;
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView statusText, connText, statusBox, logText;
    private LinearLayout deviceBox, controlsBox;
    private Switch showAllSwitch;
    private Button scanBtn;

    private final Map<String, BleController.DeviceItem> devices = new LinkedHashMap<>();
    private final Map<String, TextView> rowNameViews = new HashMap<>();
    private final Map<String, TextView> rowSubViews = new HashMap<>();
    private final List<View> controlViews = new ArrayList<>();
    private final Map<Integer, List<Button>> optionButtons = new HashMap<>();
    private final Map<Integer, int[]> optionValues = new HashMap<>();
    private final Map<Integer, Button> toggleButtons = new HashMap<>();
    private final Map<Integer, Switch> switches = new HashMap<>();
    private final Button[] funcButtons = new Button[FUNC_NAMES.length];

    private final Map<Integer, Long> dp = new HashMap<>();
    private final Map<Integer, String> dpText = new HashMap<>();
    private final StringBuilder log = new StringBuilder();
    private boolean connected, scanning, updatingUi;
    private String connectedName = "", connectedAddr = "";
    private String autoConnectAddr;
    private Runnable poller;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("tmc", MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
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

    // ---------------------------------------------------------------- UI

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView tv(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable bg(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private Button chip(String text, boolean selected) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(selected ? Color.WHITE : TEXT);
        b.setBackground(bg(selected ? ACCENT2 : CARD2, 10));
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(dp(34));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setIncludeFontPadding(false);
        return b;
    }

    private void styleChip(Button b, boolean selected, boolean isRed) {
        b.setBackground(bg(selected ? (isRed ? RED : ACCENT2) : CARD2, 10));
        b.setTextColor(selected ? Color.WHITE : TEXT);
    }

    private void addSection(String title) {
        TextView h = tv(title, 13, MUTED, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        lp.bottomMargin = dp(6);
        controlsBox.addView(h, lp);
    }

    private LinearLayout newRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        controlsBox.addView(r, lp);
        return r;
    }

    private Button addFlexButton(LinearLayout row, String text, View.OnClickListener l) {
        Button b = chip(text, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(3); lp.rightMargin = dp(3);
        row.addView(b, lp);
        b.setOnClickListener(l);
        controlViews.add(b);
        return b;
    }

    private void addOptionRow(int dpId, String title, String[] labels, int[] values) {
        LinearLayout row = newRow();
        TextView label = tv(title, 13, TEXT, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(86),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(label, lp);
        List<Button> list = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            final int val = values[i];
            Button b = addFlexButton(row, labels[i], v -> send(dpId, val));
            list.add(b);
        }
        optionButtons.put(dpId, list);
        optionValues.put(dpId, values);
        refreshOption(dpId);
    }

    private void addToggleRow(int dpId, String title) {
        LinearLayout row = newRow();
        TextView label = tv(title, 13, TEXT, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(86),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(label, lp);
        Button b = addFlexButton(row, "关闭", v -> toggleDp(dpId));
        toggleButtons.put(dpId, b);
        refreshToggle(dpId);
    }

    private void addSwitchRow(int dpId, String title) {
        Switch s = new Switch(this);
        s.setText(title);
        s.setTextSize(14);
        s.setTextColor(TEXT);
        s.setPadding(0, dp(4), 0, dp(4));
        s.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingUi) return;
            send(dpId, isChecked ? 1 : 0);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        controlsBox.addView(s, lp);
        switches.put(dpId, s);
        if (dpId != -1) controlViews.add(s);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(32));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = tv("AI马桶智联", 24, TEXT, true);
        root.addView(title);
        statusText = tv("未连接", 13, MUTED, false);
        statusText.setPadding(0, dp(4), 0, dp(10));
        root.addView(statusText);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(topRow);
        scanBtn = chip("扫描设备", false);
        scanBtn.setMinimumHeight(dp(40));
        topRow.addView(scanBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button disc = chip("断开", false);
        disc.setMinimumHeight(dp(40));
        topRow.addView(disc, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button refresh = chip("刷新状态", false);
        refresh.setMinimumHeight(dp(40));
        topRow.addView(refresh, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button resync = chip("重新同步", false);
        resync.setMinimumHeight(dp(40));
        topRow.addView(resync, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        scanBtn.setOnClickListener(v -> {
            if (ble.isScanning()) { ble.stopScan(); }
            else { devices.clear(); rebuildDeviceList(); ble.startScan(); }
        });
        disc.setOnClickListener(v -> ble.disconnect());
        refresh.setOnClickListener(v -> ble.sendQuery());
        resync.setOnClickListener(v -> ble.resync());

        showAllSwitch = new Switch(this);
        showAllSwitch.setText("显示全部蓝牙设备");
        showAllSwitch.setTextSize(12);
        showAllSwitch.setTextColor(MUTED);
        showAllSwitch.setOnCheckedChangeListener((b, c) -> rebuildDeviceList());
        root.addView(showAllSwitch);

        deviceBox = new LinearLayout(this);
        deviceBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(deviceBox);

        connText = tv("未连接", 16, TEXT, true);
        connText.setPadding(0, dp(14), 0, dp(6));
        connText.setOnLongClickListener(v -> {
            if (connected) renameDevice(connectedAddr, connectedName);
            return true;
        });
        root.addView(connText);

        controlsBox = new LinearLayout(this);
        controlsBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(controlsBox);

        addSection("设备状态");
        statusBox = tv("连接后自动同步设备状态", 13, MUTED, false);
        statusBox.setLineSpacing(dp(2), 1f);
        statusBox.setBackground(bg(CARD, 12));
        statusBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        controlsBox.addView(statusBox);

        buildControls();

        addSection("日志");
        logText = tv("", 10, MUTED, false);
        logText.setTypeface(Typeface.MONOSPACE);
        logText.setBackground(bg(CARD, 12));
        logText.setPadding(dp(10), dp(8), dp(10), dp(8));
        logText.setTextIsSelectable(true);
        controlsBox.addView(logText);
        LinearLayout logRow = newRow();
        addFlexButton(logRow, "清空日志", v -> { log.setLength(0); logText.setText(""); });
        addFlexButton(logRow, "复制日志", v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("log", log.toString()));
            toast("日志已复制");
        });

        setContentView(scroll);
        refreshAllControls();
        setControlsEnabled(false);
    }

    private void buildControls() {
        addSection("功能");
        LinearLayout row = null;
        for (int i = 0; i < FUNC_NAMES.length; i++) {
            if (i % 3 == 0) row = newRow();
            final int mode = i + 1;
            Button b = addFlexButton(row, FUNC_NAMES[i], v -> send(28, mode));
            funcButtons[i] = b;
        }
        LinearLayout stopRow = newRow();
        Button stop = addFlexButton(stopRow, "停止", v -> send(28, 0));
        stop.setTextColor(RED);
        refreshFunctions();

        addSection("温度调节");
        addOptionRow(24, "水温", new String[]{"关", "35°", "37°", "40°"}, new int[]{0, 350, 370, 400});
        addOptionRow(25, "座温", new String[]{"关", "35°", "37°", "39°"}, new int[]{0, 350, 370, 390});
        addOptionRow(26, "风温", new String[]{"1档", "2档", "3档", "4档"}, new int[]{1, 2, 3, 4});
        addOptionRow(27, "智能温度", new String[]{"关闭", "春秋", "夏", "冬"}, new int[]{0, 1, 2, 4});

        addSection("清洗调节");
        addOptionRow(29, "清洗水压", new String[]{"1档", "2档", "3档", "4档"}, new int[]{1, 2, 3, 4});
        addOptionRow(30, "清洗位置", new String[]{"1档", "2档", "3档", "4档"}, new int[]{1, 2, 3, 4});
        addToggleRow(31, "移动清洗");
        addToggleRow(32, "坐浴模式");
        addToggleRow(33, "冷热按摩");
        addToggleRow(34, "强弱按摩");

        addSection("快捷开关");
        addToggleRow(1, "电源");
        addToggleRow(46, "自动冲水");
        addToggleRow(47, "入座润壁");
        addToggleRow(48, "智能翻盖");
        addToggleRow(49, "脚部感应");

        addSection("功能设置");
        addSwitchRow(35, "自动连接附近设备");
        addSwitchRow(36, "模拟人体入座");
        addSwitchRow(37, "入座启动泡泡");
        addSwitchRow(38, "UV紫外线杀菌");
        addSwitchRow(39, "语音系统");
        addOptionRow(40, "冲水方式", new String[]{"烘干前冲水", "离座后冲水"}, new int[]{0, 1});
        addOptionRow(41, "雷达感应", new String[]{"1档", "2档", "3档", "4档", "5档"}, new int[]{1, 2, 3, 4, 5});
        addOptionRow(42, "自动闭盖", new String[]{"0min", "1min", "2min", "5min"}, new int[]{0, 60, 120, 300});
        addOptionRow(43, "水箱冲水", new String[]{"1min", "2min", "3min", "4min"}, new int[]{60, 120, 180, 240});
        addOptionRow(44, "单次清洗", new String[]{"60s", "90s", "120s", "240s"}, new int[]{60, 90, 120, 240});
        LinearLayout resetRow = newRow();
        Button reset = addFlexButton(resetRow, "恢复默认设置", v -> confirmReset());
        reset.setTextColor(RED);

        addSection("APP");
        addSwitchRow(-1, "启动时自动连接上次设备");
        Switch auto = switches.get(-1);
        updatingUi = true;
        auto.setChecked(prefs.getBoolean("auto", false));
        updatingUi = false;
        auto.setOnCheckedChangeListener((b, c) -> {
            if (updatingUi) return;
            prefs.edit().putBoolean("auto", c).apply();
        });
        // send() is not used for -1; the generic listener above is replaced here.
    }

    private void confirmReset() {
        new AlertDialog.Builder(this)
                .setTitle("恢复默认设置")
                .setMessage("确定要让马桶恢复出厂默认设置吗？")
                .setPositiveButton("恢复", (d, w) -> send(45, 1))
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------------------------------------------------------- device list

    private void rebuildDeviceList() {
        deviceBox.removeAllViews();
        rowNameViews.clear();
        rowSubViews.clear();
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
            TextView t = tv(scanning ? "正在搜索适配的智能马桶…" : "未发现适配设备，点击“扫描设备”重试",
                    12, MUTED, false);
            t.setPadding(0, dp(8), 0, dp(8));
            deviceBox.addView(t);
        }
    }

    private View deviceRow(BleController.DeviceItem it) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(bg(CARD, 12));
        box.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        box.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        box.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String custom = prefs.getString("name:" + it.address, "");
        String name = custom.isEmpty() ? (it.name == null || it.name.isEmpty() ? "未知设备" : it.name) : custom;
        TextView nameView = tv(name + (it.toilet ? "  ·  适配" : ""), 15, it.toilet ? TEXT : MUTED, it.toilet);
        TextView subView = tv(it.address + "   RSSI " + it.rssi, 11, MUTED, false);
        texts.addView(nameView);
        texts.addView(subView);
        rowNameViews.put(it.address, nameView);
        rowSubViews.put(it.address, subView);

        TextView rssi = tv(it.toilet ? "连接" : "", 13, it.toilet ? ACCENT : MUTED, true);
        box.addView(rssi);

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

    private void renameDevice(String addr, String current) {
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setText(current);
        new AlertDialog.Builder(this)
                .setTitle("修改设备名称")
                .setView(et)
                .setPositiveButton("保存", (d, w) -> {
                    String n = et.getText().toString().trim();
                    prefs.edit().putString("name:" + addr, n).apply();
                    if (addr.equals(connectedAddr)) {
                        connectedName = n;
                        connText.setText("已连接：" + n + "  [" + addr + "]");
                    }
                    rebuildDeviceList();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // ---------------------------------------------------------------- commands

    private void send(int dpId, int value) {
        if (!connected) { toast("请先连接设备"); return; }
        dp.put(dpId, (long) value);
        dpText.remove(dpId);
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
                refreshOption(24); refreshOption(25); refreshOption(26);
            }
        }
        updateStatusBox();
    }

    private void toggleDp(int dpId) {
        long cur = dp.containsKey(dpId) ? dp.get(dpId) : 0;
        send(dpId, cur == 1 ? 0 : 1);
    }

    private void applyDp(int id, Object v) {
        if (v instanceof Long) dp.put(id, (Long) v);
        else dpText.put(id, String.valueOf(v));
        switch (id) {
            case 1: case 31: case 32: case 33: case 34:
            case 46: case 47: case 48: case 49:
                refreshToggle(id);
                break;
            case 24: case 25: case 26: case 27:
            case 29: case 30: case 40: case 41: case 42: case 43: case 44:
                refreshOption(id);
                break;
            case 28:
                refreshFunctions();
                break;
            case 35: case 36: case 37: case 38: case 39:
                refreshSwitch(id);
                break;
        }
        updateStatusBox();
    }

    private void refreshOption(int id) {
        List<Button> list = optionButtons.get(id);
        int[] vals = optionValues.get(id);
        if (list == null || vals == null) return;
        Long cur = dp.get(id);
        for (int i = 0; i < list.size(); i++) {
            styleChip(list.get(i), cur != null && cur == vals[i], false);
        }
    }

    private void refreshToggle(int id) {
        Button b = toggleButtons.get(id);
        if (b == null) return;
        boolean on = dp.containsKey(id) && dp.get(id) == 1L;
        styleChip(b, on, id == 1 || id == 46);
        b.setText(on ? "开启" : "关闭");
    }

    private void refreshSwitch(int id) {
        Switch s = switches.get(id);
        if (s == null) return;
        boolean on = dp.containsKey(id) && dp.get(id) == 1L;
        updatingUi = true;
        s.setChecked(on);
        updatingUi = false;
    }

    private void refreshFunctions() {
        Long cur = dp.get(28);
        for (int i = 0; i < funcButtons.length; i++) {
            if (funcButtons[i] != null) styleChip(funcButtons[i], cur != null && cur == i + 1, false);
        }
    }

    private void refreshAllControls() {
        for (int id : optionButtons.keySet()) refreshOption(id);
        for (int id : toggleButtons.keySet()) refreshToggle(id);
        for (int id : switches.keySet()) if (id != -1) refreshSwitch(id);
        refreshFunctions();
        updateStatusBox();
    }

    private void setControlsEnabled(boolean enabled) {
        for (View v : controlViews) v.setEnabled(enabled);
        for (Map.Entry<Integer, Switch> e : switches.entrySet()) {
            if (e.getKey() != -1) e.getValue().setEnabled(enabled);
        }
    }

    private void updateStatusBox() {
        if (statusBox == null) return;
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        int max = Math.max(DP_NAMES.length, 64);
        for (int id = 1; id <= max; id++) {
            boolean hasNum = dp.containsKey(id);
            boolean hasText = dpText.containsKey(id);
            if (!hasNum && !hasText) continue;
            if (shown++ > 0) sb.append("   ");
            String name = id < DP_NAMES.length && !DP_NAMES[id].isEmpty()
                    ? DP_NAMES[id] : ("DP" + id);
            sb.append(name).append(": ");
            if (hasText) sb.append(dpText.get(id));
            else sb.append(friendly(id, dp.get(id)));
            if (shown % 3 == 0) sb.append('\n');
        }
        if (shown == 0) {
            statusBox.setText(connected ? "已连接，等待设备状态…" : "连接后自动同步设备状态");
            statusBox.setTextColor(MUTED);
        } else {
            statusBox.setText(sb.toString().trim());
            statusBox.setTextColor(TEXT);
        }
    }

    private String friendly(int id, Long v) {
        if (v == null) return "-";
        int x = (int) (long) v;
        switch (id) {
            case 1: case 31: case 32: case 33: case 34:
            case 35: case 36: case 37: case 38: case 39:
            case 46: case 47: case 48: case 49:
                return x == 1 ? "开" : "关";
            case 24: case 25:
                return x == 0 ? "关" : (x / 10) + "°";
            case 26: case 29: case 30: case 41: return x + "档";
            case 27: return x == 0 ? "关闭" : x == 1 ? "春秋" : x == 2 ? "夏" : "冬";
            case 28: return x == 0 ? "停止" : (x >= 1 && x <= FUNC_NAMES.length ? FUNC_NAMES[x - 1] : String.valueOf(x));
            case 40: return x == 0 ? "烘干前冲水" : "离座后冲水";
            case 42: case 43: return (x / 60) + "min";
            case 44: return x + "s";
            default: return String.valueOf(x);
        }
    }

    // ---------------------------------------------------------------- BLE callbacks

    @Override public void onLog(String line) {
        Log.i("TMC", line);
        runOnUiThread(() -> {
            String t = String.format(Locale.US, "%tT ", System.currentTimeMillis()) + line;
            log.append(t).append('\n');
            if (log.length() > 12000) log.delete(0, log.length() - 12000);
            if (logText != null) logText.setText(log.toString());
        });
    }

    @Override public void onScanning(boolean s) {
        runOnUiThread(() -> {
            scanning = s;
            if (s) statusText.setText("扫描中…");
            else if (!connected) statusText.setText("未连接");
            scanBtn.setText(s ? "停止扫描" : "扫描设备");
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
                if (nv != null && sv != null) {
                    String custom = prefs.getString("name:" + cur.address, "");
                    String name = custom.isEmpty() ? (cur.name == null || cur.name.isEmpty() ? "未知设备" : cur.name) : custom;
                    nv.setText(name + (cur.toilet ? "  ·  适配" : ""));
                    sv.setText(cur.address + "   RSSI " + cur.rssi);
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
            connText.setText("已连接：" + connectedName + "  [" + address + "]（长按改名）");
            statusText.setText("已连接，正在同步…");
            setControlsEnabled(true);
            deviceBox.setVisibility(View.GONE);
            showAllSwitch.setVisibility(View.GONE);
            scanBtn.setEnabled(false);
            prefs.edit().putString("lastAddr", address).apply();
        });
    }

    @Override public void onDisconnected() {
        runOnUiThread(() -> {
            connected = false;
            connectedName = "";
            connectedAddr = "";
            connText.setText("未连接");
            statusText.setText("未连接");
            setControlsEnabled(false);
            deviceBox.setVisibility(View.VISIBLE);
            showAllSwitch.setVisibility(View.VISIBLE);
            scanBtn.setEnabled(true);
            if (poller != null) { ui.removeCallbacks(poller); poller = null; }
        });
    }

    @Override public void onHandshake(boolean ok) {
        runOnUiThread(() -> {
            statusText.setText(ok ? "已连接 · 数据同步完成" : "已连接 · 同步失败，可点“重新同步”");
            if (ok) startPolling();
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
        runOnUiThread(() -> applyDp(dpId, value));
    }

    @Override public void onRaw(boolean outbound, byte[] packet) {
        Log.i("TMC", (outbound ? "TX " : "RX ") + Protocol.hex(packet));
        runOnUiThread(() -> {
            if (logText == null) return;
            String t = String.format(Locale.US, "%tT ", System.currentTimeMillis())
                    + (outbound ? "→ " : "← ") + Protocol.hex(packet);
            log.append(t).append('\n');
            if (log.length() > 12000) log.delete(0, log.length() - 12000);
            logText.setText(log.toString());
        });
    }

    // ---------------------------------------------------------------- permissions

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_PERM) return;
        boolean granted = true;
        for (int r : res) if (r != PackageManager.PERMISSION_GRANTED) granted = false;
        if (!granted) {
            statusText.setText("缺少蓝牙权限，无法扫描");
            toast("请授予蓝牙权限");
            return;
        }
        if (!ble.isBluetoothOn()) {
            statusText.setText("请先打开蓝牙");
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
            ble.startScan();
            statusText.setText("正在查找上次的设备…");
        } else {
            ble.startScan();
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int req, int result, android.content.Intent data) {
        super.onActivityResult(req, result, data);
        if (req == 11 && ble.isBluetoothOn()) autoScanOnStart();
    }
}
