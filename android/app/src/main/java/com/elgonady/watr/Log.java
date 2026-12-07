package com.elgonady.watr;

/** سجل بسيط في الذاكرة (آخر 100 سطر) + logcat باسم Watr. */
public final class Log {
    static final String TAG = "Watr";
    private static final java.util.ArrayDeque<String> BUF = new java.util.ArrayDeque<String>();

    private Log() { }

    private static void add(String lvl, String m) {
        try {
            synchronized (BUF) {
                BUF.addLast(lvl + " " + m);
                while (BUF.size() > 100) BUF.removeFirst();
            }
        } catch (Throwable ignored) { }
    }

    public static void w(String m) {
        add("W", m);
        try { android.util.Log.w(TAG, String.valueOf(m)); } catch (Throwable ignored) { }
    }

    public static void i(String m) {
        add("I", m);
        try { android.util.Log.i(TAG, String.valueOf(m)); } catch (Throwable ignored) { }
    }

    public static String[] tail(int n) {
        synchronized (BUF) {
            int size = Math.min(n, BUF.size());
            String[] out = new String[size];
            int skip = BUF.size() - size;
            int i = 0;
            for (String s : BUF) {
                if (skip-- > 0) continue;
                out[i++] = s;
            }
            return out;
        }
    }
}
