package com.elgonady.watr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.Size;
import android.view.View;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * أغلفة حقيقية: فريم من الفيديو نفسه، وصورة الألبوم للصوت.
 * كاش في الرام + كاش على القرص، والتحميل في الخلفية عشان القايمة ماتبطأش.
 */
final class Thumb {

    private static final LruCache<String, Bitmap> MEM =
            new LruCache<String, Bitmap>(12 * 1024 * 1024) {
                @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
            };
    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Set<String> BUSY = Collections.synchronizedSet(new HashSet<String>());
    private static final int PX = 320;

    private Thumb() { }

    static String key(Lib.Item it) {
        return (it.video ? "v" : "a") + it.id;
    }

    /** يحط الغلاف في الـImageView لو موجود، وإلا يحمّله في الخلفية ويرجع يحطه. */
    static void into(final Context c, final Lib.Item it, final ImageView iv) {
        if (it == null || iv == null) return;
        final String k = key(it);
        iv.setTag(k);
        Bitmap b = MEM.get(k);
        if (b != null) {
            iv.setImageBitmap(b);
            iv.setVisibility(View.VISIBLE);
            return;
        }
        iv.setVisibility(View.INVISIBLE);
        if (!BUSY.add(k)) return;
        final Context app = c.getApplicationContext();
        POOL.execute(new Runnable() {
            @Override public void run() {
                Bitmap out = null;
                try {
                    File f = file(app, k);
                    if (f.exists() && f.length() > 0) out = decode(f);
                    if (out == null) {
                        out = make(app, it);
                        if (out != null) save(f, out);
                    }
                } catch (Throwable t) {
                    Crash.note(app, "thumb " + k + " — " + t);
                }
                final Bitmap bmp = out;
                H.post(new Runnable() {
                    @Override public void run() {
                        BUSY.remove(k);
                        if (bmp == null) return;
                        MEM.put(k, bmp);
                        if (k.equals(iv.getTag())) {
                            iv.setImageBitmap(bmp);
                            iv.setVisibility(View.VISIBLE);
                        }
                    }
                });
            }
        });
    }

    private static File file(Context c, String k) {
        File d = new File(c.getCacheDir(), "thumbs");
        if (!d.exists()) d.mkdirs();
        return new File(d, k + ".jpg");
    }

    private static Bitmap decode(File f) {
        try {
            return BitmapFactory.decodeFile(f.getAbsolutePath());
        } catch (Throwable t) {
            return null;
        }
    }

    private static void save(File f, Bitmap b) {
        try {
            FileOutputStream out = new FileOutputStream(f);
            b.compress(Bitmap.CompressFormat.JPEG, 85, out);
            out.close();
        } catch (Throwable ignored) { }
    }

    private static Bitmap make(Context c, Lib.Item it) {
        try {
            if (Build.VERSION.SDK_INT >= 29 && it.uri != null) {
                Bitmap b = c.getContentResolver().loadThumbnail(it.uri, new Size(PX, PX), null);
                if (b != null) return square(b);
            }
            if (it.video) {
                Bitmap b = android.provider.MediaStore.Video.Thumbnails.getThumbnail(
                        c.getContentResolver(), it.id,
                        android.provider.MediaStore.Video.Thumbnails.MINI_KIND, null);
                if (b != null) return square(b);
            }
        } catch (Throwable t) {
            Crash.note(c, "thumb make " + it.id + " — " + t);
        }
        return null;
    }

    /** يقصّ الغلاف مربّع من النص عشان مايتشوّهش. */
    private static Bitmap square(Bitmap b) {
        try {
            int w = b.getWidth(), h = b.getHeight();
            int m = Math.min(w, h);
            if (m <= 0) return b;
            int x = (w - m) / 2, y = (h - m) / 2;
            Bitmap crop = Bitmap.createBitmap(b, x, y, m, m);
            if (m == PX) return crop;
            return Bitmap.createScaledBitmap(crop, PX, PX, true);
        } catch (Throwable t) {
            return b;
        }
    }
}
