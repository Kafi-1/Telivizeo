package com.kafi.tvplayer;

import android.content.Context;

import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSource;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;

@OptIn(markerClass = UnstableApi.class)
public final class PlaybackEngine {
    private static PlaybackEngine instance;

    private final Context appContext;
    private final boolean lowRam;
    private ExoPlayer player;
    private MediaSession session;
    private DataSource.Factory sharedDataSource;
    private PlaybackProfile currentProfile = PlaybackProfile.BALANCED;

    private PlaybackEngine(Context appContext) {
        this.appContext = appContext;
        this.lowRam = DecoderManager.isLowRam(appContext);
    }

    public static synchronized PlaybackEngine get(Context ctx) {
        if (instance == null) instance = new PlaybackEngine(ctx.getApplicationContext());
        return instance;
    }

    public boolean isLowRam() {
        return lowRam;
    }

    // Single shared player instance. Reused across channel switches, never created per channel.
    public synchronized ExoPlayer player() {
        if (player == null) {
            DefaultMediaSourceFactory mediaSourceFactory = new DefaultMediaSourceFactory(sharedDataSource());
            DefaultRenderersFactory renderersFactory = DecoderManager.createRenderersFactory(appContext);
            AudioAttributes audioAttributes = new AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build();
            player = new ExoPlayer.Builder(appContext)
                    .setRenderersFactory(renderersFactory)
                    .setMediaSourceFactory(mediaSourceFactory)
                    .setAudioAttributes(audioAttributes, true)
                    .setLoadControl(BufferManager.forProfile(currentProfile, lowRam))
                    .build();
        }
        return player;
    }

    // Switches the buffering profile. LoadControl cannot be swapped on a live ExoPlayer in
    // Media3 1.1.1, so the shared player is rebuilt only when the profile actually changes
    // (live <-> vod <-> local), which is rare. Returns the active player instance.
    public synchronized ExoPlayer applyProfile(PlaybackProfile profile) {
        if (player != null && profile == currentProfile) return player;
        currentProfile = profile;
        release();
        return player();
    }

    public synchronized DataSource.Factory sharedDataSource() {
        if (sharedDataSource == null) {
            sharedDataSource = CacheManager.dataSource(appContext, null, NetworkConfig.headers(null, null));
        }
        return sharedDataSource;
    }

    public DataSource.Factory dataSourceFor(Channel c) {
        if (c.userAgent.isEmpty() && c.referer.isEmpty() && c.cookie.isEmpty()) return sharedDataSource();
        return CacheManager.dataSource(appContext, c.userAgent, NetworkConfig.headers(c.referer, c.cookie));
    }

    // MediaSession exposes the player to system media buttons / external controllers.
    public synchronized MediaSession session() {
        if (session == null) {
            session = new MediaSession.Builder(appContext, player())
                    .setId("kafi-tvplayer")
                    .build();
        }
        return session;
    }

    public synchronized void release() {
        if (session != null) {
            try {
                session.release();
            } catch (Throwable ignored) {
            }
            session = null;
        }
        if (player != null) {
            try {
                player.release();
            } catch (Throwable ignored) {
            }
            player = null;
        }
    }
}
