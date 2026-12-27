package com.kafi.tvplayer;

import org.json.JSONObject;

public class Playlist {
    public long id;
    public String name = "";
    public String type = "m3u";
    public String url = "";
    public String host = "";
    public String user = "";
    public String pass = "";
    public int intervalMin = 5;

    public JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("type", type);
            o.put("url", url);
            o.put("host", host);
            o.put("user", user);
            o.put("pass", pass);
            o.put("intervalMin", intervalMin);
            return o;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static Playlist fromJson(JSONObject o) {
        Playlist p = new Playlist();
        p.id = o.optLong("id");
        p.name = o.optString("name", "");
        p.type = o.optString("type", "m3u");
        p.url = o.optString("url", "");
        p.host = o.optString("host", "");
        p.user = o.optString("user", "");
        p.pass = o.optString("pass", "");
        p.intervalMin = o.optInt("intervalMin", 5);
        return p;
    }
}
