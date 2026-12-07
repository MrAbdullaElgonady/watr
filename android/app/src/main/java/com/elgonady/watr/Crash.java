package com.elgonady.watr;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * سجل الأخطاء — نسختين منفصلتين:
 *   crash.txt : استثناء حقيقي وقّع التطبيق (بيتقري في الفتح وبعدها بيتمسح، من غير شاشة).
 *   notes.txt : سجل تشخيص صامت (أحداث التشغيل العادية + أخطاء المشغل) بيتقص لو كبر.
 * المستخدم مش بيشوف أي نص من الاتنين.
 */
final class Crash {

    private static final long NOTES_MAX = 120000;

    private Crash() { }

    static void install(final Context c) {
        final Context app = c.getApplicationContext();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread th, Throwable e) {
                try { save(app, e, th); } catch (Throwable ignored) { }
                if (prev != null) { prev.uncaughtException(th, e); return; }
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
    }

    private static File dir(Context c) {
        File d = new File(c.getFilesDir(), "logs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File file(Context c) { return new File(dir(c), "crash.txt"); }

    static File notesFile(Context c) { return new File(dir(c), "notes.txt"); }

    static void save(Context c, Throwable e, Thread th) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("الوقت: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()));
            pw.println("الجهاز: " + Build.MANUFACTURER + " " + Build.MODEL
                    + " — أندرويد " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")");
            pw.println("إصدار وتر: " + ver(c));
            if (th != null) pw.println("الخيط: " + th.getName());
            pw.println();
            e.printStackTrace(pw);
            pw.flush();
            write(file(c), sw.toString(), false);
        } catch (Throwable ignored) { }
    }

    /** سطر تشخيص صامت — بيروح لـ notes.txt بس، مش لملف الأعطال. */
    static void note(Context c, String text) {
        try {
            File f = notesFile(c);
            if (f.exists() && f.length() > NOTES_MAX) trim(f);
            write(f, "[" + new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "] " + text + "\n", true);
        } catch (Throwable ignored) { }
    }

    private static void trim(File f) {
        try {
            long keep = NOTES_MAX / 2;
            long len = f.length();
            byte[] b = new byte[(int) Math.min(len, keep)];
            FileInputStream in = new FileInputStream(f);
            in.skip(len - b.length);
            int n = in.read(b);
            in.close();
            if (n <= 0) return;
            write(f, new String(b, 0, n, "UTF-8"), false);
        } catch (Throwable ignored) { }
    }

    private static void write(File f, String text, boolean append) {
        try {
            FileOutputStream fos = new FileOutputStream(f, append);
            OutputStreamWriter w = new OutputStreamWriter(fos, "UTF-8");
            w.write(text);
            w.close();
        } catch (Throwable ignored) { }
    }

    private static String readFile(File f) {
        try {
            if (!f.exists()) return "";
            byte[] b = new byte[(int) f.length()];
            FileInputStream in = new FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n > 0 ? new String(b, 0, n, "UTF-8") : "";
        } catch (Throwable t) {
            return "";
        }
    }

    /** نص العطل الحقيقي بس (مش سجل التشخيص). */
    static String read(Context c) { return readFile(file(c)); }

    /** سجل التشخيص الصامت. */
    static String readNotes(Context c) { return readFile(notesFile(c)); }

    static void clearCrash(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) { }
    }

    static void clear(Context c) {
        clearCrash(c);
        try { notesFile(c).delete(); } catch (Throwable ignored) { }
    }

    static void copy(Context c, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("وتر — تقرير خطأ", text));
        } catch (Throwable ignored) { }
    }

    private static String ver(Context c) {
        try {
            return String.valueOf(c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName);
        } catch (Throwable t) {
            return "?";
        }
    }
}
