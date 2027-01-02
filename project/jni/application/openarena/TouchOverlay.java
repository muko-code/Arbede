package com.mukocode.arbede;

import android.app.Dialog;
import android.graphics.Canvas;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;

/** Gameplay axes and legacy SDL input. ArenaMenu owns the two root screens. */
final class TouchOverlay extends View implements Runnable, GyroAim.Source, SensorEventListener {
    // 200 Hz (5000 us) is the maximum rate permitted on Android 12+ (targetSdk 37) without
    // HIGH_SAMPLING_RATE_SENSORS; SecurityException still falls back cleanly to SENSOR_DELAY_GAME.
    private static final int GYRO_SAMPLING_PERIOD_US = 5000;

    private static native int generation();
    private static native void submit(int generation, float x, float y, float yaw, float pitch, int buttons);
    private static native void submitGyro(int generation, float yaw, float pitch);
    private static native void clear();
    private static native int menuPage();
    private static native int choose(int page, int action, byte[] data);
    private static native void safeTop(int top);
    private static native void setDisplayFps(int maxFps, float maxDisplayHz);
    private static native void setGraphicsQuality(int level);
    private static native void setGraphicsConfig(
            int quality, int aniso, int dlight, int surfaceDetail, int parallax,
            int shadows, int softParticles, int ssao, int bloomTone, int fxaa);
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
    private final DisplayManager displayManager;
    private final DisplayManager.DisplayListener displayListener;
    private boolean displayListening;
    private HandlerThread gyroThread;
    private Handler gyroHandler;
    private final GyroAim gyro = new GyroAim(this);
    private final int[] statScratch = new int[5];
    private TouchAxes axes;
    private boolean resumed;
    private volatile int displayRotation = Surface.ROTATION_90;
    private volatile boolean gyroZoomed;
    private volatile boolean displayFpsSynced;
    private volatile boolean graphicsQualitySynced;
    private volatile int lastAppliedFps = DisplayFps.FPS_60;
    private volatile float lastReportedDisplayHz = 0f;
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
        displayManager = context.getSystemService(DisplayManager.class);
        displayListener = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int displayId) {}
            @Override public void onDisplayRemoved(int displayId) {}
            @Override public void onDisplayChanged(int displayId) { handleDisplayChanged(displayId); }
        };
        axes = loadControls();
        refreshDisplayRotation();
        setPointerIcon(android.view.PointerIcon.getSystemIcon(context, android.view.PointerIcon.TYPE_NULL));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private Display resolveDisplay() {
        Display display = getDisplay();
        if (display == null && Build.VERSION.SDK_INT >= 30) {
            try {
                display = activity.getDisplay();
            } catch (Throwable ignored) {}
        }
        if (display == null && activity.getWindowManager() != null) {
            display = activity.getWindowManager().getDefaultDisplay();
        }
        return display;
    }

    private static float sanitizeDisplayHz(float hz) {
        return (hz >= 30f && hz <= 360f) ? hz : 60f;
    }

    private float readActualDisplayHz(Display display) {
        if (display == null) return 60f;
        return sanitizeDisplayHz(display.getRefreshRate());
    }

    private void refreshDisplayRotation() {
        Display display = resolveDisplay();
        if (display != null) displayRotation = display.getRotation();
    }

    private void handleDisplayChanged(int displayId) {
        Display display = resolveDisplay();
        if (display == null) return;
        if (display.getDisplayId() != displayId) return;
        displayRotation = display.getRotation();
        float actualHz = readActualDisplayHz(display);
        if (Math.abs(actualHz - lastReportedDisplayHz) >= 0.5f) {
            lastReportedDisplayHz = actualHz;
            if (MainActivity.ApplicationLibraryLoaded) {
                setDisplayFps(lastAppliedFps, actualHz);
                displayFpsSynced = true;
            }
        }
    }

    void applyDisplayFps(int fpsLimit) {
        int normalized = DisplayFps.normalize(fpsLimit);
        lastAppliedFps = normalized;
        float actualDisplayHz = applyDisplayRefreshPolicy(normalized);
        lastReportedDisplayHz = actualDisplayHz;
        if (MainActivity.ApplicationLibraryLoaded) {
            setDisplayFps(normalized, actualDisplayHz);
            displayFpsSynced = true;
        }
    }

    void applyGraphicsQuality(int level) {
        int normalized = GameSettings.Quality.normalize(level);
        if (MainActivity.ApplicationLibraryLoaded) {
            setGraphicsQuality(normalized);
            graphicsQualitySynced = true;
        }
    }

    void applyGraphicsConfig(GameSettings.Quality.GraphicsConfig cfg) {
        if (cfg == null) return;
        if (MainActivity.ApplicationLibraryLoaded) {
            setGraphicsConfig(
                    cfg.quality, cfg.aniso, cfg.dlight, cfg.surfaceDetail, cfg.parallax,
                    cfg.shadows, cfg.softParticles, cfg.ssao, cfg.bloomTone, cfg.fxaa);
            graphicsQualitySynced = true;
        }
    }

    private float applyDisplayRefreshPolicy(int fpsLimit) {
        float maxHz = 60f;
        float actualHz = 60f;
        Display display = resolveDisplay();
        if (display != null) {
            actualHz = readActualDisplayHz(display);
            maxHz = Math.max(maxHz, actualHz);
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
            actualHz = readActualDisplayHz(display);
        }
        if (activity.mGLView != null) {
            float targetHz = DisplayFps.targetFrameRateHz(fpsLimit, maxHz);
            activity.mGLView.setPreferredFrameRate(targetHz, DisplayFps.isFixedSourceFrameRate(fpsLimit));
            activity.mGLView.setSwapInterval(DisplayFps.preferredSwapInterval(fpsLimit));
        }
        return actualHz;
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
        if (displayManager != null) {
            if (value && !displayListening) {
                displayManager.registerDisplayListener(displayListener, null);
                displayListening = true;
            } else if (!value && displayListening) {
                displayManager.unregisterDisplayListener(displayListener);
                displayListening = false;
            }
        }
        if (value) refreshDisplayRotation();
        updateGyro();
        if (!value && MainActivity.ApplicationLibraryLoaded) {
            clear();
        }
        if (value) {
            applyDisplayFps(DisplayFps.load(activity.getSharedPreferences(DisplayFps.PREFS, 0)));
            applyGraphicsConfig(GameSettings.Quality.loadConfig(
                    activity.getSharedPreferences(GameSettings.Quality.PREFS, 0)));
        }
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) refreshDisplayRotation();
        updateGyro();
    }

    @Override protected void onDetachedFromWindow() {
        setResumed(false);
        if (gyroThread != null) {
            gyroThread.quitSafely();
            gyroThread = null;
            gyroHandler = null;
        }
        if (panel != null) panel.dismiss();
        super.onDetachedFromWindow();
    }

    private void updateGyro() {
        gyroZoomed = axes.pressed(ControlConfig.ZOOM);
        synchronized (gyro) {
            gyro.update(axes, sensor != null && (mode & 1) != 0, resumed, hasWindowFocus());
        }
    }

    private Handler ensureGyroHandler() {
        if (gyroHandler == null) {
            gyroThread = new HandlerThread("ArbedeGyro", Process.THREAD_PRIORITY_DISPLAY);
            gyroThread.start();
            gyroHandler = new Handler(gyroThread.getLooper());
        }
        return gyroHandler;
    }

    @Override public boolean start() {
        if (sensors == null || sensor == null) return false;
        refreshDisplayRotation();
        Handler handler = ensureGyroHandler();
        try {
            if (sensors.registerListener(this, sensor, GYRO_SAMPLING_PERIOD_US, 0, handler)) {
                return true;
            }
        } catch (SecurityException | IllegalArgumentException ignored) {
            // Fall through to safe standard rate below.
        }
        try {
            return sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME, 0, handler);
        } catch (SecurityException | IllegalArgumentException unavailable) {
            return false;
        }
    }

    @Override public void stop() {
        if (sensors != null) sensors.unregisterListener(this);
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override public void onSensorChanged(SensorEvent event) {
        int activeMode = mode;
        if ((activeMode & 1) == 0) return;
        float yaw, pitch;
        synchronized (gyro) {
            if (!gyro.sample(event.timestamp, displayRotation,
                    event.values[0], event.values[1], gyroZoomed)) return;
            yaw = gyro.yaw;
            pitch = gyro.pitch;
        }
        submitGyro(activeMode, yaw, pitch);
    }

    // Render thread: notify the UI even when the user's fingers are stationary.
    void frame() {
        if (!framePending && (!displayFpsSynced || !graphicsQualitySynced || generation() != mode || menuPage() != enginePage || hasStats())) {
            framePending = true;
            post(this);
        }
    }

    void syncAfterResume() {
        reset();
        applyDisplayFps(DisplayFps.load(activity.getSharedPreferences(DisplayFps.PREFS, 0)));
        applyGraphicsConfig(GameSettings.Quality.loadConfig(
                activity.getSharedPreferences(GameSettings.Quality.PREFS, 0)));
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
        if (!graphicsQualitySynced) {
            applyGraphicsConfig(GameSettings.Quality.loadConfig(
                    activity.getSharedPreferences(GameSettings.Quality.PREFS, 0)));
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
        refreshDisplayRotation();
        bounds.update(insets);
        if (bounds.layout(this, axes)) reset();
        if (MainActivity.ApplicationLibraryLoaded && getHeight() > 0)
            safeTop(axes.notificationTop(getHeight()));
    }

    @Override protected void onDraw(Canvas canvas) {
        if ((mode & 1) != 0 && !axes.editing()) hud.draw(canvas, axes);
    }
}
