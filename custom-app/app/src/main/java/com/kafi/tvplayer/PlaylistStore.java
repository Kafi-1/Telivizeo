package com.kafi.tvplayer;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PlaylistStore {
    private static final String PREFS = "tvplayer";
    public static final String DEFAULT_URL = "https://coffe.kafi-tv.xyz.ci/playlists.m3u";

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static List<Playlist> getPlaylists(Context c) {
        List<Playlist> out = new ArrayList<>();
        String raw = p(c).getString("playlists", "");
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) out.add(Playlist.fromJson(arr.getJSONObject(i)));
            } catch (Exception ignored) {
            }
        }
        if (out.isEmpty()) {
            Playlist d = new Playlist();
            d.id = 1;
            d.name = "Kafi TV";
            d.type = "m3u";
            d.url = DEFAULT_URL;
            d.intervalMin = 5;
            out.add(d);
            savePlaylists(c, out);
            if (getActiveId(c) == 0) setActiveId(c, d.id);
        }
        return out;
    }

    public static void savePlaylists(Context c, List<Playlist> list) {
        JSONArray arr = new JSONArray();
        for (Playlist pl : list) arr.put(pl.toJson());
        p(c).edit().putString("playlists", arr.toString()).apply();
    }

    public static Playlist getActive(Context c) {
        long id = getActiveId(c);
        List<Playlist> list = getPlaylists(c);
        for (Playlist pl : list) {
            if (pl.id == id) return pl;
        }
        return list.get(0);
    }

    public static long getActiveId(Context c) {
        return p(c).getLong("activeId", 0);
    }

    public static void setActiveId(Context c, long id) {
        p(c).edit().putLong("activeId", id).apply();
    }

    public static Set<String> getFavorites(Context c) {
        Set<String> s = new LinkedHashSet<>();
        try {
            JSONArray a = new JSONArray(p(c).getString("favorites", "[]"));
            for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
        } catch (Exception ignored) {
        }
        return s;
    }

    public static void saveFavorites(Context c, Set<String> s) {
        JSONArray a = new JSONArray();
        for (String k : s) a.put(k);
        p(c).edit().putString("favorites", a.toString()).apply();
    }

    public static List<Channel> getHistory(Context c) {
        List<Channel> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p(c).getString("history", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(Channel.fromJson(a.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void addHistory(Context c, Channel ch) {
        List<Channel> list = getHistory(c);
        List<Channel> next = new ArrayList<>();
        next.add(ch);
        String key = ch.stableKey();
        for (Channel x : list) {
            if (!x.stableKey().equals(key) && next.size() < 50) next.add(x);
        }
        JSONArray a = new JSONArray();
        for (Channel x : next) a.put(x.toJson());
        p(c).edit().putString("history", a.toString()).apply();
    }
}
