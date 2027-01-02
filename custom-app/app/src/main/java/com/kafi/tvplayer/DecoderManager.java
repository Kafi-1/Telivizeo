package com.kafi.tvplayer;

import android.app.ActivityManager;
import android.content.Context;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultRenderersFactory;

import java.util.ArrayList;
import java.util.List;

@OptIn(markerClass = UnstableApi.class)
public final class DecoderManager {
    private DecoderManager() {
    }

    public static DefaultRenderersFactory createRenderersFactory(Context ctx) {
        DefaultRenderersFactory f = new DefaultRenderersFactory(ctx);
        // Hardware (MediaCodec) renderers are tried first. On decoder init failure the
        // player falls back to the next candidate (software decoder if available).
        f.setEnableDecoderFallback(true);
        // If an extension renderer (e.g. media3 ffmpeg audio decoder) is ever packaged,
        // it is appended after the platform renderers, so hardware decoding stays preferred.
        f.setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON);
        return f;
    }

    public static boolean isLowRam(Context ctx) {
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return false;
            if (am.isLowRamDevice()) return true;
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            return mi.totalMem > 0 && mi.totalMem < 1536L * 1024 * 1024;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    public static List<String> decodersFor(String mime) {
        List<String> out = new ArrayList<>();
        if (mime == null || mime.isEmpty()) return out;
        try {
            if (Build.VERSION.SDK_INT >= 21) {
                for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                    if (info.isEncoder()) continue;
                    for (String t : info.getSupportedTypes()) {
                        if (mime.equalsIgnoreCase(t)) {
                            out.add(info.getName());
                            break;
                        }
                    }
                }
            } else {
                int n = MediaCodecList.getCodecCount();
                for (int i = 0; i < n; i++) {
                    MediaCodecInfo info = MediaCodecList.getCodecInfoAt(i);
                    if (info.isEncoder()) continue;
                    for (String t : info.getSupportedTypes()) {
                        if (mime.equalsIgnoreCase(t)) {
                            out.add(info.getName());
                            break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
