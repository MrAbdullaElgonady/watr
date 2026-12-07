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

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            buildUi();
        } catch (Throwable t) {
            showFatal(t);
            return;
        }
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
            hint.setText("ابعت الصورة دي وأنا أصلّحه. جرّب الزر تحت كمان مرة.");
            hint.setTextSize(14);
            hint.setTextColor(GREEN2);
            box.addView(hint);

            TextView body = new TextView(this);
            body.setText(trace);
            body.setTextSize(11);
            body.setTextIsSelectable(true);
            body.setPadding(0, dp(12), 0, dp(12));
            box.addView(body);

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

    @Override protected void onResume() {
        super.onResume();
        checkUpdate();
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CREAM);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(GREEN);
        header.setPadding(dp(18), dp(18), dp(18), dp(14));

        TextView title = new TextView(this);
        title.setText("وتر");
        title.setTextColor(Color.WHITE);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title);

        sub = new TextView(this);
        sub.setText("مشغل الصوت والفيديو");
        sub.setTextColor(GOLD);
        sub.setTextSize(13);
        header.addView(sub);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = dp(8);

        Button plBtn = new Button(this);
        plBtn.setText("قوائم التشغيل");
        plBtn.setAllCaps(false);
        plBtn.setTextColor(Color.WHITE);
        plBtn.setBackgroundColor(GREEN2);
        plBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPlaylists(); }
        });
        nav.addView(plBtn, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button favBtn = new Button(this);
        favBtn.setText("المفضلة");
        favBtn.setAllCaps(false);
        favBtn.setTextSize(12);
        favBtn.setTextColor(Color.WHITE);
        favBtn.setBackgroundColor(GREEN2);
        favBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showFavorites(); }
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        flp.leftMargin = dp(6);
        nav.addView(favBtn, flp);

        Button qBtn = new Button(this);
        qBtn.setText("قائمة الانتظار");
        qBtn.setAllCaps(false);
        qBtn.setTextColor(Color.WHITE);
        qBtn.setBackgroundColor(GREEN2);
        qBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showQueue(); }
        });
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        qlp.leftMargin = dp(8);
        nav.addView(qBtn, qlp);
        header.addView(nav, nlp);
        root.addView(header);

        banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setVisibility(View.GONE);
        banner.setBackgroundColor(0xFFD6E5BC);
        banner.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.addView(banner);

        resumeCard = new LinearLayout(this);
        resumeCard.setOrientation(LinearLayout.VERTICAL);
        resumeCard.setBackgroundColor(Color.WHITE);
        resumeCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        resumeCard.setVisibility(View.GONE);
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcp.setMargins(dp(14), dp(10), dp(14), 0);
        root.addView(resumeCard, rcp);
        resumeCard.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { resumeLast(); }
        });

        resumeTitle = new TextView(this);
        resumeTitle.setTextSize(15);
        resumeTitle.setTypeface(Typeface.DEFAULT_BOLD);
        resumeTitle.setTextColor(0xFF1E2A1B);
        resumeCard.addView(resumeTitle);

        resumeMeta = new TextView(this);
        resumeMeta.setTextSize(12);
        resumeMeta.setTextColor(GREEN2);
        resumeCard.addView(resumeMeta);

        search = new EditText(this);
        search.setHint("دوّر على ملف أو مجلد");
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        sp.setMargins(dp(14), dp(12), dp(14), dp(8));
        root.addView(search, sp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(s.toString()); }
            @Override public void afterTextChanged(Editable s) { }
        });

        list = new ListView(this);
        list.setDividerHeight(0);
        list.setBackgroundColor(CREAM);
        adapter = new Adapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        empty = new TextView(this);
        empty.setText("مكتبتك فاضية — لو عندك ملفات ومش ظاهرة، اضغط هنا واسمح بالوصول");
        empty.setTextSize(15);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(24), dp(24), dp(24), dp(24));
        empty.setVisibility(View.GONE);
        empty.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { askPermissions(); }
        });
        root.addView(empty);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) { open(shown.get(pos)); }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                itemMenu(shown.get(pos));
                return true;
            }
        });

        TextView ver = new TextView(this);
        ver.setText("وتر · الإصدار " + versionName());
        ver.setTextSize(11);
        ver.setTextColor(GREEN2);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(6), 0, dp(10));
        root.addView(ver);

        wrap = new android.widget.FrameLayout(this);
        wrap.addView(root, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(wrap);
        homeRoot = root;
    }

    private void showVideo(final List<Lib.Item> q, final int idx) {
        try {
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
            t.setText(q.get(idx).title);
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
            Playback.setListener(new Playback.Listener() {
                @Override public void onTrack(int i, Lib.Item item) { }
                @Override public void onState(boolean playing, long pos, long dur) {
                    vdur = dur;
                    if (vtoggle != null) vtoggle.setText(playing ? "إيقاف" : "تشغيل");
                    if (!dragging && dur > 0 && vbar != null) vbar.setProgress((int) (pos * 1000 / dur));
                }
                @Override public void onError(String message) {
                    err.setText(message);
                    err.setVisibility(View.VISIBLE);
                }
            });
            Playback.setQueue(this, q, idx);
            Playback.attachSurface(surface);
            wrap.addView(box, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            videoBox = box;
        } catch (Throwable t) { showFatal(t); }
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
        if (screen == 2) { showPlaylists(); return; }
        if (screen == 1 || screen == 3) { goHome(); return; }
        super.onBackPressed();
    }

    private void goHome() {
        try {
            screen = 0;
            if (wrap != null && homeRoot != null) {
                wrap.removeAllViews();
                wrap.addView(homeRoot, new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        } catch (Throwable t) { showFatal(t); }
    }

    private void swap(View v) {
        try {
            if (wrap == null) return;
            wrap.removeAllViews();
            wrap.addView(v, new android.widget.FrameLayout.LayoutParams(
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
                            filter(search.getText().toString());
                        } catch (Throwable t) { showFatal(t); }
                    }
                });
            }
        }, "watr-lib").start();
    }

    private void filter(String q) {
        String s = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Lib.Item it : all) {
            if (s.isEmpty() || it.title.toLowerCase(Locale.ROOT).contains(s)
                    || it.folder.toLowerCase(Locale.ROOT).contains(s)) shown.add(it);
        }
        adapter.notifyDataSetChanged();
        boolean none = shown.isEmpty();
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
        list.setVisibility(none ? View.GONE : View.VISIBLE);
        String base = all.isEmpty() ? "مشغل الصوت والفيديو" : all.size() + " ملف في مكتبتك";
        int pl = Legacy.playlists(MainActivity.this);
        sub.setText(pl > 0 ? base + " · " + pl + " قائمة محفوظة" : base);
        refreshResume();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return shown.get(i).id; }
        @Override public View getView(int pos, View v, ViewGroup parent) {
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(16), dp(12), dp(16), dp(12));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(dp(14));
            row.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(12), dp(4), dp(12), dp(4));
            row.setLayoutParams(lp);

            Lib.Item it = shown.get(pos);
            TextView t = new TextView(MainActivity.this);
            t.setText((Mem.isFav(MainActivity.this, Pl.trackId(it)) ? "★ " : "") + it.title);
            t.setTextSize(16);
            t.setTextColor(0xFF1E2A1B);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(t);

            TextView m = new TextView(MainActivity.this);
            m.setText(metaOf(it));
            m.setTextSize(12);
            m.setTextColor(GREEN2);
            row.addView(m);
            return row;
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
                                filter(search.getText().toString());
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
