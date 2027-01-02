package com.kafi.tvplayer;

import android.content.DialogInterface;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.List;

@OptIn(markerClass = UnstableApi.class)
public class PlayerActivity extends AppCompatActivity {
    private static final int MAX_RETRIES = 3;
    private static final int LIVE_MAX_RETRIES = 5;
    private static final int[] ASPECT_MODES = {
            AspectRatioFrameLayout.RESIZE_MODE_FIT,
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    };

    private PlaybackEngine engine;
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView titleView;
    private TextView subView;
    private View titleOverlay;
    private List<Channel> list;
    private int index;
    private boolean useFallback = false;
    private boolean wasPlaying = false;
    private int retryCount = 0;
    private int refreshCount = 0;
    private boolean refreshing = false;
    private int aspectIndex = 0;
    private boolean isLive = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PlaybackDiagnostics diagnostics = new PlaybackDiagnostics();

    private final Runnable hideTitle = new Runnable() {
        public void run() {
            if (titleOverlay != null && !isInPip()) titleOverlay.setVisibility(View.GONE);
        }
    };

    private final Runnable resetRetries = new Runnable() {
        public void run() {
            retryCount = 0;
            refreshCount = 0;
        }
    };

    private final Runnable retryTask = new Runnable() {
        public void run() {
            if (player != null && list != null && !list.isEmpty()) playCurrent(true);
        }
    };

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int playbackState) {
            diagnostics.onStateChanged(playbackState);
            if (playbackState == Player.STATE_READY) {
                // Reset the retry budget only after a stable playback period.
                handler.removeCallbacks(resetRetries);
                handler.postDelayed(resetRetries, 20000L);
            } else {
                handler.removeCallbacks(resetRetries);
            }
        }

        @Override
        public void onPlayerError(PlaybackException error) {
            handleError(error);
        }

        @Override
        public void onTracksChanged(Tracks tracks) {
            SubtitleManager.applyStyle(PlayerActivity.this, playerView);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_player);
        playerView = findViewById(R.id.playerView);
        titleView = findViewById(R.id.playerTitle);
        subView = findViewById(R.id.playerSub);
        titleOverlay = findViewById(R.id.titleOverlay);
        list = Store.playList;
        index = getIntent().getIntExtra("index", 0);
        if (list == null || list.isEmpty()) {
            finish();
            return;
        }
        if (index < 0 || index >= list.size()) index = 0;

        engine = PlaybackEngine.get(this);
        player = engine.player();
        playerView.setPlayer(player);
        player.addListener(playerListener);
        engine.session();
        SubtitleManager.applyStyle(this, playerView);
        playCurrent(false);
    }

    private void playCurrent(boolean fromRetry) {
        if (player == null || list == null || list.isEmpty()) return;
        if (!fromRetry) {
            handler.removeCallbacks(retryTask);
            retryCount = 0;
            refreshCount = 0;
        }
        Channel c = list.get(index);
        titleView.setText(c.name);
        if (subView != null) {
            String g = (c.group == null || c.group.isEmpty()) ? "Live TV" : c.group;
            subView.setText(g + "  \u2022  CH " + (index + 1) + "/" + list.size());
        }
        if (titleOverlay != null) {
            titleOverlay.setVisibility(View.VISIBLE);
            handler.removeCallbacks(hideTitle);
            handler.postDelayed(hideTitle, 5000L);
        }
        PlaybackProfile profile = PlaybackProfile.forChannel(c);
        isLive = profile == PlaybackProfile.LIVE_LOW_LATENCY;
        ExoPlayer p = engine.applyProfile(profile);
        if (p != player) {
            if (player != null) player.removeListener(playerListener);
            player = p;
            playerView.setPlayer(player);
            player.addListener(playerListener);
            engine.session();
        }
        diagnostics.onPrepareRequested(profile);
        MediaSource source = SourceResolver.resolve(this, engine, c, useFallback, profile);
        player.setMediaSource(source);
        player.prepare();
        player.play();
        SubtitleManager.applyStyle(this, playerView);
    }

    private void handleError(PlaybackException error) {
        PlaybackErrorHandler.Result r = PlaybackErrorHandler.classify(error);
        diagnostics.onError(r.message);
        Channel c = list.get(index);
        App.logError("PlayerActivity", "Playback error code=" + error.getErrorCodeName()
                + " ch=" + c.name + " url=" + NetworkConfig.sanitizeUrl(SourceResolver.activeUrl(c, useFallback)), error);
        if (r.authError && !refreshing && refreshCount < 2) {
            refreshChannelAndRetry(c);
            return;
        }
        if (!useFallback && c.fallbackUrl != null && !c.fallbackUrl.isEmpty() && (r.tryFallback || r.retryable)) {
            useFallback = true;
            playCurrent(true);
            return;
        }
        int maxRetries = isLive ? LIVE_MAX_RETRIES : MAX_RETRIES;
        boolean canRetry = r.retryable || (isLive && !r.authError);
        if (canRetry && retryCount < maxRetries) {
            retryCount++;
            long delay = r.retryDelayMs > 0
                    ? Math.min(r.retryDelayMs * retryCount, 15000L)
                    : Math.min(2000L * retryCount, 10000L);
            Toast.makeText(this, r.message + " (attempt " + retryCount + "/" + maxRetries + ")", Toast.LENGTH_SHORT).show();
            handler.removeCallbacks(retryTask);
            handler.postDelayed(retryTask, delay);
            return;
        }
        Toast.makeText(this, r.message + " Play chaple abar chesta korbe.", Toast.LENGTH_LONG).show();
    }

    // Expiring stream tokens (e.g. Toffee) return 403 after a while. Re-fetch the active
    // playlist, swap in the fresh URL for this channel and retry automatically.
    private void refreshChannelAndRetry(final Channel stale) {
        refreshing = true;
        refreshCount++;
        Toast.makeText(this, "Stream link expire hoyeche — playlist refresh korchi...", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            public void run() {
                List<Channel> fresh = null;
                try {
                    Playlist pl = PlaylistStore.getActive(PlayerActivity.this);
                    fresh = PlaylistFetcher.fetch(PlayerActivity.this, pl);
                } catch (Throwable t) {
                    App.logError("PlayerActivity", "Playlist refresh failed", t);
                }
                final Channel match = PlaylistFetcher.findFresh(fresh, stale);
                runOnUiThread(new Runnable() {
                    public void run() {
                        refreshing = false;
                        if (isFinishing() || player == null) return;
                        if (match != null && match.url != null && !match.url.equals(stale.url)) {
                            stale.url = match.url;
                            stale.fallbackUrl = match.fallbackUrl;
                            stale.userAgent = match.userAgent;
                            stale.referer = match.referer;
                            stale.cookie = match.cookie;
                            useFallback = false;
                            Toast.makeText(PlayerActivity.this, "Fresh link pawa geche — abar try korchi", Toast.LENGTH_SHORT).show();
                            playCurrent(true);
                        } else {
                            Toast.makeText(PlayerActivity.this, "Fresh link pawa jayni. Reload korle update hobe, ba Play chapun.", Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
        }).start();
    }

    private void switchChannel(int delta) {
        index = (index + delta + list.size()) % list.size();
        useFallback = false;
        playCurrent(false);
    }

    private boolean isInPip() {
        return Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                if (controllerShown()) return super.onKeyDown(keyCode, event);
                switchChannel(-1);
                return true;
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                switchChannel(1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (controllerShown()) return super.onKeyDown(keyCode, event);
                switchChannel(1);
                return true;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                switchChannel(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (controllerShown()) playerView.hideController();
                else playerView.showController();
                return true;
            case KeyEvent.KEYCODE_MENU:
                showPlayerMenu();
                return true;
            case KeyEvent.KEYCODE_INFO:
                showDiagnostics();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (player != null) {
                    if (player.getPlayerError() != null) {
                        playCurrent(false);
                        return true;
                    }
                    if (player.isPlaying()) player.pause();
                    else player.play();
                }
                return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private boolean controllerShown() {
        return playerView != null && playerView.isControllerFullyVisible();
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (isInPictureInPictureMode) {
            if (playerView != null) playerView.hideController();
            if (titleOverlay != null) titleOverlay.setVisibility(View.GONE);
        } else if (titleOverlay != null) {
            titleOverlay.setVisibility(View.VISIBLE);
            handler.removeCallbacks(hideTitle);
            handler.postDelayed(hideTitle, 5000L);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (player != null && wasPlaying) player.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (player != null) {
            wasPlaying = player.getPlayWhenReady();
            if (!isInPip()) player.pause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        SubtitleManager.applyStyle(this, playerView);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(retryTask);
        handler.removeCallbacks(resetRetries);
        handler.removeCallbacks(hideTitle);
        if (player != null) {
            player.removeListener(playerListener);
            playerView.setPlayer(null);
        }
        if (engine != null) engine.release();
        player = null;
    }

    // ---- Player menu / tracks / diagnostics ----

    private void showPlayerMenu() {
        final String[] items = {
                "Audio tracks",
                "Subtitles",
                "Video quality",
                "Playback speed",
                "Aspect ratio: " + aspectName(),
                "Diagnostics",
                "Retry stream"
        };
        new AlertDialog.Builder(this)
                .setTitle("Player")
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        switch (which) {
                            case 0:
                                showAudioTracks();
                                break;
                            case 1:
                                showSubtitles();
                                break;
                            case 2:
                                showQuality();
                                break;
                            case 3:
                                showSpeed();
                                break;
                            case 4:
                                cycleAspect();
                                break;
                            case 5:
                                showDiagnostics();
                                break;
                            case 6:
                                playCurrent(false);
                                break;
                        }
                    }
                })
                .show();
    }

    private List<Tracks.Group> groupsOf(int type) {
        List<Tracks.Group> out = new ArrayList<>();
        Tracks tracks = player == null ? null : player.getCurrentTracks();
        if (tracks == null) return out;
        for (Tracks.Group g : tracks.getGroups()) {
            if (g.getType() == type && g.length > 0) out.add(g);
        }
        return out;
    }

    private static String trackLabel(Tracks.Group g, int i) {
        Format f = g.getTrackFormat(i);
        String base = (f.label != null && !f.label.isEmpty()) ? f.label
                : ((f.language != null && !f.language.isEmpty()) ? f.language : f.sampleMimeType);
        if (base == null || base.isEmpty()) base = "Track " + (i + 1);
        if (!g.isTrackSupported(i)) base += " (unsupported)";
        return base;
    }

    private static String qualityLabel(Tracks.Group g, int i) {
        Format f = g.getTrackFormat(i);
        if (f.height > 0) {
            return f.height + "p" + (f.bitrate > 0 ? " (" + (f.bitrate / 1000) + " kbps)" : "");
        }
        return trackLabel(g, i);
    }

    private void showAudioTracks() {
        final List<Tracks.Group> groups = groupsOf(C.TRACK_TYPE_AUDIO);
        final List<String> labels = new ArrayList<>();
        labels.add("Auto");
        for (Tracks.Group g : groups) {
            for (int i = 0; i < g.length; i++) {
                labels.add((g.isTrackSelected(i) ? "\u2713 " : "") + trackLabel(g, i));
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Audio track")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        TrackSelectionParameters.Builder p = player.getTrackSelectionParameters().buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO);
                        if (which > 0) {
                            int k = which - 1;
                            for (Tracks.Group g : groups) {
                                if (k < g.length) {
                                    p.setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), k));
                                    break;
                                }
                                k -= g.length;
                            }
                        }
                        player.setTrackSelectionParameters(p.build());
                    }
                })
                .show();
    }

    private void showQuality() {
        final List<Tracks.Group> groups = groupsOf(C.TRACK_TYPE_VIDEO);
        final List<String> labels = new ArrayList<>();
        labels.add("Auto");
        for (Tracks.Group g : groups) {
            for (int i = 0; i < g.length; i++) {
                labels.add((g.isTrackSelected(i) ? "\u2713 " : "") + qualityLabel(g, i));
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Video quality")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        TrackSelectionParameters.Builder p = player.getTrackSelectionParameters().buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_VIDEO);
                        if (which > 0) {
                            int k = which - 1;
                            for (Tracks.Group g : groups) {
                                if (k < g.length) {
                                    p.setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), k));
                                    break;
                                }
                                k -= g.length;
                            }
                        }
                        player.setTrackSelectionParameters(p.build());
                    }
                })
                .show();
    }

    private void showSpeed() {
        final String[] names = {"0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x"};
        final float[] speeds = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f};
        new AlertDialog.Builder(this)
                .setTitle("Playback speed")
                .setItems(names, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        player.setPlaybackSpeed(speeds[which]);
                    }
                })
                .show();
    }

    private void showSubtitles() {
        final List<Tracks.Group> groups = groupsOf(C.TRACK_TYPE_TEXT);
        final List<String> labels = new ArrayList<>();
        labels.add("Off");
        int count = 0;
        for (Tracks.Group g : groups) {
            for (int i = 0; i < g.length; i++) {
                labels.add((g.isTrackSelected(i) ? "\u2713 " : "") + trackLabel(g, i));
                count++;
            }
        }
        final int idxSizeUp = 1 + count;
        final int idxSizeDown = idxSizeUp + 1;
        final int idxColor = idxSizeUp + 2;
        final int idxLoad = idxSizeUp + 3;
        labels.add("Subtitle size +");
        labels.add("Subtitle size -");
        labels.add("Subtitle color");
        labels.add("Load subtitle from URL...");
        new AlertDialog.Builder(this)
                .setTitle("Subtitles")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) {
                            TrackSelectionParameters p = player.getTrackSelectionParameters().buildUpon()
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                    .build();
                            player.setTrackSelectionParameters(p);
                        } else if (which < idxSizeUp) {
                            TrackSelectionParameters.Builder p = player.getTrackSelectionParameters().buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT);
                            int k = which - 1;
                            for (Tracks.Group g : groups) {
                                if (k < g.length) {
                                    p.setOverrideForType(new TrackSelectionOverride(g.getMediaTrackGroup(), k));
                                    break;
                                }
                                k -= g.length;
                            }
                            player.setTrackSelectionParameters(p.build());
                        } else if (which == idxSizeUp) {
                            SubtitleManager.setScale(PlayerActivity.this, SubtitleManager.getScale(PlayerActivity.this) + 0.15f);
                            SubtitleManager.applyStyle(PlayerActivity.this, playerView);
                        } else if (which == idxSizeDown) {
                            SubtitleManager.setScale(PlayerActivity.this, SubtitleManager.getScale(PlayerActivity.this) - 0.15f);
                            SubtitleManager.applyStyle(PlayerActivity.this, playerView);
                        } else if (which == idxColor) {
                            SubtitleManager.cycleColor(PlayerActivity.this);
                            SubtitleManager.applyStyle(PlayerActivity.this, playerView);
                        } else if (which == idxLoad) {
                            promptSubtitleUrl();
                        }
                    }
                })
                .show();
    }

    private void promptSubtitleUrl() {
        final EditText ed = new EditText(this);
        ed.setHint("https://.../subtitle.srt");
        new AlertDialog.Builder(this)
                .setTitle("Load subtitle")
                .setView(ed)
                .setPositiveButton("Load", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String url = ed.getText().toString().trim();
                        if (url.isEmpty() || list == null || list.isEmpty()) return;
                        Channel c = list.get(index);
                        c.externalSubtitles.add(new String[]{url, "External"});
                        long pos = player.getCurrentPosition();
                        playCurrent(true);
                        if (pos > 0) player.seekTo(pos);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String aspectName() {
        switch (aspectIndex) {
            case 1:
                return "Fill";
            case 2:
                return "Zoom";
            default:
                return "Fit";
        }
    }

    private void cycleAspect() {
        aspectIndex = (aspectIndex + 1) % ASPECT_MODES.length;
        playerView.setResizeMode(ASPECT_MODES[aspectIndex]);
        Toast.makeText(this, "Aspect: " + aspectName(), Toast.LENGTH_SHORT).show();
    }

    private void showDiagnostics() {
        new AlertDialog.Builder(this)
                .setTitle("Diagnostics")
                .setMessage(diagnostics.report(engine, player))
                .setPositiveButton("OK", null)
                .show();
    }
}
