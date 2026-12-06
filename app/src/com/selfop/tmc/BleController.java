package com.selfop.tmc;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** BLE transport for the smart toilet: scan, connect, handshake, framed send/receive. */
public class BleController {
    public static final UUID SVC = UUID.fromString(Protocol.UUID_SERVICE);
    public static final UUID WRITE = UUID.fromString(Protocol.UUID_WRITE);
    public static final UUID NOTIFY = UUID.fromString(Protocol.UUID_NOTIFY);
    public static final UUID CCCD = UUID.fromString(Protocol.UUID_CCCD);

    public interface Listener {
        void onLog(String line);
        void onScanning(boolean scanning);
        void onDevice(DeviceItem item);
        void onConnected(String name, String address);
        void onDisconnected();
        void onHandshake(boolean ok);
        void onDp(int dpId, Object value);
        void onRaw(boolean outbound, byte[] packet);
    }

    public static class DeviceItem {
        public BluetoothDevice device;
        public String name = "";
        public String address = "";
        public int rssi = -127;
        public boolean toilet;
        public boolean connectable = true;
    }

    private final Context ctx;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothAdapter adapter;
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private BluetoothDevice currentDevice;
    private BluetoothGattCharacteristic writeChar, notifyChar;
    private boolean scanning, connected, handshakeAck;
    private boolean wantConnected;
    private int connectAttempts;
    private final ArrayDeque<byte[]> queue = new ArrayDeque<>();
    private boolean sending, writeBusy;
    private long lastWriteAt;
    private final ByteArrayOutputStream assembling = new ByteArrayOutputStream();
    private long lastPacketAt;

    public BleController(Context ctx, Listener l) {
        this.ctx = ctx.getApplicationContext();
        this.listener = l;
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        adapter = bm != null ? bm.getAdapter() : null;
    }

    public boolean isBluetoothOn() { return adapter != null && adapter.isEnabled(); }

    public boolean isScanning() { return scanning; }
    public boolean isConnected() { return connected; }

    @SuppressLint("MissingPermission")
    public void startScan() {
        if (adapter == null || !adapter.isEnabled()) { listener.onLog("蓝牙未开启"); return; }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { listener.onLog("无法获取 BLE 扫描器"); return; }
        if (scanning) stopScan();
        ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
                .build();
        List<ScanFilter> filters = new ArrayList<>();
        try {
            scanner.startScan(filters, settings, scanCb);
            scanning = true;
            handler.postDelayed(scanTimeout, 20_000);
            listener.onScanning(true);
            listener.onLog("开始扫描 BLE 设备");
        } catch (SecurityException e) {
            listener.onLog("扫描被系统拒绝: " + e.getMessage());
        }
    }

    private final Runnable scanTimeout = new Runnable() {
        @Override public void run() {
            if (scanning) {
                stopScan();
                listener.onLog("扫描超时，已停止");
            }
        }
    };

    @SuppressLint("MissingPermission")
    public void stopScan() {
        handler.removeCallbacks(scanTimeout);
        if (!scanning) return;
        scanning = false;
        try { if (scanner != null) scanner.stopScan(scanCb); } catch (Exception ignored) {}
        listener.onScanning(false);
    }

    private final ScanCallback scanCb = new ScanCallback() {
        @SuppressLint("MissingPermission")
        @Override public void onScanResult(int callbackType, ScanResult result) {
            try {
                DeviceItem it = new DeviceItem();
                it.device = result.getDevice();
                it.address = it.device.getAddress();
                it.rssi = result.getRssi();
                ScanRecord rec = result.getScanRecord();
                if (rec != null) {
                    it.name = rec.getDeviceName() != null ? rec.getDeviceName() : "";
                }
                if (it.name.isEmpty()) {
                    try { it.name = it.device.getName(); } catch (Exception ignored) {}
                }
                if (it.name == null) it.name = "";
                it.toilet = isToilet(rec, it.name);
                listener.onDevice(it);
            } catch (SecurityException ignored) {}
        }
    };

    /** Match the advertisement used by the mini program: manufacturer data bytes 11..16 == "q3s6ps". */
    public static boolean isToilet(ScanRecord rec, String name) {
        if (rec != null) {
            byte[] md = rec.getManufacturerSpecificData(1);
            if (md != null && md.length >= 17) {
                String s = new String(md, 11, 6, StandardCharsets.ISO_8859_1);
                if (Protocol.PRODUCT_ID.equals(s)) return true;
            }
            if (md != null) {
                String all = new String(md, StandardCharsets.ISO_8859_1);
                if (all.contains(Protocol.PRODUCT_ID)) return true;
            }
            List<ParcelUuid> uuids = rec.getServiceUuids();
            if (uuids != null) {
                for (ParcelUuid u : uuids) {
                    String s = u.toString().toUpperCase(Locale.US);
                    if (s.startsWith("0000A201-") || s.startsWith("00001910-")) return true;
                }
            }
        }
        return name != null && name.toUpperCase(Locale.US).startsWith("TT");
    }

    @SuppressLint("MissingPermission")
    public void connect(BluetoothDevice device) {
        if (adapter == null || device == null) return;
        stopScan();
        currentDevice = device;
        wantConnected = true;
        connectAttempts = 0;
        doConnect();
    }

    @SuppressLint("MissingPermission")
    private void doConnect() {
        if (!wantConnected || currentDevice == null) return;
        closeGatt();
        try {
            listener.onLog("连接 " + safeName(currentDevice) + " [" + currentDevice.getAddress() + "]"
                    + (connectAttempts > 0 ? "（重试 " + connectAttempts + "）" : ""));
            gatt = currentDevice.connectGatt(ctx, false, gattCb, BluetoothDevice.TRANSPORT_LE);
        } catch (Exception e) {
            listener.onLog("连接异常: " + e.getMessage());
        }
    }

    private final Runnable retryConnect = new Runnable() {
        @Override public void run() { doConnect(); }
    };

    @SuppressLint("MissingPermission")
    private static String safeName(BluetoothDevice d) {
        try { return d.getName() != null ? d.getName() : "未知设备"; } catch (Exception e) { return "未知设备"; }
    }

    private final BluetoothGattCallback gattCb = new BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        @Override public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connected = true;
                handshakeAck = false;
                connectAttempts = 0;
                String name = currentDevice != null ? safeName(currentDevice) : "未知设备";
                String addr = currentDevice != null ? currentDevice.getAddress() : "";
                listener.onConnected(name, addr);
                listener.onLog("GATT 已连接 (status=" + status + ")，发现服务…");
                g.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                listener.onLog("GATT 已断开 (status=" + status + ")");
                connected = false;
                queue.clear();
                sending = false;
                assembling.reset();
                if (wantConnected && connectAttempts < 3) {
                    connectAttempts++;
                    listener.onLog("连接失败，800ms 后重试（" + connectAttempts + "/3）");
                    handler.postDelayed(retryConnect, 800);
                    if (gatt != null) { gatt.close(); gatt = null; }
                    return;
                }
                wantConnected = false;
                listener.onDisconnected();
                if (gatt != null) { gatt.close(); gatt = null; }
            }
        }

        @Override public void onServicesDiscovered(BluetoothGatt g, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                listener.onLog("服务发现失败 status=" + status);
                return;
            }
            BluetoothGattService svc = g.getService(SVC);
            if (svc == null) {
                listener.onLog("未找到服务 " + Protocol.UUID_SERVICE);
                for (BluetoothGattService s : g.getServices()) {
                    listener.onLog("  服务 " + s.getUuid());
                }
                return;
            }
            for (BluetoothGattCharacteristic c : svc.getCharacteristics()) {
                listener.onLog("  特征 " + c.getUuid() + " props=0x" + Integer.toHexString(c.getProperties()));
                if (WRITE.equals(c.getUuid())) writeChar = c;
                if (NOTIFY.equals(c.getUuid())) notifyChar = c;
            }
            if (notifyChar == null) { listener.onLog("未找到通知特征 2B10"); return; }
            if (writeChar == null) { listener.onLog("警告: 未找到写入特征 2B11，尝试继续"); }
            enableNotify();
        }

        @SuppressLint("MissingPermission")
        private void enableNotify() {
            boolean ok = gatt.setCharacteristicNotification(notifyChar, true);
            BluetoothGattDescriptor d = notifyChar.getDescriptor(CCCD);
            if (d == null) {
                listener.onLog("无 CCCD 描述符，直接开始同步");
                if (ok) startSync();
                return;
            }
            int props = notifyChar.getProperties();
            byte[] val = (props & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    ? new byte[]{0x01, 0x00} : new byte[]{0x02, 0x00};
            d.setValue(val);
            boolean w = gatt.writeDescriptor(d);
            listener.onLog("开启通知 " + (ok ? "ok" : "失败") + "，写 CCCD=" + (w ? "ok" : "失败"));
        }

        @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            if (CCCD.equals(d.getUuid())) {
                listener.onLog("CCCD 写入完成 status=" + status);
                if (status == BluetoothGatt.GATT_SUCCESS) startSync();
                else listener.onLog("通知开启失败，请重连");
            }
        }

        @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            writeBusy = false;
            handler.removeCallbacks(writeWatchdog);
            if (status != BluetoothGatt.GATT_SUCCESS) listener.onLog("写回调 status=" + status);
        }

        // API <= 32
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            handleValue(c.getValue());
        }

        // API 33+
        @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) {
            handleValue(value);
        }
    };

    private void startSync() {
        handshakeAck = false;
        listener.onLog("发送同步数据 (" + Protocol.networkConfig().length + " 字节)");
        queue.clear();
        for (byte[] p : Protocol.chunk(Protocol.networkConfig())) queue.add(p);
        if (!sending) { sending = true; handler.post(sender); }
    }

    /** Manual re-sync, used by the UI when the handshake did not complete. */
    public void resync() {
        if (connected) startSync();
    }

    public void sendQuery() {
        if (connected) enqueue(Protocol.query());
    }

    public void sendDp(int dpId, int value) {
        if (!connected) { listener.onLog("未连接，忽略指令 DP" + dpId); return; }
        enqueue(Protocol.dpCmd(dpId, value));
    }

    private void enqueue(byte[] msg) {
        for (byte[] p : Protocol.chunk(msg)) queue.add(p);
        if (!sending) { sending = true; handler.post(sender); }
    }

    private final Runnable sender = new Runnable() {
        @Override public void run() {
            if (!connected || writeChar == null) { sending = false; return; }
            if (writeBusy) { handler.postDelayed(this, 40); return; }
            byte[] p = queue.peek();
            if (p == null) { sending = false; return; }
            long wait = 200 - (System.currentTimeMillis() - lastWriteAt);
            if (wait > 0) { handler.postDelayed(this, wait); return; }
            writeBusy = true;
            boolean ok = writePacket(p);
            if (ok) {
                queue.poll();
                lastWriteAt = System.currentTimeMillis();
                handler.postDelayed(writeWatchdog, 1500);
                handler.postDelayed(this, 40);
            } else {
                writeBusy = false;
                listener.onLog("写入被拒，100ms 后重试");
                handler.postDelayed(this, 100);
            }
        }
    };

    private final Runnable writeWatchdog = new Runnable() {
        @Override public void run() {
            if (writeBusy) {
                writeBusy = false;
                listener.onLog("写回调超时，继续发送");
                handler.post(sender);
            }
        }
    };

    @SuppressLint("MissingPermission")
    private boolean writePacket(byte[] p) {
        try {
            int props = writeChar.getProperties();
            boolean noRsp = (props & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    && (props & BluetoothGattCharacteristic.PROPERTY_WRITE) == 0;
            writeChar.setWriteType(noRsp
                    ? BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    : BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            writeChar.setValue(p);
            boolean ok = gatt.writeCharacteristic(writeChar);
            if (ok) listener.onRaw(true, p);
            return ok;
        } catch (Exception e) {
            listener.onLog("写入异常: " + e.getMessage());
            return false;
        }
    }

    private void handleValue(byte[] v) {
        if (v == null || v.length < 20) {
            listener.onLog("收到短包 len=" + (v == null ? 0 : v.length) + " " + Protocol.hex(v));
            return;
        }
        listener.onRaw(false, v);
        long now = System.currentTimeMillis();
        if (now - lastPacketAt > 1500) assembling.reset();
        lastPacketAt = now;

        int crc = Protocol.crc8(v, 0, 19);
        if ((v[19] & 0xff) != crc) {
            listener.onLog("CRC 校验失败 收到=" + (v[19] & 0xff) + " 计算=" + crc + " " + Protocol.hex(v));
            return;
        }
        int idx = v[1] & 0xff;
        boolean last = (idx & 0x80) != 0;
        for (int i = 2; i < 19; i++) assembling.write(v[i]);
        if (last) {
            byte[] msg = assembling.toByteArray();
            assembling.reset();
            dispatch(msg);
        }
    }

    private void dispatch(byte[] msg) {
        if (msg.length == 0) return;
        int cmd = msg[0] & 0xff;
        listener.onLog("收到消息 cmd=" + cmd + " len=" + msg.length + " " + Protocol.hex(msg));
        if (cmd == 0 || cmd == 1) {
            boolean ok = cmd == 1 && msg.length > 2 && (msg[2] & 0xff) == 0;
            handshakeAck = ok;
            listener.onHandshake(ok);
            if (ok) {
                listener.onLog("同步成功，查询状态");
                sendQuery();
            }
        } else if (cmd == 2 || cmd == 3 || cmd == 10) {
            Map<Integer, Object> map = Protocol.parseStatus(msg);
            if (map.isEmpty()) {
                listener.onLog("状态解析为空");
            }
            for (Map.Entry<Integer, Object> e : map.entrySet()) {
                listener.onDp(e.getKey(), e.getValue());
            }
        } else {
            listener.onLog("未知消息类型 " + cmd);
        }
    }

    @SuppressLint("MissingPermission")
    public void disconnect() {
        handler.removeCallbacks(scanTimeout);
        handler.removeCallbacks(retryConnect);
        wantConnected = false;
        stopScan();
        queue.clear();
        sending = false;
        connected = false;
        closeGatt();
        listener.onDisconnected();
    }

    @SuppressLint("MissingPermission")
    private void closeGatt() {
        try {
            if (gatt != null) {
                gatt.disconnect();
                gatt.close();
            }
        } catch (Exception ignored) {}
        gatt = null;
        writeChar = null;
        notifyChar = null;
        assembling.reset();
    }

    public void release() {
        disconnect();
    }
}
