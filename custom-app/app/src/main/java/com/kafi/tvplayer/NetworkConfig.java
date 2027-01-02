package com.kafi.tvplayer;

import java.util.LinkedHashMap;
import java.util.Map;

public final class NetworkConfig {
    public static final int CONNECT_TIMEOUT_MS = 15000;
    public static final int READ_TIMEOUT_MS = 20000;
    public static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android) TVPlayer/2.0";

    private NetworkConfig() {
    }

    public static String userAgent(String custom) {
        if (custom == null) return DEFAULT_USER_AGENT;
        custom = custom.trim();
        return custom.isEmpty() ? DEFAULT_USER_AGENT : custom;
    }

    public static Map<String, String> headers(String referer, String cookie) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "*/*");
        if (referer != null && !referer.trim().isEmpty()) h.put("Referer", referer.trim());
        if (cookie != null && !cookie.trim().isEmpty()) h.put("Cookie", cookie.trim());
        return h;
    }

    // Never log raw credentials / tokens / URLs with credentials.
    public static String sanitizeUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q) + "?<redacted>";
        u = u.replaceAll("(://)[^/@]+@", "$1<redacted>@");
        u = u.replaceAll("(/(?:live|movie|series)/)[^/]+/[^/]+/", "$1<redacted>/<redacted>/");
        return u;
    }
}
