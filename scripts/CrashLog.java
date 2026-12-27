package tvz;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.TextView;

public class CrashLog implements Thread.UncaughtExceptionHandler {
    private static Context ctx;
    private static volatile boolean handled = false;
    private final Thread.UncaughtExceptionHandler prev;

    public CrashLog() {
        this.prev = Thread.getDefaultUncaughtExceptionHandler();
    }

    public static void install(Context c) {
        ctx = c;
        Thread.setDefaultUncaughtExceptionHandler(new CrashLog());
        mark("install:done sdk=" + android.os.Build.VERSION.SDK_INT + " model=" + android.os.Build.MODEL);
        showPrevTrace();
    }

    public static void mark(String s) {
        String line = new SimpleDateFormat("HH:mm:ss.SSS").format(new Date()) + " " + s + "\n";
        try { writeText(new File("/sdcard/tvz_trace.log"), line); } catch (Throwable ignored) {}
        try {
            if (ctx != null) {
                File d = ctx.getExternalFilesDir("crash");
                if (d == null) d = ctx.getFilesDir();
                if (d != null) {
                    if (!d.exists()) d.mkdirs();
                    writeText(new File(d, "tvz_trace.log"), line);
                }
            }
        } catch (Throwable ignored) {}
        try { writeText(new File("/sdcard/Android/data/com.ottplay.ottplay/files/tvz_trace.log"), line); } catch (Throwable ignored) {}
    }

    private static void showPrevTrace() {
        String content = "";
        try {
            File f = new File("/sdcard/tvz_trace.log");
            if (f.exists()) {
                int len = (int) Math.min(f.length(), 8192);
                byte[] b = new byte[len];
                FileInputStream in = new FileInputStream(f);
                int n = in.read(b);
                in.close();
                content = new String(b, 0, Math.max(n, 0), "UTF-8");
                if (content.length() > 2500) content = content.substring(content.length() - 2500);
            }
        } catch (Throwable ignored) {}
        String msg = "TVZ STARTUP OK - screenshot this\n\n--- LAST RUN TRACE ---\n"
                + (content.length() == 0 ? "(no trace file)" : content);
        showOverlayText(msg);
        try { Thread.sleep(10000); } catch (Throwable ignored) {}
    }

    private static String buildText(Thread t, Throwable e) {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        pw.println("TIME: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        pw.println("THREAD: " + t.getName());
        pw.println("ANDROID: " + android.os.Build.VERSION.RELEASE + " SDK " + android.os.Build.VERSION.SDK_INT + " " + android.os.Build.MODEL);
        e.printStackTrace(pw);
        Throwable c = e.getCause();
        if (c != null) {
            pw.println("--- CAUSE ---");
            c.printStackTrace(pw);
        }
        pw.flush();
        return sw.toString();
    }

    private static void writeAll(String text) {
        try {
            File dir = null;
            try {
                if (ctx != null) {
                    dir = ctx.getExternalFilesDir("crash");
                    if (dir == null) dir = ctx.getFilesDir();
                }
            } catch (Throwable ignored) {}
            if (dir == null) dir = new File("/sdcard/Android/data/com.ottplay.ottplay/files/crash");
            try {
                if (!dir.exists()) dir.mkdirs();
                writeText(new File(dir, "tvz_crash.log"), text);
            } catch (Throwable ignored) {}
            try {
                writeText(new File("/sdcard/tvz_crash.log"), text);
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
    }

    private static void showOverlayText(final String text) {
        final String msg = text.length() > 3000 ? text.substring(0, 3000) : text;
        Runnable r = new Runnable() {
            public void run() {
                try {
                    if (ctx == null) return;
                    TextView tv = new TextView(ctx);
                    tv.setText(msg);
                    tv.setTextSize(11);
                    tv.setTextColor(0xFFFFFFFF);
                    tv.setBackgroundColor(0xE6000000);
                    tv.setPadding(40, 40, 40, 40);
                    WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
                    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                            PixelFormat.TRANSLUCENT);
                    wm.addView(tv, lp);
                } catch (Throwable ignored) {}
            }
        };
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                r.run();
            } else {
                new Handler(Looper.getMainLooper()).post(r);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void uncaughtException(Thread t, Throwable e) {
        boolean first = !handled;
        handled = true;
        String text = buildText(t, e);
        mark("UNCAUGHT thread=" + t.getName() + " " + e);
        writeAll(text);
        if (first) {
            showOverlayText("TELEVIZO CRASH - screenshot this\n\n" + text);
            try { Thread.sleep(60000); } catch (Throwable ignored) {}
        }
        if (prev != null && prev != this) {
            prev.uncaughtException(t, e);
        } else {
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }
    }

    private static void writeText(File f, String text) throws Exception {
        FileWriter fw = new FileWriter(f, true);
        fw.write(text);
        fw.flush();
        fw.close();
    }
}
