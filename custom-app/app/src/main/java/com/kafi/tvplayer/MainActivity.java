package com.kafi.tvplayer;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Channel> allChannels = new ArrayList<>();
    private final List<Channel> shown = new ArrayList<>();
    private final List<String[]> cats = new ArrayList<>();
    private String selectedCat = "";
    private String selectedCatName = "All";
    private String query = "";

    private View loginPanel;
    private View listPanel;
    private ProgressBar progress;
    private TextView status;
    private TextView chHeader;
    private EditText hostEd;
    private EditText userEd;
    private EditText passEd;
    private EditText m3uEd;
    private EditText searchEd;
    private RecyclerView catRv;
    private RecyclerView chRv;
    private CategoryAdapter catAdapter;
    private ChannelAdapter chAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("tvplayer", MODE_PRIVATE);

        loginPanel = findViewById(R.id.loginPanel);
        listPanel = findViewById(R.id.listPanel);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status);
        chHeader = findViewById(R.id.chHeader);
        hostEd = findViewById(R.id.host);
        userEd = findViewById(R.id.user);
        passEd = findViewById(R.id.pass);
        m3uEd = findViewById(R.id.m3u);
        searchEd = findViewById(R.id.search);
        catRv = findViewById(R.id.cats);
        chRv = findViewById(R.id.channels);

        catRv.setLayoutManager(new LinearLayoutManager(this));
        chRv.setLayoutManager(new LinearLayoutManager(this));
        catAdapter = new CategoryAdapter();
        chAdapter = new ChannelAdapter();
        catRv.setAdapter(catAdapter);
        chRv.setAdapter(chAdapter);

        findViewById(R.id.btnXtream).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                doXtream();
            }
        });
        findViewById(R.id.btnM3u).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                doM3u();
            }
        });
        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showLogin();
            }
        });
        findViewById(R.id.btnReload).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                reload();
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

        String type = prefs.getString("type", "");
        if (!type.isEmpty()) {
            hostEd.setText(prefs.getString("host", ""));
            userEd.setText(prefs.getString("user", ""));
            passEd.setText(prefs.getString("pass", ""));
            m3uEd.setText(prefs.getString("m3u", ""));
            reload();
        } else {
            showLogin();
        }
    }

    private void reload() {
        String type = prefs.getString("type", "");
        if ("xtream".equals(type)) {
            connectXtream(prefs.getString("host", ""), prefs.getString("user", ""), prefs.getString("pass", ""), false);
        } else if ("m3u".equals(type)) {
            loadM3u(prefs.getString("m3u", ""), false);
        } else {
            showLogin();
        }
    }

    private void doXtream() {
        String h = hostEd.getText().toString().trim();
        String u = userEd.getText().toString().trim();
        String p = passEd.getText().toString().trim();
        if (h.isEmpty() || u.isEmpty() || p.isEmpty()) {
            setStatus("Host, username, password din");
            return;
        }
        connectXtream(h, u, p, true);
    }

    private void doM3u() {
        String m = m3uEd.getText().toString().trim();
        if (m.isEmpty()) {
            setStatus("M3U URL din");
            return;
        }
        loadM3u(m, true);
    }

    private void setBusy(boolean b) {
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
    }

    private void setStatus(String s) {
        if (s == null || s.isEmpty()) {
            status.setVisibility(View.GONE);
        } else {
            status.setText(s);
            status.setVisibility(View.VISIBLE);
        }
    }

    private String normalizeHost(String h) {
        h = h.trim();
        if (!h.startsWith("http://") && !h.startsWith("https://")) h = "http://" + h;
        while (h.endsWith("/")) h = h.substring(0, h.length() - 1);
        return h;
    }

    private void showLogin() {
        loginPanel.setVisibility(View.VISIBLE);
        listPanel.setVisibility(View.GONE);
        setBusy(false);
    }

    private void showList() {
        loginPanel.setVisibility(View.GONE);
        listPanel.setVisibility(View.VISIBLE);
    }

    private void connectXtream(final String hostIn, final String user, final String pass, final boolean save) {
        showList();
        setBusy(true);
        setStatus("Loading Xtream playlist...");
        new Thread(new Runnable() {
            public void run() {
                try {
                    final String base = normalizeHost(hostIn);
                    String encU = URLEncoder.encode(user, "UTF-8");
                    String encP = URLEncoder.encode(pass, "UTF-8");
                    String api = base + "/player_api.php?username=" + encU + "&password=" + encP;
                    String resp = Http.get(api);
                    JSONObject root = new JSONObject(resp);
                    JSONObject info = root.optJSONObject("user_info");
                    if (info != null && info.has("auth") && info.optInt("auth", 0) != 1) {
                        throw new Exception("Login failed - username/password check koro");
                    }
                    final Map<String, String> catMap = new LinkedHashMap<>();
                    String catsResp = Http.get(api + "&action=get_live_categories");
                    JSONArray catsArr = new JSONArray(catsResp);
                    for (int i = 0; i < catsArr.length(); i++) {
                        JSONObject o = catsArr.getJSONObject(i);
                        catMap.put(o.optString("category_id"), o.optString("category_name"));
                    }
                    String streamsResp = Http.get(api + "&action=get_live_streams");
                    JSONArray streams = new JSONArray(streamsResp);
                    final List<Channel> list = new ArrayList<>();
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
                    if (save) {
                        prefs.edit().putString("type", "xtream")
                                .putString("host", base).putString("user", user).putString("pass", pass).apply();
                    }
                    ui.post(new Runnable() {
                        public void run() {
                            setBusy(false);
                            allChannels.clear();
                            allChannels.addAll(list);
                            cats.clear();
                            cats.add(new String[]{"", "All"});
                            for (Map.Entry<String, String> e : catMap.entrySet()) {
                                cats.add(new String[]{e.getKey(), e.getValue()});
                            }
                            selectedCat = "";
                            selectedCatName = "All";
                            catAdapter.notifyDataSetChanged();
                            applyFilter();
                            setStatus(allChannels.size() + " channels loaded");
                        }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        public void run() {
                            setBusy(false);
                            setStatus("Error: " + t.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void loadM3u(final String url, final boolean save) {
        showList();
        setBusy(true);
        setStatus("Loading M3U...");
        new Thread(new Runnable() {
            public void run() {
                try {
                    String text = Http.get(url.trim());
                    final List<Channel> list = M3UParser.parse(text);
                    if (list.isEmpty()) throw new Exception("No channels found in M3U");
                    if (save) prefs.edit().putString("type", "m3u").putString("m3u", url.trim()).apply();
                    ui.post(new Runnable() {
                        public void run() {
                            setBusy(false);
                            allChannels.clear();
                            allChannels.addAll(list);
                            cats.clear();
                            cats.add(new String[]{"", "All"});
                            Map<String, String> groups = new LinkedHashMap<>();
                            for (Channel c : list) {
                                if (c.group != null && !c.group.isEmpty() && !groups.containsKey(c.group)) {
                                    groups.put(c.group, c.group);
                                }
                            }
                            for (String g : groups.keySet()) cats.add(new String[]{g, g});
                            selectedCat = "";
                            selectedCatName = "All";
                            catAdapter.notifyDataSetChanged();
                            applyFilter();
                            setStatus(allChannels.size() + " channels loaded");
                        }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        public void run() {
                            setBusy(false);
                            setStatus("Error: " + t.getMessage());
                        }
                    });
                }
            }
        }).start();
    }

    private void applyFilter() {
        shown.clear();
        for (Channel c : allChannels) {
            if (!selectedCat.isEmpty() && !selectedCat.equals(c.group)) continue;
            if (!query.isEmpty() && !c.name.toLowerCase().contains(query)) continue;
            shown.add(c);
        }
        if (chHeader != null) {
            chHeader.setText(selectedCatName + "  -  " + shown.size() + " channels");
        }
        chAdapter.notifyDataSetChanged();
    }

    private void openPlayer(int index) {
        Store.playList = new ArrayList<>(shown);
        Intent i = new Intent(this, PlayerActivity.class);
        i.putExtra("index", index);
        startActivity(i);
    }

    private class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView tv;

            VH(View v) {
                super(v);
                tv = (TextView) v;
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
            h.tv.setSelected(selectedCat.equals(c[0]));
            h.tv.setOnClickListener(new View.OnClickListener() {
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
            TextView num;
            ImageView logo;

            VH(View v) {
                super(v);
                name = v.findViewById(R.id.chName);
                num = v.findViewById(R.id.chNum);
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
            h.logo.setTag(null);
            if (c.logo != null && !c.logo.isEmpty()) {
                ImageLoader.load(h.logo, c.logo);
            } else {
                h.logo.setImageDrawable(null);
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
