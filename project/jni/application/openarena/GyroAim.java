package com.mukocode.arbede;

import static com.mukocode.arbede.ControlConfig.*;

/** Integrates radians/second on the UI thread. Rotation values match android.view.Surface. */
final class GyroAim {
    interface Source {
        boolean start();
        void stop();
    }

    private final Source source;
    private boolean listening;
    private long previous;
    private int rotation;
    float yaw, pitch;

    GyroAim(Source source) { this.source = source; }

    void update(TouchAxes axes, boolean gameplay, boolean resumed, boolean focused) {
        int mode = axes.config.gyroMode;
        boolean aiming = axes.pressed(FIRE) || axes.pressed(LEFT_FIRE) || axes.pressed(ZOOM);
        boolean enabled = gameplay && resumed && focused && !axes.editing() && !axes.pressed(PAUSE)
                && (mode == ALWAYS || (mode == AIMING && aiming));
        if (enabled == listening) return;
        previous = 0;
        yaw = pitch = 0;
        if (!enabled) source.stop();
        listening = enabled && source.start();
    }

    boolean sample(TouchAxes axes, long nanos, int orientation, float x, float y) {
        if (!listening || axes.editing()) return false;
        long dt = nanos - previous;
        boolean first = previous == 0 || orientation != rotation;
        rotation = orientation;
        previous = nanos;
        if (first || dt <= 0 || dt > 100_000_000L) return false;

        // Project device axes onto screen up (yaw) and negative screen right (pitch).
        float horizontal, vertical;
        switch (rotation) {
            case 1: horizontal = x; vertical = y; break;
            case 2: horizontal = -y; vertical = x; break;
            case 3: horizontal = -x; vertical = -y; break;
            default: horizontal = y; vertical = -x;
        }
        ControlConfig config = axes.config;
        float degrees = dt * (float)(180e-9 / Math.PI);
        if (axes.pressed(ZOOM)) degrees *= config.zoomSensitivityScale;
        yaw = horizontal * degrees * config.gyroX * (config.gyroInvertX ? -1 : 1);
        pitch = vertical * degrees * config.gyroY * (config.gyroInvertY ? -1 : 1);
        return true;
    }
}
