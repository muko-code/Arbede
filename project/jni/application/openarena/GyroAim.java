package com.mukocode.arbede;

import static com.mukocode.arbede.ControlConfig.*;

/**
 * Integrates hardware gyroscope rad/s samples into lossless float view deltas.
 * Rotation values match android.view.Surface (0, 90, 180, 270).
 * Hot-path sample() is strictly Zero-GC and safe to invoke from a dedicated sensor thread
 * while synchronized on this instance.
 */
final class GyroAim {
    interface Source {
        boolean start();
        void stop();
    }

    // Safe integration bounds: clamp brief hiccups to 50 ms; drop long gaps/resumes cleanly.
    static final long MAX_DT_NANOS = 50_000_000L;
    static final long STALL_DT_NANOS = 100_000_000L;

    // 1-Euro adaptive filter tuned for 200 Hz FPS angular velocity (rad/s):
    // suppresses static MEMS noise and hand micro-tremor without stepping on slow micro-aim
    // and scales cutoff rapidly during deliberate turns / flicks for near-zero latency.
    private static final float TWO_PI = (float)(2.0 * Math.PI);
    private static final float RAD_TO_DEG = (float)(180.0 / Math.PI);
    private static final float MIN_CUTOFF_HZ = 2.5f;
    private static final float SPEED_BETA = 12.0f;
    private static final float DERIV_CUTOFF_HZ = 1.0f;

    // C1-continuous micro-floor (rad/s) for resting MEMS DC bias only (~0.09..0.46 deg/s).
    private static final float MICRO_ZERO_RAD_S = 0.0015f;
    private static final float MICRO_FULL_RAD_S = 0.008f;

    private final Source source;
    private boolean listening;
    private boolean editing;
    private float gyroX = 1, gyroY = 1, zoomScale = .45f;
    private boolean invertX, invertY;

    private long previous;
    private int rotation;
    private float filteredH, filteredV;
    private float derivH, derivV;
    float yaw, pitch;

    GyroAim(Source source) { this.source = source; }

    private void resetFilter() {
        previous = 0;
        filteredH = filteredV = 0;
        derivH = derivV = 0;
        yaw = pitch = 0;
    }

    private void syncConfig(TouchAxes axes) {
        ControlConfig config = axes.config;
        editing = axes.editing();
        gyroX = config.gyroX;
        gyroY = config.gyroY;
        invertX = config.gyroInvertX;
        invertY = config.gyroInvertY;
        zoomScale = config.zoomSensitivityScale;
    }

    void update(TouchAxes axes, boolean gameplay, boolean resumed, boolean focused) {
        syncConfig(axes);
        int mode = axes.config.gyroMode;
        boolean aiming = axes.pressed(FIRE) || axes.pressed(LEFT_FIRE) || axes.pressed(ZOOM);
        boolean enabled = gameplay && resumed && focused && !editing && !axes.pressed(PAUSE)
                && (mode == ALWAYS || (mode == AIMING && aiming));
        if (enabled == listening) return;
        resetFilter();
        if (!enabled) source.stop();
        listening = enabled && source.start();
    }

    boolean sample(TouchAxes axes, long nanos, int orientation, float x, float y) {
        syncConfig(axes);
        return sample(nanos, orientation, x, y, axes.pressed(ZOOM));
    }

    boolean sample(long nanos, int orientation, float x, float y, boolean zoomed) {
        if (!listening || editing) return false;
        if (!Float.isFinite(x) || !Float.isFinite(y)) return false;

        // Project device axes onto screen up (yaw) and negative screen right (pitch).
        float horizontal, vertical;
        switch (orientation) {
            case 1: horizontal = x; vertical = y; break;
            case 2: horizontal = -y; vertical = x; break;
            case 3: horizontal = -x; vertical = -y; break;
            default: horizontal = y; vertical = -x;
        }

        long dtNanos = nanos - previous;
        boolean first = previous == 0 || orientation != rotation;
        rotation = orientation;
        previous = nanos;
        if (first || dtNanos <= 0 || dtNanos > STALL_DT_NANOS) {
            // Seed filter on first/post-stall/post-rotation sample with zero camera jump.
            filteredH = horizontal;
            filteredV = vertical;
            derivH = derivV = 0;
            yaw = pitch = 0;
            return false;
        }

        float dt = (dtNanos > MAX_DT_NANOS ? MAX_DT_NANOS : dtNanos) * 1e-9f;
        float alphaD = smoothingAlpha(DERIV_CUTOFF_HZ, dt);

        float rawDerivH = (horizontal - filteredH) / dt;
        derivH += alphaD * (rawDerivH - derivH);
        float cutoffH = MIN_CUTOFF_HZ + SPEED_BETA * Math.abs(derivH);
        filteredH += smoothingAlpha(cutoffH, dt) * (horizontal - filteredH);

        float rawDerivV = (vertical - filteredV) / dt;
        derivV += alphaD * (rawDerivV - derivV);
        float cutoffV = MIN_CUTOFF_HZ + SPEED_BETA * Math.abs(derivV);
        filteredV += smoothingAlpha(cutoffV, dt) * (vertical - filteredV);

        float smoothH = applyMicroFloor(filteredH);
        float smoothV = applyMicroFloor(filteredV);
        if (smoothH == 0f && smoothV == 0f) {
            yaw = pitch = 0;
            return false;
        }

        float degrees = dt * RAD_TO_DEG * (zoomed ? zoomScale : 1f);
        yaw = smoothH * degrees * gyroX * (invertX ? -1f : 1f);
        pitch = smoothV * degrees * gyroY * (invertY ? -1f : 1f);
        return true;
    }

    private static float smoothingAlpha(float cutoffHz, float dt) {
        float x = TWO_PI * cutoffHz * dt;
        return x / (1f + x);
    }

    private static float applyMicroFloor(float velocity) {
        float mag = Math.abs(velocity);
        if (mag >= MICRO_FULL_RAD_S) return velocity;
        if (mag <= MICRO_ZERO_RAD_S) return 0f;
        float t = (mag - MICRO_ZERO_RAD_S) / (MICRO_FULL_RAD_S - MICRO_ZERO_RAD_S);
        float gain = t * t * (3f - 2f * t);
        return velocity * gain;
    }
}

