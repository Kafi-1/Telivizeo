package com.kafi.tvplayer;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class PlaylistsActivity extends AppCompatActivity {
    private final List<Playlist> items = new ArrayList<>();
    private PlaylistAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlists);
        RecyclerView rv = findViewById(R.id.plList);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PlaylistAdapter();
        rv.setAdapter(adapter);
        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        findViewById(R.id.btnAdd).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(PlaylistsActivity.this, PlaylistEditActivity.class));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        items.clear();
        items.addAll(PlaylistStore.getPlaylists(this));
        adapter.notifyDataSetChanged();
    }

    private class PlaylistAdapter extends RecyclerView.Adapter<PlaylistAdapter.VH> {
        class VH extends RecyclerView.ViewHolder {
            TextView name, info, active;
            Button edit, delete;

            VH(View v) {
                super(v);
                name = v.findViewById(R.id.plName);
                info = v.findViewById(R.id.plInfo);
                active = v.findViewById(R.id.plActive);
                edit = v.findViewById(R.id.btnEdit);
                delete = v.findViewById(R.id.btnDelete);
            }
        }

        @NonNull
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_playlist, parent, false);
            return new VH(v);
        }

        public void onBindViewHolder(@NonNull VH h, final int pos) {
            final Playlist pl = items.get(pos);
            h.name.setText(pl.name);
            String detail = "xtream".equals(pl.type)
                    ? "Xtream Codes - " + pl.host
                    : "M3U - " + pl.url;
            h.info.setText(detail + "\nAuto update: " + pl.intervalMin + " min");
            h.active.setVisibility(pl.id == PlaylistStore.getActiveId(PlaylistsActivity.this)
                    ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    PlaylistStore.setActiveId(PlaylistsActivity.this, pl.id);
                    finish();
                }
            });
            h.edit.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Intent i = new Intent(PlaylistsActivity.this, PlaylistEditActivity.class);
                    i.putExtra("id", pl.id);
                    startActivity(i);
                }
            });
            h.delete.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(PlaylistsActivity.this)
                            .setTitle("Delete playlist")
                            .setMessage("Delete \"" + pl.name + "\"?")
                            .setPositiveButton("Delete", new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface d, int w) {
                                    deletePlaylist(pl.id);
                                }
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            });
        }

        public int getItemCount() {
            return items.size();
        }
    }

    private void deletePlaylist(long id) {
        List<Playlist> list = PlaylistStore.getPlaylists(this);
        List<Playlist> next = new ArrayList<>();
        for (Playlist p : list) {
            if (p.id != id) next.add(p);
        }
        PlaylistStore.savePlaylists(this, next);
        if (PlaylistStore.getActiveId(this) == id) {
            List<Playlist> after = PlaylistStore.getPlaylists(this);
            if (!after.isEmpty()) PlaylistStore.setActiveId(this, after.get(0).id);
        }
        reload();
    }
}
