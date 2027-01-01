package com.mukocode.arbede;

import android.content.SharedPreferences;
import static com.mukocode.arbede.ControlConfig.*;

public final class TouchAxesTest {
    private static void near(float value, float expected) {
        assert Math.abs(value - expected) < .0001f : value + " != " + expected;
    }

    private static TouchAxes screen(float density) {
        TouchAxes a = new TouchAxes(new ControlConfig());
        a.layout(800 * density, 400 * density, density, 32 * density, 0, 0, 16 * density);
        return a;
    }

    private static void press(TouchAxes a, int id, int control) {
        a.down(id, a.x[control], a.y[control]);
        assert a.pressed(control) : control;
    }

    private static void neutral(TouchAxes a) {
        assert a.buttons == 0 && !a.pressed(STICK);
        near(a.moveX, 0);
        near(a.moveY, 0);
        near(a.yawDelta, 0);
        near(a.pitchDelta, 0);
    }

    private static void joystick() {
        TouchAxes a = screen(1);
        float x = a.x[STICK], y = a.y[STICK], r = a.radius[STICK];
        assert !a.config.joystickFloating;
        a.down(10, x + 1.2f * r, y);
        neutral(a);
        a.down(14, x, y - r * .88f);
        near(a.moveY, 1);
        near(a.y[STICK], y);
        a.move(14, x + 3, y - 4);
        near(a.moveX, 0);
        near(a.moveY, 0);
        a.move(14, x + .091f * r, y);
        near(a.moveX, .001f / .79f);
        a.move(14, x + .485f * r, y);
        near(a.moveX, .5f);
        a.move(14, x + 60, y - 80);
        near(a.moveX, .6f);
        near(a.moveY, .8f);
        a.move(14, 400, 240);
        neutral(a);

        for (boolean floating : new boolean[]{false, true}) {
            a.config.joystickFloating = floating;
            a.down(1, 31, 300); // cutout
            a.down(2, 120, 145); // above the lower 62%
            a.down(3, 355, 310); // beyond 42% of the safe width
            a.down(4, 115, 385); // bottom inset
            a.down(5, 580, 220);
            a.move(5, x, y);
            assert !a.pressed(STICK);
            a.reset();
        }
        a.down(8, 33, 383);
        assert a.pressed(STICK);
        assert a.x[STICK] - r >= 32 && a.y[STICK] + r <= 384;
        near(a.moveX, 0);
        near(a.moveY, 0);
        a.up(8);
        near(a.x[STICK], x);
        near(a.y[STICK], y);
        a.down(9, 354, 146);
        assert a.pressed(STICK);
        assert a.x[STICK] + r <= 32 + 768 * .42f && a.y[STICK] - r >= 384 * .38f;
        a.up(9);
        neutral(a);
    }

    private static void aim(float dp) {
        TouchAxes a = screen(dp);
        press(a, 27, STICK);
        press(a, 3, FIRE);
        press(a, 18, JUMP);
        float fx = a.x[FIRE], fy = a.y[FIRE];
        a.move(3, fx + 20 * dp, fy + 10 * dp);
        a.move(27, a.x[STICK] - 60 * dp, a.y[STICK]);
        near(a.moveX, -1);
        near(a.yawDelta, -8);
        near(a.pitchDelta, 4);
        a.consumed();
        a.up(27); // FIRE is now pointer index zero, but its id is still 3.
        a.move(3, fx + 20 * dp, fy + 10 * dp);
        near(a.yawDelta, 0);
        near(a.pitchDelta, 0);
        assert a.pressed(FIRE) && a.pressed(JUMP);
        a.up(18);
        press(a, 5, ZOOM);
        a.move(3, fx + 40 * dp, fy + 20 * dp);
        near(a.yawDelta, -3.6f);
        near(a.pitchDelta, 1.8f);
        a.consumed();
        a.up(5);
        a.move(3, fx + 35 * dp, fy + 15 * dp);
        near(a.yawDelta, 2);
        near(a.pitchDelta, -2);
        assert a.pressed(FIRE);
        a.up(3);
        a.consumed();
        a.down(31, 480 * dp, 200 * dp);
        a.move(31, 500 * dp, 210 * dp);
        near(a.yawDelta, -8);
        near(a.pitchDelta, 4);
        a.reset();
        a.move(31, 530 * dp, 300 * dp);
        neutral(a);
    }

    private static void release() {
        TouchAxes a = screen(1);
        a.down(4, a.x[LEFT_FIRE], a.y[LEFT_FIRE]);
        neutral(a);
        a.config.leftFireEnabled = true;
        for (int i = 0; i <= STICK; i++) {
            if (i != PAUSE) press(a, i, i);
        }
        a.move(FIRE, 500, 100);
        a.move(STICK, a.x[STICK], a.y[STICK] - 60);
        a.up(FIRE);
        assert a.pressed(LEFT_FIRE);
        press(a, 23, PAUSE);
        assert a.buttons == 1 << PAUSE;
        a.up(23);
        neutral(a);
        // The same reset handles cancel, pause, focus loss and menu transitions.
        press(a, 11, STICK);
        press(a, 7, FIRE);
        press(a, 2, SCORES);
        press(a, 6, CROUCH);
        a.move(11, 180, 200);
        a.move(7, 480, 100);
        a.reset();
        a.move(7, 520, 90);
        a.move(11, 200, 300);
        neutral(a);
    }

    private static void preferences() {
        SharedPreferences prefs = new SharedPreferences();
        ControlConfig c = ControlConfig.load(prefs);
        c.leftFireEnabled = c.joystickFloating = true;
        c.zoomSensitivityScale = .35f;
        c.invertY = c.acceleration = c.gyroInvertX = c.gyroInvertY = true;
        c.gyroMode = AIMING;
        c.sensitivityX = 1.3f;
        c.sensitivityY = .65f;
        c.accelerationGain = 1.8f;
        c.deadzone = .15f;
        c.gyroX = .85f;
        c.gyroY = 1.2f;
        for (int i = 0; i < c.slots.length; i++) {
            Slot s = c.slots[i];
            s.x = i / 10f;
            s.y = .41f;
            s.scale = 1.4f;
            s.opacity = .6f;
        }
        c.save(prefs);
        c = ControlConfig.load(prefs);
        assert c.leftFireEnabled && c.joystickFloating;
        near(c.zoomSensitivityScale, .35f);
        assert c.invertY && c.acceleration && c.gyroInvertX && c.gyroInvertY;
        assert c.gyroMode == AIMING;
        near(c.sensitivityX, 1.3f);
        near(c.sensitivityY, .65f);
        near(c.accelerationGain, 1.8f);
        near(c.deadzone, .15f);
        near(c.gyroX, .85f);
        near(c.gyroY, 1.2f);
        for (int i = 0; i < c.slots.length; i++) {
            near(c.slots[i].x, i / 10f);
            near(c.slots[i].y, .41f);
            near(c.slots[i].scale, 1.4f);
            near(c.slots[i].opacity, .6f);
        }
        c.reset();
        c.save(prefs);
        c = ControlConfig.load(prefs);
        assert !c.leftFireEnabled && !c.joystickFloating;
        assert c.gyroMode == OFF && !c.invertY && !c.acceleration && !c.gyroInvertX && !c.gyroInvertY;
        near(c.zoomSensitivityScale, .45f);
        near(c.slots[STICK].scale, 1);
        near(c.slots[FIRE].x, .842f);
    }

    private static void safeLayouts() {
        for (boolean claw : new boolean[]{false, true}) {
            TouchAxes a = screen(1);
            a.config.preset(claw);
            a.config.leftFireEnabled = true;
            for (int width : new int[]{480, 640, 800, 1080, 1280, 1920, 2400, 2560, 3200}) {
                float dp = width / 800f;
                for (float ratio : new float[]{4f/3, 1.6f, 16f/9, 2, 21f/9}) {
                    float height = width / ratio;
                    for (int cutout : new int[]{0, 32, 56}) {
                        a.layout(width, height, dp, cutout * dp, 20 * dp, 24 * dp, 16 * dp);
                        for (int i = 0; i <= GEAR; i++) {
                            float x = a.x[i], y = a.y[i], r = a.radius[i];
                            assert x - r >= cutout * dp && y - r >= 20 * dp;
                            assert x + r <= width - 24 * dp && y + r <= height - 16 * dp;
                            for (int j = 0; j < i; j++)
                                assert Math.hypot(x - a.x[j], y - a.y[j]) >= r + a.radius[j] : i + "/" + j;
                        }
                    }
                }
            }
        }
    }

    private static void layoutAndPresets() {
        TouchAxes a = screen(1);
        a.layout(800, 400, 1, 41, 25, 29, 11);
        ControlConfig c = a.config;
        SharedPreferences prefs = new SharedPreferences();
        for (boolean claw : new boolean[]{true, false}) {
            c.preset(claw);
            a.placeControls();
            assert c.leftFireEnabled == claw;
            assert (a.y[FIRE] < 160) == claw;
            for (int i = 0; i < c.slots.length; i++) {
                if (i == LEFT_FIRE && !claw) continue;
                assert a.controlAt(a.x[i], a.y[i]) == i;
            }
        }
        for (int i = 0; i < c.slots.length; i++) {
            c.slots[i].scale = .7f + i * .12f;
            c.slots[i].opacity = i / 10f;
            a.relocate(i, -100, -100);
            assert a.x[i] - a.radius[i] >= 41 && a.y[i] - a.radius[i] >= 25;
            a.relocate(i, 900, 500);
            assert a.x[i] + a.radius[i] <= 771 && a.y[i] + a.radius[i] <= 389;
            a.relocate(i, 120 + i * 48, 260 - i * 12);
        }
        c.save(prefs);
        TouchAxes b = new TouchAxes(ControlConfig.load(prefs));
        b.layout(800, 400, 1, 41, 25, 29, 11);
        for (int i = 0; i < c.slots.length; i++) {
            near(b.x[i], 120 + i * 48);
            near(b.y[i], 260 - i * 12);
            near(b.config.slots[i].scale, .7f + i * .12f);
            near(b.config.slots[i].opacity, i / 10f);
        }
        b.config.joystickFloating = true;
        press(b, 2, STICK);
        b.move(2, b.x[STICK] + 45, b.y[STICK]);
        assert b.moveX > 0;
        b.config.reset();
        b.placeControls();
        near(b.config.slots[STICK].x, .156f);
        assert !b.config.leftFireEnabled && !b.config.joystickFloating;
    }

    private static void camera() {
        TouchAxes a = screen(2);
        a.config.sensitivityX = 2;
        a.config.sensitivityY = .5f;
        a.config.invertY = true;
        a.eventTime = 100;
        press(a, 5, FIRE);
        float x = a.x[FIRE], y = a.y[FIRE];
        a.eventTime += 10;
        a.move(5, x + 6, y + 8);
        near(a.yawDelta, -2.4f);
        near(a.pitchDelta, -.8f);
        a.consumed();
        a.config.acceleration = true;
        a.config.accelerationGain = 2;
        a.eventTime += 10;
        a.move(5, x + 12, y + 16); // 5 dp in 10 ms, 2× gain
        near(a.yawDelta, -4.8f);
        near(a.pitchDelta, -1.6f);
        a.consumed();
        press(a, 7, ZOOM);
        a.eventTime += 20;
        a.move(5, x + 18, y + 24);
        near(a.yawDelta, -2.4f * 1.5f * .45f);
        near(a.pitchDelta, -.8f * 1.5f * .45f);
        a.config.deadzone = .3f;
        press(a, 9, STICK);
        a.move(9, a.x[STICK] + a.radius[STICK] * .25f, a.y[STICK]);
        near(a.moveX, 0);
    }

    private static final class Sensor implements GyroAim.Source {
        int starts, stops;
        boolean available = true;
        @Override public boolean start() { starts++; return available; }
        @Override public void stop() { stops++; }
    }

    private static void pause() {
        TouchAxes a = screen(1);
        Sensor sensor = new Sensor();
        GyroAim gyro = new GyroAim(sensor);
        a.config.gyroMode = ALWAYS;
        gyro.update(a, true, true, true);
        press(a, 1, STICK);
        press(a, 2, FIRE);
        press(a, 3, CROUCH);
        press(a, 4, ZOOM);
        a.move(1, a.x[STICK] + 40, a.y[STICK]);
        a.move(2, 410, 100);
        assert a.moveX > 0 && a.yawDelta != 0;
        press(a, 5, PAUSE);
        gyro.update(a, true, true, true);
        assert a.buttons == 1 << PAUSE && sensor.stops == 1;
        a.reset();
        gyro.update(a, false, true, true);
        a.move(2, 500, 170);
        neutral(a);
        assert !gyro.sample(a, 1000000, 1, 1, 1);
    }

    private static void gyroscopeAndEditor() {
        TouchAxes a = screen(1);
        Sensor sensor = new Sensor();
        GyroAim g = new GyroAim(sensor);
        g.update(a, true, true, true);
        assert sensor.starts == 0;
        a.config.gyroMode = AIMING;
        a.config.leftFireEnabled = true;
        for (int aim : new int[]{FIRE, LEFT_FIRE, ZOOM}) {
            g.update(a, true, true, true);
            assert sensor.starts == sensor.stops;
            press(a, 6, aim);
            g.update(a, true, true, true);
            assert sensor.starts == sensor.stops + 1;
            assert !g.sample(a, 10_000_000L, 1, 1, 2);
            assert g.sample(a, 20_000_000L, 1, 1, 2);
            float yaw = (float)Math.toDegrees(.01) * (aim == ZOOM ? .45f : 1);
            near(g.yaw, yaw);
            near(g.pitch, yaw * 2);
            assert !g.sample(a, 30_000_000L, 3, -1, -2);
            assert g.sample(a, 40_000_000L, 3, -1, -2);
            near(g.yaw, yaw);
            near(g.pitch, yaw * 2);
            a.up(6);
            g.update(a, true, true, true);
            assert !g.sample(a, 50_000_000L, 3, -1, -2);
        }
        a.config.gyroMode = ALWAYS;
        a.config.gyroX = 2;
        a.config.gyroY = .5f;
        a.config.gyroInvertX = a.config.gyroInvertY = true;
        g.update(a, true, true, true);
        g.update(a, true, true, true);
        assert sensor.starts == 4;
        assert !g.sample(a, 10_000_000L, 1, 1, 2);
        assert g.sample(a, 20_000_000L, 1, 1, 2);
        near(g.yaw, (float)Math.toDegrees(-.02));
        near(g.pitch, (float)Math.toDegrees(-.01));
        g.update(a, true, false, true);
        assert sensor.stops == 4;
        g.update(a, true, true, true);
        g.update(a, false, true, true);
        assert sensor.stops == 5;
        g.update(a, true, true, true);
        g.update(a, true, true, false);
        assert sensor.stops == 6;
        g.update(a, true, true, true);
        press(a, 2, STICK);
        press(a, 3, FIRE);
        a.move(2, a.x[STICK] + 40, a.y[STICK]);
        a.move(3, 700, 150);
        assert a.moveX > 0 && a.yawDelta != 0;
        a.setEditing(true);
        g.update(a, true, true, true);
        assert sensor.stops == 7;
        near(g.yaw, 0);
        near(g.pitch, 0);
        assert !g.sample(a, 30_000_000L, 1, 1, 2);
        for (int i = 0; i <= GEAR; i++) {
            a.down(i, a.x[i], a.y[i]);
            a.move(i, 430, 140);
        }
        neutral(a);
        a.setEditing(false);
        a.move(3, 650, 170);
        neutral(a);
        press(a, 8, JUMP);
        sensor.available = false;
        g.update(a, true, true, true);
        assert !g.sample(a, 40_000_000L, 1, 1, 2);
        assert !g.sample(a, 50_000_000L, 1, 1, 2);
    }

    private static void gyroscopeSmoothingAndPrecision() {
        TouchAxes a = screen(1);
        Sensor sensor = new Sensor();
        GyroAim g = new GyroAim(sensor);
        a.config.gyroMode = ALWAYS;
        g.update(a, true, true, true);

        // 1. Sub-degree 200 Hz (5 ms) float integration stays smooth & accurate without stepping.
        long t = 1_000_000_000L;
        assert !g.sample(t, 1, 0.05f, -0.025f, false); // First sample seeds filter, zero jump.
        float totalYaw = 0f, totalPitch = 0f;
        for (int i = 0; i < 20; i++) {
            t += 5_000_000L; // 200 Hz
            assert g.sample(t, 1, 0.05f, -0.025f, false);
            assert g.yaw > 0f && g.pitch < 0f;
            totalYaw += g.yaw;
            totalPitch += g.pitch;
        }
        near(totalYaw, (float)Math.toDegrees(0.05 * 0.1));
        near(totalPitch, (float)Math.toDegrees(-0.025 * 0.1));

        // 2. Resting MEMS bias (< 0.0015 rad/s) is cleanly suppressed to zero without drifting.
        g.update(a, true, false, true);
        g.update(a, true, true, true);
        t += 500_000_000L;
        assert !g.sample(t, 1, 0.0012f, -0.0012f, false);
        t += 5_000_000L;
        assert !g.sample(t, 1, 0.0012f, -0.0012f, false);
        near(g.yaw, 0f);
        near(g.pitch, 0f);

        // 3. Static hand micro-tremor (alternating +/-0.015 rad/s at 200 Hz) is heavily attenuated (>85%).
        g.update(a, true, false, true);
        g.update(a, true, true, true);
        t += 500_000_000L;
        assert !g.sample(t, 1, 0f, 0f, false);
        float maxTremorDeg = 0f;
        float rawTremorDeg = (float)Math.toDegrees(0.015 * 0.005);
        for (int i = 0; i < 40; i++) {
            t += 5_000_000L;
            float sign = (i & 1) == 0 ? 1f : -1f;
            if (g.sample(t, 1, sign * 0.015f, 0f, false)) {
                maxTremorDeg = Math.max(maxTremorDeg, Math.abs(g.yaw));
            }
        }
        assert maxTremorDeg < rawTremorDeg * 0.15f : "Expected >85% tremor attenuation, got " + maxTremorDeg;

        // 4. Slow deliberate micro-aim transitions smoothly without deadzone stepping,
        //    and fast flicks track with near-zero lag (>85% within 15 ms).
        g.update(a, true, false, true);
        g.update(a, true, true, true);
        t += 500_000_000L;
        assert !g.sample(t, 1, 0f, 0f, false);
        float prevStep = 0f;
        for (int i = 1; i <= 10; i++) {
            t += 5_000_000L;
            float omega = 0.02f * i; // Gentle ramp 0.02 -> 0.20 rad/s
            assert g.sample(t, 1, omega, 0f, false);
            assert g.yaw > prevStep : "Slow ramp must increase monotonically without stepping";
            prevStep = g.yaw;
        }
        // Fast flick: 3.0 rad/s step reaches >85% velocity within 3 samples (15 ms).
        float flickOut = 0f;
        for (int i = 0; i < 3; i++) {
            t += 5_000_000L;
            assert g.sample(t, 1, 3.0f, 0f, false);
            flickOut = g.yaw;
        }
        float expectedFlick = (float)Math.toDegrees(3.0 * 0.005);
        assert flickOut > expectedFlick * 0.85f : "Fast flick lagged: " + flickOut + " vs " + expectedFlick;

        // 5. dt cap (75 ms hiccup clamped to 50 ms) and long stall (> 100 ms) dropped cleanly.
        t += 75_000_000L;
        assert g.sample(t, 1, 3.0f, 0f, false);
        assert Math.abs(g.yaw - (float)Math.toDegrees(3.0 * 0.05)) < 0.25f
                : "75ms gap must be capped to 50ms: " + g.yaw;
        t += 150_000_000L; // > STALL_DT_NANOS -> reset & zero jump
        assert !g.sample(t, 1, 3.0f, 0f, false);
        near(g.yaw, 0f);
        near(g.pitch, 0f);

        // 6. ROTATION_90 (1) <-> ROTATION_270 (3) flip drops transition frame and keeps exact direction.
        t += 150_000_000L;
        assert !g.sample(t, 1, 1.0f, 0.5f, false); // Seed steady velocity in ROTATION_90
        t += 5_000_000L;
        assert g.sample(t, 1, 1.0f, 0.5f, false);
        float yaw90 = g.yaw, pitch90 = g.pitch;
        t += 5_000_000L;
        assert !g.sample(t, 3, -1.0f, -0.5f, false); // Flip resets cleanly
        t += 5_000_000L;
        assert g.sample(t, 3, -1.0f, -0.5f, false);
        near(g.yaw, yaw90);
        near(g.pitch, pitch90);

        // 7. Non-finite sensor values never poison filter state.
        t += 5_000_000L;
        assert !g.sample(t, 3, Float.NaN, 0f, false);
        assert !g.sample(t, 3, 0f, Float.POSITIVE_INFINITY, false);
        t += 5_000_000L;
        assert g.sample(t, 3, -1.0f, -0.5f, false);
        assert Float.isFinite(g.yaw) && Float.isFinite(g.pitch);
    }

    public static void main(String[] args) {
        if (!TouchAxesTest.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
        joystick();
        aim(1);
        aim(2.75f);
        aim(4);
        release();
        preferences();
        safeLayouts();
        layoutAndPresets();
        camera();
        pause();
        gyroscopeAndEditor();
        gyroscopeSmoothingAndPrecision();
        System.out.println("HUD controls, 200Hz gyroscope smoothing, and preferences passed");
    }
}
