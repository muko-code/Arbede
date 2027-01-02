package com.mukocode.arbede;

import android.content.SharedPreferences;
import java.util.EnumMap;
import java.util.Map;

enum GameSettings {
    LIGHT("r_vertexLight", "0", true), BLOOM("r_bloom", "0"), FLARES("r_flares", "0"),
    FPS("cg_drawFPS", "0"), DETAIL("r_lodbias", "0"), TEXTURES("r_picmip", "1", true),
    FILTER("r_textureMode", "GL_LINEAR_MIPMAP_NEAREST"),
    ANISO("r_ext_max_anisotropy", "2", true), ANISO_ENABLED("r_ext_texture_filter_anisotropic", "1", true),
    FOV("cg_fov", "90"), VOLUME("s_volume", "0.8"), MUSIC("s_musicvolume", "0.25"),
    EFFECTS("s_effectsVolume", "1"), PLAYER("name", "Arbede"), MODEL("model", "sarge"),
    RATE("rate", "25000"), DOWNLOAD("cl_allowDownload", "0"), DELAG("cg_delag", "1");

    final String key, fallback;
    final boolean restart;

    GameSettings(String key, String fallback) { this(key, fallback, false); }
    GameSettings(String key, String fallback, boolean restart) {
        this.key = key;
        this.fallback = fallback;
        this.restart = restart;
    }

    static String keys() {
        StringBuilder list = new StringBuilder();
        for (GameSettings setting : values()) list.append(setting.key).append('\n');
        return list.toString();
    }

    /** Persistent 5-tier graphics quality profile (0=Low, 1=Standard default, 2=High, 3=Ultra, 4=Custom). */
    static final class Quality {
        static final String PREFS = DisplayFps.PREFS;
        static final String KEY = "graphics_quality";
        static final String KEY_ANISO = "gfx_aniso";
        static final String KEY_DLIGHT = "gfx_dlight";
        static final String KEY_SURFACE = "gfx_surface";
        static final String KEY_PARALLAX = "gfx_parallax";
        static final String KEY_SHADOWS = "gfx_shadows";
        static final String KEY_SOFT_PARTICLES = "gfx_soft_particles";
        static final String KEY_SSAO = "gfx_ssao";
        static final String KEY_BLOOM_TONE = "gfx_bloom_tone";
        static final String KEY_FXAA = "gfx_fxaa";

        static final int LOW = 0;
        static final int STANDARD = 1;
        static final int MEDIUM = STANDARD;
        static final int HIGH = 2;
        static final int ULTRA = 3;
        static final int CUSTOM = 4;
        static final int DEFAULT = STANDARD;

        static final int[] ANISO_VALUES = {2, 4, 8, 16};

        static final class GraphicsConfig {
            int quality;
            int aniso;
            int dlight;
            int surfaceDetail;
            int parallax;
            int shadows;
            int softParticles;
            int ssao;
            int bloomTone;
            int fxaa;

            GraphicsConfig(int quality, int aniso, int dlight, int surfaceDetail, int parallax,
                           int shadows, int softParticles, int ssao, int bloomTone, int fxaa) {
                this.quality = quality;
                this.aniso = aniso;
                this.dlight = dlight;
                this.surfaceDetail = surfaceDetail;
                this.parallax = parallax;
                this.shadows = shadows;
                this.softParticles = softParticles;
                this.ssao = ssao;
                this.bloomTone = bloomTone;
                this.fxaa = fxaa;
            }
        }

        private Quality() {}

        static int normalize(int level) {
            return (level >= LOW && level <= CUSTOM) ? level : DEFAULT;
        }

        static int indexOf(int level) {
            return normalize(level);
        }

        static int fromIndex(int index) {
            return normalize(index);
        }

        static int normalizeAniso(int value) {
            for (int v : ANISO_VALUES) {
                if (v == value) return v;
            }
            return 4;
        }

        static int anisoIndex(int value) {
            int normalized = normalizeAniso(value);
            for (int i = 0; i < ANISO_VALUES.length; i++) {
                if (ANISO_VALUES[i] == normalized) return i;
            }
            return 1;
        }

        static int clamp(int value, int min, int max) {
            return value < min ? min : (value > max ? max : value);
        }

        static GraphicsConfig preset(int level) {
            switch (normalize(level)) {
                case LOW:
                    return new GraphicsConfig(LOW, 2, 0, 0, 0, 0, 0, 0, 0, 0);
                case HIGH:
                    return new GraphicsConfig(HIGH, 8, 1, 1, 1, 2, 1, 1, 1, 1);
                case ULTRA:
                    return new GraphicsConfig(ULTRA, 16, 1, 1, 2, 3, 1, 2, 1, 1);
                case STANDARD:
                default:
                    return new GraphicsConfig(STANDARD, 4, 1, 1, 0, 1, 1, 0, 1, 1);
            }
        }

        static int load(SharedPreferences prefs) {
            if (prefs == null) return DEFAULT;
            return normalize(prefs.getInt(KEY, DEFAULT));
        }

        static int save(SharedPreferences prefs, int level) {
            int normalized = normalize(level);
            if (prefs != null) {
                if (normalized < CUSTOM) {
                    savePreset(prefs, normalized);
                } else {
                    prefs.edit().putInt(KEY, CUSTOM).apply();
                }
            }
            return normalized;
        }

        static GraphicsConfig loadConfig(SharedPreferences prefs) {
            int quality = load(prefs);
            if (quality < CUSTOM || prefs == null) {
                return preset(quality);
            }
            GraphicsConfig base = preset(STANDARD);
            return new GraphicsConfig(
                    CUSTOM,
                    normalizeAniso(prefs.getInt(KEY_ANISO, base.aniso)),
                    clamp(prefs.getInt(KEY_DLIGHT, base.dlight), 0, 1),
                    clamp(prefs.getInt(KEY_SURFACE, base.surfaceDetail), 0, 1),
                    clamp(prefs.getInt(KEY_PARALLAX, base.parallax), 0, 2),
                    clamp(prefs.getInt(KEY_SHADOWS, base.shadows), 0, 3),
                    clamp(prefs.getInt(KEY_SOFT_PARTICLES, base.softParticles), 0, 1),
                    clamp(prefs.getInt(KEY_SSAO, base.ssao), 0, 2),
                    clamp(prefs.getInt(KEY_BLOOM_TONE, base.bloomTone), 0, 1),
                    clamp(prefs.getInt(KEY_FXAA, base.fxaa), 0, 1)
            );
        }

        static GraphicsConfig savePreset(SharedPreferences prefs, int level) {
            GraphicsConfig cfg = preset(level);
            writeConfig(prefs, cfg);
            return cfg;
        }

        static GraphicsConfig saveCustom(SharedPreferences prefs, GraphicsConfig src) {
            GraphicsConfig base = preset(STANDARD);
            GraphicsConfig cfg = src == null ? base : new GraphicsConfig(
                    CUSTOM,
                    normalizeAniso(src.aniso),
                    clamp(src.dlight, 0, 1),
                    clamp(src.surfaceDetail, 0, 1),
                    clamp(src.parallax, 0, 2),
                    clamp(src.shadows, 0, 3),
                    clamp(src.softParticles, 0, 1),
                    clamp(src.ssao, 0, 2),
                    clamp(src.bloomTone, 0, 1),
                    clamp(src.fxaa, 0, 1)
            );
            writeConfig(prefs, cfg);
            return cfg;
        }

        private static void writeConfig(SharedPreferences prefs, GraphicsConfig cfg) {
            if (prefs == null) return;
            prefs.edit()
                    .putInt(KEY, normalize(cfg.quality))
                    .putInt(KEY_ANISO, normalizeAniso(cfg.aniso))
                    .putInt(KEY_DLIGHT, clamp(cfg.dlight, 0, 1))
                    .putInt(KEY_SURFACE, clamp(cfg.surfaceDetail, 0, 1))
                    .putInt(KEY_PARALLAX, clamp(cfg.parallax, 0, 2))
                    .putInt(KEY_SHADOWS, clamp(cfg.shadows, 0, 3))
                    .putInt(KEY_SOFT_PARTICLES, clamp(cfg.softParticles, 0, 1))
                    .putInt(KEY_SSAO, clamp(cfg.ssao, 0, 2))
                    .putInt(KEY_BLOOM_TONE, clamp(cfg.bloomTone, 0, 1))
                    .putInt(KEY_FXAA, clamp(cfg.fxaa, 0, 1))
                    .apply();
        }
    }

    static final class Draft {
        private final Map<GameSettings, String> initial = new EnumMap<>(GameSettings.class);
        private final Map<GameSettings, String> current = new EnumMap<>(GameSettings.class);

        Draft(String snapshot) {
            String[] data = snapshot.split("\n", -1);
            for (GameSettings s : values()) {
                String raw = s.ordinal() < data.length ? data[s.ordinal()] : "";
                initial.put(s, raw.isEmpty() ? s.fallback : raw);
            }
            current.putAll(initial);
        }

        String get(GameSettings key) { return current.get(key); }

        float number(GameSettings key) {
            try {
                float value = Float.parseFloat(get(key));
                if (Float.isFinite(value)) return value;
            } catch (NumberFormatException ignored) {
                // A config from a different engine may contain symbolic values.
            }
            return Float.parseFloat(key.fallback);
        }

        void put(GameSettings key, String value) {
            current.put(key, value);
            if (key == ANISO) current.put(ANISO_ENABLED, "1".equals(value) ? "0" : "1");
        }

        boolean restartNeeded() {
            for (GameSettings key : values())
                if (key.restart && !get(key).equals(initial.get(key))) return true;
            return false;
        }

        String commands() {
            StringBuilder cmd = new StringBuilder();
            for (GameSettings key : values()) {
                String value = get(key);
                if (value.equals(initial.get(key))) continue;
                if (key == PLAYER) value = Room.name(value);
                else if (!value.matches("[a-zA-Z0-9_+.-]+")) throw new IllegalArgumentException();
                cmd.append("seta ").append(key.key).append(" \"").append(value).append("\"\n");
                if (key == MODEL) cmd.append("seta headmodel ").append(value).append('\n');
            }
            if (restartNeeded()) cmd.append("vid_restart\n");
            return cmd.toString();
        }
    }
}
