package com.kafi.tvplayer;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@OptIn(markerClass = UnstableApi.class)
public final class SourceResolver {
    private SourceResolver() {
    }

    public static String activeUrl(Channel c, boolean useFallback) {
        if (useFallback && c.fallbackUrl != null && !c.fallbackUrl.isEmpty()) return c.fallbackUrl;
        return c.url == null ? "" : c.url;
    }

    public static MediaSource resolve(Context ctx, PlaybackEngine engine, Channel c, boolean useFallback,
                                      PlaybackProfile profile) {
        String url = normalizeUri(activeUrl(c, useFallback));

        MediaMetadata metadata = new MediaMetadata.Builder()
                .setTitle(c.name)
                .setArtworkUri((c.logo == null || c.logo.isEmpty()) ? null : Uri.parse(c.logo))
                .build();
        MediaItem.Builder item = new MediaItem.Builder()
                .setUri(url)
                .setMediaId(url)
                .setMediaMetadata(metadata);

        String mime = guessMime(url);
        if (mime != null) item.setMimeType(mime);

        if (c.licenseUrl != null && !c.licenseUrl.trim().isEmpty() && DrmManager.widevineSupported()) {
            item.setDrmConfiguration(DrmManager.buildConfiguration(c));
        }

        List<MediaItem.SubtitleConfiguration> subs = new ArrayList<>();
        for (String[] s : c.externalSubtitles) {
            if (s != null && s.length > 0 && s[0] != null && !s[0].trim().isEmpty()) {
                String label = (s.length > 1 && s[1] != null) ? s[1] : "Subtitle";
                subs.add(SubtitleManager.config(s[0].trim(), label));
            }
        }
        if (!subs.isEmpty()) item.setSubtitleConfigurations(subs);

        // Never cache live streams (stale segments/playlists break live playback).
        boolean enableCache = profile == PlaybackProfile.BALANCED || profile == PlaybackProfile.STABLE_STREAMING;
        DefaultMediaSourceFactory factory = new DefaultMediaSourceFactory(engine.dataSourceFor(c, enableCache));
        return factory.createMediaSource(item.build());
    }

    public static String normalizeUri(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (u.startsWith("file://")) return u;
        if (u.startsWith("/")) {
            File f = new File(u);
            if (f.exists()) return Uri.fromFile(f).toString();
        }
        if (u.length() > 1 && u.charAt(1) == ':') {
            File f = new File(u);
            if (f.exists()) return Uri.fromFile(f).toString();
        }
        if (!u.contains("://") && !u.isEmpty()) return "http://" + u;
        return u;
    }

    public static String guessMime(String url) {
        if (url == null) return null;
        String u = url.trim();
        if (u.regionMatches(true, 0, "rtsp://", 0, 7) || u.regionMatches(true, 0, "rtsps://", 0, 8)) {
            return "application/x-rtsp";
        }
        String path = u;
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        int hash = path.indexOf('#');
        if (hash >= 0) path = path.substring(0, hash);
        path = path.toLowerCase(Locale.US);

        if (path.endsWith(".m3u8") || path.endsWith(".m3u")) return "application/x-mpegURL";
        if (path.endsWith(".mpd")) return "application/dash+xml";
        if (path.endsWith(".ism") || path.endsWith(".isml")) return "application/vnd.ms-sstr+xml";
        if (path.endsWith(".mp4") || path.endsWith(".m4v")) return "video/mp4";
        if (path.endsWith(".mkv")) return "video/x-matroska";
        if (path.endsWith(".webm")) return "video/webm";
        if (path.endsWith(".ts")) return "video/mp2t";
        if (path.endsWith(".mpeg") || path.endsWith(".mpg")) return "video/mpeg";
        if (path.endsWith(".3gp")) return "video/3gpp";
        if (path.endsWith(".mp3")) return "audio/mpeg";
        if (path.endsWith(".aac")) return "audio/aac";
        if (path.endsWith(".m4a")) return "audio/mp4";
        if (path.endsWith(".flac")) return "audio/flac";
        if (path.endsWith(".ogg") || path.endsWith(".oga")) return "audio/ogg";
        if (path.endsWith(".opus")) return "audio/opus";
        if (path.endsWith(".wav")) return "audio/wav";
        return null;
    }
}
