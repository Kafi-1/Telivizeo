package com.kafi.tvplayer;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Loads channels for any playlist source (M3U URL/file path, or Xtream Codes).
// Shared by MainActivity (channel list) and PlayerActivity (refresh expired stream tokens).
public final class PlaylistFetcher {
    private PlaylistFetcher() {
    }

    public static List<Channel> fetch(Context ctx, Playlist pl) throws Exception {
        if ("xtream".equals(pl.type)) return fetchXtream(pl);
        return M3UParser.parse(readPlaylistSource(pl.url.trim()));
    }

    public static Channel findFresh(List<Channel> fresh, Channel stale) {
        if (fresh == null || stale == null) return null;
        String key = stale.stableKey();
        for (Channel c : fresh) {
            if (c.stableKey().equals(key)) return c;
        }
        return null;
    }

    private static String readPlaylistSource(String src) throws Exception {
        String path = src;
        if (path.startsWith("file://")) path = path.substring("file://".length());
        if (path.startsWith("/")) {
            File f = new File(path);
            if (!f.exists()) throw new Exception("Playlist file not found: " + path);
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            try {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            } finally {
                r.close();
            }
            return sb.toString();
        }
        return Http.get(src);
    }

    private static String normalizeHost(String h) {
        h = h.trim();
        if (!h.startsWith("http://") && !h.startsWith("https://")) h = "http://" + h;
        while (h.endsWith("/")) h = h.substring(0, h.length() - 1);
        return h;
    }

    private static List<Channel> fetchXtream(Playlist pl) throws Exception {
        String base = normalizeHost(pl.host);
        String encU = URLEncoder.encode(pl.user, "UTF-8");
        String encP = URLEncoder.encode(pl.pass, "UTF-8");
        String api = base + "/player_api.php?username=" + encU + "&password=" + encP;
        String resp = Http.get(api);
        JSONObject root = new JSONObject(resp);
        JSONObject info = root.optJSONObject("user_info");
        if (info != null && info.has("auth") && info.optInt("auth", 0) != 1) {
            throw new Exception("Login failed - check username/password");
        }
        Map<String, String> catMap = new LinkedHashMap<>();
        JSONArray catsArr = new JSONArray(Http.get(api + "&action=get_live_categories"));
        for (int i = 0; i < catsArr.length(); i++) {
            JSONObject o = catsArr.getJSONObject(i);
            catMap.put(o.optString("category_id"), o.optString("category_name"));
        }
        JSONArray streams = new JSONArray(Http.get(api + "&action=get_live_streams"));
        List<Channel> list = new ArrayList<>();
        for (int i = 0; i < streams.length(); i++) {
            JSONObject o = streams.getJSONObject(i);
            String id = o.optString("stream_id");
            String name = o.optString("name");
            String logo = o.optString("stream_icon");
            String cid = o.optString("category_id");
            String group = catMap.containsKey(cid) ? catMap.get(cid) : "";
            String url = base + "/live/" + encU + "/" + encP + "/" + id + ".m3u8";
            String fb = base + "/live/" + encU + "/" + encP + "/" + id + ".ts";
            list.add(new Channel(name, logo, group, url, fb));
        }
        // VOD (best effort - never breaks live TV if provider does not offer it)
        try {
            Map<String, String> vodCats = new LinkedHashMap<>();
            JSONArray vc = new JSONArray(Http.get(api + "&action=get_vod_categories"));
            for (int i = 0; i < vc.length(); i++) {
                JSONObject o = vc.getJSONObject(i);
                vodCats.put(o.optString("category_id"), o.optString("category_name"));
            }
            JSONArray vodStreams = new JSONArray(Http.get(api + "&action=get_vod_streams"));
            for (int i = 0; i < vodStreams.length(); i++) {
                JSONObject o = vodStreams.getJSONObject(i);
                String id = o.optString("stream_id");
                String name = o.optString("name");
                String logo = o.optString("stream_icon");
                String cid = o.optString("category_id");
                String ext = o.optString("container_extension", "mp4");
                if (ext == null || ext.isEmpty()) ext = "mp4";
                String group = vodCats.containsKey(cid) ? vodCats.get(cid) : "VOD";
                String vurl = base + "/movie/" + encU + "/" + encP + "/" + id + "." + ext;
                list.add(new Channel(name, logo, group, vurl, null));
            }
        } catch (Throwable ignored) {
            // VOD is optional
        }
        return list;
    }
}
