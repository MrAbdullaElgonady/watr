package com.elgonady.watr;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

/**
 * حاوية الفيديو: بتخلي الصورة تبان بنسبتها الأصلية (FIT) أو تملأ الشاشة (ZOOM)
 * بدل ما تتمدّد. المقاس بيجي من videoSize بتاع المشغل مش من مقاس الشاشة.
 */
class VideoFrame extends FrameLayout {

    static final int FIT = 0;    // نسبة أصلية — الصورة كلها بتبان
    static final int ZOOM = 1;   // ملء الشاشة — بتتقص الحواف الزايدة

    private int vw = 0;
    private int vh = 0;
    private int mode = FIT;

    VideoFrame(Context c) {
        super(c);
        setBackgroundColor(0xFF000000);
    }

    void setAspect(int w, int h) {
        if (w <= 0 || h <= 0) return;
        if (w == vw && h == vh) return;
        vw = w;
        vh = h;
        requestLayout();
    }

    int mode() { return mode; }

    void toggleMode() {
        mode = mode == FIT ? ZOOM : FIT;
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        super.onMeasure(widthSpec, heightSpec);
        if (vw <= 0 || vh <= 0 || w <= 0 || h <= 0) return;

        float videoRatio = (float) vw / (float) vh;
        float boxRatio = (float) w / (float) h;
        int cw, ch;
        boolean wider = videoRatio > boxRatio;
        if (mode == FIT) {
            if (wider) { cw = w; ch = Math.round(w / videoRatio); }
            else { ch = h; cw = Math.round(h * videoRatio); }
        } else {
            if (wider) { ch = h; cw = Math.round(h * videoRatio); }
            else { cw = w; ch = Math.round(w / videoRatio); }
        }
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child instanceof android.view.SurfaceView) {
                LayoutParams lp = (LayoutParams) child.getLayoutParams();
                lp.width = cw;
                lp.height = ch;
                lp.gravity = Gravity.CENTER;
                child.setLayoutParams(lp);
                child.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            }
        }
    }
}
