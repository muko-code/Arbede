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
            assert !stock.tiers.isEmpty() && stock.tiers.size() % ArenaCatalog.ARENAS_PER_TIER == 0;
            for (int i = 0; i <= 12; i++) {
                int mode = i;
                assert stock.maps.keySet().stream().anyMatch(map -> stock.supports(map, mode));
            }
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pack))) {
                entry(zip, "scripts/arenas.txt",
                        "{map arena1 longname \"^1Arena One\" type \"ffa single team\"} // {map ghost}\n"
                        + "{map arena2 longname \"Arena Two\" type \"ffa single\"}\n"
                        + "{map arena3 longname \"Arena Three\" type \"ffa single\"}\n"
                        + "{map arena4 longname \"Arena Four\" type \"ffa single\"}\n"
                        + "{map tier2a longname \"Tier Two A\" type \"ffa single\"}\n"
                        + "{map tier2b longname \"Tier Two B\" type \"ffa single\"}\n"
                        + "{map tier2c longname \"Tier Two C\" type \"ffa single\"}\n"
                        + "{map tier2d longname \"Tier Two D\" type \"ffa single\"}");
                entry(zip, "scripts/test.arena", "{\"map\" \"arena1\" type \"lms, dom\"}\n"
                        + "{ map ctf1 longname \"Space CTF\" type ctf } {map \"bad;quit\"} {map missing}");
                for (String m : new String[]{"arena1", "arena2", "arena3", "arena4",
                        "tier2a", "tier2b", "tier2c", "tier2d", "ctf1", "unlisted"})
                    entry(zip, "maps/" + m + ".bsp", "");
                entry(zip, "levelshots/Arena1.JPG", "");
                entry(zip, "levelshots/ctf1.tga", "");
                entry(zip, "models/players/robot/lower.md3", "");
            }
            ArenaCatalog live = ArenaCatalog.read(dir.toFile());
            // 3-row horizontal map carousel filtering and geometry checks (16:9 & 20:9).
            assert ArenaCatalog.ROWS == 3 && live.shelf(-1).size() == 10;
            assert live.shelf(0).size() == 8;
            assert live.shelf(3).equals(java.util.List.of("arena1"));
            assert live.shelf(4).equals(java.util.List.of("ctf1"));
            int[][] viewports = {
                    {1136, 400, 2}, // 16:9 compact (568x320dp @ 2x)
                    {1920, 720, 3}, // 16:9 standard (640x360dp @ 3x)
                    {2400, 720, 3}, // 20:9 standard (800x360dp @ 3x)
                    {2516, 798, 3}  // 20:9 large (915x412dp @ ~2.75x)
            };
            for (int[] vp : viewports) {
                int w = vp[0], h = vp[1], d = vp[2];
                ArenaCatalog.GridMetrics m = ArenaCatalog.GridMetrics.compute(
                        w, h, 12 * d, 4 * d, 7 * d, 6 * d, 30);
                assert m.rows == 3 && m.columns == 10;
                assert m.totalH <= h : "3 rows must fit without vertical clipping";
                assert m.cardH >= 50 * d && m.cardW > m.cardH;
                assert m.totalW > w : "Carousel must scroll horizontally when maps overflow";
                assert m.peekPx >= 12 * d && m.peekPx < m.cardW
                        : "Next column must peek cleanly from the right edge (" + m.peekPx + "px)";
            }
            ArenaCatalog.GridMetrics few = ArenaCatalog.GridMetrics.compute(1920, 720, 36, 12, 21, 18, 4);
            assert few.rows == 3 && few.columns == 2 && few.totalH <= 720 && few.peekPx == 0;
            assert live.displayName("arena1").equals("ARENA ONE");
            assert live.displayName("ctf1").equals("SPACE CTF");
            assert live.displayName("unlisted").equals("UNLISTED");
            assert live.shots.get("arena1").entry.endsWith("JPG") && live.shots.containsKey("ctf1");
            assert live.models.size() == 1 && live.models.contains("robot");
            assert live.maps.get("unlisted") == 0;
            assert live.supports("arena1", 10) && live.supports("arena1", 12);
            assert live.supports("ctf1", 4) && !live.supports("ctf1", 0);

            // Tier progression & lock rules (g_spScores1..5).
            assert live.tiers.size() == 8;
            ArenaCatalog.TierProgress fresh = new ArenaCatalog.TierProgress("\n\n\n\n\n3\n");
            assert fresh.skill == 3;
            assert fresh.unlockedTier(live.tiers) == 0;
            assert fresh.isUnlocked(live.tiers.get(0), live.tiers);
            assert fresh.isUnlocked(live.tiers.get(3), live.tiers);
            assert !fresh.isUnlocked(live.tiers.get(4), live.tiers);

            // Winning all 4 arenas in Tier 1 unlocks Tier 2.
            ArenaCatalog.TierProgress tier2 = new ArenaCatalog.TierProgress(
                    "\\l0\\1\\l1\\1\n\\l2\\1\n\\l3\\1\n\n\n4\n");
            assert tier2.skill == 4;
            assert tier2.bestRank(0) == 1 && tier2.bestSkill(2) == 2 && tier2.bestSkill(3) == 3;
            assert tier2.unlockedTier(live.tiers) == 1;
            assert tier2.isUnlocked(live.tiers.get(4), live.tiers);
            assert tier2.isUnlocked(live.tiers.get(7), live.tiers);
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

        String panelSrc = Files.readString(Path.of("TacticalPanel.java"));
        assert panelSrc.contains("registerOnBackInvokedCallback") : "Predictive Back callback must remain wired";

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

    private static void creativeVisibilityAndBack() {
        MenuState menu = new MenuState();
        assert menu.page == LOADING && menu.items() == null && menu.back() == 0;
        assert !menu.showCreativeTools();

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

        // Normal Mod match: Creative Tools MUST remain hidden in Pause Menu.
        menu.sync(HOME, false);
        menu.open(SINGLE);
        menu.beginMatch(false, false, false, false, null);
        menu.sync(MAP_LOADING, false);
        assert menu.panel == 0 && menu.back() == LEAVE && !menu.showCreativeTools();
        menu.sync(0, true);
        assert menu.page == GAME && menu.consumeCreativeEntry() == null && !menu.showCreativeTools();
        menu.sync(PAUSE, false);
        assert menu.items().length == 5 && !menu.showCreativeTools();
        assert !menu.toggleGod() && !menu.toggleNoclip();

        // LAN / Multiplayer match: Creative Tools MUST remain hidden in Pause Menu.
        menu.sync(HOME, false);
        menu.open(MULTI);
        menu.beginMatch(false, false, false, false, null);
        menu.sync(JOINING, false);
        assert menu.back() == LEAVE && !menu.showCreativeTools();
        menu.sync(0, true);
        menu.sync(PAUSE, false);
        assert !menu.showCreativeTools();

        // Özel Oda (Creative) match: entry commands queued, Creative Tools visible ONLY in Pause Menu.
        menu.sync(HOME, false);
        menu.open(SINGLE);
        menu.beginMatch(true, true, false, true, "god\ngive all\n");
        menu.sync(MAP_LOADING, false);
        assert !menu.showCreativeTools();
        menu.sync(0, true);
        assert !menu.showCreativeTools();
        assert "god\ngive all\n".equals(menu.consumeCreativeEntry());
        assert menu.consumeCreativeEntry() == null;
        menu.sync(PAUSE, false);
        assert menu.showCreativeTools() && menu.creativeGod && !menu.creativeNoclip;
        assert !menu.toggleGod() && menu.toggleNoclip();
        menu.onRestart();
        menu.sync(0, true);
        assert "noclip\ngive all\n".equals(menu.consumeCreativeEntry());

        // Returning to HOME clears creative session state.
        menu.sync(HOME, false);
        assert !menu.creativeMatch && !menu.showCreativeTools();

        // Predictive Back nesting inside GAME & PAUSE panels.
        menu.sync(0, true);
        menu.open(CONTROLS);
        menu.open(EDITOR);
        menu.back();
        assert menu.panel == CONTROLS;
        menu.back();
        assert menu.page == GAME && menu.panel == 0;
        menu.sync(PAUSE, false);
        for (int modal : new int[]{OPTIONS, EDITOR}) {
            menu.open(modal);
            assert menu.back() == 0 && menu.panel == 0;
            assert menu.page == PAUSE && menu.back() == RESUME;
        }
        // Career & About panels return cleanly to HOME via back().
        menu.sync(HOME, false);
        for (int info : new int[]{CAREER, ABOUT}) {
            menu.open(info);
            assert menu.panel == info && menu.back() == 0 && menu.panel == 0 && menu.page == HOME;
        }
        assert menu.page == HOME && menu.back() == QUIT;
    }

    private static java.util.Map<String, Integer> readXmlKeys(Path file) throws Exception {
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        var doc = factory.newDocumentBuilder().parse(file.toFile());
        var keys = new java.util.TreeMap<String, Integer>();
        var strings = doc.getElementsByTagName("string");
        for (int i = 0; i < strings.getLength(); i++) {
            var el = (org.w3c.dom.Element) strings.item(i);
            keys.put("string:" + el.getAttribute("name"), 1);
        }
        var arrays = doc.getElementsByTagName("string-array");
        for (int i = 0; i < arrays.getLength(); i++) {
            var el = (org.w3c.dom.Element) arrays.item(i);
            keys.put("array:" + el.getAttribute("name"), el.getElementsByTagName("item").getLength());
        }
        return keys;
    }

    private static void careerBrandAndLocalization() throws Exception {
        // Real CareerStats starts at 0, accumulates, persists across reloads, and resets cleanly.
        android.content.SharedPreferences prefs = new android.content.SharedPreferences();
        CareerStats fresh = CareerStats.load(prefs);
        assert fresh.matches == 0 && fresh.wins == 0 && fresh.score == 0 && fresh.deaths == 0 && fresh.bestScore == 0;
        assert fresh.kdText().equals("0.00") && fresh.winRatePercent() == 0;
        CareerStats.record(prefs, 1, 1, 15, 5, 15);
        CareerStats.record(prefs, 1, 0, 8, 10, 8);
        CareerStats loaded = CareerStats.load(prefs);
        assert loaded.matches == 2 && loaded.wins == 1 && loaded.score == 23 && loaded.deaths == 15 && loaded.bestScore == 15;
        assert loaded.winRatePercent() == 50 && loaded.kdText().equals("1.53");
        CareerStats.reset(prefs);
        assert CareerStats.load(prefs).matches == 0 && CareerStats.load(prefs).bestScore == 0;
        assert CareerStats.GITHUB_URL.equals("https://github.com/muko-code/Arbede");

        // Every TR string and string-array has an exact EN counterpart with matching item counts.
        for (String name : new String[]{"arbede_menu.xml", "arbede_controls.xml", "arbede_panels.xml"}) {
            var tr = readXmlKeys(Path.of("res/values/" + name));
            var en = readXmlKeys(Path.of("res/values-en/" + name));
            assert !tr.isEmpty() && tr.equals(en) : "TR/EN resource mismatch in " + name + ": " + tr + " vs " + en;
        }

        // Brand name & package ID red-line guard + Adaptive Icon files.
        String cfg = Files.readString(Path.of("AndroidAppSettings.cfg"));
        assert cfg.contains("AppName=\"MeydanArbedesi\"") : "AppName must be MeydanArbedesi";
        assert cfg.contains("AppFullName=com.mukocode.arbede") : "AppFullName must not change";
        assert Files.isRegularFile(Path.of("res/mipmap-anydpi-v26/ic_launcher.xml"));
        assert Files.isRegularFile(Path.of("res/mipmap-anydpi-v26/ic_launcher_round.xml"));
        for (String d : new String[]{"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"}) {
            assert Files.isRegularFile(Path.of("res/mipmap-" + d + "/ic_launcher.png"));
            assert Files.isRegularFile(Path.of("res/mipmap-" + d + "/ic_launcher_round.png"));
            assert Files.isRegularFile(Path.of("res/mipmap-" + d + "/ic_launcher_foreground.png"));
            assert Files.isRegularFile(Path.of("res/drawable-" + d + "/icon.png"));
        }

        // Lifecycle surface recovery & GLES 3.0 -> 2.0 fallback guards.
        String glView = Files.readString(Path.of("../../../java/GLSurfaceView_SDL.java"));
        assert glView.contains("destroySurface()") && glView.contains("hasContext()");
        assert glView.contains("EGL_OPENGL_ES3_BIT") && glView.contains("EGL_OPENGL_ES2_BIT");
        assert cfg.contains("NeedGles2=y") && cfg.contains("NeedGles3=y");
        String manifest = Files.readString(Path.of("../../../AndroidManifestTemplate.xml"));
        assert manifest.contains("android:glEsVersion=\"0x00020000\" android:required=\"true\"");
        assert !manifest.contains("android:glEsVersion=\"0x00030000\"");
        String buildSh = Files.readString(Path.of("AndroidBuild.sh"));
        assert buildSh.contains("USE_GLES2=1") && buildSh.contains("-lGLESv2") && !buildSh.contains("-lGLESv1_CM");

        // Phase 6B: background music compatibility, USAGE_GAME AudioAttributes, Zero-GC & JNI hygiene.
        String audioFocus = Files.readString(Path.of("../../../java/GameAudioFocus.java"));
        assert !audioFocus.contains("requestAudioFocus") && !audioFocus.contains("AUDIOFOCUS_GAIN")
                : "Game must not steal exclusive audio focus from background music";
        String audioJava = Files.readString(Path.of("../../../java/Audio.java"));
        assert audioJava.contains("AudioAttributes.USAGE_GAME") && audioJava.contains("AudioTrack.Builder");
        String overlaySrc = Files.readString(Path.of("TouchOverlay.java"));
        assert overlaySrc.contains("drainStatsInto(statScratch)") && overlaySrc.contains("framePending");
        String sdlAudio = Files.readString(Path.of("../../sdl-1.2/src/audio/android/SDL_androidaudio.c"));
        assert sdlAudio.contains("DeleteLocalRef") && sdlAudio.contains("JavaStartRecording");
        String openalAndroid = Files.readString(Path.of("../../openal/src/Alc/android.c"));
        assert openalAndroid.contains("USAGE_GAME") && openalAndroid.contains("DeleteLocalRef");

        // Phase 6C: DisplayFps persistence, LTPO Display.Mode & Surface.setFrameRate policy, VSync sync.
        android.content.SharedPreferences fpsPrefs = new android.content.SharedPreferences();
        assert DisplayFps.load(fpsPrefs) == DisplayFps.FPS_60;
        assert DisplayFps.save(fpsPrefs, DisplayFps.FPS_120) == DisplayFps.FPS_120;
        assert DisplayFps.load(fpsPrefs) == DisplayFps.FPS_120;
        assert DisplayFps.save(fpsPrefs, DisplayFps.FPS_UNLIMITED) == DisplayFps.FPS_UNLIMITED;
        assert DisplayFps.load(fpsPrefs) == DisplayFps.FPS_UNLIMITED;
        assert DisplayFps.normalize(77) == DisplayFps.FPS_60;
        assert DisplayFps.indexOf(DisplayFps.FPS_90) == 1 && DisplayFps.fromIndex(3) == DisplayFps.FPS_UNLIMITED;
        assert DisplayFps.preferredSwapInterval(DisplayFps.FPS_60) == 0;
        assert DisplayFps.preferredSwapInterval(DisplayFps.FPS_90) == 0;
        assert DisplayFps.preferredSwapInterval(DisplayFps.FPS_120) == 0;
        assert DisplayFps.preferredSwapInterval(DisplayFps.FPS_UNLIMITED) == 0;
        assert DisplayFps.shouldBypassSoftwarePacing(1, 60, 60f);
        assert DisplayFps.shouldBypassSoftwarePacing(1, 120, 120f);
        assert !DisplayFps.shouldBypassSoftwarePacing(1, 60, 120f);
        assert !DisplayFps.shouldBypassSoftwarePacing(0, 60, 60f);
        assert !DisplayFps.shouldBypassSoftwarePacing(1, 0, 120f);
        assert DisplayFps.isFixedSourceFrameRate(DisplayFps.FPS_90);
        assert !DisplayFps.isFixedSourceFrameRate(DisplayFps.FPS_UNLIMITED);
        assert DisplayFps.targetFrameRateHz(DisplayFps.FPS_90, 120f) == 90f;
        assert DisplayFps.targetFrameRateHz(DisplayFps.FPS_120, 60f) == 60f;
        assert DisplayFps.targetFrameRateHz(DisplayFps.FPS_UNLIMITED, 144f) == 144f;

        float[] modeHz = { 60f, 90f, 120f, 144f };
        int[] modeW = { 1080, 1080, 1080, 720 };
        int[] modeH = { 2400, 2400, 2400, 1600 };
        assert DisplayFps.pickDisplayModeIndex(DisplayFps.FPS_60, modeHz, modeW, modeH, 1080, 2400) == 0;
        assert DisplayFps.pickDisplayModeIndex(DisplayFps.FPS_90, modeHz, modeW, modeH, 1080, 2400) == 1;
        assert DisplayFps.pickDisplayModeIndex(DisplayFps.FPS_120, modeHz, modeW, modeH, 1080, 2400) == 2;
        assert DisplayFps.pickDisplayModeIndex(DisplayFps.FPS_UNLIMITED, modeHz, modeW, modeH, 1080, 2400) == 2;
        assert glView.contains("setFrameRate") && glView.contains("CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS");
        assert glView.contains("EGL14.eglSwapInterval");
        String controlSrc = Files.readString(Path.of("ControlPanel.java"));
        assert controlSrc.contains("arb_fps_limit") && controlSrc.contains("arb_fps_limits")
                && controlSrc.contains("applyDisplayFps");
        assert overlaySrc.contains("setDisplayFps") && overlaySrc.contains("preferredDisplayModeId");

        // Phase 6D: touch history Zero-GC, MD3 GPU morphing, ring VBO, sprite batching, FX preload, overdraw & audio.
        assert overlaySrc.contains("getHistorySize()") && overlaySrc.contains("getHistoricalX(");
        String enginePatch = Files.readString(Path.of("arbede-engine.patch"));
        assert enginePatch.contains("GLES2_MD3_DrawSurface") && enginePatch.contains("GLES2_MD3_ClearCache");
        assert enginePatch.contains("RB_TryDrawMD3GPU") && enginePatch.contains("RB_CanMergeSpriteEntities");
        assert enginePatch.contains("GLES2_RingUploadVerts") && enginePatch.contains("GLES2_BIN_CACHE_VERSION  8u");
        assert enginePatch.contains("(2 * srcCount) / 3") && enginePatch.contains("burstCount >= 4");
        String vmPatch = Files.readString(Path.of("arbede-vm.patch"));
        assert vmPatch.contains("WP_GAUNTLET") && vmPatch.contains("WP_BFG") && vmPatch.contains("CG_RegisterWeapon");
        assert vmPatch.contains("MAX_ACTIVE_PUFFS") && vmPatch.contains("maxOverlapDistSq");

        // Phase 6D+: 200 Hz targetSdk 37-safe gyroscope, 1-Euro smoothing, dedicated float submitGyro, DisplayListener.
        assert overlaySrc.contains("GYRO_SAMPLING_PERIOD_US = 5000")
                && overlaySrc.contains("Sensor.TYPE_GYROSCOPE")
                && overlaySrc.contains("SecurityException")
                && overlaySrc.contains("submitGyro(")
                && overlaySrc.contains("HandlerThread(\"ArbedeGyro\"")
                && overlaySrc.contains("DisplayListener");
        String gyroSrc = Files.readString(Path.of("GyroAim.java"));
        assert gyroSrc.contains("MAX_DT_NANOS = 50_000_000L")
                && gyroSrc.contains("MIN_CUTOFF_HZ")
                && gyroSrc.contains("SPEED_BETA");
        String inputHdr = Files.readString(Path.of("arbede_input.h"));
        assert inputHdr.contains("Java_com_mukocode_arbede_TouchOverlay_submitGyro")
                && inputHdr.contains("GYRO_MAX_PITCH_PER_FRAME");
        assert enginePatch.contains("Cvar_Get (\"in_gyroscope\", \"0\", CVAR_ROM)");
        String verifyPy = Files.readString(Path.of("verify_native.py"));
        assert verifyPy.contains("\"submitGyro\"") && verifyPy.contains("\"setGraphicsQuality\"");

        // Phase 7A: Trilinear + Anisotropic Filtering (safe scope), per-pixel dlights (world + MD3), single-pass world.
        assert enginePatch.contains("r_arbedeAniso")
                && enginePatch.contains("r_arbedePerPixelDlight")
                && enginePatch.contains("GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT")
                && enginePatch.contains("R_DisableImageAnisotropy")
                && enginePatch.contains("R_UpdateTextureFiltering")
                && enginePatch.contains("GL_LINEAR_MIPMAP_LINEAR");
        assert enginePatch.contains("Arbede_EvalDynamicLightsSpec")
                && enginePatch.contains("Arbede_SoftClampLit")
                && enginePatch.contains("GLES2_WorldVBO_DrawSinglePass")
                && enginePatch.contains("GLES2_DrawWorldLitElements")
                && enginePatch.contains("RB_UploadPerPixelDlights")
                && enginePatch.contains("RB_FillFogParams")
                && enginePatch.contains("staticDirectedLight")
                && enginePatch.contains("staticLightDir");

        // Phase 7B: Packed procedural normal/spec/height aux texture, highp TBN, world cubemap + Fresnel, smart parallax.
        assert enginePatch.contains("r_arbedeNormalSpec")
                && enginePatch.contains("r_arbedeEnvReflect")
                && enginePatch.contains("r_arbedeParallax")
                && enginePatch.contains("auxTexnum")
                && enginePatch.contains("R_CreateAuxTexture")
                && enginePatch.contains("R_DiscardImageAux")
                && enginePatch.contains("R_BuildMapEnvCubemap")
                && enginePatch.contains("GLES2_BuildEnvCubemap")
                && enginePatch.contains("GLES2_CreateNeutralAuxTexture")
                && enginePatch.contains("GL_OES_standard_derivatives")
                && enginePatch.contains("Arbede_BuildTBN")
                && enginePatch.contains("Arbede_GeomRoughness")
                && enginePatch.contains("Arbede_EvalEnvReflect")
                && enginePatch.contains("Arbede_EvalParallax");

        // Phase 7C: lightgrid MD3 shadow mapping, zero-alloc contact shadows, format-matched Scene FBO & soft particles.
        assert enginePatch.contains("r_arbedeShadows")
                && enginePatch.contains("r_arbedeContactShadow")
                && enginePatch.contains("r_arbedeSoftParticles")
                && enginePatch.contains("Arbede_EvalShadow")
                && enginePatch.contains("GLES2_Shadow_BeginPass")
                && enginePatch.contains("GLES2_MD3_DrawShadowSurface")
                && enginePatch.contains("GLES2_Shadow_EndPass")
                && enginePatch.contains("GLES2_DrawContactShadowPolys")
                && enginePatch.contains("GLES2_SceneFBO_Begin")
                && enginePatch.contains("GLES2_SceneFBO_CopyDepth")
                && enginePatch.contains("GLES2_SceneFBO_EndAndBlit")
                && enginePatch.contains("GLES2_DrawSoftParticleElements")
                && enginePatch.contains("glInvalidateFramebuffer")
                && enginePatch.contains("RB_RenderShadowMapPass")
                && enginePatch.contains("RB_CollectAllContactShadows")
                && enginePatch.contains("RB_DrawContactShadows")
                && enginePatch.contains("RB_SyncGLStateAfterFBO");

        // Phase 7D + V71: 5-tier unified Graphics profiles (Standart default + Custom), zero-caster shadow skip, zero per-frame GL queries.
        android.content.SharedPreferences qualPrefs = new android.content.SharedPreferences();
        assert GameSettings.Quality.load(qualPrefs) == GameSettings.Quality.STANDARD;
        GameSettings.Quality.GraphicsConfig defCfg = GameSettings.Quality.loadConfig(qualPrefs);
        assert defCfg.quality == GameSettings.Quality.STANDARD && defCfg.aniso == 4
                && defCfg.shadows == 1 && defCfg.ssao == 0 && defCfg.parallax == 0 && defCfg.bloomTone == 1;
        GameSettings.Quality.GraphicsConfig lowCfg = GameSettings.Quality.savePreset(qualPrefs, GameSettings.Quality.LOW);
        assert lowCfg.quality == GameSettings.Quality.LOW && lowCfg.shadows == 0
                && lowCfg.aniso == 2 && lowCfg.dlight == 0 && lowCfg.softParticles == 0 && lowCfg.fxaa == 0;
        assert GameSettings.Quality.load(qualPrefs) == GameSettings.Quality.LOW;
        GameSettings.Quality.GraphicsConfig ultraCfg = GameSettings.Quality.savePreset(qualPrefs, GameSettings.Quality.ULTRA);
        assert ultraCfg.quality == GameSettings.Quality.ULTRA && ultraCfg.aniso == 16
                && ultraCfg.shadows == 3 && ultraCfg.ssao == 2 && ultraCfg.parallax == 2;
        assert GameSettings.Quality.load(qualPrefs) == GameSettings.Quality.ULTRA;
        // Custom persistence round-trip
        ultraCfg.shadows = 0;
        ultraCfg.ssao = 0;
        GameSettings.Quality.saveCustom(qualPrefs, ultraCfg);
        GameSettings.Quality.GraphicsConfig customReload = GameSettings.Quality.loadConfig(qualPrefs);
        assert customReload.quality == GameSettings.Quality.CUSTOM
                && customReload.shadows == 0 && customReload.ssao == 0 && customReload.aniso == 16;
        assert GameSettings.Quality.normalize(-1) == GameSettings.Quality.STANDARD;
        assert GameSettings.Quality.normalize(99) == GameSettings.Quality.STANDARD;
        assert GameSettings.Quality.indexOf(GameSettings.Quality.MEDIUM) == 1
                && GameSettings.Quality.fromIndex(3) == GameSettings.Quality.ULTRA
                && GameSettings.Quality.fromIndex(4) == GameSettings.Quality.CUSTOM;
        assert controlSrc.contains("arb_graphics_quality") && controlSrc.contains("arb_graphics_qualities")
                && controlSrc.contains("applyGraphicsConfig")
                && controlSrc.contains("arb_gfx_shadows")
                && controlSrc.contains("arb_gfx_ssao")
                && !controlSrc.contains("flag(BLOOM,")
                && !controlSrc.contains("select(FILTER,")
                && !controlSrc.contains("select(ANISO,");
        assert overlaySrc.contains("setGraphicsQuality") && overlaySrc.contains("applyGraphicsQuality")
                && overlaySrc.contains("setGraphicsConfig") && overlaySrc.contains("applyGraphicsConfig");
        assert verifyPy.contains("\"setGraphicsConfig\"");
        assert enginePatch.contains("r_arbedeQuality")
                && enginePatch.contains("r_arbedeConfigSync")
                && enginePatch.contains("r_arbedeSSAO")
                && enginePatch.contains("r_arbedeBloom")
                && enginePatch.contains("r_arbedeBloomIntensity")
                && enginePatch.contains("r_arbedeBloomThreshold")
                && enginePatch.contains("r_arbedeToneMap")
                && enginePatch.contains("r_arbedeExposure")
                && enginePatch.contains("r_arbedeFXAA")
                && enginePatch.contains("R_ApplyArbedeQualityProfile")
                && enginePatch.contains("R_SyncArbedeGraphicsState")
                && enginePatch.contains("arbedeInitialSyncDone")
                && enginePatch.contains("ARBEDE_MAX_SHADOW_CASTERS")
                && enginePatch.contains("GLES2_SyncAfterFBO")
                && enginePatch.contains("GLES2_ReleaseBloomFBOs")
                && enginePatch.contains("GLES2_ReleaseLdrFBO")
                && enginePatch.contains("GL_R11F_G11F_B10F")
                && enginePatch.contains("GL_RGBA16F")
                && enginePatch.contains("Arbede_FilmicToneMap")
                && enginePatch.contains("Arbede_KarisWeight")
                && enginePatch.contains("GLES2_SceneFBO_ApplySSAO")
                && enginePatch.contains("GLES2_SceneFBO_EndAndPostProcess")
                && enginePatch.contains("GLES2_ReleasePostProcessFBOs");

        // Phase V72: mediump fragment shaders, highp depth samplers, World/MD3 conditional fast paths, MD3 VS offload, O3 dlight filter, D2 zero-light skip, Y3 uniform dirty tracking.
        assert enginePatch.contains("GLES2_SetSurfaceDlightMask")
                && enginePatch.contains("GLES2_UpdateMVP")
                && enginePatch.contains("uploadedMvpSerial")
                && enginePatch.contains("uploadedViewOriginSerial")
                && enginePatch.contains("uploadedShadowSerial")
                && enginePatch.contains("uploadedDlightArraysSerial")
                && enginePatch.contains("hasUploadedXyzScale")
                && enginePatch.contains("s_wbDlighted")
                && enginePatch.contains("v_WorldNorm")
                && enginePatch.contains("v_ViewWorld")
                && enginePatch.contains("v_ViewLocal")
                && enginePatch.contains("uniform highp sampler2D u_ShadowMap;")
                && enginePatch.contains("uniform highp sampler2D u_SceneDepth;");

        // Phase V73: TBDR clears & invalidations, double depth clear skip, conditional depth blit, BloomPre direct sceneDepthTex, SSAO Y4, Bloom O2, FXAA early break & cache v8.
        assert enginePatch.contains("GLES2_BIN_CACHE_VERSION  8u")
                && enginePatch.contains("GLES2_Shadow_Invalidate")
                && enginePatch.contains("GLES2_SceneFBO_ConsumeInitialClear")
                && enginePatch.contains("RB_HasSoftParticleCandidates")
                && enginePatch.contains("bloomQuarter")
                && enginePatch.contains("bloomStartQuarter")
                && enginePatch.contains("Arbede_SsaoTap")
                && enginePatch.contains("highp mat2 rot")
                && enginePatch.contains("longEdge > 960")
                && enginePatch.contains("if (done1 && done2) break;");

        // Phase V74: single-owner pacing, live DisplayListener refresh sync, lock-free clock, 350us spin removal, ADPF GPU backpressure, single-pass contact shadows, Video.java priority fix.
        String videoSrc = Files.readString(Path.of("../../../java/Video.java"));
        assert !videoSrc.contains("(Thread.NORM_PRIORITY + Thread.MIN_PRIORITY) / 2")
                : "Video.java must not downgrade render thread priority below normal";
        assert glView.contains("mTargetSwapInterval = 0;");
        assert overlaySrc.contains("handleDisplayChanged") && overlaySrc.contains("readActualDisplayHz");
        assert enginePatch.contains("sys_clockSeq")
                && enginePatch.contains("clock_nanosleep")
                && enginePatch.contains("Sys_GetSwapInterval")
                && enginePatch.contains("Sys_SetSwapInterval")
                && enginePatch.contains("Sys_ADPF_ReportWorkDuration2")
                && enginePatch.contains("Sys_ADPF_GetTargetNanos")
                && enginePatch.contains("RB_ResetMarkShadowShaderCache")
                && enginePatch.contains("RB_ValidateMarkShadowShaderCache")
                && enginePatch.contains("ARBEDE_MAX_CONTACT_POLYS")
                && !enginePatch.contains("waitUsec <= 350LL");
    }

    public static void main(String[] args) throws Exception {
        if (!StartupTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        startup();
        catalog();
        creativeVisibilityAndBack();
        careerBrandAndLocalization();
        System.out.println("Menu, startup, tiers, creative visibility, predictive back, career, i18n, GLES2/3, 6B, 6C, 6D, gyro, 7A, 7B, 7C, 7D, V71, V72, V73, V74 and catalog checks passed");
    }
}
