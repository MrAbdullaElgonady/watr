package com.elgonady.watr;

import android.Manifest;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.text.InputType;
import android.widget.Toast;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.BaseAdapter;
import android.widget.ScrollView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.text.TextUtils;
import android.graphics.Outline;
import android.view.ViewOutlineProvider;
import android.content.res.ColorStateList;
import android.widget.SeekBar;
import androidx.media3.common.Player;
import android.widget.ListView;
import android.widget.TextView;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** وتر الأصلي — الرئيسية: بحث + مكتبة + كارت التحديث. */
public class MainActivity extends Activity {

    static final int GREEN = 0xFF2F4A24;
    static final int GREEN2 = 0xFF4F6F3A;
    static final int CREAM = 0xFFF3F6EC;
    static final int CARD = 0xFFE6EDD8;
    static final int GOLD = 0xFFE8D9A8;

    private final List<Lib.Item> all = new ArrayList<>();
    private final List<Lib.Item> shown = new ArrayList<>();
    private Adapter adapter;
    private ListView list;
    private TextView empty;
    private TextView sub;
    private EditText search;
    private LinearLayout banner;
    private android.widget.FrameLayout wrap;
    private View videoBox;
    private android.view.SurfaceView surface;
    private android.widget.SeekBar vbar;
    private android.widget.TextView vpos, vdurLabel;
    private Playback.Listener vListener;
    private Button vtoggle;
    private boolean dragging;
    private boolean rotLocked = false;
    private Button vspd;
    private long vdur;
    private View homeRoot;
    private final List<Lib.Item> lastQueue = new ArrayList<>();
    private LinearLayout resumeCard;
    private TextView resumeTitle;
    private TextView resumeMeta;
    private final android.os.Handler uiH = new android.os.Handler(android.os.Looper.getMainLooper());
    private int screen = 0; // 0 = الرئيسية، 1 = قوائم التشغيل، 2 = قائمة واحدة
    private LinearLayout root, body, navBar, header;
    private TextView hdTitle, hdSub;
    private final java.util.List<Object[]> navItems = new ArrayList<>();

    /* شريط المشغل الصغير فوق الشريط السفلي */
    private LinearLayout miniBar;
    private FrameLayout miniCover;
    private TextView miniTitle;
    private TextView miniSub;
    private ImageView miniPlay;
    private View miniFill;
    private Lib.Item miniItem;

    /* شاشة المشغل الكامل */
    private boolean playerOpen = false;
    private boolean plDragging = false;
    private SeekBar plSeek;
    private TextView plElapsed, plTotal, plTitle, plSub;
    private ImageView plPlay, plFav;
    private FrameLayout plCover;

    private final Runnable MINI_TICK = new Runnable() {
        @Override public void run() {
            try {
                if (miniBar != null && miniBar.getVisibility() == View.VISIBLE) refreshMini();
            } catch (Throwable ignored) { }
            if (playerOpen) refreshPlayer();
            uiH.postDelayed(this, 700);
        }
    };
    private int tab = 0;
    private int mediaFilter = 0;      // 0 الكل، 1 صوت، 2 فيديو
    private int sortMode = 1;         // 0 الاسم، 1 التاريخ، 2 الحجم، 3 المدة
    private String folderFilter = null;
    private boolean favOnly = false;
    private ListView libList;
    private EditText libSearch;
    private LinearLayout libEmptyWrap;
    private ListView plList;
    private LinearLayout setBox;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { Crash.install(this); } catch (Throwable ignored) { }
        try {
            buildUi();
        } catch (Throwable t) {
            Crash.save(this, t, Thread.currentThread());
            showFatal(t);
            return;
        }
        try {
            String last = Crash.read(this);
            if (last != null && !last.trim().isEmpty()) { showCrash(last); return; }
        } catch (Throwable ignored) { }
        try { askPermissions(); } catch (Throwable ignored) { }
        try { Legacy.importOnce(this); } catch (Throwable ignored) { }
        try { loadLibrary(); } catch (Throwable t) { showFatal(t); }
        try { checkUpdate(); } catch (Throwable ignored) { }
    }

    /** لو حصل أي خطأ في الفتح، شاشة عربية بالمشكلة بدل ما التطبيق يقفل. */
    private void showFatal(Throwable t) {
        try {
            StringWriter sw = new StringWriter();
            t.printStackTrace(new PrintWriter(sw));
            String trace = sw.toString();
            if (trace.length() > 2500) trace = trace.substring(0, 2500);

            ScrollView sc = new ScrollView(this);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(CREAM);
            box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            box.setPadding(dp(20), dp(28), dp(20), dp(20));

            TextView h = new TextView(this);
            h.setText("حصل خطأ ووتر مش قادر يفتح");
            h.setTextSize(20);
            h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setTextColor(0xFF8A1F1F);
            box.addView(h);

            TextView hint = new TextView(this);
            hint.setText("اضغط «انسخ الخطأ» وابعتلي النص. جرّب الزر تحت كمان مرة.");
            hint.setTextSize(14);
            hint.setTextColor(GREEN2);
            box.addView(hint);

            TextView body = new TextView(this);
            body.setText(trace);
            body.setTextSize(11);
            body.setTextIsSelectable(true);
            body.setPadding(0, dp(12), 0, dp(12));
            box.addView(body);

            final String copyText = trace;
            Button copy = new Button(this);
            copy.setText("انسخ الخطأ");
            copy.setAllCaps(false);
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Crash.copy(MainActivity.this, copyText);
                    toast("اتنسخ");
                }
            });
            box.addView(copy);

            Button retry = new Button(this);
            retry.setText("حاول تاني");
            retry.setAllCaps(false);
            retry.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { recreate(); }
            });
            box.addView(retry);

            sc.addView(box);
            setContentView(sc);
        } catch (Throwable ignored) { }
    }

    /** شاشة آخر خطأ محفوظ: النص كامل + زرار انسخ + مسح. */
    private void showCrash(final String text) {
        try {
            ScrollView sc = new ScrollView(this);
            sc.setBackgroundColor(Ui.bg());
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            box.setPadding(dp(16), dp(24), dp(16), dp(20));

            TextView h = Ui.label(this, "حصل خطأ في آخر مرة", 20, Ui.text(), true);
            box.addView(h);

            TextView hint = Ui.label(this,
                    "التطبيق قفل من غير ما يقول السبب، وده نص الخطأ. اضغط «انسخ» وابعتهولي وأنا أصلّحه.",
                    13, Ui.sub(), false);
            hint.setPadding(0, dp(8), 0, dp(12));
            box.addView(hint);

            LinearLayout wrapBox = new LinearLayout(this);
            wrapBox.setOrientation(LinearLayout.VERTICAL);
            wrapBox.setBackground(Ui.round(this, Ui.card(), 16));
            wrapBox.setPadding(dp(12), dp(12), dp(12), dp(12));
            TextView body = Ui.label(this, text, 10.5f, Ui.text(), false);
            body.setTypeface(Typeface.MONOSPACE);
            body.setTextIsSelectable(true);
            wrapBox.addView(body);
            box.addView(wrapBox, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setPadding(0, dp(14), 0, 0);

            TextView copy = Ui.label(this, "انسخ الخطأ", 14, Color.WHITE, true);
            copy.setGravity(Gravity.CENTER);
            copy.setBackground(Ui.round(this, Ui.green2(), 16));
            copy.setPadding(dp(18), dp(12), dp(18), dp(12));
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Crash.copy(MainActivity.this, text);
                    toast("اتنسخ — ابعتهولي");
                }
            });
            btns.addView(copy);

            TextView clear = Ui.label(this, "مسح وابدأ", 14, Ui.green2(), true);
            clear.setGravity(Gravity.CENTER);
            clear.setBackground(Ui.round(this, Ui.chip(), 16));
            clear.setPadding(dp(18), dp(12), dp(18), dp(12));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(10);
            clear.setLayoutParams(clp);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Crash.clear(MainActivity.this);
                    recreate();
                }
            });
            btns.addView(clear);

            box.addView(btns);
            sc.addView(box);
            setContentView(sc);
        } catch (Throwable t) {
            Crash.clear(this);
            recreate();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        checkUpdate();
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void buildUi() {
        Ui.dark = "dark".equals(prefs().getString("theme", "light"))
                || ("system".equals(prefs().getString("theme", "light")) && isSystemDark());
        Theme.dark = Ui.dark;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.bg());
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(Shapes.header(this, 0));
        header.setPadding(dp(Theme.PAD), dp(Theme.S3), dp(Theme.PAD), dp(Theme.S3));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.END);
        hdTitle = Components.text(this, "وتر", Theme.T28, Color.WHITE, Theme.W_BOLD);
        hdTitle.setGravity(Gravity.END);
        hdSub = Components.text(this, "مشغل الصوت والفيديو", Theme.T14, 0xCCFFFFFF, Theme.W_REGULAR);
        hdSub.setGravity(Gravity.END);
        titles.addView(hdTitle);
        titles.addView(hdSub);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        header.addView(iconBtn(Icons.SEARCH, new View.OnClickListener() {
            @Override public void onClick(View v) { setTab(1); if (libSearch != null) libSearch.requestFocus(); }
        }));
        header.addView(iconBtn(Icons.DOTS, new View.OnClickListener() {
            @Override public void onClick(View v) { headerMenu(); }
        }));
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(Theme.bg());
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildMini();
        root.addView(miniBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.VERTICAL);
        View navLine = new View(this);
        navLine.setBackgroundColor(Theme.line());
        navBar.addView(navLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f))));
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        navRow.setBackgroundColor(Theme.surface());
        navRow.setPadding(dp(Theme.S1), 0, dp(Theme.S1), dp(Theme.S1));
        navRow.addView(navItem(Icons.HOME, Icons.HOME_ON, "الرئيسية", 0));
        navRow.addView(navItem(Icons.LIBRARY, Icons.LIBRARY_ON, "المكتبة", 1));
        navRow.addView(navItem(Icons.LIST, Icons.LIST_ON, "قوائم التشغيل", 2));
        navRow.addView(navItem(Icons.SETTINGS, Icons.SETTINGS_ON, "الإعدادات", 3));
        navBar.addView(navRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(navBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        wrap = new android.widget.FrameLayout(this);
        wrap.addView(root, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(wrap);
        homeRoot = root;
        setTab(0);
        uiH.post(MINI_TICK);
    }


    /** شريط المشغل الصغير: غلاف + اسم + تشغيل/إيقاف + تقدّم رفيع. الضغط عليه يفتح المشغل. */
    private void buildMini() {
        miniBar = new LinearLayout(this);
        miniBar.setOrientation(LinearLayout.VERTICAL);
        miniBar.setVisibility(View.GONE);
        miniBar.setBackgroundColor(Theme.surface());

        View hair = new View(this);
        hair.setBackgroundColor(Theme.line());
        miniBar.addView(hair, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f))));

        FrameLayout track = new FrameLayout(this);
        track.setBackgroundColor(Theme.line());
        miniFill = new View(this);
        miniFill.setBackgroundColor(Theme.primaryMid());
        track.addView(miniFill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        miniBar.addView(track, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(2))));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(Theme.PAD), dp(Theme.S2), dp(Theme.S1), dp(Theme.S2));
        row.setBackground(Shapes.ripple(this, 0x00000000, 0));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPlayer(); }
        });

        miniCover = new FrameLayout(this);
        miniCover.setBackground(Shapes.coverGradient(this, 12));
        miniCover.setClipToOutline(true);
        miniCover.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(12)); }
        });
        row.addView(miniCover, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        miniTitle = Components.text(this, "", Theme.T14, Theme.text(), Theme.W_SEMIBOLD);
        miniTitle.setSingleLine(true);
        miniTitle.setEllipsize(TextUtils.TruncateAt.END);
        miniSub = Components.text(this, "", Theme.T12, Theme.textDim(), Theme.W_REGULAR);
        miniSub.setSingleLine(true);
        mid.addView(miniTitle);
        mid.addView(miniSub);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.setMargins(dp(Theme.S3), 0, dp(Theme.S2), 0);
        row.addView(mid, mlp);

        miniPlay = Icons.button(this, Icons.PLAY, Theme.primaryMid());
        miniPlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Playback.playPause(MainActivity.this); refreshMini(); }
        });
        row.addView(miniPlay);

        ImageView nextBtn = Icons.button(this, Icons.NEXT, Theme.text());
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Playback.next(MainActivity.this); }
        });
        row.addView(nextBtn);

        miniBar.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void refreshMini() {
        try {
            if (miniBar == null) return;
            if (playerOpen) { miniBar.setVisibility(View.GONE); return; }
            Lib.Item it = Playback.current();
            if (it == null) {
                miniBar.setVisibility(View.GONE);
                miniItem = null;
                return;
            }
            miniBar.setVisibility(View.VISIBLE);
            if (miniItem == null || miniItem.id != it.id || miniItem.video != it.video) {
                miniItem = it;
                miniCover.removeAllViews();
                View art = Ui.coverFor(this, it, 44);
                miniCover.addView(art, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            miniTitle.setText(it.title);
            boolean playing = Playback.isPlaying();
            miniSub.setText(playing ? "شغّال دلوقتي" : "متوقف");
            miniPlay.setImageDrawable(new Icons.Glyph(this, playing ? Icons.PAUSE : Icons.PLAY, Theme.primaryMid()));
            long pos = Math.max(0, Playback.position());
            long dur = 0;
            try { dur = Playback.exo(this).getDuration(); } catch (Throwable ignored) { }
            final int pct = dur > 0 ? (int) Math.max(0, Math.min(100, pos * 100 / dur)) : 0;
            final FrameLayout track = (FrameLayout) miniFill.getParent();
            if (track != null) {
                track.post(new Runnable() {
                    @Override public void run() {
                        try {
                            ViewGroup.LayoutParams lp = miniFill.getLayoutParams();
                            lp.width = Math.max(0, track.getWidth() * pct / 100);
                            miniFill.setLayoutParams(lp);
                        } catch (Throwable ignored) { }
                    }
                });
            }
        } catch (Throwable ignored) { }
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences("watr_native", MODE_PRIVATE);
    }

    private boolean isSystemDark() {
        try {
            int mode = getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return false;
        }
    }


    /** زر على خلفية غامقة (شاشة الفيديو) بنفس هوية التطبيق. */
    private void darkChip(Button b, String text) {
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(Theme.T14);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Theme.medium(this));
        b.setBackground(Shapes.rippleOutlined(this, 0x33FFFFFF, 100, 0x66FFFFFF, 1f));
        b.setMinHeight(dp(40));
        b.setMinimumHeight(dp(40));
        b.setPadding(dp(Theme.S3), 0, dp(Theme.S3), 0);
        b.setStateListAnimator(null);
    }


    /** ورقة سفلية موحّدة بدل أي حوار افتراضي. */
    private void sheet(String title, String[] items, final Runnable[] actions) {
        try {
            final FrameLayout overlay = new FrameLayout(this);
            overlay.setBackgroundColor(0x99000000);
            overlay.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { wrap.removeView(overlay); }
            });

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Theme.surface());
            float r = dp(24);
            bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            card.setBackground(bg);
            card.setElevation(dp(12));
            int p = dp(Theme.PAD);
            card.setPadding(p, dp(Theme.S3), p, dp(Theme.S5));

            View grab = new View(this);
            grab.setBackground(Shapes.round(this, Theme.line(), 3));
            FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(36), dp(4));
            glp.gravity = Gravity.CENTER_HORIZONTAL;
            glp.bottomMargin = dp(Theme.S3);
            card.addView(grab, glp);

            TextView t = Components.text(this, title, Theme.T18, Theme.text(), Theme.W_BOLD);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.bottomMargin = dp(Theme.S2);
            card.addView(t, tlp);

            for (int i = 0; i < items.length; i++) {
                final Runnable a = actions != null && i < actions.length ? actions[i] : null;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(52));
                row.setBackground(Shapes.ripple(this, 0x00000000, 12));
                TextView label = Components.text(this, items[i], Theme.T16, Theme.text(), Theme.W_REGULAR);
                row.addView(label, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.setClickable(true);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try { wrap.removeView(overlay); } catch (Throwable ignored) { }
                        if (a != null) a.run();
                    }
                });
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(Theme.S1);
                card.addView(row, rlp);
            }

            TextView cancel = Components.secondaryButton(this, "إلغاء");
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { wrap.removeView(overlay); }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
            clp.topMargin = dp(Theme.S4);
            card.addView(cancel, clp);

            FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            overlay.addView(card, cardLp);
            wrap.addView(overlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable t) { showFatal(t); }
    }


    private interface OnText { void run(String s); }

    private static final class Sheet {
        FrameLayout overlay;
        LinearLayout card;
    }

    /** الهيكل الأساسي لأي ورقة سفلية: خلفية معتمة + كارت أبيض + مقبض + عنوان. */
    private Sheet sheetShell(String title) {
        Sheet sh = new Sheet();
        sh.overlay = new FrameLayout(this);
        sh.overlay.setBackgroundColor(0x99000000);
        final FrameLayout ov = sh.overlay;
        sh.overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { wrap.removeView(ov); }
        });

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Theme.surface());
        float r = dp(24);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        card.setBackground(bg);
        card.setElevation(dp(12));
        int p = dp(Theme.PAD);
        card.setPadding(p, dp(Theme.S3), p, dp(Theme.S5));

        View grab = new View(this);
        grab.setBackground(Shapes.round(this, Theme.line(), 3));
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(36), dp(4));
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.bottomMargin = dp(Theme.S3);
        card.addView(grab, glp);

        TextView t = Components.text(this, title, Theme.T18, Theme.text(), Theme.W_BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = dp(Theme.S3);
        card.addView(t, tlp);

        sh.card = card;
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        sh.overlay.addView(card, cardLp);
        wrap.addView(sh.overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return sh;
    }

    private void sheetInput(String title, String hint, String actionText, final OnText done) {
        final Sheet sh = sheetShell(title);
        final EditText in = new EditText(this);
        in.setHint(hint);
        in.setSingleLine(true);
        in.setTypeface(Theme.regular(this));
        in.setTextSize(Theme.T16);
        in.setTextColor(Theme.text());
        in.setHintTextColor(Theme.textDim());
        in.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        in.setBackground(Shapes.round(this, Theme.surfaceAlt(), Theme.RADIUS_BTN));
        in.setPadding(dp(Theme.S4), 0, dp(Theme.S4), 0);
        sh.card.addView(in, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H)));

        TextView go = Components.primaryButton(this, actionText);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String text = in.getText() == null ? "" : in.getText().toString().trim();
                try { wrap.removeView(sh.overlay); } catch (Throwable ignored) { }
                if (done != null) done.run(text);
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
        glp.topMargin = dp(Theme.S3);
        sh.card.addView(go, glp);
    }

    private void sheetConfirm(String title, String message, String actionText, final Runnable done) {
        final Sheet sh = sheetShell(title);
        TextView m = Components.text(this, message, Theme.T14, Theme.textDim(), Theme.W_REGULAR);
        sh.card.addView(m);
        TextView go = Components.primaryButton(this, actionText);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { wrap.removeView(sh.overlay); } catch (Throwable ignored) { }
                if (done != null) done.run();
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
        glp.topMargin = dp(Theme.S4);
        sh.card.addView(go, glp);
        TextView cancel = Components.secondaryButton(this, "إلغاء");
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { wrap.removeView(sh.overlay); } catch (Throwable ignored) { }
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
        clp.topMargin = dp(Theme.S2);
        sh.card.addView(cancel, clp);
    }

    private View iconBtn(int iconId, View.OnClickListener l) {
        ImageView b = new ImageView(this);
        b.setImageDrawable(new Icons.Glyph(this, iconId, Color.WHITE));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setPadding(dp(9), dp(9), dp(9), dp(9));
        b.setBackground(Shapes.ripple(this, 0x1FFFFFFF, 20));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        lp.leftMargin = dp(Theme.S1);
        b.setLayoutParams(lp);
        return b;
    }

    private View navItem(int iconId, int iconOnId, String label, final int idx) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, dp(Theme.S2), 0, dp(Theme.S1));
        b.setBackground(Shapes.ripple(this, 0x00000000, Theme.RADIUS_BTN));
        ImageView ico = Icons.view(this, iconId, Theme.ICON, idx == 0 ? Theme.primaryMid() : Theme.textDim());
        b.addView(ico);
        TextView t = Components.text(this, label, Theme.T12,
                idx == 0 ? Theme.primaryMid() : Theme.textDim(),
                idx == 0 ? Theme.W_SEMIBOLD : Theme.W_REGULAR);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(2);
        b.addView(t, tp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTab(idx); }
        });
        navItems.add(new Object[]{ico, t, Integer.valueOf(iconId), Integer.valueOf(iconOnId)});
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b.setLayoutParams(lp);
        return b;
    }

    private void setTab(int t) {
        try {
            playerOpen = false;
            tab = t;
            String[][] hd = {
                    {"وتر", "مشغل الصوت والفيديو"},
                    {"المكتبة", "كل اللي على جهازك"},
                    {"قوائم التشغيل", "رتّب اللي بتحبه"},
                    {"الإعدادات", "ظبّط وتر على مزاجك"}
            };
            if (hdTitle != null) hdTitle.setText(hd[t][0]);
            if (hdSub != null) hdSub.setText(hd[t][1]);
            for (int i = 0; i < navItems.size(); i++) {
                ImageView ico = (ImageView) navItems.get(i)[0];
                TextView lab = (TextView) navItems.get(i)[1];
                int iconId = ((Integer) navItems.get(i)[2]).intValue();
                int iconOnId = ((Integer) navItems.get(i)[3]).intValue();
                boolean on = i == t;
                ico.setImageDrawable(new Icons.Glyph(this, on ? iconOnId : iconId,
                        on ? Theme.primaryMid() : Theme.textDim()));
                lab.setTextColor(on ? Theme.primaryMid() : Theme.textDim());
                lab.setTypeface(Theme.font(this, on ? Theme.W_SEMIBOLD : Theme.W_REGULAR));
            }
            body.removeAllViews();
            View v;
            if (t == 0) v = homeView();
            else if (t == 1) v = libraryView();
            else if (t == 2) v = playlistsTab();
            else v = settingsTab();
            body.addView(v, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable ex) {
            showFatal(ex);
        }
    }

    /** الهيدر بيلف مع السكرول: ظل خفيف والخط التحتاني بيخف. */
    private void headerScroll(ScrollView sc) {
        try {
            sc.setOnScrollChangeListener(new View.OnScrollChangeListener() {
                @Override public void onScrollChange(View v, int x, int y, int ox, int oy) {
                    applyHeader(Math.min(1f, y / (float) Math.max(1, dp(28))));
                }
            });
        } catch (Throwable ignored) { }
    }

    private void headerScroll(android.widget.AbsListView lv) {
        try {
            lv.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
                @Override public void onScrollStateChanged(android.widget.AbsListView v, int st) { }
                @Override public void onScroll(android.widget.AbsListView v, int first, int count, int total) {
                    applyHeader(first > 0 ? 1f : 0f);
                }
            });
        } catch (Throwable ignored) { }
    }

    private void applyHeader(float t) {
        try {
            if (header == null) return;
            header.setElevation(dp(8) * t);
            if (hdSub != null) hdSub.setAlpha(1f - 0.5f * t);
        } catch (Throwable ignored) { }
    }

    /* ---------------- الرئيسية ---------------- */
    private View homeView() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Ui.bg());
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(6), 0, dp(16));
        sc.addView(box);

        banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setVisibility(View.GONE);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(dp(14), dp(6), dp(14), dp(6));
        box.addView(banner, blp);

        Lib.Item last = lastPlayed();
        if (last != null) box.addView(resumeCard(last));

        java.util.List<Lib.Item> recents = recentItems(3);
        if (!recents.isEmpty()) {
            box.addView(sectionHeader("آخر ما شغّلت", null, null));
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(14), 0, dp(14), dp(4));
            for (Lib.Item it : recents) row.addView(coverCard(it));
            hs.addView(row);
            box.addView(hs);
        }

        java.util.List<String[]> folders = folderList();
        if (!folders.isEmpty()) {
            box.addView(sectionHeader("المجلدات", "كل المكتبة", new Runnable() {
                @Override public void run() { folderFilter = null; setTab(1); }
            }));
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(dp(14), 0, dp(14), dp(4));
            int n = Math.min(8, folders.size());
            for (int i = 0; i < n; i++) row.addView(folderChip(folders.get(i)[0], folders.get(i)[1]));
            hs.addView(row);
            box.addView(hs);
        }

        box.addView(sectionHeader("أضيف حديثاً", "الكل", new Runnable() {
            @Override public void run() { setTab(1); }
        }));
        int count = 0;
        for (Lib.Item it : all) {
            if (count >= 8) break;
            box.addView(rowView(it));
            count++;
        }
        if (all.isEmpty()) {
            box.addView(Components.empty(this, Icons.MUSIC, "مكتبتك فاضية",
                    "لو عندك ملفات صوت أو فيديو ومش ظاهرة، اسمح لِوتر يقرأها.",
                    "اسمح بالوصول", new View.OnClickListener() {
                        @Override public void onClick(View v) { askPermissions(); }
                    }));
        }
        headerScroll(sc);
        return sc;
    }

    private View resumeCard(final Lib.Item it) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.round(this, Ui.green2(), 22));
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(14), dp(10), dp(14), dp(10));
        card.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setGravity(Gravity.END);
        TextView k = Ui.label(this, "كمّل من حيث وقفت", 12, Ui.gold(), false);
        k.setGravity(Gravity.END);
        TextView t = Ui.label(this, it.title, 20, Color.WHITE, true);
        t.setGravity(Gravity.END);
        long pos = Mem.pos(this, Pl.trackId(it));
        String where = pos > 3000 ? fmtDur(pos) + " من " + fmtDur(it.dur) : "من الأول";
        TextView m = Ui.label(this, (it.artist == null || it.artist.isEmpty() ? it.folder : it.artist) + " • " + where, 12, 0xFFD9E4CC, false);
        m.setGravity(Gravity.END);
        texts.addView(k);
        texts.addView(t);
        texts.addView(m);

        android.widget.SeekBar bar = new android.widget.SeekBar(this);
        bar.setMax(1000);
        bar.setProgress(it.dur > 0 ? (int) Math.min(1000, pos * 1000 / it.dur) : 0);
        bar.setPadding(0, dp(4), 0, 0);
        bar.setEnabled(false);
        texts.addView(bar);

        card.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout art = new FrameLayout(this);
        art.setBackground(Ui.coverBg(this));
        TextView letter = Ui.label(this, Ui.letter(it.title), 26, Ui.gold(), true);
        letter.setGravity(Gravity.CENTER);
        art.addView(letter, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(84), dp(84));
        alp.rightMargin = dp(12);
        card.addView(art, alp);

        LinearLayout play = new LinearLayout(this);
        play.setGravity(Gravity.CENTER);
        play.setBackground(Ui.round(this, Ui.gold(), 30));
        play.addView(new Ui.Ico(this, Ui.Ico.PLAY, Ui.green()), new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(64), dp(40));
        plp.leftMargin = dp(6);
        card.addView(play, plp);

        View.OnClickListener go = new View.OnClickListener() {
            @Override public void onClick(View v) {
                List<Lib.Item> q = new ArrayList<>(all);
                play(q, q.indexOf(it));
            }
        };
        card.setOnClickListener(go);
        play.setOnClickListener(go);
        return card;
    }

    private View coverCard(final Lib.Item it) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(120), dp(176));
        lp.leftMargin = dp(Theme.S2);
        col.setLayoutParams(lp);

        View cov = Ui.coverFor(this, it, 120);
        cov.setLayoutParams(new LinearLayout.LayoutParams(dp(120), dp(120)));
        col.addView(cov);

        TextView t = Components.text(this, it.title, Theme.T14, Theme.text(), Theme.W_SEMIBOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = dp(Theme.S2);
        col.addView(t, tp);

        TextView a = Components.text(this, it.artist == null || it.artist.isEmpty() ? it.folder : it.artist,
                Theme.T12, Theme.textDim(), Theme.W_REGULAR);
        a.setSingleLine(true);
        a.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(a);

        col.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                List<Lib.Item> q = new ArrayList<>(all);
                play(q, q.indexOf(it));
            }
        });
        return col;
    }

    private View folderChip(final String folder, String count) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setBackground(Ui.round(this, Ui.chip(), 16));
        chip.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(10);
        chip.setLayoutParams(lp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END);
        TextView t = Ui.label(this, folder, 13, Ui.text(), true);
        t.setGravity(Gravity.END);
        TextView n = Ui.label(this, num(count) + " ملف", 11, Ui.sub(), false);
        n.setGravity(Gravity.END);
        col.addView(t);
        col.addView(n);
        chip.addView(col);
        TextView ic = Ui.label(this, "🗀", 18, Ui.sub(), false);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.rightMargin = dp(8);
        chip.addView(ic, ilp);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { folderFilter = folder; setTab(1); }
        });
        return chip;
    }

    /** هل المقطع ده هو اللي شغّال دلوقتي؟ */
    private boolean isCurrent(Lib.Item it) {
        try {
            Lib.Item cur = Playback.current();
            return cur != null && it != null && Pl.trackId(cur).equals(Pl.trackId(it));
        } catch (Throwable t) {
            return false;
        }
    }

    /** شريط تقدّم رفيع تحت اسم المقطع الشغّال. */
    private View progressLine(final Lib.Item it) {
        final FrameLayout line = new FrameLayout(this);
        line.setBackground(Ui.round(this, Ui.chip(), 2));
        View fill = new View(this);
        fill.setBackground(Ui.round(this, Ui.green2(), 2));
        int pct = 0;
        try {
            long pos = Mem.pos(this, Pl.trackId(it));
            if (it.dur > 0 && pos > 0) pct = (int) Math.min(100, pos * 100 / it.dur);
        } catch (Throwable ignored) { }
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT);
        fp.width = 0;
        line.addView(fill, fp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        lp.topMargin = dp(6);
        lp.rightMargin = dp(2);
        line.setLayoutParams(lp);
        final int pctFinal = pct;
        if (pctFinal > 0) {
            line.post(new Runnable() {
                @Override public void run() {
                    try {
                        View child = ((ViewGroup) line).getChildAt(0);
                        ViewGroup.LayoutParams p2 = child.getLayoutParams();
                        p2.width = Math.max(2, line.getWidth() * pctFinal / 100);
                        child.setLayoutParams(p2);
                    } catch (Throwable ignored) { }
                }
            });
        }
        return line;
    }

    /** صف المقطع الموحّد: غلاف + اسم + وصف + مدة + نقاط، وبيُعاد استخدامه في السكرول. */
    private View rowView(final Lib.Item it) {
        return rowView(it, null);
    }

    private View rowView(final Lib.Item it, View reuse) {
        Components.RowHolder h;
        if (reuse != null && reuse.getTag() instanceof Components.RowHolder) {
            h = (Components.RowHolder) reuse.getTag();
        } else {
            h = Components.newRow(this);
            h.root.setTag(h);
        }
        boolean cur = isCurrent(it);
        String name = (Mem.isFav(this, Pl.trackId(it)) ? "★ " : "") + it.title;
        String subline = cur ? "شغّال دلوقتي" : metaOf(it);
        Components.bindRow(this, h, name, subline, fmtDur(it.dur), it, cur,
                new Components.RowListener() {
                    @Override public void on(Lib.Item x) {
                        List<Lib.Item> q = new ArrayList<>(all);
                        int at = q.indexOf(x);
                        play(q, at < 0 ? 0 : at);
                    }
                },
                new Components.RowListener() {
                    @Override public void on(Lib.Item x) { itemMenu(x); }
                });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.ROW_H));
        lp.setMargins(dp(Theme.PAD), 0, dp(Theme.PAD), 0);
        h.root.setLayoutParams(lp);
        h.root.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { itemMenu(it); return true; }
        });
        return h.root;
    }

    private View sectionHeader(String title, String link, final Runnable action) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(Theme.PAD), dp(Theme.S5), dp(Theme.PAD), dp(Theme.S2));
        TextView t = Components.text(this, title, Theme.T16, Theme.text(), Theme.W_BOLD);
        h.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (link != null) {
            TextView l = Components.text(this, link, Theme.T14, Theme.primaryMid(), Theme.W_MEDIUM);
            l.setPadding(dp(Theme.S2), dp(Theme.S1), 0, dp(Theme.S1));
            l.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (action != null) action.run(); }
            });
            h.addView(l);
        }
        return h;
    }

    /* ---------------- المكتبة ---------------- */
    private View libraryView() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Ui.bg());

        libSearch = new EditText(this);
        libSearch.setHint("دوّر على ملف أو مجلد");
        libSearch.setSingleLine(true);
        libSearch.setTextSize(Theme.T14);
        libSearch.setTextColor(Theme.text());
        libSearch.setHintTextColor(Theme.textDim());
        libSearch.setTypeface(Theme.regular(this));
        libSearch.setBackground(Shapes.round(this, Theme.surface(), Theme.RADIUS_BTN));
        libSearch.setPadding(dp(Theme.S4), 0, dp(Theme.S4), 0);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
        sp.setMargins(dp(Theme.PAD), dp(Theme.S3), dp(Theme.PAD), dp(Theme.S2));
        box.addView(libSearch, sp);
        libSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        });

        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(Theme.PAD), 0, dp(Theme.PAD), dp(Theme.S1));
        chips.addView(chipBtn("الكل", mediaFilter == 0 && !favOnly, new Runnable() {
            @Override public void run() { mediaFilter = 0; favOnly = false; folderFilter = null; setTab(1); }
        }));
        chips.addView(chipBtn("صوت", mediaFilter == 1 && !favOnly, new Runnable() {
            @Override public void run() { mediaFilter = 1; favOnly = false; setTab(1); }
        }));
        chips.addView(chipBtn("فيديو", mediaFilter == 2 && !favOnly, new Runnable() {
            @Override public void run() { mediaFilter = 2; favOnly = false; setTab(1); }
        }));
        chips.addView(chipBtn("المفضلة", favOnly, new Runnable() {
            @Override public void run() { favOnly = true; setTab(1); }
        }));
        chips.addView(chipBtn("فرز: " + sortName(), true, new Runnable() {
            @Override public void run() { sortDialog(); }
        }));
        if (folderFilter != null) {
            chips.addView(chipBtn("مجلد: " + folderFilter + " ✕", true, new Runnable() {
                @Override public void run() { folderFilter = null; setTab(1); }
            }));
        }
        hs.addView(chips);
        box.addView(hs);

        libList = new ListView(this);
        libList.setDividerHeight(0);
        libList.setBackgroundColor(Ui.bg());
        adapter = new Adapter();
        libList.setAdapter(adapter);
        libList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(shown.get(pos)); }
        });
        libList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                itemMenu(shown.get(pos));
                return true;
            }
        });
        box.addView(libList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        headerScroll(libList);

        libEmptyWrap = new LinearLayout(this);
        libEmptyWrap.setOrientation(LinearLayout.VERTICAL);
        libEmptyWrap.setVisibility(View.GONE);
        box.addView(libEmptyWrap);

        filter(libSearch.getText().toString());
        return box;
    }

    private View chipBtn(String text, boolean on, final Runnable action) {
        TextView c = Components.chip(this, text, on);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (action != null) action.run(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(Theme.S2), 0);
        c.setLayoutParams(lp);
        return c;
    }

    private String sortName() {
        String[] names = {"الاسم", "التاريخ", "الحجم", "المدة"};
        return names[Math.max(0, Math.min(3, sortMode))];
    }

    private void sortDialog() {
        final String[] names = {"الاسم", "التاريخ (الأحدث)", "الحجم", "المدة"};
        Runnable[] acts = new Runnable[names.length];
        for (int i = 0; i < names.length; i++) {
            final int mode = i;
            acts[i] = new Runnable() {
                @Override public void run() {
                    sortMode = mode;
                    prefs().edit().putInt("sort", mode).apply();
                    setTab(1);
                }
            };
        }
        sheet("الترتيب", names, acts);
    }

    /* ---------------- قوائم التشغيل (تاب) ---------------- */
    private View playlistsTab() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Ui.bg());

        Button create = new Button(this);
        create.setText("+ قائمة جديدة");
        create.setAllCaps(false);
        create.setTextColor(Color.WHITE);
        create.setBackground(Ui.round(this, Ui.green2(), 16));
        create.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { newPlaylist(null); }
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        cp.setMargins(dp(14), dp(10), dp(14), dp(8));
        box.addView(create, cp);

        final List<Pl.Row> rows = Pl.all(this);
        if (rows.isEmpty()) {
            box.addView(Components.empty(this, Icons.LIST, "مفيش قوائم تشغيل لسه",
                    "اعمل قائمة وضيف فيها المقاطع اللي بتحبها.",
                    "+ قائمة جديدة", new View.OnClickListener() {
                        @Override public void onClick(View v) { newPlaylist(null); }
                    }));
            return box;
        }
        ListView lv = new ListView(this);
        lv.setDividerHeight(0);
        lv.setBackgroundColor(Ui.bg());
        final List<Pl.Row> data = rows;
        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return data.size(); }
            @Override public Object getItem(int i) { return data.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int pos, View v, ViewGroup parent) {
                LinearLayout row = new LinearLayout(this0());
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(Ui.round(this0(), Ui.card(), 18));
                row.setPadding(dp(14), dp(12), dp(14), dp(12));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(dp(14), dp(4), dp(14), dp(4));
                row.setLayoutParams(lp);
                Pl.Row r = data.get(pos);
                LinearLayout col = new LinearLayout(this0());
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.END);
                TextView t = Ui.label(this0(), r.name, 15, Ui.text(), true);
                t.setGravity(Gravity.END);
                TextView m = Ui.label(this0(), num(String.valueOf(r.ids.size())) + " مقطع", 11, Ui.sub(), false);
                m.setGravity(Gravity.END);
                col.addView(t);
                col.addView(m);
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView n = Ui.label(this0(), num(String.valueOf(r.ids.size())), 13, Ui.sub(), false);
                row.addView(n);
                return row;
            }
        });
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { showPlaylist(rows.get(pos)); }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                confirmDeletePlaylist(rows.get(pos));
                return true;
            }
        });
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return box;
    }

    private android.app.Activity this0() { return this; }

    /* ---------------- الإعدادات ---------------- */
    private View settingsTab() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Theme.bg());
        setBox = new LinearLayout(this);
        setBox.setOrientation(LinearLayout.VERTICAL);
        int p = dp(Theme.PAD);
        setBox.setPadding(p, dp(Theme.S4), p, dp(Theme.S6));
        sc.addView(setBox);

        /* المظهر */
        LinearLayout look = cardBlock("المظهر");
        String theme = prefs().getString("theme", "light");
        look.addView(chipPicker(
                new String[]{"فاتح", "داكن", "زي النظام"},
                new String[]{"light", "dark", "system"},
                theme, "theme", true), chipRowParams(0));
        setBox.addView(look, blockParams());

        /* الأرقام */
        LinearLayout digits = cardBlock("الأرقام");
        digits.addView(chipPicker(
                new String[]{"0123", "٠١٢٣"},
                new String[]{"western", "arabic"},
                prefs().getString("digits", "western"), "digits", true), chipRowParams(0));
        setBox.addView(digits, blockParams());

        /* عام */
        LinearLayout general = Components.card(this);
        general.addView(settingsRow("السرعة الافتراضية", speedLabel(prefs().getFloat("defspeed", 1f)), new Runnable() {
            @Override public void run() { defSpeedDialog(); }
        }));
        general.addView(Components.hairline(this));
        general.addView(settingsRow("الفرز الافتراضي", sortName(), new Runnable() {
            @Override public void run() { sortDialog(); }
        }));
        general.addView(Components.hairline(this));
        general.addView(toggleRow("تذكّر مكان التوقف", "resume_pos", true));
        setBox.addView(general, blockParams());

        /* المكتبة */
        LinearLayout lib = Components.card(this);
        lib.addView(settingsRow("إعادة تحديث المكتبة",
                all.size() + " مقطع في المكتبة", new Runnable() {
                    @Override public void run() { loadLibrary(); toast("بيدوّر على ملفات..."); }
                }));
        setBox.addView(lib, blockParams());

        /* الأذونات */
        LinearLayout perms = cardBlock("الأذونات");
        perms.addView(permissionRow("الصوت", permState(true)));
        perms.addView(Components.hairline(this));
        perms.addView(permissionRow("الفيديو", permState(false)));
        perms.addView(Components.hairline(this));
        perms.addView(permissionRow("الإشعارات", notifState()));
        setBox.addView(perms, blockParams());

        /* الدعم وعن التطبيق */
        LinearLayout more = Components.card(this);
        more.addView(settingsRow("دعم التطبيق", "مجاني وبدون إعلانات", new Runnable() {
            @Override public void run() { showSupport(); }
        }));
        more.addView(Components.hairline(this));
        more.addView(settingsRow("عن التطبيق", "وتر " + versionName(), new Runnable() {
            @Override public void run() { showAbout(); }
        }));
        more.addView(Components.hairline(this));
        more.addView(settingsRow("سياسة الخصوصية", "مكتبتك على جهازك بس", new Runnable() {
            @Override public void run() { showPrivacy(); }
        }));
        more.addView(Components.hairline(this));
        more.addView(settingsRow("مشاركة التطبيق", "ابعت اللينك لحد", new Runnable() {
            @Override public void run() { shareApp(); }
        }));
        more.addView(Components.hairline(this));
        more.addView(settingsRow("آخر خطأ",
                Crash.read(this).trim().isEmpty() ? "مفيش أخطاء محفوظة" : "في خطأ محفوظ — اضغط للعرض",
                new Runnable() {
                    @Override public void run() {
                        String t = Crash.read(MainActivity.this);
                        if (t == null || t.trim().isEmpty()) { toast("مفيش أخطاء محفوظة"); return; }
                        showCrash(t);
                    }
                }));
        setBox.addView(more, blockParams());

        return sc;
    }

    /* ---------- عناصر الإعدادات ---------- */

    private LinearLayout cardBlock(String title) {
        LinearLayout card = Components.card(this);
        TextView t = Components.text(this, title, Theme.T14, Theme.textDim(), Theme.W_SEMIBOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(Theme.S3);
        card.addView(t, lp);
        return card;
    }

    private LinearLayout.LayoutParams blockParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(Theme.S3);
        return lp;
    }

    private LinearLayout.LayoutParams chipRowParams(int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topMarginDp);
        return lp;
    }

    private LinearLayout chipPicker(String[] labels, String[] values, String current,
                                    final String key, final boolean rebuild) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            final String v = values[i];
            TextView c = Components.chip(this, labels[i], values[i].equals(current));
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    prefs().edit().putString(key, v).apply();
                    if (rebuild) { buildUi(); setTab(3); } else { setTab(3); }
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(Theme.S2), 0);
            row.addView(c, lp);
        }
        return row;
    }

    private View settingsRow(String title, String value, final Runnable action) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(56));
        r.setBackground(Shapes.ripple(this, 0x00000000, Theme.RADIUS_BTN));
        TextView t = Components.text(this, title, Theme.T16, Theme.text(), Theme.W_REGULAR);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && value.length() > 0) {
            TextView v = Components.text(this, value, Theme.T14, Theme.textDim(), Theme.W_REGULAR);
            v.setSingleLine(true);
            v.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vp.leftMargin = dp(Theme.S2);
            r.addView(v, vp);
        }
        if (action != null) {
            ImageView chev = Icons.view(this, Icons.BACK, 18, Theme.textDim());
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(18), dp(18));
            cp.leftMargin = dp(Theme.S2);
            r.addView(chev, cp);
            r.setClickable(true);
            r.setFocusable(true);
            r.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
        }
        return r;
    }

    private View toggleRow(String title, final String key, boolean def) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(56));
        TextView t = Components.text(this, title, Theme.T16, Theme.text(), Theme.W_REGULAR);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final boolean on = prefs().getBoolean(key, def);
        final TextView sw = Components.chip(this, on ? "مفعّل" : "متوقف", on);
        sw.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean now = !prefs().getBoolean(key, true);
                prefs().edit().putBoolean(key, now).apply();
                sw.setText(now ? "مفعّل" : "متوقف");
                sw.setTextColor(now ? Theme.onPrimary() : Theme.text());
                sw.setBackground(Shapes.ripple(MainActivity.this,
                        now ? Theme.primary() : Theme.surfaceAlt(), 100));
            }
        });
        r.addView(sw);
        return r;
    }

    private boolean hasPerm(String perm) {
        try {
            return checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    private String permState(boolean audio) {
        boolean granted;
        if (Build.VERSION.SDK_INT >= 33) {
            granted = hasPerm(audio ? "android.permission.READ_MEDIA_AUDIO" : "android.permission.READ_MEDIA_VIDEO");
        } else {
            granted = hasPerm("android.permission.READ_EXTERNAL_STORAGE");
        }
        return granted ? "مسموح" : "محتاج إذن";
    }

    private String notifState() {
        if (Build.VERSION.SDK_INT < 33) return "مسموح";
        return hasPerm("android.permission.POST_NOTIFICATIONS") ? "مسموح" : "محتاج إذن";
    }

    private View permissionRow(String label, String state) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(56));
        r.setBackground(Shapes.ripple(this, 0x00000000, Theme.RADIUS_BTN));
        TextView t = Components.text(this, label, Theme.T16, Theme.text(), Theme.W_REGULAR);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        boolean ok = "مسموح".equals(state);
        TextView badge = Components.chip(this, state, false);
        badge.setTextColor(ok ? Theme.primaryMid() : Theme.danger());
        badge.setBackground(Shapes.round(this, Theme.surfaceAlt(), 100));
        r.addView(badge);
        r.setClickable(true);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    i.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Throwable t2) { askPermissions(); }
            }
        });
        return r;
    }

    /* ---------- صفحات داخلية ---------- */

    private void showPage(String title, String sub, String body, String actionText, final Runnable action) {
        LinearLayout box = screenShellWith(title, sub, new Runnable() {
            @Override public void run() { setTab(3); }
        });
        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(Theme.PAD);
        col.setPadding(p, dp(Theme.S4), p, dp(Theme.S6));

        LinearLayout card = Components.card(this);
        TextView t = Components.text(this, body, Theme.T16, Theme.text(), Theme.W_REGULAR);
        t.setLineSpacing(dp(6), 1f);
        card.addView(t);
        col.addView(card, blockParams());

        if (actionText != null && action != null) {
            TextView b = Components.primaryButton(this, actionText);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { action.run(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
            col.addView(b, lp);
        }
        sc.addView(col);
        box.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        swap(box);
    }

    private void showSupport() {
        LinearLayout box = screenShellWith("دعم التطبيق", "مجاني وبدون إعلانات", new Runnable() {
            @Override public void run() { setTab(3); }
        });
        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(Theme.PAD);
        col.setPadding(p, dp(Theme.S4), p, dp(Theme.S6));

        LinearLayout card = Components.card(this);
        TextView t = Components.text(this,
                "وتر مجاني بالكامل، وبدون إعلانات وبدون اشتراك.\n\nلو التطبيق فادك وحابب تدعمه، تقدر تتواصل معايا على الرقم 01507952002.",
                Theme.T16, Theme.text(), Theme.W_REGULAR);
        t.setLineSpacing(dp(6), 1f);
        card.addView(t);
        col.addView(card, blockParams());

        TextView wa = Components.primaryButton(this, "تواصل واتساب");
        wa.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/201507952002")));
                } catch (Throwable t2) { toast("مفيش تطبيق واتساب"); }
            }
        });
        col.addView(wa, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H)));

        TextView call = Components.secondaryButton(this, "اتصل");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
        cp.topMargin = dp(Theme.S3);
        call.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:01507952002")));
                } catch (Throwable t2) { toast("مش قادر أفتح الاتصال"); }
            }
        });
        col.addView(call, cp);

        sc.addView(col);
        box.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        swap(box);
    }

    private void showAbout() {
        LinearLayout box = screenShellWith("عن التطبيق", "وتر", new Runnable() {
            @Override public void run() { setTab(3); }
        });
        ScrollView sc = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(Theme.PAD);
        col.setPadding(p, dp(Theme.S4), p, dp(Theme.S6));

        LinearLayout card = Components.card(this);
        card.addView(Components.text(this, "وتر", Theme.T22, Theme.text(), Theme.W_BOLD));
        TextView d = Components.text(this, "مشغل الصوت والفيديو من مكتبتك، بدون إنترنت.",
                Theme.T14, Theme.textDim(), Theme.W_REGULAR);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dl.topMargin = dp(Theme.S1);
        card.addView(d, dl);
        TextView v = Components.text(this, "الإصدار " + versionName(),
                Theme.T14, Theme.text(), Theme.W_MEDIUM);
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vl.topMargin = dp(Theme.S3);
        card.addView(v, vl);
        TextView dev = Components.text(this, "المطوّر: عبدالله الجنيدي",
                Theme.T14, Theme.textDim(), Theme.W_REGULAR);
        LinearLayout.LayoutParams devl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        devl.topMargin = dp(Theme.S1);
        card.addView(dev, devl);
        col.addView(card, blockParams());

        TextView site = Components.secondaryButton(this, "elgonady.com/apps");
        site.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://elgonady.com/apps"))); }
                catch (Throwable t2) { toast("مش قادر أفتح الرابط"); }
            }
        });
        col.addView(site, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H)));

        sc.addView(col);
        box.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        swap(box);
    }

    private void showPrivacy() {
        showPage("سياسة الخصوصية", "باختصار: مكتبتك على جهازك",
                "وتر بيقرا ملفات الصوت والفيديو الموجودة على جهازك عشان يعرضها ويشغّلها.\n\n"
                        + "مفيش حسابات، ومفيش تسجيل دخول، ومفيش إرسال أي بيانات عنك أو عن ملفاتك لأي مكان.\n\n"
                        + "مفيش إعلانات ومفيش تتبع.\n\n"
                        + "الصور المصغّرة وبيانات التشغيل بتتحفظ على جهازك بس، وبتتمسح لما تمسح التطبيق.",
                null, null);
    }

    private void shareApp() {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT,
                    "تطبيق وتر — مشغل صوت وفيديو عربي\nhttps://github.com/MrAbdullaElgonady/watr/releases/latest");
            startActivity(Intent.createChooser(i, "مشاركة وتر"));
        } catch (Throwable t) { toast("مش قادر أشارك"); }
    }

    private View settingRow(String title, String value, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.round(this, Ui.card(), 16));
        row.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(14), dp(4), dp(14), dp(4));
        row.setLayoutParams(lp);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END);
        TextView t = Ui.label(this, title, 15, Ui.text(), true);
        t.setGravity(Gravity.END);
        TextView v = Ui.label(this, value, 12, Ui.sub(), false);
        v.setGravity(Gravity.END);
        col.addView(t);
        col.addView(v);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v2) { action.run(); }
            });
        }
        return row;
    }

    private String themeName() {
        String t = prefs().getString("theme", "light");
        if ("dark".equals(t)) return "داكن";
        if ("system".equals(t)) return "زي النظام";
        return "فاتح";
    }

    private void themeDialog() {
        final String[] names = {"فاتح", "داكن", "زي النظام"};
        final String[] keys = {"light", "dark", "system"};
        new AlertDialog.Builder(this)
                .setTitle("المظهر")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs().edit().putString("theme", keys[w]).apply();
                        recreate();
                    }
                })
                .show();
    }

    private void digitsDialog() {
        final String[] names = {"هندية 012", "عربية ٠١٢"};
        final String[] keys = {"western", "arabic"};
        new AlertDialog.Builder(this)
                .setTitle("الأرقام")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs().edit().putString("digits", keys[w]).apply();
                        setTab(3);
                    }
                })
                .show();
    }

    private void defSpeedDialog() {
        final float[] speeds = {0.75f, 1f, 1.25f, 1.5f, 2f};
        final String[] labels = {"أبطأ ٠٫٧٥×", "عادي ١×", "أسرع ١٫٢٥×", "أسرع ١٫٥×", "ضعف ٢×"};
        Runnable[] acts = new Runnable[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final float sp = speeds[i];
            acts[i] = new Runnable() {
                @Override public void run() {
                    prefs().edit().putFloat("defspeed", sp).apply();
                    Playback.speed(MainActivity.this, sp);
                    setTab(3);
                }
            };
        }
        sheet("السرعة الافتراضية", labels, acts);
    }

    private void headerMenu() {
        final String[] opts = {"المفضلة", "قائمة الانتظار", "تحديث المكتبة", "تحديث التطبيق"};
        Runnable[] acts = new Runnable[]{
                new Runnable() { @Override public void run() { favOnly = true; setTab(1); } },
                new Runnable() { @Override public void run() { showQueue(); } },
                new Runnable() {
                    @Override public void run() { loadLibrary(); toast("بيدوّر على ملفات..."); }
                },
                new Runnable() { @Override public void run() { checkUpdate(); } }
        };
        sheet("وتر", opts, acts);
    }

    private Lib.Item lastPlayed() {
        String id = Mem.last(this);
        if (id == null) return null;
        for (Lib.Item it : all) if (Pl.trackId(it).equals(id)) return it;
        return null;
    }

    private java.util.List<Lib.Item> recentItems(int max) {
        java.util.List<Lib.Item> out = new ArrayList<>();
        for (String id : Mem.list(this, "recent")) {
            for (Lib.Item it : all) {
                if (Pl.trackId(it).equals(id)) { out.add(it); break; }
            }
            if (out.size() >= max) break;
        }
        return out;
    }

    private java.util.List<String[]> folderList() {
        java.util.LinkedHashMap<String, Integer> m = new java.util.LinkedHashMap<>();
        for (Lib.Item it : all) {
            String f = it.folder == null || it.folder.isEmpty() ? "بدون مجلد" : it.folder;
            Integer c = m.get(f);
            m.put(f, c == null ? 1 : c + 1);
        }
        java.util.List<String[]> out = new ArrayList<>();
        for (java.util.Map.Entry<String, Integer> e : m.entrySet()) {
            out.add(new String[]{e.getKey(), String.valueOf(e.getValue())});
        }
        return out;
    }

    private String vTime(long ms) {
        if (ms <= 0) return num("0:00");
        return fmtDur(ms);
    }

    private String fmtDur(long ms) {
        if (ms <= 0) return "—";
        long s = ms / 1000;
        long m = s / 60;
        long h = m / 60;
        if (h > 0) return num(h + ":" + String.format(Locale.US, "%02d:%02d", m % 60, s % 60));
        return num(m + ":" + String.format(Locale.US, "%02d", s % 60));
    }

    /** يحوّل الأرقام ل٠١٢٣ لو المستخدم اختار كده. */
    private String num(String v) {
        try {
            if (!"arabic".equals(prefs().getString("digits", "western"))) return v;
            char[] c = v.toCharArray();
            for (int i = 0; i < c.length; i++) {
                if (c[i] >= '0' && c[i] <= '9') c[i] = (char) ('\u0660' + (c[i] - '0'));
            }
            return new String(c);
        } catch (Throwable t) { return v; }
    }

    /* ---------- شاشة الفيديو: VideoView → ExoPlayer → مشغل النظام ---------- */
    private android.widget.VideoView vv;
    private android.view.SurfaceView vsurf;
    private android.widget.FrameLayout varea;
    private LinearLayout vpanel;
    private android.widget.SeekBar vseek;
    private Lib.Item vItem;
    private List<Lib.Item> vQueue = new ArrayList<>();
    private int vIndex = 0;
    private boolean vFill = false;
    private boolean vdrag = false;
    private long vdurMs = 0;
    private long vLastTouch = 0;
    private int vEngine = 0; /* 0 = VideoView، 1 = ExoPlayer، 2 = مشغل النظام */
    private Playback.Listener vpl;

    private LinearLayout.LayoutParams chipLp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.leftMargin = dp(8);
        return p;
    }

    /** زرار تحكم: 44dp ارتفاع، سطر واحد، عرضه حسب محتواه، من غير أي weight. */
    private Button vbtn(String label, View.OnClickListener l) {
        Button b = new Button(this);
        darkChip(b, label);
        b.setSingleLine(true);
        b.setMaxLines(1);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(dp(44));
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        b.setTextSize(13f);
        if (l != null) b.setOnClickListener(l);
        return b;
    }

    private final Runnable VTICK = new Runnable() {
        @Override public void run() {
            try {
                if (videoBox == null) return;
                long pos = -1;
                long dur = vdurMs;
                if (vEngine == 0 && vv != null) {
                    try { pos = vv.getCurrentPosition(); } catch (Throwable ignored) { }
                    try { long d = vv.getDuration(); if (d > 0) dur = d; } catch (Throwable ignored) { }
                    try { if (vtoggle != null) vtoggle.setText(vv.isPlaying() ? "إيقاف" : "تشغيل"); } catch (Throwable ignored) { }
                } else if (vEngine == 1) {
                    pos = Playback.position();
                    long d = Playback.duration();
                    if (d > 0) dur = d;
                }
                if (dur > 0) vdurMs = dur;
                if (vpos != null && pos >= 0) vpos.setText(vTime(pos));
                if (vdurLabel != null) vdurLabel.setText(vTime(vdurMs));
                if (!vdrag && vseek != null && vdurMs > 0 && pos >= 0) {
                    vseek.setProgress((int) Math.min(1000, pos * 1000 / vdurMs));
                }
                if (vpanel != null && vpanel.getVisibility() == View.VISIBLE && !vdrag
                        && System.currentTimeMillis() - vLastTouch > 3000) {
                    vpanel.setVisibility(View.GONE);
                }
                uiH.postDelayed(this, 500);
            } catch (Throwable ignored) { }
        }
    };

    private void vlog(String engine, String result) {
        try {
            Lib.Item it = vItem;
            String line = "video " + engine + " " + result
                    + " — " + (it == null ? "?" : it.title)
                    + " mime=" + (it == null ? "?" : it.mime)
                    + " size=" + (it == null ? 0 : it.size)
                    + " " + (it == null ? "" : String.valueOf(it.uri));
            Crash.note(this, line);
        } catch (Throwable ignored) { }
    }

    private void saveEngine(int e) {
        try {
            if (vItem == null) return;
            prefs().edit().putString("vengine_" + vItem.id, e == 0 ? "exo" : (e == 1 ? "vv" : "sys")).apply();
        } catch (Throwable ignored) { }
    }

    private int savedEngine() {
        try {
            if (vItem == null) return 0;
            String v = prefs().getString("vengine_" + vItem.id, "exo");
            if ("vv".equals(v)) return 1;
            if ("sys".equals(v)) return 2;
        } catch (Throwable ignored) { }
        return 0;
    }

    private void startEngine(int e) {
        try {
            vEngine = e;
            if (vItem == null) return;
            if (e == 2) {
                openExternal(vItem);
                showBroken();
                return;
            }
            if (e == 0) {
                /* ExoPlayer على SurfaceView حقيقي */
                if (vv != null) {
                    vv.setVisibility(View.GONE);
                    try { vv.stopPlayback(); } catch (Throwable ignored) { }
                }
                if (vsurf == null) return;
                vsurf.setVisibility(View.VISIBLE);
                Playback.attachSurface(vsurf);
                final List<Lib.Item> one = new ArrayList<>();
                one.add(vItem);
                vlog("ExoPlayer", "start with surface");
                uiH.postDelayed(new Runnable() {
                    @Override public void run() {
                        try {
                            if (videoBox == null || vEngine != 0) return;
                            Playback.setQueue(MainActivity.this, one, 0);
                            if (vtoggle != null) vtoggle.setText("إيقاف");
                        } catch (Throwable t) {
                            vlog("ExoPlayer", "start failed " + t);
                        }
                    }
                }, 250);
            } else {
                /* VideoView كبديل */
                try { Playback.pauseIfAny(); } catch (Throwable ignored) { }
                if (vsurf != null) vsurf.setVisibility(View.GONE);
                if (vv == null) return;
                vv.setVisibility(View.VISIBLE);
                vv.setVideoURI(vItem.uri);
                vv.requestFocus();
            }
            vLastTouch = System.currentTimeMillis();
            uiH.removeCallbacks(VTICK);
            uiH.post(VTICK);
        } catch (Throwable t) {
            vlog("engine" + e, "start failed " + t);
        }
    }

    /** لو الملف مش قابل للتشغيل: رسالة واضحة + بديلين. */
    private void showBroken() {
        try {
            if (varea == null) return;
            if (varea.findViewWithTag("broken") != null) return;
            LinearLayout card = new LinearLayout(this);
            card.setTag("broken");
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(20), dp(20), dp(20), dp(20));
            TextView t = Components.text(this, "الملف ده مش قابل للتشغيل على الجهاز", Theme.T16, Color.WHITE, Theme.W_SEMIBOLD);
            t.setGravity(Gravity.CENTER);
            card.addView(t);
            card.addView(vbtn("افتح بمشغل النظام", new View.OnClickListener() {
                @Override public void onClick(View v) { if (vItem != null) openExternal(vItem); }
            }), chipLp());
            card.addView(vbtn("شيله من المكتبة", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        if (vItem != null) prefs().edit().putBoolean("hidden_" + vItem.id, true).apply();
                        hideVideo();
                        filter("");
                    } catch (Throwable ignored) { }
                }
            }), chipLp());
            varea.addView(card, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        } catch (Throwable ignored) { }
    }

    private void fitVideo() {
        try {
            if (vv == null || varea == null) return;
            android.view.ViewGroup.LayoutParams lp = vv.getLayoutParams();
            if (!(lp instanceof android.widget.FrameLayout.LayoutParams)) return;
            android.widget.FrameLayout.LayoutParams p = (android.widget.FrameLayout.LayoutParams) lp;
            int aw = varea.getWidth();
            if (aw <= 0) aw = getResources().getDisplayMetrics().widthPixels;
            int ah = varea.getHeight();
            p.width = aw;
            if (vFill) {
                p.height = ah > 0 ? ah : ViewGroup.LayoutParams.MATCH_PARENT;
            } else {
                int vw = 0, vh = 0;
                try { if (vv != null) { vw = vv.getMeasuredWidth(); vh = vv.getMeasuredHeight(); } } catch (Throwable ignored) { }
                if (vw > 0 && vh > 0 && ah > 0) {
                    int h = (int) ((long) aw * vh / vw);
                    p.height = Math.max(1, Math.min(h, ah));
                } else {
                    p.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                }
            }
            p.gravity = Gravity.CENTER;
            vv.setLayoutParams(p);
            vv.requestLayout();
        } catch (Throwable ignored) { }
    }

    private void seekBy(long deltaMs) {
        try {
            long dur = vdurMs;
            long now = 0;
            if (vEngine == 0 && vv != null) {
                now = vv.getCurrentPosition();
                if (dur <= 0) dur = vv.getDuration();
            } else if (vEngine == 1) {
                now = Playback.position();
                if (dur <= 0) dur = Playback.duration();
            }
            long to = now + deltaMs;
            if (to < 0) to = 0;
            if (dur > 0 && to > dur - 200) to = Math.max(0, dur - 200);
            if (vEngine == 0 && vv != null) vv.seekTo((int) to);
            else if (vEngine == 1) Playback.seek(this, to);
            if (vseek != null && dur > 0) vseek.setProgress((int) Math.min(1000, to * 1000 / dur));
        } catch (Throwable ignored) { }
    }

    private void showVideo(final List<Lib.Item> q, final int idx) {
        try {
            if (q == null || q.isEmpty()) {
                toast("مفيش مقاطع تتشغّل");
                return;
            }
            final int at = Math.max(0, Math.min(idx, q.size() - 1));
            final Lib.Item item = q.get(at);
            if (item == null || item.uri == null) {
                toast("الملف ده مش مقروء — اتأكد من إذن الملفات");
                return;
            }
            hideVideo();
            Playback.pauseIfAny();
            vQueue = new ArrayList<>(q);
            vIndex = at;
            vItem = item;
            vFill = false;
            vdurMs = 0;
            vEngine = 0;

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setBackgroundColor(Color.BLACK);
            col.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            android.widget.FrameLayout top = new android.widget.FrameLayout(this);
            top.setBackgroundColor(0xFF000000);
            top.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout tcol = new LinearLayout(this);
            tcol.setOrientation(LinearLayout.VERTICAL);
            tcol.setGravity(Gravity.CENTER);
            TextView t = Components.text(this, item.title, Theme.T16, Color.WHITE, Theme.W_SEMIBOLD);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            tcol.addView(t, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView tsub = Components.text(this, "فيديو", Theme.T12, 0xCCFFFFFF, Theme.W_REGULAR);
            tsub.setGravity(Gravity.CENTER);
            tcol.addView(tsub, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            android.widget.FrameLayout.LayoutParams tcp = new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
            tcp.leftMargin = dp(52);
            tcp.rightMargin = dp(52);
            top.addView(tcol, tcp);
            ImageView close = Icons.button(this, Icons.BACK, 0xFFFFFFFF);
            close.setBackground(Shapes.ripple(this, 0x22FFFFFF, Theme.ICON_BTN / 2f));
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { hideVideo(); }
            });
            top.addView(close, new android.widget.FrameLayout.LayoutParams(
                    dp(40), dp(40), Gravity.RIGHT | Gravity.CENTER_VERTICAL));
            col.addView(top, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            varea = new android.widget.FrameLayout(this);
            varea.setBackgroundColor(Color.BLACK);
            vv = new android.widget.VideoView(this);
            vv.setBackgroundColor(Color.BLACK);
            int sw0 = getResources().getDisplayMetrics().widthPixels;
            varea.addView(vv, new android.widget.FrameLayout.LayoutParams(
                    sw0, (int) (sw0 * 9 / 16.0), Gravity.CENTER));
            vv.setVisibility(View.GONE);
            vv.getHolder().addCallback(new android.view.SurfaceHolder.Callback() {
                @Override public void surfaceCreated(android.view.SurfaceHolder h) {
                    vlog("surface", "created " + h.getSurfaceFrame().width() + "x" + h.getSurfaceFrame().height());
                }
                @Override public void surfaceChanged(android.view.SurfaceHolder h, int f, int w, int hh) {
                    vlog("surface", "changed " + w + "x" + hh);
                }
                @Override public void surfaceDestroyed(android.view.SurfaceHolder h) {
                    vlog("surface", "destroyed");
                }
            });
            vsurf = new android.view.SurfaceView(this);
            vsurf.setVisibility(View.VISIBLE);
            varea.addView(vsurf, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
            final View.OnClickListener tap = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    vLastTouch = System.currentTimeMillis();
                    if (vpanel == null) return;
                    vpanel.setVisibility(vpanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                }
            };
            varea.setOnClickListener(tap);
            vv.setOnClickListener(tap);
            vsurf.setOnClickListener(tap);
            col.addView(varea, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            vpanel = new LinearLayout(this);
            vpanel.setOrientation(LinearLayout.VERTICAL);
            vpanel.setBackgroundColor(0xCC000000);
            vpanel.setPadding(dp(12), dp(8), dp(12), dp(12));

            LinearLayout seekRow = new LinearLayout(this);
            seekRow.setOrientation(LinearLayout.HORIZONTAL);
            seekRow.setGravity(Gravity.CENTER_VERTICAL);
            vpos = Components.text(this, "0:00", Theme.T12, Color.WHITE, Theme.W_REGULAR);
            vdurLabel = Components.text(this, "0:00", Theme.T12, Color.WHITE, Theme.W_REGULAR);
            seekRow.addView(vpos);
            vseek = new android.widget.SeekBar(this);
            try {
                vseek.setProgressTintList(ColorStateList.valueOf(0xFFFFFFFF));
                vseek.setProgressBackgroundTintList(ColorStateList.valueOf(0x44FFFFFF));
                vseek.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
            } catch (Throwable ignored) { }
            vseek.setMax(1000);
            LinearLayout.LayoutParams skp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            skp.leftMargin = dp(8);
            skp.rightMargin = dp(8);
            seekRow.addView(vseek, skp);
            seekRow.addView(vdurLabel);
            vpanel.addView(seekRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            vtoggle = vbtn("إيقاف", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    vLastTouch = System.currentTimeMillis();
                    try {
                        if (vEngine == 0 && vv != null) {
                            if (vv.isPlaying()) { vv.pause(); vtoggle.setText("تشغيل"); }
                            else { vv.start(); vtoggle.setText("إيقاف"); }
                        } else if (vEngine == 1) {
                            Playback.playPause(MainActivity.this);
                        }
                    } catch (Throwable ignored) { }
                }
            });
            row.addView(vtoggle);
            row.addView(vbtn("−10", new View.OnClickListener() {
                @Override public void onClick(View v) { vLastTouch = System.currentTimeMillis(); seekBy(-10000); }
            }), chipLp());
            row.addView(vbtn("+10", new View.OnClickListener() {
                @Override public void onClick(View v) { vLastTouch = System.currentTimeMillis(); seekBy(10000); }
            }), chipLp());
            row.addView(vbtn("ملء الشاشة", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    vLastTouch = System.currentTimeMillis();
                    vFill = !vFill;
                    fitVideo();
                }
            }), chipLp());
            final Button vlock = vbtn("قفل الدوران", null);
            vlock.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    vLastTouch = System.currentTimeMillis();
                    rotLocked = !rotLocked;
                    try {
                        setRequestedOrientation(rotLocked
                                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED
                                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                    } catch (Throwable ignored) { }
                    vlock.setText(rotLocked ? "الدوران مقفول" : "قفل الدوران");
                }
            });
            row.addView(vlock, chipLp());
            row.addView(vbtn("افتح بمشغل النظام", new View.OnClickListener() {
                @Override public void onClick(View v) { if (vItem != null) openExternal(vItem); }
            }), chipLp());

            hs.addView(row, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            vpanel.addView(hs, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            col.addView(vpanel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            wrap.addView(col, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            videoBox = col;

            vseek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar sb, int p, boolean fromUser) {
                    if (fromUser && vpos != null && vdurMs > 0) vpos.setText(vTime((long) (p / 1000.0 * vdurMs)));
                }
                @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {
                    vdrag = true;
                    vLastTouch = System.currentTimeMillis();
                }
                @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {
                    vdrag = false;
                    vLastTouch = System.currentTimeMillis();
                    long to = (long) (sb.getProgress() / 1000.0 * vdurMs);
                    try {
                        if (vEngine == 0 && vv != null) vv.seekTo((int) to);
                        else if (vEngine == 1) Playback.seek(MainActivity.this, to);
                    } catch (Throwable ignored) { }
                }
            });

            final long resumeAt = Mem.pos(this, Pl.trackId(item));
            vv.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(android.media.MediaPlayer m) {
                    try {
                        long d = m.getDuration();
                        if (d > 0) vdurMs = d;
                        int vw = m.getVideoWidth(), vh = m.getVideoHeight();
                        vlog("VideoView", "prepared dur=" + d + " video=" + vw + "x" + vh);
                        if (vw <= 0 || vh <= 0) {
                            vlog("VideoView", "no video track — switching");
                            saveEngine(2);
                            startEngine(2);
                            return;
                        }
                        if (vw > 0 && vh > 0 && varea != null && !vFill) {
                            int aw = varea.getWidth();
                            if (aw <= 0) aw = getResources().getDisplayMetrics().widthPixels;
                            int ah = varea.getHeight();
                            if (ah <= 0) ah = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
                            int w2 = aw;
                            int h2 = (int) ((long) aw * vh / vw);
                            if (h2 > ah) {
                                h2 = ah;
                                w2 = (int) ((long) ah * vw / vh);
                            }
                            android.widget.FrameLayout.LayoutParams p =
                                    (android.widget.FrameLayout.LayoutParams) vv.getLayoutParams();
                            p.width = Math.max(1, w2);
                            p.height = Math.max(1, h2);
                            p.gravity = Gravity.CENTER;
                            vv.setLayoutParams(p);
                            vv.requestLayout();
                        }
                        if (resumeAt > 3000 && prefs().getBoolean("resume_pos", true)) m.seekTo((int) resumeAt);
                        m.start();
                        if (vtoggle != null) vtoggle.setText("إيقاف");
                        vlog("VideoView", "ok dur=" + d + " " + vw + "x" + vh);
                        saveEngine(0);
                        uiH.removeCallbacks(VTICK);
                        uiH.post(VTICK);
                    } catch (Throwable ignored) { }
                }
            });
            vv.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(android.media.MediaPlayer m) {
                    if (vtoggle != null) vtoggle.setText("تشغيل");
                }
            });
            vv.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                @Override public boolean onError(android.media.MediaPlayer m, int what, int extra) {
                    vlog("VideoView", "error what=" + what + " extra=" + extra);
                    saveEngine(2);
                    startEngine(2);
                    return true;
                }
            });

            vpl = new Playback.Listener() {
                @Override public void onTrack(int i, Lib.Item it2) { }
                @Override public void onState(boolean playing, long pos, long dur) {
                    if (vEngine == 1 && dur > 0) vdurMs = dur;
                }
                @Override public void onError(String message) {
                    vlog("ExoPlayer", "error " + message);
                    saveEngine(1);
                    startEngine(1);
                }
                @Override public void onVideoSize(int w, int h) {
                    try {
                        if (w <= 0 || h <= 0 || vsurf == null || varea == null) return;
                        vlog("ExoPlayer", "video size " + w + "x" + h);
                        int aw = varea.getWidth();
                        if (aw <= 0) aw = getResources().getDisplayMetrics().widthPixels;
                        int ah = varea.getHeight();
                        if (ah <= 0) ah = (int) (getResources().getDisplayMetrics().heightPixels * 0.5f);
                        int w2 = aw;
                        int h2 = (int) ((long) aw * h / w);
                        if (h2 > ah) {
                            h2 = ah;
                            w2 = (int) ((long) ah * w / h);
                        }
                        android.view.ViewGroup.LayoutParams lp = vsurf.getLayoutParams();
                        if (lp instanceof android.widget.FrameLayout.LayoutParams) {
                            android.widget.FrameLayout.LayoutParams p = (android.widget.FrameLayout.LayoutParams) lp;
                            p.width = Math.max(1, w2);
                            p.height = Math.max(1, h2);
                            p.gravity = Gravity.CENTER;
                            vsurf.setLayoutParams(p);
                            vsurf.requestLayout();
                        }
                    } catch (Throwable ignored) { }
                }
            };
            Playback.addListener(vpl);

            int e = savedEngine();
            if (e == 2) {
                vlog("system", "saved engine");
                startEngine(2);
            } else {
                startEngine(e);
            }
        } catch (Throwable th) {
            showFatal(th);
        }
    }

    /** يفتح الملف في مشغل النظام. */
    private void openExternal(Lib.Item it) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(it.uri, it.mime == null || it.mime.isEmpty() ? "video/*" : it.mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            try {
                Intent i2 = new Intent(Intent.ACTION_VIEW);
                i2.setDataAndType(it.uri, "video/*");
                i2.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i2, "افتح بمشغل النظام"));
            } catch (Throwable t2) {
                toast("مفيش مشغل تاني على الجهاز");
            }
        }
    }

    private void hideVideo() {
        try {
            uiH.removeCallbacks(VTICK);
            if (vpl != null) {
                Playback.removeListener(vpl);
                vpl = null;
            }
            try {
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            } catch (Throwable ignored) { }
            rotLocked = false;
            if (vv != null) {
                try {
                    if (vdurMs > 0 && vIndex >= 0 && vIndex < vQueue.size()) {
                        Mem.savePos(this, Pl.trackId(vQueue.get(vIndex)), vv.getCurrentPosition());
                    }
                } catch (Throwable ignored) { }
                try { vv.stopPlayback(); } catch (Throwable ignored) { }
                vv = null;
            }
            if (vEngine == 1) {
                try { Playback.detachSurface(); } catch (Throwable ignored) { }
                try { Playback.pauseIfAny(); } catch (Throwable ignored) { }
            }
            if (videoBox != null && wrap != null) wrap.removeView(videoBox);
        } catch (Throwable ignored) { }
        videoBox = null;
        varea = null;
        vsurf = null;
        vpanel = null;
        vseek = null;
        vpos = null;
        vdurLabel = null;
        vtoggle = null;
        vItem = null;
    }

    @Override public void onBackPressed() {
        if (videoBox != null) { hideVideo(); return; }
        if (screen == 2 || screen == 3 || screen == 1) { goHome(); return; }
        if (tab != 0) { setTab(0); return; }
        super.onBackPressed();
    }

    private void goHome() {
        setTab(0);
    }


    /* ---------------- المشغل الكامل ---------------- */

    private void openPlayer() {
        try {
            Lib.Item it = Playback.current();
            if (it == null) { toast("مفيش حاجة بتشتغل دلوقتي"); return; }
            if (it.video) { showVideo(vQueue, vIndex); return; }

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(Theme.bg());
            box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            LinearLayout ph = new LinearLayout(this);
            ph.setOrientation(LinearLayout.VERTICAL);
            ph.setBackground(Shapes.header(this, 24));
            int hp = dp(Theme.PAD);
            ph.setPadding(hp, dp(Theme.S2), hp, dp(Theme.S4));

            LinearLayout phBar = new LinearLayout(this);
            phBar.setOrientation(LinearLayout.HORIZONTAL);
            phBar.setGravity(Gravity.CENTER_VERTICAL);
            ImageView phBack = Icons.button(this, Icons.BACK, 0xFFFFFFFF);
            phBack.setBackground(Shapes.ripple(this, 0x22FFFFFF, Theme.ICON_BTN / 2f));
            phBack.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { goHome(); }
            });
            phBar.addView(phBack);
            ph.addView(phBar);

            plTitle = Components.text(this, "", Theme.T22, 0xFFFFFFFF, Theme.W_BOLD);
            plTitle.setSingleLine(true);
            plTitle.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams phT = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            phT.topMargin = dp(Theme.S2);
            ph.addView(plTitle, phT);

            plSub = Components.text(this, "", Theme.T14, 0xCCFFFFFF, Theme.W_REGULAR);
            plSub.setSingleLine(true);
            LinearLayout.LayoutParams phS = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            phS.topMargin = dp(Theme.S1);
            ph.addView(plSub, phS);

            box.addView(ph, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            int p = dp(Theme.PAD);
            col.setPadding(p, dp(Theme.S5), p, dp(Theme.S5));

            plCover = new FrameLayout(this);
            plCover.setBackground(Shapes.coverGradient(this, 24));
            plCover.setClipToOutline(true);
            plCover.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(24)); }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(Theme.COVER_BIG), dp(Theme.COVER_BIG));
            col.addView(plCover, clp);

            plSeek = new SeekBar(this);
            plSeek.setMax(1000);
            plSeek.setPadding(0, 0, 0, 0);
            try {
                plSeek.setProgressTintList(ColorStateList.valueOf(Theme.primaryMid()));
                plSeek.setProgressBackgroundTintList(ColorStateList.valueOf(Theme.alpha(Theme.text(), 0.18f)));
                plSeek.setThumbTintList(ColorStateList.valueOf(Theme.primaryMid()));
            } catch (Throwable ignored) { }
            plSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb, int prog, boolean fromUser) { }
                @Override public void onStartTrackingTouch(SeekBar sb) { plDragging = true; }
                @Override public void onStopTrackingTouch(SeekBar sb) {
                    plDragging = false;
                    try {
                        long dur = Playback.exo(MainActivity.this).getDuration();
                        if (dur > 0) Playback.seek(MainActivity.this, dur * sb.getProgress() / 1000);
                    } catch (Throwable ignored) { }
                }
            });
            LinearLayout.LayoutParams skp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            skp.topMargin = dp(Theme.S4);
            col.addView(plSeek, skp);

            LinearLayout times = new LinearLayout(this);
            times.setOrientation(LinearLayout.HORIZONTAL);
            times.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            plElapsed = Components.text(this, "0:00", Theme.T12, Theme.textDim(), Theme.W_MEDIUM);
            plElapsed.setGravity(Gravity.START);
            plTotal = Components.text(this, "--:--", Theme.T12, Theme.textDim(), Theme.W_MEDIUM);
            plTotal.setGravity(Gravity.END);
            times.addView(plElapsed, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams tpl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            times.addView(plTotal, tpl);
            col.addView(times, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout controls = new LinearLayout(this);
            controls.setOrientation(LinearLayout.HORIZONTAL);
            controls.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ctlp.topMargin = dp(Theme.S4);

            ImageView shuffle = Icons.button(this, Icons.SHUFFLE, Theme.textDim());
            shuffle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { Playback.exo(MainActivity.this).setShuffleModeEnabled(!Playback.exo(MainActivity.this).getShuffleModeEnabled()); }
                    catch (Throwable ignored) { }
                    toast("العشوائي");
                }
            });
            controls.addView(shuffle);

            ImageView prev = Icons.button(this, Icons.PREV, Theme.text());
            prev.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Playback.prev(MainActivity.this); }
            });
            controls.addView(prev);

            TextView back10 = Components.text(this, "‏−10", Theme.T14, Theme.text(), Theme.W_MEDIUM);
            back10.setGravity(Gravity.CENTER);
            back10.setBackground(Shapes.ripple(this, Theme.surfaceAlt(), 100));
            back10.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { Playback.seek(MainActivity.this, Math.max(0, Playback.position() - 10000)); } catch (Throwable ignored) { }
                }
            });
            LinearLayout.LayoutParams b10 = new LinearLayout.LayoutParams(dp(44), dp(44));
            b10.setMargins(dp(Theme.S1), 0, dp(Theme.S1), 0);
            controls.addView(back10, b10);

            FrameLayout playWrap = new FrameLayout(this);
            playWrap.setBackground(Shapes.ripple(this, Theme.primary(), 100));
            plPlay = Icons.view(this, Icons.PLAY, 30, Color.WHITE);
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(30), dp(30));
            plp.gravity = Gravity.CENTER;
            playWrap.addView(plPlay, plp);
            playWrap.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Playback.playPause(MainActivity.this); refreshPlayer(); }
            });
            LinearLayout.LayoutParams pw = new LinearLayout.LayoutParams(dp(64), dp(64));
            pw.setMargins(dp(Theme.S2), 0, dp(Theme.S2), 0);
            controls.addView(playWrap, pw);

            TextView fwd10 = Components.text(this, "‏+10", Theme.T14, Theme.text(), Theme.W_MEDIUM);
            fwd10.setGravity(Gravity.CENTER);
            fwd10.setBackground(Shapes.ripple(this, Theme.surfaceAlt(), 100));
            fwd10.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try { Playback.seek(MainActivity.this, Playback.position() + 10000); } catch (Throwable ignored) { }
                }
            });
            LinearLayout.LayoutParams f10 = new LinearLayout.LayoutParams(dp(44), dp(44));
            f10.setMargins(dp(Theme.S1), 0, dp(Theme.S1), 0);
            controls.addView(fwd10, f10);

            ImageView nextB = Icons.button(this, Icons.NEXT, Theme.text());
            nextB.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Playback.next(MainActivity.this); }
            });
            controls.addView(nextB);

            ImageView repeat = Icons.button(this, Icons.REPEAT, Theme.textDim());
            repeat.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        int m = Playback.exo(MainActivity.this).getRepeatMode();
                        Playback.exo(MainActivity.this).setRepeatMode(
                                m == Player.REPEAT_MODE_OFF ? Player.REPEAT_MODE_ALL : Player.REPEAT_MODE_OFF);
                        toast(m == Player.REPEAT_MODE_OFF ? "تكرار الكل" : "بدون تكرار");
                    } catch (Throwable ignored) { }
                }
            });
            controls.addView(repeat);
            col.addView(controls, ctlp);

            LinearLayout extra = new LinearLayout(this);
            extra.setOrientation(LinearLayout.HORIZONTAL);
            extra.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.topMargin = dp(Theme.S4);

            TextView speed = Components.chip(this, "السرعة " + speedLabel(Playback.currentSpeed()), false);
            speed.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { speedDialog(false); }
            });
            extra.addView(speed);

            TextView sleep = Components.chip(this, "مؤقت النوم", false);
            sleep.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { sleepDialog(); }
            });
            LinearLayout.LayoutParams sl2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sl2.setMargins(dp(Theme.S2), 0, 0, 0);
            extra.addView(sleep, sl2);

            plFav = Icons.button(this, Icons.HEART, Theme.primaryMid());
            plFav.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        Lib.Item cur = Playback.current();
                        if (cur == null) return;
                        Mem.toggleFav(MainActivity.this, Pl.trackId(cur));
                        refreshPlayer();
                    } catch (Throwable ignored) { }
                }
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMargins(dp(Theme.S2), 0, 0, 0);
            extra.addView(plFav, flp);

            ImageView queue = Icons.button(this, Icons.QUEUE, Theme.textDim());
            queue.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showQueue(); }
            });
            extra.addView(queue);

            col.addView(extra, elp);

            ScrollView sc = new ScrollView(this);
            sc.setFillViewport(true);
            sc.addView(col);
            box.addView(sc, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            playerOpen = true;
            swap(box);
            refreshPlayer();
        } catch (Throwable t) { showFatal(t); }
    }

    private void refreshPlayer() {
        try {
            if (plSeek == null) return;
            Lib.Item it = Playback.current();
            if (it == null) return;
            plTitle.setText(it.title);
            plSub.setText(metaOf(it));
            if (plCover.getChildCount() == 0) {
                plCover.addView(Ui.coverFor(this, it, Theme.COVER_BIG), new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            long pos = Math.max(0, Playback.position());
            long dur = 0;
            try { dur = Playback.exo(this).getDuration(); } catch (Throwable ignored) { }
            plElapsed.setText(fmtDur(pos));
            plTotal.setText(dur > 0 ? fmtDur(dur) : "--:--");
            if (!plDragging && dur > 0) plSeek.setProgress((int) Math.min(1000, pos * 1000 / dur));
            plPlay.setImageDrawable(new Icons.Glyph(this, Playback.isPlaying() ? Icons.PAUSE : Icons.PLAY, Color.WHITE));
            boolean fav = Mem.isFav(this, Pl.trackId(it));
            plFav.setImageDrawable(new Icons.Glyph(this, fav ? Icons.HEART_ON : Icons.HEART, Theme.primaryMid()));
        } catch (Throwable ignored) { }
    }

    private void swap(View v) {
        try {
            if (body == null) return;
            body.removeAllViews();
            body.addView(v, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable t) { showFatal(t); }
    }

    private String versionName() {
        try {
            return String.valueOf(getPackageManager().getPackageInfo(getPackageName(), 0).versionName);
        } catch (Throwable t) {
            return "";
        }
    }

    /** هيكل شاشة داخلية: هيدر أخضر فيه رجوع + عنوان، وبعده محتوى. */
    private LinearLayout screenShell(String title, final boolean toPlaylists) {
        return screenShell(title, null, toPlaylists);
    }

    /** شاشة داخلية: هيدر أخضر (رجوع في سطر لوحده، الاسم، الوصف) ثم المحتوى. */
    private LinearLayout screenShell(String title, String sub, final boolean toPlaylists) {
        return screenShellWith(title, sub, new Runnable() {
            @Override public void run() {
                if (toPlaylists) showPlaylists(); else goHome();
            }
        });
    }

    private LinearLayout screenShellWith(String title, String sub, final Runnable back) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Theme.bg());
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.addView(Components.header(this, title, sub, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (back != null) back.run(); else goHome();
            }
        }), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private void play(List<Lib.Item> q, int idx) {
        try {
            if (q == null || q.isEmpty()) return;
            final int i = Math.max(0, Math.min(idx, q.size() - 1));
            lastQueue.clear();
            lastQueue.addAll(q);
            Mem.touch(this, Pl.trackId(q.get(Math.max(0, Math.min(idx, q.size() - 1)))));
            Lib.Item it = q.get(i);
            if (it.video) {
                showVideo(q, i);
            } else {
                hideVideo();
                Playback.setQueue(this, q, i);
                Intent s = new Intent(this, MediaService.class);
                s.setAction(MediaService.ACTION_PLAY_LIST);
                MediaService.setPending(q, i);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
                openPlayer();
                final long at = Mem.pos(this, Pl.trackId(it));
                if (at > 3000 && prefs().getBoolean("resume_pos", true)) {
                    uiH.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (Playback.current() == it) Playback.seek(MainActivity.this, at);
                        }
                    }, 1200);
                }
            }
        } catch (Throwable t) { showFatal(t); }
    }

    /* ---------- شاشة قوائم التشغيل ---------- */
    private void showPlaylists() {
        try {
            setTab(2);
            if (true) return;
            screen = 1;
            final List<Pl.Row> rows = Pl.all(this);
            LinearLayout box = screenShell("قوائم التشغيل", false);

            Button create = new Button(this);
            create.setText("+ قائمة جديدة");
            create.setAllCaps(false);
            create.setTextColor(Color.WHITE);
            create.setBackgroundColor(GREEN2);
            create.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { newPlaylist(null); }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            cp.setMargins(dp(14), dp(10), dp(14), dp(6));
            box.addView(create, cp);

            if (rows.isEmpty()) {
                TextView none = new TextView(this);
                none.setText("مفيش قوائم تشغيل محفوظة من النسخة القديمة. القوائم اللي كنت عاملها في 1.0.10 هتظهر هنا لو كانت محفوظة.");
                none.setTextSize(15);
                none.setTextColor(GREEN2);
                none.setPadding(dp(20), dp(24), dp(20), dp(24));
                box.addView(none);
                swap(box);
                return;
            }

            ListView lv = new ListView(this);
            lv.setDividerHeight(0);
            lv.setBackgroundColor(CREAM);
            final List<Pl.Row> data = rows;
            lv.setAdapter(new BaseAdapter() {
                @Override public int getCount() { return data.size(); }
                @Override public Object getItem(int i) { return data.get(i); }
                @Override public long getItemId(int i) { return i; }
                @Override public View getView(int pos, View v, ViewGroup parent) {
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(dp(16), dp(12), dp(16), dp(12));
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(Color.WHITE);
                    bg.setCornerRadius(dp(14));
                    row.setBackground(bg);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(dp(12), dp(4), dp(12), dp(4));
                    row.setLayoutParams(lp);

                    Pl.Row r = data.get(pos);
                    TextView t = new TextView(MainActivity.this);
                    t.setText("🎵 " + r.name);
                    t.setTextSize(16);
                    t.setTextColor(0xFF1E2A1B);
                    t.setTypeface(Typeface.DEFAULT_BOLD);
                    row.addView(t);

                    TextView m = new TextView(MainActivity.this);
                    m.setText(r.ids.size() + " مقطع");
                    m.setTextSize(12);
                    m.setTextColor(GREEN2);
                    row.addView(m);
                    return row;
                }
            });
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { showPlaylist(rows.get(pos)); }
            });
            lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
                @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                    confirmDeletePlaylist(rows.get(pos));
                    return true;
                }
            });
            box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            swap(box);
        } catch (Throwable t) { showFatal(t); }
    }

    private void showPlaylist(final Pl.Row r) {
        try {
            screen = 2;
            final List<Lib.Item> items = Pl.resolve(this, r);
            String sub = items.isEmpty()
                    ? (r.ids.isEmpty() ? "القائمة فاضية" : "مفيش مقاطع منها على الجهاز دلوقتي")
                    : items.size() + " مقطع جاهز للتشغيل";
            LinearLayout box = screenShell(r.name, sub, true);

            if (items.isEmpty()) {
                box.addView(Components.empty(this, Icons.MUSIC, "القائمة فاضية",
                                "ضيف مقاطع للقائمة دي من زر النقاط في أي صف، وهتلاقيها هنا.",
                                "تصفح المكتبة", new View.OnClickListener() {
                                    @Override public void onClick(View v) { setTab(1); }
                                }),
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
                swap(box);
                return;
            }

            TextView playAll = Components.primaryButton(this, "تشغيل الكل");
            playAll.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { play(items, 0); }
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(Theme.BTN_H));
            bp.setMargins(dp(Theme.PAD), dp(Theme.S3), dp(Theme.PAD), dp(Theme.S2));
            box.addView(playAll, bp);

            ListView lv = new ListView(this);
            lv.setDividerHeight(0);
            lv.setDivider(null);
            lv.setBackgroundColor(Theme.bg());
            lv.setPadding(0, dp(Theme.S1), 0, dp(Theme.S4));
            lv.setClipToPadding(false);
            final List<Lib.Item> data = items;
            lv.setAdapter(new BaseAdapter() {
                @Override public int getCount() { return data.size(); }
                @Override public Object getItem(int i) { return data.get(i); }
                @Override public long getItemId(int i) { return data.get(i).id; }
                @Override public View getView(int pos, View v, ViewGroup parent) {
                    return rowView(data.get(pos), v);
                }
            });
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { play(items, pos); }
            });
            box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            swap(box);
        } catch (Throwable t) { showFatal(t); }
    }

    private void open(Lib.Item it) {
        List<Lib.Item> q = new ArrayList<>(shown);
        int idx = q.indexOf(it);
        if (it.video) {
            showVideo(q, Math.max(0, idx));
        } else {
            Intent i = new Intent(this, MediaService.class);
            i.setAction(MediaService.ACTION_PLAY_LIST);
            MediaService.setPending(q, Math.max(0, idx));
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        }
    }

    private void askPermissions() {
        List<String> need = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_MEDIA_AUDIO);
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_MEDIA_VIDEO);
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        }
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 71);
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        loadLibrary();
    }

    private void loadLibrary() {
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Lib.Item> items = Lib.load(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try {
                            all.clear();
                            all.addAll(items);
                            if (tab == 0) setTab(0);
                            else filter(libSearch == null ? "" : libSearch.getText().toString());
                        } catch (Throwable t) { showFatal(t); }
                    }
                });
            }
        }, "watr-lib").start();
    }

    private void filter(String q) {
        String s2 = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Lib.Item it : all) {
            if (prefs().getBoolean("hidden_" + it.id, false)) continue;
            if (mediaFilter == 1 && it.video) continue;
            if (mediaFilter == 2 && !it.video) continue;
            if (favOnly && !Mem.isFav(this, Pl.trackId(it))) continue;
            if (folderFilter != null) {
                String f = it.folder == null || it.folder.isEmpty() ? "بدون مجلد" : it.folder;
                if (!f.equals(folderFilter)) continue;
            }
            if (s2.isEmpty() || it.title.toLowerCase(Locale.ROOT).contains(s2)
                    || it.folder.toLowerCase(Locale.ROOT).contains(s2)) shown.add(it);
        }
        sortShown();
        if (adapter != null) adapter.notifyDataSetChanged();
        if (libEmptyWrap != null) {
            boolean none = shown.isEmpty();
            libEmptyWrap.setVisibility(none ? View.VISIBLE : View.GONE);
            if (libList != null) libList.setVisibility(none ? View.GONE : View.VISIBLE);
            if (none) {
                libEmptyWrap.removeAllViews();
                if (all.isEmpty()) {
                    libEmptyWrap.addView(Components.empty(this, Icons.MUSIC, "مكتبتك فاضية",
                            "مفيش ملفات صوت أو فيديو ظاهرة. اسمح بالوصول وحدّث المكتبة.",
                            "اسمح بالوصول", new View.OnClickListener() {
                                @Override public void onClick(View v) { askPermissions(); }
                            }));
                } else {
                    libEmptyWrap.addView(Components.empty(this, Icons.SEARCH, "مفيش نتيجة للبحث",
                            "جرّب كلمة تانية، أو شيل الفلاتر.",
                            "شيل الفلاتر", new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    mediaFilter = 0; favOnly = false; folderFilter = null;
                                    setTab(1);
                                }
                            }));
                }
            }
        }
        if (hdSub != null && tab == 1) {
            hdSub.setText(num(String.valueOf(shown.size())) + " من " + num(String.valueOf(all.size())) + " ملف");
        }
        if (tab == 0 && body != null) {
            // الرئيسية بتتبني من جديد لما البيانات تتغير
        }
    }

    private void sortShown() {
        java.util.Collections.sort(shown, new java.util.Comparator<Lib.Item>() {
            @Override public int compare(Lib.Item a, Lib.Item b) {
                if (sortMode == 0) return a.title.compareToIgnoreCase(b.title);
                if (sortMode == 2) return Long.compare(b.size, a.size);
                if (sortMode == 3) return Long.compare(b.dur, a.dur);
                return Long.compare(b.added, a.added);
            }
        });
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return shown.get(i).id; }
        @Override public View getView(int pos, View v, ViewGroup parent) {
            return rowView(shown.get(pos), v);
        }
    }

    /* ---------- كارت التحديث ---------- */
    private void checkUpdate() {
        Updater.check(this, false, new Updater.Result() {
            @Override public void on(Updater.Info info, String error) {
                if (info == null) return;
                showBanner(info);
            }
        });
    }

    private void showBanner(final Updater.Info info) {
        banner.removeAllViews();
        TextView t = new TextView(this);
        t.setText("تحديث جديد  " + info.tag);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(GREEN);
        banner.addView(t);

        if (info.notes != null && !info.notes.isEmpty()) {
            TextView n = new TextView(this);
            String notes = info.notes.trim();
            n.setText(notes.length() > 400 ? notes.substring(0, 400) : notes);
            n.setTextSize(12);
            n.setTextColor(GREEN2);
            banner.addView(n);
        }
        if (info.size > 0) {
            TextView s = new TextView(this);
            s.setText("الحجم حوالي " + Math.round(info.size / 1048576.0) + " ميجا");
            s.setTextSize(12);
            s.setTextColor(GREEN2);
            banner.addView(s);
        }

        final Button go = new Button(this);
        go.setText("نزّل وسطّب");
        go.setAllCaps(false);
        go.setTextColor(Color.WHITE);
        go.setBackgroundColor(GREEN2);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        bp.topMargin = dp(8);
        banner.addView(go, bp);

        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                go.setEnabled(false);
                go.setText("بينزّل... 0%");
                Updater.download(MainActivity.this, info, new Updater.Progress() {
                    @Override public void on(int pct, java.io.File done, String error) {
                        if (error != null) { go.setEnabled(true); go.setText("حاول تاني"); return; }
                        if (done != null) {
                            go.setEnabled(true);
                            go.setText("سطّب دلوقتي");
                            go.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    if (Updater.canInstall(MainActivity.this)) Updater.install(MainActivity.this);
                                    else startActivity(Updater.permissionIntent(MainActivity.this));
                                }
                            });
                        } else {
                            go.setText("بينزّل... " + pct + "%");
                        }
                    }
                });
            }
        });
        banner.setVisibility(View.VISIBLE);
    }

    private void toast(String m) {
        try { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) { }
    }

    /* ---------- إضافة مقطع لقائمة تشغيل ---------- */
    private void addToPlaylist(final Lib.Item it) {
        try {
            final List<Pl.Row> rows = Pl.all(this);
            final String[] names = new String[rows.size() + 1];
            for (int i = 0; i < rows.size(); i++) names[i] = rows.get(i).name + " (" + rows.get(i).ids.size() + ")";
            names[rows.size()] = "+ قائمة جديدة…";
            Runnable[] acts = new Runnable[names.length];
            for (int i = 0; i < rows.size(); i++) {
                final int at = i;
                acts[i] = new Runnable() {
                    @Override public void run() {
                        Pl.add(MainActivity.this, rows.get(at).id, Pl.trackId(it));
                        toast("اتضاف لـ" + rows.get(at).name);
                    }
                };
            }
            acts[rows.size()] = new Runnable() {
                @Override public void run() { newPlaylist(it); }
            };
            sheet("ضيف لقائمة", names, acts);
        } catch (Throwable t) { showFatal(t); }
    }

    private void newPlaylist(final Lib.Item pending) {
        try {
            sheetInput("قائمة جديدة", "مثلاً: قرآن الفجر", "أنشئ", new OnText() {
                @Override public void run(String text) {
                    String name = text == null || text.isEmpty() ? "قائمة" : text;
                    Pl.Row r = Pl.create(MainActivity.this, name);
                    if (pending != null) Pl.add(MainActivity.this, r.id, Pl.trackId(pending));
                    toast(pending == null ? "اتعملت " + name : "اتضاف لـ" + name);
                    showPlaylists();
                }
            });
        } catch (Throwable t) { showFatal(t); }
    }

    private void confirmDeletePlaylist(final Pl.Row r) {
        try {
            sheetConfirm("تحذف \"" + r.name + "\"؟", "القائمة بس، الملفات هتفضل في المكتبة.", "احذف", new Runnable() {
                @Override public void run() {
                    Pl.remove(MainActivity.this, r.id);
                    showPlaylists();
                }
            });
        } catch (Throwable t) { showFatal(t); }
    }

    /* ---------- قائمة الانتظار + مؤقت النوم + السرعة ---------- */
    private void showQueue() {
        try {
            screen = 3;
            LinearLayout box = screenShell("قائمة الانتظار", false);
            final List<Lib.Item> q = new ArrayList<>(lastQueue);

            LinearLayout tools = new LinearLayout(this);
            tools.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.setMargins(dp(12), dp(10), dp(12), dp(6));

            Button sleep = new Button(this);
            long left = Playback.sleepRemaining();
            sleep.setText(left > 0 ? "مؤقت النوم · " + Math.max(1, Math.round(left / 60000.0)) + " د" : "مؤقت النوم");
            sleep.setAllCaps(false);
            sleep.setTextColor(Color.WHITE);
            sleep.setBackgroundColor(GREEN2);
            sleep.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { sleepDialog(); }
            });
            tools.addView(sleep, new LinearLayout.LayoutParams(0, dp(42), 1f));

            Button spd = new Button(this);
            spd.setText("السرعة · " + speedLabel(Playback.currentSpeed()));
            spd.setAllCaps(false);
            spd.setTextColor(Color.WHITE);
            spd.setBackgroundColor(GREEN2);
            spd.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { speedDialog(true); }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            slp.leftMargin = dp(8);
            tools.addView(spd, slp);
            box.addView(tools, tp);

            TextView now = new TextView(this);
            Lib.Item cur = Playback.current();
            now.setText(cur == null ? "مفيش حاجة شغالة دلوقتي" : "بيتشغل دلوقتي: " + cur.title);
            now.setTextSize(13);
            now.setTextColor(GREEN2);
            now.setPadding(dp(16), 0, dp(16), dp(6));
            box.addView(now);

            if (q.isEmpty()) {
                TextView none = new TextView(this);
                none.setText("شغّل أي مقطع من المكتبة أو من قائمة، وهتلاقي ترتيب التشغيل هنا.");
                none.setTextSize(15);
                none.setTextColor(GREEN2);
                none.setPadding(dp(20), dp(20), dp(20), dp(20));
                box.addView(none);
                swap(box);
                return;
            }

            ListView lv = new ListView(this);
            lv.setDividerHeight(0);
            lv.setBackgroundColor(CREAM);
            final List<Lib.Item> data = q;
            lv.setAdapter(new BaseAdapter() {
                @Override public int getCount() { return data.size(); }
                @Override public Object getItem(int i) { return data.get(i); }
                @Override public long getItemId(int i) { return data.get(i).id; }
                @Override public View getView(int pos, View v, ViewGroup parent) {
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(dp(16), dp(12), dp(16), dp(12));
                    GradientDrawable bg = new GradientDrawable();
                    Lib.Item it = data.get(pos);
                    boolean isCur = Playback.current() == it;
                    bg.setColor(isCur ? GOLD : Color.WHITE);
                    bg.setCornerRadius(dp(14));
                    row.setBackground(bg);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(dp(12), dp(4), dp(12), dp(4));
                    row.setLayoutParams(lp);

                    TextView t = new TextView(MainActivity.this);
                    t.setText((pos + 1) + ". " + it.title);
                    t.setTextSize(15);
                    t.setTextColor(0xFF1E2A1B);
                    row.addView(t);

                    TextView m = new TextView(MainActivity.this);
                    m.setText(it.folder + " · " + it.ext.toUpperCase());
                    m.setTextSize(12);
                    m.setTextColor(GREEN2);
                    row.addView(m);
                    return row;
                }
            });
            lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { play(data, pos); }
            });
            lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
                @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                    queueMenu(pos);
                    return true;
                }
            });
            box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            Button clear = new Button(this);
            clear.setText("تفريغ قائمة الانتظار");
            clear.setAllCaps(false);
            clear.setTextColor(GREEN);
            clear.setBackgroundColor(CARD);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    lastQueue.clear();
                    Playback.stop(MainActivity.this);
                    showQueue();
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            clp.setMargins(dp(14), dp(6), dp(14), dp(12));
            box.addView(clear, clp);
            swap(box);
        } catch (Throwable t) { showFatal(t); }
    }

    private void queueMenu(final int pos) {
        try {
            final List<Lib.Item> q = new ArrayList<>(lastQueue);
            if (pos < 0 || pos >= q.size()) return;
            final String[] opts = {"قدّم للأعلى", "أخّر لأسفل", "احذف من قائمة الانتظار"};
            new AlertDialog.Builder(this)
                    .setTitle(q.get(pos).title)
                    .setItems(opts, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            Lib.Item cur = Playback.current();
                            long at = Playback.position();
                            boolean wasPlaying = Playback.isPlaying();
                            if (w == 0) {
                                if (pos == 0) return;
                                java.util.Collections.swap(q, pos, pos - 1);
                            } else if (w == 1) {
                                if (pos >= q.size() - 1) return;
                                java.util.Collections.swap(q, pos, pos + 1);
                            } else if (w == 2) {
                                q.remove(pos);
                            }
                            lastQueue.clear();
                            lastQueue.addAll(q);
                            if (q.isEmpty()) {
                                Playback.stop(MainActivity.this);
                                showQueue();
                                return;
                            }
                            int idx = 0;
                            if (cur != null) {
                                int k = q.indexOf(cur);
                                idx = k >= 0 ? k : 0;
                            }
                            play(q, idx);
                            final long resumeAt = at;
                            final boolean playing = wasPlaying;
                            uiH.postDelayed(new Runnable() {
                                @Override public void run() {
                                    if (resumeAt > 1000) Playback.seek(MainActivity.this, resumeAt);
                                    if (!playing) Playback.pause(MainActivity.this);
                                }
                            }, 900);
                            showQueue();
                        }
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
        } catch (Throwable t) { showFatal(t); }
    }

    private String metaOf(Lib.Item it) {
        String kind = it.video ? "فيديو" : "صوت";
        String ext = it.ext == null || it.ext.isEmpty() ? "" : " · " + it.ext.toUpperCase();
        String folder = it.folder == null || it.folder.isEmpty() ? "" : " · " + it.folder;
        return kind + ext + folder;
    }

    private void itemMenu(final Lib.Item it) {
        try {
            final String id = Pl.trackId(it);
            final boolean fav = Mem.isFav(this, id);
            final String[] opts = {
                    fav ? "شيل من المفضلة" : "ضيف للمفضلة",
                    "ضيف لقائمة تشغيل",
                    "ضيف لقائمة الانتظار",
                    "شغّل دلوقتي"
            };
            Runnable[] acts = new Runnable[]{
                    new Runnable() {
                        @Override public void run() {
                            Mem.toggleFav(MainActivity.this, id);
                            filter(libSearch == null ? "" : libSearch.getText().toString());
                            toast(fav ? "اتشال من المفضلة" : "اتضاف للمفضلة");
                        }
                    },
                    new Runnable() {
                        @Override public void run() { addToPlaylist(it); }
                    },
                    new Runnable() {
                        @Override public void run() {
                            lastQueue.add(it);
                            toast("اتضاف لقائمة الانتظار");
                        }
                    },
                    new Runnable() {
                        @Override public void run() {
                            play(new ArrayList<Lib.Item>(shown), shown.indexOf(it));
                        }
                    }
            };
            sheet(it.title, opts, acts);
        } catch (Throwable t) { showFatal(t); }
    }

    /* ---------- المفضلة ---------- */
    private void showFavorites() {
        try {
            screen = 2;
            List<Lib.Item> items = new ArrayList<>();
            for (Lib.Item it : all) {
                if (Mem.isFav(this, Pl.trackId(it))) items.add(it);
            }
            showItemList("المفضلة", items, "مفيش مفضلة لسه — اضغط مطوّل على أي مقطع واختار «ضيف للمفضلة».");
        } catch (Throwable t) { showFatal(t); }
    }

    /** شاشة قائمة مقاطع بسيطة (مفضلة/آخر ما شغّلت). */
    private void showItemList(String title, final List<Lib.Item> items, String emptyMsg) {
        LinearLayout box = screenShell(title, false);
        if (items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(emptyMsg);
            none.setTextSize(15);
            none.setTextColor(GREEN2);
            none.setPadding(dp(20), dp(24), dp(20), dp(24));
            box.addView(none);
            swap(box);
            return;
        }
        ListView lv = new ListView(this);
        lv.setDividerHeight(0);
        lv.setBackgroundColor(CREAM);
        final List<Lib.Item> data = items;
        lv.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return data.size(); }
            @Override public Object getItem(int i) { return data.get(i); }
            @Override public long getItemId(int i) { return data.get(i).id; }
            @Override public View getView(int pos, View v, ViewGroup parent) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(16), dp(12), dp(16), dp(12));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.WHITE);
                bg.setCornerRadius(dp(14));
                row.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(dp(12), dp(4), dp(12), dp(4));
                row.setLayoutParams(lp);
                Lib.Item it = data.get(pos);
                TextView t = new TextView(MainActivity.this);
                t.setText(it.title);
                t.setTextSize(15);
                t.setTextColor(0xFF1E2A1B);
                row.addView(t);
                TextView m = new TextView(MainActivity.this);
                m.setText(metaOf(it));
                m.setTextSize(12);
                m.setTextColor(GREEN2);
                row.addView(m);
                return row;
            }
        });
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { play(data, pos); }
        });
        lv.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                itemMenu(data.get(pos));
                return true;
            }
        });
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        swap(box);
    }

    /* ---------- كمّل من حيث وقفت ---------- */
    private void refreshResume() {
        try {
            Lib.Item last = null;
            String lastId = Mem.last(this);
            if (lastId != null) {
                for (Lib.Item it : all) {
                    if (Pl.trackId(it).equals(lastId)) { last = it; break; }
                }
            }
            if (last == null) {
                resumeCard.setVisibility(View.GONE);
                return;
            }
            long pos = Mem.pos(this, lastId);
            resumeTitle.setText("كمّل من حيث وقفت · " + last.title);
            String at = pos > 3000 ? "من " + (pos / 60000) + ":" + String.format(Locale.US, "%02d", (pos / 1000) % 60) : "من الأول";
            resumeMeta.setText(metaOf(last) + " · " + at);
            resumeCard.setVisibility(View.VISIBLE);
        } catch (Throwable t) {
            Log.w("resume card: " + t);
        }
    }

    private void resumeLast() {
        try {
            String lastId = Mem.last(this);
            if (lastId == null) return;
            for (int i = 0; i < all.size(); i++) {
                if (Pl.trackId(all.get(i)).equals(lastId)) {
                    List<Lib.Item> q = new ArrayList<>(all);
                    play(q, i);
                    return;
                }
            }
        } catch (Throwable t) { showFatal(t); }
    }

    private String speedLabel(float s) {
        if (Math.abs(s - 1f) < 0.01f) return "عادي";
        String v = String.valueOf(s);
        if (v.endsWith(".0")) v = v.substring(0, v.length() - 2);
        return v + "×";
    }

    private void sleepDialog() {
        try {
            final String[] labels = {"٥ دقايق", "١٠ دقايق", "١٥ دقيقة", "٣٠ دقيقة", "٤٥ دقيقة", "ساعة", "إلغاء المؤقت"};
            final long[] mins = {5, 10, 15, 30, 45, 60, 0};
            Runnable[] acts = new Runnable[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final long m = mins[i];
                acts[i] = new Runnable() {
                    @Override public void run() {
                        Playback.sleepIn(MainActivity.this, m * 60000L);
                        toast(m == 0 ? "اتلغى المؤقت" : "هيوقف بعد " + m + " دقيقة");
                        showQueue();
                    }
                };
            }
            sheet("مؤقت النوم", labels, acts);
        } catch (Throwable t) { showFatal(t); }
    }

    private void speedDialog(final boolean back) {
        try {
            final float[] speeds = {0.75f, 1f, 1.25f, 1.5f, 2f};
            final String[] labels = {"أبطأ ٠٫٧٥×", "عادي ١×", "أسرع ١٫٢٥×", "أسرع ١٫٥×", "ضعف ٢×"};
            Runnable[] acts = new Runnable[labels.length];
            for (int i = 0; i < labels.length; i++) {
                final float sp = speeds[i];
                acts[i] = new Runnable() {
                    @Override public void run() {
                        Playback.speed(MainActivity.this, sp);
                        toast("السرعة " + speedLabel(sp));
                        if (back) showQueue();
                        else if (vspd != null) vspd.setText("السرعة · " + speedLabel(sp));
                    }
                };
            }
            sheet("سرعة التشغيل", labels, acts);
        } catch (Throwable t) { showFatal(t); }
    }

    /** مخزن صغير: المفضلة، آخر مقطع شغّلته، وموضع التوقف. */
    static final class Mem {
        private static final String FAVS = "favs";
        private static final String RECENT = "recent";
        private static final String POS = "pos";

        private Mem() { }

        private static android.content.SharedPreferences sp(Context c) {
            return c.getSharedPreferences("watr_native", Context.MODE_PRIVATE);
        }

        static List<String> list(Context c, String key) {
            List<String> out = new ArrayList<String>();
            try {
                String raw = sp(c).getString(key, null);
                if (raw == null || raw.isEmpty()) return out;
                JSONArray a = new JSONArray(raw);
                for (int i = 0; i < a.length(); i++) {
                    String x = a.optString(i, null);
                    if (x != null && !x.isEmpty()) out.add(x);
                }
            } catch (Throwable t) {
                Log.w("mem read " + key + ": " + t);
            }
            return out;
        }

        static void save(Context c, String key, List<String> v) {
            try {
                JSONArray a = new JSONArray();
                for (String x : v) a.put(x);
                sp(c).edit().putString(key, a.toString()).apply();
            } catch (Throwable t) {
                Log.w("mem save " + key + ": " + t);
            }
        }

        static boolean isFav(Context c, String id) {
            return list(c, FAVS).contains(id);
        }

        static void toggleFav(Context c, String id) {
            List<String> v = list(c, FAVS);
            if (v.contains(id)) v.remove(id); else v.add(0, id);
            save(c, FAVS, v);
        }

        static String last(Context c) {
            List<String> r = list(c, RECENT);
            return r.isEmpty() ? null : r.get(0);
        }

        static void touch(Context c, String id) {
            List<String> r = list(c, RECENT);
            r.remove(id);
            r.add(0, id);
            while (r.size() > 30) r.remove(r.size() - 1);
            save(c, RECENT, r);
        }

        static long pos(Context c, String id) {
            try {
                String raw = sp(c).getString(POS, null);
                if (raw == null || raw.isEmpty()) return 0;
                return new JSONObject(raw).optLong(id, 0);
            } catch (Throwable t) {
                return 0;
            }
        }

        static void savePos(Context c, String id, long ms) {
            try {
                String raw = sp(c).getString(POS, null);
                JSONObject o = raw == null || raw.isEmpty() ? new JSONObject() : new JSONObject(raw);
                o.put(id, ms);
                sp(c).edit().putString(POS, o.toString()).apply();
            } catch (Throwable t) {
                Log.w("mem pos: " + t);
            }
        }
    }

    /**
     * قوائم التشغيل: بتتحفظ في مخزن التطبيق (watr_native)، وأول مرة بتتنقل
     * القوائم اللي كانت في 1.0.10 من بيانات النسخة القديمة.
     */
    static final class Pl {
        static class Row {
            String id = "";
            String name = "";
            final List<String> ids = new ArrayList<String>();
        }

        private static final String KEY = "user_playlists";
        private static final String FLAG = "pl_migrated";

        private Pl() { }

        static String trackId(Lib.Item it) {
            return "m" + it.id + (it.video ? "v" : "a");
        }

        static List<Row> all(Context c) {
            migrate(c);
            List<Row> out = new ArrayList<Row>();
            try {
                android.content.SharedPreferences np = c.getSharedPreferences("watr_native", Context.MODE_PRIVATE);
                String s = np.getString(KEY, null);
                if (s == null || s.isEmpty()) return out;
                JSONArray arr = new JSONArray(s);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject p = arr.optJSONObject(i);
                    if (p == null) continue;
                    Row r = new Row();
                    r.id = p.optString("id", "pl" + i);
                    r.name = p.optString("name", "قائمة");
                    JSONArray ids = p.optJSONArray("ids");
                    if (ids != null) {
                        for (int j = 0; j < ids.length(); j++) {
                            String x = ids.optString(j, null);
                            if (x != null && !x.isEmpty()) r.ids.add(x);
                        }
                    }
                    out.add(r);
                }
            } catch (Throwable t) {
                Log.w("pl read: " + t);
            }
            return out;
        }

        static void save(Context c, List<Row> rows) {
            try {
                JSONArray arr = new JSONArray();
                for (Row r : rows) {
                    JSONObject o = new JSONObject();
                    o.put("id", r.id);
                    o.put("name", r.name);
                    JSONArray ids = new JSONArray();
                    for (String x : r.ids) ids.put(x);
                    o.put("ids", ids);
                    arr.put(o);
                }
                c.getSharedPreferences("watr_native", Context.MODE_PRIVATE).edit()
                        .putString(KEY, arr.toString()).apply();
            } catch (Throwable t) {
                Log.w("pl save: " + t);
            }
        }

        static Row create(Context c, String name) {
            List<Row> rows = all(c);
            Row r = new Row();
            r.id = "pl" + System.currentTimeMillis();
            r.name = name;
            rows.add(r);
            save(c, rows);
            return r;
        }

        static void add(Context c, String plId, String trackId) {
            List<Row> rows = all(c);
            for (Row r : rows) {
                if (!r.id.equals(plId)) continue;
                if (!r.ids.contains(trackId)) r.ids.add(trackId);
                break;
            }
            save(c, rows);
        }

        static void remove(Context c, String plId) {
            List<Row> rows = all(c);
            List<Row> keep = new ArrayList<Row>();
            for (Row r : rows) if (!r.id.equals(plId)) keep.add(r);
            save(c, keep);
        }

        /** نقل قوائم 1.0.10 لمخزن التطبيق أول مرة (الأصل سايبه زي ما هو). */
        private static void migrate(Context c) {
            try {
                android.content.SharedPreferences np = c.getSharedPreferences("watr_native", Context.MODE_PRIVATE);
                if (np.getBoolean(FLAG, false)) return;
                List<Row> legacy = legacyRows(c);
                if (!legacy.isEmpty()) save(c, legacy);
                np.edit().putBoolean(FLAG, true).apply();
            } catch (Throwable t) {
                Log.w("pl migrate: " + t);
            }
        }

        private static List<Row> legacyRows(Context c) {
            List<Row> out = new ArrayList<Row>();
            try {
                android.content.SharedPreferences np = c.getSharedPreferences("watr_native", Context.MODE_PRIVATE);
                String ui = np.getString("legacy_ui", null);
                if (ui == null || ui.isEmpty()) return out;
                JSONArray arr = new JSONObject(ui).optJSONArray("playlists");
                if (arr == null) return out;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject p = arr.optJSONObject(i);
                    if (p == null) continue;
                    Row r = new Row();
                    r.id = p.optString("id", "pl" + i);
                    r.name = p.optString("name", "قائمة");
                    JSONArray ids = p.optJSONArray("ids");
                    if (ids != null) {
                        for (int j = 0; j < ids.length(); j++) {
                            String x = ids.optString(j, null);
                            if (x != null && !x.isEmpty()) r.ids.add(x);
                        }
                    }
                    out.add(r);
                }
            } catch (Throwable t) {
                Log.w("pl legacy: " + t);
            }
            return out;
        }

        /** بيحوّل معرفات المقاطع (m<id>a / m<id>v) لعناصر مكتبة حقيقية. */
        static List<Lib.Item> resolve(Context c, Row r) {
            List<Lib.Item> out = new ArrayList<Lib.Item>();
            for (String sid : r.ids) {
                try {
                    if (sid == null || sid.length() < 3) continue;
                    if (sid.charAt(0) != 'm') continue;
                    boolean video = sid.endsWith("v");
                    long id = Long.parseLong(sid.substring(1, sid.length() - 1));
                    Lib.Item it = one(c, id, video);
                    if (it != null) out.add(it);
                } catch (Throwable t) {
                    Log.w("pl resolve: " + t);
                }
            }
            return out;
        }

        private static Lib.Item one(Context c, long id, boolean video) {
            Uri base = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            Uri uri = ContentUris.withAppendedId(base, id);
            Cursor cur = null;
            try {
                cur = c.getContentResolver().query(uri, new String[]{
                        MediaStore.MediaColumns.TITLE,
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        MediaStore.MediaColumns.MIME_TYPE,
                        MediaStore.MediaColumns.SIZE,
                        MediaStore.MediaColumns.DATA
                }, null, null, null);
                if (cur == null || !cur.moveToFirst()) return null;
                Lib.Item it = new Lib.Item();
                it.id = id;
                it.video = video;
                it.uri = uri;
                it.title = cur.getString(0);
                String name = cur.getString(1);
                if (name == null) name = "";
                it.mime = cur.getString(2) == null ? "" : cur.getString(2);
                it.size = cur.getLong(3);
                int dot = name.lastIndexOf('.');
                it.ext = dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
                if (it.title == null || it.title.isEmpty()) it.title = dot > 0 ? name.substring(0, dot) : name;
                String path = cur.getString(4);
                if (path != null) {
                    int s1 = path.lastIndexOf('/');
                    int s2 = s1 > 0 ? path.lastIndexOf('/', s1 - 1) : -1;
                    it.folder = s2 >= 0 ? path.substring(s2 + 1, s1) : "";
                }
                it.title = Lib.prettyTitle(it.title, video, it.added);
                return it;
            } catch (Throwable t) {
                return null;
            } finally {
                if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
            }
        }
    }
}
