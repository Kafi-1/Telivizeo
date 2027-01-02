package com.kafi.tvplayer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class Channel {
    public final String name;
    public final String logo;
    public final String group;
    public String url;
    public String fallbackUrl;

    // Optional per-entry settings (M3U #EXTVLCOPT / #KODIPROP, DRM, external subtitles)
    public String userAgent = "";
    public String referer = "";
    public String cookie = "";
    public String licenseUrl = "";
    public String licenseHeaders = "";
    public final List<String[]> externalSubtitles = new ArrayList<>(); // {url, label}

    // Stable identity that survives expiring stream tokens in the URL.
    public String stableKey() {
        return name.trim().toLowerCase(java.util.Locale.US) + "|" + group.trim().toLowerCase(java.util.Locale.US);
    }

    public Channel(String name, String logo, String group, String url, String fallbackUrl) {
        this.name = name == null ? "" : name;
        this.logo = logo == null ? "" : logo;
        this.group = group == null ? "" : group;
        this.url = url;
        this.fallbackUrl = fallbackUrl;
    }

    public JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("name", name);
            o.put("logo", logo);
            o.put("group", group);
            o.put("url", url);
            o.put("fallbackUrl", fallbackUrl == null ? "" : fallbackUrl);
            o.put("userAgent", userAgent == null ? "" : userAgent);
            o.put("referer", referer == null ? "" : referer);
            o.put("cookie", cookie == null ? "" : cookie);
            o.put("licenseUrl", licenseUrl == null ? "" : licenseUrl);
            o.put("licenseHeaders", licenseHeaders == null ? "" : licenseHeaders);
            if (!externalSubtitles.isEmpty()) {
                JSONArray subs = new JSONArray();
                for (String[] s : externalSubtitles) {
                    JSONArray pair = new JSONArray();
                    pair.put(s.length > 0 && s[0] != null ? s[0] : "");
                    pair.put(s.length > 1 && s[1] != null ? s[1] : "");
                    subs.put(pair);
                }
                o.put("externalSubtitles", subs);
            }
            return o;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static Channel fromJson(JSONObject o) {
        String fb = o.optString("fallbackUrl", "");
        Channel c = new Channel(o.optString("name", ""), o.optString("logo", ""),
                o.optString("group", ""), o.optString("url", ""), fb.isEmpty() ? null : fb);
        c.userAgent = o.optString("userAgent", "");
        c.referer = o.optString("referer", "");
        c.cookie = o.optString("cookie", "");
        c.licenseUrl = o.optString("licenseUrl", "");
        c.licenseHeaders = o.optString("licenseHeaders", "");
        JSONArray subs = o.optJSONArray("externalSubtitles");
        if (subs != null) {
            for (int i = 0; i < subs.length(); i++) {
                JSONArray pair = subs.optJSONArray(i);
                if (pair != null && pair.length() > 0) {
                    c.externalSubtitles.add(new String[]{pair.optString(0, ""), pair.optString(1, "")});
                }
            }
        }
        return c;
    }
}
