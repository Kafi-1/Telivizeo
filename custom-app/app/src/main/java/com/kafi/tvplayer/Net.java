package com.kafi.tvplayer;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;

public class Net {
    private static volatile OkHttpClient client;

    public static OkHttpClient client() {
        if (client == null) {
            synchronized (Net.class) {
                if (client == null) {
                    OkHttpClient.Builder b = new OkHttpClient.Builder()
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(30, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .retryOnConnectionFailure(true);
                    try {
                        b.sslSocketFactory(Tls.get(), Tls.trustManager());
                    } catch (Throwable ignored) {
                    }
                    client = b.build();
                }
            }
        }
        return client;
    }
}
