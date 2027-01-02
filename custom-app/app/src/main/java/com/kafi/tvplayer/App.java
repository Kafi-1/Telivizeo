package com.kafi.tvplayer;

import android.app.Application;
import android.content.Context;
import android.os.Process;
import android.util.Log;

import androidx.multidex.MultiDex;

import java.io.File;
import java.io.FileWriter;
import java.security.Security;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class App extends Application {
    private static final String TAG = "App";
    private static final long MAX_LOG_BYTES = 512L * 1024;
    private static Context appContext;

    public static Context getAppContext() {
        return appContext;
    }

    // Writes to /sdcard/Extort when possible (easy to read on-device), otherwise falls
    // back to the app's external files dir. Capped so the log never grows unbounded.
    private static void writeLog(String fileName, String content, boolean append) {
        try {
            File f = new File("/sdcard/Extort", fileName);
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            if (append && f.exists() && f.length() > MAX_LOG_BYTES) {
                new FileWriter(f, false).close();
            }
            FileWriter w = new FileWriter(f, append);
            try {
                w.write(content);
            } finally {
                w.close();
            }
            return;
        } catch (Throwable ignored) {
        }
        try {
            Context ctx = appContext;
            if (ctx == null) return;
            File dir = ctx.getExternalFilesDir(null);
            if (dir == null) return;
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, fileName);
            if (append && f.exists() && f.length() > MAX_LOG_BYTES) {
                new FileWriter(f, false).close();
            }
            FileWriter w = new FileWriter(f, append);
            try {
                w.write(content);
            } finally {
                w.close();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void logError(String tag, String msg, Throwable e) {
        Log.e(tag, msg, e);
        StringBuilder sb = new StringBuilder();
        sb.append(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()))
                .append(' ').append(tag).append(' ').append(msg).append('\n');
        if (e != null) sb.append(Log.getStackTraceString(e)).append('\n');
        sb.append('\n');
        writeLog("error.txt", sb.toString(), true);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        installCrashHandler();
        try {
            Security.insertProviderAt(org.conscrypt.Conscrypt.newProvider(), 1);
        } catch (Throwable e) {
            Log.e(TAG, "Conscrypt init failed", e);
        }
        try {
            javax.net.ssl.HttpsURLConnection.setDefaultSSLSocketFactory(Tls.get());
        } catch (Throwable e) {
            Log.e(TAG, "TLS init failed", e);
        }
    }

    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                writeLog("crash.txt", "Thread: " + t.getName() + "\n" + Log.getStackTraceString(e), false);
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
