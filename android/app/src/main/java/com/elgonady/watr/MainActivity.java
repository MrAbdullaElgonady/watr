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
