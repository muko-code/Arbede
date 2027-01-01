package com.mukocode.arbede;

import android.app.Dialog;
import android.graphics.Canvas;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;

/** Gameplay axes and legacy SDL input. ArenaMenu owns the two root screens. */
final class TouchOverlay extends View implements Runnable, GyroAim.Source, SensorEventListener {
    private static native int generation();
    private static native void submit(int generation, float x, float y, float yaw, float pitch, int buttons);
    private static native void clear();
    private static native int menuPage();
    private static native int choose(int page, int action, byte[] data);
    private static native void safeTop(int top);
    private static native void setDisplayFps(int maxFps, float maxDisplayHz);
    private static native boolean hasStats();
    private static native boolean drainStatsInto(int[] out);
    static native byte[] reply(int serial);

    int send(int action, String data) {
        return choose(enginePage, action, data == null ? null : data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    final ArenaMenu menu;
    private volatile int enginePage;

    private final MainActivity activity;
    private final HudInsets bounds = new HudInsets();
    private final SensorManager sensors;
    private final Sensor sensor;
    private final GyroAim gyro = new GyroAim(this);
    private final int[] statScratch = new int[5];
    private TouchAxes axes;
    private boolean resumed;
    private volatile boolean displayFpsSynced;
    private Dialog panel;
    private final ArenaHud hud = new ArenaHud();
    private volatile int mode;
    private volatile boolean framePending;
    private int menuId = -1, menuX, menuY;
    private boolean waiting = true;

    TouchOverlay(MainActivity context) {
        super(context);
        activity = context;
        menu = new ArenaMenu(activity, this);
        sensors = context.getSystemService(SensorManager.class);
        sensor = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        axes = loadControls();
        setPointerIcon(android.view.PointerIcon.getSystemIcon(context, android.view.PointerIcon.TYPE_NULL));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void applyDisplayFps(int fpsLimit) {
        int normalized = DisplayFps.normalize(fpsLimit);
        float maxDisplayHz = applyDisplayRefreshPolicy(normalized);
        if (MainActivity.ApplicationLibraryLoaded) {
            setDisplayFps(normalized, maxDisplayHz);
            displayFpsSynced = true;
        }
    }

    private float applyDisplayRefreshPolicy(int fpsLimit) {
        float maxHz = 60f;
        Display display = getDisplay();
        if (display == null && Build.VERSION.SDK_INT >= 30) {
            try {
                display = activity.getDisplay();
            } catch (Throwable ignored) {}
        }
        if (display == null && activity.getWindowManager() != null) {
            display = activity.getWindowManager().getDefaultDisplay();
        }
        if (display != null) {
            maxHz = Math.max(maxHz, display.getRefreshRate());
            Display.Mode active = display.getMode();
            Display.Mode[] modes = display.getSupportedModes();
            if (modes != null && modes.length > 0) {
                float[] hzList = new float[modes.length];
                int[] wList = new int[modes.length];
                int[] hList = new int[modes.length];
                int curW = active != null ? active.getPhysicalWidth() : 0;
                int curH = active != null ? active.getPhysicalHeight() : 0;
                for (int i = 0; i < modes.length; i++) {
                    hzList[i] = modes[i].getRefreshRate();
                    wList[i] = modes[i].getPhysicalWidth();
                    hList[i] = modes[i].getPhysicalHeight();
                    if ((curW == 0 || (wList[i] == curW && hList[i] == curH)) && hzList[i] > maxHz) {
                        maxHz = hzList[i];
                    }
                }
                int bestIdx = DisplayFps.pickDisplayModeIndex(fpsLimit, hzList, wList, hList, curW, curH);
                Window window = activity.getWindow();
                if (bestIdx >= 0 && window != null) {
                    WindowManager.LayoutParams lp = window.getAttributes();
                    int chosenModeId = modes[bestIdx].getModeId();
                    float chosenHz = modes[bestIdx].getRefreshRate();
                    if (lp.preferredDisplayModeId != chosenModeId || lp.preferredRefreshRate != chosenHz) {
                        lp.preferredDisplayModeId = chosenModeId;
                        lp.preferredRefreshRate = chosenHz;
                        window.setAttributes(lp);
                    }
                }
            }
        }
        if (activity.mGLView != null) {
            float targetHz = DisplayFps.targetFrameRateHz(fpsLimit, maxHz);
            activity.mGLView.setPreferredFrameRate(targetHz, DisplayFps.isFixedSourceFrameRate(fpsLimit));
            activity.mGLView.setSwapInterval(DisplayFps.preferredSwapInterval(fpsLimit));
        }
        return maxHz;
    }

    private TouchAxes loadControls() {
        return new TouchAxes(ControlConfig.load(activity.getSharedPreferences(ControlConfig.PREFS, 0)));
    }

    void closePanel() {
        if (panel != null) panel.dismiss();
    }

    boolean openPanel(MenuState state) {
        if (axes.editing() || !resumed || !hasWindowFocus() || activity.isFinishing()) return false;
        axes.setEditing(true);
        reset();
        panel = TacticalPanel.show(activity, this, state, () -> {
            menu.dialogClosed();
            panel = null;
            axes = loadControls();
            configure(getRootWindowInsets());
            updateGyro();
            invalidate();
        });
        return true;
    }

    void setResumed(boolean value) {
        resumed = value;
        updateGyro();
        if (value) {
            applyDisplayFps(DisplayFps.load(activity.getSharedPreferences(DisplayFps.PREFS, 0)));
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        updateGyro();
    }

    @Override protected void onDetachedFromWindow() {
        setResumed(false);
        if (panel != null) panel.dismiss();
        super.onDetachedFromWindow();
    }

    private void updateGyro() {
        gyro.update(axes, sensor != null && (mode & 1) != 0, resumed, hasWindowFocus());
    }

    @Override public boolean start() {
        if (sensor == null) return false;
        try {
            return sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME);
        } catch (SecurityException unavailable) {
            return false;
        }
    }

    @Override public void stop() { sensors.unregisterListener(this); }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override public void onSensorChanged(SensorEvent event) {
        if ((mode & 1) == 0) return;
        android.view.Display display = getDisplay();
        if (display == null || generation() != mode) return;
        if (gyro.sample(axes, event.timestamp, display.getRotation(), event.values[0], event.values[1]))
            submit(mode, axes.moveX, axes.moveY, gyro.yaw, gyro.pitch, axes.buttons);
    }

    // Render thread: notify the UI even when the user's fingers are stationary.
    void frame() {
        if (!framePending && (!displayFpsSynced || generation() != mode || menuPage() != enginePage || hasStats())) {
            framePending = true;
            post(this);
        }
    }

    void syncAfterResume() {
        reset();
        applyDisplayFps(DisplayFps.load(activity.getSharedPreferences(DisplayFps.PREFS, 0)));
        if (MainActivity.ApplicationLibraryLoaded && !framePending) {
            framePending = true;
            post(this);
        }
    }

    @Override public void run() {
        framePending = false;
        if (!MainActivity.ApplicationLibraryLoaded) return;
        if (!displayFpsSynced) {
            applyDisplayFps(DisplayFps.load(activity.getSharedPreferences(DisplayFps.PREFS, 0)));
        }
        if (hasStats() && drainStatsInto(statScratch)) {
            CareerStats.record(activity.getSharedPreferences(CareerStats.PREFS, 0),
                    statScratch[0], statScratch[1], statScratch[2], statScratch[3], statScratch[4]);
            menu.refreshStats();
        }
        int next = generation();
        int page = menuPage();
        if (next != mode || enginePage != page) {
            mode = next;
            enginePage = page;
            reset();
            configure(getRootWindowInsets());
            menu.sync(page, (mode & 1) != 0);
            if (page != 0 || (mode & 1) != 0) activity.gameReady();
        }
    }

    void reset() {
        if (menuId >= 0) menuUp();
        waiting = true;
        axes.reset();
        updateGyro();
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
        if (!MainActivity.ApplicationLibraryLoaded || axes.editing() || !resumed || !hasWindowFocus()) return;
        if (generation() != mode || menuPage() != enginePage || hasStats()) run();
        if (menu.getVisibility() == VISIBLE) return;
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
            axes.eventTime = event.getEventTime();
            boolean wasMoving = axes.pressed(ControlConfig.STICK);
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                    if (axes.hit(ControlConfig.GEAR, event.getX(index), event.getY(index))) {
                        menu.open(MenuState.CONTROLS);
                        return;
                    }
                    axes.down(event.getPointerId(index), event.getX(index), event.getY(index));
                    break;
                case MotionEvent.ACTION_MOVE: {
                    int pointers = event.getPointerCount();
                    int history = event.getHistorySize();
                    for (int h = 0; h < history; h++) {
                        axes.eventTime = event.getHistoricalEventTime(h);
                        for (int i = 0; i < pointers; i++)
                            axes.move(event.getPointerId(i), event.getHistoricalX(i, h), event.getHistoricalY(i, h));
                    }
                    axes.eventTime = event.getEventTime();
                    for (int i = 0; i < pointers; i++)
                        axes.move(event.getPointerId(i), event.getX(i), event.getY(i));
                    break;
                }
                case MotionEvent.ACTION_POINTER_UP:
                case MotionEvent.ACTION_UP:
                    int id = event.getPointerId(index);
                    axes.move(id, event.getX(index), event.getY(index));
                    axes.up(id);
                    break;
                default:
                    return;
            }
            submit(mode, axes.moveX, axes.moveY, axes.yawDelta, axes.pitchDelta, axes.buttons);
            axes.consumed();
            if (action != MotionEvent.ACTION_MOVE) updateGyro();
            if (axes.pressed(ControlConfig.PAUSE)) waiting = true;
            if (action != MotionEvent.ACTION_MOVE || wasMoving) invalidate();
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
        bounds.update(insets);
        if (bounds.layout(this, axes)) reset();
        if (MainActivity.ApplicationLibraryLoaded && getHeight() > 0)
            safeTop(axes.notificationTop(getHeight()));
    }

    @Override protected void onDraw(Canvas canvas) {
        if ((mode & 1) != 0 && !axes.editing()) hud.draw(canvas, axes);
    }
}
