package com.mukocode.arbede;

import android.os.Bundle;
import android.util.AtomicFile;
import android.util.Log;
import android.widget.Toast;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Runs only in :game, after SDL has chosen its data directory. */
final class ArbedeBridge {
    static volatile String commandLine = "SDL_app";

    static void libraryFailure(MainActivity game, UnsatisfiedLinkError error) {
        CrashReport.install(game.getFilesDir()).save(Thread.currentThread(), error);
        game.runOnUiThread(game::finish);
    }

    static boolean settings(MainActivity game) {
        return GameOptions.SDL.equals(game.getIntent().getStringExtra("route"));
    }

    // Keep installed data on its original app volume, even if free space has changed.
    static void selectStorage(MainActivity game) {
        File internal = game.getFilesDir();
        ArrayList<File> roots = new ArrayList<>();
        roots.add(internal);
        for (File dir : game.getExternalFilesDirs(null))
            if (dir != null && dir.canWrite()) roots.add(dir);
        File best = internal;
        File installed = null;
        for (File root : roots) {
            if (root.getAbsolutePath().equals(Globals.DataDir)) {
                installed = root;
                break;
            }
            if (installed == null && new File(root, DataDownloader.DOWNLOAD_FLAG_FILENAME + "0.flag").isFile())
                installed = root;
            if (Globals.DownloadToSdcard && root.getUsableSpace() >= best.getUsableSpace())
                best = root;
        }
        if (installed != null) best = installed;
        Globals.DataDir = best.getAbsolutePath();
        Globals.DownloadToSdcard = !best.equals(internal);
    }

    static boolean cached(MainActivity game, File root, int index) throws IOException {
        File base = new File(root, "baseoa");
        if (index == 0) {
            File[] packs = base.listFiles((dir, name) -> name.endsWith(".pk3"));
            if (packs == null) return false;
            for (File pack : packs) {
                try (ZipFile zip = new ZipFile(pack)) {
                    Enumeration<? extends ZipEntry> entries = zip.entries();
                    while (entries.hasMoreElements()) {
                        String path = entries.nextElement().getName();
                        if (path.startsWith("maps/") && path.endsWith(".bsp")) return true;
                    }
                } catch (IOException ignored) {
                    // Another pack may still contain the stock maps.
                }
            }
            return false;
        }
        // The download URL flag is unchanged when the APK ships a new QVM.
        String name = "pak7-android.pk3";
        try (InputStream asset = game.getAssets().open(name);
             DataInputStream installed = new DataInputStream(new FileInputStream(new File(base, name)))) {
            byte[] a = new byte[16384], b = new byte[a.length];
            int count;
            while ((count = asset.read(a)) != -1) {
                installed.readFully(b, 0, count);
                for (int i = 0; i < count; i++) if (a[i] != b[i]) return false;
            }
            return installed.read() == -1;
        }
    }

    static boolean prepare(MainActivity game, File root) {
        String route = game.getIntent().getStringExtra("route");
        Bundle options = game.getIntent().getBundleExtra("options");
        try {
            LaunchConfig launch = new LaunchConfig(route == null ? GameOptions.CLASSIC : route,
                    key -> options == null ? null : options.getString(key));
            if (!launch.script().isEmpty()) {
                AtomicFile config = new AtomicFile(new File(root, "baseoa/arbede_launch.cfg"));
                FileOutputStream out = config.startWrite();
                try {
                    out.write(launch.script().getBytes(StandardCharsets.UTF_8));
                    config.finishWrite(out);
                } catch (IOException e) {
                    config.failWrite(out);
                    throw e;
                }
            }
            commandLine = launch.arguments();
            return true;
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            Log.e("Arbede", "Launch configuration failed", e);
            game.runOnUiThread(() -> {
                Toast.makeText(game, "Başlangıç ayarları hazırlanamadı. Depolama alanını ve ayarları kontrol edin.",
                        Toast.LENGTH_LONG).show();
                game.finish();
            });
            return false;
        }
    }
}
