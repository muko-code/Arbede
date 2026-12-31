package com.mukocode.arbede;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import static com.mukocode.arbede.ControlConfig.*;

final class HudEditor extends View {
    private final HudInsets bounds = new HudInsets();
    private final ArenaHud hud = new ArenaHud();
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TouchAxes axes;
    private final Runnable selectionChanged;
    private int pointer = -1, selected = STICK;
    private float dx, dy;

    HudEditor(Context context, ControlConfig draft, Runnable selectionChanged) {
        super(context);
        this.selectionChanged = selectionChanged;
        axes = new TouchAxes(draft);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(0xffff9b53);
        ring.setStrokeWidth(2 * getResources().getDisplayMetrics().density);
        setBackgroundColor(0x45090d15);
    }

    int selected() { return selected; }

    void next() {
        int index = (selected + 1) % axes.x.length;
        if (index == LEFT_FIRE && !axes.config.leftFireEnabled) index++;
        select(index);
    }

    void refresh() {
        axes.placeControls();
        select(STICK);
    }

    private void select(int control) {
        pointer = -1;
        selected = control;
        selectionChanged.run();
        invalidate();
    }

    void resize(float scale) {
        axes.config.slots[selected].scale = scale;
        axes.relocate(selected, axes.x[selected], axes.y[selected]);
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        bounds.update(getRootWindowInsets());
        bounds.layout(this, axes);
        pointer = -1;
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        bounds.update(insets);
        if (bounds.layout(this, axes)) {
            pointer = -1;
            invalidate();
        }
        return insets;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        if (action == MotionEvent.ACTION_DOWN) {
            float x = event.getX(index), y = event.getY(index);
            int control = axes.hit(selected, x, y) ? selected : axes.controlAt(x, y);
            if (control >= 0) {
                select(control);
                pointer = event.getPointerId(index);
                dx = axes.x[selected] - x;
                dy = axes.y[selected] - y;
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pointer = -1;
        } else if (pointer >= 0 && (action == MotionEvent.ACTION_MOVE ||
                ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP)
                        && event.getPointerId(index) == pointer))) {
            int i = event.findPointerIndex(pointer);
            if (i >= 0) {
                axes.relocate(selected, event.getX(i) + dx, event.getY(i) + dy);
                invalidate();
            }
            if (action != MotionEvent.ACTION_MOVE) pointer = -1;
        }
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        hud.draw(canvas, axes);
        float r = axes.radius[selected];
        if (r > 0) canvas.drawCircle(axes.x[selected], axes.y[selected], r + ring.getStrokeWidth(), ring);
    }
}
