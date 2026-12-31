package com.mukocode.arbede;

import java.util.Arrays;
import static com.mukocode.arbede.ControlConfig.*;

// One owner per control. MotionEvent indices never survive an event.
final class TouchAxes {
    private static final float FULL = .88f, DEGREES_PER_DP = .4f;
    private static final int LOOK = GEAR + 1;
    private final int[] owner = new int[LOOK + 1];
    private final float[] lastX = new float[LOOK + 1], lastY = new float[LOOK + 1];
    private final long[] lastTime = new long[LOOK + 1];
    long eventTime;
    private boolean editing;
    final ControlConfig config;
    final float[] x, y, radius;
    private float left, right, top, bottom, split, moveLeft, moveRight, moveTop, moveBottom, homeX, homeY;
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
        // The bounded region follows a relocated stick. Default is the lower left 42% × 62%.
        moveLeft = left + w * clamp(config.slots[STICK].x - .21f, 0, .58f);
        moveTop = top + h * clamp(config.slots[STICK].y - .31f, 0, .38f);
        moveRight = moveLeft + w * .42f;
        moveBottom = moveTop + h * .62f;
        float unit = Math.min(density, Math.min(w / 640, h / 360));
        for (int i = 0; i < x.length; i++) {
            Slot slot = config.slots[i];
            float minX = i == STICK ? moveLeft : left;
            float maxY = i == STICK ? moveBottom : bottom;
            float maxX = i == STICK ? moveRight : right;
            float minY = i == STICK ? moveTop : top;
            float limit = Math.min(maxX - minX, maxY - minY) * .48f;
            radius[i] = Math.max(0, Math.min(slot.radiusDp * slot.scale * unit, limit));
            float edge = radius[i] + 2 * unit;
            x[i] = clamp(left + slot.x * w, minX + edge, maxX - edge);
            y[i] = clamp(top + slot.y * h, minY + edge, maxY - edge);
        }
        homeX = x[STICK];
        homeY = y[STICK];
        reset();
    }

    void relocate(int control, float px, float py) {
        if (right <= left || bottom <= top) return;
        Slot slot = config.slots[control];
        slot.x = clamp((px - left) / (right - left), 0, 1);
        slot.y = clamp((py - top) / (bottom - top), 0, 1);
        placeControls();
        slot.x = (x[control] - left) / (right - left);
        slot.y = (y[control] - top) / (bottom - top);
    }

    boolean editing() { return editing; }

    void setEditing(boolean open) {
        editing = open;
        reset();
    }

    int notificationTop(float height) {
        float edge = top;
        for (int i = 0; i < y.length; i++) {
            if (i == PAUSE || i == SCORES || i == GEAR) {
                if (y[i] < height * .33f) edge = Math.max(edge, y[i] + radius[i]);
            }
        }
        return (int)Math.ceil(edge * 480 / height) + 6;
    }

    boolean pressed(int control) { return owner[control] >= 0; }

    boolean hit(int i, float px, float py) {
        float dx = px - x[i], dy = py - y[i];
        return dx * dx + dy * dy <= radius[i] * radius[i];
    }

    private boolean inZone(float px, float py) {
        return px >= moveLeft && px <= moveRight && py >= moveTop && py <= moveBottom;
    }

    int controlAt(float px, float py) {
        if (hit(GEAR, px, py)) return GEAR;
        for (int i = FIRE; i <= STICK; i++) {
            if ((i != LEFT_FIRE || config.leftFireEnabled) && hit(i, px, py)) return i;
        }
        return -1;
    }

    void down(int id, float px, float py) {
        if (editing || px < left || px > right || py < top || py > bottom || radius[STICK] == 0) return;
        int i = controlAt(px, py);
        if (i == GEAR) return;
        if (i >= 0 && i < STICK) {
            if (pressed(i)) return;
            if (i == PAUSE) reset();
            capture(i, id, px, py);
            buttons |= 1 << i;
            return;
        }
        if (inZone(px, py) && !pressed(STICK) && (config.joystickFloating || i == STICK)) {
            float r = radius[STICK];
            if (config.joystickFloating) {
                x[STICK] = clamp(px, moveLeft + r, moveRight - r);
                y[STICK] = clamp(py, moveTop + r, moveBottom - r);
                // Keep the first sample neutral even when the drawing was clamped.
                capture(STICK, id, px, py);
            } else {
                capture(STICK, id, homeX, homeY);
                move(id, px, py);
            }
        } else if (px >= split && !pressed(LOOK)) {
            capture(LOOK, id, px, py);
        }
    }

    private void capture(int control, int id, float px, float py) {
        owner[control] = id;
        lastTime[control] = eventTime;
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
            if (length <= config.deadzone * radius[STICK]) {
                moveX = moveY = 0;
                return;
            }
            float strength = Math.min(1, (length / radius[STICK] - config.deadzone) / (FULL - config.deadzone));
            moveX = dx / length * strength;
            moveY = dy / length * strength;
        } else if (owner[LOOK] == id || owner[FIRE] == id) {
            int aim = owner[FIRE] == id ? FIRE : LOOK;
            float rate = DEGREES_PER_DP / density * (pressed(ZOOM) ? config.zoomSensitivityScale : 1);
            float dx = px - lastX[aim], dy = py - lastY[aim];
            if (config.acceleration) {
                float speed = (float)Math.sqrt(dx * dx + dy * dy)
                        / (density * Math.max(1, eventTime - lastTime[aim]));
                rate *= 1 + config.accelerationGain * Math.min(1, speed);
            }
            yawDelta -= dx * rate * config.sensitivityX;
            pitchDelta += dy * rate * config.sensitivityY * (config.invertY ? -1 : 1);
            lastTime[aim] = eventTime;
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
