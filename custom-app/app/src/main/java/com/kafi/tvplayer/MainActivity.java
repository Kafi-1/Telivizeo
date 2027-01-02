package com.kafi.tvplayer;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Channel> allChannels = new ArrayList<>();
    private final List<Channel> shown = new ArrayList<>();
    private final List<String[]> cats = new ArrayList<>();
    private final List<Channel> history = new ArrayList<>();
    private Set<String> favorites;
    private String selectedCat = "";
    private String selectedCatName = "All";
    private String section = "tv";
    private String query = "";
    private Playlist active;
    private String loadedSig = "";

    private DrawerLayout drawer;
    private View catRail;
    private TextView drawerTitle;
    private TextView header;
    private TextView status;
    private TextView sectionTitle;
    private TextView menuTv;
    private TextView menuFav;
    private TextView menuHist;
    private ProgressBar progress;
    private EditText searchEd;
    private RecyclerView catRv;
    private RecyclerView chRv;
    private CategoryAdapter catAdapter;
    private ChannelAdapter chAdapter;

    private final Runnable autoUpdate = new Runnable() {
        public void run() {
            if (!isFinishing()) loadActive(false, true);
        }
    };

    private final Runnable hideStatus = new Runnable() {
        public void run() {
            status.setVisibility(View.GONE);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        drawer = findViewById(R.id.drawer);
        catRail = findViewById(R.id.catRail);
        drawerTitle = findViewById(R.id.drawerTitle);
        header = findViewById(R.id.chHeader);
        status = findViewById(R.id.status);
        sectionTitle = findViewById(R.id.sectionTitle);
        menuTv = findViewById(R.id.menuTv);
        menuFav = findViewById(R.id.menuFav);
        menuHist = findViewById(R.id.menuHist);
        progress = findViewById(R.id.progress);
        searchEd = findViewById(R.id.search);
        catRv = findViewById(R.id.cats);
        chRv = findViewById(R.id.channels);

        catRv.setLayoutManager(new LinearLayoutManager(this));
        float widthDp = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        if (widthDp >= 900f) {
            chRv.setLayoutManager(new GridLayoutManager(this, 2));
        } else {
            chRv.setLayoutManager(new LinearLayoutManager(this));
        }
        catAdapter = new CategoryAdapter();
        chAdapter = new ChannelAdapter();
        catRv.setAdapter(catAdapter);
        chRv.setAdapter(chAdapter);

        findViewById(R.id.btnMenu).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                drawer.openDrawer(Gravity.START);
            }
        });
        findViewById(R.id.btnReload).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                loadActive(true, false);
            }
        });
        menuTv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setSection("tv");
            }
        });
        menuFav.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setSection("fav");
            }
        });
        menuHist.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setSection("hist");
            }
        });
        findViewById(R.id.menuPlaylists).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                drawer.closeDrawer(Gravity.START);
                startActivity(new Intent(MainActivity.this, PlaylistsActivity.class));
            }
        });

        searchEd.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase();
                applyFilter();
            }
        });

        PlaylistStore.getPlaylists(this);
        favorites = PlaylistStore.getFavorites(this);
        history.clear();
        history.addAll(PlaylistStore.getHistory(this));
        active = PlaylistStore.getActive(this);
        drawerTitle.setText(active.name);
        section = "tv";
        updateMenuSelection();
        applyFilter();
        loadActive(true, false);
    }

    private void updateMenuSelection() {
        if (menuTv != null) menuTv.setSelected("tv".equals(section));
        if (menuFav != null) menuFav.setSelected("fav".equals(section));
        if (menuHist != null) menuHist.setSelected("hist".equals(section));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (drawer == null) return;
        favorites = PlaylistStore.getFavorites(this);
        history.clear();
        history.addAll(PlaylistStore.getHistory(this));
        Playlist now = PlaylistStore.getActive(this);
        String sig = now.toJson().toString();
        if (!sig.equals(loadedSig)) {
            active = now;
            setSection("tv");
            loadActive(true, false);
        } else {
            applyFilter();
            scheduleAutoUpdate();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(autoUpdate);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacks(autoUpdate);
        ui.removeCallbacks(hideStatus);
    }

    private void setSection(String s) {
        section = s;
        selectedCat = "";
        selectedCatName = "All";
        if (drawer != null && drawer.isDrawerOpen(Gravity.START)) drawer.closeDrawer(Gravity.START);
        if (catRail != null) catRail.setVisibility("tv".equals(s) ? View.VISIBLE : View.GONE);
        if (sectionTitle != null && active != null) {
            if ("tv".equals(s)) sectionTitle.setText(active.name);
            else sectionTitle.setText("fav".equals(s) ? "Favorites" : "History");
        }
        updateMenuSelection();
        applyFilter();
    }

    private void setBusy(boolean b) {
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
    }

    private void setStatus(String s) {
        ui.removeCallbacks(hideStatus);
        if (s == null || s.isEmpty()) {
            status.setVisibility(View.GONE);
            return;
        }
        status.setText(s);
        status.setVisibility(View.VISIBLE);
        ui.postDelayed(hideStatus, 5000);
    }

    private String timeNow() {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
    }

    private String normalizeHost(String h) {
        h = h.trim();
        if (!h.startsWith("http://") && !h.startsWith("https://")) h = "http://" + h;
        while (h.endsWith("/")) h = h.substring(0, h.length() - 1);
        return h;
    }

    private void scheduleAutoUpdate() {
        ui.removeCallbacks(autoUpdate);
        int min = active != null && active.intervalMin > 0 ? active.intervalMin : 5;
        ui.postDelayed(autoUpdate, Math.max(1, min) * 60000L);
    }

    private void loadActive(final boolean showBusy, final boolean silent) {
        final Playlist pl = PlaylistStore.getActive(this);
        active = pl;
        loadedSig = pl.toJson().toString();
        drawerTitle.setText(pl.name);
        if (sectionTitle != null) sectionTitle.setText("tv".equals(section) ? pl.name : sectionTitle.getText());
        if (showBusy) {
            setBusy(true);
            setStatus("Loading " + pl.name + "...");
        }
        new Thread(new Runnable() {
            public void run() {
                try {
                    final List<Channel> list = fetchChannels(pl);
                    if (list.isEmpty()) throw new Exception("No channels found");
                    ui.post(new Runnable() {
                        public void run() {
                            setBusy(false);
                            allChannels.clear();
                            allChannels.addAll(list);
                            rebuildCats();
                            applyFilter();
                            setStatus(list.size() + " channels  -  updated " + timeNow());
                            scheduleAutoUpdate();
                        }
                    });
                } catch (final Throwable t) {
                    App.logError("MainActivity", "Load failed type=" + pl.type + " url=" + pl.url, t);
                    final String err = describe(t);
                    ui.post(new Runnable() {
                        public void run() {
                            setBusy(false);
                            setStatus((silent ? "Update failed: " : "Error: ") + err);
                            scheduleAutoUpdate();
                        }
                    });
                }
            }
        }).start();
    }

    private static String describe(Throwable t) {
        if (t == null) return "unknown error";
        String m = t.getMessage();
        StringBuilder sb = new StringBuilder();
        if (m != null && !m.isEmpty()) sb.append(t.getClass().getSimpleName()).append(": ").append(m);
        else sb.append(t.toString());
        Throwable c = t.getCause();
        if (c != null && c != t) sb.append(" | cause: ").append(c.toString());
        return sb.toString();
    }

    private List<Channel> fetchChannels(Playlist pl) throws Exception {
        if ("xtream".equals(pl.type)) return fetchXtream(pl);
        return M3UParser.parse(readPlaylistSource(pl.url.trim()));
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

    private List<Channel> fetchXtream(Playlist pl) throws Exception {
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

    private void rebuildCats() {
        cats.clear();
        cats.add(new String[]{"", "All"});
        Map<String, String> groups = new LinkedHashMap<>();
        for (Channel c : allChannels) {
            if (c.group != null && !c.group.isEmpty() && !groups.containsKey(c.group)) {
                groups.put(c.group, c.group);
            }
        }
        for (String g : groups.keySet()) cats.add(new String[]{g, g});
        if (!selectedCat.isEmpty() && !groups.containsKey(selectedCat)) {
            selectedCat = "";
            selectedCatName = "All";
        }
        catAdapter.notifyDataSetChanged();
    }

    private void applyFilter() {
        shown.clear();
        if ("fav".equals(section)) {
            for (Channel c : allChannels) {
                if (favorites.contains(c.url)) shown.add(c);
            }
        } else if ("hist".equals(section)) {
            shown.addAll(history);
        } else {
            for (Channel c : allChannels) {
                if (!selectedCat.isEmpty() && !selectedCat.equals(c.group)) continue;
                if (!query.isEmpty() && !c.name.toLowerCase().contains(query)) continue;
                shown.add(c);
            }
        }
        if (header != null) {
            String label = "tv".equals(section) ? selectedCatName
                    : ("fav".equals(section) ? "Favorites" : "History");
            header.setText(label + "  •  " + shown.size() + " channels");
        }
        chAdapter.notifyDataSetChanged();
    }

    private void openPlayer(int index) {
        Channel c = shown.get(index);
        PlaylistStore.addHistory(this, c);
        history.clear();
        history.addAll(PlaylistStore.getHistory(this));
        Store.playList = new ArrayList<>(shown);
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("index", index);
        startActivity(i);
    }

    private void toggleFavorite(Channel c, int pos) {
        if (favorites.contains(c.url)) favorites.remove(c.url);
        else favorites.add(c.url);
        PlaylistStore.saveFavorites(this, favorites);
        if ("fav".equals(section)) applyFilter();
        else chAdapter.notifyItemChanged(pos);
    }

    private class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView tv;

            VH(View v) {
                super(v);
                tv = v.findViewById(R.id.catName);
            }
        }

        @NonNull
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category, parent, false);
            return new VH(v);
        }

        public void onBindViewHolder(@NonNull VH h, final int pos) {
            final String[] c = cats.get(pos);
            h.tv.setText(c[1]);
            h.itemView.setSelected(selectedCat.equals(c[0]));
            h.itemView.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    selectedCat = c[0];
                    selectedCatName = c[1];
                    notifyDataSetChanged();
                    applyFilter();
                }
            });
        }

        public int getItemCount() {
            return cats.size();
        }
    }

    private class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView name;
            TextView group;
            TextView num;
            TextView star;
            TextView letter;
            ImageView logo;

            VH(View v) {
                super(v);
                name = v.findViewById(R.id.chName);
                group = v.findViewById(R.id.chGroup);
                num = v.findViewById(R.id.chNum);
                star = v.findViewById(R.id.chStar);
                letter = v.findViewById(R.id.chLetter);
                logo = v.findViewById(R.id.chLogo);
            }
        }

        @NonNull
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_channel, parent, false);
            return new VH(v);
        }

        public void onBindViewHolder(@NonNull VH h, final int pos) {
            final Channel c = shown.get(pos);
            h.num.setText(String.valueOf(pos + 1));
            h.name.setText(c.name);
            if (c.group != null && !c.group.isEmpty()) {
                h.group.setText(c.group);
                h.group.setVisibility(View.VISIBLE);
            } else {
                h.group.setVisibility(View.GONE);
            }
            boolean fav = favorites.contains(c.url);
            h.star.setText("★");
            h.star.setTextColor(ContextCompat.getColor(MainActivity.this,
                    fav ? R.color.accent : R.color.subtext));
            h.star.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    toggleFavorite(c, pos);
                }
            });
            h.logo.setTag(null);
            if (c.logo != null && !c.logo.isEmpty()) {
                h.letter.setVisibility(View.GONE);
                ImageLoader.load(h.logo, c.logo);
            } else {
                h.logo.setImageDrawable(null);
                h.letter.setVisibility(View.VISIBLE);
                h.letter.setText(c.name.isEmpty() ? "?" : c.name.substring(0, 1).toUpperCase());
            }
            h.itemView.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openPlayer(pos);
                }
            });
        }

        public int getItemCount() {
            return shown.size();
        }
    }
}
