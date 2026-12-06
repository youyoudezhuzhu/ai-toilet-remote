package com.selfop.tmc;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/** Checks update.json on GitHub, downloads the signed APK and verifies its SHA-256. */
public final class UpdateChecker {

    public static final String MANIFEST_URL =
            "https://raw.githubusercontent.com/youyoudezhuzhu/ai-toilet-remote/main/update.json";
    private static final String USER_AGENT = "AI-Toilet-Remote-Updater";

    private UpdateChecker() {}

    public static class Info {
        public int versionCode;
        public String versionName = "";
        public String apkUrl = "";
        public String sha256 = "";
        public String notes = "";
    }

    public interface CheckCallback {
        void done(Info info);
        void error(String message);
    }

    public interface DownloadCallback {
        void progress(int percent);
        void done(File file);
        void error(String message);
    }

    public static int localVersionCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) return (int) pi.getLongVersionCode();
            return pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String localVersionName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "" : pi.versionName;
        } catch (Exception e) {
            return "";
        }
    }

    public static void check(final CheckCallback cb) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                String url = MANIFEST_URL + "?t=" + System.currentTimeMillis();
                conn = open(url);
                int code = conn.getResponseCode();
                if (code != 200) throw new IOException("HTTP " + code);
                String body = readAll(conn.getInputStream());
                JSONObject o = new JSONObject(body);
                Info info = new Info();
                info.versionCode = o.getInt("versionCode");
                info.versionName = o.optString("versionName", "");
                info.apkUrl = o.getString("apkUrl");
                info.sha256 = o.optString("sha256", "");
                info.notes = o.optString("notes", "");
                URL apk = new URL(info.apkUrl);
                if (!"https".equalsIgnoreCase(apk.getProtocol())) {
                    throw new IOException("更新地址必须是 HTTPS");
                }
                String host = apk.getHost();
                if (host == null || !(host.endsWith("github.com")
                        || host.endsWith("githubusercontent.com"))) {
                    throw new IOException("更新地址不是 GitHub");
                }
                cb.done(info);
            } catch (Exception e) {
                cb.error(message(e));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }, "update-check").start();
    }

    public static void download(final Info info, final File target, final DownloadCallback cb) {
        new Thread(() -> {
            File part = null;
            HttpURLConnection conn = null;
            try {
                part = new File(target.getParentFile(), "update.apk.part");
                if (part.exists()) part.delete();
                conn = open(info.apkUrl);
                int code = conn.getResponseCode();
                if (code != 200) throw new IOException("HTTP " + code);
                long total = conn.getContentLengthLong();
                InputStream in = conn.getInputStream();
                FileOutputStream out = new FileOutputStream(part);
                byte[] buf = new byte[16 * 1024];
                long read = 0;
                int n;
                int last = -1;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    read += n;
                    if (total > 0) {
                        int p = (int) (read * 100 / total);
                        if (p != last) {
                            last = p;
                            cb.progress(Math.min(100, p));
                        }
                    }
                }
                out.close();
                in.close();
                conn.disconnect();
                conn = null;
                if (!info.sha256.isEmpty()) {
                    String actual = sha256(part);
                    if (!actual.equalsIgnoreCase(info.sha256)) {
                        part.delete();
                        throw new IOException("安装包校验失败，请稍后重试");
                    }
                }
                if (target.exists() && !target.delete()) {
                    throw new IOException("无法覆盖旧安装包");
                }
                if (!part.renameTo(target)) {
                    throw new IOException("无法保存安装包");
                }
                part = null;
                cb.done(target);
            } catch (Exception e) {
                if (part != null) part.delete();
                cb.error(message(e));
            } finally {
                if (conn != null) conn.disconnect();
            }
        }, "update-download").start();
    }

    // ---------------------------------------------------------------- helpers

    private static HttpURLConnection open(String url) throws IOException {
        String current = url;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.isEmpty()) throw new IOException("重定向缺少地址");
                current = new URL(new URL(current), location).toString();
                continue;
            }
            return conn;
        }
        throw new IOException("重定向次数过多");
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        byte[] buf = new byte[16 * 1024];
        int n;
        while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        in.close();
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b & 0xff));
        return sb.toString();
    }

    private static String message(Exception e) {
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }
}
