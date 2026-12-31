package com.mukocode.arbede;

import android.graphics.Rect;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.View;
import android.view.WindowInsets;

final class HudInsets {
    final Rect safe = new Rect();

    void update(WindowInsets insets) {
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
        safe.set(left, top, right, bottom);
    }

    boolean layout(View view, TouchAxes axes) {
        return axes.layout(view.getWidth(), view.getHeight(), view.getResources().getDisplayMetrics().density,
                safe.left, safe.top, safe.right, safe.bottom);
    }
}
