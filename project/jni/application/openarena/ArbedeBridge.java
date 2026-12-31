package com.mukocode.arbede;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class ArbedeBridge {
    static final String COMMAND_LINE = "SDL_app +set cg_thirdPerson 0 +set cg_thirdPersonConfigOptionInSettings 0"
            + " +set cg_fovAspectAdjust 1 +set r_mode -2 +set r_customPixelAspect 1 +set r_fullscreen 1"
            + " +set net_enabled 3 +echo Arbede";

    static void libraryFailure(MainActivity game, UnsatisfiedLinkError error) {
        CrashReport.install(game.getFilesDir()).save(Thread.currentThread(), error);
        game.runOnUiThread(game::finish);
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
}
