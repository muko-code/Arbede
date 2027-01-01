package com.mukocode.arbede;

import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import static com.mukocode.arbede.MenuState.*;

/** The UI VM renders the arena (or live match) behind this transparent surface. */
final class ArenaMenu extends View {
    static final int LAN_REQUEST = 5037;
    static final String LAN = "android.permission.ACCESS_LOCAL_NETWORK";
    private static final int AMBER = 0xffe88a2e, SILVER = 0xffc8cfd8;
    private final MainActivity host;
    private final TouchOverlay touch;
    private final MenuState state = new MenuState();
    private final HudInsets bounds = new HudInsets();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface heavy = Typeface.create("sans-serif-black", Typeface.NORMAL);
    private final Path frame = new Path();
    private final String[] names = new String[EDITOR + 1];
    private final String[] creativeLabels = new String[3];
    private final String creativeHeading;
    private final float dp;
    private float left, first, width, height, step, titleY;
    private float toolTop, toolHeight, toolWidth, toolGap;
    private Shader shade, metal, glass;
    private String title;
    private int pressed = -1, pressedTool = -1, pointer = -1, focus = -1;
    private boolean networkPending;

    ArenaMenu(MainActivity host, TouchOverlay touch) {
        super(host);
        this.host = host;
        this.touch = touch;
        dp = getResources().getDisplayMetrics().density;
        names[SINGLE] = host.getString(R.string.menu_single);
        names[MULTI] = host.getString(R.string.menu_multi);
        names[OPTIONS] = host.getString(R.string.menu_settings);
        names[QUIT] = host.getString(R.string.menu_quit);
        names[RESUME] = host.getString(R.string.menu_resume);
        names[RESTART] = host.getString(R.string.menu_restart);
        names[LEAVE] = host.getString(R.string.menu_home);
        names[EDITOR] = host.getString(R.string.menu_hud);
        creativeHeading = host.getString(R.string.arb_creative_tools);
        creativeLabels[0] = host.getString(R.string.arb_creative_god);
        creativeLabels[1] = host.getString(R.string.arb_creative_noclip);
        creativeLabels[2] = host.getString(R.string.arb_creative_weapons);
        setVisibility(GONE);
        setClickable(true);
    }

    void sync(int page, boolean playing) {
        state.sync(page, playing);
        if (state.panel == 0) touch.closePanel();
        if (state.page == GAME) {
            String entry = state.consumeCreativeEntry();
            if (entry != null) postDelayed(() -> {
                if (state.page == GAME) touch.send(APPLY, entry);
            }, 300);
        }
        networkPending = false;
        refresh();
    }

    void dialogClosed() {
        state.close();
        refresh();
    }

    private void refresh() {
        pressed = pressedTool = pointer = focus = -1;
        setVisibility(state.panel != 0 || state.items() == null ? GONE : VISIBLE);
        geometry();
        invalidate();
    }

    private void select(int action) {
        if (networkPending || state.panel != 0 || host.isFinishing()) return;
        if (action == MULTI && Build.VERSION.SDK_INT >= 37
                && host.checkSelfPermission(LAN) != PackageManager.PERMISSION_GRANTED) {
            networkPending = true;
            new AlertDialog.Builder(host).setMessage(R.string.menu_network)
                    .setPositiveButton(R.string.menu_allow, (d, b) -> {
                        try {
                            host.requestPermissions(new String[]{LAN}, LAN_REQUEST);
                        } catch (SecurityException denied) {
                            networkResult();
                        }
                    })
                    .setNegativeButton(R.string.menu_online, (d, b) -> networkResult())
                    .setOnCancelListener(d -> networkPending = false).show();
            return;
        }
        if (action == SINGLE || action == MULTI || action == OPTIONS || action == EDITOR)
            open(action);
        else {
            if (action == RESTART) state.onRestart();
            touch.send(action, null);
        }
    }

    void open(int action) {
        state.open(action);
        if (!touch.openPanel(state)) state.close();
        refresh();
    }

    void networkResult() {
        if (!networkPending) return;
        networkPending = false;
        if (state.page == HOME)
            open(MULTI);
    }

    boolean back() {
        if (state.panel != 0) return true;
        int action = state.back();
        if (action == 0) return false;
        select(action);
        return true;
    }

    boolean key(KeyEvent event) {
        int[] items = state.items();
        if (items == null || state.panel != 0) return false;
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        switch (code) {
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_BUTTON_B:
                if (down && event.getRepeatCount() == 0) back();
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (down) {
                    int delta = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1;
                    focus = focus < 0 ? 0 : (focus + delta + items.length) % items.length;
                    invalidate();
                }
                break;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (down && event.getRepeatCount() == 0) select(items[Math.max(0, focus)]);
                break;
            default: return false;
        }
        return true;
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        bounds.update(insets);
        geometry();
        invalidate();
        return insets;
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        bounds.update(getRootWindowInsets());
        geometry();
    }

    private void geometry() {
        if (state.items() == null) return;
        float w = getWidth() - bounds.safe.left - bounds.safe.right;
        float h = getHeight() - bounds.safe.top - bounds.safe.bottom;
        if (w <= 0 || h <= 0) return;
        boolean paused = state.page == PAUSE;
        boolean creative = state.showCreativeTools();
        title = host.getString(paused ? R.string.menu_pause :
                state.page == JOINING ? R.string.menu_joining :
                state.page == MAP_LOADING ? R.string.menu_loading : R.string.menu_brand);
        left = bounds.safe.left + .056f * w;
        width = Math.min(.41f * w, Math.max(.275f * w, Math.min(246 * dp, .49f * h)));
        height = Math.min(54 * dp, Math.max(48 * dp, .1f * h));
        height = Math.min(height, h / (creative ? 9.2f : paused ? 7.6f : 6.5f));
        step = height * (creative ? 1.18f : 1.24f);
        float total = (state.items().length - 1) * step + height;
        float extra = creative ? height * 1.45f : 0;
        first = bounds.safe.top + Math.min(h * (creative ? .21f : paused ? .275f : .38f), h * .94f - total - extra);
        titleY = first - Math.min(.13f * h, .41f * first - .41f * bounds.safe.top);
        if (creative) {
            toolHeight = Math.max(34 * dp, height * .82f);
            toolGap = 8 * dp;
            float rowWidth = Math.min(w - (left - bounds.safe.left) - 16 * dp, Math.max(width, 320 * dp));
            toolWidth = (rowWidth - toolGap * 2) / 3f;
            toolTop = first + total + Math.max(18 * dp, height * .52f);
        } else {
            toolHeight = toolWidth = toolTop = 0;
        }
        float cut = height * .21f;
        frame.reset();
        frame.moveTo(cut, 0);
        frame.lineTo(width, 0);
        frame.lineTo(width, height - cut);
        frame.lineTo(width - cut, height);
        frame.lineTo(0, height);
        frame.lineTo(0, cut);
        frame.close();
        shade = new LinearGradient(0, 0, getWidth(), 0,
                new int[]{0xc9070a0e, 0x77080b10, paused ? 0x33070a0e : 0x10070a0e},
                new float[]{0, .38f, .86f}, Shader.TileMode.CLAMP);
        metal = new LinearGradient(0, titleY - height * .78f, 0, titleY,
                new int[]{0xffffffff, 0xffd5d9dc, 0xff92969a}, null, Shader.TileMode.CLAMP);
        glass = new LinearGradient(0, 0, 0, height, 0xd02b3038, 0xcf101317, Shader.TileMode.CLAMP);
    }

    private void line(Canvas canvas, float x1, float y1, float x2, float y2) {
        canvas.drawLine(x1, y1, x2, y2, paint);
    }

    private void triggerTool(int index) {
        if (!state.showCreativeTools()) return;
        if (index == 0) {
            state.toggleGod();
            touch.send(APPLY, "god\n");
        } else if (index == 1) {
            state.toggleNoclip();
            touch.send(APPLY, "noclip\n");
        } else if (index == 2) {
            touch.send(APPLY, "give all\n");
        }
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        int[] items = state.items();
        if (items == null || width <= 0) return;
        if (state.page == JOINING || state.page == MAP_LOADING) c.drawColor(0xff121418);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffffffff);
        paint.setShader(shade);
        c.drawPaint(paint);
        paint.setShader(metal);
        paint.setTypeface(heavy);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(Math.min(1.18f * height, titleY - bounds.safe.top));
        paint.setTextSize(paint.getTextSize() * Math.min(1, width / paint.measureText(title)));
        c.drawText(title, left, titleY, paint);
        paint.setShader(null);
        float y = titleY + .22f * height;
        paint.setColor(AMBER);
        paint.setStrokeWidth(1.5f * dp);
        line(c, left, y, left + width, y);
        paint.setStrokeWidth(dp);
        paint.setColor(0xbac8cfd8);
        float mark = height * .13f;
        for (int side = -1; side <= 1; side += 2) {
            float x = side < 0 ? left - mark : left + width + mark;
            line(c, x, y, x - side * mark * .7f, y);
            line(c, x, y, x, y - mark);
        }
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < items.length; i++) {
            c.save();
            c.translate(left, first + step * i);
            boolean active = pressed == i || focus == i;
            boolean primary = i == 0 || active;
            boolean muted = !active && items[i] == QUIT;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(active ? 0xed944712 : 0xffffffff);
            if (!active) paint.setShader(glass);
            c.drawPath(frame, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            if (primary) {
                paint.setColor(0x42e88a2e);
                paint.setStrokeWidth(4 * dp);
                c.drawPath(frame, paint);
                paint.setColor(AMBER);
                paint.setStrokeWidth(5 * dp);
                line(c, 0, height * .21f, 0, height);
            }
            paint.setColor(primary ? AMBER : muted ? 0x669ca4ae : SILVER);
            paint.setStrokeWidth(dp);
            c.drawPath(frame, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(muted ? 0xffa19fa0 : 0xfffaf9f4);
            String label = names[items[i]];
            paint.setTextSize(height * .45f);
            paint.setTextSize(paint.getTextSize() * Math.min(1, width * .85f / paint.measureText(label)));
            c.drawText(label, width / 2, (height - paint.ascent() - paint.descent()) / 2, paint);
            c.restore();
        }
        if (state.showCreativeTools() && toolWidth > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(10.5f * dp);
            paint.setColor(AMBER);
            c.drawText(creativeHeading, left, toolTop - 6 * dp, paint);
            float radius = toolHeight * .5f;
            paint.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < 3; i++) {
                float tx = left + i * (toolWidth + toolGap);
                boolean on = (i == 0 && state.creativeGod) || (i == 1 && state.creativeNoclip);
                boolean down = pressedTool == i;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(down ? 0xee9a531a : on ? 0x55e88a2e : 0xcc12151a);
                c.drawRoundRect(tx, toolTop, tx + toolWidth, toolTop + toolHeight, radius, radius, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth((on || down ? 1.5f : 1f) * dp);
                paint.setColor(on || down ? AMBER : 0x88c8cfd8);
                c.drawRoundRect(tx, toolTop, tx + toolWidth, toolTop + toolHeight, radius, radius, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(on || down ? 0xfffff4e8 : 0xffe4e8ee);
                String label = creativeLabels[i];
                paint.setTextSize(11.5f * dp);
                paint.setTextSize(paint.getTextSize() * Math.min(1, toolWidth * .84f / paint.measureText(label)));
                c.drawText(label, tx + toolWidth * .5f,
                        toolTop + (toolHeight - paint.ascent() - paint.descent()) * .5f, paint);
            }
        }
    }

    private int hit(float x, float y) {
        if (x < left || x > left + width || y < first || step <= 0) return -1;
        int index = (int)((y - first) / step);
        return index < state.items().length && y - first - index * step <= height ? index : -1;
    }

    private int hitTool(float x, float y) {
        if (!state.showCreativeTools() || toolWidth <= 0 || y < toolTop || y > toolTop + toolHeight) return -1;
        for (int i = 0; i < 3; i++) {
            float tx = left + i * (toolWidth + toolGap);
            if (x >= tx && x <= tx + toolWidth) return i;
        }
        return -1;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int[] items = state.items();
        if (items == null) return true;
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        if (action == MotionEvent.ACTION_DOWN) {
            focus = -1;
            pointer = event.getPointerId(index);
            pressed = hit(event.getX(index), event.getY(index));
            pressedTool = pressed < 0 ? hitTool(event.getX(index), event.getY(index)) : -1;
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pointer = pressed = pressedTool = -1;
        } else if (pointer >= 0) {
            int i = event.findPointerIndex(pointer);
            if (i < 0) {
                pressed = pressedTool = -1;
            } else {
                if (pressed != hit(event.getX(i), event.getY(i))) pressed = -1;
                if (pressedTool != hitTool(event.getX(i), event.getY(i))) pressedTool = -1;
            }
            if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) && index == i) {
                int choice = pressed;
                int tool = pressedTool;
                pointer = pressed = pressedTool = -1;
                if (choice >= 0) select(items[choice]);
                else if (tool >= 0) triggerTool(tool);
            }
        }
        invalidate();
        return true;
    }
}
