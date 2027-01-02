package com.kafi.tvplayer;

import androidx.annotation.OptIn;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.HttpDataSource;

import javax.net.ssl.SSLException;

@OptIn(markerClass = UnstableApi.class)
public final class PlaybackErrorHandler {

    public static final class Result {
        public final String message;
        public final boolean retryable;
        public final boolean tryFallback;
        public final long retryDelayMs;
        public final boolean authError;

        Result(String message, boolean retryable, boolean tryFallback, long retryDelayMs) {
            this(message, retryable, tryFallback, retryDelayMs, false);
        }

        Result(String message, boolean retryable, boolean tryFallback, long retryDelayMs, boolean authError) {
            this.message = message;
            this.retryable = retryable;
            this.tryFallback = tryFallback;
            this.retryDelayMs = retryDelayMs;
            this.authError = authError;
        }
    }

    private PlaybackErrorHandler() {
    }

    public static Result classify(PlaybackException error) {
        int http = httpStatus(error);
        int code = error != null ? error.errorCode : 0;

        if (http == 401 || http == 403) {
            return new Result("Authentication/permission error (HTTP " + http + "). Playlist token expired or access denied.", false, false, 0, true);
        }
        if (http == 404) {
            return new Result("Stream not found (HTTP 404). Source may be offline.", false, true, 0);
        }
        if (http == 429) {
            return new Result("Rate limited (HTTP 429). Retrying shortly...", true, false, 5000);
        }
        if (http >= 500 && http <= 599) {
            return new Result("Server error (HTTP " + http + "). Retrying...", true, false, 3000);
        }
        if (http >= 400 && http < 500) {
            return new Result("Request rejected (HTTP " + http + ").", false, true, 0);
        }

        if (hasDrmCause(error)) {
            return new Result("DRM error: license or content protection problem.", false, false, 0);
        }
        if (hasSslCause(error)) {
            return new Result("SSL/TLS error - server needs TLS 1.2+.", false, true, 0);
        }

        switch (code) {
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED:
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT:
                return new Result("Network problem. Reconnecting...", true, true, 3000);
            case PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND:
                return new Result("File not found.", false, true, 0);
            case PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED:
                return new Result("HTTP (cleartext) stream blocked by system.", false, false, 0);
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:
                return new Result("Server returned an error response.", true, true, 3000);
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED:
            case PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED:
                return new Result("Unsupported container or manifest format.", false, true, 0);
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED:
            case PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED:
                return new Result("Malformed stream container/manifest.", false, true, 0);
            case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES:
                return new Result("Codec/decoder not supported on this device.", false, false, 0);
            case PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED:
            case PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED:
                return new Result("Audio track failure. Trying next source...", false, true, 0);
            default:
                String name = error != null ? error.getErrorCodeName() : "unknown";
                return new Result("Playback error (" + name + ").", false, true, 0);
        }
    }

    private static int httpStatus(Throwable t) {
        while (t != null) {
            if (t instanceof HttpDataSource.InvalidResponseCodeException) {
                return ((HttpDataSource.InvalidResponseCodeException) t).responseCode;
            }
            t = t.getCause();
        }
        return 0;
    }

    private static boolean hasSslCause(Throwable t) {
        while (t != null) {
            if (t instanceof SSLException) return true;
            t = t.getCause();
        }
        return false;
    }

    private static boolean hasDrmCause(Throwable t) {
        while (t != null) {
            if (t instanceof androidx.media3.exoplayer.drm.DrmSession.DrmSessionException) return true;
            String cn = t.getClass().getName();
            if (cn.contains("MediaDrm")
                    || cn.contains("NotProvisionedException")
                    || cn.contains("DeniedByServerException")
                    || cn.contains("UnsupportedSchemeException")) {
                return true;
            }
            t = t.getCause();
        }
        return false;
    }
}
