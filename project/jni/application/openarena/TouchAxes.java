package com.mukocode.arbede;

import java.util.Arrays;
import static com.mukocode.arbede.ControlConfig.*;

// One owner per control. MotionEvent indices never survive an event.
final class TouchAxes {
    private static final float DEAD = .09f, FULL = .88f, DEGREES_PER_DP = .4f;
    private static final int LOOK = STICK + 1;
    private final int[] owner = new int[LOOK + 1];
    private final float[] lastX = new float[LOOK + 1], lastY = new float[LOOK + 1];
    final ControlConfig config;
    final float[] x, y, radius;
    private float left, right, top, bottom, split, moveRight, moveTop, homeX, homeY;
    private float density;
    float moveX, moveY, yawDelta, pitchDelta;
    int buttons;

    TouchAxes(ControlConfig config) {
        this.config = config;
        x = new float[config.slots.length];
        y = new float[x.length];
        radius = new float[x.length];
        reset();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    boolean layout(float width, float height, float dp, float insetLeft, float insetTop,
                   float insetRight, float insetBottom) {
        if (density == dp && left == insetLeft && top == insetTop
                && right == width - insetRight && bottom == height - insetBottom) return false;
        density = dp;
        left = insetLeft;
        top = insetTop;
        right = width - insetRight;
        bottom = height - insetBottom;
        placeControls();
        return true;
    }

    void placeControls() {
        float w = Math.max(0, right - left), h = Math.max(0, bottom - top);
        split = left + w * .5f;
        moveRight = left + w * .42f;
        moveTop = top + h * .38f;
        float unit = Math.min(density, Math.min(w / 640, h / 360));
        for (int i = 0; i < x.length; i++) {
            Slot slot = config.slots[i];
            float maxX = i == STICK ? moveRight : right;
            float minY = i == STICK ? moveTop : top;
            float limit = Math.min(maxX - left, bottom - minY) * .48f;
            radius[i] = Math.max(0, Math.min(slot.radiusDp * slot.scale * unit, limit));
            float edge = radius[i] + 2 * unit;
            x[i] = clamp(left + slot.x * w, left + edge, maxX - edge);
            y[i] = clamp(top + slot.y * h, minY + edge, bottom - edge);
        }
        homeX = x[STICK];
        homeY = y[STICK];
        reset();
    }

    boolean pressed(int control) { return owner[control] >= 0; }

    private boolean hit(int i, float px, float py) {
        float dx = px - x[i], dy = py - y[i];
        return dx * dx + dy * dy <= radius[i] * radius[i];
    }

    private boolean inZone(float px, float py) {
        return px >= left && px <= moveRight && py >= moveTop && py <= bottom;
    }

    void down(int id, float px, float py) {
        if (px < left || px > right || py < top || py > bottom || radius[STICK] == 0) return;
        for (int i = 0; i < STICK; i++) {
            if ((i == LEFT_FIRE && !config.leftFireEnabled) || !hit(i, px, py)) continue;
            if (pressed(i)) return;
            if (i == PAUSE) reset();
            capture(i, id, px, py);
            buttons |= 1 << i;
            return;
        }
        if (inZone(px, py) && !pressed(STICK)) {
            float r = radius[STICK];
            if (config.joystickFloating) {
                x[STICK] = clamp(px, left + r, moveRight - r);
                y[STICK] = clamp(py, moveTop + r, bottom - r);
                // Keep the first sample neutral even when the drawing was clamped.
                capture(STICK, id, px, py);
            } else if (hit(STICK, px, py)) {
                capture(STICK, id, homeX, homeY);
                move(id, px, py);
            }
        } else if (px >= split && !pressed(LOOK)) {
            capture(LOOK, id, px, py);
        }
    }

    private void capture(int control, int id, float px, float py) {
        owner[control] = id;
        lastX[control] = px;
        lastY[control] = py;
    }

    void move(int id, float px, float py) {
        if (owner[STICK] == id) {
            if (!inZone(px, py)) {
                up(id);
                return;
            }
            float dx = px - lastX[STICK], dy = lastY[STICK] - py;
            float length = (float)Math.sqrt(dx * dx + dy * dy);
            if (length <= DEAD * radius[STICK]) {
                moveX = moveY = 0;
                return;
            }
            float strength = Math.min(1, (length / radius[STICK] - DEAD) / (FULL - DEAD));
            moveX = dx / length * strength;
            moveY = dy / length * strength;
        } else if (owner[LOOK] == id || owner[FIRE] == id) {
            int aim = owner[FIRE] == id ? FIRE : LOOK;
            float rate = DEGREES_PER_DP / density * (pressed(ZOOM) ? config.zoomSensitivityScale : 1);
            yawDelta -= (px - lastX[aim]) * rate;
            pitchDelta += (py - lastY[aim]) * rate;
            lastX[aim] = px;
            lastY[aim] = py;
        }
    }

    void up(int id) {
        for (int i = 0; i < owner.length; i++) {
            if (owner[i] != id) continue;
            owner[i] = -1;
            buttons &= ~(1 << i);
            if (i == STICK) center();
            return;
        }
    }

    private void center() {
        moveX = moveY = 0;
        x[STICK] = homeX;
        y[STICK] = homeY;
    }

    void consumed() { yawDelta = pitchDelta = 0; }

    void reset() {
        Arrays.fill(owner, -1);
        buttons = 0;
        center();
        consumed();
    }
}
