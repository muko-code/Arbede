package com.mukocode.arbede;

// UI-thread state. Pointer indices never survive a MotionEvent.
final class TouchAxes {
    private static final float DEAD = .09f, FULL = .88f;
    private static final float DEGREES_PER_DP = .4f;
    private int movePointerId = -1, lookPointerId = -1;
    private float originX, originY, lastX, lastY;
    private float split, left, right, top, bottom, degreesPerPixel;
    float radius, centerX, centerY, moveX, moveY, yawDelta, pitchDelta;

    boolean layout(float width, float height, float density, float insetLeft, float insetTop,
                float insetRight, float insetBottom) {
        float edge = 3 * density;
        float maxX = Math.min(width / 2, width - insetRight) - edge;
        float maxY = height - insetBottom - edge;
        if (split == width / 2 && degreesPerPixel == DEGREES_PER_DP / density
                && left == insetLeft + edge && top == insetTop + edge
                && right == maxX && bottom == maxY) return false;
        split = width / 2;
        degreesPerPixel = DEGREES_PER_DP / density;
        left = insetLeft + edge;
        right = maxX;
        top = insetTop + edge;
        bottom = maxY;
        radius = Math.max(0, Math.min(60 * density, Math.min(right - left, bottom - top) / 2));
        return true;
    }

    boolean moving() { return movePointerId >= 0; }

    void down(int id, float x, float y) {
        if (x < split) {
            if (moving() || radius == 0) return;
            movePointerId = id;
            // Clamp only the drawing. A touch at the edge must start at zero.
            originX = x;
            originY = y;
            centerX = Math.max(left + radius, Math.min(right - radius, x));
            centerY = Math.max(top + radius, Math.min(bottom - radius, y));
        } else if (lookPointerId < 0) {
            lookPointerId = id;
            lastX = x;
            lastY = y;
        }
    }

    void move(int id, float x, float y) {
        if (id == movePointerId) {
            float dx = x - originX, dy = originY - y;
            float length = (float)Math.sqrt(dx * dx + dy * dy);
            if (length <= DEAD * radius) {
                moveX = moveY = 0;
                return;
            }
            float strength = Math.min(1, (length / radius - DEAD) / (FULL - DEAD));
            moveX = dx / length * strength;
            moveY = dy / length * strength;
        } else if (id == lookPointerId) {
            yawDelta -= (x - lastX) * degreesPerPixel;
            pitchDelta += (y - lastY) * degreesPerPixel;
            lastX = x;
            lastY = y;
        }
    }

    void up(int id) {
        if (id == movePointerId) {
            movePointerId = -1;
            moveX = moveY = 0;
        } else if (id == lookPointerId) {
            lookPointerId = -1;
        }
    }

    void consumed() { yawDelta = pitchDelta = 0; }

    void reset() {
        movePointerId = lookPointerId = -1;
        moveX = moveY = 0;
        consumed();
    }
}
