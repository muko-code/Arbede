package com.mukocode.arbede;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.mukocode.arbede.GameOptions.*;

// From openarena/, with a JDK only:
// javac -d /tmp/arbede-test GameOptions.java ArenaCatalog.java LaunchConfig.java CrashReport.java tests/LauncherTest.java
// java -ea -cp /tmp/arbede-test com.mukocode.arbede.LauncherTest
public final class LauncherTest {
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
            for (int i = 0; i < MODES.length; i++) {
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
                entry(zip, "models/players/robot/lower.md3", "");
            }
            ArenaCatalog live = ArenaCatalog.read(dir.toFile());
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
        assert !activity.contains(".getInsetsController()") && !Files.readString(Path.of("LauncherActivity.java"))
                .contains(".getInsetsController()") : "PhoneWindow may not have a DecorView yet";

        assert savedIndex("1", 5) == 0 && savedIndex(-1, 5) == 0;
        assert savedIndex(5, 5) == 0 && savedIndex(4, 5) == 4;
        assert !validPreference("g_gametype", "13") && !validPreference("g_gametype", "2");
        assert !validPreference("g_spSkill", "0") && !validPreference("g_spSkill", 3);
        assert !validPreference("score", "1.5") && !validPreference("score", "999999999999");
        assert validPreference("g_spSkill", "5") && validPreference("g_gametype", "12");
        PLAYER.forEach((key, value) -> { assert validPreference(key, value) : key; });
        RULES.forEach((key, value) -> { assert validPreference(key, value) : key; });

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
            assert trace.contains("LauncherTest.startup") && trace.equals(report.read());
            report.clear();
            assert report.read() == null && !Files.exists(file);
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(original);
            Files.deleteIfExists(file);
            Files.delete(dir);
        }
    }

    public static void main(String[] args) throws Exception {
        if (!LauncherTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        startup();
        catalog();
        Map<String, String> prefs = new HashMap<>();
        prefs.put("g_spSkill", "5");
        prefs.put("name", "A B\";quit\n+exec evil");
        for (int mode = 0; mode < MODES.length; mode++) {
            if (mode == 2) continue;
            prefs.put("g_gametype", String.valueOf(mode));
            for (int bots = 0; bots <= 15; bots++) {
                prefs.put("bots", String.valueOf(bots));
                LaunchConfig launch = new LaunchConfig(MATCH, prefs::get);
                String cmd = launch.arguments(), cfg = launch.script();
                assert cmd.length() < 1024 && cmd.split("[+]").length < 32;
                assert cmd.contains("+set g_gametype " + mode + " ") && cmd.contains("+set bot_enable 1");
                assert cmd.contains("+set g_spSkill 5") && cmd.endsWith("+exec arbede_launch.cfg");
                assert cmd.contains("+set cg_thirdPerson 0") && cmd.contains("+set cg_fovAspectAdjust 1");
                assert cfg.contains("set name \"A Bquitexec evil\"") && !cfg.contains(";");
                assert cfg.contains("set " + (mode < 4 || mode == 10 ? "fraglimit" : "capturelimit") + " \"15\"");
                int total = bots == 0 ? 0 : mode == 1 ? 2 : bots + 1;
                assert cfg.endsWith("map oa_dm1\nset bot_minplayers \"" + total + "\"\n");
            }
        }
        prefs.put("g_gravity", "350");
        prefs.put("g_vampire", "0.25");
        prefs.put("cg_blood", "0");
        prefs.put("model", "ayumi");
        prefs.put("r_picmip", "2");
        LaunchConfig lan = new LaunchConfig(LAN, prefs::get);
        assert lan.arguments().contains("+set r_picmip 2");
        assert lan.script().contains("set g_gravity \"350\"");
        assert lan.script().contains("set g_vampire \"0.25\"");
        assert lan.script().contains("set cg_gibs \"0\"");
        assert lan.script().contains("set headmodel \"ayumi\"");
        assert lan.arguments().contains("+set dedicated 0 +set sv_pure 0");
        assert lan.script().endsWith("set bot_minplayers \"7\"\n");
        assert new LaunchConfig(CLASSIC, prefs::get).script().isEmpty();
        assert new LaunchConfig(CAREER, prefs::get).script().endsWith("arbede_career\n");
        assert new LaunchConfig(SERVERS, prefs::get).script().endsWith("arbede_servers\n");
        prefs.put("ip", "192.168.1.8:27960");
        assert new LaunchConfig(JOIN, prefs::get).script().endsWith("connect 192.168.1.8:27960\n");
        for (String ip : new String[]{"1.2.3.4:0", "1.2.3.4:65536", "256.2.3.4", "1.2.3.4;quit"})
            assert !address(ip);
        for (String key : new String[]{"map", "model", "ip", "cg_fov"}) {
            prefs.put(key, "0\nquit");
            try {
                new LaunchConfig(key.equals("ip") ? JOIN : MATCH, prefs::get);
                throw new AssertionError(key);
            } catch (IllegalArgumentException expected) {
                prefs.remove(key);
            }
        }
        System.out.println("Launcher checks passed");
    }
}
