package com.kafi.tvplayer;

import android.os.Build;
import android.os.SystemClock;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.Player;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;

import java.util.Locale;

@OptIn(markerClass = UnstableApi.class)
public final class PlaybackDiagnostics {
    private long prepareStartedAtMs = 0;
    private long startupLatencyMs = -1;
    private boolean readySeen = false;
    private int bufferEvents = 0;
    private String lastError = "";
    private String profileName = "";

    public void onPrepareRequested(PlaybackProfile profile) {
        prepareStartedAtMs = SystemClock.elapsedRealtime();
        readySeen = false;
        startupLatencyMs = -1;
        bufferEvents = 0;
        lastError = "";
        profileName = profile == null ? "" : profile.name();
    }

    public void onStateChanged(int state) {
        if (state == Player.STATE_READY) {
            if (!readySeen && prepareStartedAtMs > 0) {
                startupLatencyMs = SystemClock.elapsedRealtime() - prepareStartedAtMs;
                readySeen = true;
            }
        } else if (state == Player.STATE_BUFFERING && readySeen) {
            bufferEvents++;
        }
    }

    public void onError(String message) {
        lastError = message == null ? "" : message;
    }

    public String report(PlaybackEngine engine, Player player) {
        StringBuilder sb = new StringBuilder();
        sb.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")");
        sb.append(engine != null && engine.isLowRam() ? " [low-RAM]" : "");
        sb.append("\nProfile: ").append(profileName.isEmpty() ? "-" : profileName);
        sb.append("\nStartup: ").append(startupLatencyMs >= 0 ? startupLatencyMs + " ms" : "-");
        sb.append("\nBuffering events: ").append(bufferEvents);

        if (player != null) {
            sb.append("\nState: ").append(stateName(player.getPlaybackState()));
            long dur = player.getDuration();
            sb.append("  pos: ").append(player.getCurrentPosition() / 1000).append("s");
            if (dur > 0 && dur != C.TIME_UNSET) sb.append("/").append(dur / 1000).append("s");
            sb.append("\nBuffered: ").append(player.getTotalBufferedDuration() / 1000).append("s");

            Format v = selectedFormat(player, C.TRACK_TYPE_VIDEO);
            if (v != null) {
                sb.append("\nVideo: ").append(describeFormat(v));
                String vMime = decoderMime(v);
                sb.append("\nVideo decoders: ").append(join(DecoderManager.decodersFor(vMime)));
            }
            Format a = selectedFormat(player, C.TRACK_TYPE_AUDIO);
            if (a != null) {
                sb.append("\nAudio: ").append(describeFormat(a));
                String aMime = decoderMime(a);
                sb.append("\nAudio decoders: ").append(join(DecoderManager.decodersFor(aMime)));
            }
            Tracks tracks = player.getCurrentTracks();
            sb.append("\nTracks: ").append(tracksSummary(tracks));
        }

        sb.append("\nWidevine: ").append(DrmManager.widevineSupported()
                ? "supported (" + DrmManager.widevineSecurityLevel() + ")" : "not supported");
        if (!lastError.isEmpty()) sb.append("\nLast error: ").append(lastError);
        return sb.toString();
    }

    private static Format selectedFormat(Player player, int trackType) {
        Tracks tracks = player == null ? null : player.getCurrentTracks();
        if (tracks == null) return null;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() != trackType) continue;
            for (int i = 0; i < g.length; i++) {
                if (g.isTrackSelected(i)) return g.getTrackFormat(i);
            }
        }
        return null;
    }

    private static String stateName(int state) {
        switch (state) {
            case Player.STATE_IDLE:
                return "idle";
            case Player.STATE_BUFFERING:
                return "buffering";
            case Player.STATE_READY:
                return "ready";
            case Player.STATE_ENDED:
                return "ended";
            default:
                return "?";
        }
    }

    public static String describeFormat(Format f) {
        if (f == null) return "-";
        StringBuilder sb = new StringBuilder();
        sb.append(f.sampleMimeType == null ? "?" : f.sampleMimeType);
        if (f.codecs != null && !f.codecs.isEmpty()) sb.append(" [").append(f.codecs).append("]");
        if (f.width > 0 && f.height > 0) sb.append(" ").append(f.width).append("x").append(f.height);
        if (f.bitrate > 0) sb.append(" ").append(f.bitrate / 1000).append("kbps");
        if (f.language != null && !f.language.isEmpty()) sb.append(" lang=").append(f.language);
        return sb.toString();
    }

    private static String decoderMime(Format f) {
        return f.sampleMimeType == null ? "" : f.sampleMimeType;
    }

    private static String tracksSummary(Tracks tracks) {
        if (tracks == null) return "-";
        int audio = 0, video = 0, text = 0;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() == C.TRACK_TYPE_AUDIO) audio++;
            else if (g.getType() == C.TRACK_TYPE_VIDEO) video++;
            else if (g.getType() == C.TRACK_TYPE_TEXT) text++;
        }
        return String.format(Locale.US, "video=%d audio=%d text=%d", video, audio, text);
    }

    private static String join(java.util.List<String> items) {
        if (items == null || items.isEmpty()) return "none (hardware)";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(items.get(i));
        }
        return sb.toString();
    }
}
