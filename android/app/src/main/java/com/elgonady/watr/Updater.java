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

/**
 * تحديث هادي: بيسأل موقع وتر الأول (ملف صغير على elgonady.com)،
 * وGitHub بيبقى احتياطي بس لو الموقع مش راد.
 */
final class Updater {
    /** المصدر الأساسي: ملف JSON على موقع وتر. */
    static final String SITE = "https://elgonady.com/downloads/watr-version.json";
    /** الاحتياطي: آخر إصدار على GitHub. */
    static final String API = "https://api.github.com/repos/MrAbdullaElgonady/watr/releases?per_page=20";
    /** صفحة التطبيق اللي بتتفتح لو التثبيت التلقائي مش ممكن. */
    static final String PAGE = "https://elgonady.com/watr/";

    static final Handler H = new Handler(Looper.getMainLooper());

    static class Info { public String tag, notes, apkUrl, sha256; public long size; }
    interface Result { void on(Info info, String error); }
    interface Progress { void on(int pct, File done, String error); }

    private Updater() { }

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("upd", Context.MODE_PRIVATE); }

    /** بياخد "sha256:abc…" أو "abc…" وبيرجع ٦٤ حرف hex صغيرة، أو null لو مش صالحة. */
    static String normSha(String v) {
        if (v == null) return null;
        String t = v.trim().toLowerCase(Locale.US);
        if (t.startsWith("sha256:")) t = t.substring(7);
        return t.matches("[0-9a-f]{64}") ? t : null;
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (int i = 0; i < b.length; i++) sb.append(String.format(Locale.US, "%02x", b[i]));
        return sb.toString();
    }

    static Info cached(Context c) {
        SharedPreferences p = sp(c);
        String t = p.getString("tag", null);
        if (t == null) return null;
        Info i = new Info();
        i.tag = t;
        i.notes = p.getString("notes", "");
        i.apkUrl = p.getString("url", "");
        i.size = p.getLong("size", 0);
        i.sha256 = p.getString("sha", null);
        return (i.sha256 != null && safeUrl(i.apkUrl) && isNewer(c, i.tag, p.getLong("pub", 0))) ? i : null;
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

    static String myName(Context c) {
        try { return String.valueOf(c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName); }
        catch (Throwable e) { return "0"; }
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

    static boolean isNewerName(Context c, String version) {
        try {
            String[] a = version.replaceFirst("^v", "").split("\\.");
            String[] b = myName(c).replaceFirst("^v", "").split("\\.");
            int len = Math.max(a.length, b.length);
            for (int i = 0; i < len; i++) {
                int x = i < a.length ? Integer.parseInt(a[i].trim()) : 0;
                int y = i < b.length ? Integer.parseInt(b[i].trim()) : 0;
                if (x > y) return true;
                if (x < y) return false;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    /** فحص كل 12 ساعة. لو الفحص فشل، بنستنى 6 ساعات وبعدها نحاول تاني. */
    static void check(final Context ctx, final boolean force, final Result cb) {
        final Context c = ctx.getApplicationContext();
        long last = sp(c).getLong("last", 0);
        if (!force && System.currentTimeMillis() - last < 12L * 3600_000L) {
            final Info ci = cached(c);
            H.post(new Runnable() { @Override public void run() { cb.on(ci, null); } });
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                Info found = fromGitHub(c);
                boolean ok = found != null || sp(c).getBoolean("ok", false);
                if (found == null) found = fromSite(c);
                if (found != null) ok = true;
                sp(c).edit().putLong("last", System.currentTimeMillis() - (ok ? 0L : 6L * 3600_000L))
                        .putBoolean("ok", ok).apply();
                final Info f = found;
                H.post(new Runnable() { @Override public void run() { cb.on(f, null); } });
            }
        }, "watr-update").start();
    }

    /** رابط آمن بس: github.com أو objects.githubusercontent.com. */
    static boolean safeUrl(String u) {
        try {
            if (u == null) return false;
            java.net.URL url = new java.net.URL(u);
            if (!"https".equalsIgnoreCase(url.getProtocol())) return false;
            String host = url.getHost() == null ? "" : url.getHost().toLowerCase(Locale.US);
            return host.equals("github.com")
                    || host.equals("objects.githubusercontent.com")
                    || host.equals("api.github.com")
                    || host.equals("elgonady.com")
                    || host.equals("www.elgonady.com");
        } catch (Throwable t) {
            return false;
        }
    }

    /** المصدر الأساسي: قائمة إصدارات GitHub — أول إصدار أحدث من اللي عندنا وفيه APK. */
    private static Info fromGitHub(Context c) {
        try {
            HttpURLConnection h = (HttpURLConnection) new URL(API).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(10000);
            h.setRequestProperty("Accept", "application/vnd.github+json");
            h.setRequestProperty("User-Agent", "Watr");
            if (h.getResponseCode() != 200) return null;
            JSONArray list = new JSONArray(readAll(h.getInputStream()));
            int mine = myCode(c);
            String bestTag = null;
            String bestUrl = null;
            String bestSha = null;
            String bestNotes = "";
            long bestSize = 0;
            int bestCode = -1;
            for (int r = 0; r < list.length(); r++) {
                JSONObject rel = list.optJSONObject(r);
                if (rel == null) continue;
                String tag = rel.optString("tag_name", "");
                if (!tag.startsWith("v1.0.")) continue;
                int code = 0;
                try { code = 1000 + Integer.parseInt(tag.substring(tag.lastIndexOf('.') + 1)); }
                catch (Throwable ignored) { continue; }
                if (code <= mine || code <= bestCode) continue;
                JSONArray as = rel.optJSONArray("assets");
                String url = null;
                String sha = null;
                long size = 0;
                for (int i = 0; as != null && i < as.length(); i++) {
                    JSONObject a = as.getJSONObject(i);
                    String name = a.optString("name", "");
                    if (name.endsWith(".apk")) {
                        String u = a.optString("browser_download_url", "");
                        if (safeUrl(u)) { url = u; size = a.optLong("size"); sha = normSha(a.optString("digest", "")); }
                        break;
                    }
                }
                if (url == null) continue;
                if (sha == null) continue; // مفيش بصمة = مفيش تحديث
                bestCode = code;
                bestTag = tag;
                bestUrl = url;
                bestSize = size;
                bestSha = sha;
                bestNotes = rel.optString("body", "");
            }
            if (bestUrl == null) return null;
            sp(c).edit().putString("tag", bestTag).putString("notes", bestNotes)
                    .putString("url", bestUrl).putLong("size", bestSize).putString("sha", bestSha)
                    .putLong("pub", System.currentTimeMillis()).apply();
            Info i = new Info();
            i.tag = bestTag;
            i.notes = bestNotes;
            i.apkUrl = bestUrl;
            i.size = bestSize;
            i.sha256 = bestSha;
            return i;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** احتياطي: ملف النسخة على الموقع لو GitHub مش راد. */
    private static Info fromSite(Context c) {
        try {
            // كاسر كاش: نفس الملف بيتغير في مكانه مع كل إصدار
            HttpURLConnection h = (HttpURLConnection) new URL(SITE + "?t=" + System.currentTimeMillis()).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(10000);
            h.setRequestProperty("User-Agent", "Watr");
            h.setRequestProperty("Cache-Control", "no-cache");
            if (h.getResponseCode() != 200) return null;
            JSONObject j = new JSONObject(readAll(h.getInputStream()));
            String version = j.optString("version", "").trim();
            if (version.isEmpty()) return null;
            int code = j.optInt("code", 0);
            String apk = j.optString("apk", "").trim();
            if (!safeUrl(apk)) return null;
            String sha = normSha(j.optString("sha256", ""));
            if (sha == null) return null; // مفيش بصمة = مفيش تحديث
            long size = j.optLong("size", 0);
            String notes = j.optString("notes", "");
            String tag = version.startsWith("v") ? version : "v" + version;
            boolean newer = code > 0 ? code > myCode(c) : isNewerName(c, version);
            if (!newer) return null;
            sp(c).edit().putString("tag", tag).putString("notes", notes)
                    .putString("url", apk).putLong("size", size).putString("sha", sha)
                    .putLong("pub", System.currentTimeMillis()).apply();
            Info i = new Info();
            i.tag = tag;
            i.notes = notes;
            i.apkUrl = apk;
            i.size = size;
            i.sha256 = sha;
            return i;
        } catch (Throwable ignored) {
            return null;
        }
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
                    if (!safeUrl(info.apkUrl)) throw new Exception("دومين غير مسموح");
                    if (info.sha256 == null) throw new Exception("مفيش بصمة");
                    java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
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
                            md.update(b, 0, n);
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
                    if (!hex(md.digest()).equalsIgnoreCase(info.sha256)) throw new Exception("hash");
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

    /** يفتح صفحة التطبيق على موقع وتر. */
    static void openPage(Context c) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setData(Uri.parse(PAGE));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable ignored) { }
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
            openPage(c);
        }
    }
}

