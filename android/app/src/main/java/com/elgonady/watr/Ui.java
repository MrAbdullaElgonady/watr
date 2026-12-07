package com.elgonady.watr;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** الألوان والأشكال والأيقونات — نفس هوية نور، فاتح وداكن. */
final class Ui {

    static boolean dark = false;

    static int bg()     { return dark ? 0xFF12160F : 0xFFF3F6EC; }
    static int card()   { return dark ? 0xFF1D241A : 0xFFFFFFFF; }
    static int chip()   { return dark ? 0xFF232B1E : 0xFFE6EDD8; }
    static int green()  { return dark ? 0xFF22301B : 0xFF2F4A24; }
    static int green2() { return dark ? 0xFF3E5630 : 0xFF4F6F3A; }
    static int gold()   { return 0xFFE8D9A8; }
    static int text()   { return dark ? 0xFFEDF2E6 : 0xFF1E2A1B; }
    static int sub()    { return dark ? 0xFFA9B79E : 0xFF4F6F3A; }
    static int navBg()  { return dark ? 0xFF171C13 : 0xFFFFFFFF; }

    private Ui() { }

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static GradientDrawable round(Context c, int color, float r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, r));
        return g;
    }

    static GradientDrawable coverBg(Context c) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                dark ? new int[]{0xFF33452A, 0xFF1B2416} : new int[]{0xFF5C7F45, 0xFF2F4A24});
        g.setCornerRadius(dp(c, 18));
        return g;
    }

    static String letter(String title) {
        String t = title == null ? "" : title.trim();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (Character.isLetter(ch)) return String.valueOf(ch);
        }
        return "♪";
    }

    /** غلاف مربع: أخضر متدرج وفيه أول حرف من الاسم. */
    static View cover(Context c, String title, int sizeDp) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(coverBg(c));
        TextView t = new TextView(c);
        t.setText(letter(title));
        t.setTextColor(gold());
        t.setTextSize(sizeDp * 0.34f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        f.addView(t, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp));
        f.setLayoutParams(lp);
        return f;
    }

    static TextView label(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return t;
    }

    /** غلاف المقطع: صورة حقيقية لو موجودة، وإلا التدرّج بأول حرف — وشارة تشغيل لو فيديو. */
    static View coverFor(Context c, Lib.Item it, int sizeDp) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(new CoverArt(c,
                it == null ? null : it.title,
                it == null ? null : it.folder,
                it != null && it.video));
        f.setClipToOutline(true);
        final int rad = dp(c, (int) (sizeDp * 0.40f));
        f.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad);
            }
        });

        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.setVisibility(View.INVISIBLE);
        f.addView(img, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        Thumb.into(c, it, img);

        if (it != null && it.video) {
            TextView badge = label(c, "▶", Math.max(9f, sizeDp * 0.13f), Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(round(c, 0xCC1E2A1B, 40));
            int bs = Math.max(18, (int) (sizeDp * 0.30f));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    dp(c, bs), dp(c, bs), Gravity.BOTTOM | Gravity.START);
            bp.setMargins(dp(c, 5), 0, 0, dp(c, 5));
            f.addView(badge, bp);
        }
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return f;
    }

    static void shadow(Context c, View v, float dpv) {
        try { v.setElevation(dp(c, dpv)); } catch (Throwable ignored) { }
    }

    /** شاشة فاضية مفهومة: شكل + عنوان + سطر + زرار. */
    static View empty(Context c, String title, String sub, String btn, View.OnClickListener l) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(c, 24), dp(c, 36), dp(c, 24), dp(c, 36));

        FrameLayout art = new FrameLayout(c);
        art.setBackground(coverBg(c));
        TextView g = label(c, "♪", 30, gold(), true);
        g.setGravity(Gravity.CENTER);
        art.addView(g, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(c, 84), dp(c, 84));
        ap.bottomMargin = dp(c, 14);
        box.addView(art, ap);

        TextView t = label(c, title, 17, text(), true);
        t.setGravity(Gravity.CENTER);
        TextView sb = label(c, sub, 13, sub(), false);
        sb.setGravity(Gravity.CENTER);
        sb.setPadding(0, dp(c, 6), 0, dp(c, 14));
        box.addView(t);
        box.addView(sb);

        if (btn != null) {
            TextView b = label(c, btn, 14, Color.WHITE, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(round(c, green2(), 16));
            b.setPadding(dp(c, 22), dp(c, 12), dp(c, 22), dp(c, 12));
            b.setOnClickListener(l);
            box.addView(b);
        }
        return box;
    }

    /** أيقونات مرسومة بالكود (مفيش صور ولا خطوط). */
    static class Ico extends View {
        static final int HOME = 0, GRID = 1, LIST = 2, GEAR = 3, SEARCH = 4, DOTS = 5, BACK = 6, PLAY = 7, MENU = 8;
        private final int kind;
        private int color;

        Ico(Context c, int kind, int color) {
            super(c);
            this.kind = kind;
            this.color = color;
        }

        void tint(int c) { color = c; invalidate(); }

        @Override protected void onDraw(Canvas cv) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(color);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(getContext(), 1.9f));
            p.setStrokeCap(Paint.Cap.ROUND);
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(color);
            fill.setStyle(Paint.Style.FILL);

            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) * 0.30f;

            switch (kind) {
                case HOME: {
                    Path path = new Path();
                    path.moveTo(cx - r * 1.15f, cy);
                    path.lineTo(cx, cy - r * 1.05f);
                    path.lineTo(cx + r * 1.15f, cy);
                    cv.drawPath(path, p);
                    cv.drawRect(cx - r * 0.75f, cy, cx + r * 0.75f, cy + r * 1.05f, p);
                    break;
                }
                case GRID: {
                    for (int i = 0; i < 2; i++) {
                        for (int j = 0; j < 2; j++) {
                            float x = cx - r + i * r * 1.05f;
                            float y = cy - r + j * r * 1.05f;
                            cv.drawRect(x, y, x + r * 0.8f, y + r * 0.8f, p);
                        }
                    }
                    break;
                }
                case LIST: {
                    for (int i = -1; i <= 1; i++) {
                        float y = cy + i * r * 0.75f;
                        cv.drawCircle(cx - r * 1.15f, y, r * 0.13f, fill);
                        cv.drawLine(cx - r * 0.65f, y, cx + r * 1.15f, y, p);
                    }
                    break;
                }
                case GEAR: {
                    cv.drawCircle(cx, cy, r * 0.55f, p);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        cv.drawLine(cx + (float) Math.cos(a) * r * 0.78f, cy + (float) Math.sin(a) * r * 0.78f,
                                cx + (float) Math.cos(a) * r * 1.05f, cy + (float) Math.sin(a) * r * 1.05f, p);
                    }
                    break;
                }
                case SEARCH: {
                    cv.drawCircle(cx - r * 0.22f, cy - r * 0.22f, r * 0.72f, p);
                    cv.drawLine(cx + r * 0.28f, cy + r * 0.28f, cx + r * 1.05f, cy + r * 1.05f, p);
                    break;
                }
                case DOTS: {
                    for (int i = -1; i <= 1; i++) cv.drawCircle(cx, cy + i * r * 0.62f, r * 0.17f, fill);
                    break;
                }
                case BACK: {
                    cv.drawLine(cx + r * 0.85f, cy, cx - r * 0.65f, cy, p);
                    cv.drawLine(cx - r * 0.65f, cy, cx - r * 0.1f, cy - r * 0.5f, p);
                    cv.drawLine(cx - r * 0.65f, cy, cx - r * 0.1f, cy + r * 0.5f, p);
                    break;
                }
                case PLAY: {
                    Path tri = new Path();
                    tri.moveTo(cx - r * 0.5f, cy - r * 0.75f);
                    tri.lineTo(cx + r * 0.8f, cy);
                    tri.lineTo(cx - r * 0.5f, cy + r * 0.75f);
                    tri.close();
                    cv.drawPath(tri, fill);
                    break;
                }
                case MENU: {
                    for (int i = -1; i <= 1; i++) cv.drawLine(cx - r, cy + i * r * 0.7f, cx + r, cy + i * r * 0.7f, p);
                    break;
                }
                default:
                    break;
            }
        }
    }
}
