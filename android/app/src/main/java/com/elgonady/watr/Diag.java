package com.elgonady.watr;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;

/** تشخيص الحالة على الجهاز: أذونات، عدّادات، تخزين، حفظ، وآخر الأخطاء. */
public final class Diag {

    private Diag() { }

    private static boolean granted(Context ctx, String perm) {
        try {
            return Build.VERSION.SDK_INT < 23 || ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    static String collect(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            o.put("sdk", Build.VERSION.SDK_INT);
            o.put("device", Build.MANUFACTURER + " " + Build.MODEL);
            try {
                android.content.pm.PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                o.put("version", pi.versionName);
                o.put("code", Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : (long) pi.versionCode);
            } catch (Throwable ignored) { }

            JSONObject perms = new JSONObject();
            perms.put("mediaAudio", granted(ctx, "android.permission.READ_MEDIA_AUDIO"));
            perms.put("mediaVideo", granted(ctx, "android.permission.READ_MEDIA_VIDEO"));
            perms.put("readStorage", granted(ctx, "android.permission.READ_EXTERNAL_STORAGE"));
            perms.put("notifications", granted(ctx, "android.permission.POST_NOTIFICATIONS"));
            boolean all = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
            perms.put("allFiles", all);
            o.put("perms", perms);

            int audio = 0, video = 0, walked = 0;
            String scanError = "";
            try {
                JSONArray list = Library.scan(ctx);
                for (int i = 0; i < list.length(); i++) {
                    String id = list.optJSONObject(i) == null ? "" : list.optJSONObject(i).optString("id", "");
                    if (id.startsWith("f")) walked++;
                    else if (id.endsWith("v")) video++;
                    else audio++;
                }
                o.put("scanTotal", list.length());
            } catch (Throwable t) {
                scanError = String.valueOf(t);
            }
            JSONObject counts = new JSONObject();
            counts.put("audio", audio);
            counts.put("video", video);
            counts.put("walked", walked);
            counts.put("error", scanError);
            o.put("counts", counts);

            JSONObject store = new JSONObject();
            File root = Environment.getExternalStorageDirectory();
            int entries = -1;
            try {
                File[] fs = root.listFiles();
                entries = fs == null ? -1 : fs.length;
            } catch (Throwable ignored) { }
            store.put("root", root.getAbsolutePath());
            store.put("entries", entries);
            o.put("store", store);

            SharedPreferences sp = ctx.getSharedPreferences("watr", Context.MODE_PRIVATE);
            JSONObject prefs = new JSONObject();
            long stamp = System.currentTimeMillis();
            boolean wrote = false;
            try { wrote = sp.edit().putLong("diagPing", stamp).commit(); } catch (Throwable ignored) { }
            String ui = sp.getString("ui", "{}");
            prefs.put("file", new File(ctx.getApplicationInfo().dataDir, "shared_prefs/watr.xml").getAbsolutePath());
            prefs.put("writeOk", wrote && sp.getLong("diagPing", 0) == stamp);
            prefs.put("bytes", ui == null ? 0 : ui.length());
            int playlists = 0, recent = 0, resume = 0;
            try {
                JSONObject u = new JSONObject(ui == null ? "{}" : ui);
                JSONArray pl = u.optJSONArray("playlists");
                playlists = pl == null ? 0 : pl.length();
                JSONArray rc = u.optJSONArray("recent");
                recent = rc == null ? 0 : rc.length();
                JSONObject rs = u.optJSONObject("resume");
                resume = rs == null ? 0 : rs.length();
            } catch (Throwable ignored) { }
            prefs.put("playlists", playlists);
            prefs.put("recent", recent);
            prefs.put("resume", resume);
            o.put("prefs", prefs);

            JSONArray errs = new JSONArray();
            String[] tail = Log.tail(20);
            for (int i = 0; i < tail.length; i++) errs.put(tail[i]);
            o.put("errors", errs);
        } catch (Throwable t) {
            try { o.put("fatal", String.valueOf(t)); } catch (Throwable ignored) { }
        }
        return o.toString();
    }
}
