package com.kafi.tvplayer;

import android.app.Application;
import android.content.Context;
import android.os.Process;
import android.util.Log;

import androidx.multidex.MultiDex;

import org.conscrypt.Conscrypt;

import java.io.File;
import java.io.FileWriter;
import java.security.Security;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

public class App extends Application {
    private static final String TAG = "App";
    private static Context appContext;

    public static Context getAppContext() {
        return appContext;
    }

    public static void logError(String tag, String msg, Throwable e) {
        Log.e(tag, msg, e);
        try {
            File f = new File("/sdcard/Extort/error.txt");
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            FileWriter w = new FileWriter(f, true);
            w.write(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + " " + tag + " " + msg + "\n");
            if (e != null) w.write(Log.getStackTraceString(e) + "\n");
            w.write("\n");
            w.close();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        installCrashHandler();
        try {
            Security.insertProviderAt(Conscrypt.newProvider(), 1);
        } catch (Throwable e) {
            Log.e(TAG, "Conscrypt init failed", e);
        }
        try {
            HttpsURLConnection.setDefaultSSLSocketFactory(Tls.get());
        } catch (Throwable e) {
            Log.e(TAG, "TLS init failed", e);
        }
    }

    private void installCrashHandler() {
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
        MultiDex.install(this);
    }
}
