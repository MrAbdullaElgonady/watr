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
        // الأحدث فوق، صوت وفيديو مع بعض
        java.util.Collections.sort(out, new java.util.Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                if (b.added != a.added) return Long.compare(b.added, a.added);
                return b.id > a.id ? 1 : (b.id == a.id ? 0 : -1);
            }
        });
        return out;
    }

    /* ---------- أسماء مقروءة ---------- */

    private static final String[] MONTHS = {
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    };

    /** اسم الملف زي ما بيتعرض: واتساب والكودات بيتحولوا لتاريخ ونوع. */
    static String prettyTitle(String raw, boolean video, long addedSec) {
        String t = raw == null ? "" : raw.trim();
        int dot = t.lastIndexOf('.');
        if (dot > 0 && t.length() - dot <= 6) t = t.substring(0, dot);
        t = t.replaceAll("(?i)\\bdownload(s|ed)?\\b", " ").replaceAll("\\s+", " ").trim();
        t = t.replaceAll("^[-_ ]+|[-_ ]+$", "").trim();

        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^(AUD|PTT|VID|IMG|GIF|STK|DOC)[-_](\\d{8})[-_]WA\\d+",
                        java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(t);
        if (m.find()) {
            String kind = waKind(m.group(1));
            String date = dateFromDigits(m.group(2));
            return date.isEmpty() ? kind : kind + " · " + date;
        }

        if (t.isEmpty() || isCode(t)) {
            String kind = video ? "فيديو" : "مقطع صوتي";
            String date = dateFromDigits(nameDate(t));
            if (date.isEmpty()) date = dateFromEpoch(addedSec);
            return date.isEmpty() ? kind : kind + " · " + date;
        }
        return t;
    }

    private static String waKind(String prefix) {
        String p = prefix.toUpperCase();
        if (p.equals("PTT")) return "رسالة صوتية واتساب";
        if (p.equals("AUD")) return "مقطع واتساب";
        if (p.equals("VID")) return "فيديو واتساب";
        if (p.equals("IMG")) return "صورة واتساب";
        if (p.equals("GIF") || p.equals("STK")) return "ملصق واتساب";
        return "ملف واتساب";
    }

    /** اسم شكله كود مش مفهوم؟ */
    private static boolean isCode(String t) {
        String letters = t.replaceAll("[^\\p{L}]", "");
        if (letters.length() < 3) return true;
        if (t.matches("^[A-Za-z0-9_\\-]+$")) {
            int digits = t.replaceAll("[^0-9]", "").length();
            if (t.length() >= 8 && digits >= 4) return true;
        }
        return false;
    }

    /** تاريخ جوه الاسم زي 20261204 أو IMG_20261204_123456. */
    private static String nameDate(String t) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(20\\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\\d|3[01])")
                .matcher(t);
        return m.find() ? m.group(0) : "";
    }

    private static String dateFromDigits(String yyyymmdd) {
        try {
            if (yyyymmdd == null || yyyymmdd.length() < 8) return "";
            int y = Integer.parseInt(yyyymmdd.substring(0, 4));
            int mo = Integer.parseInt(yyyymmdd.substring(4, 6));
            int d = Integer.parseInt(yyyymmdd.substring(6, 8));
            if (mo < 1 || mo > 12 || d < 1 || d > 31) return "";
            return d + " " + MONTHS[mo - 1] + " " + y;
        } catch (Throwable t) {
            return "";
        }
    }

    private static String dateFromEpoch(long sec) {
        try {
            if (sec <= 0) return "";
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(sec * 1000L);
            return c.get(java.util.Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(java.util.Calendar.MONTH)]
                    + " " + c.get(java.util.Calendar.YEAR);
        } catch (Throwable t) {
            return "";
        }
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
                MediaStore.MediaColumns.DATA,
                video ? MediaStore.Video.Media.DURATION : MediaStore.Audio.Media.DURATION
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
            int iDur = cur.getColumnIndex(video ? MediaStore.Video.Media.DURATION : MediaStore.Audio.Media.DURATION);
            while (cur.moveToNext()) {
                Item it = new Item();
                it.video = video;
                it.id = cur.getLong(iId);
                it.title = cur.getString(iTitle);
                it.mime = cur.getString(iMime) == null ? "" : cur.getString(iMime);
                it.size = cur.getLong(iSize);
                it.added = cur.getLong(iAdded);
                it.dur = iDur >= 0 ? cur.getLong(iDur) : 0;
                String name = cur.getString(iName);
                if (name == null) name = "";
                int dot = name.lastIndexOf('.');
                it.ext = dot > 0 ? name.substring(dot + 1).toLowerCase() : "";
                if (it.title == null || it.title.isEmpty()) {
                    it.title = dot > 0 ? name.substring(0, dot) : name;
                }
                it.title = prettyTitle(it.title, video, it.added);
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
