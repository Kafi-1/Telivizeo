package com.kafi.tvplayer;

import android.media.MediaDrm;
import android.os.Build;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;

import java.util.LinkedHashMap;
import java.util.Map;

@OptIn(markerClass = UnstableApi.class)
public final class DrmManager {
    private DrmManager() {
    }

    public static boolean widevineSupported() {
        try {
            return MediaDrm.isCryptoSchemeSupported(C.WIDEVINE_UUID);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    public static String widevineSecurityLevel() {
        if (Build.VERSION.SDK_INT < 18) return "unknown";
        MediaDrm drm = null;
        try {
            if (!widevineSupported()) return "unavailable";
            drm = new MediaDrm(C.WIDEVINE_UUID);
            String level = drm.getPropertyString("securityLevel");
            return (level == null || level.isEmpty()) ? "unknown" : level;
        } catch (Throwable ignored) {
            return "unknown";
        } finally {
            if (drm != null) {
                try {
                    if (Build.VERSION.SDK_INT >= 28) drm.close();
                    else drm.release();
                } catch (Throwable ignored2) {
                }
            }
        }
    }

    // "Key:Value|Key2:Value2" -> header map. Credentials come from user playlist config only.
    public static Map<String, String> parseHeaders(String raw) {
        Map<String, String> out = new LinkedHashMap<>();
        if (raw == null) return out;
        for (String pair : raw.split("\\|")) {
            int c = pair.indexOf(':');
            if (c > 0) {
                String k = pair.substring(0, c).trim();
                String v = pair.substring(c + 1).trim();
                if (!k.isEmpty() && !v.isEmpty()) out.put(k, v);
            }
        }
        return out;
    }

    public static MediaItem.DrmConfiguration buildConfiguration(Channel c) {
        MediaItem.DrmConfiguration.Builder b = new MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                .setLicenseUri(c.licenseUrl.trim());
        Map<String, String> headers = parseHeaders(c.licenseHeaders);
        if (!headers.isEmpty()) b.setLicenseRequestHeaders(headers);
        return b.build();
    }
}
