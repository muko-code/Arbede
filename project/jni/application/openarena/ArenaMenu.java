package com.mukocode.arbede;

import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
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
    private static final int AMBER = 0xffe88a2e, SILVER = 0xffc8cfd8, MUTED = 0xff98a2ae;
    private static final int EXTRA_LANG = 0, EXTRA_ABOUT = 1, EXTRA_CAREER = 2, EXTRA_GITHUB = 3;

    private final MainActivity host;
    private final TouchOverlay touch;
    private final MenuState state = new MenuState();
    private final HudInsets bounds = new HudInsets();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface heavy = Typeface.create("sans-serif-black", Typeface.NORMAL);
    private final Path frame = new Path();
    private final String[] names = new String[EDITOR + 1];
    private final String[] creativeLabels = new String[3];
    private final RectF langRect = new RectF();
    private final RectF aboutRect = new RectF();
    private final RectF cardRect = new RectF();
    private final RectF githubRect = new RectF();
    private final float dp;

    private Resources res;
    private String lang = ArbedeLocale.TR;
    private CareerStats stats = new CareerStats(0, 0, 0, 0, 0);
    private String creativeHeading;
    private String aboutLabel, careerTitle, careerTap, githubChip, browserError;
    private String labelMatches, labelWins, labelScore, labelKd;
    private float left, first, width, height, step, titleY;
    private float toolTop, toolHeight, toolWidth, toolGap;
    private boolean showHomeExtras;
    private Shader shade, metal, glass;
    private String title;
    private int pressed = -1, pressedTool = -1, pressedExtra = -1, pointer = -1, focus = -1;
    private boolean networkPending;

    ArenaMenu(MainActivity host, TouchOverlay touch) {
        super(host);
        this.host = host;
        this.touch = touch;
        dp = getResources().getDisplayMetrics().density;
        reloadStrings();
        refreshStats();
        setVisibility(GONE);
        setClickable(true);
    }

    void reloadStrings() {
        res = ArbedeLocale.resources(host);
        lang = ArbedeLocale.load(host);
        names[SINGLE] = res.getString(R.string.menu_single);
        names[MULTI] = res.getString(R.string.menu_multi);
        names[OPTIONS] = res.getString(R.string.menu_settings);
        names[QUIT] = res.getString(R.string.menu_quit);
        names[RESUME] = res.getString(R.string.menu_resume);
        names[RESTART] = res.getString(R.string.menu_restart);
        names[LEAVE] = res.getString(R.string.menu_home);
        names[EDITOR] = res.getString(R.string.menu_hud);
        creativeHeading = res.getString(R.string.arb_creative_tools);
        creativeLabels[0] = res.getString(R.string.arb_creative_god);
        creativeLabels[1] = res.getString(R.string.arb_creative_noclip);
        creativeLabels[2] = res.getString(R.string.arb_creative_weapons);
        aboutLabel = res.getString(R.string.menu_about);
        careerTitle = res.getString(R.string.menu_career_title);
        careerTap = res.getString(R.string.menu_career_tap);
        githubChip = res.getString(R.string.menu_github_chip);
        browserError = res.getString(R.string.menu_browser_error);
        labelMatches = res.getString(R.string.arb_career_matches);
        labelWins = res.getString(R.string.arb_career_wins);
        labelScore = res.getString(R.string.arb_career_score);
        labelKd = res.getString(R.string.arb_career_kd);
        geometry();
        invalidate();
    }

    void refreshStats() {
        stats = CareerStats.load(host.getSharedPreferences(CareerStats.PREFS, 0));
        invalidate();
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
        if (state.page == HOME) refreshStats();
        refresh();
    }

    void dialogClosed() {
        state.close();
        refreshStats();
        refresh();
    }

    private void refresh() {
        pressed = pressedTool = pressedExtra = pointer = focus = -1;
        setVisibility(state.panel != 0 || state.items() == null ? GONE : VISIBLE);
        geometry();
        invalidate();
    }

    private void select(int action) {
        if (networkPending || state.panel != 0 || host.isFinishing()) return;
        if (action == MULTI && Build.VERSION.SDK_INT >= 37
                && host.checkSelfPermission(LAN) != PackageManager.PERMISSION_GRANTED) {
            networkPending = true;
            new AlertDialog.Builder(host)
                    .setMessage(res.getString(R.string.menu_network))
                    .setPositiveButton(res.getString(R.string.menu_allow), (d, b) -> {
                        try {
                            host.requestPermissions(new String[]{LAN}, LAN_REQUEST);
                        } catch (SecurityException denied) {
                            networkResult();
                        }
                    })
                    .setNegativeButton(res.getString(R.string.menu_online), (d, b) -> networkResult())
                    .setOnCancelListener(d -> networkPending = false).show();
            return;
        }
        if (action == SINGLE || action == MULTI || action == OPTIONS || action == EDITOR
                || action == CAREER || action == ABOUT)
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
        if (state.items() == null || res == null) return;
        float w = getWidth() - bounds.safe.left - bounds.safe.right;
        float h = getHeight() - bounds.safe.top - bounds.safe.bottom;
        if (w <= 0 || h <= 0) return;
        boolean paused = state.page == PAUSE;
        boolean creative = state.showCreativeTools();
        title = res.getString(paused ? R.string.menu_pause :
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
        float rightEdge = getWidth() - bounds.safe.right - .044f * w;
        float rightAvail = rightEdge - (left + width) - 22 * dp;
        showHomeExtras = state.page == HOME && rightAvail >= 164 * dp;
        if (showHomeExtras) {
            float pillH = Math.max(30 * dp, Math.min(34 * dp, h * .095f));
            float topY = bounds.safe.top + Math.max(12 * dp, h * .045f);
            float langW = 76 * dp;
            float aboutW = Math.min(106 * dp, Math.max(82 * dp, rightAvail - langW - 8 * dp));
            langRect.set(rightEdge - langW, topY, rightEdge, topY + pillH);
            aboutRect.set(langRect.left - 8 * dp - aboutW, topY, langRect.left - 8 * dp, topY + pillH);

            float cardW = Math.min(266 * dp, rightAvail);
            float ghH = Math.max(32 * dp, Math.min(36 * dp, h * .10f));
            float ghGap = 8 * dp;
            float cardH = Math.min(168 * dp, Math.max(122 * dp, total - ghH - ghGap));
            float bottomLimit = bounds.safe.top + h * .94f;
            float cardTop = Math.max(topY + pillH + 12 * dp,
                    Math.min(first, bottomLimit - cardH - ghGap - ghH));
            cardRect.set(rightEdge - cardW, cardTop, rightEdge, cardTop + cardH);
            githubRect.set(cardRect.left, cardRect.bottom + ghGap, cardRect.right, cardRect.bottom + ghGap + ghH);
        } else {
            langRect.setEmpty();
            aboutRect.setEmpty();
            cardRect.setEmpty();
            githubRect.setEmpty();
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

    private void triggerExtra(int extra) {
        if (!showHomeExtras || state.panel != 0 || host.isFinishing()) return;
        if (extra == EXTRA_LANG) {
            ArbedeLocale.toggle(host);
            reloadStrings();
        } else if (extra == EXTRA_ABOUT) {
            open(ABOUT);
        } else if (extra == EXTRA_CAREER) {
            open(CAREER);
        } else if (extra == EXTRA_GITHUB) {
            TacticalPanel.openUrl(host, CareerStats.GITHUB_URL, browserError);
        }
    }

    private void drawPill(Canvas c, RectF r, boolean active) {
        float rad = r.height() * .5f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? 0x55e88a2e : 0xcc12151a);
        c.drawRoundRect(r, rad, rad, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((active ? 1.4f : 1f) * dp);
        paint.setColor(active ? AMBER : 0x77c8cfd8);
        c.drawRoundRect(r, rad, rad, paint);
    }

    private void drawHomeExtras(Canvas c) {
        if (!showHomeExtras) return;

        // Top-right TR | EN toggle
        drawPill(c, langRect, pressedExtra == EXTRA_LANG);
        boolean isEn = ArbedeLocale.EN.equals(lang);
        float midX = langRect.centerX();
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(11f * dp);
        float langTextY = langRect.centerY() - (paint.ascent() + paint.descent()) * .5f;
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(!isEn ? AMBER : MUTED);
        c.drawText("TR", (langRect.left + midX) * .5f, langTextY, paint);
        paint.setColor(0x66c8cfd8);
        c.drawText("|", midX, langTextY, paint);
        paint.setColor(isEn ? AMBER : MUTED);
        c.drawText("EN", (midX + langRect.right) * .5f, langTextY, paint);

        // Top-right ABOUT pill
        drawPill(c, aboutRect, pressedExtra == EXTRA_ABOUT);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(pressedExtra == EXTRA_ABOUT ? 0xfffff4e8 : SILVER);
        paint.setTextSize(10.5f * dp);
        paint.setTextSize(paint.getTextSize() * Math.min(1f, (aboutRect.width() - 14 * dp) / paint.measureText(aboutLabel)));
        c.drawText(aboutLabel, aboutRect.centerX(),
                aboutRect.centerY() - (paint.ascent() + paint.descent()) * .5f, paint);

        // Right-side Career Card
        float cardRadius = 8 * dp;
        boolean cardDown = pressedExtra == EXTRA_CAREER;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(cardDown ? 0xe01c1914 : 0xd212151a);
        c.drawRoundRect(cardRect, cardRadius, cardRadius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth((cardDown ? 1.5f : 1f) * dp);
        paint.setColor(cardDown ? AMBER : 0x77c8cfd8);
        c.drawRoundRect(cardRect, cardRadius, cardRadius, paint);

        // Subtle left amber accent inside the card
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(AMBER);
        c.drawRect(cardRect.left, cardRect.top + cardRadius, cardRect.left + 3 * dp, cardRect.bottom - cardRadius, paint);

        float pad = 12 * dp;
        float headerY = cardRect.top + 18 * dp;
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(10.5f * dp);
        paint.setColor(AMBER);
        c.drawText(careerTitle, cardRect.left + pad, headerY, paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(9.5f * dp);
        paint.setColor(MUTED);
        c.drawText(careerTap, cardRect.right - pad, headerY, paint);

        float divY = cardRect.top + 26 * dp;
        paint.setColor(0x38c8cfd8);
        paint.setStrokeWidth(dp);
        line(c, cardRect.left + pad, divY, cardRect.right - pad, divY);

        float gridTop = divY + 8 * dp;
        float gridH = cardRect.bottom - gridTop - 8 * dp;
        float cellW = (cardRect.width() - pad * 2 - 8 * dp) * .5f;
        float cellH = (gridH - 6 * dp) * .5f;
        String[] statLabels = {labelMatches, labelWins, labelScore, labelKd};
        String[] statValues = {
                Integer.toString(stats.matches),
                Integer.toString(stats.wins),
                Integer.toString(stats.score),
                stats.kdText()
        };
        for (int i = 0; i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            float cx = cardRect.left + pad + col * (cellW + 8 * dp);
            float cy = gridTop + row * (cellH + 6 * dp);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x661a1f27);
            c.drawRoundRect(cx, cy, cx + cellW, cy + cellH, 5 * dp, 5 * dp, paint);

            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(9f * dp);
            paint.setColor(MUTED);
            String cap = statLabels[i];
            paint.setTextSize(paint.getTextSize() * Math.min(1f, (cellW - 12 * dp) / paint.measureText(cap)));
            c.drawText(cap, cx + 7 * dp, cy + 12.5f * dp, paint);

            paint.setTypeface(heavy);
            paint.setTextSize(Math.min(17f * dp, cellH * .44f));
            paint.setColor(0xfff5f6f8);
            c.drawText(statValues[i], cx + 7 * dp, cy + cellH - 7 * dp, paint);
        }

        // Clickable GitHub link pill directly beneath Career Card
        drawPill(c, githubRect, pressedExtra == EXTRA_GITHUB);
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(pressedExtra == EXTRA_GITHUB ? 0xfffff4e8 : AMBER);
        paint.setTextSize(10.5f * dp);
        paint.setTextSize(paint.getTextSize() * Math.min(1f, (githubRect.width() - 18 * dp) / paint.measureText(githubChip)));
        c.drawText(githubChip, githubRect.centerX(),
                githubRect.centerY() - (paint.ascent() + paint.descent()) * .5f, paint);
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
        drawHomeExtras(c);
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

    private int hitExtra(float x, float y) {
        if (!showHomeExtras) return -1;
        if (langRect.contains(x, y)) return EXTRA_LANG;
        if (aboutRect.contains(x, y)) return EXTRA_ABOUT;
        if (githubRect.contains(x, y)) return EXTRA_GITHUB;
        if (cardRect.contains(x, y)) return EXTRA_CAREER;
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
            float x = event.getX(index), y = event.getY(index);
            pressed = hit(x, y);
            pressedTool = pressed < 0 ? hitTool(x, y) : -1;
            pressedExtra = pressed < 0 && pressedTool < 0 ? hitExtra(x, y) : -1;
        } else if (action == MotionEvent.ACTION_CANCEL) {
            pointer = pressed = pressedTool = pressedExtra = -1;
        } else if (pointer >= 0) {
            int i = event.findPointerIndex(pointer);
            if (i < 0) {
                pressed = pressedTool = pressedExtra = -1;
            } else {
                float x = event.getX(i), y = event.getY(i);
                if (pressed != hit(x, y)) pressed = -1;
                if (pressedTool != hitTool(x, y)) pressedTool = -1;
                if (pressedExtra != hitExtra(x, y)) pressedExtra = -1;
            }
            if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) && index == i) {
                int choice = pressed;
                int tool = pressedTool;
                int extra = pressedExtra;
                pointer = pressed = pressedTool = pressedExtra = -1;
                if (choice >= 0) select(items[choice]);
                else if (tool >= 0) triggerTool(tool);
                else if (extra >= 0) triggerExtra(extra);
            }
        }
        invalidate();
        return true;
    }
}
