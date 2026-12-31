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
        near(c.zoomSensitivityScale, .45f);
        near(c.slots[STICK].scale, 1);
        near(c.slots[FIRE].x, .842f);
    }

    public static void main(String[] args) {
        if (!TouchAxesTest.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
        joystick();
        aim(1);
        aim(2.75f);
        aim(4);
        release();
        preferences();
        System.out.println("HUD controls and preferences passed");
    }
}
