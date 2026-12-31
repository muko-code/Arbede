package com.mukocode.arbede;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/** Private Java crash report retained until acknowledged on the next launch. */
final class CrashReport implements Thread.UncaughtExceptionHandler {
    private static final int DISPLAY_LIMIT = 96 * 1024;
    private static CrashReport instance;
    private final Thread.UncaughtExceptionHandler previous;
    private final File file;

    private CrashReport(File directory) {
        file = new File(directory, "arbede_crash.txt");
        previous = Thread.getDefaultUncaughtExceptionHandler();
    }

    static synchronized CrashReport install(File directory) {
        if (instance == null) {
            instance = new CrashReport(directory);
            Thread.setDefaultUncaughtExceptionHandler(instance);
        }
        return instance;
    }

    @Override public void uncaughtException(Thread thread, Throwable error) {
        try {
            save(thread, error);
        } finally {
            // Preserve Android's crash reporting and normal process termination.
            if (previous != null) previous.uncaughtException(thread, error);
            else error.printStackTrace();
        }
    }

    synchronized void save(Thread thread, Throwable error) {
        try (FileOutputStream stream = new FileOutputStream(file);
             PrintWriter out = new PrintWriter(stream)) {
            out.println("Arbede • " + thread.getName());
            error.printStackTrace(out);
        } catch (IOException | SecurityException ignored) {
            // A full or unavailable data partition must not hide the original error.
        }
    }

    synchronized String read() {
        if (!file.isFile()) return null;
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            long length = file.length();
            if (length == 0) return null;
            byte[] bytes = new byte[(int) Math.min(DISPLAY_LIMIT, length)];
            in.readFully(bytes);
            return new String(bytes, StandardCharsets.UTF_8)
                    + (length > DISPLAY_LIMIT ? "\n… Rapor kısaltıldı." : "");
        } catch (IOException | SecurityException ignored) {
            return null;
        }
    }

    void clear() {
        file.delete();
    }
}
