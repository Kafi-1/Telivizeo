package com.kafi.tvplayer;

import android.content.Context;

import androidx.annotation.OptIn;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DataSource;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;

import java.io.File;
import java.util.Map;

@OptIn(markerClass = UnstableApi.class)
public final class CacheManager {
    private static SimpleCache cache;
    private static boolean cacheFailed = false;

    private CacheManager() {
    }

    private static synchronized SimpleCache cacheOrNull(Context ctx) {
        if (cacheFailed) return null;
        if (cache == null) {
            try {
                long maxBytes = DecoderManager.isLowRam(ctx) ? 48L * 1024 * 1024 : 128L * 1024 * 1024;
                cache = new SimpleCache(new File(ctx.getCacheDir(), "media_cache"),
                        new LeastRecentlyUsedCacheEvictor(maxBytes),
                        new StandaloneDatabaseProvider(ctx));
            } catch (Throwable t) {
                cacheFailed = true;
                App.logError("CacheManager", "Cache init failed, running uncached", t);
                return null;
            }
        }
        return cache;
    }

    public static DataSource.Factory dataSource(Context ctx, String userAgent, Map<String, String> headers,
                                                boolean enableCache) {
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(NetworkConfig.userAgent(userAgent))
                .setConnectTimeoutMs(NetworkConfig.CONNECT_TIMEOUT_MS)
                .setReadTimeoutMs(NetworkConfig.READ_TIMEOUT_MS)
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(headers);

        DataSource.Factory network = http;
        if (enableCache) {
            SimpleCache c = cacheOrNull(ctx);
            if (c != null) {
                network = new CacheDataSource.Factory()
                        .setCache(c)
                        .setUpstreamDataSourceFactory(http)
                        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);
            }
        }
        // DefaultDataSource routes http(s) through network (optionally cached),
        // and file/content/assets to local data sources.
        return new DefaultDataSource.Factory(ctx, network);
    }
}
