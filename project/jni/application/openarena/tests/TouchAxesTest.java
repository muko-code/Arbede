package com.mukocode.arbede;

public final class TouchAxesTest {
    private static void near(float value, float expected) {
        assert Math.abs(value - expected) < .0001f : value + " != " + expected;
    }

    private static TouchAxes screen(float density) {
        TouchAxes a = new TouchAxes();
        a.layout(800 * density, 400 * density, density, 32 * density, 0, 0, 16 * density);
        return a;
    }

    private static void joystick() {
        TouchAxes a = screen(1);
        a.down(14, 2, 399);
        assert a.centerX - a.radius >= 32 && a.centerY + a.radius <= 384;
        a.move(14, 2, 399);
        near(a.moveX, 0);
        near(a.moveY, 0);
        a.move(14, 5, 395); // 5 px inside a 5.4 px deadzone.
        near(a.moveX, 0);
        near(a.moveY, 0);
        a.move(14, 2 + .091f * a.radius, 399);
        near(a.moveX, .001f / .79f);
        a.move(14, 2 + .485f * a.radius, 399);
        near(a.moveX, .5f);
        a.move(14, 2, 399 - .88f * a.radius);
        near(a.moveY, 1);
        a.move(14, 302, -1);
        near(a.moveX, .6f);
        near(a.moveY, .8f);
        a.up(14);
        assert !a.moving();
        near(a.moveY, 0);
    }

    private static void twoPointers(float density) {
        TouchAxes a = screen(density);
        a.down(27, 150 * density, 100 * density);
        a.down(3, 510 * density, 200 * density);
        a.move(3, 530 * density, 210 * density);
        a.move(27, 60 * density, 100 * density);
        near(a.moveX, -1);
        near(a.yawDelta, -8);
        near(a.pitchDelta, 4);
        a.consumed();
        a.up(27); // ACTION_POINTER_UP: look now occupies index 0.
        a.move(3, 530 * density, 210 * density);
        near(a.yawDelta, 0);
        near(a.pitchDelta, 0);
        a.move(3, 525 * density, 205 * density);
        near(a.yawDelta, 2);
        near(a.pitchDelta, -2);
        a.down(11, 10, 80);
        a.move(11, 10, 80 + 100 * density);
        a.up(3);
        near(a.moveY, -1);
        a.down(5, 600 * density, 20);
        a.move(5, 650 * density, 40);
        assert !a.layout(800 * density, 400 * density, density, 32 * density, 0, 0, 16 * density);
        // Cancel, pause, loss of focus and mode changes share this reset.
        a.reset();
        a.move(5, 1, 1);
        a.move(11, 600, 90);
        assert !a.moving();
        near(a.moveX, 0);
        near(a.moveY, 0);
        near(a.yawDelta, 0);
        near(a.pitchDelta, 0);
    }

    public static void main(String[] args) {
        if (!TouchAxesTest.class.desiredAssertionStatus()) throw new AssertionError("Use -ea");
        joystick();
        twoPointers(1);
        twoPointers(2.75f);
        twoPointers(4);
        System.out.println("Touch axes passed");
    }
}
