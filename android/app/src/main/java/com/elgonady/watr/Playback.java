package com.elgonady.watr;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.exoplayer.ExoPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * مشغل واحد لكل حاجة (صوت وفيديو) فوق ExoPlayer.
 * بيفك كل الحاويات اللي ExoPlayer بيعرفها (mp4, mkv, webm, ts, flv, mp3, m4a, flac, ogg, wav…)
 * وبينادي decoder الجهاز للكودك، ولو الجهاز مش قادر يفك الكودك بيرجّع سبب واضح بالعربي.
 */
final class Playback {
    interface Listener {
        void onTrack(int index, Lib.Item item);
        void onState(boolean playing, long pos, long dur);
        void onError(String message);
        void onVideoSize(int w, int h);
    }

    private static ExoPlayer exo;
    private static List<Lib.Item> queue = new ArrayList<>();
    private static int index = -1;
    private static final java.util.concurrent.CopyOnWriteArrayList<Listener> LISTENERS =
            new java.util.concurrent.CopyOnWriteArrayList<>();
    private static Listener uiListener;
    private static android.content.Context ctxRef;
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            if (exo != null) {
                for (Listener l : LISTENERS) {
                    try { l.onState(exo.isPlaying(), exo.getCurrentPosition(), Math.max(0, exo.getDuration())); } catch (Throwable ignored) { }
                }
            }
            H.postDelayed(this, 500);
        }
    };

    private Playback() { }

    static ExoPlayer exo(Context c) {
        if (c != null) ctxRef = c.getApplicationContext();
        if (exo == null) {
            exo = new ExoPlayer.Builder(c.getApplicationContext()).build();
            exo.addListener(new androidx.media3.common.Player.Listener() {
                @Override public void onIsPlayingChanged(boolean playing) { emitState(); }
                @Override public void onPlaybackStateChanged(int state) { emitState(); }
                @Override public void onPlayerError(PlaybackException e) { fail(e); }
                @Override public void onVideoSizeChanged(androidx.media3.common.VideoSize s) {
                    if (s != null && s.width > 0 && s.height > 0) {
                        for (Listener l : LISTENERS) {
                            try { l.onVideoSize(s.width, s.height); } catch (Throwable ignored) { }
                        }
                    }
                }
                @Override public void onMediaItemTransition(MediaItem item, int reason) {
                    index = exo.getCurrentMediaItemIndex();
                    if (index >= 0 && index < queue.size()) {
                        for (Listener l : LISTENERS) {
                            try { l.onTrack(index, queue.get(index)); } catch (Throwable ignored) { }
                        }
                    }
                }
            });
            H.postDelayed(TICK, 500);
        }
        return exo;
    }

    /** مستمع واحد للواجهة: بيتبدّل مع كل شاشة، من غير ما يمسح مستمع الخدمة. */
    static void setUiListener(Listener l) {
        if (uiListener != null) LISTENERS.remove(uiListener);
        uiListener = l;
        if (l != null) LISTENERS.add(l);
    }

    /** مستمع إضافي بيفضل موجود (الخدمة الأمامية). */
    static void addListener(Listener l) {
        if (l != null && !LISTENERS.contains(l)) LISTENERS.add(l);
    }

    static void removeListener(Listener l) {
        if (l != null) LISTENERS.remove(l);
    }

    static void setListener(Listener l) {
        LISTENERS.clear();
        uiListener = null;
        if (l != null) LISTENERS.add(l);
    }

    static List<Lib.Item> queueSnapshot() { return new ArrayList<>(queue); }

    static int currentIndex() { return index; }

    static Lib.Item current() {
        return (index >= 0 && index < queue.size()) ? queue.get(index) : null;
    }

    /**
     * بيجهّز قائمة التشغيل من النوع المختار بس: لو اخترت ملف صوت، القائمة كلها صوت،
     * ولو فيديو، القائمة كلها فيديو. وبيتأكد إن العنصر اللي اخترته هو اللي بيبدأ،
     * حتى لو في القائمة عناصر ناقصة أو من نوع تاني.
     */
    static void setQueue(Context c, List<Lib.Item> items, int start) {
        if (items == null || items.isEmpty()) return;
        int at = Math.max(0, Math.min(start, items.size() - 1));
        Lib.Item anchor = items.get(at);
        if (anchor == null || anchor.uri == null) {
            for (int i = 0; i < items.size(); i++) {
                Lib.Item x = items.get(i);
                if (x != null && x.uri != null) { anchor = x; at = i; break; }
            }
        }
        if (anchor == null || anchor.uri == null) return;
        final boolean video = anchor.video;

        List<Lib.Item> q2 = new ArrayList<>();
        int newIndex = 0;
        for (int i = 0; i < items.size(); i++) {
            Lib.Item it = items.get(i);
            if (it == null || it.uri == null || it.video != video) continue;
            if (i < at) newIndex++;
            q2.add(it);
        }
        if (q2.isEmpty()) return;

        ExoPlayer p = exo(c);
        List<MediaItem> mis = new ArrayList<>();
        for (Lib.Item it : q2) {
            mis.add(new MediaItem.Builder()
                    .setUri(it.uri)
                    .setMediaId(MainActivity.Pl.trackId(it))
                    .build());
        }
        if (mis.isEmpty()) return;

        queue = q2;
        index = Math.max(0, Math.min(newIndex, q2.size() - 1));
        p.setMediaItems(mis, index, 0);
        p.prepare();
        p.play();
        if (index >= 0 && index < queue.size()) {
            for (Listener l : LISTENERS) {
                try { l.onTrack(index, queue.get(index)); } catch (Throwable ignored) { }
            }
        }
    }

    static void playPause(Context c) {
        ExoPlayer p = exo(c);
        if (p.isPlaying()) p.pause(); else p.play();
    }

    static void play(Context c) { exo(c).play(); }

    /** يوقف الصوت الجاري (لو فيه) من غير ما يبدأ مشغل جديد. */
    static void pauseIfAny() {
        try {
            if (exo != null && exo.isPlaying()) exo.pause();
        } catch (Throwable ignored) { }
    }

    static void pause(Context c) { exo(c).pause(); }

    static void seek(Context c, long ms) { exo(c).seekTo(ms); }

    static long duration() {
        try {
            return exo == null ? 0 : Math.max(0, exo.getDuration());
        } catch (Throwable t) {
            return 0;
        }
    }

    static long position() {
        try {
            return exo == null ? 0 : exo.getCurrentPosition();
        } catch (Throwable t) {
            return 0;
        }
    }

    static boolean isPlaying() {
        try {
            return exo != null && exo.isPlaying();
        } catch (Throwable t) {
            return false;
        }
    }

    static void next(Context c) { exo(c).seekToNextMediaItem(); }

    static void prev(Context c) { exo(c).seekToPreviousMediaItem(); }

    static void speed(Context c, float s) {
        exo(c).setPlaybackParameters(new androidx.media3.common.PlaybackParameters(s));
    }

    static float currentSpeed() {
        try {
            return exo == null ? 1f : exo.getPlaybackParameters().speed;
        } catch (Throwable t) {
            return 1f;
        }
    }

    /** قائمة الانتظار الحالية زي ما المشغل شايفها. */
    static List<Lib.Item> queue() { return new ArrayList<>(queue); }

    static int index() { return index; }

    /* ---------- مؤقت النوم ---------- */
    private static long sleepUntil = 0;
    private static final Runnable SLEEP = new Runnable() {
        @Override public void run() {
            try {
                if (exo != null) exo.pause();
            } catch (Throwable ignored) { }
            sleepUntil = 0;
        }
    };

    static void sleepIn(Context c, long ms) {
        H.removeCallbacks(SLEEP);
        if (ms <= 0) { sleepUntil = 0; return; }
        sleepUntil = System.currentTimeMillis() + ms;
        H.postDelayed(SLEEP, ms);
    }

    static long sleepRemaining() {
        return sleepUntil <= 0 ? 0 : Math.max(0, sleepUntil - System.currentTimeMillis());
    }

    static void stop(Context c) {
        if (exo != null) { exo.stop(); exo.clearMediaItems(); }
        index = -1;
        queue = new ArrayList<>();
        emitState();
    }

    /**
     * الفيديو بيترسم على SurfaceView. بنستنى السطح يبقى جاهز (surfaceCreated)
     * قبل ما نوصّله للمشغل — ده اللي كان بيكسر التطبيق لما سطح مش جاهز يتوصّل.
     */
    static void attachSurface(final android.view.SurfaceView v) {
        if (v == null) return;
        try {
            v.getHolder().addCallback(new android.view.SurfaceHolder.Callback() {
                @Override public void surfaceCreated(android.view.SurfaceHolder h) {
                    try {
                        if (exo != null && h.getSurface() != null && h.getSurface().isValid()) {
                            exo.setVideoSurfaceView(v);
                        }
                    } catch (Throwable t) {
                        Crash.note(ctxRef, "surfaceCreated: " + t);
                    }
                }
                @Override public void surfaceChanged(android.view.SurfaceHolder h, int f, int w, int hh) { }
                @Override public void surfaceDestroyed(android.view.SurfaceHolder h) {
                    try {
                        if (exo != null) exo.clearVideoSurface();
                    } catch (Throwable t) {
                        Crash.note(ctxRef, "surfaceDestroyed: " + t);
                    }
                }
            });
            if (exo != null) {
                android.view.SurfaceHolder h = v.getHolder();
                if (h.getSurface() != null && h.getSurface().isValid()) exo.setVideoSurfaceView(v);
            }
        } catch (Throwable t) {
            Crash.note(ctxRef, "attachSurface: " + t);
        }
    }

    static void detachSurface() {
        try {
            if (exo != null) exo.clearVideoSurface();
        } catch (Throwable ignored) { }
    }

    private static void emitState() {
        if (exo != null) {
            for (Listener l : LISTENERS) {
                try { l.onState(exo.isPlaying(), exo.getCurrentPosition(), Math.max(0, exo.getDuration())); } catch (Throwable ignored) { }
            }
        }
    }

    private static String causeChain(PlaybackException e) {
        try {
            StringBuilder b = new StringBuilder();
            Throwable t = e.getCause();
            int n = 0;
            while (t != null && n < 5) {
                b.append(" <- ").append(t.getClass().getSimpleName()).append(": ").append(t.getMessage());
                t = t.getCause();
                n++;
            }
            return b.toString();
        } catch (Throwable x) {
            return "";
        }
    }

    private static void fail(final PlaybackException e) {
        final Lib.Item it = current();
        try { Crash.note(ctxRef, "player error " + e.errorCode + " " + PlaybackException.getErrorCodeName(e.errorCode) + " — " + e.getMessage() + causeChain(e)); } catch (Throwable ignored) { }
        new Thread(new Runnable() {
            @Override public void run() {
                final String detail = it == null ? "" : Probe.describe(ctxRef, it);
                final String msg = message(e, detail);
                H.post(new Runnable() { @Override public void run() {
                    for (Listener l : LISTENERS) {
                        try { l.onError(msg); } catch (Throwable ignored) { }
                    }
                }});
            }
        }, "watr-probe").start();
    }

    private static String message(PlaybackException e, String detail) {
        int code = e.errorCode;
        boolean codec = code == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                || code == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
                || code == PlaybackException.ERROR_CODE_DECODING_FAILED
                || code == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED;
        if (codec) {
            return (detail.isEmpty() ? "الملف ده" : detail) + " — الجهاز ده مش بيدعم الكودك";
        }
        if (code == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
                || code == PlaybackException.ERROR_CODE_IO_NO_PERMISSION) {
            return "مش قادر أقرأ الملف — اتأكد من إذن الملفات";
        }
        if (code == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED) {
            return "مش قادر أوصل للملف";
        }
        return (detail.isEmpty() ? "الملف ده" : detail) + " — مش قادر يتشغل على الجهاز";
    }
}

