package com.mukocode.arbede;

import android.content.SharedPreferences;

/** Positions refer to the safe rectangle. Only layout and preference changes allocate. */
final class ControlConfig {
    // Button indices are bit positions in the JNI action mask (arbede_input.h).
    static final int FIRE = 0, JUMP = 1, CROUCH = 2, ZOOM = 3, SCORES = 4,
            PREV = 5, NEXT = 6, PAUSE = 7, LEFT_FIRE = 8, STICK = 9;
    private static final String[] KEYS = {
            "fire", "jump", "crouch", "zoom", "scores", "prev", "next", "pause", "leftFire", "stick"
    };

    static final class Slot {
        float x, y, scale, opacity;
        final float radiusDp;

        Slot(float x, float y, float radiusDp, float opacity) {
            this.x = x;
            this.y = y;
            this.radiusDp = radiusDp;
            this.scale = 1;
            this.opacity = opacity;
        }
    }

    final Slot[] slots = new Slot[KEYS.length];
    boolean joystickFloating, leftFireEnabled;
    float zoomSensitivityScale;

    ControlConfig() { reset(); }

    void reset() {
        joystickFloating = leftFireEnabled = false;
        zoomSensitivityScale = .45f;
        slots[FIRE] = new Slot(.842f, .575f, 39, .86f);
        slots[JUMP] = new Slot(.927f, .79f, 34, .80f);
        slots[CROUCH] = new Slot(.800f, .835f, 26, .72f);
        slots[ZOOM] = new Slot(.932f, .345f, 26, .76f);
        slots[SCORES] = new Slot(.14f, .092f, 21, .69f);
        slots[PREV] = new Slot(.683f, .792f, 23, .70f);
        slots[NEXT] = new Slot(.693f, .607f, 23, .70f);
        slots[PAUSE] = new Slot(.055f, .092f, 21, .69f);
        slots[LEFT_FIRE] = new Slot(.11f, .27f, 30, .75f);
        slots[STICK] = new Slot(.156f, .71f, 60, .76f);
    }

    private static float read(SharedPreferences prefs, String key, float fallback, float min, float max) {
        float v = prefs.getFloat(key, fallback);
        return Float.isFinite(v) ? Math.max(min, Math.min(max, v)) : fallback;
    }

    static ControlConfig load(SharedPreferences prefs) {
        ControlConfig c = new ControlConfig();
        c.joystickFloating = prefs.getBoolean("joystickFloating", false);
        c.leftFireEnabled = prefs.getBoolean("leftFireEnabled", false);
        c.zoomSensitivityScale = read(prefs, "zoomSensitivityScale", c.zoomSensitivityScale, .05f, 1);
        for (int i = 0; i < KEYS.length; i++) {
            Slot s = c.slots[i];
            s.x = read(prefs, KEYS[i] + ".x", s.x, 0, 1);
            s.y = read(prefs, KEYS[i] + ".y", s.y, 0, 1);
            s.scale = read(prefs, KEYS[i] + ".scale", s.scale, .5f, 2);
            s.opacity = read(prefs, KEYS[i] + ".opacity", s.opacity, 0, 1);
        }
        return c;
    }

    void save(SharedPreferences prefs) {
        SharedPreferences.Editor editor = prefs.edit()
                .putBoolean("joystickFloating", joystickFloating)
                .putBoolean("leftFireEnabled", leftFireEnabled)
                .putFloat("zoomSensitivityScale", zoomSensitivityScale);
        for (int i = 0; i < KEYS.length; i++) {
            Slot s = slots[i];
            editor.putFloat(KEYS[i] + ".x", s.x).putFloat(KEYS[i] + ".y", s.y)
                    .putFloat(KEYS[i] + ".scale", s.scale).putFloat(KEYS[i] + ".opacity", s.opacity);
        }
        editor.apply();
    }
}
