package com.kafi.tvplayer;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultLoadControl;

@OptIn(markerClass = UnstableApi.class)
public final class BufferManager {
    private BufferManager() {
    }

    public static DefaultLoadControl forProfile(PlaybackProfile profile, boolean lowRam) {
        switch (profile) {
            case LIVE_LOW_LATENCY:
                return new DefaultLoadControl.Builder()
                        .setBufferDurationsMs(5000, lowRam ? 12000 : 20000, 800, 1500)
                        .setPrioritizeTimeOverSizeThresholds(false)
                        .build();
            case LOCAL_MEDIA:
                return new DefaultLoadControl.Builder()
                        .setBufferDurationsMs(12000, lowRam ? 20000 : 30000, 400, 1000)
                        .setPrioritizeTimeOverSizeThresholds(true)
                        .build();
            case STABLE_STREAMING:
                return new DefaultLoadControl.Builder()
                        .setBufferDurationsMs(lowRam ? 20000 : 30000, lowRam ? 40000 : 60000, 2500, 5000)
                        .setPrioritizeTimeOverSizeThresholds(false)
                        .build();
            case BALANCED:
            default:
                return new DefaultLoadControl.Builder()
                        .setBufferDurationsMs(15000, lowRam ? 30000 : 50000, 1000, 2000)
                        .setPrioritizeTimeOverSizeThresholds(false)
                        .build();
        }
    }
}
