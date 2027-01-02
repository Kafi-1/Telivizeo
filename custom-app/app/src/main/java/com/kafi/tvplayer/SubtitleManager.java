package com.kafi.tvplayer;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.util.TypedValue;

import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.ui.CaptionStyleCompat;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.SubtitleView;

import java.util.Locale;

@OptIn(markerClass = UnstableApi.class)
public final class SubtitleManager {
    private static final String PREFS = "subtitles";
    private static final int[] COLORS = {Color.WHITE, Color.YELLOW, 0xFF00E5FF, 0xFF69F0AE};

    private SubtitleManager() {
    }

    public static float getScale(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat("scale", 1.0f);
    }

    public static void setScale(Context c, float s) {
        if (s < 0.5f) s = 0.5f;
        if (s > 2.5f) s = 2.5f;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat("scale", s).apply();
    }

    public static int getColorIndex(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("color", 0) % COLORS.length;
    }

    public static void cycleColor(Context c) {
        int next = (getColorIndex(c) + 1) % COLORS.length;
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("color", next).apply();
    }

    public static void applyStyle(Context c, PlayerView view) {
        if (view == null) return;
        SubtitleView sv = view.getSubtitleView();
        if (sv == null) return;
        int fg = COLORS[getColorIndex(c)];
        CaptionStyleCompat style = new CaptionStyleCompat(
                fg, 0x80000000, Color.TRANSPARENT,
                CaptionStyleCompat.EDGE_TYPE_OUTLINE, Color.BLACK, null);
        sv.setStyle(style);
        sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 16f * getScale(c));
        sv.setApplyEmbeddedStyles(false);
    }

    public static MediaItem.SubtitleConfiguration config(String url, String label) {
        return new MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
                .setMimeType(mimeFor(url))
                .setLabel(label)
                .build();
    }

    public static String mimeFor(String url) {
        String lower = url == null ? "" : url.toLowerCase(Locale.US);
        int q = lower.indexOf('?');
        if (q >= 0) lower = lower.substring(0, q);
        if (lower.endsWith(".vtt")) return "text/vtt";
        if (lower.endsWith(".ttml") || lower.endsWith(".xml")) return "application/ttml+xml";
        return "application/x-subrip";
    }
}
