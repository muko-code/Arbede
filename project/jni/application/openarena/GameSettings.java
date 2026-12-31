package com.mukocode.arbede;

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
