package com.elgonady.watr;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** تحديث هادي من آخر إصدار على GitHub — من غير توكن ومن غير حساب. */
final class Updater {
    static final String API = "https://api.github.com/repos/MrAbdullaElgonady/watr/releases/latest";
    static final Handler H = new Handler(Looper.getMainLooper());

    static class Info { public String tag, notes, apkUrl; public long size; }
    interface Result { void on(Info info, String error); }
    interface Progress { void on(int pct, File done, String error); }

    private Updater() { }

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("upd", Context.MODE_PRIVATE); }

    static Info cached(Context c) {
        SharedPreferences p = sp(c);
        String t = p.getString("tag", null);
        if (t == null) return null;
        Info i = new Info();
        i.tag = t;
        i.notes = p.getString("notes", "");
        i.apkUrl = p.getString("url", "");
        i.size = p.getLong("size", 0);
        return isNewer(c, i.tag, p.getLong("pub", 0)) ? i : null;
    }

    static long installTime(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).lastUpdateTime; } catch (Throwable e) { return 0; }
    }

    static int myCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Throwable e) { return 0; }
    }

    /** الوسم v1.0.N والبناء بياخد versionCode = 1000 + N، فالمقارنة مضبوطة. */
    static boolean isNewer(Context c, String tag, long publishedMs) {
        int code = myCode(c);
        try {
            int n = Integer.parseInt(tag.substring(tag.lastIndexOf('.') + 1));
            if (code >= 1000) return 1000 + n > code;
        } catch (Throwable ignored) { }
        return publishedMs > installTime(c) + 60_000L;
    }

    /** بيفحص مرة كل 24 ساعة إلا لو force. لو مفيش نت بيرجع بهدوء. */
    static void check(final Context ctx, final boolean force, final Result cb) {
        final Context c = ctx.getApplicationContext();
        if (!force && System.currentTimeMillis() - sp(c).getLong("last", 0) < 24L * 3600_000L) {
            final Info ci = cached(c);
            H.post(new Runnable() { @Override public void run() { cb.on(ci, null); } });
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                Info found = null;
                String err = null;
                try {
                    HttpURLConnection h = (HttpURLConnection) new URL(API).openConnection();
                    h.setConnectTimeout(8000);
                    h.setReadTimeout(10000);
                    h.setRequestProperty("Accept", "application/vnd.github+json");
                    h.setRequestProperty("User-Agent", "Watr");
                    if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
                    String body = readAll(h.getInputStream());
                    JSONObject j = new JSONObject(body);
                    String tag = j.getString("tag_name");
                    long pub = parseDate(j.optString("published_at"));
                    JSONArray as = j.optJSONArray("assets");
                    String url = null;
                    long size = 0;
                    for (int i = 0; as != null && i < as.length(); i++) {
                        JSONObject a = as.getJSONObject(i);
                        if (a.optString("name").endsWith(".apk")) {
                            url = a.getString("browser_download_url");
                            size = a.optLong("size");
                            break;
                        }
                    }
                    sp(c).edit().putLong("last", System.currentTimeMillis()).putString("tag", tag)
                            .putString("notes", j.optString("body", ""))
                            .putString("url", url == null ? "" : url)
                            .putLong("size", size).putLong("pub", pub).apply();
                    if (url != null && isNewer(c, tag, pub)) {
                        found = new Info();
                        found.tag = tag;
                        found.notes = j.optString("body", "");
                        found.apkUrl = url;
                        found.size = size;
                    }
                } catch (Throwable e) {
                    err = "مفيش إنترنت أو مفيش رد دلوقتي";
                }
                final Info f = found;
                final String e2 = err;
                H.post(new Runnable() { @Override public void run() { cb.on(f, e2); } });
            }
        }, "watr-update").start();
    }

    static long parseDate(String s) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(s);
            return d == null ? 0 : d.getTime();
        } catch (Throwable e) { return 0; }
    }

    static String readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        in.close();
        return o.toString("UTF-8");
    }

    static File apkFile(Context c) { return new File(new File(c.getCacheDir(), "updates"), "watr-update.apk"); }

    /** ينزّل الـAPK في الكاش مع نسبة التقدم. */
    static void download(final Context ctx, final Info info, final Progress cb) {
        final Context c = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                File dir = new File(c.getCacheDir(), "updates");
                dir.mkdirs();
                File[] old = dir.listFiles();
                for (int i = 0; old != null && i < old.length; i++) old[i].delete();
                final File out = apkFile(c);
                try {
                    HttpURLConnection h = (HttpURLConnection) new URL(info.apkUrl).openConnection();
                    h.setConnectTimeout(10000);
                    h.setReadTimeout(20000);
                    h.setInstanceFollowRedirects(true);
                    h.setRequestProperty("User-Agent", "Watr");
                    if (h.getResponseCode() != 200) throw new Exception("HTTP " + h.getResponseCode());
                    long total = h.getContentLengthLong() > 0 ? h.getContentLengthLong() : info.size;
                    long got = 0;
                    int last = -1;
                    InputStream in = h.getInputStream();
                    FileOutputStream fo = new FileOutputStream(out);
                    try {
                        byte[] b = new byte[32768];
                        int n;
                        while ((n = in.read(b)) > 0) {
                            fo.write(b, 0, n);
                            got += n;
                            int pct = total > 0 ? (int) (got * 100 / total) : 0;
                            if (pct != last) {
                                last = pct;
                                final int pp = pct;
                                H.post(new Runnable() { @Override public void run() { cb.on(pp, null, null); } });
                            }
                        }
                    } finally {
                        try { in.close(); } catch (Throwable ignored) { }
                        try { fo.close(); } catch (Throwable ignored) { }
                    }
                    if (total > 0 && got < total) throw new Exception("short");
                    H.post(new Runnable() { @Override public void run() { cb.on(100, out, null); } });
                } catch (Throwable e) {
                    out.delete();
                    H.post(new Runnable() { @Override public void run() { cb.on(0, null, "التنزيل وقف. حاول تاني بعد شوية"); } });
                }
            }
        }, "watr-update-dl").start();
    }

    static boolean canInstall(Context c) {
        try { return Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls(); } catch (Throwable e) { return false; }
    }

    static Intent permissionIntent(Context c) {
        return new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
    }

    /** التثبيت من خلال جلسة PackageInstaller — من غير FileProvider ولا مسار ملف. */
    static void install(Context c) {
        try {
            android.content.pm.PackageInstaller pi = c.getPackageManager().getPackageInstaller();
            android.content.pm.PackageInstaller.SessionParams p = new android.content.pm.PackageInstaller.SessionParams(
                    android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            int id = pi.createSession(p);
            android.content.pm.PackageInstaller.Session s = pi.openSession(id);
            java.io.File apk = apkFile(c);
            java.io.InputStream in = new java.io.FileInputStream(apk);
            java.io.OutputStream out = s.openWrite("base.apk", 0, apk.length());
            try {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
            } finally {
                try { in.close(); } catch (Throwable ignored) { }
                try { out.close(); } catch (Throwable ignored) { }
            }
            s.fsync(out);
            android.content.Intent res = new android.content.Intent(c, MainActivity.class)
                    .setAction("com.elgonady.watr.INSTALL_RESULT");
            int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT
                    | (android.os.Build.VERSION.SDK_INT >= 31 ? android.app.PendingIntent.FLAG_MUTABLE : 0);
            android.app.PendingIntent pend = android.app.PendingIntent.getActivity(c, id, res, flags);
            s.commit(pend.getIntentSender());
            s.close();
        } catch (Throwable t) {
            Log.w("install: " + t);
            try {
                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW);
                i.setDataAndType(android.net.Uri.parse("https://github.com/MrAbdullaElgonady/watr/releases/latest"),
                        "text/html").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(i);
            } catch (Throwable ignored) { }
        }
    }

}

