package tvz;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;

import android.content.Context;

public class CrashLog implements Thread.UncaughtExceptionHandler {
    private static Context ctx;
    private final Thread.UncaughtExceptionHandler prev;

    public CrashLog() {
        this.prev = Thread.getDefaultUncaughtExceptionHandler();
    }

    public static void install(Context c) {
        ctx = c;
        Thread.setDefaultUncaughtExceptionHandler(new CrashLog());
    }

    @Override
    public void uncaughtException(Thread t, Throwable e) {
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            pw.println("TIME: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            pw.println("THREAD: " + t.getName());
            pw.println("ANDROID: " + android.os.Build.VERSION.RELEASE + " SDK " + android.os.Build.VERSION.SDK_INT);
            e.printStackTrace(pw);
            Throwable c = e.getCause();
            if (c != null) {
                pw.println("--- CAUSE ---");
                c.printStackTrace(pw);
            }
            pw.flush();
            String text = sw.toString();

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
        fw.write("\n==========\n");
        fw.flush();
        fw.close();
    }
}
