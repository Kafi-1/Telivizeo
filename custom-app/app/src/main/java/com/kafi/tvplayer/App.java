package com.kafi.tvplayer;

import android.app.Application;
import android.content.Context;
import android.os.Process;
import android.util.Log;

import androidx.multidex.MultiDex;

import java.io.File;
import java.io.FileWriter;

import javax.net.ssl.HttpsURLConnection;

public class App extends Application {
    private static Context appContext;

    public static Context getAppContext() {
        return appContext;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    File f = new File("/sdcard/Extort/crash.txt");
                    File parent = f.getParentFile();
                    if (parent != null) parent.mkdirs();
                    FileWriter w = new FileWriter(f, false);
                    w.write("Thread: " + t.getName() + "\n");
                    w.write(Log.getStackTraceString(e));
                    w.close();
                } catch (Throwable ignored) {
                }
                if (prev != null) {
                    prev.uncaughtException(t, e);
                } else {
                    Process.killProcess(Process.myPid());
                    System.exit(1);
                }
            }
        });
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        appContext = base;
        System.setProperty("java.net.preferIPv4Stack", "true");
        try {
            HttpsURLConnection.setDefaultSSLSocketFactory(Tls.get());
        } catch (Throwable ignored) {
        }
        MultiDex.install(this);
    }
}
