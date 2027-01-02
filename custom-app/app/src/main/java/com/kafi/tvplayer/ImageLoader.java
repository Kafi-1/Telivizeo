package com.kafi.tvplayer;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class ImageLoader {
    private static final LruCache<String, Bitmap> cache = new LruCache<>(200);
    private static final ExecutorService pool = Executors.newFixedThreadPool(4);
    private static final Handler main = new Handler(Looper.getMainLooper());

    public static void load(final ImageView iv, final String url) {
        if (url == null || url.isEmpty()) {
            iv.setImageDrawable(null);
            return;
        }
        try {
            final String key = url;
            Bitmap b = cache.get(key);
            if (b != null) {
                iv.setImageBitmap(b);
                return;
            }
            if (!key.equals(iv.getTag())) {
                iv.setImageDrawable(null);
                iv.setTag(key);
            }
            pool.execute(new Runnable() {
                public void run() {
                    Response resp = null;
                    try {
                        final OkHttpClient client = Net.client();
                        Request req = new Request.Builder()
                                .url(url)
                                .header("User-Agent", "Mozilla/5.0 (Linux; Android) TVPlayer")
                                .build();
                        resp = client.newCall(req).execute();
                        if (!resp.isSuccessful()) return;
                        ResponseBody body = resp.body();
                        if (body == null) return;
                        byte[] bytes = body.bytes();
                        final Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (bmp != null) {
                            cache.put(key, bmp);
                            main.post(new Runnable() {
                                public void run() {
                                    if (key.equals(iv.getTag())) iv.setImageBitmap(bmp);
                                }
                            });
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        if (resp != null) resp.close();
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }
}
