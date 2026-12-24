package com.elgonady.watr;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** نظام تصميم «وتر»: الألوان والأبعاد والخطوط والأشكال والأيقونات والمكوّنات المشتركة. */
/** ألوان وأبعاد وأحجام خطوط «وتر» — كل شاشة تأخذ من هنا فقط، ممنوع لون أو مقاس داخل الشاشات. */
final class Theme {

    static boolean dark = false;

    private Theme() { }

    /* ---------- الألوان ---------- */
    static int bg()        { return dark ? 0xFF101410 : 0xFFF3F6EC; }
    static int surface()   { return dark ? 0xFF1A2117 : 0xFFFFFFFF; }
    static int surfaceAlt(){ return dark ? 0xFF232B1E : 0xFFE6EDD8; }
    static int primary()   { return dark ? 0xFF2E4423 : 0xFF2F4A24; }
    static int primaryMid(){ return dark ? 0xFF4A6636 : 0xFF4F6F3A; }
    static int gold()      { return 0xFFE8D9A8; }
    static int onPrimary() { return 0xFFFFFFFF; }
    static int text()      { return dark ? 0xFFEDF2E6 : 0xFF1E2A1B; }
    static int textDim()   { return dark ? 0xFFA9B79E : 0xFF5C6B54; }
    static int line()      { return dark ? 0x1FFFFFFF : 0x14000000; }
    static int danger()    { return 0xFFB3261E; }
    /** لون التبويب النشط في الشريط السفلي — فاتح على الغامق. */
    static int navActive(){ return dark ? 0xFFC9E3A8 : 0xFF4F6F3A; }
    /** خلفية حبّة التبويب النشطة. */
    static int navPill()  { return dark ? 0x29E8D9A8 : 0xFFE6EDD8; }

    /* ---------- المسافات: شبكة 4 ---------- */
    static final int S1 = 4;
    static final int S2 = 8;
    static final int S3 = 12;
    static final int S4 = 16;
    static final int S5 = 24;
    static final int S6 = 32;

    /* ---------- أحجام الخط ---------- */
    static final float T12 = 12f;
    static final float T14 = 14f;
    static final float T16 = 16f;
    static final float T18 = 18f;
    static final float T22 = 22f;
    static final float T28 = 28f;

    /* ---------- المقاسات الثابتة ---------- */
    static final int PAD = 16;        // حشو الشاشة الجانبي
    static final int ROW_H = 72;      // ارتفاع صف المقطع
    static final int BTN_H = 48;      // ارتفاع أي زر
    static final int BTN_PAD_H = 24;  // حشو الزر الأفقي
    static final int ICON_BTN = 44;   // زر أيقونة مربع
    static final int ICON = 22;       // مقاس الأيقونة داخل الزر
    static final int RADIUS_CARD = 20;
    static final int RADIUS_BTN = 16;
    static final int COVER = 52;      // غلاف داخل الصف
    static final int COVER_BIG = 220; // غلاف المشغل

    /* ---------- الخطوط: Noto Kufi Arabic مضمّن في assets ---------- */
    static final int W_REGULAR = 0, W_MEDIUM = 1, W_SEMIBOLD = 2, W_BOLD = 3;

    private static Typeface[] cache = new Typeface[4];

    static Typeface font(Context c, int weight) {
        if (weight < 0 || weight > 3) weight = 0;
        if (cache[weight] == null) {
            String file = weight == W_BOLD ? "NotoKufiArabic-Bold.ttf"
                    : weight == W_SEMIBOLD ? "NotoKufiArabic-SemiBold.ttf"
                    : weight == W_MEDIUM ? "NotoKufiArabic-Medium.ttf"
                    : "NotoKufiArabic-Regular.ttf";
            Typeface tf = null;
            try { tf = Typeface.createFromAsset(c.getAssets(), "fonts/" + file); } catch (Throwable ignored) { }
            if (tf == null) {
                int wght = weight == W_BOLD ? 700 : weight == W_SEMIBOLD ? 600 : weight == W_MEDIUM ? 500 : 400;
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
                        tf = new Typeface.Builder(c.getAssets(), "fonts/NotoKufiArabic.ttf")
                                .setFontVariationSettings("'wght' " + wght)
                                .build();
                    } else {
                        tf = Typeface.createFromAsset(c.getAssets(), "fonts/NotoKufiArabic.ttf");
                    }
                } catch (Throwable ignored) { }
            }
            cache[weight] = tf == null ? Typeface.DEFAULT : tf;
        }
        return cache[weight];
    }

    static Typeface regular(Context c)  { return font(c, W_REGULAR); }
    static Typeface medium(Context c)   { return font(c, W_MEDIUM); }
    static Typeface semibold(Context c) { return font(c, W_SEMIBOLD); }
    static Typeface bold(Context c)     { return font(c, W_BOLD); }

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics());
    }

    static int alpha(int color, float a) {
        return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }
}

/** أشكال «وتر»: زوايا، إطارات، تدرجات، وتأثير الضغط. */
final class Shapes {

    private Shapes() { }

    static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(Theme.dp(c, radiusDp));
        return g;
    }

    static GradientDrawable outlined(Context c, int fill, float radiusDp, int stroke, float strokeDp) {
        GradientDrawable g = round(c, fill, radiusDp);
        g.setStroke(Theme.dp(c, strokeDp), stroke);
        return g;
    }

    /** نفس الشكل لكن مع تأثير ضغط بلون خفيف. */
    static RippleDrawable ripple(Context c, int color, float radiusDp) {
        GradientDrawable base = round(c, color, radiusDp);
        int press = Theme.alpha(Theme.dark ? 0xFFFFFFFF : 0xFF000000, 0.08f);
        return new RippleDrawable(ColorStateList.valueOf(press), base, round(c, 0xFFFFFFFF, radiusDp));
    }

    static RippleDrawable rippleOutlined(Context c, int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable base = outlined(c, fill, radiusDp, strokeColor, strokeDp);
        int press = Theme.alpha(Theme.dark ? 0xFFFFFFFF : 0xFF000000, 0.08f);
        return new RippleDrawable(ColorStateList.valueOf(press), base, round(c, 0xFFFFFFFF, radiusDp));
    }

    /** هيدر الشاشة: أخضر متدرج. */
    static GradientDrawable header(Context c, float radiusBottomDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{ Theme.primaryMid(), Theme.primary() });
        float r = Theme.dp(c, radiusBottomDp);
        g.setCornerRadii(new float[]{ 0, 0, 0, 0, r, r, r, r });
        return g;
    }

    /** غلاف بديل: تدرج أخضر وفيه أول حرف. */
    static GradientDrawable coverGradient(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                Theme.dark ? new int[]{ 0xFF3A4F2C, 0xFF1B2416 } : new int[]{ 0xFF5C7F45, 0xFF2F4A24 });
        g.setCornerRadius(Theme.dp(c, radiusDp));
        return g;
    }

    static GradientDrawable hairline(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Theme.line());
        g.setSize(1, 1);
        return g;
    }
}

/** أيقونات «وتر» — كلها مرسومة بالكود بسماكة 2dp وزوايا مدورة، مفيش أيقونة من النظام. */
final class Icons {

    static final int PLAY = 1, PAUSE = 2, NEXT = 3, PREV = 4, SEARCH = 5, HEART = 6, HEART_ON = 7,
            FOLDER = 8, SETTINGS = 9, LIST = 10, DOTS = 11, BACK = 12, PLUS = 13, SHUFFLE = 14,
            REPEAT = 15, TIMER = 16, CLOSE = 17, DOWNLOAD = 18, VIDEO = 19, MUSIC = 20,
            HOME = 21, LIBRARY = 22, CHECK = 23, SORT = 24, QUEUE = 25,
            HOME_ON = 26, LIBRARY_ON = 27, LIST_ON = 28, SETTINGS_ON = 29;

    private Icons() { }

    static ImageView view(Context c, int id, int sizeDp, int color) {
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new Glyph(c, id, color));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int px = Theme.dp(c, sizeDp);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return iv;
    }

    /** زر أيقونة مربع 44dp بزوايا كاملة. */
    static ImageView button(Context c, int id, int color) {
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(new Glyph(c, id, color));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(Theme.dp(c, (Theme.ICON_BTN - Theme.ICON) / 2), Theme.dp(c, (Theme.ICON_BTN - Theme.ICON) / 2),
                Theme.dp(c, (Theme.ICON_BTN - Theme.ICON) / 2), Theme.dp(c, (Theme.ICON_BTN - Theme.ICON) / 2));
        int px = Theme.dp(c, Theme.ICON_BTN);
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setBackground(Shapes.ripple(c, Color.TRANSPARENT, Theme.ICON_BTN / 2f));
        iv.setClickable(true);
        iv.setFocusable(true);
        return iv;
    }

    /** زر أيقونة بحشوة خفيفة (خلفية ناعمة). */
    static ImageView buttonSoft(Context c, int id, int color) {
        ImageView iv = button(c, id, color);
        iv.setBackground(Shapes.ripple(c, Theme.surfaceAlt(), Theme.ICON_BTN / 2f));
        return iv;
    }

    /* ================= الرسم ================= */

    static final class Glyph extends Drawable {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int id;

        Glyph(Context c, int id, int color) {
            this.id = id;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(2f);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            stroke.setColor(color);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(color);
        }

        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            float s = Math.min(b.width(), b.height()) / 24f;
            int save = cv.save();
            cv.translate(b.exactCenterX() - 12f * s, b.exactCenterY() - 12f * s);
            cv.scale(s, s);
            Path p = new Path();
            switch (id) {
                case PLAY: p.moveTo(8, 5); p.lineTo(19, 12); p.lineTo(8, 19); p.close(); cv.drawPath(p, fill); break;
                case PAUSE:
                    cv.drawRoundRect(new RectF(8, 5, 11, 19), 1.4f, 1.4f, fill);
                    cv.drawRoundRect(new RectF(14, 5, 17, 19), 1.4f, 1.4f, fill); break;
                case NEXT:
                    p.moveTo(7, 5); p.lineTo(16, 12); p.lineTo(7, 19); p.close(); cv.drawPath(p, fill);
                    cv.drawRoundRect(new RectF(16.6f, 5, 19, 19), 1.2f, 1.2f, fill); break;
                case PREV:
                    p.moveTo(17, 5); p.lineTo(8, 12); p.lineTo(17, 19); p.close(); cv.drawPath(p, fill);
                    cv.drawRoundRect(new RectF(5, 5, 7.4f, 19), 1.2f, 1.2f, fill); break;
                case SEARCH:
                    cv.drawCircle(11, 11, 6.4f, stroke);
                    cv.drawLine(15.8f, 15.8f, 20, 20, stroke); break;
                case HEART: heart(cv, p, false); break;
                case HEART_ON: heart(cv, p, true); break;
                case FOLDER:
                    p.moveTo(3.5f, 8); p.lineTo(3.5f, 6.5f);
                    p.quadTo(3.5f, 5, 5, 5); p.lineTo(9.5f, 5); p.lineTo(11.5f, 7.5f);
                    p.lineTo(19, 7.5f); p.quadTo(20.5f, 7.5f, 20.5f, 9);
                    p.lineTo(20.5f, 17.5f); p.quadTo(20.5f, 19, 19, 19);
                    p.lineTo(5, 19); p.quadTo(3.5f, 19, 3.5f, 17.5f); p.close();
                    cv.drawPath(p, stroke); break;
                case SETTINGS:
                    cv.drawCircle(12, 12, 3.4f, stroke);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4.0;
                        float x1 = (float) (12 + Math.cos(a) * 6.2), y1 = (float) (12 + Math.sin(a) * 6.2);
                        float x2 = (float) (12 + Math.cos(a) * 8.6), y2 = (float) (12 + Math.sin(a) * 8.6);
                        cv.drawLine(x1, y1, x2, y2, stroke);
                    }
                    break;
                case LIST:
                    cv.drawCircle(5, 7, 1.3f, fill);
                    cv.drawCircle(5, 12, 1.3f, fill);
                    cv.drawCircle(5, 17, 1.3f, fill);
                    cv.drawLine(9.5f, 7, 20, 7, stroke);
                    cv.drawLine(9.5f, 12, 20, 12, stroke);
                    cv.drawLine(9.5f, 17, 20, 17, stroke); break;
                case QUEUE:
                    cv.drawLine(4, 7, 20, 7, stroke);
                    cv.drawLine(4, 12, 20, 12, stroke);
                    cv.drawLine(4, 17, 14, 17, stroke);
                    cv.drawCircle(18.5f, 17, 2.2f, fill); break;
                case DOTS:
                    cv.drawCircle(5.5f, 12, 1.7f, fill);
                    cv.drawCircle(12, 12, 1.7f, fill);
                    cv.drawCircle(18.5f, 12, 1.7f, fill); break;
                case BACK:
                    cv.drawLine(14.5f, 5, 7.5f, 12, stroke);
                    cv.drawLine(7.5f, 12, 14.5f, 19, stroke); break;
                case PLUS:
                    cv.drawLine(12, 5, 12, 19, stroke);
                    cv.drawLine(5, 12, 19, 12, stroke); break;
                case CLOSE:
                    cv.drawLine(6, 6, 18, 18, stroke);
                    cv.drawLine(18, 6, 6, 18, stroke); break;
                case CHECK:
                    cv.drawLine(5, 12.5f, 10, 17.5f, stroke);
                    cv.drawLine(10, 17.5f, 19, 7, stroke); break;
                case SHUFFLE:
                    cv.drawLine(4, 7, 8, 7, stroke);
                    p.moveTo(4, 17); p.lineTo(8, 17); p.quadTo(13, 17, 17, 7);
                    cv.drawPath(p, stroke);
                    cv.drawLine(4, 7, 8, 7, stroke);
                    p.reset(); p.moveTo(13, 7); p.lineTo(17, 7); cv.drawPath(p, stroke);
                    arrow(cv, 17, 7, 0); arrow(cv, 17, 17, 0);
                    cv.drawLine(13, 17, 15, 17, stroke);
                    p.reset(); p.moveTo(8, 7); p.quadTo(13, 7, 17, 17); cv.drawPath(p, stroke); break;
                case REPEAT:
                    p.addRoundRect(new RectF(4, 6, 20, 18), 4, 4, Path.Direction.CW);
                    cv.drawPath(p, stroke);
                    cv.drawLine(8.5f, 2.6f, 11.5f, 5.6f, stroke);
                    cv.drawLine(8.5f, 8.6f, 11.5f, 5.6f, stroke); break;
                case TIMER:
                    cv.drawCircle(12, 13.5f, 7.2f, stroke);
                    cv.drawLine(12, 13.5f, 12, 9.5f, stroke);
                    cv.drawLine(12, 13.5f, 15, 13.5f, stroke);
                    cv.drawLine(9.5f, 3.2f, 14.5f, 3.2f, stroke); break;
                case DOWNLOAD:
                    cv.drawLine(12, 4, 12, 15, stroke);
                    cv.drawLine(7.5f, 11, 12, 15.5f, stroke);
                    cv.drawLine(16.5f, 11, 12, 15.5f, stroke);
                    p.reset(); p.moveTo(5, 19.5f); p.lineTo(19, 19.5f); cv.drawPath(p, stroke); break;
                case VIDEO:
                    p.addRoundRect(new RectF(3, 6, 16, 18), 3, 3, Path.Direction.CW);
                    cv.drawPath(p, stroke);
                    p.reset(); p.moveTo(17.5f, 11); p.lineTo(21, 8.5f); p.lineTo(21, 15.5f); p.lineTo(17.5f, 13); p.close();
                    cv.drawPath(p, fill); break;
                case MUSIC:
                    cv.drawCircle(7.5f, 17.5f, 3.1f, fill);
                    cv.drawCircle(17, 15.5f, 3.1f, fill);
                    cv.drawLine(10.6f, 17.5f, 10.6f, 6.5f, stroke);
                    cv.drawLine(20.1f, 15.5f, 20.1f, 4.5f, stroke);
                    cv.drawLine(10.6f, 6.5f, 20.1f, 4.5f, stroke); break;
                case HOME:
                    p.moveTo(4, 11); p.lineTo(12, 4); p.lineTo(20, 11);
                    cv.drawPath(p, stroke);
                    p.reset(); p.moveTo(6, 10); p.lineTo(6, 19.5f); p.lineTo(18, 19.5f); p.lineTo(18, 10);
                    cv.drawPath(p, stroke); break;
                case LIBRARY:
                    cv.drawRoundRect(new RectF(4, 5, 7, 19), 1.4f, 1.4f, stroke);
                    cv.drawRoundRect(new RectF(9, 5, 12, 19), 1.4f, 1.4f, stroke);
                    p.reset(); p.moveTo(14.4f, 6.2f); p.lineTo(17.2f, 5.4f); p.lineTo(20.6f, 18.2f);
                    p.lineTo(17.8f, 19); p.close(); cv.drawPath(p, stroke); break;
                case LIBRARY_ON:
                    cv.drawRoundRect(new RectF(4, 5, 7, 19), 1.4f, 1.4f, fill);
                    cv.drawRoundRect(new RectF(9, 5, 12, 19), 1.4f, 1.4f, fill);
                    p.reset(); p.moveTo(14.4f, 6.2f); p.lineTo(17.2f, 5.4f); p.lineTo(20.6f, 18.2f);
                    p.lineTo(17.8f, 19); p.close(); cv.drawPath(p, fill); break;
                case HOME_ON:
                    p.reset(); p.moveTo(3.4f, 11.4f); p.lineTo(12, 4); p.lineTo(20.6f, 11.4f);
                    p.lineTo(18.4f, 11.4f); p.lineTo(18.4f, 20); p.lineTo(5.6f, 20);
                    p.lineTo(5.6f, 11.4f); p.close(); cv.drawPath(p, fill); break;
                case LIST_ON:
                    cv.drawCircle(5, 7, 1.6f, fill);
                    cv.drawCircle(5, 12, 1.6f, fill);
                    cv.drawCircle(5, 17, 1.6f, fill);
                    stroke.setStrokeWidth(2.6f);
                    cv.drawLine(9.5f, 7, 20, 7, stroke);
                    cv.drawLine(9.5f, 12, 20, 12, stroke);
                    cv.drawLine(9.5f, 17, 20, 17, stroke);
                    stroke.setStrokeWidth(2f); break;
                case SETTINGS_ON:
                    cv.drawCircle(12, 12, 4.2f, fill);
                    stroke.setStrokeWidth(2.6f);
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * i / 4.0;
                        float x1 = (float) (12 + Math.cos(a) * 6.6), y1 = (float) (12 + Math.sin(a) * 6.6);
                        float x2 = (float) (12 + Math.cos(a) * 8.6), y2 = (float) (12 + Math.sin(a) * 8.6);
                        cv.drawLine(x1, y1, x2, y2, stroke);
                    }
                    stroke.setStrokeWidth(2f); break;
                case SORT:
                    cv.drawLine(4, 7, 20, 7, stroke);
                    cv.drawLine(4, 12, 15, 12, stroke);
                    cv.drawLine(4, 17, 10, 17, stroke); break;
                default: break;
            }
            cv.restoreToCount(save);
        }

        private void arrow(Canvas cv, float x, float y, int dir) {
            cv.drawLine(x, y, x - 3, y - 2.4f, stroke);
            cv.drawLine(x, y, x - 3, y + 2.4f, stroke);
        }

        private void heart(Canvas cv, Path p, boolean solid) {
            p.reset();
            p.moveTo(12, 20);
            p.cubicTo(3.5f, 14.2f, 4.6f, 6.2f, 12, 9.4f);
            p.cubicTo(19.4f, 6.2f, 20.5f, 14.2f, 12, 20);
            p.close();
            cv.drawPath(p, solid ? fill : stroke);
        }

        @Override public void setAlpha(int a) { stroke.setAlpha(a); fill.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { stroke.setColorFilter(cf); fill.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}

/** غلاف بديل مميز: زوايا squircle، تدرج حسب نوع المحتوى، نقشة إسلامية 8%، وحرف ذهبي. */
final class CoverArt extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape = new Path();
    private final Path clip = new Path();
    private final int c1;
    private final int c2;
    private final String letter;
    private final Typeface typeface;

    CoverArt(Context c, String title, String folder, boolean video) {
        String key = ((title == null ? "" : title) + " " + (folder == null ? "" : folder)).toLowerCase();
        if (has(key, "قرآن", "سورة", "جزء", "مصحف", "quran", "surah")) {
            c1 = 0xFF2E6350; c2 = 0xFF14302A;
        } else if (has(key, "نشيد", "أناشيد", "اناشيد", "song", "nasheed")) {
            c1 = 0xFF6E7C3C; c2 = 0xFF373F1D;
        } else if (has(key, "درس", "دروس", "محاضرة", "تفسير", "lesson", "lecture")) {
            c1 = 0xFF3A5F73; c2 = 0xFF1B2E38;
        } else if (has(key, "تسجيل", "مذكرة", "voice", "record", "rec")) {
            c1 = 0xFF7A5E3C; c2 = 0xFF352818;
        } else if (video) {
            c1 = 0xFF44607A; c2 = 0xFF1E2C3A;
        } else {
            c1 = 0xFF5C7F45; c2 = 0xFF2F4A24;
        }
        this.letter = firstLetter(title);
        this.typeface = Theme.bold(c);
    }

    private static boolean has(String key, String... words) {
        for (String w : words) if (key.contains(w)) return true;
        return false;
    }

    private static String firstLetter(String t) {
        String s = t == null ? "" : t.trim();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (Character.isLetter(ch)) return String.valueOf(ch);
        }
        return "♪";
    }

    @Override public void draw(Canvas cv) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;

        float r = Math.min(w, h) * 0.40f;
        shape.reset();
        shape.addRoundRect(new RectF(b.left, b.top, b.right, b.bottom), r, r, Path.Direction.CW);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, c1, c2, Shader.TileMode.CLAMP));
        cv.drawPath(shape, paint);
        paint.setShader(null);

        int save = cv.save();
        clip.reset();
        clip.addPath(shape);
        cv.clipPath(clip);

        /* نقشة إسلامية خفيفة 8% */
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0x12FFFFFF);
        paint.setStrokeWidth(Math.max(1f, w * 0.006f));
        float step = w / 5f;
        for (int i = -1; i <= 7; i++) {
            for (int j = -1; j <= 7; j++) {
                cv.drawCircle(b.left + i * step, b.top + j * step, step * 0.40f, paint);
            }
        }

        /* الحرف */
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFE8D9A8);
        paint.setTypeface(typeface);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(h * 0.40f);
        Paint.FontMetrics fm = paint.getFontMetrics();
        float baseline = b.top + h / 2f - (fm.ascent + fm.descent) / 2f;
        cv.drawText(letter, b.left + w / 2f, baseline, paint);
        cv.restoreToCount(save);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}

/** مكوّنات «وتر» المشتركة — أي شاشة تستخدم من هنا، وممنوع أي صف أو زر مبني يدويًا. */
final class Components {

    private Components() { }

    /* ---------- نصوص ---------- */

    static TextView text(Context c, String s, float size, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s == null ? "" : s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Theme.font(c, weight));
        t.setIncludeFontPadding(false);
        t.setLineSpacing(Theme.dp(c, 2), 1f);
        return t;
    }

    static TextView title(Context c, String s) {
        TextView t = text(c, s, Theme.T16, Theme.text(), Theme.W_SEMIBOLD);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    static TextView sub(Context c, String s) {
        TextView t = text(c, s, Theme.T12, Theme.textDim(), Theme.W_REGULAR);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    static TextView sectionTitle(Context c, String s) {
        TextView t = text(c, s, Theme.T16, Theme.text(), Theme.W_BOLD);
        t.setPadding(Theme.dp(c, Theme.PAD), Theme.dp(c, Theme.S5), Theme.dp(c, Theme.PAD), Theme.dp(c, Theme.S3));
        return t;
    }

    static View hairline(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Theme.line());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Theme.dp(c, 0.7f)));
        lp.leftMargin = Theme.dp(c, Theme.PAD);
        lp.rightMargin = Theme.dp(c, Theme.PAD);
        v.setLayoutParams(lp);
        return v;
    }

    /* ---------- أسطح ---------- */

    /** كارت بزوايا 20dp وظل خفيف. */
    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(Shapes.round(c, Theme.surface(), Theme.RADIUS_CARD));
        l.setElevation(Theme.dp(c, 2));
        int p = Theme.dp(c, Theme.S4);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** غلاف بزوايا مدورة — أي صورة تتحط جواه بتتقص على الزوايا. */
    static FrameLayout coverFrame(Context c, View art, int sizeDp, float radiusDp) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(Shapes.coverGradient(c, radiusDp));
        f.setClipToOutline(true);
        final float r = Theme.dp(c, radiusDp);
        f.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        });
        if (art != null) {
            f.addView(art, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        int px = Theme.dp(c, sizeDp);
        f.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        return f;
    }

    static TextView letterCover(Context c, String title, int sizeDp) {
        TextView t = text(c, Ui.letter(title), sizeDp * 0.34f, Theme.gold(), Theme.W_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return t;
    }

    /* ---------- أزرار ---------- */

    static TextView primaryButton(Context c, String s) {
        TextView t = text(c, s, Theme.T16, Theme.onPrimary(), Theme.W_MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Shapes.ripple(c, Theme.primary(), Theme.RADIUS_BTN));
        int ph = Theme.dp(c, Theme.BTN_PAD_H);
        t.setPadding(ph, 0, ph, 0);
        t.setMinHeight(Theme.dp(c, Theme.BTN_H));
        t.setHeight(Theme.dp(c, Theme.BTN_H));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    static TextView secondaryButton(Context c, String s) {
        TextView t = text(c, s, Theme.T16, Theme.primary(), Theme.W_MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Shapes.rippleOutlined(c, 0x00000000, Theme.RADIUS_BTN, Theme.primary(), 1.5f));
        int ph = Theme.dp(c, Theme.BTN_PAD_H);
        t.setPadding(ph, 0, ph, 0);
        t.setMinHeight(Theme.dp(c, Theme.BTN_H));
        t.setHeight(Theme.dp(c, Theme.BTN_H));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    static TextView chip(Context c, String s, boolean selected) {
        TextView t = text(c, s, Theme.T14, selected ? Theme.onPrimary() : Theme.text(), Theme.W_MEDIUM);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Shapes.ripple(c, selected ? Theme.primary() : Theme.surfaceAlt(), 100));
        int ph = Theme.dp(c, Theme.S4);
        t.setPadding(ph, Theme.dp(c, Theme.S2), ph, Theme.dp(c, Theme.S2));
        t.setMinHeight(Theme.dp(c, 34));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /* ---------- صف المقطع الموحّد ---------- */

    /** صف واحد لكل الشاشات: غلاف + اسم + نوع/مجلد + مدة + نقاط. ارتفاعه 72dp ثابت. */
    static View row(Context c, String name, String subline, String duration, View cover,
                    boolean playing, View.OnClickListener onClick, View.OnClickListener onMore) {
        FrameLayout shell = new FrameLayout(c);
        shell.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Theme.dp(c, Theme.ROW_H)));

        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(0, 0, 0, 0);
        l.setBackground(Shapes.ripple(c, 0x00000000, 12));
        l.setClickable(true);
        l.setFocusable(true);
        if (onClick != null) l.setOnClickListener(onClick);

        View art = cover != null ? cover : letterCover(c, name, Theme.COVER);
        l.addView(coverFrame(c, art, Theme.COVER, 14), new LinearLayout.LayoutParams(Theme.dp(c, Theme.COVER), Theme.dp(c, Theme.COVER)));

        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        midLp.leftMargin = Theme.dp(c, Theme.S3);
        midLp.rightMargin = Theme.dp(c, Theme.S3);
        mid.setLayoutParams(midLp);
        TextView nameView = title(c, name);
        if (playing) nameView.setTextColor(Theme.primaryMid());
        mid.addView(nameView);
        TextView subView = sub(c, subline);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Theme.dp(c, 2);
        mid.addView(subView, subLp);
        l.addView(mid);

        if (duration != null && duration.length() > 0) {
            TextView d = text(c, duration, Theme.T12, Theme.textDim(), Theme.W_MEDIUM);
            d.setPadding(Theme.dp(c, Theme.S1), 0, Theme.dp(c, Theme.S1), 0);
            l.addView(d);
        }

        if (onMore != null) {
            ImageView more = Icons.button(c, Icons.DOTS, Theme.textDim());
            more.setOnClickListener(onMore);
            l.addView(more);
        } else {
            l.setPadding(0, 0, 0, 0);
        }

        shell.addView(l, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (playing) {
            View bar = new View(c);
            bar.setBackground(Shapes.round(c, Theme.gold(), 2));
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Theme.dp(c, 3), Theme.dp(c, 28));
            blp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            shell.addView(bar, blp);
        }
        return shell;
    }

    /* ---------- هيدر الشاشة ---------- */

    /** هيدر أخضر متدرج: سطر رجوع لوحده، وتحته الاسم، وتحته سطر الوصف. */
    static LinearLayout header(Context c, String titleText, String subText, View.OnClickListener onBack) {
        LinearLayout h = new LinearLayout(c);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(Shapes.header(c, 24));
        int p = Theme.dp(c, Theme.PAD);
        h.setPadding(p, Theme.dp(c, Theme.S2), p, Theme.dp(c, Theme.S5));

        if (onBack != null) {
            LinearLayout bar = new LinearLayout(c);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            ImageView back = Icons.button(c, Icons.BACK, 0xFFFFFFFF);
            back.setBackground(Shapes.ripple(c, 0x22FFFFFF, Theme.ICON_BTN / 2f));
            back.setOnClickListener(onBack);
            bar.addView(back);
            h.addView(bar);
        }

        TextView t = text(c, titleText, Theme.T28, 0xFFFFFFFF, Theme.W_BOLD);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Theme.dp(c, Theme.S2);
        h.addView(t, tlp);

        if (subText != null && subText.length() > 0) {
            TextView s = text(c, subText, Theme.T14, 0xCCFFFFFF, Theme.W_REGULAR);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = Theme.dp(c, Theme.S1);
            h.addView(s, slp);
        }
        return h;
    }

    /* ---------- الحالة الفارغة ---------- */

    static LinearLayout empty(Context c, int iconId, String titleText, String message, String actionText, View.OnClickListener action) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Theme.dp(c, Theme.S6);
        l.setPadding(p, p, p, p);

        FrameLayout circle = new FrameLayout(c);
        circle.setBackground(Shapes.round(c, Theme.surfaceAlt(), 100));
        ImageView ic = Icons.view(c, iconId, 28, Theme.primaryMid());
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Theme.dp(c, 28), Theme.dp(c, 28));
        ilp.gravity = Gravity.CENTER;
        circle.addView(ic, ilp);
        int sz = Theme.dp(c, 72);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(sz, sz);
        l.addView(circle, clp);

        TextView t = text(c, titleText, Theme.T18, Theme.text(), Theme.W_SEMIBOLD);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Theme.dp(c, Theme.S4);
        l.addView(t, tlp);

        if (message != null && message.length() > 0) {
            TextView m = text(c, message, Theme.T14, Theme.textDim(), Theme.W_REGULAR);
            m.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = Theme.dp(c, Theme.S2);
            l.addView(m, mlp);
        }

        if (actionText != null && action != null) {
            TextView b = primaryButton(c, actionText);
            b.setOnClickListener(action);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Theme.dp(c, Theme.BTN_H));
            blp.topMargin = Theme.dp(c, Theme.S5);
            l.addView(b, blp);
        }
        return l;
    }

    /* ---------- صف قابل لإعادة الاستخدام (recycling حقيقي) ---------- */

    interface RowListener { void on(Lib.Item it); }

    static final class RowHolder {
        FrameLayout root;
        LinearLayout line;
        FrameLayout cover;
        TextView name;
        TextView sub;
        TextView dur;
        ImageView more;
        View bar;
    }

    static RowHolder newRow(Context c) {
        RowHolder h = new RowHolder();
        FrameLayout shell = new FrameLayout(c);
        shell.setLayoutParams(new android.widget.AbsListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Theme.dp(c, Theme.ROW_H)));

        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBackground(Shapes.ripple(c, 0x00000000, 12));
        l.setClickable(true);
        l.setFocusable(true);

        FrameLayout cov = new FrameLayout(c);
        cov.setClipToOutline(true);
        cov.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * 0.40f);
            }
        });
        int cs = Theme.dp(c, Theme.COVER);
        l.addView(cov, new LinearLayout.LayoutParams(cs, cs));

        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        midLp.leftMargin = Theme.dp(c, Theme.S3);
        midLp.rightMargin = Theme.dp(c, Theme.S3);
        mid.setLayoutParams(midLp);
        TextView name = text(c, "", Theme.T16, Theme.text(), Theme.W_SEMIBOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView sub = text(c, "", Theme.T12, Theme.textDim(), Theme.W_REGULAR);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Theme.dp(c, 2);
        mid.addView(name);
        mid.addView(sub, subLp);
        l.addView(mid);

        TextView dur = text(c, "", Theme.T12, Theme.textDim(), Theme.W_MEDIUM);
        dur.setPadding(Theme.dp(c, Theme.S1), 0, Theme.dp(c, Theme.S1), 0);
        l.addView(dur);

        ImageView more = Icons.button(c, Icons.DOTS, Theme.textDim());
        l.addView(more);

        shell.addView(l, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View bar = new View(c);
        bar.setBackground(Shapes.round(c, Theme.gold(), 2));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(Theme.dp(c, 3), Theme.dp(c, 28));
        blp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
        shell.addView(bar, blp);

        h.root = shell;
        h.line = l;
        h.cover = cov;
        h.name = name;
        h.sub = sub;
        h.dur = dur;
        h.more = more;
        h.bar = bar;
        return h;
    }

    static void bindRow(final Context c, RowHolder h, String name, String subline, String duration,
                        Lib.Item it, boolean playing, final RowListener onClick, final RowListener onMore) {
        h.name.setText(name == null ? "" : name);
        h.name.setTextColor(playing ? Theme.primaryMid() : Theme.text());
        h.sub.setText(subline == null ? "" : subline);
        boolean hasDur = duration != null && duration.length() > 0 && !"—".equals(duration);
        h.dur.setText(hasDur ? duration : "");
        h.dur.setVisibility(hasDur ? View.VISIBLE : View.GONE);
        h.bar.setVisibility(playing ? View.VISIBLE : View.GONE);

        h.cover.setBackground(new CoverArt(c,
                it == null ? name : it.title,
                it == null ? subline : it.folder,
                it != null && it.video));
        h.cover.removeAllViews();
        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setVisibility(View.INVISIBLE);
        h.cover.addView(img, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Thumb.into(c, it, img);

        h.line.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (onClick != null) onClick.on(it); }
        });
        h.more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (onMore != null) onMore.on(it); }
        });
    }
}

