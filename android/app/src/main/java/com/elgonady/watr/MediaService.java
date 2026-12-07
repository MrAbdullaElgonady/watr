package com.elgonady.watr;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

import java.util.ArrayList;
import java.util.List;

/** خدمة أمامية للصوت: التشغيل مستمر والإشعار وشاشة القفل بيتحكموا فيه. */
public class MediaService extends Service {

    static final String ACTION_PLAY_LIST = "com.elgonady.watr.PLAY_LIST";
    static final String ACTION_TOGGLE = "com.elgonady.watr.TOGGLE";
    static final String ACTION_NEXT = "com.elgonady.watr.NEXT";
    static final String ACTION_PREV = "com.elgonady.watr.PREV";
    static final String ACTION_STOP = "com.elgonady.watr.STOP";
    private static final String CH = "watr_play";
    private static final int NID = 41;

    private static List<Lib.Item> pending = new ArrayList<>();
    private static int pendingIndex = 0;

    private MediaSession session;
    private Lib.Item current;
    private long lastSave;

    static void setPending(List<Lib.Item> items, int index) {
        pending = new ArrayList<>(items);
        pendingIndex = index;
    }

    @Override public void onCreate() {
        super.onCreate();
        channel();
        session = new MediaSession(this, "watr");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { Playback.play(MediaService.this); }
            @Override public void onPause() { Playback.pause(MediaService.this); }
            @Override public void onSkipToNext() { Playback.next(MediaService.this); }
            @Override public void onSkipToPrevious() { Playback.prev(MediaService.this); }
            @Override public void onSeekTo(long pos) { Playback.seek(MediaService.this, pos); }
            @Override public void onStop() { stopSelf(); }
        });
        session.setActive(true);
        Playback.addListener(new Playback.Listener() {
            @Override public void onTrack(int index, Lib.Item item) {
                current = item;
                update(item, true, 0);
            }
            @Override public void onState(boolean playing, long pos, long dur) {
                update(current, playing, pos);
                if (playing && current != null && pos > 0) {
                    long now = System.currentTimeMillis();
                    if (now - lastSave > 5000) {
                        lastSave = now;
                        MainActivity.Mem.savePos(MediaService.this, MainActivity.Pl.trackId(current), pos);
                    }
                }
            }
            @Override public void onVideoSize(int w, int h) { }
            @Override public void onError(String message) {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) nm.notify(NID + 1, simple("مش قادر أشغّل الملف", message));
            }
        });
        startForeground(NID, simple("وتر", "جاهز"));
    }

    @Override public int onStartCommand(Intent in, int flags, int startId) {
        String a = in == null ? null : in.getAction();
        if (ACTION_PLAY_LIST.equals(a)) {
            Lib.Item want = (pendingIndex >= 0 && pendingIndex < pending.size()) ? pending.get(pendingIndex) : null;
            Lib.Item cur = Playback.current();
            if (want == null || cur == null || cur.id != want.id || cur.video != want.video) {
                Playback.setQueue(this, pending, pendingIndex);
            }
            update(Playback.current(), true, 0);
        } else if (ACTION_TOGGLE.equals(a)) {
            Playback.playPause(this);
        } else if (ACTION_NEXT.equals(a)) {
            Playback.next(this);
        } else if (ACTION_PREV.equals(a)) {
            Playback.prev(this);
        } else if (ACTION_STOP.equals(a)) {
            Playback.stop(this);
            stopSelf();
        }
        return START_STICKY;
    }

    private void channel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CH) == null) {
                NotificationChannel c = new NotificationChannel(CH, "التشغيل", NotificationManager.IMPORTANCE_LOW);
                c.setShowBadge(false);
                nm.createNotificationChannel(c);
            }
        }
    }

    private PendingIntent act(String action) {
        Intent i = new Intent(this, MediaService.class).setAction(action);
        int f = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        return PendingIntent.getService(this, action.hashCode(), i, f);
    }

    private Notification simple(String title, String text) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setContentTitle(title).setContentText(text).setSmallIcon(R.drawable.ic_stat_watr)
                .setOngoing(true).setOnlyAlertOnce(true);
        return b.build();
    }

    private void update(Lib.Item item, boolean playing, long pos) {
        if (session != null) {
            PlaybackState st = new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                            | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                            | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP)
                    .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, 1f)
                    .build();
            session.setPlaybackState(st);
            if (item != null) {
                MediaMetadata md = new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE, item.title)
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, item.folder)
                        .putLong(MediaMetadata.METADATA_KEY_DURATION, item.dur)
                        .build();
                session.setMetadata(md);
            }
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat_watr)
                .setContentTitle(item == null ? "وتر" : item.title)
                .setContentText(item == null ? "" : item.folder)
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(
                        R.drawable.ic_prev_watr, "السابق", act(ACTION_PREV)).build())
                .addAction(new Notification.Action.Builder(
                        playing ? R.drawable.ic_pause_watr : R.drawable.ic_stat_watr,
                        playing ? "إيقاف" : "تشغيل", act(ACTION_TOGGLE)).build())
                .addAction(new Notification.Action.Builder(
                        R.drawable.ic_next_watr, "التالي", act(ACTION_NEXT)).build());
        Notification.MediaStyle style = new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2);
        if (session != null) style.setMediaSession(session.getSessionToken());
        b.setStyle(style);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(NID, b.build());
    }

    @Override public void onDestroy() {
        if (session != null) { session.setActive(false); session.release(); }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
