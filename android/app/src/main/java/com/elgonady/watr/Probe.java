package com.elgonady.watr;

import android.content.Context;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

/** بيقول الملف نوعه إيه بالظبط: الحاوية + كودك الصوت والفيديو. */
final class Probe {

    private Probe() { }

    static String describe(Context c, Lib.Item it) {
        if (it == null || it.uri == null) return "";
        String container = it.ext == null ? "" : it.ext.toUpperCase();
        String video = null, audio = null;
        MediaExtractor ex = new MediaExtractor();
        try {
            ex.setDataSource(c, it.uri, null);
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime == null) continue;
                if (mime.startsWith("video/") && video == null) video = codecName(mime);
                else if (mime.startsWith("audio/") && audio == null) audio = codecName(mime);
            }
        } catch (Throwable ignored) {
        } finally {
            try { ex.release(); } catch (Throwable ignored) { }
        }
        StringBuilder sb = new StringBuilder();
        if (!container.isEmpty()) sb.append("الملف ").append(container);
        if (video != null) sb.append(sb.length() > 0 ? " بفيديو " : "فيديو ").append(video);
        else if (audio != null) sb.append(sb.length() > 0 ? " بصوت " : "صوت ").append(audio);
        return sb.toString();
    }

    static String codecName(String mime) {
        String m = mime.toLowerCase();
        if (m.contains("hevc")) return "HEVC/H.265";
        if (m.contains("avc")) return "H.264";
        if (m.contains("av01")) return "AV1";
        if (m.contains("vp9")) return "VP9";
        if (m.contains("vp8")) return "VP8";
        if (m.contains("mp4v")) return "MPEG-4";
        if (m.contains("mpeg2")) return "MPEG-2";
        if (m.contains("eac3")) return "EAC3";
        if (m.contains("ac3")) return "AC3";
        if (m.contains("dts")) return "DTS";
        if (m.contains("truehd")) return "TrueHD";
        if (m.contains("opus")) return "Opus";
        if (m.contains("vorbis")) return "Vorbis";
        if (m.contains("flac")) return "FLAC";
        if (m.contains("aac")) return "AAC";
        if (m.contains("mpeg")) return "MP3";
        if (m.contains("pcm") || m.contains("raw")) return "PCM";
        return mime;
    }
}
