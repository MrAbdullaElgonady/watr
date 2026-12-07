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
        return (it.video ? "v" : "a") + it.id + "_" + it.added;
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
                } catch (Throwable ignored) { }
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

    /**
     * الغلاف: للفيديو فريم من الملف نفسه، وللصوت صورة الألبوم المدمجة.
     * أي فشل هنا حالة متوقعة (ملف مش صورة، ترميز غريب) — بيرجع null والواجهة بترسم البديل،
     * ومن غير ما يتسجل في شاشة الأخطاء.
     */
    private static Bitmap make(Context c, Lib.Item it) {
        try {
            Bitmap b = it.video ? videoArt(c, it) : audioArt(c, it);
            if (b != null) return square(b);
        } catch (Throwable ignored) { }
        return null;
    }

    private static Bitmap videoArt(Context c, Lib.Item it) {
        if (it.uri == null) return null;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                Bitmap b = c.getContentResolver().loadThumbnail(it.uri, new Size(PX, PX), null);
                if (b != null) return b;
            }
        } catch (Throwable ignored) { }
        try {
            Bitmap b = android.provider.MediaStore.Video.Thumbnails.getThumbnail(
                    c.getContentResolver(), it.id,
                    android.provider.MediaStore.Video.Thumbnails.MINI_KIND, null);
            if (b != null) return b;
        } catch (Throwable ignored) { }
        return null;
    }

    private static Bitmap audioArt(Context c, Lib.Item it) {
        if (it.uri == null) return null;
        android.media.MediaMetadataRetriever r = new android.media.MediaMetadataRetriever();
        try {
            r.setDataSource(c, it.uri);
            byte[] art = r.getEmbeddedPicture();
            if (art != null && art.length > 0) return small(art);
        } catch (Throwable ignored) { }
        finally {
            try { r.release(); } catch (Throwable ignored) { }
        }
        return null;
    }

    /** يفكّ الصورة بحجم مناسب من غير ما يحمّل الأبعاد الكاملة في الرام. */
    private static Bitmap small(byte[] data) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            int s = 1;
            int m = Math.max(o.outWidth, o.outHeight);
            while (m / s > PX * 2) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        } catch (Throwable t) {
            return null;
        }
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
