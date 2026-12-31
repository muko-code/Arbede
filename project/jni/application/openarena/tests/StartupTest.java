package com.mukocode.arbede;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.mukocode.arbede.MenuState.*;

public final class StartupTest {
    private static void entry(ZipOutputStream zip, String name, String content) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static void catalog() throws Exception {
        Path dir = Files.createTempDirectory("arbede");
        Path bad = dir.resolve("partial.pk3"), pack = dir.resolve("maps.PK3");
        try {
            Files.createFile(bad);
            ArenaCatalog stock = ArenaCatalog.read(dir.toFile());
            assert stock.models.contains("ayumi") && stock.supports("oa_dm1", 0);
            assert stock.supports("oa_ctf4ish", 4) && !stock.supports("oa_ctf4ish", 0);
            for (int i = 0; i <= 12; i++) {
                int mode = i;
                assert stock.maps.keySet().stream().anyMatch(map -> stock.supports(map, mode));
            }
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pack))) {
                entry(zip, "scripts/arenas.txt", "{map arena1 type \"ffa team\"} // {map ghost}");
                entry(zip, "scripts/test.arena", "{\"map\" \"arena1\" type \"lms, dom\"}\n"
                        + "{ map arena2 type ctf } {map \"bad;quit\"} {map missing}");
                entry(zip, "maps/arena1.bsp", "");
                entry(zip, "maps/arena2.bsp", "");
                entry(zip, "maps/unlisted.bsp", "");
                entry(zip, "levelshots/Arena1.JPG", "");
                entry(zip, "levelshots/arena2.tga", "");
                entry(zip, "models/players/robot/lower.md3", "");
            }
            ArenaCatalog live = ArenaCatalog.read(dir.toFile());
            assert ArenaCatalog.COLUMNS == 3 && live.shelf(-1).size() == 3;
            assert live.shots.get("arena1").entry.endsWith("JPG") && live.shots.containsKey("arena2");
            assert live.shelf(4).equals(java.util.List.of("arena2"));
            assert live.shelf(3).equals(java.util.List.of("arena1"));
            assert live.models.size() == 1 && live.models.contains("robot");
            assert live.maps.size() == 3 && live.supports("arena1", 3);
            assert live.maps.get("unlisted") == 0;
            assert live.supports("arena1", 10) && live.supports("arena1", 12);
            assert live.supports("arena2", 4) && !live.supports("arena2", 0);
        } finally {
            Files.deleteIfExists(pack);
            Files.deleteIfExists(bad);
            Files.delete(dir);
        }
    }

    private static void startup() throws Exception {
        String activity = Files.readString(Path.of("../../../java/MainActivity.java"));
        int create = activity.indexOf("void onCreate(");
        int content = activity.indexOf("setContentView(", create);
        assert create >= 0 && content > create && activity.indexOf("DimSystemStatusBar.dim(", create) > content
                : "Install the game content before hiding system bars";
        assert !activity.contains(".getInsetsController()") : "PhoneWindow may not have a DecorView yet";

        Path dir = Files.createTempDirectory("arbede-crash");
        Path file = dir.resolve("arbede_crash.txt");
        Thread.UncaughtExceptionHandler original = Thread.getDefaultUncaughtExceptionHandler();
        Throwable[] forwarded = new Throwable[1];
        try {
            Thread.setDefaultUncaughtExceptionHandler((thread, error) -> forwarded[0] = error);
            CrashReport report = CrashReport.install(dir.toFile());
            assert report == CrashReport.install(dir.toFile());
            assert report.read() == null;
            Error failure = new ExceptionInInitializerError(new IllegalArgumentException("örnek"));
            Thread worker = new Thread(() -> { throw failure; }, "test-launcher");
            worker.start();
            worker.join();
            assert forwarded[0] == failure && Files.isRegularFile(file);
            String trace = report.read();
            assert trace.contains("test-launcher") && trace.contains("ExceptionInInitializerError");
            assert trace.contains("Caused by: java.lang.IllegalArgumentException: örnek");
            assert trace.contains("StartupTest.startup") && trace.equals(report.read());
            report.clear();
            assert report.read() == null && !Files.exists(file);
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original);
            Files.deleteIfExists(file);
            Files.delete(dir);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!StartupTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        startup();
        catalog();
        MenuState menu = new MenuState();
        assert menu.page == LOADING && menu.items() == null && menu.back() == 0;
        menu.sync(HOME, false);
        assert menu.back() == QUIT && menu.items().length == 4;
        for (int page : new int[]{SINGLE, MULTI, OPTIONS}) {
            menu.open(page);
            if (page != SINGLE) {
                menu.open(page == MULTI ? HOST : EDITOR);
                assert menu.back() == 0 && menu.panel == page;
            }
            assert menu.back() == 0 && menu.panel == 0 && menu.page == HOME;
        }
        menu.sync(LEGACY, false);
        assert menu.items() == null && menu.back() == 0;
        menu.sync(HOME, false);
        menu.open(SINGLE);
        menu.sync(JOINING, false);
        assert menu.panel == 0 && menu.back() == LEAVE;
        menu.sync(MAP_LOADING, false);
        assert menu.back() == LEAVE;
        menu.sync(0, true);
        assert menu.page == GAME && menu.panel == 0 && menu.items() == null && menu.back() == 0;
        menu.open(CONTROLS);
        menu.open(EDITOR);
        menu.back();
        assert menu.panel == CONTROLS;
        menu.back();
        assert menu.page == GAME;
        menu.sync(PAUSE, false);
        assert menu.items().length == 5;
        for (int modal : new int[]{OPTIONS, EDITOR}) {
            menu.open(modal);
            assert menu.back() == 0 && menu.panel == 0;
            assert menu.page == PAUSE && menu.back() == RESUME;
        }
        menu.sync(0, true);
        menu.sync(PAUSE, false);
        menu.sync(HOME, false);
        assert menu.page == HOME && menu.back() == QUIT;
        System.out.println("Menu, startup and catalog checks passed");
    }
}
