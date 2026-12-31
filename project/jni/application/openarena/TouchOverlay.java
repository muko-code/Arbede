package com.mukocode.arbede;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

/** Passive overlay. The GL surface remains the sole Android touch target. */
final class TouchOverlay extends View implements Runnable {
    private static native int generation();
    private static native void submit(int generation, float x, float y, float yaw, float pitch);
    private static native void clear();

    private final TouchAxes axes = new TouchAxes();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private volatile int mode;
    private int menuId = -1, menuX, menuY;
    private boolean waiting = true;

    TouchOverlay(Context context) {
        super(context);
        setPointerIcon(android.view.PointerIcon.getSystemIcon(context, android.view.PointerIcon.TYPE_NULL));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    // Render thread: notify the UI even when the user's fingers are stationary.
    void frame() {
        if (generation() != mode) post(this);
    }

    @Override public void run() {
        int next = generation();
        if (next != mode) {
            reset();
            mode = next;
        }
    }

    void reset() {
        if (menuId >= 0) menuUp();
        waiting = true;
        axes.reset();
        if (MainActivity.ApplicationLibraryLoaded) clear();
        invalidate();
    }

    private void menuUp() {
        DemoGLSurfaceView.nativeMotionEvent(menuX, menuY, Mouse.SDL_FINGER_UP, 0, 0, 0);
        menuId = -1;
    }

    // Only the menu uses SDL's absolute pointer, always in slot zero.
    private void menu(MotionEvent event, int action, int index) {
        if (action == MotionEvent.ACTION_DOWN) menuId = event.getPointerId(index);
        if (menuId < 0) return;
        if (action == MotionEvent.ACTION_UP || (action == MotionEvent.ACTION_POINTER_UP
                && event.getPointerId(index) == menuId)) {
            menuUp();
        } else if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            int i = event.findPointerIndex(menuId);
            if (i < 0) return;
            menuX = (int)event.getX(i);
            menuY = (int)event.getY(i);
            int kind = action == MotionEvent.ACTION_DOWN ? Mouse.SDL_FINGER_DOWN : Mouse.SDL_FINGER_MOVE;
            DemoGLSurfaceView.nativeMotionEvent(menuX, menuY, kind, 0, 0, 0);
        }
    }

    void handle(MotionEvent event) {
        if (!MainActivity.ApplicationLibraryLoaded) return;
        run();
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_CANCEL) {
            reset();
            return;
        }
        if (action == MotionEvent.ACTION_DOWN) waiting = false;
        if (waiting) return;
        int index = event.getActionIndex();
        if ((mode & 1) == 0) {
            menu(event, action, index);
        } else {
            boolean visible = axes.moving();
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    axes.down(event.getPointerId(index), event.getX(index), event.getY(index));
                    break;
                case MotionEvent.ACTION_MOVE:
                    for (int i = 0; i < event.getPointerCount(); i++)
                        axes.move(event.getPointerId(i), event.getX(i), event.getY(i));
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                case MotionEvent.ACTION_UP:
                    int id = event.getPointerId(index);
                    axes.move(id, event.getX(index), event.getY(index));
                    axes.up(id);
                    break;
                default:
                    return;
            }
            submit(mode, axes.moveX, axes.moveY, axes.yawDelta, axes.pitchDelta);
            axes.consumed();
            if (visible || axes.moving()) invalidate();
        }
        if (action == MotionEvent.ACTION_UP) waiting = true;
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        configure(getRootWindowInsets());
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        configure(insets);
        return insets;
    }

    private void configure(WindowInsets insets) {
        int left = 0, top = 0, right = 0, bottom = 0;
        if (insets != null && Build.VERSION.SDK_INT >= 30) {
            android.graphics.Insets safe = insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.displayCutout() | WindowInsets.Type.systemBars());
            left = safe.left;
            top = safe.top;
            right = safe.right;
            bottom = safe.bottom;
        } else if (insets != null && Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                left = cutout.getSafeInsetLeft();
                top = cutout.getSafeInsetTop();
                right = cutout.getSafeInsetRight();
                bottom = cutout.getSafeInsetBottom();
            }
        }
        if (axes.layout(getWidth(), getHeight(), getResources().getDisplayMetrics().density,
                left, top, right, bottom)) reset();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!axes.moving()) return;
        float r = axes.radius, x = axes.centerX, y = axes.centerY;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x80111317);
        canvas.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * .035f);
        paint.setColor(0x99c6cdd8);
        canvas.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xbfff6a2b);
        canvas.drawCircle(x + axes.moveX * r * .65f, y - axes.moveY * r * .65f, r * .32f, paint);
    }
}
