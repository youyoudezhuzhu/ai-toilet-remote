package com.selfop.tmc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reverse-engineered BLE protocol of the "AI马桶智联" WeChat mini program.
 *
 * GATT: service 00001910-..., write char 00002B11-..., notify char 00002B10-...
 * Link layer: each logical message is split into 17-byte chunks.
 * On-air packet (20 bytes): [0x01][chunkIndex | (last?0x80:0)][17 bytes payload][CRC8]
 * Messages:
 *   cmd 0 : [0][len=4][unix time LE32]
 *   cmd 2 : query, [2][len=1][0]
 *   cmd 3 : set DP, entry = [0x03][len=1+valueBytes][dpId][value LE]
 *   incoming cmd 0/1: handshake / network config ack
 *   incoming cmd 2/3/10: TLV status, entry = [len][dpId][value]
 */
public final class Protocol {
    public static final String UUID_SERVICE = "00001910-0000-1000-8000-00805F9B34FB";
    public static final String UUID_WRITE   = "00002B11-0000-1000-8000-00805F9B34FB";
    public static final String UUID_NOTIFY  = "00002B10-0000-1000-8000-00805F9B34FB";
    public static final String UUID_CCCD    = "00002902-0000-1000-8000-00805F9B34FB";

    /** Device key embedded in the mini program (ASCII "8910199948"). */
    public static final String DEVICE_KEY = "8910199948";
    /** Product id found in the advertisement manufacturer data (offset 11). */
    public static final String PRODUCT_ID = "q3s6ps";

    private Protocol() {}

    private static final int[] CRC_TABLE = {
        0,7,14,9,28,27,18,21,56,63,54,49,36,35,42,45,112,119,126,121,108,107,98,101,72,79,70,65,84,83,90,93,
        224,231,238,233,252,251,242,245,216,223,214,209,196,195,202,205,144,151,158,153,140,139,130,133,168,175,166,161,180,179,186,189,
        199,192,201,206,219,220,213,210,255,248,241,246,227,228,237,234,183,176,185,190,171,172,165,162,143,136,129,134,147,148,157,154,
        39,32,41,46,59,60,53,50,31,24,17,22,3,4,13,10,87,80,89,94,75,76,69,66,111,104,97,102,115,116,125,122,
        137,142,135,128,149,146,155,156,177,182,191,184,173,170,163,164,249,254,247,240,229,226,235,236,193,198,207,200,221,218,211,212,
        105,110,103,96,117,114,123,124,81,86,95,88,77,74,67,68,25,30,23,16,5,2,11,12,33,38,47,40,61,58,51,52,
        78,73,64,71,82,85,92,91,118,113,120,127,106,109,100,99,62,57,48,55,34,37,44,43,6,1,8,15,26,29,20,19,
        174,169,160,167,178,181,188,187,150,145,152,159,138,141,132,131,222,217,208,215,194,197,204,203,230,225,232,239,250,253,244,243
    };

    public static int crc8(byte[] data, int off, int len) {
        int c = 0;
        for (int i = 0; i < len; i++) {
            c = CRC_TABLE[(c ^ (data[off + i] & 0xff)) & 0xff] & 0xff;
        }
        return c;
    }

    /** The 155-byte network/config packet sent right after notifications are enabled. */
    public static byte[] networkConfig() {
        // mini program: [1,153] + 102 zeros + key(10) + 41 zeros = 155 bytes
        byte[] b = new byte[155];
        b[0] = 1;
        b[1] = (byte) 153;               // 0x99
        byte[] key = DEVICE_KEY.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(key, 0, b, 104, key.length);
        return b;
    }

    public static byte[] query() {
        return new byte[]{2, 1, 0};
    }

    /** Command 3, single DP entry: [3][len][dpId][value LE 1-2 bytes]. */
    public static byte[] dpCmd(int dpId, int value) {
        int n = value < 256 ? 1 : 2;
        byte[] m = new byte[3 + n];
        m[0] = 3;
        m[1] = (byte) (1 + n);
        m[2] = (byte) dpId;
        m[3] = (byte) (value & 0xff);
        if (n == 2) m[4] = (byte) ((value >> 8) & 0xff);
        return m;
    }

    /** Split a logical message into 20-byte on-air packets. */
    public static List<byte[]> chunk(byte[] msg) {
        List<byte[]> out = new ArrayList<>();
        int total = (msg.length + 16) / 17;
        if (total == 0) total = 1;
        for (int r = 0; r < total; r++) {
            byte[] p = new byte[20];
            p[0] = 1;
            p[1] = (byte) (r | (r == total - 1 ? 0x80 : 0));
            for (int k = 0; k < 17; k++) {
                int src = r * 17 + k;
                p[2 + k] = src < msg.length ? msg[src] : 0;
            }
            p[19] = (byte) crc8(p, 0, 19);
            out.add(p);
        }
        return out;
    }

    public static String hex(byte[] b) {
        if (b == null) return "";
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format("%02X", x & 0xff));
        return sb.toString();
    }

    /**
     * Parse a status message exactly like the mini program's hextool.g():
     * starting at index 1, entry = [len][dpId][value], stride len+2.
     * A tolerant second pass with stride len+1 is used when the strict pass
     * does not consume the buffer cleanly, so devices that omit the padding
     * byte still decode correctly.
     */
    public static Map<Integer, Object> parseStatus(byte[] m) {
        Map<Integer, Object> strict = parseStatus(m, 2);
        if (strict != null) return strict;
        Map<Integer, Object> alt = parseStatus(m, 1);
        return alt != null ? alt : new LinkedHashMap<>();
    }

    private static Map<Integer, Object> parseStatus(byte[] m, int extra) {
        LinkedHashMap<Integer, Object> out = new LinkedHashMap<>();
        int i = 1;
        while (i < m.length) {
            int len = m[i] & 0xff;
            if (len == 0) break;
            if (i + 1 >= m.length) return null;
            int key = m[i + 1] & 0xff;
            if (key == 0 || key > 128) return null;
            if (len < 5) {
                if (i + len > m.length) return null;
                long v = 0;
                if (len == 2) v = m[i + 2] & 0xffL;
                else if (len == 3) v = (m[i + 2] & 0xffL) | ((m[i + 3] & 0xffL) << 8);
                else if (len == 4) v = (m[i + 2] & 0xffL) | ((m[i + 3] & 0xffL) << 8) | ((m[i + 4] & 0xffL) << 16);
                out.put(key, v);
            } else {
                StringBuilder sb = new StringBuilder();
                for (int s = 0; s < len - 1 && i + s + 2 < m.length; s++) {
                    sb.append(String.format("%02X", m[i + s + 2] & 0xff));
                }
                out.put(key, sb.toString());
            }
            i += len + extra;
        }
        return out;
    }
}
