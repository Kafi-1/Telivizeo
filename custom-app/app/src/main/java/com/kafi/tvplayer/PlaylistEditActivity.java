package com.kafi.tvplayer;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

public class PlaylistEditActivity extends AppCompatActivity {
    private EditText nameEd, urlEd, hostEd, userEd, passEd, intervalEd;
    private Button typeM3u, typeXtream;
    private LinearLayout m3uPanel, xtreamPanel;
    private String type = "m3u";
    private long editId = 0;
    private Playlist existing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist_edit);
        nameEd = findViewById(R.id.plName);
        urlEd = findViewById(R.id.plUrl);
        hostEd = findViewById(R.id.plHost);
        userEd = findViewById(R.id.plUser);
        passEd = findViewById(R.id.plPass);
        intervalEd = findViewById(R.id.plInterval);
        typeM3u = findViewById(R.id.btnTypeM3u);
        typeXtream = findViewById(R.id.btnTypeXtream);
        m3uPanel = findViewById(R.id.m3uPanel);
        xtreamPanel = findViewById(R.id.xtreamPanel);

        editId = getIntent().getLongExtra("id", 0);
        if (editId != 0) {
            for (Playlist p : PlaylistStore.getPlaylists(this)) {
                if (p.id == editId) {
                    existing = p;
                    break;
                }
            }
        }
        if (existing != null) {
            ((TextView) findViewById(R.id.editTitle)).setText("Edit Playlist");
            nameEd.setText(existing.name);
            urlEd.setText(existing.url);
            hostEd.setText(existing.host);
            userEd.setText(existing.user);
            passEd.setText(existing.pass);
            intervalEd.setText(String.valueOf(existing.intervalMin));
            setType(existing.type);
        } else {
            intervalEd.setText("5");
            setType("m3u");
        }

        typeM3u.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setType("m3u");
            }
        });
        typeXtream.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                setType("xtream");
            }
        });
        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.btnSave).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save();
            }
        });
    }

    private void setType(String t) {
        type = t;
        boolean m3u = "m3u".equals(t);
        m3uPanel.setVisibility(m3u ? View.VISIBLE : View.GONE);
        xtreamPanel.setVisibility(m3u ? View.GONE : View.VISIBLE);
        typeM3u.setBackgroundResource(m3u ? R.drawable.btn_primary_bg : R.drawable.btn_bg);
        typeXtream.setBackgroundResource(m3u ? R.drawable.btn_bg : R.drawable.btn_primary_bg);
    }

    private void save() {
        String name = nameEd.getText().toString().trim();
        if (name.isEmpty()) name = "Playlist";
        String url = urlEd.getText().toString().trim();
        String host = hostEd.getText().toString().trim();
        String user = userEd.getText().toString().trim();
        String pass = passEd.getText().toString().trim();
        if ("m3u".equals(type) && url.isEmpty()) {
            Toast.makeText(this, "M3U URL din", Toast.LENGTH_SHORT).show();
            return;
        }
        if ("xtream".equals(type) && (host.isEmpty() || user.isEmpty() || pass.isEmpty())) {
            Toast.makeText(this, "Host, username, password din", Toast.LENGTH_SHORT).show();
            return;
        }
        int interval = 5;
        try {
            interval = Integer.parseInt(intervalEd.getText().toString().trim());
        } catch (Exception ignored) {
        }
        if (interval < 1) interval = 5;

        List<Playlist> list = PlaylistStore.getPlaylists(this);
        Playlist pl = null;
        if (editId != 0) {
            for (Playlist x : list) {
                if (x.id == editId) {
                    pl = x;
                    break;
                }
            }
        }
        boolean isNew = false;
        if (pl == null) {
            pl = new Playlist();
            pl.id = System.currentTimeMillis();
            isNew = true;
        }
        pl.name = name;
        pl.type = type;
        pl.url = url;
        pl.host = host;
        pl.user = user;
        pl.pass = pass;
        pl.intervalMin = interval;
        if (isNew) {
            list.add(pl);
            PlaylistStore.setActiveId(this, pl.id);
        }
        PlaylistStore.savePlaylists(this, list);
        finish();
    }
}
