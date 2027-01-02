package com.kafi.tvplayer;

public enum PlaybackProfile {
    LIVE_LOW_LATENCY,
    BALANCED,
    STABLE_STREAMING,
    LOCAL_MEDIA;

    public static PlaybackProfile forChannel(Channel c) {
        String url = (c == null || c.url == null) ? "" : c.url.toLowerCase();
        if (url.startsWith("file:") || url.startsWith("/")) return LOCAL_MEDIA;
        if (url.contains(".m3u8") || url.contains(".m3u")) return LIVE_LOW_LATENCY;
        if (url.endsWith(".ts") || url.contains(".ts?")) return LIVE_LOW_LATENCY;
        return BALANCED;
    }
}
