package com.elgonady.watr;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;
import java.util.List;

/** قراءة المكتبة من MediaStore مباشرة — صوت وفيديو، من غير أي سيرفر. */
final class Lib {
    static class Item {
        public long id;
        public String title = "";
        public String artist = "";
        public String album = "";
        public String folder = "";
        public String mime = "";
        public String ext = "";
        public long dur;      // ms
        public long size;     // bytes
        public long added;    // sec
        public boolean video;
        public Uri uri;
    }

    private Lib() { }

    static List<Item> load(Context c) {
        List<Item> out = new ArrayList<>();
        out.addAll(query(c, false));
        out.addAll(query(c, true));
        return out;
    }

    private static List<Item> query(Context c, boolean video) {
        List<Item> out = new ArrayList<>();
        Uri base = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] cols = {
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.TITLE,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATA
        };
        Cursor cur = null;
        try {
            String sel = video ? null : MediaStore.Audio.Media.IS_MUSIC + "!=0";
            cur = c.getContentResolver().query(base, cols, sel, null,
                    MediaStore.MediaColumns.DATE_ADDED + " DESC");
            if (cur == null) return out;
            int iId = cur.getColumnIndexOrThrow(MediaStore.MediaColumns._ID);
            int iTitle = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.TITLE);
            int iMime = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE);
            int iSize = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE);
            int iAdded = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
            int iName = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME);
            int iData = cur.getColumnIndex(MediaStore.MediaColumns.DATA);
            while (cur.moveToNext()) {
                Item it = new Item();
                it.video = video;
                it.id = cur.getLong(iId);
                it.title = cur.getString(iTitle);
                it.mime = cur.getString(iMime) == null ? "" : cur.getString(iMime);
                it.size = cur.getLong(iSize);
                it.added = cur.getLong(iAdded);
                String name = cur.getString(iName);
                if (name == null) name = "";
                int dot = name.lastIndexOf('.');
                it.ext = dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
                if (it.title == null || it.title.isEmpty()) {
                    it.title = dot > 0 ? name.substring(0, dot) : name;
                }
                String path = iData >= 0 ? cur.getString(iData) : null;
                if (path != null) {
                    int slash = path.lastIndexOf('/');
                    int slash2 = slash > 0 ? path.lastIndexOf('/', slash - 1) : -1;
                    it.folder = slash2 >= 0 ? path.substring(slash2 + 1, slash) : "";
                }
                it.uri = ContentUris.withAppendedId(base, it.id);
                out.add(it);
            }
        } catch (Throwable t) {
            Log.w("lib query: " + t);
        } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
        }
        return out;
    }
}
