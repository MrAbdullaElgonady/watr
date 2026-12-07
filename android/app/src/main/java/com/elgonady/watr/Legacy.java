package com.elgonady.watr;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * ترحيل بيانات النسخة القديمة (الويب) عند أول تشغيل بعد التحديث.
 * بنقرأ ملف الإعدادات القديم "watr"/"ui" وبننسخه زي ماهو في مخزن التطبيق الجديد،
 * وبنحتفظ بالأصلي زي ما هو (قراءة بس) عشان ما يضيعش لو حصل أي حاجة.
 */
final class Legacy {
    private static final String OLD = "watr";
    private static final String NEW = "watr_native";

    private Legacy() { }

    static void importOnce(Context c) {
        try {
            SharedPreferences np = c.getSharedPreferences(NEW, Context.MODE_PRIVATE);
            if (np.getBoolean("imported", false)) return;
            SharedPreferences op = c.getSharedPreferences(OLD, Context.MODE_PRIVATE);
            String ui = op.getString("ui", null);
            SharedPreferences.Editor e = np.edit().putBoolean("imported", true)
                    .putLong("imported_at", System.currentTimeMillis());
            if (ui != null && !ui.isEmpty()) {
                e.putString("legacy_ui", ui);
                e.putInt("legacy_playlists", playlists(ui));
                e.putInt("legacy_recent", count(ui, "recent"));
                e.putInt("legacy_resume", keys(ui, "resume"));
            }
            e.apply();
        } catch (Throwable t) {
            Log.w("legacy import: " + t);
        }
    }

    static int playlists(Context c) {
        try { return c.getSharedPreferences(NEW, Context.MODE_PRIVATE).getInt("legacy_playlists", 0); }
        catch (Throwable t) { return 0; }
    }

    private static int playlists(String ui) {
        try {
            JSONArray a = new JSONObject(ui).optJSONArray("playlists");
            return a == null ? 0 : a.length();
        } catch (Throwable t) { return 0; }
    }

    private static int count(String ui, String key) {
        try {
            JSONArray a = new JSONObject(ui).optJSONArray(key);
            return a == null ? 0 : a.length();
        } catch (Throwable t) { return 0; }
    }

    private static int keys(String ui, String key) {
        try {
            JSONObject m = new JSONObject(ui).optJSONObject(key);
            return m == null ? 0 : m.length();
        } catch (Throwable t) { return 0; }
    }
}
