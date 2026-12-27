package com.kafi.tvplayer;

import org.json.JSONObject;

public class Channel {
    public final String name;
    public final String logo;
    public final String group;
    public final String url;
    public final String fallbackUrl;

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
            return o;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static Channel fromJson(JSONObject o) {
        String fb = o.optString("fallbackUrl", "");
        return new Channel(o.optString("name", ""), o.optString("logo", ""),
                o.optString("group", ""), o.optString("url", ""), fb.isEmpty() ? null : fb);
    }
}
