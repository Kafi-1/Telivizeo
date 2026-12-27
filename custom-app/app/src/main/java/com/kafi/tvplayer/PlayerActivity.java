package com.kafi.tvplayer;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.exoplayer2.ExoPlayer;
import com.google.android.exoplayer2.MediaItem;
import com.google.android.exoplayer2.PlaybackException;
import com.google.android.exoplayer2.Player;
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory;
import com.google.android.exoplayer2.ui.PlayerView;
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource;

import java.util.List;

import javax.net.ssl.SSLException;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView titleView;
    private TextView subView;
    private List<Channel> list;
    private int index;
    private boolean useFallback = false;
    private boolean controllerVisible = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.playerView);
        titleView = findViewById(R.id.playerTitle);
        subView = findViewById(R.id.playerSub);
        list = Store.playList;
        index = getIntent().getIntExtra("index", 0);
        if (list == null || list.isEmpty()) {
            finish();
            return;
        }
        if (index < 0 || index >= list.size()) index = 0;

        DefaultHttpDataSource.Factory httpFactory = new DefaultHttpDataSource.Factory()
                .setUserAgent("Mozilla/5.0 (Linux; Android) TVPlayer")
                .setAllowCrossProtocolRedirects(true);
        DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(httpFactory);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(mediaSourceFactory)
                .build();
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override
            public void onPlayerError(PlaybackException error) {
                Channel c = list.get(index);
                if (!useFallback && c.fallbackUrl != null && !c.fallbackUrl.isEmpty()) {
                    useFallback = true;
                    playCurrent();
                } else {
                    Toast.makeText(PlayerActivity.this, friendlyError(error), Toast.LENGTH_LONG).show();
                }
            }
        });
        playCurrent();
    }

    private static String friendlyError(PlaybackException error) {
        Throwable t = error.getCause();
        while (t != null) {
            if (t instanceof SSLException) {
                return "SSL/TLS error - server needs TLS 1.2+";
            }
            t = t.getCause();
        }
        return "Play error: " + error.getErrorCodeName();
    }

    private void playCurrent() {
        Channel c = list.get(index);
        titleView.setText(c.name);
        if (subView != null) {
            String g = (c.group == null || c.group.isEmpty()) ? "Live TV" : c.group;
            subView.setText(g + "  •  CH " + (index + 1) + "/" + list.size());
        }
        String url = (useFallback && c.fallbackUrl != null && !c.fallbackUrl.isEmpty()) ? c.fallbackUrl : c.url;
        player.setMediaItem(MediaItem.fromUri(url));
        player.prepare();
        player.play();
    }

    private void switchChannel(int delta) {
        index = (index + delta + list.size()) % list.size();
        useFallback = false;
        playCurrent();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                switchChannel(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                switchChannel(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_MENU:
                controllerVisible = !controllerVisible;
                if (controllerVisible) playerView.showController();
                else playerView.hideController();
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (player != null) player.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
