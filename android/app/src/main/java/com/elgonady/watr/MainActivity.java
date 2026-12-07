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
    private Button vtoggle;
    private boolean dragging;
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

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.bg());
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Ui.green());
        header.setPadding(dp(16), dp(14), dp(16), dp(12));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.END);
        hdTitle = Ui.label(this, "وتر", 24, Color.WHITE, true);
        hdTitle.setGravity(Gravity.END);
        hdSub = Ui.label(this, "مشغل الصوت والفيديو", 12, Ui.gold(), false);
        hdSub.setGravity(Gravity.END);
        titles.addView(hdTitle);
        titles.addView(hdSub);
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        header.addView(iconBtn(Ui.Ico.SEARCH, new View.OnClickListener() {
            @Override public void onClick(View v) { setTab(1); if (libSearch != null) libSearch.requestFocus(); }
        }));
        header.addView(iconBtn(Ui.Ico.DOTS, new View.OnClickListener() {
            @Override public void onClick(View v) { headerMenu(); }
        }));
        root.addView(header);

        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackgroundColor(Ui.bg());
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(Ui.navBg());
        navBar.setPadding(dp(4), dp(6), dp(4), dp(8));
        navBar.addView(navItem(Ui.Ico.HOME, "الرئيسية", 0));
        navBar.addView(navItem(Ui.Ico.GRID, "المكتبة", 1));
        navBar.addView(navItem(Ui.Ico.LIST, "قوائم التشغيل", 2));
        navBar.addView(navItem(Ui.Ico.GEAR, "الإعدادات", 3));
        root.addView(navBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        wrap = new android.widget.FrameLayout(this);
        wrap.addView(root, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(wrap);
        homeRoot = root;
        setTab(0);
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

    private View iconBtn(int kind, View.OnClickListener l) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER);
        Ui.Ico ico = new Ui.Ico(this, kind, Color.WHITE);
        b.addView(ico, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(42), dp(42));
        lp.leftMargin = dp(6);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private View navItem(int kind, String label, final int idx) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        Ui.Ico ico = new Ui.Ico(this, kind, idx == 0 ? Ui.green2() : Ui.sub());
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(22), dp(22));
        b.addView(ico, ip);
        TextView t = Ui.label(this, label, 11, idx == 0 ? Ui.green2() : Ui.sub(), idx == 0);
        t.setGravity(Gravity.CENTER);
        b.addView(t);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { setTab(idx); }
        });
        navItems.add(new Object[]{ico, t});
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        b.setLayoutParams(lp);
        return b;
    }

    private void setTab(int t) {
        try {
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
                Ui.Ico ico = (Ui.Ico) navItems.get(i)[0];
                TextView lab = (TextView) navItems.get(i)[1];
                boolean on = i == t;
                ico.tint(on ? Ui.green2() : Ui.sub());
                lab.setTextColor(on ? Ui.green2() : Ui.sub());
                lab.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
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
            box.addView(Ui.empty(this, "مكتبتك فاضية",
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
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(10);
        col.setLayoutParams(lp);
        col.addView(Ui.coverFor(this, it, 96));
        TextView t = Ui.label(this, it.title, 13, Ui.text(), true);
        t.setMaxWidth(dp(96));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        TextView a = Ui.label(this, it.artist == null || it.artist.isEmpty() ? it.folder : it.artist, 11, Ui.sub(), false);
        a.setMaxWidth(dp(96));
        a.setSingleLine(true);
        a.setEllipsize(android.text.TextUtils.TruncateAt.END);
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

    /** صف المقطع الموحّد: غلاف حقيقي + اسم + وصف + مدة + شارة فيديو. */
    private View rowView(final Lib.Item it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.round(this, Ui.card(), 16));
        Ui.shadow(this, row, 1.5f);
        row.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(4), dp(16), dp(4));
        row.setLayoutParams(lp);

        row.addView(Ui.coverFor(this, it, 58));

        boolean cur = isCurrent(it);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END);
        TextView t = Ui.label(this,
                (Mem.isFav(this, Pl.trackId(it)) ? "★ " : "") + it.title,
                15, cur ? Ui.green2() : Ui.text(), true);
        t.setGravity(Gravity.END);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView m = Ui.label(this, cur ? "شغّال دلوقتي" : metaOf(it), 11,
                cur ? Ui.green2() : Ui.sub(), false);
        m.setGravity(Gravity.END);
        m.setSingleLine(true);
        m.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t);
        col.addView(m);
        if (cur) col.addView(progressLine(it));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.rightMargin = dp(10);
        clp.leftMargin = dp(10);
        row.addView(col, clp);

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER);
        TextView dur = Ui.label(this, fmtDur(it.dur), 12, Ui.sub(), false);
        dur.setGravity(Gravity.CENTER);
        side.addView(dur);
        if (it.video) {
            TextView badge = Ui.label(this, "فيديو", 10, Ui.green2(), true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(Ui.round(this, Ui.chip(), 8));
            badge.setPadding(dp(6), dp(2), dp(6), dp(2));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.topMargin = dp(4);
            side.addView(badge, bp);
        }
        row.addView(side, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                List<Lib.Item> q = new ArrayList<>(all);
                int at = q.indexOf(it);
                play(q, at < 0 ? 0 : at);
            }
        });
        row.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { itemMenu(it); return true; }
        });
        return row;
    }

    private View sectionHeader(String title, String link, final Runnable action) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(18), dp(16), dp(18), dp(6));
        TextView t = Ui.label(this, title, 16, Ui.text(), true);
        h.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (link != null) {
            TextView l = Ui.label(this, link, 12, Ui.sub(), false);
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
        libSearch.setTextSize(14);
        libSearch.setTextColor(Ui.text());
        libSearch.setHintTextColor(Ui.sub());
        libSearch.setBackground(Ui.round(this, Ui.card(), 14));
        libSearch.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        sp.setMargins(dp(14), dp(10), dp(14), dp(6));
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
        chips.setPadding(dp(14), 0, dp(14), 4);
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
        TextView t = Ui.label(this, text, 12, on ? Color.WHITE : Ui.sub(), on);
        t.setBackground(Ui.round(this, on ? Ui.green2() : Ui.chip(), 14));
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { action.run(); }
        });
        return t;
    }

    private String sortName() {
        String[] names = {"الاسم", "التاريخ", "الحجم", "المدة"};
        return names[Math.max(0, Math.min(3, sortMode))];
    }

    private void sortDialog() {
        final String[] names = {"الاسم", "التاريخ (الأحدث)", "الحجم", "المدة"};
        new AlertDialog.Builder(this)
                .setTitle("الترتيب")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        sortMode = w;
                        prefs().edit().putInt("sort", w).apply();
                        setTab(1);
                    }
                })
                .show();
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
            box.addView(Ui.empty(this, "مفيش قوائم تشغيل لسه",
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
        sc.setBackgroundColor(Ui.bg());
        setBox = new LinearLayout(this);
        setBox.setOrientation(LinearLayout.VERTICAL);
        setBox.setPadding(0, dp(8), 0, dp(20));
        sc.addView(setBox);

        setBox.addView(settingRow("المظهر", themeName(), new Runnable() {
            @Override public void run() { themeDialog(); }
        }));
        setBox.addView(settingRow("الأرقام", "arabic".equals(prefs().getString("digits", "western")) ? "٠١٢٣" : "0123", new Runnable() {
            @Override public void run() { digitsDialog(); }
        }));
        setBox.addView(settingRow("السرعة الافتراضية", speedLabel(prefs().getFloat("defspeed", 1f)), new Runnable() {
            @Override public void run() { defSpeedDialog(); }
        }));
        setBox.addView(settingRow("الفرز الافتراضي", sortName(), new Runnable() {
            @Override public void run() { sortDialog(); }
        }));
        setBox.addView(settingRow("تحديث المكتبة", "يدوّر على ملفات جديدة", new Runnable() {
            @Override public void run() { loadLibrary(); toast("بيدوّر على ملفات..."); }
        }));
        setBox.addView(settingRow("الأذونات", "الصوت والفيديو والإشعارات", new Runnable() {
            @Override public void run() { askPermissions(); }
        }));
        setBox.addView(settingRow("آخر خطأ", Crash.read(this).trim().isEmpty() ? "مفيش أخطاء محفوظة" : "في خطأ محفوظ — اضغط للعرض", new Runnable() {
            @Override public void run() {
                String t = Crash.read(MainActivity.this);
                if (t == null || t.trim().isEmpty()) { toast("مفيش أخطاء محفوظة"); return; }
                showCrash(t);
            }
        }));
        setBox.addView(settingRow("الإصدار", versionName(), null));
        return sc;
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
        new AlertDialog.Builder(this)
                .setTitle("السرعة الافتراضية")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs().edit().putFloat("defspeed", speeds[w]).apply();
                        Playback.speed(MainActivity.this, speeds[w]);
                        setTab(3);
                    }
                })
                .show();
    }

    private void headerMenu() {
        final String[] opts = {"المفضلة", "قائمة الانتظار", "تحديث المكتبة", "تحديث التطبيق"};
        new AlertDialog.Builder(this)
                .setItems(opts, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) { favOnly = true; setTab(1); }
                        else if (w == 1) showQueue();
                        else if (w == 2) { loadLibrary(); toast("بيدوّر على ملفات..."); }
                        else checkUpdate();
                    }
                })
                .show();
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

    private void showVideo(final List<Lib.Item> q, final int idx) {
        try {
            if (q == null || q.isEmpty()) {
                toast("مفيش مقاطع تتشغّل");
                return;
            }
            final int at = Math.max(0, Math.min(idx, q.size() - 1));
            final Lib.Item item = q.get(at);
            if (q.get(at) == null || q.get(at).uri == null) {
                toast("الملف ده مش مقروء — اتأكد من إذن الملفات");
                return;
            }
            hideVideo();
            android.widget.FrameLayout box = new android.widget.FrameLayout(this);
            box.setBackgroundColor(Color.BLACK);
            surface = new android.view.SurfaceView(this);
            box.addView(surface, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            final TextView err = new TextView(this);
            err.setTextColor(Color.WHITE);
            err.setBackgroundColor(0xFF8A1F1F);
            err.setTextSize(14);
            err.setPadding(dp(20), dp(16), dp(20), dp(16));
            err.setVisibility(View.GONE);
            android.widget.FrameLayout.LayoutParams ep = new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
            ep.setMargins(dp(20), 0, dp(20), 0);
            box.addView(err, ep);
            LinearLayout top = new LinearLayout(this);
            top.setPadding(dp(20), dp(20), dp(20), dp(20));
            TextView t = new TextView(this);
            t.setText(q.get(at).title);
            t.setTextColor(Color.WHITE);
            t.setTextSize(16);
            top.addView(t);
            Button close = new Button(this);
            close.setText("إغلاق");
            close.setAllCaps(false);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { hideVideo(); }
            });
            top.addView(close);
            box.addView(top, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
            LinearLayout bottom = new LinearLayout(this);
            bottom.setOrientation(LinearLayout.VERTICAL);
            bottom.setBackgroundColor(0xCC000000);
            bottom.setPadding(dp(20), dp(12), dp(20), dp(20));
            vbar = new android.widget.SeekBar(this);
            bottom.addView(vbar);
            LinearLayout vrow = new LinearLayout(this);
            vrow.setOrientation(LinearLayout.HORIZONTAL);
            vrow.setGravity(Gravity.CENTER);

            vtoggle = new Button(this);
            vtoggle.setText("إيقاف");
            vtoggle.setAllCaps(false);
            vrow.addView(vtoggle, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            vspd = new Button(this);
            vspd.setText("السرعة · " + speedLabel(Playback.currentSpeed()));
            vspd.setAllCaps(false);
            vspd.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { speedDialog(false); }
            });
            LinearLayout.LayoutParams vsp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vsp.leftMargin = dp(10);
            vrow.addView(vspd, vsp);
            bottom.addView(vrow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            box.addView(bottom, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
            vbar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(android.widget.SeekBar s, int p, boolean fromUser) { }
                @Override public void onStartTrackingTouch(android.widget.SeekBar s) { dragging = true; }
                @Override public void onStopTrackingTouch(android.widget.SeekBar s) {
                    dragging = false;
                    Playback.seek(MainActivity.this, (long) (s.getProgress() / 1000.0 * Math.max(1, vdur)));
                }
            });
            vtoggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { Playback.playPause(MainActivity.this); }
            });
            Button external = new Button(this);
            external.setText("افتح بمشغل النظام");
            external.setAllCaps(false);
            external.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { openExternal(item); }
            });
            bottom.addView(external);

            Playback.setListener(new Playback.Listener() {
                @Override public void onTrack(int i, Lib.Item item) { }
                @Override public void onState(boolean playing, long pos, long dur) {
                    vdur = dur;
                    if (vtoggle != null) vtoggle.setText(playing ? "إيقاف" : "تشغيل");
                    if (!dragging && dur > 0 && vbar != null) vbar.setProgress((int) (pos * 1000 / dur));
                }
                @Override public void onError(final String message) {
                    try {
                        Crash.note(MainActivity.this, "فيديو: " + message);
                        err.setText(message + "\n\n(اضغط هنا عشان تنسخ الخطأ)\nأو جرّب مشغل النظام من الزرار تحت");
                        err.setVisibility(View.VISIBLE);
                        err.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                Crash.copy(MainActivity.this, message);
                                toast("اتنسخ");
                            }
                        });
                    } catch (Throwable ignored) { }
                }
            });
            wrap.addView(box, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            videoBox = box;
            Playback.setQueue(this, q, at);
            Playback.attachSurface(surface);
        } catch (Throwable t) {
            Crash.save(this, t, Thread.currentThread());
            Crash.note(this, "فتح فيديو فشل: " + t);
            toast("مش قادر أفتح الفيديو — التفاصيل في سجل الأخطاء");
            hideVideo();
        }
    }

    /** مخرج أخير: لو مشغل وتر مش قادر، افتح الملف بمشغل الجهاز. */
    private void openExternal(Lib.Item it) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(it.uri, it.mime == null || it.mime.isEmpty() ? "video/*" : it.mime);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(i);
        } catch (Throwable t) {
            toast("مفيش مشغل تاني على الجهاز");
        }
    }

    private void hideVideo() {
        try {
            Playback.detachSurface();
            Playback.stop(this);
            if (videoBox != null && wrap != null) wrap.removeView(videoBox);
        } catch (Throwable ignored) { }
        videoBox = null;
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
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(CREAM);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(GREEN);
        header.setPadding(dp(14), dp(14), dp(14), dp(14));

        Button back = new Button(this);
        back.setText("رجوع");
        back.setAllCaps(false);
        back.setTextColor(Color.WHITE);
        back.setBackgroundColor(GREEN2);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (toPlaylists) showPlaylists(); else goHome();
            }
        });
        header.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.leftMargin = dp(12);
        header.addView(t, tp);
        box.addView(header);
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
                Intent s = new Intent(this, MediaService.class);
                s.setAction(MediaService.ACTION_PLAY_LIST);
                MediaService.setPending(q, i);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
                final long at = Mem.pos(this, Pl.trackId(it));
                if (at > 3000) {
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
            LinearLayout box = screenShell(r.name, true);

            TextView count = new TextView(this);
            count.setText(items.isEmpty()
                    ? "مفيش مقاطع متاحة من القائمة دي على الجهاز دلوقتي (" + r.ids.size() + " مقطع محفوظ)"
                    : items.size() + " مقطع جاهز للتشغيل");
            count.setTextSize(13);
            count.setTextColor(GREEN2);
            count.setPadding(dp(16), dp(10), dp(16), dp(6));
            box.addView(count);

            if (!items.isEmpty()) {
                Button playAll = new Button(this);
                playAll.setText("تشغيل الكل");
                playAll.setAllCaps(false);
                playAll.setTextColor(Color.WHITE);
                playAll.setBackgroundColor(GREEN2);
                playAll.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { play(items, 0); }
                });
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
                bp.setMargins(dp(16), 0, dp(16), dp(8));
                box.addView(playAll, bp);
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
                    m.setText(it.folder + " · " + it.ext.toUpperCase());
                    m.setTextSize(12);
                    m.setTextColor(GREEN2);
                    row.addView(m);
                    return row;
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
                    libEmptyWrap.addView(Ui.empty(this, "مكتبتك فاضية",
                            "مفيش ملفات صوت أو فيديو ظاهرة. اسمح بالوصول وحدّث المكتبة.",
                            "اسمح بالوصول", new View.OnClickListener() {
                                @Override public void onClick(View v) { askPermissions(); }
                            }));
                } else {
                    libEmptyWrap.addView(Ui.empty(this, "مفيش نتيجة للبحث",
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
            return rowView(shown.get(pos));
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
            new AlertDialog.Builder(this)
                    .setTitle("ضيف \"" + it.title + "\" لقائمة")
                    .setItems(names, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            if (which == rows.size()) { newPlaylist(it); return; }
                            Pl.add(MainActivity.this, rows.get(which).id, Pl.trackId(it));
                            toast("اتضاف لـ" + rows.get(which).name);
                        }
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
        } catch (Throwable t) { showFatal(t); }
    }

    private void newPlaylist(final Lib.Item pending) {
        try {
            final EditText in = new EditText(this);
            in.setHint("مثلاً: قرآن الفجر");
            in.setInputType(InputType.TYPE_CLASS_TEXT);
            in.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            new AlertDialog.Builder(this)
                    .setTitle("قائمة جديدة")
                    .setView(in)
                    .setPositiveButton("أنشئ", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String name = in.getText() == null ? "" : in.getText().toString().trim();
                            if (name.isEmpty()) name = "قائمة";
                            Pl.Row r = Pl.create(MainActivity.this, name);
                            if (pending != null) Pl.add(MainActivity.this, r.id, Pl.trackId(pending));
                            toast(pending == null ? "اتعملت " + name : "اتضاف لـ" + name);
                            showPlaylists();
                        }
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
        } catch (Throwable t) { showFatal(t); }
    }

    private void confirmDeletePlaylist(final Pl.Row r) {
        try {
            new AlertDialog.Builder(this)
                    .setTitle("تحذف \"" + r.name + "\"؟")
                    .setMessage("القائمة بس، الملفات هتفضل في المكتبة.")
                    .setPositiveButton("احذف", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            Pl.remove(MainActivity.this, r.id);
                            showPlaylists();
                        }
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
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
            new AlertDialog.Builder(this)
                    .setTitle(it.title)
                    .setItems(opts, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            if (w == 0) {
                                Mem.toggleFav(MainActivity.this, id);
                                filter(libSearch == null ? "" : libSearch.getText().toString());
                                toast(fav ? "اتشال من المفضلة" : "اتضاف للمفضلة");
                            } else if (w == 1) {
                                addToPlaylist(it);
                            } else if (w == 2) {
                                lastQueue.add(it);
                                toast("اتضاف لقائمة الانتظار");
                            } else {
                                play(new ArrayList<Lib.Item>(shown), shown.indexOf(it));
                            }
                        }
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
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
            new AlertDialog.Builder(this)
                    .setTitle("مؤقت النوم")
                    .setItems(labels, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            Playback.sleepIn(MainActivity.this, mins[which] * 60000L);
                            toast(mins[which] == 0 ? "اتلغى المؤقت" : "هيوقف بعد " + mins[which] + " دقيقة");
                            showQueue();
                        }
                    })
                    .setNegativeButton("رجوع", null)
                    .show();
        } catch (Throwable t) { showFatal(t); }
    }

    private void speedDialog(final boolean back) {
        try {
            final float[] speeds = {0.75f, 1f, 1.25f, 1.5f, 2f};
            final String[] labels = {"أبطأ ٠٫٧٥×", "عادي ١×", "أسرع ١٫٢٥×", "أسرع ١٫٥×", "ضعف ٢×"};
            new AlertDialog.Builder(this)
                    .setTitle("سرعة التشغيل")
                    .setItems(labels, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            Playback.speed(MainActivity.this, speeds[which]);
                            toast("السرعة " + speedLabel(speeds[which]));
                            if (back) showQueue();
                            else if (vspd != null) vspd.setText("السرعة · " + speedLabel(speeds[which]));
                        }
                    })
                    .setNegativeButton("رجوع", null)
                    .show();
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
                return it;
            } catch (Throwable t) {
                return null;
            } finally {
                if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
            }
        }
    }
}
