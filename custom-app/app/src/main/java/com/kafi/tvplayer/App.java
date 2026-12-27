package com.kafi.tvplayer;

import android.app.Application;
import android.content.Context;

import androidx.multidex.MultiDex;

import javax.net.ssl.HttpsURLConnection;

public class App extends Application {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        System.setProperty("java.net.preferIPv4Stack", "true");
        try {
            HttpsURLConnection.setDefaultSSLSocketFactory(Tls.get());
        } catch (Throwable ignored) {
        }
        MultiDex.install(this);
    }
}
