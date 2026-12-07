package com.elgonady.watr;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** الشاشة الوحيدة: WebView على السيرفر المحلي + جسر للصوت والملفات. */
public class MainActivity extends Activity {

    static MainActivity inst;
    private WebView web;
    private MediaServer server;
    private String pendingUri, pendingMime;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        inst = this;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(0xFF2F4A24);
        getWindow().setNavigationBarColor(0xFFF3F6EC);
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        }

        server = new MediaServer(this);
        server.start();

        try { startService(new Intent(this, MediaService.class)); } catch (Throwable t) { Log.w("svc: " + t); }

        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setTextZoom(100);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(false);
        web.setBackgroundColor(0xFFF3F6EC);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.addJavascriptInterface(new Bridge(), "WatrNative");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return false; }

            @Override public void onReceivedError(WebView v, WebResourceRequest r, android.webkit.WebResourceError e) {
                try {
                    if (r != null && r.isForMainFrame()) showLoadError(e == null ? "" : String.valueOf(e.getDescription()));
                } catch (Throwable t) { Log.w("onerr: " + t); }
            }

            @Override public void onReceivedError(WebView v, int code, String desc, String failingUrl) {
                showLoadError(desc == null ? ("code " + code) : desc);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                Log.i("js: " + m.message() + " @" + m.lineNumber());
                return true;
            }
        });

        handleIntent(getIntent());
        web.loadUrl(server.base() + "/ui/index.html");
        askPermissions();
    }

    private void handleIntent(Intent it) {
        if (it == null) return;
        try {
            Uri u = it.getData();
            if (u == null && it.getClipData() != null && it.getClipData().getItemCount() > 0) {
                u = it.getClipData().getItemAt(0).getUri();
            }
            if (u != null) {
                pendingUri = u.toString();
                pendingMime = it.getType() == null ? "" : it.getType();
            }
        } catch (Throwable t) { Log.w("intent: " + t); }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
        if (pendingUri != null) {
            try {
                JSONObject o = new JSONObject();
                o.put("type", "intent");
                o.put("uri", pendingUri);
                o.put("mime", pendingMime == null ? "" : pendingMime);
                emit(o.toString());
            } catch (Throwable ignored) { }
        }
    }

    /** إرسال حدث لواجهة الويب. */
    void emit(final String json) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    if (web != null) web.evaluateJavascript("window.WatrUI&&WatrUI.onNative(" + JSONObject.quote(json) + ")", null);
                } catch (Throwable ignored) { }
            }
        });
    }

    /** لو الواجهة نفسها ما حملتش، نعرض السبب بدل شاشة فاضية. */
    private void showLoadError(final String why) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    String base = server == null ? "\u0645\u0634 \u0634\u063a\u0627\u0644" : server.base();
                    String html = "<html dir=rtl><head><meta name=viewport content='width=device-width,initial-scale=1'></head>"
                            + "<body style='font-family:sans-serif;padding:24px;background:#F3F6EC;color:#2F4A24;line-height:1.7'>"
                            + "<h2 style='margin:0 0 12px'>\u0627\u0644\u0648\u0627\u062c\u0647\u0629 \u0645\u0634 \u062d\u0645\u0644\u062a</h2>"
                            + "<p style='color:#8a1f1f'>" + why + "</p>"
                            + "<p style='font-size:13px;color:#4F6F3A'>\u0627\u0644\u0633\u064a\u0631\u0641\u0631 \u0627\u0644\u0645\u062d\u0644\u064a: " + base + "</p>"
                            + "</body></html>";
                    web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                } catch (Throwable t) { Log.w("showLoadError: " + t); }
            }
        });
    }

    private void askPermissions() {
        try {
            List<String> need = new ArrayList<>();
            if (Build.VERSION.SDK_INT >= 33) {
                if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_MEDIA_AUDIO);
                if (checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_MEDIA_VIDEO);
                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
            if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 71);
        } catch (Throwable t) { Log.w("perm: " + t); }
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        emit("{\"type\":\"perm\"}");
    }

    private boolean allFiles() {
        try {
            if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
            return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    @Override public void onBackPressed() {
        try {
            web.evaluateJavascript("(function(){try{return !!(window.handleBack&&handleBack());}catch(e){return false;}})()",
                    new android.webkit.ValueCallback<String>() {
                        @Override public void onReceiveValue(String value) {
                            if (value == null || value.equals("false") || value.equals("null")) finish();
                        }
                    });
        } catch (Throwable t) { finish(); }
    }

    @Override protected void onResume() {
        super.onResume();
        emit("{\"type\":\"resume\"}");
    }

    @Override protected void onDestroy() {
        try { if (server != null) server.stop(); } catch (Throwable ignored) { }
        try { if (web != null) { web.loadUrl("about:blank"); web.destroy(); } } catch (Throwable ignored) { }
        inst = null;
        super.onDestroy();
    }

    /* ---------------- الجسر بين الويب وأندرويد ---------------- */
    public class Bridge {

        /** قراءة المكتبة في الخلفية عشان واجهة الويب ما تتجمّدش. */
        @JavascriptInterface public void scanAsync() { scanAsync(false); }

        @JavascriptInterface public void scanAsync(final boolean deep) {
            new Thread(new Runnable() {
                @Override public void run() {
                    String list = "[]";
                    String err = null;
                    try {
                        list = Library.scan(MainActivity.this, deep).toString();
                    } catch (Throwable t) {
                        err = String.valueOf(t);
                        Log.w("scanAsync: " + t);
                    }
                    try {
                        JSONObject o = new JSONObject();
                        o.put("type", "scan");
                        try { o.put("list", new JSONArray(list)); }
                        catch (Throwable t) { o.put("list", new JSONArray()); }
                        if (err != null) o.put("error", err);
                        emit(o.toString());
                    } catch (Throwable t) { Log.w("scanAsync emit: " + t); }
                }
            }, "watr-scan").start();
        }

        @JavascriptInterface public String scan() {
            try { return Library.scan(MainActivity.this).toString(); } catch (Throwable t) { Log.w("scan: " + t); return "[]"; }
        }

        @JavascriptInterface public String browse(String path) {
            try { return Library.browse(path).toString(); } catch (Throwable t) { return "{}"; }
        }

        @JavascriptInterface public String roots() {
            try { return Library.roots().toString(); } catch (Throwable t) { return "[]"; }
        }

        @JavascriptInterface public String prefsGet() {
            try { return getSharedPreferences("watr", MODE_PRIVATE).getString("ui", "{}"); } catch (Throwable t) { return "{}"; }
        }

        @JavascriptInterface public void prefsSet(String json) {
            try { getSharedPreferences("watr", MODE_PRIVATE).edit().putString("ui", json).apply(); } catch (Throwable ignored) { }
        }

        @JavascriptInterface public void loadQueue(String json, int index) {
            try {
                // الويب بيبعت url؛ نحوله لمسار محلي لو ممكن
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    if (!o.has("path") || o.optString("path").isEmpty()) {
                        String u = o.optString("url", "");
                        if (u.startsWith("content://") || u.startsWith("file://")) o.put("path", Uri.parse(u).getPath());
                    }
                }
                final String j = arr.toString();
                final int idx = index;
                runOnUiThread(new Runnable() { @Override public void run() {
                    MediaService s = MediaService.get();
                    if (s != null) s.loadQueue(j, idx);
                }});
            } catch (Throwable t) { Log.w("loadQueue: " + t); }
        }

        @JavascriptInterface public void play() { onSvc("play"); }
        @JavascriptInterface public void pause() { onSvc("pause"); }
        @JavascriptInterface public void stop() { onSvc("stop"); }

        @JavascriptInterface public void seek(final int ms) {
            runOnUiThread(new Runnable() { @Override public void run() {
                MediaService s = MediaService.get(); if (s != null) s.seek(ms);
            }});
        }

        @JavascriptInterface public void setSpeed(final float x) {
            runOnUiThread(new Runnable() { @Override public void run() {
                MediaService s = MediaService.get(); if (s != null) s.setSpeed(x);
            }});
        }

        @JavascriptInterface public void setSleepTimer(final int minutes) {
            runOnUiThread(new Runnable() { @Override public void run() {
                MediaService s = MediaService.get(); if (s != null) s.setSleep(minutes);
            }});
        }

        @JavascriptInterface public String state() {
            MediaService s = MediaService.get();
            return s == null ? "{}" : s.stateJson();
        }

        @JavascriptInterface public String info() {
            try {
                JSONObject o = new JSONObject();
                o.put("version", getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
                o.put("code", Build.VERSION.SDK_INT >= 28
                        ? getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode()
                        : getPackageManager().getPackageInfo(getPackageName(), 0).versionCode);
                o.put("pkg", getPackageName());
                o.put("platform", "android");
                o.put("sdk", Build.VERSION.SDK_INT);
                return o.toString();
            } catch (Throwable t) { return "{\"version\":\"1.0\",\"pkg\":\"com.elgonady.watr\"}"; }
        }

        @JavascriptInterface public String diag() {
            try { return Diag.collect(MainActivity.this); }
            catch (Throwable t) { Log.w("diag: " + t); return "{\"fatal\":\"" + t + "\"}"; }
        }

        @JavascriptInterface public String permState() {
            try {
                JSONObject o = new JSONObject();
                boolean media;
                if (Build.VERSION.SDK_INT >= 33) {
                    media = checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED;
                    o.put("notif", checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED);
                } else {
                    media = checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
                    o.put("notif", true);
                }
                o.put("media", media);
                o.put("allFiles", allFiles());
                return o.toString();
            } catch (Throwable t) { return "{\"media\":false,\"notif\":false,\"allFiles\":false}"; }
        }

        @JavascriptInterface public void openSettings(final String what) {
            runOnUiThread(new Runnable() { @Override public void run() {
                try {
                    Intent i;
                    if ("all".equals(what) && Build.VERSION.SDK_INT >= 30) {
                        i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                    } else if ("notif".equals(what) && Build.VERSION.SDK_INT >= 26) {
                        i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                    } else if ("media".equals(what)) {
                        askPermissions();
                        return;
                    } else {
                        i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()));
                    }
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Throwable t) {
                    try {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (Throwable ignored) { }
                }
            }});
        }

        @JavascriptInterface public void pickFolder() {
            openSettings("all");
        }

        @JavascriptInterface public void haptic() {
            try { web.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); } catch (Throwable ignored) { }
        }

        @JavascriptInterface public void rotate() {
            runOnUiThread(new Runnable() { @Override public void run() {
                try { setRequestedOrientation(getResources().getConfiguration().orientation == 2
                        ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE); } catch (Throwable ignored) { }
            }});
        }


        @JavascriptInterface public void updCheck(final boolean force) {
            Updater.check(MainActivity.this, force, new Updater.Result() {
                @Override public void on(Updater.Info info, String error) {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("type", "upd");
                        if (info != null) {
                            o.put("tag", info.tag);
                            o.put("notes", info.notes == null ? "" : info.notes);
                            o.put("size", info.size);
                            o.put("can", Updater.canInstall(MainActivity.this));
                        } else {
                            o.put("none", true);
                        }
                        emit(o.toString());
                    } catch (Throwable t) { Log.w("updCheck emit: " + t); }
                }
            });
        }

        @JavascriptInterface public void updDownload() {
            final Updater.Info info = Updater.cached(MainActivity.this);
            if (info == null) { emit("{\"type\":\"updError\",\"msg\":\"مفيش تحديث\"}"); return; }
            Updater.download(MainActivity.this, info, new Updater.Progress() {
                @Override public void on(int pct, java.io.File done, String error) {
                    try {
                        JSONObject o = new JSONObject();
                        if (error != null) { o.put("type", "updError"); o.put("msg", error); }
                        else if (done != null) { o.put("type", "updDone"); o.put("pct", 100); }
                        else { o.put("type", "updProgress"); o.put("pct", pct); }
                        emit(o.toString());
                    } catch (Throwable t) { Log.w("updProgress emit: " + t); }
                }
            });
        }

        @JavascriptInterface public void updInstall() {
            runOnUiThread(new Runnable() { @Override public void run() {
                try {
                    if (Updater.canInstall(MainActivity.this)) { Updater.install(MainActivity.this); return; }
                    new android.app.AlertDialog.Builder(MainActivity.this)
                            .setTitle("إذن التثبيت")
                            .setMessage("عشان وتر يثبّت التحديث، لازم تسمح له بالتثبيت من الإعدادات.")
                            .setPositiveButton("افتح الإعدادات", new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int w) {
                                    try { startActivity(Updater.permissionIntent(MainActivity.this)); } catch (Throwable ignored) { }
                                }
                            })
                            .setNegativeButton("مش دلوقتي", null)
                            .show();
                } catch (Throwable t) { Log.w("updInstall: " + t); }
            }});
        }

        @JavascriptInterface public void updOpenPage() {
            try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/MrAbdullaElgonady/watr/releases/latest"))); } catch (Throwable ignored) { }
        }

        @JavascriptInterface public String pendingIntent() {
            if (pendingUri == null) return "";
            try {
                JSONObject o = new JSONObject();
                o.put("uri", pendingUri);
                o.put("mime", pendingMime == null ? "" : pendingMime);
                pendingUri = null;
                return o.toString();
            } catch (Throwable t) { return ""; }
        }
    }

    private void onSvc(final String what) {
        runOnUiThread(new Runnable() { @Override public void run() {
            MediaService s = MediaService.get();
            if (s == null) return;
            if ("play".equals(what)) s.play();
            else if ("pause".equals(what)) s.pause();
            else if ("stop".equals(what)) s.stopPlay();
        }});
    }
}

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
